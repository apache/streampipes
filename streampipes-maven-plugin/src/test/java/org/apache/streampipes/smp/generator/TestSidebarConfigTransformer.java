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

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TestSidebarConfigTransformer {

  private static final String SIDEBAR = """
      {
        "documentation": [
          "intro", "setup", "configuration", "usage", "concepts", "tutorials", "reference",
          {"type": "category", "label": "Extensions Reference", "items": ["old-entry"], "collapsed": false},
          "appendix"
        ],
        "contribute": ["development"]
      }
      """;

  @Test
  void replacesOnlyExtensionItemsAndPreservesInputOrderWithinEachCategory() {
    var assets = List.of(
        new AssetModel("processor-z", PeType.PROCESSOR),
        new AssetModel("adapter", PeType.ADAPTER),
        new AssetModel("sink", PeType.SINK),
        new AssetModel("processor-a", PeType.PROCESSOR)
    );

    assertSidebar(assets, """
        [
          {"type": "category", "label": "Adapters", "items": ["pe/adapter"]},
          {"type": "category", "label": "Data Processors", "items": ["pe/processor-z", "pe/processor-a"]},
          {"type": "category", "label": "Data Sinks", "items": ["pe/sink"]}
        ]
        """);
  }

  @Test
  void keepsAllCategoriesWhenThereAreNoAssets() {
    assertSidebar(List.of(), """
        [
          {"type": "category", "label": "Adapters", "items": []},
          {"type": "category", "label": "Data Processors", "items": []},
          {"type": "category", "label": "Data Sinks", "items": []}
        ]
        """);
  }

  private void assertSidebar(List<AssetModel> assets, String expectedItems) {
    JsonObject expected = JsonParser.parseString(SIDEBAR).getAsJsonObject();
    expected.getAsJsonArray("documentation")
        .get(7)
        .getAsJsonObject()
        .add("items", JsonParser.parseString(expectedItems));

    String expectedOutput = new GsonBuilder().setPrettyPrinting().create().toJson(expected);
    assertEquals(expectedOutput, SidebarConfigTransformer.replaceExtensionItems(SIDEBAR, assets));
  }
}
