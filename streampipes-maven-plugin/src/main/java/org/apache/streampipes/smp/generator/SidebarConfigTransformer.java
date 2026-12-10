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

package org.apache.streampipes.smp.generator;

import org.apache.streampipes.smp.constants.PeType;
import org.apache.streampipes.smp.model.AssetModel;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.util.List;

final class SidebarConfigTransformer {

  private static final String DOCUMENTATION_SECTION = "documentation";
  private static final int EXTENSIONS_SECTION_INDEX = 7;

  private SidebarConfigTransformer() {
  }

  static String replaceExtensionItems(String sidebar, List<AssetModel> assetModels) {
    Gson gson = new GsonBuilder().setPrettyPrinting().create();
    var existingSidebarJson = JsonParser.parseString(sidebar);

    JsonArray pipelineElements = new JsonArray();

    pipelineElements.add(makeItems(PeType.ADAPTER, "Adapters", assetModels));
    pipelineElements.add(makeItems(PeType.PROCESSOR, "Data Processors", assetModels));
    pipelineElements.add(makeItems(PeType.SINK, "Data Sinks", assetModels));

    var section = existingSidebarJson
        .getAsJsonObject()
        .get(DOCUMENTATION_SECTION)
        .getAsJsonArray()
        .get(EXTENSIONS_SECTION_INDEX)
        .getAsJsonObject();

    section.add("items", pipelineElements);

    return gson.toJson(existingSidebarJson);
  }

  private static JsonObject makeItems(PeType type, String typeName, List<AssetModel> assetModels) {
    var obj = new JsonObject();
    var peJsonArray = new JsonArray();
    obj.add("type", new JsonPrimitive("category"));
    obj.add("label", new JsonPrimitive(typeName));

    assetModels
        .stream()
        .filter(am -> am.getPeType() == type)
        .forEach(am -> {
          peJsonArray.add(new JsonPrimitive("pe/" + am.getAppId()));
        });

    obj.add("items", peJsonArray);
    return obj;
  }
}
