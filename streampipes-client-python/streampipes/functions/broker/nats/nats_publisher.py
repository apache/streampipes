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

from nats import connect

from streampipes.functions.broker import Publisher
from streampipes.functions.broker.internal_broker import InternalBrokerConfig

logger = logging.getLogger(__name__)


class NatsPublisher(Publisher):
    """Implementation of a publisher for NATS"""

    async def _make_connection(self, config: InternalBrokerConfig) -> None:
        """Helper function to connect to the NATS servers.

        Parameters
        ----------
        config: InternalBrokerConfig
            The connection settings of the internal broker.

        Returns
        -------
        None
        """
        servers = [f"nats://{endpoint}" for endpoint in config.endpoints]
        self.nats_client = await connect(servers, token=config.token)
        logger.info(f"Connecting to NATS at {', '.join(config.endpoints)}")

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
        await self.nats_client.publish(subject=self.topic_name, payload=json.dumps(event).encode("utf-8"))

    async def disconnect(self) -> None:
        """Closes the connection to the server.

        Returns
        -------
        None
        """
        await self.nats_client.close()
        logger.info(f"Stopped connection to stream: {self.stream_id}")
