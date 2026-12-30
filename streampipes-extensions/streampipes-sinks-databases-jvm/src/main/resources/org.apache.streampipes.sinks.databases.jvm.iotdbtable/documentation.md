<!--
  ~ Licensed to the Apache Software Foundation (ASF) under one or more
  ~ contributor license agreements.  See the NOTICE file distributed with
  ~ this work for additional information regarding copyright ownership.
  ~ The ASF licenses this file to You under the Apache License, Version 2.0
  ~ (the "License"); you may not use this file except in compliance with
  ~ the License.  You may obtain a copy of the License at
  ~
  ~    http://www.apache.org/licenses/LICENSE-2.0
  ~
  ~ Unless required by applicable law or agreed to in writing, software
  ~ distributed under the License is distributed on an "AS IS" BASIS,
  ~ WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  ~ See the License for the specific language governing permissions and
  ~ limitations under the License.
  ~
  -->

## Apache IoTDB (Table Model)

<p align="center"> 
    <img src="icon.png" width="150px;" class="pe-image-documentation"/>
</p>

***

## Description

Stores events in a table of an [Apache IoTDB](https://iotdb.apache.org/) database using the IoTDB 2.x table model.

Each event is written as one row:

* the selected timestamp property is written to the `TIME` column,
* the selected tag fields are written to `TAG` columns,
* the selected attribute fields are written to `ATTRIBUTE` columns,
* all other top-level properties are written to `FIELD` columns.

Columns use the runtime names of the event properties. Tag and attribute values are stored as `STRING`.
Field types are derived from the event schema:

| Event property type | IoTDB type |
|---------------------|------------|
| Boolean             | `BOOLEAN`  |
| Integer             | `INT32`    |
| Long                | `INT64`    |
| Float               | `FLOAT`    |
| Double              | `DOUBLE`   |
| String and others   | `STRING`   |

Nested and list properties are not written.

Event timestamps are interpreted as milliseconds and converted to the timestamp precision configured on the IoTDB server.

***

## Required input

The event must contain a timestamp property.

***

## Configuration

### Hostname

The hostname of the IoTDB instance.

### Port

The port of the IoTDB instance (default 6667).

### Username

The username for the IoTDB server.

### Password

The password for the IoTDB server.

### Database

The name of an existing table model database.

### Table

The name of the table where events will be stored.

### Batch Size

The maximum number of events written to IoTDB in one request.

### Flush Interval (ms)

Buffered events are written at least this often. Set to `0` to write only when the batch is full or the pipeline stops.

### Timestamp

The event property written to the `TIME` column.

### Tag Fields

Event properties written to `TAG` columns.

### Attribute Fields

Event properties written to `ATTRIBUTE` columns.

## Output

(not applicable for data sinks)
