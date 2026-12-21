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
package org.apache.streampipes.rest.impl.admin;

import org.apache.streampipes.manager.permission.PermissionManager;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.client.user.Permission;
import org.apache.streampipes.model.client.user.PermissionBuilder;
import org.apache.streampipes.model.client.user.PermissionEntry;
import org.apache.streampipes.model.client.user.PrincipalType;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.pipeline.ManagingResource;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.resource.management.PermissionResourceManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;
import org.apache.streampipes.storage.api.user.IPermissionStorage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PermissionResourceTest {
  private final SpResourceManager resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
  private final IPermissionStorage db = mock(IPermissionStorage.class);
  private final Permission parent = permission("stream", SpDataStream.class);
  private final Permission child = permission("sink", Pipeline.class);
  private final Pipeline pipeline = new Pipeline();
  private final SpDataStream stream = new SpDataStream();
  private PermissionResource resource;
  private boolean admin;

  @BeforeEach
  void setup() {
    when(resources.managePermissions()).thenReturn(new PermissionResourceManager(db));
    resource = new PermissionResource(resources) {
      @Override
      protected String getAuthenticatedUserSid() {
        return "owner";
      }

      @Override
      protected boolean isAdminOrHasAnyAuthority(String... authorities) {
        return admin;
      }
    };
    stream.setElementId("stream");
    stream.setCorrespondingAdapterId("adapter");
    var adapter = new AdapterDescription();
    adapter.setElementId("adapter");
    adapter.setCorrespondingDataStreamElementId("stream");
    adapter.setManagedPipelineIds(List.of("sink"));
    pipeline.setPipelineId("sink");
    pipeline.setStreams(List.of(stream));
    pipeline.setManagedBy(adapter.managingResource());
    when(resources.manageDataStreams().find("stream")).thenReturn(stream);
    when(resources.manageAdapters().getDb().getElementById("adapter")).thenReturn(adapter);
    when(resources.managePipelines().find("sink")).thenReturn(pipeline);
    when(db.getUserPermissionsForObject("stream")).thenReturn(List.of(parent));
    when(db.getUserPermissionsForObject("sink")).thenReturn(List.of(child));
    when(db.updateElement(any())).thenAnswer(call -> call.getArgument(0));
  }

  private Permission permission(String id, Class<?> type) {
    var permission = PermissionBuilder.create(id, type, "owner").build();
    permission.setPermissionId("acl-" + id);
    permission.setRev("rev-" + id);
    return permission;
  }

  @Test
  void inheritsOwnerPublicAccessAndGrantsOnCreationAndUpdate() {
    parent.setPublicElement(true);
    parent.addPermissionEntry(new PermissionEntry("team", PrincipalType.GROUP));
    var created = new PermissionManager().makePermission(pipeline, "editor", resources.managePermissions());
    assertEquals("owner", created.getOwnerSid());
    assertEquals(parent.getGrantedAuthorities(), created.getGrantedAuthorities());
    assertTrue(created.isPublicElement());

    var change = permission("stream", SpDataStream.class);
    change.setOwnerSid("new-owner");
    change.setReadAnonymous(true);
    change.addPermissionEntry(new PermissionEntry("user", PrincipalType.USER_ACCOUNT));
    resource.updatePermission("acl-stream", change, null);

    var writes = ArgumentCaptor.forClass(Permission.class);
    verify(db, times(2)).updateElement(writes.capture());
    var updated = writes.getAllValues().getFirst();
    assertEquals("sink", updated.getObjectInstanceId());
    assertEquals("acl-sink", updated.getPermissionId());
    assertEquals("rev-sink", updated.getRev());
    assertEquals(Pipeline.class.getCanonicalName(), updated.getObjectClassName());
    assertEquals("new-owner", updated.getOwnerSid());
    assertEquals(change.getGrantedAuthorities(), updated.getGrantedAuthorities());
    assertFalse(updated.isPublicElement());
    assertFalse(updated.isReadAnonymous());
  }

  @Test
  void rejectsDirectChangesEvenForAdminsAndSpoofedClasses() {
    admin = true;
    var request = permission("sink", SpDataStream.class);
    var error = assertThrows(ResponseStatusException.class,
        () -> resource.updatePermission("acl-sink", request, null));
    assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    verify(db, never()).updateElement(any());
  }

  @Test
  void rejectsUnrelatedMissingAndForeignDependenciesBeforeWriting() {
    for (var ids : List.of(List.of("other"), List.<String>of())) {
      assertThrows(ResponseStatusException.class, () -> resource.updatePermission("acl-stream", parent, ids));
    }
    pipeline.setManagedBy(new ManagingResource("adapter", "another"));
    assertThrows(ResponseStatusException.class, () -> resource.updatePermission("acl-stream", parent, List.of("sink")));
    verify(db, never()).updateElement(any());
  }

  @Test
  void staleParentCannotChangeDependentPermissions() {
    var stale = permission("stream", SpDataStream.class);
    stale.setRev("outdated");
    var error = assertThrows(ResponseStatusException.class,
        () -> resource.updatePermission("acl-stream", stale, null));
    assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    verify(db, never()).updateElement(any());
  }

  @Test
  void restoresChildWhenParentWriteConflicts() {
    when(db.updateElement(parent)).thenThrow(new StorageConflictException("changed"));
    assertThrows(StorageConflictException.class,
        () -> resource.updatePermission("acl-stream", parent, List.of("sink")));
    verify(db).updateElement(child);
  }

  @Test
  void independentPipelineRemainsEditableByOwnerOnly() {
    pipeline.setManagedBy(null);
    child.setOwnerSid("another-owner");
    assertThrows(ResponseStatusException.class, () -> resource.updatePermission("acl-sink", child, null));
    child.setOwnerSid("owner");
    resource.updatePermission("acl-sink", child, null);
    verify(db).updateElement(child);
  }
}
