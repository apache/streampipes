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

package org.apache.streampipes.processors.transformation.jvm.processor.state.labeler.buffer;

import org.apache.streampipes.extensions.api.pe.IStreamPipesDataProcessor;
import org.apache.streampipes.extensions.api.pe.config.IDataProcessorConfiguration;
import org.apache.streampipes.extensions.api.pe.context.EventProcessorRuntimeContext;
import org.apache.streampipes.extensions.api.pe.param.IDataProcessorParameters;
import org.apache.streampipes.extensions.api.pe.routing.SpOutputCollector;
import org.apache.streampipes.extensions.api.runtime.ResolvesContainerProvidedOutputStrategy;
import org.apache.streampipes.model.DataProcessorType;
import org.apache.streampipes.model.extensions.ExtensionAssetType;
import org.apache.streampipes.model.graph.DataProcessorInvocation;
import org.apache.streampipes.model.runtime.Event;
import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.model.schema.PropertyScope;
import org.apache.streampipes.processors.transformation.jvm.processor.state.labeler.LabelerUtils;
import org.apache.streampipes.processors.transformation.jvm.processor.state.labeler.model.Statement;
import org.apache.streampipes.processors.transformation.jvm.processor.state.labeler.model.StatementUtils;
import org.apache.streampipes.sdk.StaticProperties;
import org.apache.streampipes.sdk.builder.ProcessingElementBuilder;
import org.apache.streampipes.sdk.builder.StreamRequirementsBuilder;
import org.apache.streampipes.sdk.builder.processor.DataProcessorConfiguration;
import org.apache.streampipes.sdk.extractor.ProcessingElementParameterExtractor;
import org.apache.streampipes.sdk.helpers.EpProperties;
import org.apache.streampipes.sdk.helpers.EpRequirements;
import org.apache.streampipes.sdk.helpers.Labels;
import org.apache.streampipes.sdk.helpers.Locales;
import org.apache.streampipes.sdk.helpers.Options;
import org.apache.streampipes.sdk.helpers.OutputStrategies;
import org.apache.streampipes.vocabulary.SPSensor;

import java.util.DoubleSummaryStatistics;
import java.util.List;

import static org.apache.streampipes.processors.transformation.jvm.processor.state.StateUtils.COMPARATOR_ID;
import static org.apache.streampipes.processors.transformation.jvm.processor.state.StateUtils.LABEL_COLLECTION_ID;
import static org.apache.streampipes.processors.transformation.jvm.processor.state.StateUtils.LABEL_NAME;
import static org.apache.streampipes.processors.transformation.jvm.processor.state.StateUtils.LABEL_STRING_ID;
import static org.apache.streampipes.processors.transformation.jvm.processor.state.StateUtils.NUMBER_VALUE_ID;
import static org.apache.streampipes.processors.transformation.jvm.processor.state.StateUtils.getComparators;
import static org.apache.streampipes.processors.transformation.jvm.processor.state.StateUtils.getLabelName;
import static org.apache.streampipes.processors.transformation.jvm.processor.state.StateUtils.getLabelStrings;
import static org.apache.streampipes.processors.transformation.jvm.processor.state.StateUtils.getNumberValues;

public class StateBufferLabelerProcessor implements IStreamPipesDataProcessor,
    ResolvesContainerProvidedOutputStrategy<DataProcessorInvocation, ProcessingElementParameterExtractor> {

  public static final String STATE_FILTER_ID = "stateFilterId";
  public static final String STATE_FIELD_ID = "stateFieldId";
  public static final String OPERATIONS_ID = "operationsId";
  public static final String SENSOR_VALUE_ID = "sensorValueId";

  public static final String LABEL = "label";

  public static final String MINIMUM = "minimum";
  public static final String MAXIMUM = "maximum";
  public static final String AVERAGE = "average";

  private String sensorListValueProperty;
  private String stateProperty;
  private String stateFilter;
  private String selectedOperation;
  private String labelName;
  private List<Statement> statements;

  @Override
  public IDataProcessorConfiguration declareConfig() {
    return DataProcessorConfiguration.create(
        StateBufferLabelerProcessor::new,
        ProcessingElementBuilder
            .create("org.apache.streampipes.processors.transformation.jvm.processor.state.labeler.buffer", 0)
            .category(DataProcessorType.STRING_OPERATOR)
            .withLocales(Locales.EN)
            .withAssets(ExtensionAssetType.DOCUMENTATION, ExtensionAssetType.ICON)
            .requiredStream(StreamRequirementsBuilder.create()
                .requiredPropertyWithUnaryMapping(
                    EpRequirements.listRequirement(),
                    Labels.withId(SENSOR_VALUE_ID),
                    PropertyScope.NONE)
                .requiredPropertyWithUnaryMapping(
                    EpRequirements.semanticTypeReqList(SPSensor.STATE),
                    Labels.withId(STATE_FIELD_ID),
                    PropertyScope.NONE)
                .build())
            .requiredTextParameter(Labels.withId(LABEL_NAME))
            .requiredTextParameter(Labels.withId(STATE_FILTER_ID))
            .requiredSingleValueSelection(Labels.withId(OPERATIONS_ID),
                Options.from(MINIMUM, MAXIMUM, AVERAGE))
            .requiredCollection(
                Labels.withId(LABEL_COLLECTION_ID),
                StaticProperties.group(Labels.from("group", "Group", ""), false,
                    StaticProperties.singleValueSelection(Labels.withId(COMPARATOR_ID),
                        Options.from("<", "<=", ">", ">=", "==", "*")),
                    StaticProperties.doubleFreeTextProperty(Labels.withId(NUMBER_VALUE_ID)),
                    StaticProperties.stringFreeTextProperty(Labels.withId(LABEL_STRING_ID))
                )
            )
            .outputStrategy(OutputStrategies.append(
                EpProperties.stringEp(Labels.withId(LABEL), LABEL, SPSensor.STATE, PropertyScope.DIMENSION_PROPERTY)
            ))
            .build()
    );
  }

  @Override
  public EventSchema resolveOutputStrategy(DataProcessorInvocation processingElement,
                                           ProcessingElementParameterExtractor parameterExtractor) {
    String labelName = getLabelName(parameterExtractor);
    List<String> labelStrings = getLabelStrings(parameterExtractor);
    return LabelerUtils.resolveOutputStrategy(processingElement, labelName, labelStrings);
  }

  @Override
  public void onPipelineStarted(IDataProcessorParameters parameters,
                                SpOutputCollector spOutputCollector,
                                EventProcessorRuntimeContext runtimeContext) {
    var extractor = parameters.extractor();
    sensorListValueProperty = extractor.mappingPropertyValue(SENSOR_VALUE_ID);
    stateProperty = extractor.mappingPropertyValue(STATE_FIELD_ID);
    stateFilter = extractor.singleValueParameter(STATE_FILTER_ID, String.class);
    selectedOperation = extractor.selectedSingleValue(OPERATIONS_ID, String.class);
    labelName = getLabelName(extractor);
    List<Double> numberValues = getNumberValues(extractor);
    List<String> labelStrings = getLabelStrings(extractor);
    List<String> comparators = getComparators(extractor);
    statements = StatementUtils.getStatements(
        numberValues,
        labelStrings,
        comparators);
  }

  @Override
  public void onEvent(Event inputEvent, SpOutputCollector collector) {
    List<Double> values =
        inputEvent.getFieldBySelector(this.sensorListValueProperty).getAsList().parseAsSimpleType(Double.class);
    List<String> states = inputEvent.getFieldBySelector(this.stateProperty).getAsList().parseAsSimpleType(String.class);

    if (states.contains(this.stateFilter) || this.stateFilter.equals("*")) {
      DoubleSummaryStatistics stats = values.stream().mapToDouble(Double::doubleValue).summaryStatistics();
      if (stats.getCount() == 0) {
        throw new IllegalStateException("Cannot compute an aggregate of an empty list of values");
      }
      double calculatedValue;
      if (StateBufferLabelerProcessor.MAXIMUM.equals(this.selectedOperation)) {
        calculatedValue = stats.getMax();
      } else if (StateBufferLabelerProcessor.MINIMUM.equals(this.selectedOperation)) {
        calculatedValue = stats.getMin();
      } else {
        calculatedValue = stats.getAverage();
      }
      Event resultEvent = StatementUtils.addLabel(inputEvent, labelName, calculatedValue, this.statements);
      collector.collect(resultEvent);
    }
  }

  @Override
  public void onPipelineStopped() {
  }
}
