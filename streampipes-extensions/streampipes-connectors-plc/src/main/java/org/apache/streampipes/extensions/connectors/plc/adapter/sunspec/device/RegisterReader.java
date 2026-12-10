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
 * Reads Modbus holding registers.
 */
@FunctionalInterface
public interface RegisterReader {

  /**
   * @param address the 0-based Modbus protocol address of the first register, e.g. {@code 40000}
   * @param count   number of registers to read
   * @return the registers as unsigned 16-bit values
   * @throws Exception if the device cannot be read
   */
  int[] read(int address, int count) throws Exception;
}
