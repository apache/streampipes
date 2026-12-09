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

package org.apache.streampipes.service.base.health;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Problems that make this service report itself unhealthy on its health endpoint.
 *
 * <p>Components report a problem under their own key and clear it once resolved. Core
 * treats a service that stays unhealthy like an unreachable one.</p>
 */
public enum ServiceHealthState {

  INSTANCE;

  private final Map<String, String> problems = new ConcurrentHashMap<>();

  public void reportProblem(String key, String description) {
    problems.put(key, description);
  }

  public void clearProblem(String key) {
    problems.remove(key);
  }

  public boolean isHealthy() {
    return problems.isEmpty();
  }

  public Map<String, String> getProblems() {
    return Map.copyOf(problems);
  }
}
