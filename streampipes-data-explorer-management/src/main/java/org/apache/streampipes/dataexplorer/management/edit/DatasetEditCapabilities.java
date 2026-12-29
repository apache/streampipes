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

package org.apache.streampipes.dataexplorer.management.edit;

import java.util.List;

/**
 * @param supported         true if the configured storage can change individual events
 * @param maxRowsPerRequest upper bound of rows in one update or delete request
 * @param storageMismatches properties that the storage holds in another role than the schema of the dataset says;
 *                          if there are any, a change can affect more events than the ones it names and is only
 *                          made on explicit request
 */
public record DatasetEditCapabilities(boolean supported, int maxRowsPerRequest, List<String> storageMismatches) {
}
