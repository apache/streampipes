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
import org.apache.streampipes.model.staticproperty.StaticProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * Asks an extension service which external endpoints an adapter or sink configuration connects to.
 *
 * <p>Core sends the configuration as stored, so secret values stay encrypted.</p>
 */
@TsModel
public class EndpointResolutionRequest {

  private EndpointResolutionModelType modelType;
  private String appId;
  private List<StaticProperty> staticProperties;

  public EndpointResolutionRequest() {
    this.staticProperties = new ArrayList<>();
  }

  public EndpointResolutionRequest(EndpointResolutionModelType modelType,
                                   String appId,
                                   List<StaticProperty> staticProperties) {
    this.modelType = modelType;
    this.appId = appId;
    this.staticProperties = staticProperties;
  }

  public EndpointResolutionModelType getModelType() {
    return modelType;
  }

  public void setModelType(EndpointResolutionModelType modelType) {
    this.modelType = modelType;
  }

  public String getAppId() {
    return appId;
  }

  public void setAppId(String appId) {
    this.appId = appId;
  }

  public List<StaticProperty> getStaticProperties() {
    return staticProperties;
  }

  public void setStaticProperties(List<StaticProperty> staticProperties) {
    this.staticProperties = staticProperties;
  }
}
