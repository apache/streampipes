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

package org.apache.streampipes.commons.parser;

public final class DecimalStrings {

  private DecimalStrings() {
  }

  /**
   * Checks whether the given text is a plain decimal number: an optional leading minus sign,
   * digits and at most one decimal point which is not the last character, e.g. {@code "6"},
   * {@code "-6.5"} or {@code ".5"}.
   *
   * <p>Anything else {@link Double#parseDouble(String)} would accept is rejected on purpose, so
   * that such text stays text: a leading plus sign, surrounding whitespace, exponents
   * ({@code "1e5"}), type suffixes ({@code "12F"}, {@code "12d"}), {@code "NaN"} and
   * {@code "Infinity"}.</p>
   *
   * @param text the text to check
   * @return {@code true} if the text is a plain decimal number
   */
  public static boolean isPlainDecimal(String text) {
    if (text == null || text.isEmpty() || text.charAt(text.length() - 1) == '.') {
      return false;
    }
    var digits = 0;
    var decimalPointSeen = false;
    for (int i = text.charAt(0) == '-' ? 1 : 0; i < text.length(); i++) {
      var c = text.charAt(i);
      if (c == '.') {
        if (decimalPointSeen) {
          return false;
        }
        decimalPointSeen = true;
      } else if (Character.isDigit(c)) {
        digits++;
      } else {
        return false;
      }
    }
    return digits > 0;
  }
}
