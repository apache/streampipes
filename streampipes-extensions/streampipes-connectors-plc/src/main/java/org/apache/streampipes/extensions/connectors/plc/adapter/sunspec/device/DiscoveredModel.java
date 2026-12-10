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

package org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.device;

/**
 * A model found in a device's SunSpec register map.
 *
 * @param id         the SunSpec model id, e.g. {@code 103}
 * @param occurrence 1 for the first model with this id on the device, 2 for the second, ...
 * @param address    0-based Modbus address of the model's {@code ID} register
 * @param length     the model length {@code L}: registers after the two header registers
 */
public record DiscoveredModel(int id, int occurrence, int address, int length) {

  /**
   * @return a key that identifies the model on the device across rediscovery, e.g. {@code 103:1}
   */
  public String key() {
    return id + ":" + occurrence;
  }

  /**
   * @return number of registers including the header
   */
  public int registerCount() {
    return length + 2;
  }
}
