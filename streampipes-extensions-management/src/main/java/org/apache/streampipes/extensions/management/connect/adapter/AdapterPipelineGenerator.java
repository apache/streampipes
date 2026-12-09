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

package org.apache.streampipes.extensions.management.connect.adapter;

import org.apache.streampipes.connect.shared.AdapterPipelineGeneratorBase;
import org.apache.streampipes.extensions.management.client.StreamPipesClientResolver;
import org.apache.streampipes.extensions.management.connect.adapter.model.pipeline.AdapterPipeline;
import org.apache.streampipes.extensions.management.connect.adapter.preprocessing.elements.SendToBrokerAdapterSink;
import org.apache.streampipes.model.client.user.Permission;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;

public class AdapterPipelineGenerator extends AdapterPipelineGeneratorBase {

  public AdapterPipeline generatePipeline(AdapterDescription adapterDescription) {
    var pipelineElements = makeAdapterPipelineElements(true, adapterDescription);
    var userId = getUserId(adapterDescription);
    var scriptContext = new ScriptContextResolver().resolve(userId, adapterDescription.getTransformationConfig().getLanguage());

    if (hasValidGrounding(adapterDescription)) {
      return new AdapterPipeline(
          pipelineElements,
          adapterDescription.getTransformationConfig(),
          getAdapterSink(adapterDescription),
          scriptContext,
          adapterDescription.getEventSchema());
    } else {
      return new AdapterPipeline(
          pipelineElements,
          adapterDescription.getTransformationConfig(),
          scriptContext,
          adapterDescription.getEventSchema()
      );
    }
  }

  private SendToBrokerAdapterSink getAdapterSink(AdapterDescription adapterDescription) {
    return new SendToBrokerAdapterSink(adapterDescription);
  }

  boolean hasValidGrounding(AdapterDescription adapterDescription) {
    // Only the topic is needed: the internal broker supplies the connection.
    var grounding = adapterDescription.getEventGrounding();
    if (grounding == null || grounding.getTransportProtocol() == null) {
      return false;
    }
    var topic = grounding.getTransportProtocol().getTopicDefinition();
    return topic != null && topic.getActualTopicName() != null && !topic.getActualTopicName().isBlank();
  }

  private String getUserId(AdapterDescription adapterDescription) {
    var client = new StreamPipesClientResolver().makeStreamPipesClientInstance();
    if (!adapterDescription.getTransformationConfig().isScriptActive()) {
      return null;
    }

    if (adapterDescription.getCorrespondingDataStreamElementId() == null
        || adapterDescription.getCorrespondingDataStreamElementId().isBlank()) {
      return null;
    }

    var permissions = client
        .customRequest()
        .getList(
            String.format("/api/v2/admin/permissions/objects/%s",
                adapterDescription.getCorrespondingDataStreamElementId()),
            Permission.class
        );

    if (permissions.isEmpty()) {
      return null;
    }

    return permissions.get(0).getOwnerSid();
  }
}
