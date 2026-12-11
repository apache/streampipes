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

package org.apache.streampipes.service.extensions;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Ends the process of an extension service that cannot continue, so that its orchestrator
 * starts it again. Shutdown hooks run as usual, including the deregistration at core.
 */
final class ServiceExit {

  static final int EXIT_CODE = 1;

  private static final AtomicBoolean EXITING = new AtomicBoolean();

  private ServiceExit() {
  }

  /**
   * Exits on a separate thread: the caller may hold locks or run on a callback thread
   * (e.g. of a NATS connection) that the shutdown hooks need.
   */
  static void exitAsync() {
    if (EXITING.compareAndSet(false, true)) {
      Thread.ofPlatform().name("streampipes-service-exit").start(() -> System.exit(EXIT_CODE));
    }
  }

  /**
   * Whether the exit has been triggered. Work that would announce the service to core as
   * ready, such as the readiness handshake, must not start once this is true.
   */
  static boolean isExiting() {
    return EXITING.get();
  }
}
