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

package org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.model;

import java.util.Map;

/**
 * A point of a SunSpec model definition.
 *
 * @param name        the point name, e.g. {@code W}
 * @param label       human-readable label, may be {@code null}
 * @param type        the point type, or {@code null} if this adapter does not know it (the point is skipped)
 * @param size        number of registers the point occupies
 * @param scaleFactor name of the scale factor point (or a literal exponent), {@code null} if unscaled
 * @param units       unit symbol as given by SunSpec, e.g. {@code W}, may be {@code null}
 * @param symbols     enum or bitfield symbols by value, empty if none
 */
public record SunSpecPoint(String name,
                           String label,
                           SunSpecPointType type,
                           int size,
                           String scaleFactor,
                           String units,
                           Map<Long, String> symbols) {
}
