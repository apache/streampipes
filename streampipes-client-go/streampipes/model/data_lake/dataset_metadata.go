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

// DatasetMetadata describes a dataset stored in StreamPipes (name, timestamp field, schema and producing pipeline).
// It mirrors the backend model org.apache.streampipes.model.dataset.DatasetMetadata.
//
// ElementId identifies the dataset. MeasureName is the dataset's current name, which is unique but can be changed.
// StorageName is the name of the underlying table in the time-series store; it is assigned by StreamPipes
// when the dataset is created and never changes. Description is optional free text set by the user.
type DatasetMetadata struct {
	MeasureName          string            `json:"measureName"`
	StorageName          string            `json:"storageName,omitempty"`
	Description          string            `json:"description,omitempty"`
	TimestampField       string            `json:"timestampField"`
	EventSchema          model.EventSchema `json:"eventSchema,omitempty"`
	PipelineId           string            `json:"pipelineId,omitempty"`
	PipelineName         string            `json:"pipelineName,omitempty"`
	SchemaVersion        string            `json:"schemaVersion,omitempty"`
	SchemaUpdateStrategy string            `json:"schemaUpdateStrategy,omitempty"`
	ElementId            string            `json:"elementId"`
}
