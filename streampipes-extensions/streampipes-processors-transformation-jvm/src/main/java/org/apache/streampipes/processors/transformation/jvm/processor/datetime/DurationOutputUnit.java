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
package org.apache.streampipes.processors.transformation.jvm.processor.datetime;

import org.apache.streampipes.model.staticproperty.Option;
import org.apache.streampipes.sdk.helpers.Options;

import java.util.List;

public final class DurationOutputUnit {

  public static final String MILLISECONDS = "Milliseconds";
  public static final String SECONDS = "Seconds";
  public static final String MINUTES = "Minutes";

  private DurationOutputUnit() {
  }

  public static List<Option> options() {
    return Options.from(MILLISECONDS, SECONDS, MINUTES);
  }

  public static double divisor(String outputUnit) {
    if (outputUnit.equals(SECONDS)) {
      return 1000.0;
    } else if (outputUnit.equals(MINUTES)) {
      return 60000.0;
    }
    return 1.0;
  }
}
