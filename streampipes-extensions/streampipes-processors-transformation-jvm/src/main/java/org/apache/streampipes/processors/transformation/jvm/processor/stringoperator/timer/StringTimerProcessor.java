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

package org.apache.streampipes.processors.transformation.jvm.processor.stringoperator.timer;

import org.apache.streampipes.extensions.api.pe.IStreamPipesDataProcessor;
import org.apache.streampipes.extensions.api.pe.config.IDataProcessorConfiguration;
import org.apache.streampipes.extensions.api.pe.context.EventProcessorRuntimeContext;
import org.apache.streampipes.extensions.api.pe.param.IDataProcessorParameters;
import org.apache.streampipes.extensions.api.pe.routing.SpOutputCollector;
import org.apache.streampipes.model.DataProcessorType;
import org.apache.streampipes.model.extensions.ExtensionAssetType;
import org.apache.streampipes.model.runtime.Event;
import org.apache.streampipes.model.schema.PropertyScope;
import org.apache.streampipes.processors.transformation.jvm.processor.datetime.DurationOutputUnit;
import org.apache.streampipes.sdk.builder.ProcessingElementBuilder;
import org.apache.streampipes.sdk.builder.StreamRequirementsBuilder;
import org.apache.streampipes.sdk.builder.processor.DataProcessorConfiguration;
import org.apache.streampipes.sdk.helpers.EpProperties;
import org.apache.streampipes.sdk.helpers.EpRequirements;
import org.apache.streampipes.sdk.helpers.Labels;
import org.apache.streampipes.sdk.helpers.Locales;
import org.apache.streampipes.sdk.helpers.Options;
import org.apache.streampipes.sdk.helpers.OutputStrategies;

import java.util.Objects;

public class StringTimerProcessor implements IStreamPipesDataProcessor {

  public static final String FIELD_ID = "field";
  public static final String MEASURED_TIME_ID = "measuredTime";
  public static final String FIELD_VALUE_ID = "fieldValue";

  public static final String OUTPUT_UNIT_ID = "outputUnit";
  public static final String MILLISECONDS = DurationOutputUnit.MILLISECONDS;
  public static final String SECONDS = DurationOutputUnit.SECONDS;
  public static final String MINUTES = DurationOutputUnit.MINUTES;

  public static final String OUTPUT_FREQUENCY = "outputFrequency";
  public static final String ON_INPUT_EVENT = "On Input Event";
  public static final String ON_STRING_VALUE_CHANGE = "When String Value Changes";

  public static final String MEASURED_TIME_FIELD_RUNTIME_NAME = "measured_time";
  public static final String FIELD_VALUE_RUNTIME_NAME = "field_value";

  private String selectedFieldName;
  private long timestamp;
  private double outputDivisor;
  private boolean useInputFrequencyForOutputFrequency;
  private String fieldValueOfLastEvent;

  @Override
  public IDataProcessorConfiguration declareConfig() {
    return DataProcessorConfiguration.create(
        StringTimerProcessor::new,
        ProcessingElementBuilder
            .create("org.apache.streampipes.processors.transformation.jvm.stringoperator.timer", 0)
            .category(DataProcessorType.STRING_OPERATOR, DataProcessorType.TIME)
            .withLocales(Locales.EN)
            .withAssets(ExtensionAssetType.DOCUMENTATION, ExtensionAssetType.ICON)
            .requiredStream(StreamRequirementsBuilder.create()
                .requiredPropertyWithUnaryMapping(
                    EpRequirements.stringReq(),
                    Labels.withId(FIELD_ID),
                    PropertyScope.NONE)
                .build())
            .requiredSingleValueSelection(Labels.withId(OUTPUT_UNIT_ID),
                DurationOutputUnit.options())
            .requiredSingleValueSelection(Labels.withId(OUTPUT_FREQUENCY),
                Options.from(ON_INPUT_EVENT, ON_STRING_VALUE_CHANGE))
            .outputStrategy(OutputStrategies.append(
                EpProperties.numberEp(Labels.withId(MEASURED_TIME_ID),
                    MEASURED_TIME_FIELD_RUNTIME_NAME, "http://schema.org/Number"),
                EpProperties.stringEp(Labels.withId(FIELD_VALUE_ID),
                    FIELD_VALUE_RUNTIME_NAME, "http://schema.org/String")
            ))
            .build()
    );
  }

  @Override
  public void onPipelineStarted(IDataProcessorParameters parameters,
                                SpOutputCollector spOutputCollector,
                                EventProcessorRuntimeContext runtimeContext) {
    var extractor = parameters.extractor();
    this.selectedFieldName = extractor.mappingPropertyValue(FIELD_ID);
    String outputUnit = extractor.selectedSingleValue(OUTPUT_UNIT_ID, String.class);
    String outputFrequency = extractor.selectedSingleValue(OUTPUT_FREQUENCY, String.class);
    this.outputDivisor = DurationOutputUnit.divisor(outputUnit == null ? MILLISECONDS : outputUnit);
    useInputFrequencyForOutputFrequency = ON_INPUT_EVENT.equals(outputFrequency);
  }

  @Override
  public void onEvent(Event event, SpOutputCollector collector) {
    String value = event.getFieldBySelector(selectedFieldName).getAsPrimitive().getAsString();
    long currentTimeStamp = System.currentTimeMillis();
    if (Objects.isNull(this.fieldValueOfLastEvent)) {
      this.timestamp = currentTimeStamp;
    } else {
      // Define if result event should be emitted or not
      if (this.useInputFrequencyForOutputFrequency || !this.fieldValueOfLastEvent.equals(value)) {
        long diff = currentTimeStamp - this.timestamp;
        double result = diff / this.outputDivisor;
        event.addField(MEASURED_TIME_FIELD_RUNTIME_NAME, result);
        event.addField(FIELD_VALUE_RUNTIME_NAME, this.fieldValueOfLastEvent);
        collector.collect(event);
      }
      // if state changes reset timestamp
      if (!this.fieldValueOfLastEvent.equals(value)) {
        timestamp = currentTimeStamp;
      }
    }
    this.fieldValueOfLastEvent = value;
  }

  @Override
  public void onPipelineStopped() {
  }
}

