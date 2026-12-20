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

package org.apache.streampipes.model.extensions.svcdiscovery;

import java.util.ArrayList;
import java.util.List;

/**
 * Internal event broker defaults that core returns to a registering extension service.
 * Contains the selected protocol and the broker endpoints as seen by core. Credentials
 * are never part of it; services read them from their own configuration.
 */
public class InternalBrokerDefaults {

  private String protocolId;
  private List<String> endpoints = new ArrayList<>();

  public InternalBrokerDefaults() {
  }

  public InternalBrokerDefaults(String protocolId, List<String> endpoints) {
    this.protocolId = protocolId;
    this.endpoints = new ArrayList<>(endpoints);
  }

  public String getProtocolId() {
    return protocolId;
  }

  public void setProtocolId(String protocolId) {
    this.protocolId = protocolId;
  }

  public List<String> getEndpoints() {
    return endpoints;
  }

  public void setEndpoints(List<String> endpoints) {
    this.endpoints = endpoints;
  }
}
