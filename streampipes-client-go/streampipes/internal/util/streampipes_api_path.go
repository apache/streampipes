//
// Licensed to the Apache Software Foundation (ASF) under one or more
// contributor license agreements.  See the NOTICE file distributed with
// this work for additional information regarding copyright ownership.
// The ASF licenses this file to You under the Apache License, Version 2.0
// (the "License"); you may not use this file except in compliance with
// the License.  You may obtain a copy of the License at
//
//    http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.
//

package util

import (
	"net/url"
	"strings"
)

func NewStreamPipesApiPath(baseUrl string, streamPipesUrl string, parameters []string) string {
	path := []string{baseUrl, streamPipesUrl}
	path = append(path, parameters...)
	return join(path)
}

func join(path []string) string {
	if path == nil {
		return ""
	}
	if len(path) == 1 {
		return path[0]
	}
	url := strings.Join(path, "/")
	return url
}

// EscapePathSegment percent-encodes a value such as a dataset name as a single URL path segment, so that
// characters like '#', '?' or '%' stay part of the value.
func EscapePathSegment(identifier string) string {
	return url.PathEscape(identifier)
}
