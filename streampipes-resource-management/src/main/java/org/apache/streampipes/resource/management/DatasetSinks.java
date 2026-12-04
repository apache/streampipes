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
package org.apache.streampipes.resource.management;

import org.apache.streampipes.commons.environment.Environments;
import org.apache.streampipes.dataexplorer.api.MeasureNameRules;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Core's knowledge of the built-in dataset sink: which sinks of a pipeline write datasets, and which datasets.
 *
 * <p>The dataset is a core resource, so core reads the sink's dataset name directly instead of asking the
 * extension service. The sink stores the name after the time-series storage adjusted it
 * ({@link MeasureNameRules}); {@link #measureName} applies the same rule, so the result matches the stored dataset.
 */
public final class DatasetSinks {

  public static final String APP_ID = "org.apache.streampipes.sinks.internal.jvm.dataset";
  public static final String MEASURE_NAME_FIELD = "db_measurement";

  private DatasetSinks() {
  }

  public static boolean isDatasetSink(DataSinkInvocation sink) {
    return APP_ID.equals(sink.getAppId());
  }

  public static List<DataSinkInvocation> datasetSinks(Pipeline pipeline) {
    return Optional.ofNullable(pipeline.getActions())
        .stream()
        .flatMap(List::stream)
        .filter(DatasetSinks::isDatasetSink)
        .toList();
  }

  public static Optional<DataSinkInvocation> datasetSinkById(Pipeline pipeline, String elementId) {
    return datasetSinks(pipeline).stream()
        .filter(sink -> Objects.equals(sink.getElementId(), elementId))
        .findFirst();
  }

  /**
   * @return the dataset name as entered in the sink, before the storage adjusts it
   */
  public static Optional<String> configuredName(DataSinkInvocation sink) {
    return Optional.ofNullable(sink.getStaticProperties())
        .stream()
        .flatMap(List::stream)
        .filter(property -> MEASURE_NAME_FIELD.equals(property.getInternalName()))
        .filter(FreeTextStaticProperty.class::isInstance)
        .map(FreeTextStaticProperty.class::cast)
        .map(FreeTextStaticProperty::getValue)
        .filter(Objects::nonNull)
        .findFirst();
  }

  /**
   * @return the name of the dataset the sink writes, as stored by the configured time-series storage
   */
  public static Optional<String> measureName(DataSinkInvocation sink) {
    return measureName(sink, configuredStorageRule());
  }

  public static Optional<String> measureName(DataSinkInvocation sink, UnaryOperator<String> storageRule) {
    return configuredName(sink).map(storageRule);
  }

  /**
   * @return the names of the datasets the pipeline's dataset sinks write, as stored by the configured storage
   */
  public static Set<String> measureNames(Pipeline pipeline) {
    return measureNames(pipeline, configuredStorageRule());
  }

  public static Set<String> measureNames(Pipeline pipeline, UnaryOperator<String> storageRule) {
    return datasetSinks(pipeline).stream()
        .map(sink -> measureName(sink, storageRule))
        .flatMap(Optional::stream)
        .collect(Collectors.toCollection(LinkedHashSet::new));
  }

  private static UnaryOperator<String> configuredStorageRule() {
    return MeasureNameRules.forStorage(Environments.getEnvironment().getTsStorage().getValueOrDefault());
  }
}
