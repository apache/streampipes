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

import org.apache.streampipes.smp.model.AssetModel;

import org.apache.http.client.fluent.Request;
import org.apache.maven.plugin.logging.Log;

import java.io.IOException;
import java.util.List;

public class SidebarConfigGenerator {

  private static final String ExistingSidebarsUrl =
      "https://raw.githubusercontent.com/apache/streampipes-website/dev/website-v2/sidebars.json";

  private final List<AssetModel> assetModels;
  private final Log log;

  public SidebarConfigGenerator(Log log,
                                List<AssetModel> assetModels) {
    this.log = log;
    this.assetModels = assetModels;
  }

  public String generate() throws IOException {
    log.info("Downloading existing sidebar from Git repo");
    var existingSidebar = loadExistingSidebar();
    log.info("Sidebar download successful");
    return SidebarConfigTransformer.replaceExtensionItems(existingSidebar, assetModels);
  }

  private String loadExistingSidebar() throws IOException {
    return Request
        .Get(ExistingSidebarsUrl)
        .execute()
        .returnContent()
        .asString();
  }
}
