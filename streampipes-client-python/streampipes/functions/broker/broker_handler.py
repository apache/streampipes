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
import warnings

from streampipes.functions.broker import (
    Broker,
    KafkaConsumer,
    KafkaPublisher,
    NatsConsumer,
    NatsPublisher,
)
from streampipes.functions.broker.internal_broker import (
    SupportedBroker,
    resolve_internal_broker,
)
from streampipes.model.resource.data_stream import DataStream

__all__ = ["SupportedBroker", "UnsupportedBrokerError", "get_broker", "get_broker_description"]


class UnsupportedBrokerError(Exception):
    """Exception if a broker isn't implemented yet."""

    def __init__(self, broker_name: str):
        super().__init__(f'The python client doesn\'t support the broker: "{broker_name}" yet')


def get_broker(data_stream: DataStream | None = None, is_publisher: bool = False) -> Broker:
    """Creates a consumer or publisher for the internal broker of the StreamPipes deployment.

    The broker is the same for every data stream; see
    [resolve_internal_broker][streampipes.functions.broker.internal_broker.resolve_internal_broker].

    Parameters
    ----------
    data_stream: DataStream | None
        Not used: data streams only name their topic. Kept for compatibility.
    is_publisher: bool
        Whether a publisher instead of a consumer is created.

    Returns
    -------
    broker: Broker
        The consumer or publisher of the internal broker.
    """
    broker = resolve_internal_broker().broker
    if broker == SupportedBroker.NATS:
        return NatsPublisher() if is_publisher else NatsConsumer()
    if broker == SupportedBroker.KAFKA:
        return KafkaPublisher() if is_publisher else KafkaConsumer()
    raise UnsupportedBrokerError(broker.value)  # pragma: no cover


def get_broker_description(data_stream: DataStream | None = None) -> SupportedBroker:
    """Returns the internal broker of the StreamPipes deployment.

    Parameters
    ----------
    data_stream: DataStream | None
        Not used: data streams only name their topic. Kept for compatibility.

    Returns
    -------
    broker: SupportedBroker
        The internal broker.
    """
    if data_stream is not None:
        warnings.warn(
            "The broker no longer depends on the data stream; call get_broker_description() without arguments.",
            DeprecationWarning,
            stacklevel=2,
        )
    return resolve_internal_broker().broker
