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

package org.apache.streampipes.resource.management.topology;

import org.apache.streampipes.model.assets.SpAsset;
import org.apache.streampipes.model.assets.SpAssetModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Maps linked resource ids to the assets they belong to, including all parent assets, so that
 * filtering by an asset also returns the resources of its child assets.
 */
public class AssetIndex {

  private final Map<String, Set<String>> assetIdsByResourceId = new HashMap<>();

  public AssetIndex(List<SpAssetModel> assets) {
    if (assets != null) {
      for (var asset : assets) {
        var ancestors = new ArrayList<String>();
        addIfPresent(ancestors, asset.getElementId());
        walk(asset, ancestors);
      }
    }
  }

  public List<String> assetIdsOf(String resourceId) {
    return resourceId == null ? List.of() : List.copyOf(assetIdsByResourceId.getOrDefault(resourceId, Set.of()));
  }

  private void walk(SpAsset asset, List<String> ancestors) {
    var path = new ArrayList<>(ancestors);
    addIfPresent(path, asset.getAssetId());
    if (asset.getAssetLinks() != null) {
      asset.getAssetLinks().forEach(link -> {
        if (link.getResourceId() != null) {
          assetIdsByResourceId.computeIfAbsent(link.getResourceId(), id -> new LinkedHashSet<>()).addAll(path);
        }
      });
    }
    if (asset.getAssets() != null) {
      asset.getAssets().forEach(child -> walk(child, path));
    }
  }

  private static void addIfPresent(List<String> ids, String id) {
    if (id != null && !ids.contains(id)) {
      ids.add(id);
    }
  }
}
