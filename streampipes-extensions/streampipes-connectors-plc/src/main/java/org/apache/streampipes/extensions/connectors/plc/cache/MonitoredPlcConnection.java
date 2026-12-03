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

package org.apache.streampipes.extensions.connectors.plc.cache;

import org.apache.plc4x.java.api.PlcConnection;
import org.apache.plc4x.java.api.exceptions.PlcConnectionException;
import org.apache.plc4x.java.api.messages.PlcBrowseRequest;
import org.apache.plc4x.java.api.messages.PlcPingResponse;
import org.apache.plc4x.java.api.messages.PlcReadRequest;
import org.apache.plc4x.java.api.messages.PlcReadResponse;
import org.apache.plc4x.java.api.messages.PlcSubscriptionRequest;
import org.apache.plc4x.java.api.messages.PlcUnsubscriptionRequest;
import org.apache.plc4x.java.api.messages.PlcWriteRequest;
import org.apache.plc4x.java.api.metadata.PlcConnectionMetadata;
import org.apache.plc4x.java.api.model.PlcTag;
import org.apache.plc4x.java.api.types.PlcResponseCode;
import org.apache.plc4x.java.api.value.PlcValue;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * A leased connection that observes the reads made through it. When the lease is returned after
 * a read that indicates a broken connection, the owner is told so it can discard the connection.
 */
class MonitoredPlcConnection implements PlcConnection {

  private final PlcConnection lease;
  private final Consumer<String> onBroken;
  private final AtomicInteger pendingReads = new AtomicInteger();
  private volatile String brokenReason;

  MonitoredPlcConnection(PlcConnection lease,
                         Consumer<String> onBroken) {
    this.lease = lease;
    this.onBroken = onBroken;
  }

  @Override
  public void close() throws Exception {
    // A read that is still running when the lease is returned was abandoned by its caller's timeout.
    String reason = pendingReads.get() > 0 ? "a read did not complete in time" : brokenReason;
    lease.close();
    if (reason != null) {
      onBroken.accept(reason);
    }
  }

  private CompletableFuture<? extends PlcReadResponse> observe(CompletableFuture<? extends PlcReadResponse> read) {
    pendingReads.incrementAndGet();
    return read.whenComplete((response, error) -> {
      if (error != null) {
        brokenReason = "a read failed";
      } else if (isTransportFailure(response)) {
        brokenReason = "the driver reported a failed read for every tag";
      }
      pendingReads.decrementAndGet();
    });
  }

  static boolean isTransportFailure(PlcReadResponse response) {
    if (response == null) {
      return false;
    }
    var tagNames = response.getTagNames();
    return tagNames != null && !tagNames.isEmpty() && tagNames.stream()
        .allMatch(tag -> response.getResponseCode(tag) == PlcResponseCode.INTERNAL_ERROR);
  }

  @Override
  public PlcReadRequest.Builder readRequestBuilder() {
    return new MonitoredReadRequestBuilder(lease.readRequestBuilder());
  }

  @Override
  public String getProtocolCode() {
    return lease.getProtocolCode();
  }

  @Override
  public String getProtocolName() {
    return lease.getProtocolName();
  }

  @Override
  public String getTransportCode() {
    return lease.getTransportCode();
  }

  @Override
  public String getTransportName() {
    return lease.getTransportName();
  }

  @Override
  public void connect() throws PlcConnectionException {
    lease.connect();
  }

  @Override
  public boolean isConnected() {
    return lease.isConnected();
  }

  @Override
  public Optional<PlcTag> parseTagAddress(String tagAddress) {
    return lease.parseTagAddress(tagAddress);
  }

  @Override
  public Optional<PlcValue> parseTagValue(PlcTag tag,
                                          Object... values) {
    return lease.parseTagValue(tag, values);
  }

  @Override
  public PlcConnectionMetadata getMetadata() {
    return lease.getMetadata();
  }

  @Override
  public CompletableFuture<? extends PlcPingResponse> ping() {
    return lease.ping();
  }

  @Override
  public PlcWriteRequest.Builder writeRequestBuilder() {
    return lease.writeRequestBuilder();
  }

  @Override
  public PlcSubscriptionRequest.Builder subscriptionRequestBuilder() {
    return lease.subscriptionRequestBuilder();
  }

  @Override
  public PlcUnsubscriptionRequest.Builder unsubscriptionRequestBuilder() {
    return lease.unsubscriptionRequestBuilder();
  }

  @Override
  public PlcBrowseRequest.Builder browseRequestBuilder() {
    return lease.browseRequestBuilder();
  }

  private class MonitoredReadRequestBuilder implements PlcReadRequest.Builder {

    private final PlcReadRequest.Builder delegate;

    MonitoredReadRequestBuilder(PlcReadRequest.Builder delegate) {
      this.delegate = delegate;
    }

    @Override
    public PlcReadRequest build() {
      return new MonitoredReadRequest(delegate.build());
    }

    @Override
    public PlcReadRequest.Builder addTagAddress(String name,
                                                String tagAddress) {
      delegate.addTagAddress(name, tagAddress);
      return this;
    }

    @Override
    public PlcReadRequest.Builder addTag(String name,
                                         PlcTag tag) {
      delegate.addTag(name, tag);
      return this;
    }
  }

  private class MonitoredReadRequest implements PlcReadRequest {

    private final PlcReadRequest delegate;

    MonitoredReadRequest(PlcReadRequest delegate) {
      this.delegate = delegate;
    }

    @Override
    public CompletableFuture<? extends PlcReadResponse> execute() {
      return observe(delegate.execute());
    }

    @Override
    public int getNumberOfTags() {
      return delegate.getNumberOfTags();
    }

    @Override
    public LinkedHashSet<String> getTagNames() {
      return delegate.getTagNames();
    }

    @Override
    public PlcResponseCode getTagResponseCode(String name) {
      return delegate.getTagResponseCode(name);
    }

    @Override
    public PlcTag getTag(String name) {
      return delegate.getTag(name);
    }

    @Override
    public List<PlcTag> getTags() {
      return delegate.getTags();
    }
  }
}
