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
package org.apache.streampipes.service.core.storage;

import org.apache.streampipes.couchdb.client.CouchServer;
import org.apache.streampipes.manager.setup.design.UserDesignDocument;
import org.apache.streampipes.model.client.user.UserAccount;
import org.apache.streampipes.resource.management.FavoriteCleanupManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.rest.impl.UserResource;
import org.apache.streampipes.storage.api.user.IPermissionStorage;
import org.apache.streampipes.storage.api.user.IRoleStorage;
import org.apache.streampipes.storage.api.user.IUserGroupStorage;
import org.apache.streampipes.storage.couchdb.CouchDbCodecs;
import org.apache.streampipes.storage.couchdb.CouchDbStores;
import org.apache.streampipes.storage.couchdb.impl.user.UserStorage;
import org.apache.streampipes.user.management.authentication.StreamPipesCredentialsMatcher;
import org.apache.streampipes.user.management.service.SpUserDetailsService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@EnabledIfSystemProperty(named = "streampipes.couchdb.integration", matches = "true")
class AdminPasswordUpdateIntegrationTest {

  @Test
  void changedPasswordIsUsedOnTheNextLogin() {
    try (var couch = new GenericContainer<>("couchdb:3.5.3")
        .withEnv("COUCHDB_USER", "admin")
        .withEnv("COUCHDB_PASSWORD", "admin")
        .withExposedPorts(5984)
        .waitingFor(Wait.forHttp("/_up").forStatusCode(200))) {
      couch.start();
      try (var server = CouchServer.builder()
          .url("http", couch.getHost(), couch.getMappedPort(5984))
          .credentials("admin", "admin").build()) {
        var stores = new CouchDbStores(server, CouchDbCodecs.defaults());
        stores.database(CouchDbStores.USER_DB_NAME).design().sync(new UserDesignDocument().make());
        var users = new CachedUserStorage(new UserStorage(stores), new ConcurrentMapCacheManager());
        var encoder = new StreamPipesCredentialsMatcher();
        var provider = new DaoAuthenticationProvider(new SpUserDetailsService(
            users, mock(IPermissionStorage.class), mock(IRoleStorage.class), mock(IUserGroupStorage.class)));
        provider.setPasswordEncoder(encoder);

        var user = UserAccount.from("user@example.org", encoder.encode("old password"), Set.of());
        user.setPrincipalId("target");
        users.storeUser(user);
        var oldLogin = UsernamePasswordAuthenticationToken.unauthenticated(user.getUsername(), "old password");
        assertTrue(provider.authenticate(oldLogin).isAuthenticated());

        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            "admin", null, AuthorityUtils.createAuthorityList("ROLE_ADMIN")));
        var edits = users.getAllUserAccounts().getFirst();
        edits.setPassword("new password");
        var resourceManager = mock(SpResourceManager.class);
        when(resourceManager.manageFavoriteCleanup()).thenReturn(mock(FavoriteCleanupManager.class));
        var resource = new UserResource(null, users, resourceManager);
        var result = resource.updateUserAccountDetails(user.getPrincipalId(), true, edits);
        assertEquals(HttpStatus.OK, result.getStatusCode());

        assertThrows(BadCredentialsException.class, () -> provider.authenticate(oldLogin));
        var newLogin = UsernamePasswordAuthenticationToken.unauthenticated(user.getUsername(), "new password");
        assertTrue(provider.authenticate(newLogin).isAuthenticated());
      }
    } finally {
      SecurityContextHolder.clearContext();
    }
  }
}
