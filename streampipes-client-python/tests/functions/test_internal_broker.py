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
import asyncio
import os
import warnings
from unittest import TestCase
from unittest.mock import AsyncMock, patch

from streampipes.functions.broker import (
    KafkaConsumer,
    KafkaPublisher,
    NatsConsumer,
    NatsPublisher,
    SupportedBroker,
    configure_internal_broker,
    get_broker,
    resolve_internal_broker,
)
from streampipes.functions.broker.broker_handler import get_broker_description
from streampipes.functions.broker.internal_broker import reset_internal_broker
from streampipes.functions.utils.data_stream_generator import create_data_stream

_BROKER_VARIABLES = (
    "SP_PRIORITIZED_PROTOCOL",
    "SP_NATS_HOST",
    "SP_NATS_PORT",
    "SP_NATS_TOKEN",
    "SP_KAFKA_HOST",
    "SP_KAFKA_PORT",
    "BROKER-HOST",
    "KAFKA-PORT",
)


class TestInternalBroker(TestCase):
    def setUp(self) -> None:
        self.environment = patch.dict(os.environ, {}, clear=False)
        self.environment.start()
        for variable in _BROKER_VARIABLES:
            os.environ.pop(variable, None)
        reset_internal_broker()

    def tearDown(self) -> None:
        reset_internal_broker()
        self.environment.stop()

    def test_defaults_to_nats_of_the_deployment(self):
        config = resolve_internal_broker()

        self.assertEqual(SupportedBroker.NATS, config.broker)
        self.assertEqual(["nats:4222"], config.endpoints)
        self.assertIsNone(config.token)

    def test_prioritized_protocol_selects_the_default_broker(self):
        os.environ["SP_PRIORITIZED_PROTOCOL"] = "kafka"

        self.assertEqual(["kafka:9092"], resolve_internal_broker().endpoints)

    def test_unsupported_protocol_is_rejected(self):
        os.environ["SP_PRIORITIZED_PROTOCOL"] = "mqtt"

        with self.assertRaises(ValueError):
            resolve_internal_broker()

    def test_configured_broker_strips_schemes(self):
        configure_internal_broker("NATS", ["nats://a:1", "b:2"])

        self.assertEqual(["a:1", "b:2"], resolve_internal_broker().endpoints)

    def test_explicit_environment_overrides_configured_endpoints(self):
        configure_internal_broker(SupportedBroker.NATS, ["nats://broker:4222"])
        os.environ["SP_NATS_HOST"] = "localhost"
        os.environ["SP_NATS_TOKEN"] = "secret"

        config = resolve_internal_broker()

        self.assertEqual(["localhost:4222"], config.endpoints)
        self.assertEqual("secret", config.token)
        self.assertNotIn("secret", repr(config))

    def test_endpoints_without_port_get_the_default_port(self):
        configure_internal_broker(SupportedBroker.KAFKA, ["kafka-1", "kafka-2:9093"])

        self.assertEqual(["kafka-1:9092", "kafka-2:9093"], resolve_internal_broker().endpoints)

    def test_partial_override_of_an_endpoint_without_port(self):
        configure_internal_broker(SupportedBroker.NATS, ["mynats"])
        os.environ["SP_NATS_HOST"] = "localhost"

        self.assertEqual(["localhost:4222"], resolve_internal_broker().endpoints)

        del os.environ["SP_NATS_HOST"]
        os.environ["SP_NATS_PORT"] = "4223"

        self.assertEqual(["mynats:4223"], resolve_internal_broker().endpoints)

    def test_kafka_port_alone_keeps_the_host(self):
        configure_internal_broker(SupportedBroker.KAFKA)
        os.environ["SP_KAFKA_PORT"] = "9094"
        os.environ["SP_NATS_TOKEN"] = "unused"

        config = resolve_internal_broker()

        self.assertEqual(["kafka:9094"], config.endpoints)
        self.assertIsNone(config.token)

    def test_legacy_variables_still_apply_with_a_warning(self):
        configure_internal_broker(SupportedBroker.KAFKA)
        os.environ["BROKER-HOST"] = "localhost"
        os.environ["KAFKA-PORT"] = "9094"

        with warnings.catch_warnings(record=True) as caught:
            warnings.simplefilter("always")
            endpoints = resolve_internal_broker().endpoints

        self.assertEqual(["localhost:9094"], endpoints)
        self.assertEqual(2, len([w for w in caught if issubclass(w.category, DeprecationWarning)]))

    def test_explicit_variables_take_precedence_over_legacy_ones(self):
        os.environ["BROKER-HOST"] = "legacy"
        os.environ["SP_NATS_HOST"] = "current"

        self.assertEqual(["current:4222"], resolve_internal_broker().endpoints)

    def test_get_broker_follows_the_internal_broker(self):
        self.assertIsInstance(get_broker(), NatsConsumer)
        self.assertIsInstance(get_broker(is_publisher=True), NatsPublisher)

        configure_internal_broker(SupportedBroker.KAFKA)

        self.assertIsInstance(get_broker(), KafkaConsumer)
        self.assertIsInstance(get_broker(is_publisher=True), KafkaPublisher)
        self.assertEqual(SupportedBroker.KAFKA, get_broker_description())

    def test_data_stream_arguments_are_deprecated(self):
        with warnings.catch_warnings(record=True) as caught:
            warnings.simplefilter("always")
            stream = create_data_stream("s", attributes={}, stream_id="s 1", broker=SupportedBroker.KAFKA)
            get_broker_description(stream)

        self.assertEqual("org.apache.streampipes.connect.s1", stream.event_grounding.topic_definition.actual_topic_name)
        self.assertEqual(2, len([w for w in caught if issubclass(w.category, DeprecationWarning)]))

    @patch("streampipes.functions.broker.nats.nats_consumer.connect", new_callable=AsyncMock)
    def test_nats_connects_to_all_endpoints_with_the_token(self, connect: AsyncMock):
        configure_internal_broker(SupportedBroker.NATS, ["a:1", "b:2"])
        os.environ["SP_NATS_TOKEN"] = "secret"

        asyncio.run(NatsConsumer()._make_connection(resolve_internal_broker()))

        connect.assert_awaited_once_with(["nats://a:1", "nats://b:2"], token="secret")
