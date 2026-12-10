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

import org.apache.streampipes.export.GenericStorageResourceRegistry;
import org.apache.streampipes.model.pipeline.PersistPipelineOwner;
import org.apache.streampipes.rest.core.base.impl.AbstractAuthGuardedRestResource;
import org.apache.streampipes.rest.security.AuthConstants;
import org.apache.streampipes.rest.shared.exception.SpMessageException;
import org.apache.streampipes.serializers.json.JacksonSerializer;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;
import org.apache.streampipes.storage.api.exceptions.StorageException;
import org.apache.streampipes.storage.api.exceptions.StorageNotFoundException;
import org.apache.streampipes.storage.api.system.IGenericStorage;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@RestController
@RequestMapping("/api/v2/storage-generic")
public class GenericStorageResource extends AbstractAuthGuardedRestResource {

  private final IGenericStorage genericStorage;

  public GenericStorageResource(IGenericStorage genericStorage) {
    this.genericStorage = genericStorage;
  }

  public static final String APP_DOC_NAME = "appDocName";

  private static final Logger LOG = LoggerFactory.getLogger(GenericStorageResource.class);

  @GetMapping(path = "/{appDocName}", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(AuthConstants.HAS_READ_GENERIC_STORAGE_PRIVILEGE)
  public ResponseEntity<List<Map<String, Object>>> getAll(@PathVariable(APP_DOC_NAME) String appDocName) {
    return ok(call(() -> genericStorage.findAll(appDocName)));
  }

  @PostMapping(
      path = "/{appDocName}",
      produces = MediaType.APPLICATION_JSON_VALUE,
      consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(AuthConstants.HAS_WRITE_GENERIC_STORAGE_PRIVILEGE)
  public ResponseEntity<Map<String, Object>> create(@PathVariable(APP_DOC_NAME) String appDocName,
                                                    @RequestBody String document) {
    if (GenericStorageResourceRegistry.INSTANCE.hasPipelineOwners()) {
      requireGenericWrite(document, true);
    }
    return ok(call(() -> genericStorage.create(document)));
  }

  @PostMapping(
      path = "/{appDocName}/find",
      produces = MediaType.APPLICATION_JSON_VALUE,
      consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(AuthConstants.HAS_READ_GENERIC_STORAGE_PRIVILEGE)
  public ResponseEntity<List<Map<String, Object>>> find(@PathVariable(APP_DOC_NAME) String appDocName,
                                                        @RequestBody Map<String, Object> query) {
    return ok(call(() -> genericStorage.find(appDocName, query)));
  }

  @GetMapping(path = "/{appDocName}/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(AuthConstants.HAS_READ_GENERIC_STORAGE_PRIVILEGE)
  public ResponseEntity<Map<String, Object>> getCategory(@PathVariable(APP_DOC_NAME) String appDocName,
                                                         @PathVariable("id") String documentId) {
    return ok(call(() -> genericStorage.findOne(documentId)));
  }

  @PutMapping(
      path = "/{appDocName}/{id}",
      produces = MediaType.APPLICATION_JSON_VALUE,
      consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(AuthConstants.HAS_WRITE_GENERIC_STORAGE_PRIVILEGE)
  public ResponseEntity<Map<String, Object>> update(@PathVariable(APP_DOC_NAME) String appDocName,
                                                    @PathVariable("id") String documentId,
                                                    @RequestBody String document) {
    if (GenericStorageResourceRegistry.INSTANCE.hasPipelineOwners()) {
      requireGenericWrite(document, false);
      requireGenericWrite(call(() -> genericStorage.findOneWithNullIfEmpty(documentId)));
    }
    return ok(call(() -> genericStorage.update(documentId, document)));
  }

  @DeleteMapping(path = "/{appDocName}/{id}/{rev}", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(AuthConstants.HAS_WRITE_GENERIC_STORAGE_PRIVILEGE)
  public ResponseEntity<Void> delete(@PathVariable(APP_DOC_NAME) String appDocName,
                                     @PathVariable("id") String documentId,
                                     @PathVariable("rev") String rev) {
    if (GenericStorageResourceRegistry.INSTANCE.hasPipelineOwners()) {
      requireGenericWrite(call(() -> genericStorage.findOneWithNullIfEmpty(documentId)));
    }
    call(() -> {
      genericStorage.delete(documentId, rev);
      return null;
    });
    return ok();
  }

  private void requireGenericWrite(String json, boolean checkSubmittedId) {
    try {
      var document = JacksonSerializer.getObjectMapper().readTree(json);
      if (document == null || !document.isObject()) {
        throw new SpMessageException(HttpStatus.BAD_REQUEST, new IllegalArgumentException("Expected a JSON document"));
      }
      requireGenericWrite(Map.of("appDocType", document.path("appDocType").asText()));
      if (checkSubmittedId && document.hasNonNull("_rev") && document.hasNonNull("_id")) {
        requireGenericWrite(call(() -> genericStorage.findOneWithNullIfEmpty(document.get("_id").asText())));
      }
    } catch (JsonProcessingException e) {
      throw new SpMessageException(HttpStatus.BAD_REQUEST, e);
    }
  }

  private void requireGenericWrite(Map<String, Object> document) {
    if (document != null && document.get("appDocType") instanceof String type
        && GenericStorageResourceRegistry.INSTANCE.find(type)
            .filter(entry -> PersistPipelineOwner.class.isAssignableFrom(entry.permissions().resourceClass())).isPresent()) {
      throw new SpMessageException(HttpStatus.CONFLICT, new IllegalArgumentException("Use the producer's management API"));
    }
  }

  private <T> T call(Supplier<T> storageCall) {
    try {
      return storageCall.get();
    } catch (StorageNotFoundException e) {
      throw new SpMessageException(HttpStatus.NOT_FOUND, e);
    } catch (StorageConflictException e) {
      throw new SpMessageException(HttpStatus.CONFLICT, e);
    } catch (StorageException e) {
      LOG.error("Could not connect to storage", e);
      throw new SpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, e);
    }
  }
}
