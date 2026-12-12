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

package org.apache.streampipes.storage.couchdb.impl.user;

import org.apache.streampipes.couchdb.client.CouchServer;
import org.apache.streampipes.couchdb.client.exception.DocumentConflictException;
import org.apache.streampipes.couchdb.client.exception.DocumentNotFoundException;
import org.apache.streampipes.couchdb.client.transport.CouchRequest;
import org.apache.streampipes.couchdb.client.transport.CouchResponse;
import org.apache.streampipes.couchdb.client.transport.CouchTransport;
import org.apache.streampipes.model.favorites.Favorite;
import org.apache.streampipes.model.favorites.FavoriteResourceType;
import org.apache.streampipes.storage.couchdb.CouchDbCodecs;
import org.apache.streampipes.storage.couchdb.CouchDbStores;
import org.apache.streampipes.storage.couchdb.serializer.GsonSerializer;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FavoriteStorageImplTest {

  private static final String ID = "YWxpY2U:ASSET:YXNzZXQ";
  private static final String LEGACY_DOCUMENT = """
      {"_id":"YWxpY2U:ASSET:YXNzZXQ","_rev":"1-a",
       "userId":"alice","resourceType":"ASSET","resourceId":"asset"}
      """;
  private static final String MISSING = "{\"error\":\"not_found\",\"reason\":\"missing\"}";
  private static final String CONFLICT = "{\"error\":\"conflict\",\"reason\":\"Document update conflict.\"}";
  private static final String OK = "{\"ok\":true,\"id\":\"" + ID + "\",\"rev\":\"2-b\"}";

  @Test
  void readsExistingDocumentsAndPreservesTheUserKeyRange() {
    String rows = "{\"rows\":[{\"id\":\"" + ID + "\",\"doc\":" + LEGACY_DOCUMENT + "}]}";
    var transport = new ScriptedTransport().respond(200, rows).respond(200, rows);
    var storage = transport.storage();

    var all = storage.findAll();
    assertEquals(1, all.size());
    assertEquals(ID, all.getFirst().getElementId());
    assertEquals("1-a", all.getFirst().getRev());
    assertEquals(ID, storage.findForUser("alice").getFirst().getElementId());
    String path = URLDecoder.decode(transport.requests.getLast().path(), StandardCharsets.UTF_8);
    assertTrue(path.startsWith("/favorites/_all_docs?"));
    assertTrue(path.contains("start_key=\"YWxpY2U:\""));
    assertTrue(path.contains("end_key=\"YWxpY2U:\ufff0\""));
    assertTrue(path.contains("include_docs=true"));
    assertFalse(transport.closed, "storage operations must not close the shared transport");
  }

  @Test
  void createsWithTheStableDocumentIdAndAcceptsAnExistingFavorite() {
    var transport = new ScriptedTransport().respond(201, OK).respond(409, CONFLICT).respond(200, LEGACY_DOCUMENT);
    var storage = transport.storage();
    var favorite = new Favorite("alice", FavoriteResourceType.ASSET, "asset");

    storage.add(favorite);
    assertEquals(ID, favorite.getElementId());
    var request = transport.requests.getLast();
    assertEquals("PUT", request.method());
    assertEquals("/favorites/" + ID, URLDecoder.decode(request.path(), StandardCharsets.UTF_8));
    storage.add(new Favorite("alice", FavoriteResourceType.ASSET, "asset"));
    assertEquals("GET", transport.requests.getLast().method());
  }

  @Test
  void doesNotHideAnAddConflictWhenTheExistingDocumentCannotBeRead() {
    var storage = new ScriptedTransport().respond(409, CONFLICT).respond(404, MISSING).storage();

    assertThrows(DocumentNotFoundException.class,
        () -> storage.add(new Favorite("alice", FavoriteResourceType.ASSET, "asset")));
  }

  @Test
  void ignoresAnAlreadyMissingFavorite() {
    var storage = new ScriptedTransport().respond(404, MISSING).storage();

    storage.remove("alice", FavoriteResourceType.ASSET, "asset");
  }

  @Test
  void acceptsAConcurrentRemovalButReportsAConflictIfTheFavoriteStillExists() {
    var transport = new ScriptedTransport()
        .respond(200, "", Map.of("etag", "\"1-a\""))
        .respond(409, CONFLICT)
        .respond(404, MISSING)
        .respond(200, "", Map.of("etag", "\"1-a\""))
        .respond(409, CONFLICT)
        .respond(200, "", Map.of("etag", "\"2-b\""));
    var storage = transport.storage();

    storage.remove("alice", FavoriteResourceType.ASSET, "asset");
    assertThrows(DocumentConflictException.class,
        () -> storage.remove("alice", FavoriteResourceType.ASSET, "asset"));
  }

  @Test
  void relationshipKeysAreStableAndSeparateUsersAndResourceTypes() {
    var keys = new HashSet<String>();
    for (var user : new String[]{"alice", "alice:", "bob", "üser"}) {
      for (var type : FavoriteResourceType.values()) {
        keys.add(FavoriteStorageImpl.documentId(user, type, "urn:resource/one"));
      }
    }
    assertEquals(20, keys.size());
    assertEquals(
        FavoriteStorageImpl.documentId("alice", FavoriteResourceType.ASSET, "urn:resource/one"),
        FavoriteStorageImpl.documentId("alice", FavoriteResourceType.ASSET, "urn:resource/one")
    );
    assertNotEquals(
        FavoriteStorageImpl.documentId("alice", FavoriteResourceType.ASSET, "urn:resource/one"),
        FavoriteStorageImpl.documentId("alice", FavoriteResourceType.ASSET, "urn:resource/two")
    );
  }

  @Test
  void arbitraryIdsCannotEscapeTheirUsersKeyRange() {
    String key = FavoriteStorageImpl.documentId("a:/b", FavoriteResourceType.CHART, "../x:CHART:ü");
    assertFalse(key.contains("/"));
    assertEquals(3, key.split(":").length);
    assertNotEquals(key, FavoriteStorageImpl.documentId("a", FavoriteResourceType.CHART, "/b:../x:CHART:ü"));
  }

  @Test
  void serializesOneRelationshipWithCouchDbIdentityAndNoResourceMetadata() {
    var gson = GsonSerializer.getGsonBuilder().create();
    var favorite = new Favorite("alice", FavoriteResourceType.DASHBOARD, "dashboard");
    favorite.setElementId(FavoriteStorageImpl.documentId("alice", FavoriteResourceType.DASHBOARD, "dashboard"));
    favorite.setRev("1-revision");
    var json = gson.toJsonTree(favorite).getAsJsonObject();
    assertEquals(favorite.getElementId(), json.get("_id").getAsString());
    assertEquals("1-revision", json.get("_rev").getAsString());
    assertEquals(5, json.size());
    var restored = gson.fromJson(json, Favorite.class);
    assertEquals("alice", restored.getUserId());
    assertEquals(FavoriteResourceType.DASHBOARD, restored.getResourceType());
    assertEquals("dashboard", restored.getResourceId());
  }

  private static class ScriptedTransport implements CouchTransport {

    private final List<CouchRequest> requests = new ArrayList<>();
    private final Deque<CouchResponse> responses = new ArrayDeque<>();
    private boolean closed;

    FavoriteStorageImpl storage() {
      var server = CouchServer.builder().transport(config -> this).build();
      return new FavoriteStorageImpl(new CouchDbStores(server, CouchDbCodecs.defaults()));
    }

    ScriptedTransport respond(int status, String body) {
      return respond(status, body, Map.of());
    }

    ScriptedTransport respond(int status, String body, Map<String, String> headers) {
      responses.add(new CouchResponse(status, headers,
          new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8))));
      return this;
    }

    @Override
    public CouchResponse send(CouchRequest request, Map<String, String> headers) {
      requests.add(request);
      if (request.method().equals("HEAD") && request.path().equals("/favorites")) {
        return new CouchResponse(200, Map.of(), new ByteArrayInputStream(new byte[0]));
      }
      return responses.removeFirst();
    }

    @Override
    public void close() {
      closed = true;
    }
  }
}

