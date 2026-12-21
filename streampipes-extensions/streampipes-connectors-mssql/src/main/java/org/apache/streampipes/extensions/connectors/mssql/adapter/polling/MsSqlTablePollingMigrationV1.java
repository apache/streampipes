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

package org.apache.streampipes.extensions.connectors.mssql.adapter.polling;

import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;
import org.apache.streampipes.extensions.api.migration.IAdapterMigrator;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTagPrefix;
import org.apache.streampipes.model.migration.MigrationResult;
import org.apache.streampipes.model.migration.ModelMigratorConfig;
import org.apache.streampipes.model.staticproperty.CollectionStaticProperty;
import org.apache.streampipes.sdk.StaticProperties;
import org.apache.streampipes.sdk.helpers.Labels;

import java.util.ArrayList;

public class MsSqlTablePollingMigrationV1 implements IAdapterMigrator {

  @Override
  public ModelMigratorConfig config() {
    return new ModelMigratorConfig(MsSqlTablePollingAdapter.ID, SpServiceTagPrefix.ADAPTER, 0, 1);
  }

  @Override
  public MigrationResult<AdapterDescription> migrate(AdapterDescription element, IStaticPropertyExtractor extractor) {
    var properties = element.getConfig();
    var names = properties.stream().map(property -> property.getInternalName()).toList();
    if (!names.contains(MsSqlTablePollingConfig.TIE_BREAKERS_KEY)) {
      var label = Labels.withId(MsSqlTablePollingConfig.TIE_BREAKERS_KEY);
      var collection = new CollectionStaticProperty(label.getInternalId(), label.getLabel(), label.getDescription(),
          StaticProperties.stringFreeTextProperty(Labels.withId("tie-breaker-column")));
      collection.setMembers(new ArrayList<>());
      properties.add(names.indexOf(MsSqlTablePollingConfig.SEQUENCE_COLUMN_KEY) + 1, collection);
    }
    return MigrationResult.success(element);
  }
}
