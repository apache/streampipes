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

package org.apache.streampipes.manager.matching.v2.pipeline;

import org.apache.streampipes.model.pipeline.PipelineElementValidationInfo;
import org.apache.streampipes.model.pipeline.ValidationInfoLevel;
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.sdk.StaticProperties;
import org.apache.streampipes.sdk.helpers.Alternatives;
import org.apache.streampipes.sdk.helpers.Labels;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CheckCompletedVisitorTest {

  @ParameterizedTest
  @ValueSource(strings = {"0", "-1", "1.5", "2147483648", "text", "", "NaN", "Infinity"})
  void rejectsInvalidSizesOnlyInTheSelectedWindow(String value) {
    var size = StaticProperties.integerFreeTextProperty(Labels.withId("size"), 1, null);
    size.setValue(value);
    var length = Alternatives.from(Labels.withId("length"), size, true);
    var time = Alternatives.from(Labels.withId("time"), false);
    var windows = StaticProperties.alternatives(Labels.withId("windows"), length, time);

    var errors = validate(windows);
    assertEquals(1, errors.size());
    assertEquals(ValidationInfoLevel.ERROR, errors.getFirst().getLevel());
    assertTrue(errors.getFirst().getMessage().contains("size"));

    length.setSelected(false);
    time.setSelected(true);
    assertTrue(validate(windows).isEmpty());
  }

  @Test
  void acceptsInclusiveBoundsAndReportsTheViolatedLimit() {
    var property = StaticProperties.doubleFreeTextProperty(Labels.withId("weight"), -0.5, 0.0);
    property.setValue("-0.5");
    assertTrue(validate(property).isEmpty());
    property.setValue("0");
    assertTrue(validate(property).isEmpty());
    property.setValue("-0.6");
    assertTrue(validate(property).getFirst().getMessage().contains("at least -0.5"));
    property.setValue("0.1");
    assertTrue(validate(property).getFirst().getMessage().contains("at most 0.0"));
  }

  @Test
  void validatesOnlyPresentOptionalValues() {
    var property = StaticProperties.doubleFreeTextProperty(Labels.withId("offset"), null, 0.0);
    property.setOptional(true);
    assertTrue(validate(property).isEmpty());
    property.setValue("");
    assertTrue(validate(property).isEmpty());
    property.setValue("-100");
    assertTrue(validate(property).isEmpty());
    property.setValue("Infinity");
    assertEquals(1, validate(property).size());
    property.setValue("1");
    assertEquals(1, validate(property).size());
  }

  @Test
  void keepsLegacyPropertiesUnboundedAndHonorsIgnoredValidation() {
    var unbounded = StaticProperties.integerFreeTextProperty(Labels.withId("offset"), -1);
    var bounded = StaticProperties.integerFreeTextProperty(Labels.withId("size"), 1, null);
    assertTrue(validate(unbounded).isEmpty());
    assertEquals(1, validate(bounded).size());
    bounded.setValue("1");
    assertTrue(validate(bounded).isEmpty());

    var ignored = new CheckCompletedVisitor(true);
    bounded.setValue("0");
    bounded.accept(ignored);
    assertTrue(ignored.getValidationInfos().isEmpty());
  }

  private List<PipelineElementValidationInfo> validate(StaticProperty property) {
    var visitor = new CheckCompletedVisitor();
    property.accept(visitor);
    return visitor.getValidationInfos();
  }
}
