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

package org.apache.streampipes.extensions.connectors.s3.runtime;

import org.apache.streampipes.extensions.connectors.s3.route.S3IngestSettings;
import org.apache.streampipes.extensions.connectors.s3.route.S3ObjectStore;

import software.amazon.awssdk.services.s3.S3Client;

import java.io.InputStream;

public class S3BucketObjectStore implements S3ObjectStore {

  private final S3Client client;
  private final S3IngestSettings settings;

  public S3BucketObjectStore(S3Client client, S3IngestSettings settings) {
    this.client = client;
    this.settings = settings;
  }

  @Override
  public InputStream open(String objectKey) {
    return client.getObject(request -> request.bucket(bucket()).key(objectKey));
  }

  @Override
  public void afterRead(String objectKey) {
    switch (settings.afterRead()) {
      case MOVE -> {
        // Copy first: if the copy fails the object is still in the source bucket.
        client.copyObject(request -> request
            .sourceBucket(bucket())
            .sourceKey(objectKey)
            .destinationBucket(settings.archiveBucket())
            .destinationKey(objectKey));
        delete(objectKey);
      }
      case DELETE -> delete(objectKey);
      case KEEP_IN_MEMORY, KEEP_PERSISTENT -> {
        // The bucket is left untouched.
      }
      default -> throw new IllegalStateException("Unhandled action: " + settings.afterRead());
    }
  }

  private void delete(String objectKey) {
    client.deleteObject(request -> request.bucket(bucket()).key(objectKey));
  }

  private String bucket() {
    return settings.connection().bucket();
  }
}
