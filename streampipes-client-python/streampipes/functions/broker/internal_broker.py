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
"""
Connection settings of the internal broker that StreamPipes Functions use.

A data stream's event grounding only names its topic. Every process connects to the internal broker of the
StreamPipes deployment from its own configuration, resolved in this order:

1. Explicitly set environment variables (`SP_NATS_HOST`/`SP_NATS_PORT`, `SP_KAFKA_HOST`/`SP_KAFKA_PORT`).
2. The broker set with `configure_internal_broker`.
3. The default of the deployment (`SP_PRIORITIZED_PROTOCOL`, then NATS at `nats:4222` or Kafka at `kafka:9092`).

The NATS token is read from `SP_NATS_TOKEN`.
"""

import os
import warnings
from dataclasses import dataclass, field
from enum import Enum

__all__ = [
    "InternalBrokerConfig",
    "SupportedBroker",
    "configure_internal_broker",
    "resolve_internal_broker",
]


class SupportedBroker(Enum):
    """Enum for the supported brokers, valued with the protocol id of the StreamPipes backend."""

    NATS = "nats"
    KAFKA = "kafka"


_DEFAULT_PORTS = {
    SupportedBroker.NATS: "4222",
    SupportedBroker.KAFKA: "9092",
}

_DEFAULT_ENDPOINTS = {
    SupportedBroker.NATS: f"nats:{_DEFAULT_PORTS[SupportedBroker.NATS]}",
    SupportedBroker.KAFKA: f"kafka:{_DEFAULT_PORTS[SupportedBroker.KAFKA]}",
}

_ENDPOINT_VARIABLES = {
    SupportedBroker.NATS: ("SP_NATS_HOST", "SP_NATS_PORT"),
    SupportedBroker.KAFKA: ("SP_KAFKA_HOST", "SP_KAFKA_PORT"),
}

# Variables of earlier versions of this client; explicitly set SP_* variables take precedence.
_LEGACY_HOST_VARIABLE = "BROKER-HOST"
_LEGACY_KAFKA_PORT_VARIABLE = "KAFKA-PORT"


@dataclass(frozen=True)
class InternalBrokerConfig:
    """Connection settings of the internal broker.

    Parameters
    ----------
    broker: SupportedBroker
        The broker of the StreamPipes deployment.
    endpoints: list[str]
        Broker endpoints as `host:port`, e.g. a list of Kafka bootstrap servers.
    token: str | None
        NATS authentication token.
    """

    broker: SupportedBroker
    endpoints: list[str] = field(default_factory=list)
    token: str | None = field(default=None, repr=False)


_configured: tuple[SupportedBroker, list[str]] | None = None


def configure_internal_broker(broker: SupportedBroker | str, endpoints: list[str] | None = None) -> None:
    """Sets the internal broker of the StreamPipes deployment for this process.

    Explicitly set environment variables still take precedence over the given endpoints.

    Parameters
    ----------
    broker: SupportedBroker | str
        The broker, or its protocol id, e.g. `nats` or `kafka`.
    endpoints: list[str] | None
        Endpoints as `host:port`, optionally with a scheme such as `nats://`. An endpoint without port gets the
        broker's default port. Defaults to the broker's default endpoint.

    Returns
    -------
    None
    """
    global _configured
    supported = _to_supported_broker(broker)
    _configured = (supported, [_with_port(_strip_scheme(e), supported) for e in endpoints] if endpoints else [])


def reset_internal_broker() -> None:
    """Removes the broker set with `configure_internal_broker`.

    Returns
    -------
    None
    """
    global _configured
    _configured = None


def resolve_internal_broker() -> InternalBrokerConfig:
    """Resolves the effective connection settings of the internal broker.

    Returns
    -------
    config: InternalBrokerConfig
        The broker, its endpoints and the token.

    Raises
    ------
    ValueError
        If `SP_PRIORITIZED_PROTOCOL` names a broker the Python client does not support.
    """
    if _configured is not None:
        broker, endpoints = _configured
    else:
        broker, endpoints = _to_supported_broker(os.environ.get("SP_PRIORITIZED_PROTOCOL", "nats")), []
    endpoints = endpoints or [_DEFAULT_ENDPOINTS[broker]]
    return InternalBrokerConfig(
        broker=broker,
        endpoints=_apply_local_overrides(broker, endpoints),
        token=os.environ.get("SP_NATS_TOKEN") if broker == SupportedBroker.NATS else None,
    )


def _apply_local_overrides(broker: SupportedBroker, endpoints: list[str]) -> list[str]:
    """Replaces the endpoints if a host or port is set explicitly in the environment."""
    host_variable, port_variable = _ENDPOINT_VARIABLES[broker]
    host = os.environ.get(host_variable) or _legacy_host()
    port = os.environ.get(port_variable) or (_legacy_kafka_port() if broker == SupportedBroker.KAFKA else None)
    if not host and not port:
        return endpoints
    default_host, _, default_port = _with_port(endpoints[0], broker).rpartition(":")
    return [f"{host or default_host}:{port or default_port}"]


def _legacy_host() -> str | None:
    """Reads the host variable of earlier client versions."""
    host = os.environ.get(_LEGACY_HOST_VARIABLE)
    if host:
        warnings.warn(
            f"'{_LEGACY_HOST_VARIABLE}' is deprecated, use 'SP_NATS_HOST' or 'SP_KAFKA_HOST' instead.",
            DeprecationWarning,
            stacklevel=3,
        )
    return host


def _legacy_kafka_port() -> str | None:
    """Reads the Kafka port variable of earlier client versions."""
    port = os.environ.get(_LEGACY_KAFKA_PORT_VARIABLE)
    if port:
        warnings.warn(
            f"'{_LEGACY_KAFKA_PORT_VARIABLE}' is deprecated, use 'SP_KAFKA_PORT' instead.",
            DeprecationWarning,
            stacklevel=3,
        )
    return port


def _to_supported_broker(broker: SupportedBroker | str) -> SupportedBroker:
    """Converts a protocol id to the supported broker."""
    if isinstance(broker, SupportedBroker):
        return broker
    try:
        return SupportedBroker(broker.lower())
    except ValueError as e:
        raise ValueError(f'The python client doesn\'t support the broker: "{broker}"') from e


def _strip_scheme(endpoint: str) -> str:
    """Removes a scheme such as `nats://` from an endpoint."""
    return endpoint.split("://", 1)[-1]


def _with_port(endpoint: str, broker: SupportedBroker) -> str:
    """Adds the broker's default port to an endpoint without port."""
    host, separator, port = endpoint.rpartition(":")
    if separator and port.isdigit():
        return endpoint
    return f"{endpoint}:{_DEFAULT_PORTS[broker]}"
