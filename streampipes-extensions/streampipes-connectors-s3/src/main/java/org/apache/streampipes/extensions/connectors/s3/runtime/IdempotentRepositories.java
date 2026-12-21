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

import org.apache.streampipes.commons.environment.Environments;
import org.apache.streampipes.extensions.connectors.s3.route.AfterReadAction;

import org.apache.camel.spi.IdempotentRepository;
import org.apache.camel.support.processor.idempotent.FileIdempotentRepository;
import org.apache.camel.support.processor.idempotent.MemoryIdempotentRepository;

import java.nio.file.Path;


public final class IdempotentRepositories {

  static final int CACHE_SIZE = 10_000;

  static final long MAX_FILE_STORE_BYTES = 8L * 1024 * 1024;
  // A number of entries, not bytes: how many of the oldest keys are dropped once the file is full.
  static final long DROP_OLDEST_ENTRIES = 5_000;

  private IdempotentRepositories() {
  }

  public static IdempotentRepository create(AfterReadAction action, String adapterElementId) {
    return switch (action) {
      case KEEP_PERSISTENT -> fileRepository(adapterElementId);
      // Move and delete take successfully read objects out of the bucket, so the repository only
      // has to remember the objects that failed and were left behind.
      case KEEP_IN_MEMORY, MOVE, DELETE -> MemoryIdempotentRepository.memoryIdempotentRepository(CACHE_SIZE);
    };
  }

  private static IdempotentRepository fileRepository(String adapterElementId) {
    return fileRepository(storeFile(adapterElementId));
  }

  static FileIdempotentRepository fileRepository(Path storeFile) {
    var repository = new FileIdempotentRepository();
    repository.setFileStore(storeFile.toFile());
    repository.setCacheSize(CACHE_SIZE);
    repository.setMaxFileStoreSize(MAX_FILE_STORE_BYTES);
    repository.setDropOldestFileStore(DROP_OLDEST_ENTRIES);
    return repository;
  }

  static Path storeFile(String adapterElementId) {
    var baseDir = Environments
        .getEnvironment()
        .getExtAssetBaseDir()
        .getValueOrReturn(System.getProperty("user.home"));

    return Path.of(baseDir, ".streampipes", "service", "s3-idempotent",
        sanitize(adapterElementId) + ".txt");
  }

  private static String sanitize(String adapterElementId) {
    return adapterElementId.replaceAll("[^A-Za-z0-9._-]", "_");
  }
}
