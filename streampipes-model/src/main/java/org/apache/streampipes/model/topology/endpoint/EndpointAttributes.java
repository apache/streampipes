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

package org.apache.streampipes.model.topology.endpoint;

import java.util.List;

/**
 * Attribute keys and values shared across connectors, so that the UI can show and translate them the
 * same way for every connector.
 *
 * <p>Values of {@link #AUTHENTICATION} and {@link #TLS} are codes, never display text. Other attribute
 * values are configuration values such as topics, node ids or intervals.</p>
 */
public final class EndpointAttributes {

  public static final String AUTHENTICATION = "authentication";
  public static final String AUTH_ANONYMOUS = "ANONYMOUS";
  public static final String AUTH_USERNAME_PASSWORD = "USERNAME_PASSWORD";
  public static final String AUTH_CERTIFICATE = "CERTIFICATE";
  public static final String AUTH_TOKEN = "TOKEN";

  /** Value {@code true} or {@code false}. */
  public static final String TLS = "tls";

  public static final String TOPIC = "topic";

  /** NATS subject; a topic under another name. */
  public static final String SUBJECT = "subject";

  /**
   * Attributes that name the channel of a broker a resource reads or writes. Resources on different
   * channels of one broker exchange different data.
   */
  public static final List<String> CHANNELS = List.of(TOPIC, SUBJECT);

  private EndpointAttributes() {
  }
}
