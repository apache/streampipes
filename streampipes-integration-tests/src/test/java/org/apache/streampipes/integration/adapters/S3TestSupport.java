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
package org.apache.streampipes.integration.adapters;

import org.apache.streampipes.extensions.api.connect.StreamPipesAdapter;
import org.apache.streampipes.extensions.api.connect.context.IAdapterRuntimeContext;
import org.apache.streampipes.extensions.api.monitoring.IExtensionsLogger;
import org.apache.streampipes.extensions.connectors.s3.adapter.S3Adapter;
import org.apache.streampipes.extensions.management.connect.adapter.parser.JsonParsers;
import org.apache.streampipes.integration.containers.LocalStackS3Container;
import org.apache.streampipes.integration.containers.LocalStackS3DevContainer;
import org.apache.streampipes.manager.template.AdapterTemplateHandler;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.monitoring.SpLogMessage;
import org.apache.streampipes.model.staticproperty.SecretStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.model.staticproperty.StaticPropertyAlternative;
import org.apache.streampipes.model.staticproperty.StaticPropertyAlternatives;
import org.apache.streampipes.model.staticproperty.StaticPropertyGroup;
import org.apache.streampipes.model.template.PipelineElementTemplate;
import org.apache.streampipes.serializers.json.JacksonSerializer;


import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;


/**
 * Shared setup for the S3 adapter integration tests ({@link S3AdapterTester} and
 * {@link S3AdapterBehaviourIntegrationTest}).
 */
final class S3TestSupport {

  // ---------------------------------------------------------------------------------------------
  // Adapter-specific names. Keep these in sync with the S3 adapter in streampipes-connectors-s3.
  // configure() fails fast if a key or alternative name does not exist in the adapter config.
  // ---------------------------------------------------------------------------------------------
  static final String ENDPOINT_KEY = "endpoint-url";
  static final String REGION_KEY = "region";
  static final String ACCESS_KEY_ID_KEY = "access-key";
  static final String SECRET_ACCESS_KEY_KEY = "secret-key";
  static final String BUCKET_KEY = "bucket";
  static final String PREFIX_KEY = "object-pattern";
  static final String POLL_INTERVAL_KEY = "poll-interval-ms";

  static final String POST_PROCESSING_KEY = "after-read";
  static final String KEEP_PERSISTENT = "keep-persistent";
  static final String KEEP_IN_MEMORY = "keep-in-memory";
  static final String DELETE = "delete";
  static final String MOVE = "move";
  static final String ARCHIVE_BUCKET_KEY = "archive-bucket";

  static StreamPipesAdapter newAdapter() {
    return new S3Adapter();
  }
  // ---------------------------------------------------------------------------------------------

  /** validate() in AdapterTesterBase only waits ~5 s, so the adapter has to poll often. */
  static final long POLL_INTERVAL_MS = 500;

  private static final String FORMAT_KEY = "format";
  private static final String ENCRYPTED_FLAG = "encrypted";
  private static final ObjectMapper MAPPER = JacksonSerializer.getObjectMapper();

  private S3TestSupport() {
  }

  static LocalStackS3Container newContainer() {
    return Objects.equals(System.getenv("TEST_MODE"), "dev")
        ? new LocalStackS3DevContainer()
        : new LocalStackS3Container();
  }

  static S3Client newS3Client(LocalStackS3Container s3) {
    return S3Client.builder()
        .endpointOverride(s3.getS3Endpoint())
        .region(Region.of(s3.getS3Region()))
        .credentialsProvider(StaticCredentialsProvider.create(
            AwsBasicCredentials.create(s3.getS3AccessKey(), s3.getS3SecretKey())))
        .forcePathStyle(true)
        .build();
  }

  static IAdapterRuntimeContext newRuntimeContext() {
  IAdapterRuntimeContext context = mock(IAdapterRuntimeContext.class);
  when(context.getLogger()).thenReturn(new IExtensionsLogger() {
    @Override
    public void log(SpLogMessage logMessage) {
      System.out.println("[S3 adapter] LOG " + logMessage);
    }

    @Override
    public void error(Exception e) {
      System.out.println("[S3 adapter] ERROR");
      e.printStackTrace(System.out);
    }

    @Override
    public void error(String details, Exception e) {
      System.out.println("[S3 adapter] ERROR " + details);
      e.printStackTrace(System.out);
    }

    @Override
    public void info(String title, String details) {
      System.out.println("[S3 adapter] INFO " + title + ": " + details);
    }

    @Override
    public void warn(String title, String details) {
      System.out.println("[S3 adapter] WARN " + title + ": " + details);
    }
  });
  return context;
}

  /**
   * Applies the S3 settings to the adapter description: connection, bucket, prefix, a short poll
   * interval, the post-processing alternative, the plain-text secret and the JSON format.
   *
   * @param description           description from {@code IAdapterConfiguration#getAdapterDescription()}
   * @param postProcessing        one of KEEP_PERSISTENT, KEEP_IN_MEMORY, DELETE or MOVE
   * @param postProcessingOptions nested settings of the selected alternative, e.g. ARCHIVE_BUCKET_KEY
   * @return the same, now configured, description
   */
  static AdapterDescription configure(AdapterDescription description,
                                      LocalStackS3Container s3,
                                      String bucket,
                                      String prefix,
                                      String postProcessing,
                                      Map<String, Object> postProcessingOptions) {
    String secret = s3.getS3SecretKey();

    Map<String, Object> postProcessingConfig = new HashMap<>(postProcessingOptions);
    postProcessingConfig.put(POST_PROCESSING_KEY, postProcessing);

    List<Map<String, Object>> configs = new ArrayList<>();
    configs.add(Map.of(ENDPOINT_KEY, s3.getS3Endpoint().toString()));
    configs.add(Map.of(REGION_KEY, s3.getS3Region()));
    configs.add(Map.of(ACCESS_KEY_ID_KEY, s3.getS3AccessKey()));
    // "encrypted": true stops the template handler from encrypting the value
    configs.add(Map.of(SECRET_ACCESS_KEY_KEY, secret, ENCRYPTED_FLAG, true));
    configs.add(Map.of(BUCKET_KEY, bucket));
    configs.add(Map.of(PREFIX_KEY, prefix + "*"));
    configs.add(Map.of(POLL_INTERVAL_KEY, POLL_INTERVAL_MS));
    configs.add(postProcessingConfig);

    verifyConfigKeysExist(description, configs);

    var template = new PipelineElementTemplate("name", "description", configs);
    new AdapterTemplateHandler(template, description, true).applyTemplateOnPipelineElement();

    usePlainSecret(description, SECRET_ACCESS_KEY_KEY, secret);
    selectJsonFormat(description);
    return description;
  }

  static String uniqueBucketName(String purpose) {
    return ("sp-it-" + purpose + "-" + UUID.randomUUID().toString().substring(0, 8))
        .toLowerCase(Locale.ROOT);
  }

  static String eventKey(String prefix, int index) {
    return String.format("%sevent-%03d.json", prefix, index);
  }

  static void putJson(S3Client client, String bucket, String key, Map<String, Object> event) {
    try {
      client.putObject(
          PutObjectRequest.builder().bucket(bucket).key(key).contentType("application/json").build(),
          RequestBody.fromBytes(MAPPER.writeValueAsBytes(event)));
    } catch (JsonProcessingException e) {
      throw new IllegalStateException(e);
    }
  }

  static boolean objectExists(S3Client client, String bucket, String key) {
    try {
      client.headObject(b -> b.bucket(bucket).key(key));
      return true;
    } catch (S3Exception e) {
      if (e.statusCode() == 404) {
        return false;
      }
      throw e;
    }
  }

  static List<String> listKeys(S3Client client, String bucket) {
    return client.listObjectsV2Paginator(b -> b.bucket(bucket))
        .contents()
        .stream()
        .map(S3Object::key)
        .toList();
  }

  /** Deletes all objects and the bucket itself. Needed in TEST_MODE=dev, where LocalStack keeps running. */
  static void deleteBucket(S3Client client, String bucket) {
    try {
      listKeys(client, bucket).forEach(key -> client.deleteObject(b -> b.bucket(bucket).key(key)));
      client.deleteBucket(b -> b.bucket(bucket));
    } catch (NoSuchBucketException e) {
      // already gone
    }
  }

  static void awaitUntil(BooleanSupplier condition, Duration timeout, String failureMessage)
      throws InterruptedException {
    long deadline = System.nanoTime() + timeout.toNanos();
    while (System.nanoTime() < deadline) {
      if (condition.getAsBoolean()) {
        return;
      }
      Thread.sleep(100);
    }
    if (!condition.getAsBoolean()) {
      fail(failureMessage + " (waited " + timeout.toSeconds() + " s)");
    }
  }

  /**
   * The template handler ignores keys that match no static property, which would leave the adapter
   * silently misconfigured. Fail early instead, naming the key that has to be fixed above.
   */
  private static void verifyConfigKeysExist(AdapterDescription description, List<Map<String, Object>> configs) {
    for (Map<String, Object> config : configs) {
      for (Map.Entry<String, Object> entry : config.entrySet()) {
        if (ENCRYPTED_FLAG.equals(entry.getKey())) {
          continue;
        }
        var property = findProperty(description.getConfig(), entry.getKey())
            .orElseThrow(() -> new IllegalStateException(
                "The S3 adapter has no config property '" + entry.getKey()
                    + "'. Update the constants in S3TestSupport."));
        if (property instanceof StaticPropertyAlternatives alternatives) {
          String selected = String.valueOf(entry.getValue());
          boolean known = alternatives.getAlternatives().stream()
              .anyMatch(a -> a.getInternalName().equalsIgnoreCase(selected));
          if (!known) {
            throw new IllegalStateException(
                "'" + entry.getKey() + "' has no alternative '" + selected
                    + "'. Update the constants in S3TestSupport.");
          }
        }
      }
    }
  }

  /** Stores the secret as plain text, because secretValue() returns the stored value unchanged. */
  private static void usePlainSecret(AdapterDescription description, String internalName, String plainValue) {
    var property = findProperty(description.getConfig(), internalName)
        .filter(SecretStaticProperty.class::isInstance)
        .map(SecretStaticProperty.class::cast)
        .orElseThrow(() -> new IllegalStateException(
            "'" + internalName + "' is not a secret property of the S3 adapter."));
    property.setValue(plainValue);
    property.setEncrypted(false);
  }

  /** Selects the JSON parser, if the adapter offers a format selection. */
  private static void selectJsonFormat(AdapterDescription description) {
    String jsonParserName = new JsonParsers().declareDescription().getName();
    findProperty(description.getConfig(), FORMAT_KEY)
        .filter(StaticPropertyAlternatives.class::isInstance)
        .map(StaticPropertyAlternatives.class::cast)
        .ifPresent(format -> {
          boolean found = false;
          for (StaticPropertyAlternative alternative : format.getAlternatives()) {
            boolean isJson = alternative.getInternalName().equals(jsonParserName);
            alternative.setSelected(isJson);
            found |= isJson;
          }
          if (!found) {
            throw new IllegalStateException("The S3 adapter does not offer the JSON parser.");
          }
        });
  }

  private static Optional<StaticProperty> findProperty(List<StaticProperty> properties, String internalName) {
    for (StaticProperty property : properties) {
      if (property.getInternalName().equalsIgnoreCase(internalName)) {
        return Optional.of(property);
      }
      Optional<StaticProperty> nested = Optional.empty();
      if (property instanceof StaticPropertyGroup group) {
        nested = findProperty(group.getStaticProperties(), internalName);
      } else if (property instanceof StaticPropertyAlternatives alternatives) {
        List<StaticProperty> children = alternatives.getAlternatives().stream()
            .map(StaticPropertyAlternative::getStaticProperty)
            .filter(Objects::nonNull)
            .toList();
        nested = findProperty(children, internalName);
      }
      if (nested.isPresent()) {
        return nested;
      }
    }
    return Optional.empty();
  }
}
