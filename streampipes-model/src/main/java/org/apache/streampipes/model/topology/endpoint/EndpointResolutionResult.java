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

package org.apache.streampipes.model.topology.endpoint;

import org.apache.streampipes.model.shared.annotation.TsModel;
import org.apache.streampipes.model.shared.api.Storable;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

/**
 * Stored result of resolving the external endpoints of one adapter or one sink of a pipeline.
 *
 * <p>The document id is the resource key: {@code adapter:<adapterId>} or
 * {@code sink:<pipelineId>:<sinkElementId>}.</p>
 */
@TsModel
public class EndpointResolutionResult implements Storable {

  private static final String ADAPTER_KEY_PREFIX = "adapter:";
  private static final String SINK_KEY_PREFIX = "sink:";

  @JsonAlias("_id")
  @SerializedName("_id")
  private String elementId;

  @JsonAlias("_rev")
  @SerializedName("_rev")
  private String rev;

  private EndpointResolutionModelType resourceType;

  /** Adapter id, or the pipeline id for sinks. */
  private String resourceId;

  /** Element id of the sink within its pipeline; null for adapters. */
  private String sinkElementId;

  private String appId;
  private int version;
  /**
   * CouchDB revision of the adapter, or of the pipeline for sinks, at the time of the latest attempt.
   * A different revision means the resource was written since and is resolved again.
   */
  private String resourceRev;
  private EndpointResolutionStatus status;
  private List<ExternalEndpoint> endpoints;
  private String error;

  /** Time of the last attempt that did not fail, in epoch milliseconds; null if every attempt failed. */
  private Long resolvedAt;

  /** Time of the latest attempt, in epoch milliseconds. */
  private long checkedAt;

  public EndpointResolutionResult() {
    this.endpoints = new ArrayList<>();
  }

  public static String adapterKey(String adapterId) {
    return ADAPTER_KEY_PREFIX + adapterId;
  }

  public static String sinkKey(String pipelineId, String sinkElementId) {
    return sinkKeyPrefix(pipelineId) + sinkElementId;
  }

  /**
   * Common prefix of the keys of all sink results of a pipeline.
   */
  public static String sinkKeyPrefix(String pipelineId) {
    return SINK_KEY_PREFIX + pipelineId + ":";
  }

  @Override
  public String getElementId() {
    return elementId;
  }

  @Override
  public void setElementId(String elementId) {
    this.elementId = elementId;
  }

  @Override
  public String getRev() {
    return rev;
  }

  @Override
  public void setRev(String rev) {
    this.rev = rev;
  }

  public EndpointResolutionModelType getResourceType() {
    return resourceType;
  }

  public void setResourceType(EndpointResolutionModelType resourceType) {
    this.resourceType = resourceType;
  }

  public String getResourceId() {
    return resourceId;
  }

  public void setResourceId(String resourceId) {
    this.resourceId = resourceId;
  }

  public String getSinkElementId() {
    return sinkElementId;
  }

  public void setSinkElementId(String sinkElementId) {
    this.sinkElementId = sinkElementId;
  }

  public String getAppId() {
    return appId;
  }

  public void setAppId(String appId) {
    this.appId = appId;
  }

  public int getVersion() {
    return version;
  }

  public void setVersion(int version) {
    this.version = version;
  }

  public String getResourceRev() {
    return resourceRev;
  }

  public void setResourceRev(String resourceRev) {
    this.resourceRev = resourceRev;
  }

  public EndpointResolutionStatus getStatus() {
    return status;
  }

  public void setStatus(EndpointResolutionStatus status) {
    this.status = status;
  }

  public List<ExternalEndpoint> getEndpoints() {
    return endpoints;
  }

  public void setEndpoints(List<ExternalEndpoint> endpoints) {
    this.endpoints = endpoints;
  }

  public String getError() {
    return error;
  }

  public void setError(String error) {
    this.error = error;
  }

  public Long getResolvedAt() {
    return resolvedAt;
  }

  public void setResolvedAt(Long resolvedAt) {
    this.resolvedAt = resolvedAt;
  }

  public long getCheckedAt() {
    return checkedAt;
  }

  public void setCheckedAt(long checkedAt) {
    this.checkedAt = checkedAt;
  }
}
