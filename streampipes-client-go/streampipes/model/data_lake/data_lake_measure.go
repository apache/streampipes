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

package data_lake

import "github.com/apache/streampipes/streampipes-client-go/streampipes/model"

// DataLakeMeasure is the legacy representation of a dataset.
//
// Deprecated: since 0.99.0, scheduled for removal in the release following 0.99.0. Use DatasetMetadata instead.
// StreamPipes no longer returns the PipelineIsRunning field; it is kept here for compatibility and is always false.
type DataLakeMeasure struct {
	MeasureName          string            `json:"measureName"`
	StorageName          string            `json:"storageName,omitempty"`
	Description          string            `json:"description,omitempty"`
	TimestampField       string            `json:"timestampField"`
	EventSchema          model.EventSchema `json:"eventSchema,omitempty"`
	PipelineId           string            `json:"pipelineId,omitempty"`
	PipelineName         string            `json:"pipelineName,omitempty"`
	PipelineIsRunning    bool              `json:"pipelineIsRunning"`
	SchemaVersion        string            `json:"schemaVersion,omitempty"`
	SchemaUpdateStrategy string            `json:"schemaUpdateStrategy,omitempty"`
	ElementId            string            `json:"elementId"`
}
