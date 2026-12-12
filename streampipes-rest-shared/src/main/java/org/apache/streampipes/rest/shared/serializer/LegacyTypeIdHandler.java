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

import org.apache.streampipes.serializers.json.LegacyTypeIds;

import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.deser.DeserializationProblemHandler;
import tools.jackson.databind.jsontype.TypeIdResolver;

/**
 * Reads a request body that names a renamed model class by its former type id, see {@link LegacyTypeIds}.
 */
class LegacyTypeIdHandler extends DeserializationProblemHandler {

  @Override
  public JavaType handleUnknownTypeId(DeserializationContext ctxt,
                                      JavaType baseType,
                                      String subTypeId,
                                      TypeIdResolver idResolver,
                                      String failureMsg) {
    return LegacyTypeIds.isFormerNameOf(subTypeId, baseType.getRawClass()) ? baseType : null;
  }
}
