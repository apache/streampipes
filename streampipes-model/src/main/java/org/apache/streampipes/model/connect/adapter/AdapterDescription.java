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

package org.apache.streampipes.model.connect.adapter;

import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.base.VersionedNamedStreamPipesEntity;
import org.apache.streampipes.model.connect.TransformationConfig;
import org.apache.streampipes.model.connect.rules.TransformationRuleDescription;
import org.apache.streampipes.model.deployment.ExtensionDeploymentConfiguration;
import org.apache.streampipes.model.grounding.EventGrounding;
import org.apache.streampipes.model.pipeline.PersistPipelineOwner;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.model.shared.annotation.TsModel;
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.model.util.Cloner;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

@TsModel
public class AdapterDescription extends VersionedNamedStreamPipesEntity implements PersistPipelineOwner {

  protected SpDataStream dataStream;

  protected boolean running;

  private List<String> persistPipelineIds;

  // Populated for the parent editor. Only the ordered IDs are persisted.
  private transient List<Pipeline> persistPipelines;

  private EventGrounding eventGrounding;

  private String icon;

  private List<StaticProperty> config;

  @Deprecated(since = "0.99.0", forRemoval = true)
  private List<TransformationRuleDescription> rules;

  private long createdAt;

  //  Is used to store where the adapter is running to stop it
  private String selectedEndpointUrl;
  private String selectedServiceId;

  private ExtensionDeploymentConfiguration deploymentConfiguration;

  /**
   * This is used to identify all the service within the service group the adapter can be invoked in
   */
  private String correspondingServiceGroup;

  /**
   * This is the identifier of the data stream that is associated with the adapter
   */
  private String correspondingDataStreamElementId;

  private TransformationConfig transformationConfig;

  public AdapterDescription() {
    super();
    this.rules = new ArrayList<>();
    this.eventGrounding = new EventGrounding();
    this.config = new ArrayList<>();
    this.dataStream = new SpDataStream();
    this.deploymentConfiguration = new ExtensionDeploymentConfiguration();
    this.transformationConfig = new TransformationConfig();
  }

  public AdapterDescription(int version) {
    super();
    this.rules = new ArrayList<>();
    this.eventGrounding = new EventGrounding();
    this.config = new ArrayList<>();
    this.dataStream = new SpDataStream();
    this.deploymentConfiguration = new ExtensionDeploymentConfiguration();
    this.transformationConfig = new TransformationConfig();
    this.setVersion(version);
  }

  public AdapterDescription(AdapterDescription other) {
    super(other);
    this.config = new Cloner().staticProperties(other.getConfig());
    this.rules = other.getRules();
    this.icon = other.getIcon();
    this.createdAt = other.getCreatedAt();
    this.selectedEndpointUrl = other.getSelectedEndpointUrl();
    this.selectedServiceId = other.getSelectedServiceId();
    this.correspondingServiceGroup = other.getCorrespondingServiceGroup();
    this.correspondingDataStreamElementId = other.getCorrespondingDataStreamElementId();
    if (other.getEventGrounding() != null) {
      this.eventGrounding = new EventGrounding(other.getEventGrounding());
    }
    if (other.getDataStream() != null) {
      this.dataStream = new SpDataStream(other.getDataStream());
    }
    this.persistPipelineIds = other.getPersistPipelineIds();
    this.running = other.isRunning();
    this.deploymentConfiguration = other.getDeploymentConfiguration();
    this.transformationConfig = other.getTransformationConfig();
  }

  @Override
  public String outputStreamId() {
    return getCorrespondingDataStreamElementId();
  }

  @Override
  public List<String> getPersistPipelineIds() {
    return persistPipelineIds == null ? List.of() : persistPipelineIds;
  }

  public void setPersistPipelineIds(List<String> persistPipelineIds) {
    this.persistPipelineIds = List.copyOf(persistPipelineIds);
  }

  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  public List<Pipeline> getPersistPipelines() {
    return persistPipelines == null ? List.of() : persistPipelines;
  }

  public boolean hasPersistPipelineConfiguration() {
    return persistPipelines != null;
  }

  @JsonProperty(access = JsonProperty.Access.READ_ONLY)
  public PipelineHealthStatus getPersistPipelineHealth() {
    return Pipeline.outputHealth(getPersistPipelines(), isRunning());
  }

  public void setPersistPipelines(List<Pipeline> persistPipelines) {
    this.persistPipelines = persistPipelines;
  }

  public String getRev() {
    return this.rev;
  }

  public void setRev(String rev) {
    this.rev = rev;
  }

  public List<TransformationRuleDescription> getRules() {
    return rules;
  }

  public void setRules(List<TransformationRuleDescription> rules) {
    this.rules = rules;
  }

  public EventGrounding getEventGrounding() {
    return eventGrounding;
  }

  public void setEventGrounding(EventGrounding eventGrounding) {
    this.eventGrounding = eventGrounding;
  }

  public List<StaticProperty> getConfig() {
    return config;
  }

  public void setConfig(List<StaticProperty> config) {
    this.config = config;
  }

  public void addConfig(StaticProperty sp) {
    this.config.add(sp);
  }

  public String getIcon() {
    return icon;
  }

  public void setIcon(String icon) {
    this.icon = icon;
  }

  @Override
  public String toString() {
    return String.format("AdapterDescription{elementId= '%s', DOM= '%s'}", elementId, dom);
  }

  public long getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(long createdAt) {
    this.createdAt = createdAt;
  }

  public String getSelectedEndpointUrl() {
    return selectedEndpointUrl;
  }

  public void setSelectedEndpointUrl(String selectedEndpointUrl) {
    this.selectedEndpointUrl = selectedEndpointUrl;
  }

  public String getSelectedServiceId() {
    return selectedServiceId;
  }

  public void setSelectedServiceId(String selectedServiceId) {
    this.selectedServiceId = selectedServiceId;
  }

  /**
   * @deprecated check if the service group can be removed as a single pipeline element
   * can correspond to different service groups
   */
  @Deprecated
  public String getCorrespondingServiceGroup() {
    return correspondingServiceGroup;
  }

  /**
   * @deprecated check if the service group can be removed as a single pipeline element
   * can correspond to different service groups
   */
  @Deprecated
  public void setCorrespondingServiceGroup(String correspondingServiceGroup) {
    this.correspondingServiceGroup = correspondingServiceGroup;
  }

  public String getCorrespondingDataStreamElementId() {
    return correspondingDataStreamElementId;
  }

  public void setCorrespondingDataStreamElementId(String correspondingDataStreamElementId) {
    this.correspondingDataStreamElementId = correspondingDataStreamElementId;
  }

  public EventSchema getEventSchema() {
    return this.getDataStream().getEventSchema();
  }

  public SpDataStream getDataStream() {
    return dataStream;
  }

  public void setDataStream(SpDataStream dataStream) {
    this.dataStream = dataStream;
  }

  public boolean isRunning() {
    return running;
  }

  public void setRunning(boolean running) {
    this.running = running;
  }

  public ExtensionDeploymentConfiguration getDeploymentConfiguration() {
    return deploymentConfiguration;
  }

  public void setDeploymentConfiguration(ExtensionDeploymentConfiguration deploymentConfiguration) {
    this.deploymentConfiguration = deploymentConfiguration;
  }

  public TransformationConfig getTransformationConfig() {
    return transformationConfig;
  }

  public void setTransformationConfig(TransformationConfig transformationConfig) {
    this.transformationConfig = transformationConfig;
  }
}
