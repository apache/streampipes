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

package org.apache.streampipes.dataexplorer.api.edit;

/**
 * Whole numbers of edited events. Query results and JSON carry numbers as floating point values, which hold
 * integers exactly only below 2^53.
 */
public final class ExactIntegers {

  private static final double FIRST_INEXACT = 9007199254740992d;

  private ExactIntegers() {
  }

  /** True when the number is too large for a floating point value to tell it from its neighbours. */
  public static boolean exceedsDoublePrecision(Number number) {
    return Math.abs(number.doubleValue()) >= FIRST_INEXACT;
  }

  /**
   * Converts a number or its text to a long without rounding.
   *
   * @throws NumberFormatException if the value is not a whole number, or a floating point value that has
   *                               already lost digits
   */
  public static long toLong(Object value) {
    if (value instanceof Number number) {
      double asDouble = number.doubleValue();
      if (asDouble != Math.rint(asDouble) || Double.isInfinite(asDouble)) {
        throw new NumberFormatException("Not a whole number: " + value);
      }
      if ((value instanceof Double || value instanceof Float) && exceedsDoublePrecision(number)) {
        throw new NumberFormatException("Too large to be exact: " + value);
      }
      return number.longValue();
    }
    return Long.parseLong(String.valueOf(value).trim());
  }
}
