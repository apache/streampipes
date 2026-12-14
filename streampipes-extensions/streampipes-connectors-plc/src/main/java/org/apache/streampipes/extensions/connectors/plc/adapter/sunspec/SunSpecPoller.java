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

package org.apache.streampipes.extensions.connectors.plc.adapter.sunspec;

import org.apache.streampipes.extensions.api.connect.IEventCollector;
import org.apache.streampipes.extensions.api.connect.IPollingSettings;
import org.apache.streampipes.extensions.api.connect.IPullAdapter;
import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.device.DiscoveredModel;
import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.device.Plc4xRegisterReader;
import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.device.SunSpecDeviceReader;
import org.apache.streampipes.extensions.management.connect.adapter.util.PollingSettings;

import org.apache.plc4x.java.api.PlcConnection;
import org.apache.plc4x.java.api.PlcConnectionManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Polls a SunSpec device. The register map is discovered on the first poll and again after a
 * failed read, so that a device that restarted with another configuration is picked up.
 *
 * <p>After a failed poll, the poller skips 1, 2, 4, ... polls (at most {@value #MAX_IDLE_PULLS})
 * before it tries again, like the generic PLC4X adapter does.</p>
 */
public class SunSpecPoller implements IPullAdapter {

  private static final Logger LOG = LoggerFactory.getLogger(SunSpecPoller.class);
  private static final int MAX_IDLE_PULLS = 500;

  private final PlcConnectionManager connectionManager;
  private final SunSpecSettings settings;
  private final SunSpecDeviceReader deviceReader;
  private final IEventCollector collector;
  private final String adapterName;

  private Map<DiscoveredModel, String> models;
  private int idlePullsBeforeNextAttempt = 0;
  private int currentIdlePulls = 0;

  public SunSpecPoller(PlcConnectionManager connectionManager,
                       SunSpecSettings settings,
                       SunSpecDeviceReader deviceReader,
                       IEventCollector collector,
                       String adapterName) {
    this.connectionManager = connectionManager;
    this.settings = settings;
    this.deviceReader = deviceReader;
    this.collector = collector;
    this.adapterName = adapterName;
  }

  @Override
  public void pullData() {
    if (currentIdlePulls < idlePullsBeforeNextAttempt) {
      currentIdlePulls++;
      return;
    }
    try (PlcConnection connection = connectionManager.getConnection(settings.connectionString())) {
      var reader = new Plc4xRegisterReader(connection);
      if (models == null) {
        var supported = deviceReader.discoverSupportedModels(reader, settings.baseAddress());
        models = deviceReader.selectModels(supported, settings.selectedKeys());
        LOG.info("SunSpec adapter {} reads models {} from {}",
            adapterName, models.keySet().stream().map(DiscoveredModel::key).toList(), settings.connectionString());
      }
      collector.collect(deviceReader.read(reader, models));
      idlePullsBeforeNextAttempt = 0;
      currentIdlePulls = 0;
    } catch (Exception e) {
      models = null;
      idlePullsBeforeNextAttempt = idlePullsBeforeNextAttempt == 0
          ? 1
          : Math.min(idlePullsBeforeNextAttempt * 2, MAX_IDLE_PULLS);
      currentIdlePulls = 0;
      LOG.error("Error while reading SunSpec device {}, adapter {}. Skipping the next {} polls. {}",
          settings.connectionString(), adapterName, idlePullsBeforeNextAttempt, SunSpecErrors.describe(e));
    }
  }

  @Override
  public IPollingSettings getPollingInterval() {
    return PollingSettings.from(TimeUnit.MILLISECONDS, settings.pollingIntervalMs());
  }
}
