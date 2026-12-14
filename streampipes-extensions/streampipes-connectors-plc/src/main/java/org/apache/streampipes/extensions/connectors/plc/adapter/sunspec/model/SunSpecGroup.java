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

import java.util.List;

/**
 * A group of points in a SunSpec model definition. The top-level group of a model holds its fixed
 * points; nested groups may repeat, such as the per-input modules of the MPPT model.
 *
 * @param name   the group name, e.g. {@code module}
 * @param label  human-readable label, may be {@code null}
 * @param points the group's points, in register order
 * @param groups nested groups that follow the points
 * @param count  how often the group repeats: a number, the name of a point holding the number,
 *               or {@code null}/{@code 0} for "as often as the model length allows"
 */
public record SunSpecGroup(String name,
                           String label,
                           List<SunSpecPoint> points,
                           List<SunSpecGroup> groups,
                           String count) {

  /**
   * @return number of registers of one instance of this group, counting nested groups only when
   *     their repetition is a fixed number
   */
  public int size() {
    int size = points.stream().mapToInt(SunSpecPoint::size).sum();
    for (SunSpecGroup group : groups) {
      size += group.fixedCount() * group.size();
    }
    return size;
  }

  /**
   * @return the repetition count if it is a fixed positive number, otherwise {@code 0}
   */
  public int fixedCount() {
    if (count == null) {
      return 0;
    }
    try {
      return Math.max(Integer.parseInt(count), 0);
    } catch (NumberFormatException e) {
      return 0;
    }
  }
}
