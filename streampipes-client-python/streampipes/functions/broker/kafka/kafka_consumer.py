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

import logging
from collections.abc import AsyncIterator

from confluent_kafka import Consumer as KafkaConnection

from streampipes.functions.broker import Consumer
from streampipes.functions.broker.internal_broker import InternalBrokerConfig
from streampipes.functions.broker.kafka.kafka_message_fetcher import KafkaMessageFetcher
from streampipes.model.common import random_letters

logger = logging.getLogger(__name__)


class KafkaConsumer(Consumer):
    """Implementation of a consumer for Kafka"""

    async def _make_connection(self, config: InternalBrokerConfig) -> None:
        """Helper function to connect to the Kafka brokers.

        Parameters
        ----------
        config: InternalBrokerConfig
            The connection settings of the internal broker.

        Returns
        -------
        None
        """
        bootstrap_servers = ",".join(config.endpoints)
        self.kafka_consumer = KafkaConnection(
            {"bootstrap.servers": bootstrap_servers, "group.id": random_letters(6), "auto.offset.reset": "latest"}
        )
        logger.info(f"Connecting to Kafka at {bootstrap_servers}")

    async def _create_subscription(self) -> None:
        """Creates a subscription to a data stream.

        Returns
        -------
        None
        """
        self.kafka_consumer.subscribe([self.topic_name])
        logger.info(f"Subscribing to stream: {self.stream_id}")

    async def disconnect(self) -> None:
        """Closes the connection to the server.

        Returns
        -------
        None
        """
        self.kafka_consumer.close()
        logger.info(f"Stopped connection to stream: {self.stream_id}")

    def get_message(self) -> AsyncIterator:
        """Get the published messages of the subscription.

        Returns
        -------
        iterator: AsyncIterator
            An async iterator for the messages.
        """
        return KafkaMessageFetcher(self.kafka_consumer)
