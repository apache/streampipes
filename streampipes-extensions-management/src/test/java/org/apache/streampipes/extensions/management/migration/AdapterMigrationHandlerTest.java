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

package org.apache.streampipes.extensions.management.migration;

import org.apache.streampipes.extensions.api.assets.AssetResolver;
import org.apache.streampipes.extensions.api.connect.IAdapterConfiguration;
import org.apache.streampipes.extensions.api.connect.StreamPipesAdapter;
import org.apache.streampipes.extensions.api.migration.IAdapterMigrator;
import org.apache.streampipes.extensions.management.init.DeclarersSingleton;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTagPrefix;
import org.apache.streampipes.model.migration.MigrationResult;
import org.apache.streampipes.model.migration.ModelMigratorConfig;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdapterMigrationHandlerTest {

  // no resource folder with this name exists, so only the declared resolver can find labels
  private static final String APP_ID = "org.apache.streampipes.test.migration.custom-assets";
  private static final String CONFIG_NAME = "host";
  private static final String LABEL = "Host from declared resolver";

  @Test
  void migratedLabelsUseAssetResolverOfDeclaredAdapter() throws IOException {
    registerAdapterWithCustomAssetResolver();
    var element = makeAdapterDescription();
    var migrator = mock(IAdapterMigrator.class);
    when(migrator.migrate(any(), any())).thenReturn(MigrationResult.success(element));
    when(migrator.config()).thenReturn(new ModelMigratorConfig(APP_ID, SpServiceTagPrefix.ADAPTER, 0, 1));

    var result = new AdapterMigrationHandler().executeMigration(migrator, element);

    assertTrue(result.success());
    assertEquals(LABEL, result.element().getConfig().getFirst().getLabel());
  }

  private void registerAdapterWithCustomAssetResolver() throws IOException {
    var properties = new Properties();
    properties.setProperty(CONFIG_NAME + ".title", LABEL);
    var assetResolver = mock(AssetResolver.class);
    when(assetResolver.getLocale("strings.en")).thenReturn(properties);

    var configuration = mock(IAdapterConfiguration.class);
    when(configuration.getAdapterDescription()).thenReturn(makeAdapterDescription());
    when(configuration.getAssetResolver()).thenReturn(assetResolver);
    var adapter = mock(StreamPipesAdapter.class);
    when(adapter.declareConfig()).thenReturn(configuration);

    DeclarersSingleton.getInstance().setAdapters(List.of(adapter));
  }

  private AdapterDescription makeAdapterDescription() {
    var description = new AdapterDescription();
    description.setAppId(APP_ID);
    description.setIncludesLocales(true);
    description.setIncludedLocales(List.of("strings.en"));
    description.setConfig(List.of(new FreeTextStaticProperty(CONFIG_NAME, "", "")));
    return description;
  }
}
