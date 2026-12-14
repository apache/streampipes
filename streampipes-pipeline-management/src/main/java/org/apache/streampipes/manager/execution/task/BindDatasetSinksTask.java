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

package org.apache.streampipes.manager.execution.task;

import org.apache.streampipes.manager.execution.PipelineExecutionInfo;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.resource.management.DatasetSinkResolver;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

/**
 * Binds each dataset sink to the element ID of its dataset before the sink is started, so that the sink keeps
 * writing to the same dataset when the dataset is renamed. A sink whose dataset does not exist yet stays unbound,
 * creates the dataset by name and is bound at its next start.
 * Permissions are not checked here: the sink registers the dataset on behalf of the pipeline owner, and the binding
 * is only persisted with the pipeline if that start succeeds.
 */
public class BindDatasetSinksTask implements PipelineExecutionTask {

  private final IDatasetMetadataStorage datasetStorage;

  public BindDatasetSinksTask(IDatasetMetadataStorage datasetStorage) {
    this.datasetStorage = datasetStorage;
  }

  @Override
  public void executeTask(Pipeline pipeline,
                          PipelineExecutionInfo executionInfo) {
    DatasetSinkBinding.datasetSinks(pipeline).forEach(this::bind);
  }

  private void bind(DataSinkInvocation sink) {
    DatasetSinkResolver.resolveDataset(sink, datasetStorage)
        .ifPresentOrElse(
            dataset -> {
              DatasetSinkBinding.setDatasetId(sink, dataset.getElementId());
              DatasetSinkBinding.setDatasetName(sink, dataset.getMeasureName());
            },
            () -> DatasetSinkBinding.clearDatasetId(sink));
  }
}
