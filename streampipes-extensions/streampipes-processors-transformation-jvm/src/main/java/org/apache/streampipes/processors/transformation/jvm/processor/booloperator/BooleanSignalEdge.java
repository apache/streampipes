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

package org.apache.streampipes.processors.transformation.jvm.processor.booloperator;

import org.apache.streampipes.model.staticproperty.Option;
import org.apache.streampipes.sdk.helpers.Options;

import java.util.List;

public enum BooleanSignalEdge {
  BOTH,
  RISING,
  FALLING,
  NONE;

  public static final String BOTH_OPTION = "BOTH";
  public static final String RISING_OPTION = "FALSE -> TRUE";
  public static final String FALLING_OPTION = "TRUE -> FALSE";

  public static List<Option> options() {
    return Options.from(BOTH_OPTION, RISING_OPTION, FALLING_OPTION);
  }

  public static BooleanSignalEdge fromOption(String option, BooleanSignalEdge unknownOption) {
    return switch (option) {
      case BOTH_OPTION -> BOTH;
      case RISING_OPTION -> RISING;
      case FALLING_OPTION -> FALLING;
      default -> unknownOption;
    };
  }

  public boolean matches(boolean previous, boolean current) {
    return switch (this) {
      case BOTH -> previous != current;
      case RISING -> !previous && current;
      case FALLING -> previous && !current;
      case NONE -> false;
    };
  }
}
