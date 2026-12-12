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
package org.apache.streampipes.dataexplorer.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MeasureNameRulesTest {

  @Test
  void influxDbReplacesOnlyItsForbiddenCharacters() {
    assertEquals("line_1_flow-rate x", MeasureNameRules.influxDb("line/1?flow-rate x"));
  }

  @Test
  void iotDbKeepsOnlyWordAndCjkCharacters() {
    assertEquals("line_1_flow_rate_x_温度", MeasureNameRules.iotDb("line/1?flow-rate x.温度"));
  }

  @Test
  void picksTheRuleOfTheConfiguredStorage() {
    assertEquals("flow_rate", MeasureNameRules.forStorage(MeasureNameRules.IOT_DB).apply("flow-rate"));
    assertEquals("flow-rate", MeasureNameRules.forStorage(MeasureNameRules.INFLUX_DB).apply("flow-rate"));
    assertEquals("flow-rate", MeasureNameRules.forStorage("unknown").apply("flow-rate"));
  }
}
