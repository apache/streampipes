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

package org.apache.streampipes.extensions.api.runtime;

import org.apache.streampipes.commons.exceptions.SpConfigurationException;
import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import java.util.List;

/**
 * Optional interface for adapters and data sinks that connect to external systems.
 *
 * <p>Core calls it to find out which external endpoints (OPC UA servers, brokers, PLCs, databases)
 * a configured adapter or sink connects to, for example to show them in the topology view.</p>
 *
 * <p>Implementations must work purely on the configuration: they must not open connections, and
 * they cannot read secret values ({@code secretValue(...)} throws).</p>
 *
 * <p>The connector is responsible for the endpoint URI; core stores it as returned. Return
 * {@code scheme://host:port[/path]} with the connector's default port filled in, lowercase scheme and
 * host, and without user info, query or fragment, so that the same system gets the same URI and no
 * credentials leave the extension service. {@code EndpointUris.of(uri, defaultScheme, defaultPort)}
 * builds this form.</p>
 */
public interface SupportsEndpointResolution {

  List<ExternalEndpoint> resolveEndpoints(IStaticPropertyExtractor extractor) throws SpConfigurationException;

}
