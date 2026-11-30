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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ObjectKeyPatternTest {

  @ParameterizedTest(name = "\"{0}\" matches \"{1}\" -> {2}")
  @CsvSource({
      // single star stays inside one key segment
      "input/*.json,       input/a.json,          true",
      "input/*.json,       input/.json,           true",
      "input/*.json,       input/sub/a.json,      false",
      "input/*.json,       input/a.csv,           false",
      "input/*.json,       other/a.json,          false",
      // double star crosses segment boundaries
      "input/**.json,      input/a.json,          true",
      "input/**.json,      input/sub/deep/a.json, true",
      "**,                 any/key/at/all.txt,    true",
      // question mark is exactly one character, never a slash
      "data-?.csv,         data-1.csv,            true",
      "data-?.csv,         data-12.csv,           false",
      "data-?.csv,         data-.csv,             false",
      "data-?.csv,         data-/.csv,            false",
      // regex metacharacters are matched literally
      "a.b+c(1).json,      a.b+c(1).json,         true",
      "a.b+c(1).json,      aXb+c(1).json,         false",
      "a.b+c(1).json,      a.bbc(1).json,         false",
      "file[1].txt,        file[1].txt,           true",
      "file[1].txt,        file1.txt,             false",
      // patterns without wildcards need an exact match
      "exact/key.json,     exact/key.json,        true",
      "exact/key.json,     exact/key.json.bak,    false",
      "exact/key.json,     prefix/exact/key.json, false"
  })
  void matchesKeys(String pattern, String key, boolean expected) {
    assertEquals(expected, ObjectKeyPattern.compile(pattern).matches(key));
  }

  @ParameterizedTest(name = "literal prefix of \"{0}\" is \"{1}\"")
  @CsvSource({
      "input/2026/*.json,  input/2026/",
      "input/data-?.csv,   input/data-",
      "exact/key.json,     exact/key.json",
      "*.json,             ''",
      "?abc,               ''",
      "logs/**,            logs/"
  })
  void literalPrefixStopsAtFirstWildcard(String pattern, String expectedPrefix) {
    assertEquals(expectedPrefix, ObjectKeyPattern.compile(pattern).literalPrefix());
  }

  @Test
  void surroundingWhitespaceIsStripped() {
    var pattern = ObjectKeyPattern.compile("  input/*.json \t");

    assertEquals("input/*.json", pattern.toString());
    assertEquals("input/", pattern.literalPrefix());
    assertTrue(pattern.matches("input/a.json"));
  }

  @Test
  void nullKeyNeverMatches() {
    assertFalse(ObjectKeyPattern.compile("**").matches(null));
  }

  @Test
  void nullPatternIsRejected() {
    assertThrows(NullPointerException.class, () -> ObjectKeyPattern.compile(null));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "\t  \n"})
  void blankPatternIsRejected(String pattern) {
    assertThrows(IllegalArgumentException.class, () -> ObjectKeyPattern.compile(pattern));
  }
}