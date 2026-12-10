/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

package org.apache.streampipes.dataexplorer.management;

import org.apache.streampipes.dataexplorer.api.IDataExplorerManager;
import org.apache.streampipes.dataexplorer.api.IDatasetMetadataManagement;
import org.apache.streampipes.manager.matching.v2.pipeline.MeasurementChangeDetector;
import org.apache.streampipes.manager.permission.DatasetPermissionManager;
import org.apache.streampipes.manager.pipeline.update.ChartSchemaUpdateCoordinator;
import org.apache.streampipes.manager.pipeline.update.DatasetReferrer;
import org.apache.streampipes.manager.pipeline.update.DatasetSinkReferences;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetMetadataSchemaUpdateStrategy;
import org.apache.streampipes.model.schema.EventProperty;
import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.resource.management.DatasetResolver;
import org.apache.streampipes.resource.management.ResourceDeletionManager;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class DatasetMetadataManagement implements IDatasetMetadataManagement {

  public static final String UNKNOWN_DATASET = "Could not find measure with this ID";
  public static final String NO_STORAGE_NAME =
      "The dataset cannot be renamed because it has no database table assigned yet.";

  private static final Logger LOG = LoggerFactory.getLogger(DatasetMetadataManagement.class);

  /**
   * Guards the steps that check that a name or storage name is free and then store it. The storage has no
   * uniqueness constraint, so without it two concurrent requests could both find the same name free. The lock is
   * shared by all instances because callers create their own; it only protects a single core instance. It is held
   * for these steps only, never while pipelines or charts are scanned.
   */
  private static final Object NAME_LOCK = new Object();

  private final IDatasetMetadataStorage dataLakeStorage;
  private final ResourceDeletionManager resourceDeletionManager;
  private final DatasetPermissionManager permissionManager;
  private final ChartSchemaUpdateCoordinator chartSchemaUpdateCoordinator;
  private final List<DatasetReferrer> referrers;
  private final IDataExplorerManager dataExplorerManager;
  private final DatasetNameValidator nameValidator;
  private final DatasetResolver datasetResolver;

  public DatasetMetadataManagement(IDatasetMetadataStorage dataLakeStorage,
                               DatasetPermissionManager permissionManager,
                               ChartSchemaUpdateCoordinator chartSchemaUpdateCoordinator,
                               DatasetSinkReferences sinkReferences,
                               ResourceDeletionManager resourceDeletionManager,
                               IDataExplorerManager dataExplorerManager) {
    this.dataLakeStorage = dataLakeStorage;
    this.resourceDeletionManager = resourceDeletionManager;
    this.permissionManager = permissionManager;
    this.chartSchemaUpdateCoordinator = chartSchemaUpdateCoordinator;
    this.referrers = List.of(sinkReferences, chartSchemaUpdateCoordinator);
    this.dataExplorerManager = dataExplorerManager;
    this.nameValidator = new DatasetNameValidator(dataLakeStorage);
    this.datasetResolver = new DatasetResolver(dataLakeStorage);
  }

  @Override
  public List<DatasetMetadata> getAllMeasurements() {
    return dataLakeStorage.findAll();
  }

  @Override
  public DatasetMetadata getById(String elementId) {
    return dataLakeStorage.getElementById(elementId);
  }

  /**
   * For new measurements an entry is generated in the database. For existing
   * measurements the schema is updated
   * according to the update strategy defined by the measurement.
   * The existing measurement is resolved as described in {@link #findExistingMeasure(DatasetMetadata)}. Its name,
   * storage name and description are kept; the description of an existing measurement is only changed through
   * {@link #updateMeasurement(DatasetMetadata)} and {@link #updateDetails(String, String, String)}. The name of a new measurement must be valid according to
   * {@link DatasetNameValidator}, it gets a storage name that is unique among all measurements.
   */
  @Override
  public DatasetMetadata createOrUpdateMeasurement(DatasetMetadata measure,
                                                   String principalSid) {

    setDefaultUpdateStrategyIfNoneProvided(measure);

    // Only the creation is guarded: an existing measure is looked up first without the lock, so that sinks that
    // register an existing dataset do not wait for each other.
    var existingMeasure = findExistingMeasure(measure);
    if (existingMeasure.isEmpty()) {
      synchronized (NAME_LOCK) {
        existingMeasure = findExistingMeasure(measure);
        if (existingMeasure.isEmpty()) {
          createMeasurement(measure, principalSid);
          return measure;
        }
      }
    }
    handleExistingMeasurement(measure, existingMeasure.get());

    return measure;
  }

  private void createMeasurement(DatasetMetadata measure,
                                 String principalSid) {
    measure.setMeasureName(nameValidator.validate(measure.getMeasureName()));
    measure.setElementId(UUID.randomUUID().toString());
    measure.setStorageName(createUniqueStorageName(measure.getMeasureName()));
    measure.setDescription(normalizeDescription(measure.getDescription()));
    setSchemaVersionAndStoreMeasurement(measure);
    permissionManager.makeAndPersistDataLakePermission(measure.getElementId(), principalSid);
  }

  /**
   * Distinguishes between the update strategy for existing measurements
   */
  private void handleExistingMeasurement(
      DatasetMetadata measure,
      DatasetMetadata existingMeasure) {
    measure.setElementId(existingMeasure.getElementId());
    measure.setMeasureName(existingMeasure.getMeasureName());
    measure.setStorageName(existingMeasure.getStorageName());
    measure.setDescription(existingMeasure.getDescription());
    checkFieldChanges(existingMeasure.getEventSchema(), measure.getEventSchema());
    if (DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA.equals(measure.getSchemaUpdateStrategy())) {
      // For the update schema strategy the old schema is overwritten with the new one
      updateMeasurement(measure);
    } else {
      // For the extent existing schema strategy the old schema is merged with the new
      // one
      unifyEventSchemaAndUpdateMeasure(measure, existingMeasure);
    }
    chartSchemaUpdateCoordinator.updateCharts(measure);
  }

  /**
   * Returns the existing measure that has the provided measure name
   */
  @Override
  public Optional<DatasetMetadata> getExistingMeasureByName(String measureName) {
    return Optional.ofNullable(dataLakeStorage.getByMeasureName(measureName));
  }

  @Override
  public Optional<DatasetMetadata> resolve(String identifier) {
    return datasetResolver.resolve(identifier);
  }

  @Override
  public Optional<DatasetMetadata> findExistingMeasure(DatasetMetadata measure) {
    return datasetResolver.resolve(measure.getElementId(), measure.getMeasureName());
  }

  private String createUniqueStorageName(String measureName) {
    var usedStorageNames = dataLakeStorage.findAll()
        .stream()
        .map(DatasetMetadata::getStorageName)
        .filter(Objects::nonNull)
        .collect(Collectors.toSet());
    return UniqueStorageName.of(dataExplorerManager.createStorageName(measureName), usedStorageNames);
  }

  private static void setDefaultUpdateStrategyIfNoneProvided(DatasetMetadata measure) {
    if (measure.getSchemaUpdateStrategy() == null) {
      measure.setSchemaUpdateStrategy(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    }
  }

  @Override
  public void deleteMeasurement(String elementId) {
    if (dataLakeStorage.getElementById(elementId) != null) {
      resourceDeletionManager.delete(dataLakeStorage, elementId);
    } else {
      throw new IllegalArgumentException(UNKNOWN_DATASET);
    }
  }

  /**
   * Stores the measurement with the stored name and storage name. The description is taken from the given measurement,
   * trimmed; a blank description is stored as none.
   */
  @Override
  public void updateMeasurement(DatasetMetadata measure) {
    var existingMeasure = dataLakeStorage.getElementById(measure.getElementId());
    if (existingMeasure == null) {
      throw new IllegalArgumentException(UNKNOWN_DATASET);
    }
    measure.setRev(existingMeasure.getRev());
    measure.setMeasureName(existingMeasure.getMeasureName());
    measure.setStorageName(existingMeasure.getStorageName());
    measure.setDescription(normalizeDescription(measure.getDescription()));
    dataLakeStorage.updateElement(measure);
  }

  /**
   * The new name and the rest of the measure are stored in one write, so that the measure is either renamed and
   * updated or left as it was.
   */
  @Override
  public DatasetMetadata renameAndUpdateMeasurement(DatasetMetadata measure) {
    var existingMeasure = getExistingMeasure(measure.getElementId());
    if (isCurrentName(measure.getMeasureName(), existingMeasure)) {
      updateMeasurement(measure);
      return measure;
    }
    return renameAndStore(existingMeasure, measure.getMeasureName(), currentMeasure -> {
      measure.setRev(currentMeasure.getRev());
      measure.setStorageName(currentMeasure.getStorageName());
      measure.setDescription(normalizeDescription(measure.getDescription()));
      return measure;
    });
  }

  private static String normalizeDescription(String description) {
    return description == null || description.isBlank() ? null : description.strip();
  }

  @Override
  public String validateNewName(String name) {
    var validName = nameValidator.validate(name);
    if (getExistingMeasureByName(validName).isPresent()) {
      throw DatasetNameValidator.nameAlreadyExists(validName);
    }
    return validName;
  }

  @Override
  public DatasetMetadata rename(String elementId, String newName) {
    return applyDetails(elementId, true, newName, false, null);
  }

  @Override
  public DatasetMetadata updateDetails(String elementId, String newName, String description) {
    return applyDetails(elementId, newName != null, newName, description != null, description);
  }

  /**
   * Stores a new name and a new description in one write, so that a request is applied completely or not at all.
   * <p>
   * A name that equals the current name, ignoring surrounding whitespace, changes nothing and is not validated.
   * References are bound to the element ID while the old name is still valid, so that a failure before the name is
   * stored leaves everything consistent. The names shown in the references are updated afterwards, only for
   * references that are bound to the ID: a reference that merely carries the new name, for example one left behind
   * by a deleted dataset of that name, must not be bound to this dataset by the rename. The ID is authoritative, so
   * a failure there only leaves outdated display texts and does not undo the rename.
   * <p>
   * The references are rewritten outside the lock, which only covers checking that the name is free and storing it.
   */
  private DatasetMetadata applyDetails(String elementId,
                                       boolean nameGiven,
                                       String newName,
                                       boolean descriptionGiven,
                                       String description) {
    var existingMeasure = getExistingMeasure(elementId);
    var rename = nameGiven && !isCurrentName(newName, existingMeasure);
    if (!rename) {
      return descriptionGiven ? storeDescription(existingMeasure, description) : existingMeasure;
    }

    return renameAndStore(existingMeasure, newName, currentMeasure -> {
      var renamedMeasure = new DatasetMetadata(currentMeasure);
      if (descriptionGiven) {
        renamedMeasure.setDescription(normalizeDescription(description));
      }
      return renamedMeasure;
    });
  }

  /**
   * Renames a measure as described in {@link #applyDetails}.
   *
   * @param toStore turns the measure as it is stored when the name is checked into the measure to store; the new
   *                name is set on its result
   */
  private DatasetMetadata renameAndStore(DatasetMetadata existingMeasure,
                                         String newName,
                                         UnaryOperator<DatasetMetadata> toStore) {
    var elementId = existingMeasure.getElementId();
    var name = validateRename(existingMeasure, newName);
    updateReferences(existingMeasure);

    DatasetMetadata renamedMeasure;
    synchronized (NAME_LOCK) {
      var currentMeasure = getExistingMeasure(elementId);
      validateRename(currentMeasure, name);
      renamedMeasure = toStore.apply(currentMeasure);
      renamedMeasure.setMeasureName(name);
      dataLakeStorage.updateElement(renamedMeasure);
    }

    try {
      referrers.forEach(referrer -> referrer.updateBoundDatasetReferences(renamedMeasure));
    } catch (RuntimeException e) {
      LOG.error("Dataset {} was renamed to '{}', but the name shown in its pipelines and charts could not be updated",
          elementId, name, e);
    }
    return renamedMeasure;
  }

  private DatasetMetadata getExistingMeasure(String elementId) {
    var existingMeasure = dataLakeStorage.getElementById(elementId);
    if (existingMeasure == null) {
      throw new IllegalArgumentException(UNKNOWN_DATASET);
    }
    return existingMeasure;
  }

  /**
   * Returns the trimmed new name if the measure can be renamed to it.
   */
  private String validateRename(DatasetMetadata measure, String newName) {
    var name = nameValidator.validate(newName);
    if (getExistingMeasureByName(name).isPresent()) {
      throw DatasetNameValidator.nameAlreadyExists(name);
    }
    if (measure.getStorageName() == null) {
      throw new IllegalArgumentException(NO_STORAGE_NAME);
    }
    return name;
  }

  private DatasetMetadata storeDescription(DatasetMetadata existingMeasure, String description) {
    var newDescription = normalizeDescription(description);
    if (Objects.equals(newDescription, existingMeasure.getDescription())) {
      return existingMeasure;
    }
    var updatedMeasure = new DatasetMetadata(existingMeasure);
    updatedMeasure.setDescription(newDescription);
    dataLakeStorage.updateElement(updatedMeasure);
    return updatedMeasure;
  }

  /**
   * An unchanged name is not validated: datasets that were created before the current naming rules, for example with
   * a name that equals their own ID, must stay editable.
   */
  private static boolean isCurrentName(String newName, DatasetMetadata existingMeasure) {
    var currentName = existingMeasure.getMeasureName();
    return newName != null && (newName.equals(currentName) || newName.strip().equals(currentName));
  }

  private void updateReferences(DatasetMetadata measure) {
    referrers.forEach(referrer -> referrer.updateDatasetReferences(measure));
  }

  private void setSchemaVersionAndStoreMeasurement(DatasetMetadata measure) {
    measure.setSchemaVersion("1.1");
    dataLakeStorage.persist(measure);
  }

  /**
   * First the event schemas of the measurements are merged and then the measure
   * is updated in the database
   */
  private void unifyEventSchemaAndUpdateMeasure(
      DatasetMetadata measure,
      DatasetMetadata existingMeasure) {
    var properties = getUnifiedEventProperties(
        existingMeasure,
        measure);

    measure
        .getEventSchema()
        .setEventProperties(properties);

    updateMeasurement(measure);
  }

  /**
   * Returns the union of the unique event properties of the two measures.
   * They are unique by runtime name.
   */
  private List<EventProperty> getUnifiedEventProperties(
      DatasetMetadata measure1,
      DatasetMetadata measure2) {
    // Combine the event properties from both measures into a single Stream
    var allMeasurementProperties = Stream.concat(
        measure1.getEventSchema()
            .getEventProperties()
            .stream(),
        measure2.getEventSchema()
            .getEventProperties()
            .stream());

    // Filter event properties by removing duplicate runtime names
    // If there are duplicate keys, choose the first occurrence
    var unifiedEventProperties = allMeasurementProperties
        .collect(Collectors.toMap(
            EventProperty::getRuntimeName,
            Function.identity(),
            (eventProperty, eventProperty2) -> eventProperty))
        .values();
    return new ArrayList<>(unifiedEventProperties);
  }

  private void checkFieldChanges(EventSchema existingSchema, EventSchema schema) {
    var criticalFieldChanges = MeasurementChangeDetector.findCriticalMeasurementFieldChanges(
        existingSchema,
        schema
    );
    if (!criticalFieldChanges.isEmpty()) {
      throw new RuntimeException(
          "Can't save measurement with critical field changes: " + criticalFieldChanges
              .stream()
              .map(change -> "%s (%s -> %s)".formatted(
                  change.runtimeName(),
                  change.existingType(),
                  change.updatedType()
              ))
              .collect(Collectors.joining(", "))
      );
    }
  }
}
