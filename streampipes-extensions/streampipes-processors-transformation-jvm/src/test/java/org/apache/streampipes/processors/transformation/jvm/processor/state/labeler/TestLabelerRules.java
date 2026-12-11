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


package org.apache.streampipes.processors.transformation.jvm.processor.state.labeler;

import org.apache.streampipes.processors.transformation.jvm.processor.state.labeler.buffer.StateBufferLabelerProcessor;
import org.apache.streampipes.processors.transformation.jvm.processor.state.labeler.number.NumberLabelerProcessor;
import org.apache.streampipes.test.executors.ProcessingElementTestExecutor;
import org.apache.streampipes.test.executors.TestConfiguration;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.apache.streampipes.processors.transformation.jvm.processor.state.StateUtils.COMPARATOR_ID;
import static org.apache.streampipes.processors.transformation.jvm.processor.state.StateUtils.LABEL_COLLECTION_ID;
import static org.apache.streampipes.processors.transformation.jvm.processor.state.StateUtils.LABEL_NAME;
import static org.apache.streampipes.processors.transformation.jvm.processor.state.StateUtils.LABEL_STRING_ID;
import static org.apache.streampipes.processors.transformation.jvm.processor.state.StateUtils.NUMBER_VALUE_ID;

class TestLabelerRules {

  private static final String LABEL = "quality";
  private static final List<Map<String, Object>> RULES = List.of(
      Map.of(COMPARATOR_ID, ">=", NUMBER_VALUE_ID, "5.0", LABEL_STRING_ID, "first"),
      Map.of(COMPARATOR_ID, "==", NUMBER_VALUE_ID, "10.0", LABEL_STRING_ID, "second")
  );

  @Test
  void labelsNumberUsingTheFirstMatchAndForwardsUnmatchedEventsUnchanged() {
    var configuration = Map.<String, Object>of(
        NumberLabelerProcessor.SENSOR_VALUE_ID, "s0::reading",
        LABEL_NAME, LABEL,
        LABEL_COLLECTION_ID, RULES
    );

    var unmatched = new HashMap<String, Object>(Map.of("reading", 1.0));
    unmatched.put(LABEL, null);

    new ProcessingElementTestExecutor(new NumberLabelerProcessor(),
        new TestConfiguration(configuration, List.of("s0")))
        .run(
            List.of(Map.of("reading", 10.0), Map.of("reading", 1.0)),
            List.of(Map.of("reading", 10.0, LABEL, "first"), unmatched)
        );
  }

  @Test
  void labelsBufferedAverageUsingTheFirstMatchForTheSelectedStateOnly() {
    var configuration = Map.<String, Object>of(
        StateBufferLabelerProcessor.SENSOR_VALUE_ID, "s0::readings",
        StateBufferLabelerProcessor.STATE_FIELD_ID, "s0::states",
        StateBufferLabelerProcessor.STATE_FILTER_ID, "ready",
        StateBufferLabelerProcessor.OPERATIONS_ID, StateBufferLabelerProcessor.AVERAGE,
        LABEL_NAME, LABEL,
        LABEL_COLLECTION_ID, RULES
    );

    new ProcessingElementTestExecutor(new StateBufferLabelerProcessor(),
        new TestConfiguration(configuration, List.of("s0")))
        .run(
            List.of(
                Map.of("readings", List.of(8.0, 12.0), "states", List.of("ready")),
                Map.of("readings", List.of(8.0, 12.0), "states", List.of("idle"))
            ),
            List.of(Map.of("readings", List.of(8.0, 12.0), "states", List.of("ready"), LABEL, "first"))
        );
  }
}
