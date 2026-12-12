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

package org.apache.streampipes.processors.filters.jvm.processor.util;

import java.util.Arrays;

/** The numerical comparison shared by the JVM filter processors. */
public enum NumericComparison {
  LT("<"),
  LE("<="),
  GT(">"),
  GE(">="),
  EQ("=="),
  NE("!=");

  // A difference exactly at this tolerance satisfies neither == nor !=.
  private static final double EQUALITY_TOLERANCE = 0.000001;

  private final String symbol;

  NumericComparison(String symbol) {
    this.symbol = symbol;
  }

  public static String[] symbols() {
    return Arrays.stream(values())
        .map(comparison -> comparison.symbol)
        .toArray(String[]::new);
  }

  public static NumericComparison fromSymbol(String symbol) {
    for (var comparison : values()) {
      if (symbol.equals(comparison.symbol)) {
        return comparison;
      }
    }
    // Keep the historical default for unrecognized operator strings.
    return GT;
  }

  public boolean matches(double value, double threshold) {
    return switch (this) {
      case LT -> value < threshold;
      case LE -> value <= threshold;
      case GT -> value > threshold;
      case GE -> value >= threshold;
      case EQ -> Math.abs(value - threshold) < EQUALITY_TOLERANCE;
      case NE -> Math.abs(value - threshold) > EQUALITY_TOLERANCE;
    };
  }
}
