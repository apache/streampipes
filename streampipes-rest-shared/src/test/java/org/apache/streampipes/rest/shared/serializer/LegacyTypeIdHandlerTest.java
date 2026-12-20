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

package org.apache.streampipes.rest.shared.serializer;

import org.apache.streampipes.model.dataset.DatasetMetadata;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.exc.InvalidTypeIdException;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Clients built against a version before 0.99.0 name a dataset by its former model class.
 */
public class LegacyTypeIdHandlerTest {

  private static JsonMapper streamPipesMapper() {
    var builder = JsonMapper.builder();
    new JacksonConfiguration().jsonMapperBuilderCustomizer().customize(builder);
    return builder.build();
  }

  private static String dataset(String typeId) {
    return """
        {"@class": "%s", "measureName": "machine", "timestampField": "s0::timestamp"}
        """.formatted(typeId);
  }

  @Test
  public void readsDatasetWithFormerTypeId() {
    var result = streamPipesMapper().readValue(
        dataset("org.apache.streampipes.model.datalake.DataLakeMeasure"), DatasetMetadata.class);

    assertEquals(DatasetMetadata.class, result.getClass());
    assertEquals("machine", result.getMeasureName());
  }

  @Test
  public void readsDatasetWithCurrentTypeId() {
    var result = streamPipesMapper().readValue(dataset(DatasetMetadata.class.getName()), DatasetMetadata.class);

    assertEquals("machine", result.getMeasureName());
  }

  @Test
  public void rejectsUnknownTypeId() {
    assertThrows(InvalidTypeIdException.class,
        () -> streamPipesMapper().readValue(
            dataset("org.apache.streampipes.model.dataset.Unknown"), DatasetMetadata.class));
  }
}
