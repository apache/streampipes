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

package org.apache.streampipes.connect.management.compact;

import org.apache.streampipes.manager.pipeline.compact.generation.PipelineElementConfigurationStep;
import org.apache.streampipes.manager.template.PipelineElementTemplateVisitor;
import org.apache.streampipes.manager.template.instances.PersistDatasetPipelineTemplate;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.compact.CompactPipelineElement;
import org.apache.streampipes.model.schema.EventProperty;
import org.apache.streampipes.model.schema.EventPropertyPrimitive;
import org.apache.streampipes.model.schema.PropertyScope;
import org.apache.streampipes.model.staticproperty.MappingPropertyUnary;
import org.apache.streampipes.model.template.CompactPipelineTemplate;
import org.apache.streampipes.storage.api.pipeline.IPipelineElementDescriptionStorage;
import org.apache.streampipes.vocabulary.SO;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.apache.streampipes.manager.template.instances.PersistDatasetPipelineTemplate.DATASET_DIMENSIONS_FIELD;
import static org.apache.streampipes.manager.template.instances.PersistDatasetPipelineTemplate.DATASET_MEASUREMENT_FIELD;
import static org.apache.streampipes.manager.template.instances.PersistDatasetPipelineTemplate.DATASET_TIMESTAMP_FIELD;

public class PersistPipelineHandler {

  private final IPipelineElementDescriptionStorage descriptions;

  public PersistPipelineHandler(IPipelineElementDescriptionStorage descriptions) {
    this.descriptions = descriptions;
  }

  /** The editor supplies the adapter name only for a newly selected sink. */
  public static void applyDatasetDefaults(DataSinkInvocation sink, String adapterName) {
    if (adapterName == null || !DatasetSinkBinding.isDatasetSink(sink)) {
      return;
    }
    DatasetSinkBinding.setDatasetName(sink, adapterName);
    var defaults = new PipelineElementTemplateVisitor(PersistDatasetPipelineTemplate.DEFAULT_SETTINGS);
    for (var property : sink.getStaticProperties()) {
      property.accept(defaults);
      if (property instanceof MappingPropertyUnary timestamp && DATASET_TIMESTAMP_FIELD.equals(property.getInternalName())
          && !timestamp.getMapsFromOptions().isEmpty()) {
        timestamp.setSelectedProperty(timestamp.getMapsFromOptions().getFirst());
      }
    }
  }

  public DataSinkInvocation configure(AdapterDescription adapter, String datasetName,
                                   CompactPipelineTemplate configuration) {
    if (configuration == null || configuration.getPipeline().isEmpty()) {
      throw new IllegalArgumentException("Data Lake persistence template is missing");
    }
    var template = configuration.getPipeline().getFirst();
    var config = new ArrayList<>(template.configuration());
    config.addAll(List.of(
        Map.of(DATASET_MEASUREMENT_FIELD, datasetName == null || datasetName.isBlank() ? adapter.getName() : datasetName),
        Map.of(DATASET_TIMESTAMP_FIELD, "s0::" + getTimestampField(adapter)),
        Map.of(DATASET_DIMENSIONS_FIELD, getDimensions(adapter))
    ));
    var element = new CompactPipelineElement("sink", template.ref(), template.id(),
        template.connectedTo(), config, null);
    return new PipelineElementConfigurationStep(descriptions).makeSink(element);
  }

  private List<String> getDimensions(AdapterDescription adapterDescription) {
    return adapterDescription.getEventSchema().getEventProperties()
        .stream()
        .filter(ep -> ep.getPropertyScope().equalsIgnoreCase(PropertyScope.DIMENSION_PROPERTY.name()))
        .map(EventProperty::getRuntimeName)
        .toList();
  }

  private String getTimestampField(AdapterDescription adapterDescription) {
    return adapterDescription
        .getDataStream()
        .getEventSchema()
        .getEventProperties()
        .stream()
        .filter(ep -> ep instanceof EventPropertyPrimitive)
        .map(ep -> (EventPropertyPrimitive) ep)
        .filter(ep -> hasTimestampType(ep.getSemanticType()))
        .map(EventProperty::getRuntimeName)
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Could not find timestamp field in schema"));
  }

  private boolean hasTimestampType(String semanticType) {
    return SO.DATE_TIME.equalsIgnoreCase(semanticType);
  }
}
