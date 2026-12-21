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

import org.testcontainers.localstack.LocalStackContainer;
import org.testcontainers.utility.DockerImageName;

import java.net.URI;

/**
 * LocalStack container that only runs the S3 service.
 *
 * <p>The image is pinned to 4.14.0, the last LocalStack release that starts without an auth token.
 * Newer images need {@code LOCALSTACK_AUTH_TOKEN}. To use one, set {@code LOCALSTACK_IMAGE} to the
 * image and {@code LOCALSTACK_AUTH_TOKEN} to the token; both are passed through from the environment.</p>
 */
public class LocalStackS3Container extends LocalStackContainer {

  private static final String DEFAULT_IMAGE = "localstack/localstack:4.14.0";
  private static final String IMAGE_ENV = "LOCALSTACK_IMAGE";
  private static final String AUTH_TOKEN_ENV = "LOCALSTACK_AUTH_TOKEN";

  public LocalStackS3Container() {
    super(DockerImageName
        .parse(envOrDefault(IMAGE_ENV, DEFAULT_IMAGE))
        .asCompatibleSubstituteFor("localstack/localstack"));
    withServices("s3");

    String authToken = System.getenv(AUTH_TOKEN_ENV);
    if (authToken != null && !authToken.isBlank()) {
      withEnv(AUTH_TOKEN_ENV, authToken);
    }
  }

  public URI getS3Endpoint() {
    return getEndpoint();
  }

  public String getS3Region() {
    return getRegion();
  }

  public String getS3AccessKey() {
    return getAccessKey();
  }

  public String getS3SecretKey() {
    return getSecretKey();
  }

  private static String envOrDefault(String name, String defaultValue) {
    String value = System.getenv(name);
    return (value == null || value.isBlank()) ? defaultValue : value;
  }
}
