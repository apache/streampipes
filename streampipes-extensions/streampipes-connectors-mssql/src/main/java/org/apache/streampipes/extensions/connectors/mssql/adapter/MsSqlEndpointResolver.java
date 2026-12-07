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

package org.apache.streampipes.extensions.connectors.mssql.adapter;

import org.apache.streampipes.extensions.api.extractor.IParameterExtractor;
import org.apache.streampipes.extensions.connectors.mssql.adapter.cdc.MsSqlCdcAdapterConfig;
import org.apache.streampipes.extensions.connectors.mssql.adapter.polling.MsSqlTableIdentifier;
import org.apache.streampipes.extensions.connectors.mssql.adapter.polling.MsSqlTablePollingConfig;
import org.apache.streampipes.model.staticproperty.Option;
import org.apache.streampipes.model.staticproperty.RuntimeResolvableOneOfStaticProperty;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.model.topology.endpoint.EndpointUris;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import java.util.List;
import java.util.Optional;

/**
 * The SQL Server a CDC or polling adapter reads from, as {@code sqlserver://host:port}; database and
 * table are attributes. Both adapters use the same setting names. Reads no secrets: the password is
 * not needed to describe the connection.
 */
public final class MsSqlEndpointResolver {

  public static final String PROTOCOL = "SQL Server";
  public static final String SCHEME = "sqlserver";
  public static final int DEFAULT_PORT = 1433;

  public static final String ATTR_DATABASE = "database";
  public static final String ATTR_TABLE = "table";
  public static final String ATTR_AUTHENTICATION = EndpointAttributes.AUTHENTICATION;
  public static final String ATTR_TLS = EndpointAttributes.TLS;

  private MsSqlEndpointResolver() {
  }

  /** The CDC adapter selects the table as {@code schema.table}. */
  public static List<ExternalEndpoint> resolveCdcAdapter(IParameterExtractor extractor) {
    return List.of(endpoint(extractor, selectedOption(extractor).map(Option::getName).orElse(null)));
  }

  /** The polling adapter stores the selected table encoded; see {@link MsSqlTableIdentifier}. */
  public static List<ExternalEndpoint> resolvePollingAdapter(IParameterExtractor extractor) {
    var table = selectedOption(extractor)
        .map(option -> option.getInternalName() == null || option.getInternalName().isBlank()
            ? option.getName()
            : option.getInternalName())
        .map(MsSqlEndpointResolver::decodedTable)
        .orElse(null);
    return List.of(endpoint(extractor, table));
  }

  private static ExternalEndpoint endpoint(IParameterExtractor extractor, String table) {
    var uri = EndpointUris.ofHostAndPort(SCHEME,
        extractor.singleValueParameter(MsSqlCdcAdapterConfig.HOST_KEY, String.class),
        extractor.singleValueParameter(MsSqlCdcAdapterConfig.PORT_KEY, Integer.class),
        DEFAULT_PORT);
    return ExternalEndpoint.inbound(uri, PROTOCOL)
        .withAttribute(ATTR_DATABASE, "Database",
            extractor.singleValueParameter(MsSqlCdcAdapterConfig.DATABASE_KEY, String.class))
        .withAttribute(ATTR_TABLE, "Table", table)
        .withAttribute(ATTR_AUTHENTICATION, "Authentication", EndpointAttributes.AUTH_USERNAME_PASSWORD)
        .withAttribute(ATTR_TLS, "TLS", String.valueOf(extractor.slideToggleValue(MsSqlCdcAdapterConfig.ENCRYPT_KEY)));
  }

  private static Optional<Option> selectedOption(IParameterExtractor extractor) {
    return Optional.ofNullable(
            extractor.getStaticPropertyByName(MsSqlTablePollingConfig.TABLE_KEY, RuntimeResolvableOneOfStaticProperty.class))
        .map(RuntimeResolvableOneOfStaticProperty::getOptions)
        .flatMap(options -> options.stream().filter(Option::isSelected).findFirst());
  }

  private static String decodedTable(String selection) {
    try {
      var table = MsSqlTableIdentifier.decode(selection);
      return table.schema() + "." + table.table();
    } catch (IllegalArgumentException e) {
      return null;
    }
  }
}
