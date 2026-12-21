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
package org.apache.streampipes.integration.adapters;

import org.apache.streampipes.commons.exceptions.connect.AdapterException;
import org.apache.streampipes.extensions.api.connect.IAdapterConfiguration;
import org.apache.streampipes.extensions.api.connect.StreamPipesAdapter;
import org.apache.streampipes.extensions.api.connect.context.IAdapterRuntimeContext;
import org.apache.streampipes.integration.containers.LocalStackS3Container;
import org.apache.streampipes.integration.utils.Utils;

import software.amazon.awssdk.services.s3.S3Client;

import java.util.List;
import java.util.Map;

/**
 * Runs the generic adapter test (AdapterTesterBase) against S3 emulated by LocalStack.
 * Events are written as one JSON object per S3 object, with zero-padded keys so that the
 * adapter reads them in the order AdapterTesterBase expects.
 */
public class S3AdapterTester extends AdapterTesterBase {

  private static final String PREFIX = "input/";

  private final IAdapterRuntimeContext runtimeContext = S3TestSupport.newRuntimeContext();

  private LocalStackS3Container s3Container;
  private S3Client s3Client;
  private String bucket;

  @Override
  public void startAdapterService() {
    s3Container = S3TestSupport.newContainer();
    s3Container.start();
    s3Client = S3TestSupport.newS3Client(s3Container);
    bucket = S3TestSupport.uniqueBucketName("adapter");
    s3Client.createBucket(b -> b.bucket(bucket));
  }

  @Override
  public IAdapterConfiguration prepareAdapter() {
    IAdapterConfiguration configuration = S3TestSupport.newAdapter().declareConfig();

    // keep-in-memory: the default keep-persistent would write a state file under user.home
    S3TestSupport.configure(
        configuration.getAdapterDescription(),
        s3Container,
        bucket,
        PREFIX,
        S3TestSupport.KEEP_IN_MEMORY,
        Map.of());

    return configuration;
  }

  @Override
  public StreamPipesAdapter getAdapterInstance() {
    return S3TestSupport.newAdapter();
  }

  @Override
  public List<Map<String, Object>> getTestEvents() {
    return Utils.getSimpleTestEvents();
  }

  @Override
  public void publishEvents(List<Map<String, Object>> events) {
    for (int i = 0; i < events.size(); i++) {
      S3TestSupport.putJson(s3Client, bucket, S3TestSupport.eventKey(PREFIX, i), events.get(i));
    }
  }

  @Override
  protected IAdapterRuntimeContext getAdapterRuntimeContext() {
    return runtimeContext;
  }

  @Override
  public void close() {
    try {
      stopAdapter();
    } catch (AdapterException e) {
      throw new RuntimeException(e);
    } finally {
      if (s3Client != null) {
        if (bucket != null) {
          S3TestSupport.deleteBucket(s3Client, bucket);
        }
        s3Client.close();
      }
      if (s3Container != null) {
        s3Container.stop();
      }
    }
  }
}
