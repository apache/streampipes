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

package org.apache.streampipes.connectors.ros.adapter;


import org.apache.streampipes.commons.exceptions.connect.AdapterException;
import org.apache.streampipes.connectors.ros.config.RosConfig;
import org.apache.streampipes.connectors.ros.config.RosEndpointResolver;
import org.apache.streampipes.extensions.api.connect.IAdapterConfiguration;
import org.apache.streampipes.extensions.api.connect.IEventCollector;
import org.apache.streampipes.extensions.api.connect.StreamPipesAdapter;
import org.apache.streampipes.extensions.api.connect.context.IAdapterGuessSchemaContext;
import org.apache.streampipes.extensions.api.connect.context.IAdapterRuntimeContext;
import org.apache.streampipes.extensions.api.extractor.IAdapterParameterExtractor;
import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;
import org.apache.streampipes.extensions.api.runtime.ResolvesContainerProvidedOptions;
import org.apache.streampipes.extensions.api.runtime.SupportsEndpointResolution;
import org.apache.streampipes.model.connect.guess.SampleData;
import org.apache.streampipes.model.extensions.ExtensionAssetType;
import org.apache.streampipes.model.staticproperty.Option;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;
import org.apache.streampipes.sdk.builder.adapter.AdapterConfigurationBuilder;
import org.apache.streampipes.sdk.builder.adapter.SampleDataBuilder;
import org.apache.streampipes.sdk.helpers.Labels;
import org.apache.streampipes.sdk.helpers.Locales;
import org.apache.streampipes.serializers.json.JacksonSerializer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import edu.wpi.rail.jrosbridge.Ros;
import edu.wpi.rail.jrosbridge.Service;
import edu.wpi.rail.jrosbridge.Topic;
import edu.wpi.rail.jrosbridge.services.ServiceRequest;
import edu.wpi.rail.jrosbridge.services.ServiceResponse;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.apache.streampipes.connectors.ros.config.RosConfig.ROS_HOST_KEY;
import static org.apache.streampipes.connectors.ros.config.RosConfig.ROS_PORT_KEY;
import static org.apache.streampipes.connectors.ros.config.RosConfig.TOPIC_KEY;

public class RosBridgeAdapter implements StreamPipesAdapter, ResolvesContainerProvidedOptions, SupportsEndpointResolution {

  public static final String ID = "org.apache.streampipes.connect.iiot.adapters.ros";

  private String topic;
  private String host;
  private int port;

  private final ObjectMapper mapper = JacksonSerializer.getObjectMapper(Map.of(
      DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true
    ));

  private Ros ros;

  public RosBridgeAdapter() {
  }

  @Override
  public List<Option> resolveOptions(String requestId,
                                     IStaticPropertyExtractor extractor) {
    String rosBridgeHost = extractor.singleValueParameter(ROS_HOST_KEY, String.class);
    Integer rosBridgePort = extractor.singleValueParameter(ROS_PORT_KEY, Integer.class);

    Ros ros = new Ros(rosBridgeHost, rosBridgePort);

    ros.connect();
    List<String> topics = getListOfAllTopics(ros);
    ros.disconnect();
    return topics.stream().map(Option::new).collect(Collectors.toList());
  }

  @Override
  public IAdapterConfiguration declareConfig() {
    return AdapterConfigurationBuilder.create(ID, 1, RosBridgeAdapter::new)
        .withLocales(Locales.EN)
        .withAssets(ExtensionAssetType.DOCUMENTATION, ExtensionAssetType.ICON)
        .requiredTextParameter(Labels.withId(ROS_HOST_KEY))
        .requiredIntegerParameter(Labels.withId(ROS_PORT_KEY))
        .requiredSingleValueSelectionFromContainer(
            Labels.withId(TOPIC_KEY), Arrays.asList(ROS_HOST_KEY, ROS_PORT_KEY))
        .buildConfiguration();
  }

  @Override
  public void onAdapterStarted(IAdapterParameterExtractor extractor,
                               IEventCollector collector,
                               IAdapterRuntimeContext adapterRuntimeContext) throws AdapterException {
    getConfigurations(extractor.getStaticPropertyExtractor());
    this.ros = new Ros(this.host, this.port);
    this.ros.connect();

    String topicType = RosConfig.getMethodType(this.ros, this.topic);

    Topic rosTopic = new Topic(ros, this.topic, topicType);
    rosTopic.subscribe(message -> {
      try {
        Map<String, Object> result = mapper.readValue(message.toString(), HashMap.class);
        collector.collect(result);
      } catch (JsonProcessingException e) {
        e.printStackTrace();
      }
    });
  }

  @Override
  public void onAdapterStopped(IAdapterParameterExtractor extractor,
                               IAdapterRuntimeContext adapterRuntimeContext) throws AdapterException {
    this.ros.disconnect();
  }

  @Override
  public SampleData onSampleDataRequested(IAdapterParameterExtractor extractor,
                       IAdapterGuessSchemaContext adapterGuessSchemaContext) throws AdapterException {
    getConfigurations(extractor.getStaticPropertyExtractor());


    Ros ros = new Ros(host, port);

    boolean connect = ros.connect();

    if (!connect) {
      throw new AdapterException("Could not connect to ROS bridge Endpoint: " + host + " with port: " + port);
    }

    String topicType = RosConfig.getMethodType(ros, topic);

    GetNEvents getNEvents = new GetNEvents(topic, topicType, ros);
    Thread t = new Thread(getNEvents);
    t.start();

    while (getNEvents.getEvents().isEmpty()) {
      try {
        TimeUnit.MILLISECONDS.sleep(100);
      } catch (InterruptedException e) {
        throw new AdapterException(e.getMessage(), e);
      }
    }

    t.interrupt();

    ros.disconnect();

    try {
      Map<String, Object> event = mapper.readValue(getNEvents.getEvents().get(0), HashMap.class);
      var sampleData = SampleDataBuilder.create()
          .sample(event)
          .build();
      return sampleData;

    } catch (JsonProcessingException e) {
      throw new AdapterException("Could not guess event schema for %s".formatted(getNEvents.getEvents().get(0)), e);
    }
  }

  private static class GetNEvents implements Runnable {

    private final String topic;
    private final String topicType;
    private final Ros ros;

    private final List<String> events;

    public GetNEvents(String topic, String topicType, Ros ros) {
      this.topic = topic;
      this.topicType = topicType;
      this.ros = ros;
      this.events = new ArrayList<>();
    }

    @Override
    public void run() {
      Topic rosTopic = new Topic(ros, this.topic, topicType);
      rosTopic.subscribe(message -> events.add(message.toString()));
    }

    public List<String> getEvents() {
      return this.events;
    }
  }

  private void getConfigurations(IStaticPropertyExtractor extractor) {
    this.host = extractor.singleValueParameter(ROS_HOST_KEY, String.class);
    this.topic = extractor.selectedSingleValue(TOPIC_KEY, String.class);
    this.port = extractor.singleValueParameter(ROS_PORT_KEY, Integer.class);
  }

  // Ignore for now, but is interesting for future implementations
  private List<String> getListOfAllTopics(Ros ros) {
    List<String> result = new ArrayList<>();
    Service service = new Service(ros, "/rosapi/topics", "rosapi/Topics");
    ServiceRequest request = new ServiceRequest();
    ServiceResponse response = service.callServiceAndWait(request);
    JsonObject ob = new JsonParser().parse(response.toString()).getAsJsonObject();

    if (ob.has("topics")) {
      JsonArray topics = ob.get("topics").getAsJsonArray();
      for (int i = 0; i < topics.size(); i++) {
        result.add(topics.get(i).getAsString());
      }

    }

    return result;
  }

  @Override
  public List<ExternalEndpoint> resolveEndpoints(IStaticPropertyExtractor extractor) {
    return RosEndpointResolver.resolveAdapter(extractor);
  }
}
