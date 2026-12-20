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
from abc import ABC, abstractmethod

from streampipes.functions.broker.internal_broker import (
    InternalBrokerConfig,
    resolve_internal_broker,
)
from streampipes.model.resource.data_stream import DataStream


class Broker(ABC):
    """Abstract implementation of a broker for consumer and publisher.

    It contains the basic logic to connect to a data stream.
    """

    async def connect(self, data_stream: DataStream) -> None:
        """Connects to the internal broker of the StreamPipes deployment for the topic of the data stream.

        Parameters
        ----------
        data_stream: DataStream
            Contains the meta information (resources) for a data stream.

        Returns
        -------
        None
        """
        self.stream_id = data_stream.element_id
        self.topic_name = data_stream.event_grounding.topic_definition.actual_topic_name
        await self._make_connection(resolve_internal_broker())

    @abstractmethod
    async def _make_connection(self, config: InternalBrokerConfig) -> None:
        """Helper function to connect to the broker.

        Parameters
        ----------
        config: InternalBrokerConfig
            The connection settings of the internal broker.

        Returns
        -------
        None
        """
        raise NotImplementedError  # pragma: no cover

    @abstractmethod
    async def disconnect(self) -> None:
        """Closes the connection to the server.

        Returns
        -------
        None
        """
        raise NotImplementedError  # pragma: no cover
