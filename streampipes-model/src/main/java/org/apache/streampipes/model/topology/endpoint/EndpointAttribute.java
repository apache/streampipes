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

import java.util.Objects;

/**
 * A labelled, non-secret property of an endpoint, e.g. the OPC UA security mode or an MQTT topic.
 *
 * <p>{@code key} is stable and identifies the attribute. {@code label} is a default English name that
 * the UI may translate. {@code value} is a configuration value or a code (see {@link EndpointAttributes}),
 * never translated display text.</p>
 */
@TsModel
public class EndpointAttribute {

  private String key;
  private String label;
  private String value;

  public EndpointAttribute() {
  }

  public EndpointAttribute(String key, String label, String value) {
    this.key = key;
    this.label = label;
    this.value = value;
  }

  public String getKey() {
    return key;
  }

  public void setKey(String key) {
    this.key = key;
  }

  public String getLabel() {
    return label;
  }

  public void setLabel(String label) {
    this.label = label;
  }

  public String getValue() {
    return value;
  }

  public void setValue(String value) {
    this.value = value;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof EndpointAttribute that)) {
      return false;
    }
    return Objects.equals(key, that.key)
        && Objects.equals(label, that.label)
        && Objects.equals(value, that.value);
  }

  @Override
  public int hashCode() {
    return Objects.hash(key, label, value);
  }
}
