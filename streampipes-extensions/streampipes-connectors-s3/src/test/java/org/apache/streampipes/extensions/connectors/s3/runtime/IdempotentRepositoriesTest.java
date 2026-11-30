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

package org.apache.streampipes.extensions.connectors.s3.runtime;

import org.apache.streampipes.extensions.connectors.s3.route.AfterReadAction;

import org.apache.camel.spi.IdempotentRepository;
import org.apache.camel.support.processor.idempotent.FileIdempotentRepository;
import org.apache.camel.support.processor.idempotent.MemoryIdempotentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IdempotentRepositoriesTest {

  private static final Path STORE_DIR = Path.of(".streampipes", "service", "s3-idempotent");

  @Test
  void keepInMemoryUsesMemoryRepository() {
    IdempotentRepository repository =
        IdempotentRepositories.create(AfterReadAction.KEEP_IN_MEMORY, "sp:adapter:1");

    assertInstanceOf(MemoryIdempotentRepository.class, repository);
  }

  @Test
  void keepPersistentUsesBoundedFileRepositoryPerAdapter() {
    var elementId = "sp:adapterdescription:abc123";

    IdempotentRepository repository =
        IdempotentRepositories.create(AfterReadAction.KEEP_PERSISTENT, elementId);

    // The repository is only constructed here, not started, so no file is written.
    var fileRepository = assertInstanceOf(FileIdempotentRepository.class, repository);
    assertEquals(IdempotentRepositories.storeFile(elementId).toFile(), fileRepository.getFileStore());
    assertEquals(IdempotentRepositories.MAX_FILE_STORE_BYTES, fileRepository.getMaxFileStoreSize());
    assertEquals(IdempotentRepositories.DROP_OLDEST_BYTES, fileRepository.getDropOldestFileStore());
  }

  @ParameterizedTest
  @EnumSource(value = AfterReadAction.class, names = {"MOVE", "DELETE"})
  void destructiveActionsNeedNoRepository(AfterReadAction action) {
    // The object is gone from the source bucket after reading, so there is nothing to deduplicate.
    assertNull(IdempotentRepositories.create(action, "sp:adapter:1"));
  }

  @Test
  void storeFileReplacesUnsafeCharactersInElementId() {
    var path = IdempotentRepositories.storeFile("sp:adapterdescription:abc123");

    assertEquals("sp_adapterdescription_abc123.txt", path.getFileName().toString());
    assertTrue(path.endsWith(STORE_DIR.resolve("sp_adapterdescription_abc123.txt")),
        "Unexpected store location: " + path);
  }

  @Test
  void storeFileKeepsSafeCharacters() {
    var path = IdempotentRepositories.storeFile("adapter-1_v2.0");

    assertEquals("adapter-1_v2.0.txt", path.getFileName().toString());
  }

  @Test
  void storeFileCannotEscapeTheStoreDirectory() {
    var path = IdempotentRepositories.storeFile("../../etc/passwd");

    assertEquals(".._.._etc_passwd.txt", path.getFileName().toString());
    assertTrue(path.normalize().getParent().endsWith(STORE_DIR),
        "Unexpected store location: " + path);
  }

  @Test
  void differentAdaptersGetDifferentStoreFiles() {
    assertNotEquals(
        IdempotentRepositories.storeFile("sp:adapter:1"),
        IdempotentRepositories.storeFile("sp:adapter:2"));
  }
}