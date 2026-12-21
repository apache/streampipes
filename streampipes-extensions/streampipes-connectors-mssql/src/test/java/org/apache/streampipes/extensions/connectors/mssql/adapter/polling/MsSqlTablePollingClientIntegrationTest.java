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

package org.apache.streampipes.extensions.connectors.mssql.adapter.polling;

import org.apache.streampipes.commons.exceptions.connect.AdapterException;
import org.apache.streampipes.extensions.api.connect.context.IAdapterRuntimeContext;
import org.apache.streampipes.extensions.connectors.mssql.MsSqlConnectorsModuleExport;
import org.apache.streampipes.extensions.management.migration.AdapterMigrationHandler;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.Option;
import org.apache.streampipes.model.staticproperty.RuntimeResolvableOneOfStaticProperty;
import org.apache.streampipes.model.staticproperty.SecretStaticProperty;
import org.apache.streampipes.model.staticproperty.SlideToggleStaticProperty;
import org.apache.streampipes.sdk.extractor.AdapterParameterExtractor;
import org.apache.streampipes.sdk.extractor.StaticPropertyExtractor;
import org.apache.streampipes.serializers.json.JacksonSerializer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class MsSqlTablePollingClientIntegrationTest {

  private MsSqlTablePollingConfig config;
  private MsSqlTableIdentifier table;
  private String viewName;

  @BeforeEach
  void createSqlServerFixture() throws Exception {
    String host = System.getenv("SP_TEST_MSSQL_HOST");
    Assumptions.assumeTrue(host != null && !host.isBlank(), "SP_TEST_MSSQL_HOST is not configured");

    String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    this.table = new MsSqlTableIdentifier("sp.test_" + suffix, "orders.current_" + suffix);
    this.viewName = "orders_view_" + suffix;
    this.config = config(table);

    try (Connection connection = new MsSqlTablePollingClient(config).openConnection();
         Statement statement = connection.createStatement()) {
      statement.execute("CREATE SCHEMA " + MsSqlTablePollingClient.quoteIdentifier(table.schema()));
      statement.execute("CREATE TABLE " + table.displayName() + " ("
          + "primary_sequence BIGINT IDENTITY PRIMARY KEY, "
          + "sequence_id DECIMAL(38, 0) NOT NULL, "
          + "batch_id BIGINT NOT NULL DEFAULT 0, event_day CHAR(8) NOT NULL DEFAULT '20420314', "
          + "event_time CHAR(6) COLLATE Latin1_General_CI_AS NOT NULL DEFAULT '000000', "
          + "recorded_at DATETIME2(3) NULL, "
          + "payload VARBINARY(16) NULL, "
          + "description NVARCHAR(100) NULL, "
          + "fractional DECIMAL(10, 2) NULL, "
          + "approximate FLOAT NULL, "
          + "nullable_cursor BIGINT NULL, "
          + "CONSTRAINT " + MsSqlTablePollingClient.quoteIdentifier("uq_sequence_" + suffix)
          + " UNIQUE (sequence_id))");
      statement.execute("CREATE VIEW " + MsSqlTablePollingClient.quoteIdentifier(table.schema()) + "."
          + MsSqlTablePollingClient.quoteIdentifier(viewName) + " AS SELECT sequence_id, fractional, nullable_cursor,"
          + " batch_id, event_day, event_time FROM " + table.displayName());
    }
  }

  @AfterEach
  void dropSqlServerFixture() throws Exception {
    if (config == null) {
      return;
    }
    try (Connection connection = new MsSqlTablePollingClient(config).openConnection();
         Statement statement = connection.createStatement()) {
      statement.execute("DROP VIEW " + MsSqlTablePollingClient.quoteIdentifier(table.schema()) + "."
          + MsSqlTablePollingClient.quoteIdentifier(viewName));
      statement.execute("DROP TABLE " + table.displayName());
      statement.execute("DROP SCHEMA " + MsSqlTablePollingClient.quoteIdentifier(table.schema()));
    }
  }

  @Test
  void discoversMetadataAndExecutesExactOrderedKeysetPolling() throws Exception {
    MsSqlTablePollingClient client = new MsSqlTablePollingClient(config);

    assertTrue(client.discoverTables().stream().anyMatch(option -> table.encode().equals(option.getInternalName())));
    assertEquals(
        List.of("primary_sequence", "sequence_id"),
        client.discoverSequenceColumns().stream().map(option -> option.getName()).toList()
    );
    assertEquals(BigDecimal.ONE, client.sampleRow().get("sequence_id"));

    insertRows(client);
    List<MsSqlColumn> schema = client.describeSchema();
    MsSqlColumn cursor = schema.stream().filter(column -> column.name().equals("sequence_id")).findFirst().orElseThrow();
    assertEquals(Types.DECIMAL, cursor.jdbcType());
    assertEquals(38, cursor.precision());
    assertEquals(0, cursor.scale());

    try (MsSqlPollingRowSource.PollSession session = client.openSession()) {
      assertEquals(new BigDecimal("9223372036854775809"), session.maximumSequence().orElseThrow().primary());
      List<MsSqlRow> rows = session.readAfter(Optional.of(new MsSqlCursor(new BigDecimal("9223372036854775808"))), 10);
      assertEquals(1, rows.size());
      assertEquals(new BigDecimal("9223372036854775809"), rows.get(0).sequence().primary());
      assertInstanceOf(Long.class, rows.get(0).event().get("recorded_at"));
      assertEquals("BAUG", rows.get(0).event().get("payload"));
    }

  }

  @Test
  void pollsProjectedRowsFromAnOrdinaryView() throws Exception {
    MsSqlTableIdentifier view = new MsSqlTableIdentifier(table.schema(), viewName);
    MsSqlTablePollingClient client = new MsSqlTablePollingClient(config(view));
    assertTrue(client.discoverTables().stream().anyMatch(option -> view.encode().equals(option.getInternalName())));
    assertEquals(List.of("sequence_id", "batch_id"), client.discoverSequenceColumns().stream().map(o -> o.getName()).toList());
    client.validateConfiguration();
    insertRows(client);
    try (MsSqlPollingRowSource.PollSession session = client.openSession()) {
      BigDecimal cursor = new BigDecimal("9223372036854775808");
      List<MsSqlRow> rows = session.readAfter(Optional.of(new MsSqlCursor(cursor)), 1);
      assertEquals(1, rows.size());
      assertEquals(cursor.add(BigDecimal.ONE), rows.getFirst().sequence().primary());
    }
  }

  @Test
  void resumesWithinAnEqualViewKeyPrefix() throws Exception {
    var view = new MsSqlTableIdentifier(table.schema(), viewName);
    var client = new MsSqlTablePollingClient(config(view, "EVENT_day", "Event_Time"));
    client.validateConfiguration();
    String insert = "INSERT INTO " + table.displayName() + " (sequence_id, batch_id, event_day, event_time) VALUES ";
    try (var connection = client.openConnection(); var statement = connection.createStatement();
         var startup = client.openSession()) {
      statement.executeUpdate(insert + "(1, 4100, '20420314', '091000')");
      var watermark = startup.maximumSequence();
      var emitted = new java.util.ArrayList<Object>();
      var poller = new MsSqlTablePoller(new MsSqlPollingSettings(1, 2), startup.currentSchema(), "batch_id",
          watermark, client, event -> emitted.add(event.get("sequence_id")), null);
      statement.executeUpdate(insert
          + "(4, 4200, '20420314', '080000'), (3, 4100, '20420315', '070000'), "
          + "(2, 4100, '20420314', '091005')");
      poller.poll();
      assertEquals(List.of(BigDecimal.valueOf(2), BigDecimal.valueOf(3)), emitted);
      poller.poll();
      poller.poll();
      assertEquals(List.of(BigDecimal.valueOf(2), BigDecimal.valueOf(3), BigDecimal.valueOf(4)), emitted);
    }
  }

  @Test
  void rejectsBoundaryTiesBeforeEmissionAndRetriesFromTheSameCursor() throws Exception {
    var view = new MsSqlTableIdentifier(table.schema(), viewName);
    var client = new MsSqlTablePollingClient(config(view, "event_day", "event_time"));
    client.validateConfiguration();
    try (var connection = client.openConnection(); var statement = connection.createStatement();
         var startup = client.openSession()) {
      String insert = "INSERT INTO " + table.displayName() + " (sequence_id, batch_id, event_time) VALUES ";
      statement.executeUpdate(insert + "(1, 10, 'a')");
      var emitted = new java.util.ArrayList<Object>();
      var poller = new MsSqlTablePoller(new MsSqlPollingSettings(1, 1), startup.currentSchema(), "batch_id",
          startup.maximumSequence(), client, event -> emitted.add(event.get("sequence_id")), null);
      statement.executeUpdate(insert + "(2, 10, 'b'), (3, 10, 'B'), (4, 10, 'c')");
      var failure = assertThrows(SQLException.class, poller::poll);
      assertTrue(failure.getMessage().contains("duplicate"));
      assertTrue(emitted.isEmpty());

      statement.executeUpdate("DELETE FROM " + table.displayName() + " WHERE sequence_id = 3");
      poller.poll();
      assertEquals(List.of(BigDecimal.valueOf(2)), emitted);
      poller.poll();
      poller.poll();
      assertEquals(List.of(BigDecimal.valueOf(2), BigDecimal.valueOf(4)), emitted);
    }
  }

  @Test
  void validatesCompositeOrderUsingTheColumnCollation() throws Exception {
    var view = new MsSqlTableIdentifier(table.schema(), viewName);
    var client = new MsSqlTablePollingClient(config(view, "EVENT_TIME"));
    client.validateConfiguration();
    try (var connection = client.openConnection(); var statement = connection.createStatement();
         var session = client.openSession()) {
      String insert = "INSERT INTO " + table.displayName() + " (sequence_id, event_time) VALUES ";
      statement.executeUpdate(insert + "(1, 'Z'), (2, 'a')");
      var rows = session.readAfter(Optional.empty(), 2);
      assertEquals(List.of("a", "Z"), rows.stream().map(row -> row.event().get("event_time").toString().trim()).toList());
      assertEquals(session.currentSchema().size(), rows.getFirst().event().size());
      statement.executeUpdate(insert + "(3, 'A')");
      assertThrows(SQLException.class, () -> session.readAfter(Optional.empty(), 3));
    }
  }

  @Test
  void rejectsCaseVariantsOfSelectedColumns() {
    var view = new MsSqlTableIdentifier(table.schema(), viewName);
    assertThrows(AdapterException.class, new MsSqlTablePollingClient(config(view, "BATCH_ID"))::validateConfiguration);
    assertThrows(AdapterException.class,
        new MsSqlTablePollingClient(config(view, "event_day", "EVENT_DAY"))::validateConfiguration);
  }

  @Test
  void migratesVersionZeroAndPollsWithItsSavedSequenceColumn() throws Exception {
    var adapter = new MsSqlTablePollingAdapter();
    var legacy = adapter.declareConfig().getAdapterDescription();
    legacy.setVersion(0);
    legacy.setElementId("sp:migration-test:" + UUID.randomUUID());
    legacy.getConfig().removeIf(p -> p.getInternalName().equals(MsSqlTablePollingConfig.TIE_BREAKERS_KEY));
    var fields = StaticPropertyExtractor.from(legacy.getConfig());
    Map.of("host", config.host(), "port", Integer.toString(config.port()), "database", config.database(),
        "username", config.username(), "polling-interval-seconds", "1", "batch-size", "1", "max-rows-per-poll", "1")
        .forEach((key, value) -> fields.getStaticPropertyByName(key, FreeTextStaticProperty.class).setValue(value));
    fields.getStaticPropertyByName("password", SecretStaticProperty.class).setValue(config.password());
    fields.getStaticPropertyByName("encrypt", SlideToggleStaticProperty.class).setSelected(config.encrypt());
    fields.getStaticPropertyByName("trust-server-certificate", SlideToggleStaticProperty.class)
        .setSelected(config.trustServerCertificate());
    Map.of("table", table.encode(), "sequence-column", "sequence_id").forEach((key, value) -> {
      var selected = new Option(value);
      selected.setSelected(true);
      fields.getStaticPropertyByName(key, RuntimeResolvableOneOfStaticProperty.class).setOptions(List.of(selected));
    });

    var mapper = JacksonSerializer.getObjectMapper();
    var saved = mapper.readValue(mapper.writeValueAsBytes(legacy), AdapterDescription.class);
    assertEquals(0, saved.getVersion());
    var migrator = assertInstanceOf(MsSqlTablePollingMigrationV1.class,
        new MsSqlConnectorsModuleExport().migrators().getFirst());
    var migration = new AdapterMigrationHandler().executeMigration(migrator, saved);
    assertTrue(migration.success(), migration.message());
    var migrated = mapper.readValue(mapper.writeValueAsBytes(migration.element()), AdapterDescription.class);
    assertEquals(1, migrated.getVersion());
    var extractor = AdapterParameterExtractor.from(migrated, List.of());
    var restored = MsSqlTablePollingConfig.from(extractor.getStaticPropertyExtractor());
    assertEquals(table, restored.table());
    assertEquals("sequence_id", restored.sequenceColumn());
    assertTrue(restored.tieBreakers().isEmpty());

    var events = new LinkedBlockingQueue<Object>();
    var context = mock(IAdapterRuntimeContext.class);
    try (var connection = new MsSqlTablePollingClient(config).openConnection();
         var statement = connection.createStatement()) {
      String insert = "INSERT INTO " + table.displayName() + " (sequence_id) VALUES ";
      statement.executeUpdate(insert + "(100)");
      adapter.onAdapterStarted(extractor, event -> events.add(event.get("sequence_id")), context);
      try {
        statement.executeUpdate(insert + "(99), (102), (101)");
        assertEquals(BigDecimal.valueOf(101), events.poll(10, TimeUnit.SECONDS));
        assertEquals(BigDecimal.valueOf(102), events.poll(10, TimeUnit.SECONDS));
      } finally {
        adapter.onAdapterStopped(extractor, context);
      }
    }
    assertTrue(events.isEmpty());
  }

  private void insertRows(MsSqlTablePollingClient client) throws Exception {
    String sql = "INSERT INTO " + table.displayName()
        + " (sequence_id, recorded_at, payload, description) VALUES (?, ?, ?, ?)";
    try (Connection connection = client.openConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setBigDecimal(1, new BigDecimal("9223372036854775808"));
      statement.setString(2, "2026-08-05T10:15:30.123");
      statement.setBytes(3, new byte[]{1, 2, 3});
      statement.setString(4, "first");
      statement.executeUpdate();
      statement.setBigDecimal(1, new BigDecimal("9223372036854775809"));
      statement.setString(2, "2026-08-05T10:15:31.123");
      statement.setBytes(3, new byte[]{4, 5, 6});
      statement.setString(4, "second");
      statement.executeUpdate();
    }
  }

  private MsSqlTablePollingConfig config(MsSqlTableIdentifier selectedTable, String... tieBreakers) {
    return new MsSqlTablePollingConfig(
        System.getenv("SP_TEST_MSSQL_HOST"),
        Integer.parseInt(valueOrDefault("SP_TEST_MSSQL_PORT", "1433")),
        valueOrDefault("SP_TEST_MSSQL_DATABASE", "master"),
        valueOrDefault("SP_TEST_MSSQL_USERNAME", "sa"),
        valueOrDefault("SP_TEST_MSSQL_PASSWORD", ""),
        Boolean.parseBoolean(valueOrDefault("SP_TEST_MSSQL_ENCRYPT", "true")),
        Boolean.parseBoolean(valueOrDefault("SP_TEST_MSSQL_TRUST_SERVER_CERTIFICATE", "true")),
        "UTC",
        selectedTable,
        tieBreakers.length == 0 ? "sequence_id" : "batch_id",
        List.of(tieBreakers),
        1,
        10,
        10
    );
  }

  private String valueOrDefault(String name, String defaultValue) {
    String value = System.getenv(name);
    return value == null ? defaultValue : value;
  }

}
