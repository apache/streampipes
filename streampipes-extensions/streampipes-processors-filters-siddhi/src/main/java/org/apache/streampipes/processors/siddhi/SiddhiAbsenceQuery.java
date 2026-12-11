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

package org.apache.streampipes.processors.siddhi;

import org.apache.streampipes.wrapper.siddhi.SiddhiAppConfig;
import org.apache.streampipes.wrapper.siddhi.SiddhiAppConfigBuilder;
import org.apache.streampipes.wrapper.siddhi.SiddhiQueryBuilder;
import org.apache.streampipes.wrapper.siddhi.model.SiddhiProcessorParams;
import org.apache.streampipes.wrapper.siddhi.query.InsertIntoClause;

public final class SiddhiAbsenceQuery {

  public static final String DURATION = "duration";

  private SiddhiAbsenceQuery() {
  }

  public static SiddhiAppConfig create(SiddhiProcessorParams params,
                                       String outputStream,
                                       String selectClause) {
    return create(params, outputStream, selectClause, "");
  }

  public static SiddhiAppConfig create(SiddhiProcessorParams params,
                                       String outputStream,
                                       String selectClause,
                                       String streamDeclaration) {
    int duration = params.getParams().extractor().singleValueParameter(DURATION, Integer.class);
    String fromClause = "from every not " + params.getInputStreamNames().get(0) + " for " + duration + " sec";
    // Keep an inline declaration before the absence query when the processor supplies one.
    if (!streamDeclaration.isEmpty()) {
      fromClause = streamDeclaration + "\n" + fromClause;
    }

    return SiddhiAppConfigBuilder.create()
        .addQuery(SiddhiQueryBuilder.create(fromClause, InsertIntoClause.create(outputStream))
            .withSelectClause(selectClause)
            .build())
        .build();
  }
}
