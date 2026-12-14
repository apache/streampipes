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
from enum import Enum

from streampipes.functions.broker import SupportedBroker
from streampipes.model.common import (
    EventGrounding,
    EventProperty,
    EventSchema,
    TopicDefinition,
)
from streampipes.model.resource.data_stream import DataStream


class RuntimeType(Enum):
    """Runtime type names for the attributes of a data stream.

    Attributes
    ----------
    STRING
    BOOLEAN
    DOUBLE
    FLOAT
    INTEGER
    LONG
    """

    STRING = "string"
    BOOLEAN = "boolean"
    DOUBLE = "double"
    FLOAT = "float"
    INTEGER = "integer"
    LONG = "long"


# TODO Use an more general approach to create a data stream
def create_data_stream(
    name: str,
    attributes: dict[str, str],
    stream_id: str | None = None,
    broker: SupportedBroker | None = None,
):
    """Creates a data stream

    Parameters
    ----------
    name: str
        Name of the data stream to be shown at the UI.
    attributes: Dict[str, str]
        Name and types of the attributes.
    stream_id: Optional[str]
        The id of this data stream. If none is provided the name is used as id
    broker: Optional[SupportedBroker]
        Deprecated and ignored: data streams only name their topic, the broker is the internal broker of the
        StreamPipes deployment.

    Returns
    -------
    data_stream: DataStream
        The created data stream
    """

    event_schema = EventSchema(
        event_properties=[
            EventProperty(
                label="timestamp",
                runtime_name="timestamp",
                semantic_type="http://schema.org/DateTime",
                property_scope="HEADER_PROPERTY",
                runtime_type="http://www.w3.org/2001/XMLSchema#long",
            )
        ]
        + [
            EventProperty(
                label=attribute_name,
                runtime_name=attribute_name,
                runtime_type=f"http://www.w3.org/2001/XMLSchema#{attribute_type}",
            )
            for i, (attribute_name, attribute_type) in enumerate(attributes.items(), start=1)
        ]
    )

    if broker is not None:
        warnings.warn(
            "The 'broker' argument is deprecated and ignored: data streams only name their topic.",
            DeprecationWarning,
            stacklevel=2,
        )

    if not stream_id:
        stream_id = name
    sanitized_stream_id = stream_id.replace(" ", "")

    # A topic name derived from the stream id stays the same across function restarts.
    topic = TopicDefinition(actual_topic_name=f"org.apache.streampipes.connect.{sanitized_stream_id}")
    data_stream = DataStream(
        name=name, event_schema=event_schema, event_grounding=EventGrounding(topic_definition=topic)
    )

    data_stream.element_id = sanitized_stream_id
    return data_stream
