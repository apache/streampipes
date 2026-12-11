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

## 📚 Installation

The StreamPipes Python library is meant to work with Python 3.11.5 and above. Installation can be done via `pip`:
You can install the latest development version from GitHub, as so:

```bash
pip install streampipes

# if you want to have the current development state you can also execute
pip install git+https://github.com/apache/streampipes.git#subdirectory=streampipes-client-python
# the corresponding documentation can be found here: https://streampipes.apache.org/docs/docs/python/dev/
```

## ⬆️ Setting up StreamPipes
When working with the StreamPipes Python library it is inevitable to have a running StreamPipes instance to connect and interact with.
In case you don't have a running instance at hand, you can easily set up one on your local machine.
Hereby you need to consider that StreamPipes supports different message broker (e.g., Kafka, NATS).
We will demonstrate below how you can easily set up StreamPipes for both supported message brokers.
<br>

### 🐳 Start StreamPipes via Docker Compose
The easiest and therefore recommend way to get StreamPipes started is by using [docker compose](https://docs.docker.com/compose/).
Therefore, you need Docker running. You can check if Docker is ready on your machine by executing.
````bash
docker ps
````
If this results in an output similar to the following, Docker is ready to continue.
```
CONTAINER ID   IMAGE     COMMAND   CREATED   STATUS    PORTS     NAMES
...            ...       ...       ...       ...       ...       ...
```
Otherwise, you need to start docker first.
Please read the full guide on how to start StreamPipes with `docker compose` [here](https://streampipes.apache.org/docs/configure-operate-deployment/).

From the StreamPipes repository root, change to the installer directory and choose one of the two brokers below:

```bash
cd installer/compose
```

The start script generates the required credentials in `.env` on first startup and reuses them on subsequent starts.

#### Setup StreamPipes with NATS as message broker

NATS is the default broker in `docker-compose.yml`. If your Python code consumes or publishes events from the host,
add the following port mapping to the existing `nats` service in that file and set `BROKER-HOST` to `localhost` in your Python environment:

```yaml
ports:
  - "127.0.0.1:4222:4222"
```

```bash
./start
```

On Windows, run `.\start.cmd` instead.

#### Setup StreamPipes with Kafka as message broker

Choose `docker-compose.kafka.yml` for Kafka. It already advertises `localhost:9094` to host clients.
To exchange events from the host, add the following port mapping to the existing `kafka` service in that file
and set `BROKER-HOST` to `localhost` and `KAFKA-PORT` to `9094` in your Python environment:

```yaml
ports:
  - "127.0.0.1:9094:9094"
```

```bash
COMPOSE_FILE=docker-compose.kafka.yml ./start
```

On Windows PowerShell, run:

```powershell
$env:COMPOSE_FILE = "docker-compose.kafka.yml"
.\start.cmd
```

Once the selected stack is running, open StreamPipes at `http://localhost`.

In case you want to have more control over your StreamPipes setup,
you might take a look at our [deployment CLI](https://streampipes.apache.org/docs/extend-cli/).

Have fun discovering StreamPipes and our Python library 🚀
