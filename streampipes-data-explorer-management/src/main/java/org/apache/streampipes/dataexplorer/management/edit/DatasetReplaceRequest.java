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

/**
 * Replaces text in the values of one string column.
 *
 * @param column        runtime name of a string measurement property or of a dimension property
 * @param search        the text to look for, never empty
 * @param replacement   the text that takes its place, may be empty
 * @param wholeValue    true to change only values that equal the search text, false to change every occurrence
 * @param caseSensitive true to distinguish upper and lower case when searching
 * @param startDate     optional inclusive lower time bound in epoch milliseconds
 * @param endDate       optional inclusive upper time bound in epoch milliseconds
 */
public record DatasetReplaceRequest(String column,
                                    String search,
                                    String replacement,
                                    boolean wholeValue,
                                    boolean caseSensitive,
                                    Long startDate,
                                    Long endDate) {
}
