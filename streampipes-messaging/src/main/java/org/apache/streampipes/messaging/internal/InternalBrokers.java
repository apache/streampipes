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

package org.apache.streampipes.messaging.internal;

import java.util.Optional;

/**
 * Holds the {@link InternalBroker} of this process for code that cannot receive it by injection.
 *
 * <p>The first configuration wins. A later broker, with equal or different settings, does not
 * replace it, so running elements never switch brokers; the caller reports the difference.</p>
 */
public enum InternalBrokers {

  INSTANCE;

  public enum ConfigurationResult {
    /** No broker was configured before; the given settings are now active. */
    CONFIGURED,
    /** The given settings equal the active ones. */
    UNCHANGED,
    /** The given settings differ from the active ones, which stay in use. */
    CHANGED
  }

  private volatile InternalBroker broker;

  public synchronized ConfigurationResult configure(InternalBroker candidate) {
    if (broker == null) {
      broker = candidate;
      return ConfigurationResult.CONFIGURED;
    }
    return broker.getSettings().equals(candidate.getSettings())
        ? ConfigurationResult.UNCHANGED
        : ConfigurationResult.CHANGED;
  }

  public Optional<InternalBroker> current() {
    return Optional.ofNullable(broker);
  }

  public InternalBroker get() {
    var current = broker;
    if (current == null) {
      throw new IllegalStateException("The internal broker is not configured yet");
    }
    return current;
  }

  /**
   * Removes the configured broker. Intended for tests.
   */
  public synchronized void reset() {
    broker = null;
  }
}
