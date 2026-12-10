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

package org.apache.streampipes.processors.filters.jvm.processor.numericaltextfilter;

import org.apache.streampipes.commons.exceptions.SpRuntimeException;
import org.apache.streampipes.extensions.api.pe.IStreamPipesDataProcessor;
import org.apache.streampipes.extensions.api.pe.config.IDataProcessorConfiguration;
import org.apache.streampipes.extensions.api.pe.context.EventProcessorRuntimeContext;
import org.apache.streampipes.extensions.api.pe.param.IDataProcessorParameters;
import org.apache.streampipes.extensions.api.pe.routing.SpOutputCollector;
import org.apache.streampipes.model.DataProcessorType;
import org.apache.streampipes.model.extensions.ExtensionAssetType;
import org.apache.streampipes.model.runtime.Event;
import org.apache.streampipes.model.schema.PropertyScope;
import org.apache.streampipes.processors.filters.jvm.processor.util.NumericComparison;
import org.apache.streampipes.sdk.builder.ProcessingElementBuilder;
import org.apache.streampipes.sdk.builder.StreamRequirementsBuilder;
import org.apache.streampipes.sdk.builder.processor.DataProcessorConfiguration;
import org.apache.streampipes.sdk.helpers.EpRequirements;
import org.apache.streampipes.sdk.helpers.Labels;
import org.apache.streampipes.sdk.helpers.Locales;
import org.apache.streampipes.sdk.helpers.Options;
import org.apache.streampipes.sdk.helpers.OutputStrategies;


public class NumericalTextFilterProcessor implements IStreamPipesDataProcessor {

  // number
  private static final String NUMBER_MAPPING = "number-mapping";
  private static final String NUMBER_OPERATION = "number-operation";
  private static final String NUMBER_VALUE = "number-value";
  // text
  private static final String TEXT_MAPPING = "text-mapping";
  private static final String TEXT_OPERATION = "text-operation";
  private static final String TEXT_KEYWORD = "text-keyword";

  private double numberThreshold;
  private NumericComparison comparison;
  private String numberProperty;
  private String textKeyword;
  private StringOperator textOperator;
  private String textProperty;


  @Override
  public IDataProcessorConfiguration declareConfig() {
    return DataProcessorConfiguration.create(
        NumericalTextFilterProcessor::new,
        ProcessingElementBuilder
            .create("org.apache.streampipes.processors.filters.jvm.numericaltextfilter", 0)
            .category(DataProcessorType.FILTER, DataProcessorType.STRING_OPERATOR)
            .withAssets(ExtensionAssetType.DOCUMENTATION, ExtensionAssetType.ICON)
            .withLocales(Locales.EN)
            .requiredStream(StreamRequirementsBuilder
                                .create()
                                .requiredPropertyWithUnaryMapping(
                                    EpRequirements.numberReq(),
                                    Labels.withId(NUMBER_MAPPING),
                                    PropertyScope.MEASUREMENT_PROPERTY
                                )
                                .requiredPropertyWithUnaryMapping(
                                    EpRequirements.stringReq(),
                                    Labels.withId(TEXT_MAPPING), PropertyScope.NONE
                                )
                                .build())
            .requiredSingleValueSelection(
                Labels.withId(NUMBER_OPERATION), Options.from(NumericComparison.symbols())
            )
            .requiredFloatParameter(Labels.withId(NUMBER_VALUE), NUMBER_MAPPING)
            .requiredSingleValueSelection(
                Labels.withId(TEXT_OPERATION), Options.from(
                    "MATCHES",
                    "CONTAINS"
                )
            )
            .requiredTextParameterWithLink(Labels.withId(TEXT_KEYWORD), "text")
            .outputStrategy(OutputStrategies.keep())
            .build()
    );

  }

  @Override
  public void onPipelineStarted(
      IDataProcessorParameters parameters,
      SpOutputCollector spOutputCollector,
      EventProcessorRuntimeContext runtimeContext) throws SpRuntimeException {

    // number
    this.numberProperty = parameters.extractor()
                                         .mappingPropertyValue(NUMBER_MAPPING);
    this.numberThreshold = parameters.extractor()
                                          .singleValueParameter(NUMBER_VALUE, Double.class);
    String numberOperation = parameters.extractor()
                                            .selectedSingleValue(NUMBER_OPERATION, String.class);

    // text
    this.textProperty = parameters.extractor()
                                       .mappingPropertyValue(TEXT_MAPPING);
    this.textKeyword = parameters.extractor()
                                      .singleValueParameter(TEXT_KEYWORD, String.class);
    this.textOperator =
        StringOperator.valueOf(parameters.extractor()
                                              .selectedSingleValue(TEXT_OPERATION, String.class));

    this.comparison = NumericComparison.fromSymbol(numberOperation);
  }

  @Override
  public void onEvent(Event event, SpOutputCollector spOutputCollector) throws SpRuntimeException {
    boolean satisfiesTextFilter = false;

    var numberValue = event.getFieldBySelector(this.numberProperty).getAsPrimitive().getAsDouble();

    String value = event.getFieldBySelector(this.textProperty)
                        .getAsPrimitive()
                        .getAsString();

    var satisfiesNumberFilter = this.comparison != null && this.comparison.matches(numberValue, this.numberThreshold);

    if (this.textOperator == StringOperator.MATCHES) {
      satisfiesTextFilter = (value.equals(this.textKeyword));
    } else if (this.textOperator == StringOperator.CONTAINS) {
      satisfiesTextFilter = (value.contains(this.textKeyword));
    }

    if (satisfiesNumberFilter && satisfiesTextFilter) {
      spOutputCollector.collect(event);
    }
  }

  @Override
  public void onPipelineStopped() throws SpRuntimeException {

  }
}
