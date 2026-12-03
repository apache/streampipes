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

package org.apache.streampipes.extensions.connectors.plc.adapter.generic.connection;

import org.apache.plc4x.java.api.messages.PlcReadResponse;
import org.apache.plc4x.java.api.types.PlcResponseCode;
import org.apache.plc4x.java.api.value.PlcValue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

public class PlcEventGenerator {

  private static final int MAX_LISTED_TAGS = 5;

  private final Map<String, String> nodes;

  public PlcEventGenerator(Map<String, String> nodes) {
    this.nodes = nodes;
  }

  public Map<String, Object> makeEvent(PlcReadResponse response) {
    var event = new HashMap<String, Object>();

    for (String key : nodes.keySet()) {
      if (response.getResponseCode(key) == PlcResponseCode.OK) {
        // if the response is a list, add each element to the result
        if (response.getAsPlcValue().getValue(key).isList()) {
          event.put(key,
              response.getAsPlcValue()
                  .getValue(key)
                  .getList().stream()
                  .map(PlcValue::getObject)
                  .toList()
                  .toArray());
        } else {
          event.put(key, response.getObject(key));
        }
      }
    }
    return event;
  }

  /**
   * Returns the configured tags the response has no value for, with their response codes,
   * sorted by tag name. Tags missing from the response count as {@code INTERNAL_ERROR}.
   */
  public Map<String, PlcResponseCode> failedTags(PlcReadResponse response) {
    var failed = new TreeMap<String, PlcResponseCode>();
    for (String key : nodes.keySet()) {
      var code = response.getResponseCode(key);
      if (code != PlcResponseCode.OK) {
        failed.put(key, code == null ? PlcResponseCode.INTERNAL_ERROR : code);
      }
    }
    return failed;
  }

  public boolean allTagsFailed(Map<String, PlcResponseCode> failedTags) {
    return !nodes.isEmpty() && failedTags.size() == nodes.size();
  }

  /**
   * Summarizes failed tags by response code, e.g. {@code INTERNAL_ERROR: tag1, tag2 (+3 more)}.
   */
  public static String describe(Map<String, PlcResponseCode> failedTags) {
    var byCode = new TreeMap<String, List<String>>();
    failedTags.forEach((tag, code) -> byCode.computeIfAbsent(code.name(), c -> new ArrayList<>()).add(tag));
    return byCode.entrySet().stream()
        .map(entry -> {
          var tags = entry.getValue();
          var listed = String.join(", ", tags.subList(0, Math.min(tags.size(), MAX_LISTED_TAGS)));
          var more = tags.size() > MAX_LISTED_TAGS ? " (+" + (tags.size() - MAX_LISTED_TAGS) + " more)" : "";
          return entry.getKey() + ": " + listed + more;
        })
        .collect(Collectors.joining("; "));
  }
}
