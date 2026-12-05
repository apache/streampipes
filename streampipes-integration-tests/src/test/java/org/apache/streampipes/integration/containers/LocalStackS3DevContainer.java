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
package org.apache.streampipes.integration.containers;

import java.net.URI;

// This container is only used for the development of integration tests.
// It expects a LocalStack instance that is already running on localhost:4566.
public class LocalStackS3DevContainer extends LocalStackS3Container {

  @Override
  public void start() {
    // do nothing
  }

  @Override
  public URI getS3Endpoint() {
    return URI.create("http://localhost:4566");
  }

  @Override
  public String getS3Region() {
    return "us-east-1";
  }

  @Override
  public String getS3AccessKey() {
    return "test";
  }

  @Override
  public String getS3SecretKey() {
    return "test";
  }
}
