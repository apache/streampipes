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

package org.apache.streampipes.model.dataset;

import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.vocabulary.XSD;

import java.util.List;
import java.util.Optional;

/**
 * Reads and writes the dataset a dataset sink writes to. The sink carries the dataset name as free text and, once
 * bound, the element ID of the dataset. The ID is authoritative; the text is only used while the sink is unbound.
 */
public final class DatasetSinkBinding {

  public static final String APP_ID = "org.apache.streampipes.sinks.internal.jvm.dataset";
  public static final String DATASET_NAME_KEY = "db_measurement";
  public static final String DATASET_ID_KEY = "dataset_id";
  public static final String DATASET_ID_LABEL = "Dataset ID";
  public static final String DATASET_ID_DESCRIPTION =
      "Internal ID of the dataset this sink writes to. It is set by StreamPipes and is not meant to be edited.";

  private DatasetSinkBinding() {
  }

  public static boolean isDatasetSink(DataSinkInvocation sink) {
    return APP_ID.equals(sink.getAppId());
  }

  public static List<DataSinkInvocation> datasetSinks(Pipeline pipeline) {
    return Optional.ofNullable(pipeline.getActions())
        .stream()
        .flatMap(List::stream)
        .filter(DatasetSinkBinding::isDatasetSink)
        .toList();
  }

  public static Optional<String> getDatasetName(DataSinkInvocation sink) {
    return property(sink, DATASET_NAME_KEY).map(FreeTextStaticProperty::getValue);
  }

  public static void setDatasetName(DataSinkInvocation sink, String datasetName) {
    property(sink, DATASET_NAME_KEY).ifPresent(property -> property.setValue(datasetName));
  }

  /**
   * Returns the element ID of the dataset the sink is bound to, empty if the sink is not bound.
   */
  public static Optional<String> getDatasetId(DataSinkInvocation sink) {
    return property(sink, DATASET_ID_KEY).map(FreeTextStaticProperty::getValue).filter(id -> !id.isBlank());
  }

  /**
   * Tells whether the sink carries the property that holds the bound dataset ID, whatever its value. Sinks that
   * were configured before the property existed do not carry it until they are migrated or bound.
   */
  public static boolean hasDatasetIdProperty(DataSinkInvocation sink) {
    return property(sink, DATASET_ID_KEY).isPresent();
  }

  public static void setDatasetId(DataSinkInvocation sink, String datasetId) {
    ensureDatasetIdProperty(sink).setValue(datasetId);
  }

  public static void clearDatasetId(DataSinkInvocation sink) {
    property(sink, DATASET_ID_KEY).ifPresent(property -> property.setValue(null));
  }

  /**
   * Returns the property that holds the bound dataset ID and adds it to sinks that were configured before the
   * property existed.
   */
  public static FreeTextStaticProperty ensureDatasetIdProperty(DataSinkInvocation sink) {
    return property(sink, DATASET_ID_KEY).orElseGet(() -> {
      var property = new FreeTextStaticProperty(
          DATASET_ID_KEY, DATASET_ID_LABEL, DATASET_ID_DESCRIPTION, XSD.STRING);
      property.setOptional(true);
      sink.getStaticProperties().add(property);
      return property;
    });
  }

  private static Optional<FreeTextStaticProperty> property(DataSinkInvocation sink, String internalName) {
    return Optional.ofNullable(sink.getStaticProperties())
        .stream()
        .flatMap(List::stream)
        .filter(property -> internalName.equals(property.getInternalName()))
        .filter(FreeTextStaticProperty.class::isInstance)
        .map(FreeTextStaticProperty.class::cast)
        .findFirst();
  }
}
