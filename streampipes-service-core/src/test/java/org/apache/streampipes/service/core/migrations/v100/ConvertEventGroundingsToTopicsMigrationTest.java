/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

package org.apache.streampipes.service.core.migrations.v100;

import org.apache.streampipes.model.grounding.EventGrounding;
import org.apache.streampipes.service.core.migrations.InMemoryCouchTransport;
import org.apache.streampipes.storage.couchdb.serializer.GsonSerializer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.apache.streampipes.service.core.migrations.v100.ConvertEventGroundingsToTopicsMigration.MARKER_DATABASE;
import static org.apache.streampipes.service.core.migrations.v100.ConvertEventGroundingsToTopicsMigration.MARKER_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConvertEventGroundingsToTopicsMigrationTest {

  private static final String NATS = "org.apache.streampipes.model.grounding.NatsTransportProtocol";
  private static final String KAFKA = "org.apache.streampipes.model.grounding.KafkaTransportProtocol";

  private InMemoryCouchTransport couch;
  private ConvertEventGroundingsToTopicsMigration migration;

  @BeforeEach
  void setUp() {
    couch = new InMemoryCouchTransport();
    couch.createDatabase(MARKER_DATABASE);
    migration = new ConvertEventGroundingsToTopicsMigration(couch.stores());
  }

  @Test
  void convertsEveryGroundingOfAPipeline() throws IOException {
    couch.createDatabase("pipeline");
    couch.store("pipeline", """
        {"_id": "p1", "name": "pipeline",
         "streams": [{"eventGrounding": %s}],
         "sepas": [{"inputStreams": [{"eventGrounding": %s}], "outputStream": {"eventGrounding": %s}}],
         "actions": [{"inputStreams": [{"eventGrounding": %s}]}]}
        """.formatted(legacy("s0", NATS), legacy("s0", NATS), legacy("p0", KAFKA), legacy("p0", NATS)));

    migration.executeMigration();

    var pipeline = couch.document("pipeline", "p1");
    assertEquals("s0", topicOf(pipeline.at("/streams/0/eventGrounding").toString()));
    assertEquals("s0", topicOf(pipeline.at("/sepas/0/inputStreams/0/eventGrounding").toString()));
    assertEquals("p0", topicOf(pipeline.at("/sepas/0/outputStream/eventGrounding").toString()));
    assertEquals("p0", topicOf(pipeline.at("/actions/0/inputStreams/0/eventGrounding").toString()));
    assertFalse(pipeline.toString().contains("transportProtocols"));
    assertFalse(pipeline.toString().contains("brokerHostname"));
    assertEquals("pipeline", pipeline.get("name").asText());
  }

  @Test
  void convertsAdaptersInTheirStorageEnvelopeAndKeepsTheFirstTopic() throws IOException {
    couch.createDatabase("adapterinstance");
    couch.store("adapterinstance", """
        {"_id": "a1", "type": "org.apache.streampipes.model.connect.adapter.AdapterDescription",
         "properties": {"running": true,
           "eventGrounding": {"transportProtocols": [%s, %s],
                              "transportFormats": [{"rdfType": ["http://sepa.event-processing.org/sepa#json"]}]},
           "dataStream": {"eventGrounding": %s}}}
        """.formatted(protocol("first", KAFKA), protocol("second", NATS), legacy("first", KAFKA)));

    migration.executeMigration();

    var adapter = couch.document("adapterinstance", "a1");
    assertEquals("first", topicOf(adapter.at("/properties/eventGrounding").toString()));
    assertEquals("first", topicOf(adapter.at("/properties/dataStream/eventGrounding").toString()));
    assertFalse(adapter.at("/properties/eventGrounding").has("transportFormats"));
    assertTrue(adapter.at("/properties/running").asBoolean());
  }

  @Test
  void leavesConvertedAndUnrelatedDocumentsUntouchedAndRecordsCompletion() throws IOException {
    couch.createDatabase("data-stream");
    couch.store("data-stream", """
        {"_id": "converted", "eventGrounding": {"topicDefinition": {
          "type": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
          "properties": {"actualTopicName": "t"}}}}""");
    couch.store("data-stream", "{\"_id\": \"other\", \"name\": \"no grounding\"}");

    assertTrue(migration.shouldExecute());
    migration.executeMigration();

    assertEquals(List.of(), couch.requestsStartingWith("PUT /data-stream/"));
    assertNotNull(couch.document(MARKER_DATABASE, MARKER_ID));
    assertFalse(migration.shouldExecute());
  }

  @Test
  void groundingWithoutProtocolsBecomesEmpty() throws IOException {
    couch.createDatabase("data-processor");
    couch.store("data-processor", "{\"_id\": \"d1\", \"outputStream\": {\"eventGrounding\": {\"transportProtocols\": []}}}");

    migration.executeMigration();

    var grounding = couch.document("data-processor", "d1").at("/outputStream/eventGrounding");
    assertEquals(0, grounding.size());
  }

  @Test
  void missingDatabasesAreSkippedAndNotCreated() throws IOException {
    migration.executeMigration();

    ConvertEventGroundingsToTopicsMigration.DATABASES
        .forEach(name -> assertFalse(couch.hasDatabase(name), name));
    assertFalse(migration.shouldExecute());
  }

  @Test
  void convertsAllPages() throws IOException {
    couch.createDatabase("data-stream");
    for (int i = 0; i < 101; i++) {
      couch.store("data-stream", "{\"_id\": \"s%03d\", \"eventGrounding\": %s}".formatted(i, legacy("t" + i, NATS)));
    }

    migration.executeMigration();

    assertEquals(101, couch.requestsStartingWith("PUT /data-stream/").size());
    assertEquals("t100", topicOf(couch.document("data-stream", "s100").get("eventGrounding").toString()));
  }

  @Test
  void failedWriteIsRetriedOnTheNextStart() throws IOException {
    couch.createDatabase("pipeline");
    couch.store("pipeline", "{\"_id\": \"p1\", \"streams\": [{\"eventGrounding\": %s}]}".formatted(legacy("s0", NATS)));
    couch.failOnce("PUT /pipeline/p1", 503);

    assertThrows(IOException.class, migration::executeMigration);
    assertTrue(migration.shouldExecute());

    migration.executeMigration();
    assertEquals("s0", topicOf(couch.document("pipeline", "p1").at("/streams/0/eventGrounding").toString()));
    assertFalse(migration.shouldExecute());
  }

  private static String topicOf(String storedGrounding) {
    return GsonSerializer.getGson().fromJson(storedGrounding, EventGrounding.class)
        .getTopicDefinition().getActualTopicName();
  }

  private static String legacy(String topic, String protocolType) {
    return "{\"transportProtocols\": [" + protocol(topic, protocolType) + "]}";
  }

  private static String protocol(String topic, String protocolType) {
    return """
        {"type": "%s", "properties": {"brokerHostname": "broker", "port": 4222,
          "topicDefinition": {"type": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
                              "properties": {"actualTopicName": "%s"}}}}""".formatted(protocolType, topic);
  }
}
