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

import org.apache.streampipes.couchdb.client.TypedCollection;
import org.apache.streampipes.couchdb.client.exception.DocumentConflictException;
import org.apache.streampipes.model.favorites.Favorite;
import org.apache.streampipes.model.favorites.FavoriteResourceType;
import org.apache.streampipes.storage.api.user.IFavoriteStorage;
import org.apache.streampipes.storage.couchdb.CouchDbStores;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

public class FavoriteStorageImpl implements IFavoriteStorage {

  private final TypedCollection<Favorite> favorites;

  public FavoriteStorageImpl(CouchDbStores stores) {
    this.favorites = stores.gson("favorites").typed(Favorite.class);
  }

  @Override
  public List<Favorite> findAll() {
    return favorites.findAll();
  }

  @Override
  public List<Favorite> findForUser(String userId) {
    String prefix = userPrefix(userId);
    return favorites.allDocs()
        .startKey(prefix)
        .endKey(prefix + "\ufff0")
        .docs();
  }

  @Override
  public boolean contains(String userId, FavoriteResourceType resourceType, String resourceId) {
    return favorites.exists(documentId(userId, resourceType, resourceId));
  }

  @Override
  public void add(Favorite favorite) {
    favorite.setElementId(documentId(favorite.getUserId(), favorite.getResourceType(), favorite.getResourceId()));
    try {
      favorites.create(favorite);
    } catch (DocumentConflictException e) {
      favorites.get(favorite.getElementId());
    }
  }

  @Override
  public void remove(String userId, FavoriteResourceType resourceType, String resourceId) {
    String id = documentId(userId, resourceType, resourceId);
    try {
      favorites.delete(id);
    } catch (DocumentConflictException e) {
      if (favorites.exists(id)) {
        throw e;
      }
    }
  }

  static String documentId(String userId, FavoriteResourceType resourceType, String resourceId) {
    return userPrefix(userId) + resourceType.name() + ":" + encode(resourceId);
  }

  private static String userPrefix(String userId) {
    return encode(userId) + ":";
  }

  private static String encode(String value) {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
  }
}
