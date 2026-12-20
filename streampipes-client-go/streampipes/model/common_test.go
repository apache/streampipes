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

package model

import (
	"encoding/json"
	"testing"
)

func TestEventGroundingReadsTopicDefinition(t *testing.T) {
	var grounding EventGrounding
	data := `{"topicDefinition": {"@class": "org.apache.streampipes.model.grounding.SimpleTopicDefinition", "actualTopicName": "events"}}`
	if err := json.Unmarshal([]byte(data), &grounding); err != nil {
		t.Fatal(err)
	}
	if grounding.TopicDefinition.ActualTopicName != "events" {
		t.Fatalf("unexpected topic %q", grounding.TopicDefinition.ActualTopicName)
	}
}

func TestEventGroundingReadsLegacyTransportProtocols(t *testing.T) {
	var grounding EventGrounding
	data := `{"transportProtocols": [
		{"@class": "org.apache.streampipes.model.grounding.NatsTransportProtocol", "brokerHostname": "nats", "port": 4222},
		{"@class": "org.apache.streampipes.model.grounding.KafkaTransportProtocol", "kafkaPort": 9092,
		 "topicDefinition": {"actualTopicName": "first"}},
		{"@class": "org.apache.streampipes.model.grounding.NatsTransportProtocol",
		 "topicDefinition": {"actualTopicName": "second"}}
	], "transportFormats": [{"rdfType": ["http://sepa.event-processing.org/sepa#json"]}]}`
	if err := json.Unmarshal([]byte(data), &grounding); err != nil {
		t.Fatal(err)
	}
	if grounding.TopicDefinition.ActualTopicName != "first" {
		t.Fatalf("unexpected topic %q", grounding.TopicDefinition.ActualTopicName)
	}
}

func TestEventGroundingWritesTopicOnly(t *testing.T) {
	grounding := EventGrounding{TopicDefinition: TopicDefinition{ActualTopicName: "events"}}
	data, err := json.Marshal(grounding)
	if err != nil {
		t.Fatal(err)
	}
	expected := `{"topicDefinition":{"actualTopicName":"events","@class":""}}`
	if string(data) != expected {
		t.Fatalf("unexpected json %s", data)
	}
}

func TestEventGroundingWithoutTopicIsEmpty(t *testing.T) {
	grounding := EventGrounding{TopicDefinition: TopicDefinition{ActualTopicName: "stale"}}
	if err := json.Unmarshal([]byte(`{"transportProtocols": []}`), &grounding); err != nil {
		t.Fatal(err)
	}
	if grounding.TopicDefinition.ActualTopicName != "" {
		t.Fatalf("unexpected topic %q", grounding.TopicDefinition.ActualTopicName)
	}
}
