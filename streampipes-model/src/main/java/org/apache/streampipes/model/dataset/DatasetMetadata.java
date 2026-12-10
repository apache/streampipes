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

import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.model.shared.annotation.TsIgnore;
import org.apache.streampipes.model.shared.annotation.TsModel;
import org.apache.streampipes.model.shared.api.Storable;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.google.gson.annotations.SerializedName;

@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, property = "@class")
@TsModel
public class DatasetMetadata implements Storable {

  public static final String ASSERTION_ERROR_MESSAGE =
      "timestamp field must be a runtime name or a qualified selector (e.g. s0::timestamp)";
  private static final String STREAM_PREFIX_DELIMITER = "::";

  protected @SerializedName("_id") String elementId;

  @JsonAlias("_rev")
  private @SerializedName("_rev") String rev;

  private String measureName;

  /**
   * Physical name of the dataset in the time series storage. Assigned by the server on creation and immutable.
   */
  private String storageName;

  /**
   * Optional free text set by the user. Not set by the dataset sink or the CSV import.
   */
  private String description;

  private String timestampField;
  private EventSchema eventSchema;
  private String pipelineId;
  private String pipelineName;
  private String schemaVersion;

  private DatasetMetadataSchemaUpdateStrategy schemaUpdateStrategy = DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA;

  private RetentionTimeConfig retentionTime;

  public DatasetMetadata() {
    super();
  }

  public DatasetMetadata(DatasetMetadata other) {
    this.elementId = other.getElementId();
    this.rev = other.getRev();
    this.measureName = other.getMeasureName();
    this.storageName = other.getStorageName();
    this.description = other.getDescription();
    this.timestampField = other.getTimestampField();
    this.eventSchema = other.getEventSchema() != null ? new EventSchema(other.getEventSchema()) : null;
    this.pipelineId = other.getPipelineId();
    this.pipelineName = other.getPipelineName();
    this.schemaVersion = other.getSchemaVersion();
    this.schemaUpdateStrategy = other.getSchemaUpdateStrategy();
    this.retentionTime = other.getRetentionTime();
  }

  public DatasetMetadata(String measureName, EventSchema eventSchema) {
    this.measureName = measureName;
    this.eventSchema = eventSchema;
  }

  public DatasetMetadata(String measureName, String timestampField, EventSchema eventSchema) {
    this.measureName = measureName;
    this.eventSchema = eventSchema;
    this.timestampField = timestampField;
  }


  public DatasetMetadata(String measureName, String timestampField, EventSchema eventSchema, RetentionTimeConfig retentionTime) {
    this.measureName = measureName;
    this.eventSchema = eventSchema;
    this.timestampField = timestampField;
    this.retentionTime = retentionTime;
  }

  public String getMeasureName() {
    return measureName;
  }

  public void setMeasureName(String measureName) {
    this.measureName = measureName;
  }

  public String getStorageName() {
    return storageName;
  }

  public void setStorageName(String storageName) {
    this.storageName = storageName;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public EventSchema getEventSchema() {
    return eventSchema;
  }

  public void setEventSchema(EventSchema eventSchema) {
    this.eventSchema = eventSchema;
  }

  public String getPipelineId() {
    return pipelineId;
  }

  public void setPipelineId(String pipelineId) {
    this.pipelineId = pipelineId;
  }

  public String getPipelineName() {
    return pipelineName;
  }

  public void setPipelineName(String pipelineName) {
    this.pipelineName = pipelineName;
  }

  public String getSchemaVersion() {
    return schemaVersion;
  }

  public void setSchemaVersion(String schemaVersion) {
    this.schemaVersion = schemaVersion;
  }

  public String getTimestampField() {
    return timestampField;
  }

  public void setTimestampField(String timestampField) {
    assert !timestampField.isBlank() && (!timestampField.contains(STREAM_PREFIX_DELIMITER)
        || timestampField.split(STREAM_PREFIX_DELIMITER).length == 2) : ASSERTION_ERROR_MESSAGE;
    this.timestampField = timestampField;
  }

  public DatasetMetadataSchemaUpdateStrategy getSchemaUpdateStrategy() {
    return schemaUpdateStrategy;
  }

  public void setSchemaUpdateStrategy(DatasetMetadataSchemaUpdateStrategy schemaUpdateStrategy) {
    this.schemaUpdateStrategy = schemaUpdateStrategy;
  }


  public void setRetentionTime(RetentionTimeConfig retentionTime) {
    this.retentionTime = retentionTime;
  }

  public void deleteRetentionTime() {
    this.retentionTime = null;
  }

  public RetentionTimeConfig getRetentionTime() {
    return retentionTime;
  }

  /**
   * This can be used to get the name of the timestamp property without the stream prefix
   *
   * @return the name of the timestamp property
   */
  @TsIgnore
  @JsonIgnore
  public String getTimestampFieldName() {
    var timestampWithPrefix = timestampField.split(STREAM_PREFIX_DELIMITER);
    return timestampWithPrefix.length > 1 ? timestampWithPrefix[1] : timestampField;
  }

  @Override
  public String getRev() {
    return rev;
  }

  @Override
  public void setRev(String rev) {
    this.rev = rev;
  }

  @Override
  public String getElementId() {
    return elementId;
  }

  @Override
  public void setElementId(String elementId) {
    this.elementId = elementId;
  }
}
