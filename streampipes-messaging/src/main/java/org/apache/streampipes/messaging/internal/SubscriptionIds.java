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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Derives subscription identities for consumers of the internal event broker.
 */
public final class SubscriptionIds {

  static final int MAX_LENGTH = 200;
  private static final String PREFIX = "sp-";

  private SubscriptionIds() {
  }

  /**
   * Identity of the subscription of a pipeline element to one of its inputs.
   *
   * <p>Depends only on stable ids, so renaming a pipeline does not change it. Characters other
   * than letters, digits and {@code .} are written as {@code _} followed by the hex code of
   * their UTF-8 bytes; {@code -} only separates the parts. Different ids therefore stay
   * different. Ids longer than
   * {@value #MAX_LENGTH} characters are shortened and made unique by a hash of the full id.</p>
   */
  public static String forPipelineElementInput(String pipelineId, String elementId, int inputIndex) {
    if (elementId == null || elementId.isBlank()) {
      throw new IllegalArgumentException("A pipeline element id is required to derive a subscription id");
    }
    var id = PREFIX
        + (pipelineId == null || pipelineId.isBlank() ? "" : sanitize(pipelineId) + "-")
        + sanitize(elementId) + "-" + inputIndex;
    return id.length() <= MAX_LENGTH ? id : shorten(id);
  }

  private static String sanitize(String value) {
    var result = new StringBuilder(value.length());
    for (byte b : value.getBytes(StandardCharsets.UTF_8)) {
      var c = (char) (b & 0xFF);
      if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '.') {
        result.append(c);
      } else {
        result.append('_').append(HexFormat.of().toHexDigits(b));
      }
    }
    return result.toString();
  }

  private static String shorten(String id) {
    var hash = sha256(id).substring(0, 16);
    return id.substring(0, MAX_LENGTH - hash.length() - 1) + "-" + hash;
  }

  private static String sha256(String value) {
    try {
      var digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is not available", e);
    }
  }
}
