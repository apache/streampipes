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

package org.apache.streampipes.rest.impl;

import org.apache.streampipes.model.client.user.ServiceAccount;
import org.apache.streampipes.model.client.user.UserAccount;
import org.apache.streampipes.resource.management.FavoriteCleanupManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.user.IUserStorage;
import org.apache.streampipes.user.management.util.PasswordUtil;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UserAccountUpdateTest {

  private final IUserStorage users = mock(IUserStorage.class);
  private UserResource resource;

  @BeforeEach
  void setUp() {
    var resourceManager = mock(SpResourceManager.class);
    when(resourceManager.manageFavoriteCleanup()).thenReturn(mock(FavoriteCleanupManager.class));
    var proxy = new ProxyFactory(new UserResource(null, users, resourceManager));
    proxy.addAdvisor(AuthorizationManagerBeforeMethodInterceptor.preAuthorize());
    resource = (UserResource) proxy.getProxy();
    authenticate("ROLE_ADMIN");
  }

  @AfterEach
  void clearAuthentication() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void adminReplacesLocalUserPassword() throws Exception {
    var existing = localAccount();
    existing.setPassword(PasswordUtil.encryptPassword("old password"));
    when(users.getUserById("target")).thenReturn(existing);

    var edits = localAccount();
    edits.setFullName("Updated name");
    edits.setPassword("new password");
    var response = resource.updateUserAccountDetails("target", true, edits);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    verify(users).updateUser(edits);
    assertEquals("Updated name", edits.getFullName());
    assertTrue(PasswordUtil.validatePassword("new password", edits.getPassword()));
    assertFalse(PasswordUtil.validatePassword("old password", edits.getPassword()));
  }

  @Test
  void regularEditPreservesStoredPassword() {
    var existing = localAccount();
    existing.setPassword("stored hash");
    when(users.getUserById("target")).thenReturn(existing);
    var edits = localAccount();
    edits.setPassword("");
    resource.updateUserAccountDetails("target", false, edits);
    verify(users).updateUser(edits);
    assertEquals("stored hash", edits.getPassword());
  }

  @Test
  void deniesOtherRolesBeforeAccessingUserStorage() {
    for (String role : new String[]{"ROLE_PIPELINE_USER", "ROLE_SERVICE_ADMIN"}) {
      authenticate(role);
      assertThrows(AccessDeniedException.class,
          () -> resource.updateUserAccountDetails("target", true, localAccount()));
    }
    verifyNoInteractions(users);
  }

  @Test
  void rejectsBlankPasswords() {
    when(users.getUserById("target")).thenReturn(localAccount());
    for (String password : new String[]{null, "", "  "}) {
      var edits = localAccount();
      edits.setPassword(password);
      var response = resource.updateUserAccountDetails("target", true, edits);
      assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }
    verify(users, never()).updateUser(any());
  }

  @Test
  void rejectsMissingAndExternallyManagedAccounts() {
    var externalUser = localAccount();
    externalUser.setProvider("oidc");
    when(users.getUserById("external")).thenReturn(externalUser);
    when(users.getUserById("service")).thenReturn(new ServiceAccount());

    var edits = localAccount();
    edits.setPassword("new password");
    assertEquals(HttpStatus.NOT_FOUND, resource.updateUserAccountDetails("missing", true, edits).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, resource.updateUserAccountDetails("service", true, edits).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, resource.updateUserAccountDetails("external", true, edits).getStatusCode());
    verify(users, never()).updateUser(any());
  }

  private UserAccount localAccount() {
    var user = new UserAccount();
    user.setPrincipalId("target");
    user.setUsername("target@example.org");
    return user;
  }

  private void authenticate(String role) {
    var context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(new UsernamePasswordAuthenticationToken(
        "caller", null, AuthorityUtils.createAuthorityList(role)));
    SecurityContextHolder.setContext(context);
  }
}
