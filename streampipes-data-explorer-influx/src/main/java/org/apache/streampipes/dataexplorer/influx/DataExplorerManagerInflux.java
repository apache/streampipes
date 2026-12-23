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

package org.apache.streampipes.dataexplorer.influx;

import org.apache.streampipes.client.api.IStreamPipesClient;
import org.apache.streampipes.commons.environment.Environments;
import org.apache.streampipes.dataexplorer.api.IDataExplorerManager;
import org.apache.streampipes.dataexplorer.api.IDatasetMetadataCounter;
import org.apache.streampipes.dataexplorer.api.IDatasetMetadataSanitizer;
import org.apache.streampipes.dataexplorer.api.ITimeSeriesStorage;
import org.apache.streampipes.dataexplorer.api.edit.DatasetEditBackend;
import org.apache.streampipes.dataexplorer.api.query.DatasetAdministrationBackend;
import org.apache.streampipes.dataexplorer.api.query.DatasetQueryBackend;
import org.apache.streampipes.dataexplorer.influx.client.InfluxClientProvider;
import org.apache.streampipes.dataexplorer.influx.client.InfluxConnectionSettings;
import org.apache.streampipes.dataexplorer.influx.sanitize.DatasetMetadataSanitizerInflux;
import org.apache.streampipes.dataexplorer.influx.sanitize.MeasureNameSanitizer;
import org.apache.streampipes.model.dataset.DatasetMetadata;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

public class DataExplorerManagerInflux implements IDataExplorerManager {

  private static final Logger LOG = LoggerFactory.getLogger(DataExplorerManagerInflux.class);

  public DataExplorerManagerInflux() {
  }

  @Override
  public IDatasetMetadataCounter getMeasurementCounter(
      List<DatasetMetadata> allMeasurements,
      List<String> measurementsToCount,
      int daysBack) {
    return new DatasetMetadataCounterInflux(allMeasurements, measurementsToCount, daysBack);
  }

  @Override
  public DatasetQueryBackend getQueryBackend() {
    return new InfluxQueryBackend(InfluxConnectionSettings.from(Environments.getEnvironment()));
  }

  @Override
  public DatasetAdministrationBackend getAdministrationBackend() {
    return new InfluxAdministrationBackend(Environments.getEnvironment().getTsStorageBucket().getValueOrDefault(),
        InfluxClientProvider::getInfluxDBClient);
  }

  @Override
  public Optional<DatasetEditBackend> getEditBackend() {
    return Optional.of(new InfluxEditBackend(Environments.getEnvironment().getTsStorageBucket().getValueOrDefault(),
        InfluxClientProvider::getInfluxDBClient));
  }

  @Override
  public ITimeSeriesStorage getTimeseriesStorage(DatasetMetadata measure, boolean ignoreDuplicates) {
    return new TimeSeriesStorageInflux(
        measure,
        ignoreDuplicates,
        Environments.getEnvironment(),
        new InfluxClientProvider()
    );
  }

  @Override
  public ITimeSeriesStorage getTimeseriesStorage(DatasetMetadata measure,
                                                 boolean ignoreDuplicates,
                                                 BiConsumer<String, String> warningReporter) {
    return new TimeSeriesStorageInflux(
        measure,
        ignoreDuplicates,
        Environments.getEnvironment(),
        new InfluxClientProvider(),
        warningReporter
    );
  }

  @Override
  public ITimeSeriesStorage getSharedTimeseriesStorage(DatasetMetadata measure) {
    return new TimeSeriesStorageInflux(
        measure,
        false,
        new InfluxClientProvider().getSharedSetUpInfluxDBClient(Environments.getEnvironment()),
        false,
        (title, details) -> LOG.warn("{}: {}", title, details)
    );
  }

  @Override
  public IDatasetMetadataSanitizer getMeasurementSanitizer(IStreamPipesClient client, DatasetMetadata measure) {
    return new DatasetMetadataSanitizerInflux(client, measure);
  }

  @Override
  public String createStorageName(String datasetName) {
    return new MeasureNameSanitizer().sanitize(datasetName);
  }
}
