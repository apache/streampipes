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

package org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The SunSpec model definitions this adapter can decode.
 *
 * <p>The definitions are the official JSON files of the SunSpec models repository
 * (https://github.com/sunspec/models, Apache License 2.0), bundled under
 * {@code sunspec/models/model_<id>.json}.</p>
 */
public class SunSpecModelRepository {

  public static final List<Integer> SUPPORTED_MODEL_IDS = List.of(
      1, 101, 102, 103, 111, 112, 113, 120, 124, 160, 201, 202, 203, 204, 211, 212, 213, 214
  );

  private static final String RESOURCE_PATTERN = "sunspec/models/model_%d.json";

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private final Map<Integer, SunSpecModelDefinition> models;

  public SunSpecModelRepository(Map<Integer, SunSpecModelDefinition> models) {
    this.models = Collections.unmodifiableMap(new LinkedHashMap<>(models));
  }

  /**
   * @return the repository with all bundled model definitions, loaded once
   */
  public static SunSpecModelRepository getDefault() {
    return Holder.INSTANCE;
  }

  public Optional<SunSpecModelDefinition> find(int modelId) {
    return Optional.ofNullable(models.get(modelId));
  }

  public boolean supports(int modelId) {
    return models.containsKey(modelId);
  }

  /**
   * The prefix of the event fields of a model. Models of the same kind share a prefix, so that,
   * for example, an integer and a float inverter model both produce {@code inverter_W}.
   */
  public static String fieldPrefix(int modelId, String modelName) {
    if (modelId == 1) {
      return "common";
    } else if ((modelId >= 101 && modelId <= 103) || (modelId >= 111 && modelId <= 113)) {
      return "inverter";
    } else if (modelId == 120) {
      return "nameplate";
    } else if (modelId == 124) {
      return "storage";
    } else if (modelId == 160) {
      return "mppt";
    } else if ((modelId >= 201 && modelId <= 204) || (modelId >= 211 && modelId <= 214)) {
      return "meter";
    } else {
      return modelName != null ? modelName : "model_" + modelId;
    }
  }

  public static SunSpecModelDefinition parse(InputStream json) throws IOException {
    var root = MAPPER.readTree(json);
    return new SunSpecModelDefinition(root.path("id").asInt(), parseGroup(root.path("group")));
  }

  private static SunSpecGroup parseGroup(JsonNode node) {
    var points = new ArrayList<SunSpecPoint>();
    node.path("points").forEach(p -> points.add(parsePoint(p)));
    var groups = new ArrayList<SunSpecGroup>();
    node.path("groups").forEach(g -> groups.add(parseGroup(g)));
    return new SunSpecGroup(
        node.path("name").asText(),
        textOrNull(node, "label"),
        List.copyOf(points),
        List.copyOf(groups),
        textOrNull(node, "count")
    );
  }

  private static SunSpecPoint parsePoint(JsonNode node) {
    var symbols = new LinkedHashMap<Long, String>();
    node.path("symbols").forEach(s -> symbols.put(s.path("value").asLong(), s.path("name").asText()));
    return new SunSpecPoint(
        node.path("name").asText(),
        textOrNull(node, "label"),
        SunSpecPointType.fromTypeName(node.path("type").asText()).orElse(null),
        node.path("size").asInt(1),
        textOrNull(node, "sf"),
        textOrNull(node, "units"),
        Collections.unmodifiableMap(symbols)
    );
  }

  private static String textOrNull(JsonNode node, String field) {
    var value = node.get(field);
    return value == null || value.isNull() ? null : value.asText();
  }

  private static final class Holder {
    private static final SunSpecModelRepository INSTANCE = loadBundled();

    private static SunSpecModelRepository loadBundled() {
      var models = new LinkedHashMap<Integer, SunSpecModelDefinition>();
      var classLoader = SunSpecModelRepository.class.getClassLoader();
      for (int id : SUPPORTED_MODEL_IDS) {
        var resource = String.format(RESOURCE_PATTERN, id);
        try (var in = classLoader.getResourceAsStream(resource)) {
          if (in == null) {
            throw new IllegalStateException("Missing SunSpec model definition " + resource);
          }
          models.put(id, parse(in));
        } catch (IOException e) {
          throw new UncheckedIOException("Could not read SunSpec model definition " + resource, e);
        }
      }
      return new SunSpecModelRepository(models);
    }
  }
}
