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

package org.apache.streampipes.manager.pipeline.compact;

import org.apache.streampipes.manager.matching.v2.pipeline.CheckCompletedVisitor;
import org.apache.streampipes.manager.pipeline.compact.generation.CompactPipelineConverter;
import org.apache.streampipes.manager.pipeline.compact.generation.DataSinkPipelineElementGenerator;
import org.apache.streampipes.manager.pipeline.compact.generation.InvocablePipelineElementGenerator;
import org.apache.streampipes.manager.template.instances.PersistDatasetPipelineTemplate;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.compact.CompactPipelineElement;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticProperty;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatasetSinkCompactPipelineTest {

  @Test
  void persistTemplateWithoutDatasetIdCreatesACompleteUnboundSink() {
    var templateSink = new PersistDatasetPipelineTemplate().getTemplate().getPipeline().get(0);
    var configuration = new ArrayList<>(templateSink.configuration());
    configuration.add(Map.of(PersistDatasetPipelineTemplate.DATASET_MEASUREMENT_FIELD, "machine data"));

    var sink = generate(withConfiguration(templateSink, configuration));

    assertEquals(Optional.of("machine data"), DatasetSinkBinding.getDatasetName(sink));
    assertEquals(Optional.empty(), DatasetSinkBinding.getDatasetId(sink));
    assertComplete(sink);
  }

  @Test
  void unboundSinkStaysUnboundWhenConvertedToACompactPipelineAndBack() {
    var sink = datasetSinkDescription();
    DatasetSinkBinding.setDatasetName(sink, "machine data");

    var restored = generate(compactElement(new CompactPipelineConverter().getConfig(sink.getStaticProperties())));

    assertEquals(Optional.of("machine data"), DatasetSinkBinding.getDatasetName(restored));
    assertEquals(Optional.empty(), DatasetSinkBinding.getDatasetId(restored));
  }

  @Test
  void boundSinkKeepsItsBindingWhenConvertedToACompactPipelineAndBack() {
    var sink = datasetSinkDescription();
    DatasetSinkBinding.setDatasetName(sink, "machine data");
    DatasetSinkBinding.setDatasetId(sink, "dataset-id");

    var restored = generate(compactElement(new CompactPipelineConverter().getConfig(sink.getStaticProperties())));

    assertEquals(Optional.of("dataset-id"), DatasetSinkBinding.getDatasetId(restored));
  }

  private DataSinkInvocation generate(CompactPipelineElement compactElement) {
    return new DataSinkPipelineElementGenerator(new InvocablePipelineElementGenerator<>())
        .generate(datasetSinkDescription(), compactElement);
  }

  private void assertComplete(DataSinkInvocation sink) {
    var visitor = new CheckCompletedVisitor();
    sink.getStaticProperties().forEach(property -> property.accept(visitor));
    assertTrue(visitor.getValidationInfos().isEmpty());
  }

  private CompactPipelineElement compactElement(List<Map<String, Object>> configuration) {
    return withConfiguration(new PersistDatasetPipelineTemplate().getTemplate().getPipeline().get(0), configuration);
  }

  private CompactPipelineElement withConfiguration(CompactPipelineElement element,
                                                   List<Map<String, Object>> configuration) {
    return new CompactPipelineElement(
        element.type(), element.ref(), element.id(), element.connectedTo(), configuration, element.output());
  }

  private DataSinkInvocation datasetSinkDescription() {
    var sink = new DataSinkInvocation();
    sink.setAppId(DatasetSinkBinding.APP_ID);
    sink.setStreamRequirements(new ArrayList<>());
    var properties = new ArrayList<StaticProperty>();
    properties.add(new FreeTextStaticProperty(DatasetSinkBinding.DATASET_NAME_KEY, "Identifier", ""));
    sink.setStaticProperties(properties);
    DatasetSinkBinding.ensureDatasetIdProperty(sink);
    return sink;
  }
}
