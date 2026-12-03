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

import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;
import org.apache.streampipes.extensions.connectors.mssql.adapter.cdc.MsSqlCdcAdapterConfig;
import org.apache.streampipes.extensions.connectors.mssql.adapter.polling.MsSqlTableIdentifier;
import org.apache.streampipes.model.staticproperty.Option;
import org.apache.streampipes.model.staticproperty.RuntimeResolvableOneOfStaticProperty;
import org.apache.streampipes.model.topology.endpoint.EndpointAttribute;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.model.topology.endpoint.EndpointDirection;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MsSqlEndpointResolverTest {

  @Test
  void shouldResolveCdcAdapterWithDatabaseTableAndEncryption() {
    var extractor = extractor(true, option("dbo.Orders", null));

    var endpoint = MsSqlEndpointResolver.resolveCdcAdapter(extractor).get(0);

    assertEquals("sqlserver://sql.plant:1433", endpoint.getUri());
    assertEquals(MsSqlEndpointResolver.PROTOCOL, endpoint.getProtocol());
    assertEquals(EndpointDirection.INBOUND, endpoint.getDirection());
    assertEquals("mes", value(endpoint, MsSqlEndpointResolver.ATTR_DATABASE));
    assertEquals("dbo.Orders", value(endpoint, MsSqlEndpointResolver.ATTR_TABLE));
    assertEquals(EndpointAttributes.AUTH_USERNAME_PASSWORD, value(endpoint, MsSqlEndpointResolver.ATTR_AUTHENTICATION));
    assertEquals("true", value(endpoint, MsSqlEndpointResolver.ATTR_TLS));
    verify(extractor, never()).secretValue(anyString());
  }

  @Test
  void shouldDecodeThePollingAdaptersTableSelection() {
    var encoded = new MsSqlTableIdentifier("prod", "Scans").encode();
    var extractor = extractor(false, option("[prod].[Scans]", encoded));

    var endpoint = MsSqlEndpointResolver.resolvePollingAdapter(extractor).get(0);

    assertEquals("prod.Scans", value(endpoint, MsSqlEndpointResolver.ATTR_TABLE));
    assertEquals("false", value(endpoint, MsSqlEndpointResolver.ATTR_TLS));
  }

  @Test
  void shouldResolveWithoutTableBeforeOneIsSelected() {
    var extractor = extractor(true, null);

    assertNull(value(MsSqlEndpointResolver.resolvePollingAdapter(extractor).get(0), MsSqlEndpointResolver.ATTR_TABLE));
  }

  private IStaticPropertyExtractor extractor(boolean encrypt, Option selectedTable) {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.singleValueParameter(MsSqlCdcAdapterConfig.HOST_KEY, String.class)).thenReturn("SQL.plant");
    when(extractor.singleValueParameter(MsSqlCdcAdapterConfig.PORT_KEY, Integer.class)).thenReturn(null);
    when(extractor.singleValueParameter(MsSqlCdcAdapterConfig.DATABASE_KEY, String.class)).thenReturn("mes");
    when(extractor.slideToggleValue(MsSqlCdcAdapterConfig.ENCRYPT_KEY)).thenReturn(encrypt);
    var table = new RuntimeResolvableOneOfStaticProperty();
    table.setOptions(selectedTable != null ? List.of(new Option("other"), selectedTable) : List.of());
    when(extractor.getStaticPropertyByName(MsSqlCdcAdapterConfig.TABLE_KEY, RuntimeResolvableOneOfStaticProperty.class))
        .thenReturn(table);
    return extractor;
  }

  private Option option(String name, String internalName) {
    var option = internalName != null ? new Option(name, internalName) : new Option(name);
    option.setSelected(true);
    return option;
  }

  private String value(ExternalEndpoint endpoint, String key) {
    return endpoint.getAttributes().stream()
        .filter(attribute -> key.equals(attribute.getKey()))
        .map(EndpointAttribute::getValue)
        .findFirst()
        .orElse(null);
  }
}
