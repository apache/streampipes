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

import json
import logging
from typing import Any

from confluent_kafka import Producer

from streampipes.functions.broker import Publisher
from streampipes.functions.broker.internal_broker import InternalBrokerConfig

logger = logging.getLogger(__name__)


class KafkaPublisher(Publisher):
    """Implementation of a publisher for Kafka"""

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
        self.kafka_producer = Producer({"bootstrap.servers": bootstrap_servers})
        logger.info(f"Connecting to Kafka at {bootstrap_servers}")

    async def publish_event(self, event: dict[str, Any]):
        """Publish an event to a connected data stream.

        Parameters
        ----------
        event: Dict[str, Any]
            The event to be published.

        Returns
        -------
        None
        """
        self.kafka_producer.produce(topic=self.topic_name, value=json.dumps(event).encode("utf-8"))
        self.kafka_producer.flush()

    async def disconnect(self) -> None:
        """Closes the connection to the server.

        Returns
        -------
        None
        """
        logger.info(f"Stopped connection to stream: {self.stream_id}")
