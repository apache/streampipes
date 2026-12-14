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

package org.apache.streampipes.extensions.connectors.plc.adapter.sunspec;

final class SunSpecErrors {

  private static final int MAX_CAUSE_DEPTH = 20;

  private SunSpecErrors() {
  }

  /**
   * Describes an error for users: the message plus its root cause, which the connection cache
   * otherwise hides behind "Error acquiring lease for connection".
   */
  static String describe(Throwable error) {
    var root = error;
    // the depth limit guards against cause chains that loop
    for (int depth = 0; depth < MAX_CAUSE_DEPTH && root.getCause() != null && root.getCause() != root; depth++) {
      root = root.getCause();
    }
    var message = error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName();
    if (root == error || root.getMessage() == null || message.contains(root.getMessage())) {
      return message;
    }
    return message + " (" + root.getMessage() + ")";
  }
}
