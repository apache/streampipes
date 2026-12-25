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

package org.apache.streampipes.processors.filters.jvm.processor.limit;

import org.apache.streampipes.model.graph.DataProcessorInvocation;
import org.apache.streampipes.processors.filters.jvm.FilterExtensionModuleExport;
import org.apache.streampipes.sdk.StaticProperties;
import org.apache.streampipes.sdk.helpers.Alternatives;
import org.apache.streampipes.sdk.helpers.Labels;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitProcessorMigrationV1Test {

  @Test
  void registersMigrationFromTheOriginalVersionToTheNewDeclaration() {
    var description = new RateLimitProcessor().declareConfig().getDescription();
    var config = new FilterExtensionModuleExport().migrators().stream()
        .filter(RateLimitProcessorMigrationV1.class::isInstance)
        .findFirst().orElseThrow().config();

    assertEquals(description.getAppId(), config.targetAppId());
    assertEquals(0, config.fromVersion());
    assertEquals(1, config.toVersion());
    assertEquals(description.getVersion(), config.toVersion());
  }

  @Test
  void restoresBothBoundsWithoutChangingTheSelectedWindowOrItsValue() {
    var time = StaticProperties.integerFreeTextProperty(Labels.withId("time-window-size"), -8);
    var length = StaticProperties.integerFreeTextProperty(Labels.withId("length-window-size"), 5);
    var cron = StaticProperties.stringFreeTextProperty(Labels.withId("cron-window-expr"), "0 * * ? * *");
    var timeWindow = Alternatives.from(Labels.withId("time-window"), time, true);
    var lengthWindow = Alternatives.from(Labels.withId("length-window"), length, false);
    var processor = new DataProcessorInvocation();
    processor.setStaticProperties(List.of(StaticProperties.alternatives(Labels.withId("window-type"),
        timeWindow, lengthWindow, Alternatives.from(Labels.withId("cron-window"), cron))));

    var migration = new RateLimitProcessorMigrationV1();
    var result = migration.migrate(processor, null);
    assertTrue(result.success());
    assertTrue(migration.migrate(result.element(), null).success());

    assertEquals(1.0, time.getMinValue());
    assertEquals(1.0, length.getMinValue());
    assertEquals("-8", time.getValue());
    assertEquals("5", length.getValue());
    assertTrue(timeWindow.getSelected());
    assertFalse(lengthWindow.getSelected());
    assertNull(cron.getMinValue());
    assertEquals("0 * * ? * *", cron.getValue());
  }
}
