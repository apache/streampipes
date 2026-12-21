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

package org.apache.streampipes.extensions.connectors.s3.route;

import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.component.aws2.s3.AWS2S3Endpoint;
import org.apache.camel.model.RouteDefinition;
import org.apache.camel.spi.IdempotentRepository;

import java.util.function.BiConsumer;

/**
 * Polls the bucket and hands every listed object to the {@link S3ObjectIngestor}.
 *
 * <p>Camel only lists the bucket and fetches object metadata. It neither downloads nor modifies
 * objects: its delete/move-after-read also fires for objects the adapter did not ingest.</p>
 */
public class S3IngestRoute extends RouteBuilder {

  public static final String ROUTE_ID = "streampipes-s3-ingest";

  static final String KEY_HEADER = "CamelAwsS3Key";
  static final String ETAG_HEADER = "CamelAwsS3ETag";

  private final S3IngestSettings settings;
  private final S3ObjectIngestor ingestor;
  private final IdempotentRepository idempotentRepository;
  private final BiConsumer<String, Exception> errorReporter;

  public S3IngestRoute(
      S3IngestSettings settings,
      S3ObjectStore objects,
      S3ObjectHandler handler,
      IdempotentRepository idempotentRepository,
      BiConsumer<String, Exception> errorReporter
  ) {
    this.settings = settings;
    this.idempotentRepository = idempotentRepository;
    this.errorReporter = errorReporter;
    this.ingestor = new S3ObjectIngestor(settings, objects, handler, idempotentRepository, errorReporter);
  }

  @Override
  public void configure() throws Exception {
    // Started and stopped with the context; the file-backed repository loads its file on start.
    getContext().addService(idempotentRepository);

    // The ingestor reports object failures itself, so what arrives here is a failed poll.
    onException(Exception.class)
        .handled(true)
        .process(exchange -> errorReporter.accept(
            header(exchange, KEY_HEADER),
            exchange.getProperty(Exchange.EXCEPTION_CAUGHT, Exception.class)));

    source()
        .routeId(ROUTE_ID)
        .process(exchange -> ingestor.onObject(header(exchange, KEY_HEADER), header(exchange, ETAG_HEADER)));
  }

  /**
   * The polling S3 endpoint. Overridden in tests to feed the route without a bucket.
   */
  protected RouteDefinition source() {
    var endpoint = getContext().getEndpoint(endpointUri(), AWS2S3Endpoint.class);
    var prefix = settings.pattern().literalPrefix();
    if (!prefix.isEmpty()) {
      // Set on the configuration rather than in the URI, so no character of a key needs escaping.
      endpoint.getConfiguration().setPrefix(prefix);
    }
    return from(endpoint);
  }

  private static String header(Exchange exchange, String name) {
    return exchange.getIn().getHeader(name, String.class);
  }

  private String endpointUri() {
    return "aws2-s3://" + settings.connection().bucket()
        + "?amazonS3Client=#s3Client"
        + "&autoCreateBucket=false"
        + "&ignoreBody=true"
        + "&includeFolders=false"
        + "&bridgeErrorHandler=true"
        + "&deleteAfterRead=false"
        + "&moveAfterRead=false"
        + "&delay=" + settings.pollDelayMs()
        + "&maxMessagesPerPoll=" + settings.maxPerPoll();
  }
}
