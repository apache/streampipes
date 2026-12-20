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

import org.apache.streampipes.commons.exceptions.SpConfigurationException;
import org.apache.streampipes.commons.exceptions.connect.AdapterException;
import org.apache.streampipes.extensions.api.connect.IAdapterConfiguration;
import org.apache.streampipes.extensions.api.connect.IEventCollector;
import org.apache.streampipes.extensions.api.connect.StreamPipesAdapter;
import org.apache.streampipes.extensions.api.connect.context.IAdapterGuessSchemaContext;
import org.apache.streampipes.extensions.api.connect.context.IAdapterRuntimeContext;
import org.apache.streampipes.extensions.api.extractor.IAdapterParameterExtractor;
import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;
import org.apache.streampipes.extensions.api.runtime.SupportsEndpointResolution;
import org.apache.streampipes.extensions.api.runtime.SupportsRuntimeConfig;
import org.apache.streampipes.extensions.connectors.plc.adapter.PlcEndpointResolver;
import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.device.DiscoveredModel;
import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.device.Plc4xRegisterReader;
import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.device.SunSpecDeviceReader;
import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.model.SunSpecModelRepository;
import org.apache.streampipes.extensions.management.connect.PullAdapterScheduler;
import org.apache.streampipes.model.connect.guess.SampleData;
import org.apache.streampipes.model.extensions.ExtensionAssetType;
import org.apache.streampipes.model.staticproperty.Option;
import org.apache.streampipes.model.staticproperty.RuntimeResolvableAnyStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;
import org.apache.streampipes.sdk.StaticProperties;
import org.apache.streampipes.sdk.builder.adapter.AdapterConfigurationBuilder;
import org.apache.streampipes.sdk.builder.adapter.SampleDataBuilder;
import org.apache.streampipes.sdk.helpers.Labels;
import org.apache.streampipes.sdk.helpers.Locales;

import org.apache.plc4x.java.api.PlcConnection;
import org.apache.plc4x.java.api.PlcConnectionManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reads PV inverters, meters, MPPT inputs and storage that implement the SunSpec information model
 * over Modbus TCP. The adapter discovers the device's models and emits named, scaled values, so
 * that users do not map registers by hand.
 */
public class SunSpecAdapter implements StreamPipesAdapter, SupportsRuntimeConfig, SupportsEndpointResolution {

  public static final String ID = "org.apache.streampipes.connect.iiot.adapters.sunspec";

  private static final int DEFAULT_PORT = 502;
  private static final int DEFAULT_UNIT_ID = 1;
  private static final int DEFAULT_POLLING_INTERVAL_MS = 5000;

  private final PlcConnectionManager connectionManager;
  private final SunSpecModelRepository repository;
  private PullAdapterScheduler pullAdapterScheduler;

  public SunSpecAdapter(PlcConnectionManager connectionManager) {
    this(connectionManager, SunSpecModelRepository.getDefault());
  }

  public SunSpecAdapter(PlcConnectionManager connectionManager, SunSpecModelRepository repository) {
    this.connectionManager = connectionManager;
    this.repository = repository;
  }

  @Override
  public IAdapterConfiguration declareConfig() {
    var baseAddressOptions = new ArrayList<Option>();
    baseAddressOptions.add(new Option("Auto", SunSpecSettings.AUTO_BASE_ADDRESS));
    baseAddressOptions.add(new Option("40000", "40000"));
    baseAddressOptions.add(new Option("0", "0"));
    baseAddressOptions.add(new Option("50000", "50000"));
    baseAddressOptions.get(0).setSelected(true);

    return AdapterConfigurationBuilder.create(ID, 0, () -> new SunSpecAdapter(connectionManager, repository))
        .withLocales(Locales.EN, Locales.DE)
        .withAssets(ExtensionAssetType.DOCUMENTATION, ExtensionAssetType.ICON)
        .requiredTextParameter(Labels.withId(SunSpecLabels.HOST))
        .requiredIntegerParameter(Labels.withId(SunSpecLabels.PORT), DEFAULT_PORT)
        .requiredIntegerParameter(Labels.withId(SunSpecLabels.UNIT_ID), DEFAULT_UNIT_ID)
        .requiredSingleValueSelection(Labels.withId(SunSpecLabels.BASE_ADDRESS), baseAddressOptions)
        .requiredIntegerParameter(Labels.withId(SunSpecLabels.POLLING_INTERVAL), DEFAULT_POLLING_INTERVAL_MS)
        .requiredStaticProperty(StaticProperties.multiValueSelectionFromContainer(
            Labels.withId(SunSpecLabels.MODELS),
            List.of(SunSpecLabels.HOST, SunSpecLabels.PORT, SunSpecLabels.UNIT_ID, SunSpecLabels.BASE_ADDRESS)))
        .requiredSlideToggle(Labels.withId(SunSpecLabels.APPLY_SCALE_FACTORS), true)
        .requiredSlideToggle(Labels.withId(SunSpecLabels.ENUM_LABELS), false)
        .buildConfiguration();
  }

  @Override
  public void onAdapterStarted(IAdapterParameterExtractor extractor,
                               IEventCollector collector,
                               IAdapterRuntimeContext adapterRuntimeContext) throws AdapterException {
    var settings = settingsFrom(extractor);
    var poller = new SunSpecPoller(
        connectionManager,
        settings,
        makeDeviceReader(settings),
        collector,
        extractor.getAdapterDescription().getName()
    );
    this.pullAdapterScheduler = new PullAdapterScheduler();
    this.pullAdapterScheduler.schedule(poller, extractor.getAdapterDescription().getElementId());
  }

  @Override
  public void onAdapterStopped(IAdapterParameterExtractor extractor,
                               IAdapterRuntimeContext adapterRuntimeContext) {
    if (pullAdapterScheduler != null) {
      pullAdapterScheduler.shutdown();
    }
  }

  @Override
  public SampleData onSampleDataRequested(IAdapterParameterExtractor extractor,
                                          IAdapterGuessSchemaContext adapterGuessSchemaContext)
      throws AdapterException {
    var settings = settingsFrom(extractor);
    var deviceReader = makeDeviceReader(settings);
    try (PlcConnection connection = connectionManager.getConnection(settings.connectionString())) {
      var reader = new Plc4xRegisterReader(connection);
      var supported = deviceReader.discoverSupportedModels(reader, settings.baseAddress());
      var models = deviceReader.selectModels(supported, settings.selectedKeys());
      return SampleDataBuilder.create()
          .sample(deviceReader.read(reader, models))
          .build();
    } catch (Exception e) {
      throw new AdapterException("Could not read SunSpec device at " + settings.connectionString()
          + ": " + SunSpecErrors.describe(e), e);
    }
  }

  @Override
  public StaticProperty resolveConfiguration(String staticPropertyInternalName,
                                             IStaticPropertyExtractor extractor) throws SpConfigurationException {
    if (!SunSpecLabels.MODELS.equals(staticPropertyInternalName)) {
      throw new SpConfigurationException("Unsupported configuration " + staticPropertyInternalName);
    }
    var property = extractor.getStaticPropertyByName(SunSpecLabels.MODELS, RuntimeResolvableAnyStaticProperty.class);
    // on the first load, select every model, which is also what an empty selection reads
    boolean firstLoad = property.getOptions() == null || property.getOptions().isEmpty();
    Set<String> previouslySelected = firstLoad
        ? Set.of()
        : property.getOptions().stream()
            .filter(Option::isSelected)
            .map(Option::getInternalName)
            .collect(Collectors.toSet());

    SunSpecSettings settings;
    try {
      settings = SunSpecSettings.connectionFrom(extractor);
    } catch (IllegalArgumentException e) {
      throw new SpConfigurationException(e.getMessage(), e);
    }
    try (PlcConnection connection = connectionManager.getConnection(settings.connectionString())) {
      var supported = makeDeviceReader(settings)
          .discoverSupportedModels(new Plc4xRegisterReader(connection), settings.baseAddress());
      if (supported.isEmpty()) {
        throw new SpConfigurationException("The device has no SunSpec model this adapter supports");
      }
      property.setOptions(supported.stream()
          .map(model -> makeOption(model, firstLoad || previouslySelected.contains(model.key())))
          .toList());
      return property;
    } catch (SpConfigurationException e) {
      throw e;
    } catch (Exception e) {
      throw new SpConfigurationException("Could not discover SunSpec models at " + settings.connectionString()
          + ": " + SunSpecErrors.describe(e), e);
    }
  }

  private Option makeOption(DiscoveredModel model, boolean selected) {
    var label = repository.find(model.id())
        .map(d -> d.label())
        .orElse("Model " + model.id());
    var name = model.occurrence() > 1
        ? String.format("%d %s (#%d)", model.id(), label, model.occurrence())
        : String.format("%d %s", model.id(), label);
    var option = new Option(name, model.key());
    option.setSelected(selected);
    return option;
  }

  private static SunSpecSettings settingsFrom(IAdapterParameterExtractor extractor) throws AdapterException {
    try {
      return SunSpecSettings.from(extractor.getStaticPropertyExtractor());
    } catch (IllegalArgumentException e) {
      throw new AdapterException(e.getMessage(), e);
    }
  }

  private SunSpecDeviceReader makeDeviceReader(SunSpecSettings settings) {
    return new SunSpecDeviceReader(repository, settings.applyScaleFactors(), settings.includeEnumLabels());
  }

  @Override
  public List<ExternalEndpoint> resolveEndpoints(IStaticPropertyExtractor extractor) {
    return PlcEndpointResolver.resolveSunSpec(extractor);
  }
}
