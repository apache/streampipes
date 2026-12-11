#
# Licensed to the Apache Software Foundation (ASF) under one or more
# contributor license agreements.  See the NOTICE file distributed with
# this work for additional information regarding copyright ownership.
# The ASF licenses this file to You under the Apache License, Version 2.0
# (the "License"); you may not use this file except in compliance with
# the License.  You may obtain a copy of the License at
#
#    http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#
from unittest import TestCase

from streampipes.model.common import EventGrounding, TopicDefinition
from streampipes.model.resource import DataStream


def _legacy_protocol(class_name: str, topic: str, **connection) -> dict:
    return {
        "@class": f"org.apache.streampipes.model.grounding.{class_name}",
        "brokerHostname": "broker-host-name",
        "topicDefinition": {
            "@class": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
            "actualTopicName": topic,
        },
        **connection,
    }


class TestDataStreamGrounding(TestCase):
    """Event groundings only name the topic; groundings of older servers listed transport protocols."""

    def test_reads_topic_only_grounding(self):
        data_stream = DataStream.model_validate(
            {
                "elementId": "some-random-id",
                "eventGrounding": {
                    "topicDefinition": {
                        "@class": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
                        "actualTopicName": "actual-topic-name",
                    }
                },
            }
        )

        self.assertEqual("actual-topic-name", data_stream.event_grounding.topic_definition.actual_topic_name)
        self.assertEqual(
            {
                "topicDefinition": {
                    "@class": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
                    "actualTopicName": "actual-topic-name",
                }
            },
            data_stream.to_dict()["eventGrounding"],
        )

    def test_reads_legacy_grounding_as_topic_of_the_first_protocol(self):
        data_stream = DataStream.model_validate(
            {
                "elementId": "some-random-id",
                "eventGrounding": {
                    "transportProtocols": [
                        _legacy_protocol("KafkaTransportProtocol", "first", kafkaPort=50),
                        _legacy_protocol("NatsTransportProtocol", "second", port=4222),
                    ],
                    "transportFormats": [{"rdfType": ["http://sepa.event-processing.org/sepa#json"]}],
                },
            }
        )

        self.assertEqual("first", data_stream.event_grounding.topic_definition.actual_topic_name)
        self.assertEqual(["topicDefinition"], list(data_stream.to_dict()["eventGrounding"].keys()))

    def test_topic_definition_wins_over_legacy_protocols(self):
        grounding = EventGrounding.model_validate(
            {
                "topicDefinition": {"actualTopicName": "current"},
                "transportProtocols": [_legacy_protocol("NatsTransportProtocol", "legacy")],
            }
        )

        self.assertEqual("current", grounding.topic_definition.actual_topic_name)

    def test_legacy_grounding_without_topic_gets_a_generated_one(self):
        grounding = EventGrounding.model_validate({"transportProtocols": [{"@class": "x"}, "invalid"]})

        self.assertTrue(grounding.topic_definition.actual_topic_name.startswith("org.apache.streampipes.connect."))
        mixed = EventGrounding.model_validate(
            {"transportProtocols": "invalid", "topicDefinition": {"actualTopicName": "t"}}
        )
        self.assertEqual("t", mixed.topic_definition.actual_topic_name)

    def test_python_names_are_accepted(self):
        grounding = EventGrounding(topic_definition=TopicDefinition(actual_topic_name="t"))

        self.assertEqual("t", grounding.topic_definition.actual_topic_name)
