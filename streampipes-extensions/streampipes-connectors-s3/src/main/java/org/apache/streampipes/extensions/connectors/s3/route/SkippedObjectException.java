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

package org.apache.streampipes.extensions.connectors.s3.route;

/**
 * The adapter stops trying to read an object and leaves it in the bucket.
 */
public class SkippedObjectException extends Exception {

  private static final long serialVersionUID = 1L;

  private SkippedObjectException(String message, Throwable cause) {
    super(message, cause);
  }

  static SkippedObjectException afterReadFailed(String objectKey, AfterReadAction action, Throwable cause) {
    return new SkippedObjectException(
        ("All events of '%s' were emitted, but the after-read action '%s' failed: %s. The object stays in "
            + "the bucket and is skipped, because reading it again would duplicate its events.")
            .formatted(objectKey, action.internalId(), cause.getMessage()), cause);
  }

  static SkippedObjectException attemptsExhausted(String objectKey, int attempts, Throwable cause) {
    return new SkippedObjectException(
        "Reading '%s' failed %d times, last with: %s. The object stays in the bucket and is skipped."
            .formatted(objectKey, attempts, cause.getMessage()), cause);
  }
}
