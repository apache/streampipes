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

import org.apache.plc4x.java.api.PlcConnection;
import org.apache.plc4x.java.api.types.PlcResponseCode;
import org.apache.plc4x.java.api.value.PlcValue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Reads holding registers through a PLC4X Modbus connection, in requests of at most
 * {@value #MAX_REGISTERS_PER_READ} registers, the Modbus limit for one read.
 */
public class Plc4xRegisterReader implements RegisterReader {

  public static final int MAX_REGISTERS_PER_READ = 125;

  private static final long TIMEOUT_MS = 5000;

  private final PlcConnection connection;

  public Plc4xRegisterReader(PlcConnection connection) {
    this.connection = connection;
  }

  /**
   * PLC4X addresses holding registers 1-based: protocol address 40000 is {@code holding-register:40001}.
   */
  static String tagAddress(int address, int count) {
    return "holding-register:" + (address + 1) + ":UINT[" + count + "]";
  }

  @Override
  public int[] read(int address, int count) throws Exception {
    var builder = connection.readRequestBuilder();
    var tags = new ArrayList<String>();
    for (int offset = 0; offset < count; offset += MAX_REGISTERS_PER_READ) {
      var tag = "r" + offset;
      builder.addTagAddress(tag, tagAddress(address + offset, Math.min(MAX_REGISTERS_PER_READ, count - offset)));
      tags.add(tag);
    }
    var response = builder.build().execute().get(TIMEOUT_MS, TimeUnit.MILLISECONDS);

    var registers = new int[count];
    int position = 0;
    for (String tag : tags) {
      if (response.getResponseCode(tag) != PlcResponseCode.OK) {
        throw new IOException(String.format(
            "Reading %d registers at address %d failed: %s", count, address, response.getResponseCode(tag)));
      }
      for (int value : toInts(response.getPlcValue(tag))) {
        if (position < count) {
          registers[position++] = value & 0xFFFF;
        }
      }
    }
    if (position != count) {
      throw new IOException(String.format(
          "Expected %d registers at address %d, received %d", count, address, position));
    }
    return registers;
  }

  private static List<Integer> toInts(PlcValue value) {
    if (value.isList()) {
      return value.getList().stream().map(PlcValue::getInt).toList();
    }
    return List.of(value.getInt());
  }
}
