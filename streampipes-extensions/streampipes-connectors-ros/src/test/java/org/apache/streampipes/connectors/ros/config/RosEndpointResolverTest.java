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

package org.apache.streampipes.connectors.ros.config;

import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;
import org.apache.streampipes.model.topology.endpoint.EndpointAttribute;
import org.apache.streampipes.model.topology.endpoint.EndpointDirection;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import org.junit.jupiter.api.Test;

import static org.apache.streampipes.connectors.ros.config.RosConfig.ROS_HOST_KEY;
import static org.apache.streampipes.connectors.ros.config.RosConfig.ROS_PORT_KEY;
import static org.apache.streampipes.connectors.ros.config.RosConfig.TOPIC_KEY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RosEndpointResolverTest {

  @Test
  void shouldResolveAdapterWithSelectedTopic() {
    var extractor = extractor(9090);
    when(extractor.selectedSingleValue(TOPIC_KEY, String.class)).thenReturn("/turtle1/pose");

    var endpoint = RosEndpointResolver.resolveAdapter(extractor).get(0);

    assertEquals("ws://robot-1.plant:9090", endpoint.getUri());
    assertEquals(RosEndpointResolver.PROTOCOL, endpoint.getProtocol());
    assertEquals(EndpointDirection.INBOUND, endpoint.getDirection());
    assertEquals("/turtle1/pose", value(endpoint, RosEndpointResolver.ATTR_TOPIC));
  }

  @Test
  void shouldResolveSinkWithTypedTopicAndDefaultPort() {
    var extractor = extractor(null);
    when(extractor.singleValueParameter(TOPIC_KEY, String.class)).thenReturn("/cmd_vel");

    var endpoint = RosEndpointResolver.resolveSink(extractor).get(0);

    assertEquals("ws://robot-1.plant:9090", endpoint.getUri());
    assertEquals(EndpointDirection.OUTBOUND, endpoint.getDirection());
    assertEquals("/cmd_vel", value(endpoint, RosEndpointResolver.ATTR_TOPIC));
  }

  private IStaticPropertyExtractor extractor(Integer port) {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.singleValueParameter(ROS_HOST_KEY, String.class)).thenReturn("Robot-1.plant");
    when(extractor.singleValueParameter(ROS_PORT_KEY, Integer.class)).thenReturn(port);
    return extractor;
  }

  private String value(ExternalEndpoint endpoint, String key) {
    return endpoint.getAttributes().stream()
        .filter(attribute -> key.equals(attribute.getKey()))
        .map(EndpointAttribute::getValue)
        .findFirst()
        .orElse(null);
  }
}
