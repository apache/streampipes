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

package org.apache.streampipes.dataexplorer;

import org.apache.streampipes.commons.exceptions.SpRuntimeException;
import org.apache.streampipes.model.constants.PropertySelectorConstants;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.runtime.Event;
import org.apache.streampipes.model.runtime.field.AbstractField;

import java.util.function.Function;

public final class DatasetTimestamp {

  private DatasetTimestamp() {
  }

  public static long read(Event event, DatasetMetadata measure) {
    var field = measure.getTimestampField();
    if (field.contains(PropertySelectorConstants.PROPERTY_DELIMITER)) {
      return read(measure, field, event::getFieldBySelector);
    }
    return readColumn(event, measure, field);
  }

  public static long readColumn(Event event, DatasetMetadata measure, String columnName) {
    return read(measure, columnName, event::getFieldByRuntimeName);
  }

  private static long read(DatasetMetadata measure, String field, Function<String, AbstractField<?>> lookup) {
    try {
      return lookup.apply(field).getAsPrimitive().getAsLong();
    } catch (IllegalArgumentException | ClassCastException | SpRuntimeException e) {
      throw new ReadException(measure, e);
    }
  }

  public static class ReadException extends SpRuntimeException {

    private ReadException(DatasetMetadata measure, RuntimeException cause) {
      super("Could not read timestamp field '%s' for dataset '%s'."
          .formatted(measure.getTimestampField(), measure.getMeasureName()), cause);
    }
  }
}
