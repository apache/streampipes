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
import org.apache.plc4x.java.api.messages.PlcReadRequest;
import org.apache.plc4x.java.api.messages.PlcReadResponse;
import org.apache.plc4x.java.api.types.PlcResponseCode;
import org.apache.plc4x.java.api.value.PlcValue;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Plc4xRegisterReaderTest {

  @Test
  void shouldAddressHoldingRegistersOneBased() {
    assertEquals("holding-register:40001:UINT[2]", Plc4xRegisterReader.tagAddress(40000, 2));
    assertEquals("holding-register:1:UINT[68]", Plc4xRegisterReader.tagAddress(0, 68));
  }

  @Test
  void shouldSplitLargeReadsIntoModbusSizedRequests() throws Exception {
    var connection = mock(PlcConnection.class);
    var builder = mock(PlcReadRequest.Builder.class);
    var request = mock(PlcReadRequest.class);
    var response = mock(PlcReadResponse.class);
    when(connection.readRequestBuilder()).thenReturn(builder);
    when(builder.addTagAddress(anyString(), anyString())).thenReturn(builder);
    when(builder.build()).thenReturn(request);
    doReturnFuture(request, response);
    when(response.getResponseCode(anyString())).thenReturn(PlcResponseCode.OK);
    var first = listOf(0, 125);
    var second = listOf(125, 125);
    var third = listOf(250, 50);
    when(response.getPlcValue("r0")).thenReturn(first);
    when(response.getPlcValue("r125")).thenReturn(second);
    when(response.getPlcValue("r250")).thenReturn(third);

    var registers = new Plc4xRegisterReader(connection).read(40000, 300);

    verify(builder).addTagAddress("r0", "holding-register:40001:UINT[125]");
    verify(builder).addTagAddress("r125", "holding-register:40126:UINT[125]");
    verify(builder).addTagAddress("r250", "holding-register:40251:UINT[50]");
    assertArrayEquals(IntStream.range(0, 300).toArray(), registers);
  }

  @Test
  void shouldFailOnErrorResponse() {
    var connection = mock(PlcConnection.class);
    var builder = mock(PlcReadRequest.Builder.class);
    var request = mock(PlcReadRequest.class);
    var response = mock(PlcReadResponse.class);
    when(connection.readRequestBuilder()).thenReturn(builder);
    when(builder.addTagAddress(anyString(), anyString())).thenReturn(builder);
    when(builder.build()).thenReturn(request);
    doReturnFuture(request, response);
    when(response.getResponseCode("r0")).thenReturn(PlcResponseCode.INVALID_ADDRESS);

    assertThrows(IOException.class, () -> new Plc4xRegisterReader(connection).read(40000, 2));
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  private static void doReturnFuture(PlcReadRequest request, PlcReadResponse response) {
    when(request.execute()).thenReturn((CompletableFuture) CompletableFuture.completedFuture(response));
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  private static PlcValue listOf(int start, int count) {
    var list = mock(PlcValue.class);
    var values = IntStream.range(start, start + count).mapToObj(i -> {
      var value = mock(PlcValue.class);
      when(value.getInt()).thenReturn(i);
      return value;
    }).toList();
    when(list.isList()).thenReturn(true);
    when(list.getList()).thenReturn((List) values);
    return list;
  }
}
