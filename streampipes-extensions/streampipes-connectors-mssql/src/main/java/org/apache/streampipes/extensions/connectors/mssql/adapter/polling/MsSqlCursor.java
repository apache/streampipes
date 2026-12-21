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

package org.apache.streampipes.extensions.connectors.mssql.adapter.polling;

import java.math.BigDecimal;
import java.util.List;

public record MsSqlCursor(BigDecimal primary, List<Object> tieBreakers) {

  public MsSqlCursor {
    tieBreakers = List.copyOf(tieBreakers);
  }

  public MsSqlCursor(BigDecimal primary) {
    this(primary, List.of());
  }

  boolean follows(MsSqlCursor previous) {
    if (tieBreakers.size() != previous.tieBreakers.size()) {
      return false;
    }
    int comparison = primary.compareTo(previous.primary);
    for (int i = 0; comparison == 0 && i < tieBreakers.size(); i++) {
      Object current = tieBreakers.get(i);
      Object prior = previous.tieBreakers.get(i);
      if (current instanceof Number && prior instanceof Number) {
        comparison = new BigDecimal(current.toString()).compareTo(new BigDecimal(prior.toString()));
      } else if (!current.equals(prior)) {
        // The JDBC query verifies text order with the source collation.
        return true;
      }
    }
    return comparison > 0;
  }
}
