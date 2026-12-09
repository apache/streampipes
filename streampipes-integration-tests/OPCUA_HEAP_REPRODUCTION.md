# OPC UA pull-timeout heap regression

This opt-in scenario starts multiple StreamPipes OPC UA pull adapters against delayed reads in a
locally built demo server. It is excluded from normal test runs because its default configuration
is intentionally long running.

## Build the instrumented demo server

```bash
cd /Users/dominikriemer/Code/bytefabrik/opc-ua-demo-server
mvn verify
docker build -t opc-ua-demo-server:heap-repro .
```

## Run the reproduction with a constrained heap

```bash
cd /Users/dominikriemer/Code/apache/streampipes
mvn -P selfsigned -pl streampipes-integration-tests -am test \
  -Dtest=OpcUaAdapterReadTimeoutReproductionTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -Dstreampipes.opcua.heap-reproduction=true \
  -Dstreampipes.opcua.demo.image=opc-ua-demo-server:heap-repro \
  -Dstreampipes.opcua.reproduction.adapters=25 \
  -Dstreampipes.opcua.reproduction.poll-interval-ms=100 \
  -Dstreampipes.opcua.reproduction.duration-seconds=120 \
  -DargLine="-Xms128m -Xmx128m -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=target/opcua-timeout.hprof"
```

The test starts all adapters while reads are healthy and then enables the server-side delay. Each
OPC UA request carries the adapter polling interval as its transport timeout. The expected error is
therefore Milo's `Bad_Timeout`, which confirms that the transport removed the pending request.
Heap usage is printed once per second and the test must complete without exhausting the constrained
heap.

Before the transport-timeout fix, the adapter only stopped waiting locally. Milo retained each
pending request until its much longer default timeout, so repeated reads from many adapters could
accumulate enough pending state to exhaust the extension service heap. On such an older revision,
the same scenario records local `TimeoutException` errors and may produce the configured heap dump
under the integration-test module's `target` directory.

Useful tuning properties:

| Property | Default | Meaning |
| --- | ---: | --- |
| `streampipes.opcua.reproduction.adapters` | 25 | Concurrent pull adapters sharing one OPC UA client |
| `streampipes.opcua.reproduction.poll-interval-ms` | 100 | Pull interval and OPC UA request timeout |
| `streampipes.opcua.reproduction.duration-seconds` | 120 | Maximum observation time |

Avoid reducing the interval below 25 ms because log and scheduler churn can then dominate the OPC
UA request behavior being measured.
