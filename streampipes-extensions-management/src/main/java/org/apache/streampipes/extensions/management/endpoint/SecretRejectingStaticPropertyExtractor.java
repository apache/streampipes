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

package org.apache.streampipes.extensions.management.endpoint;

import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.sdk.extractor.StaticPropertyExtractor;

import java.util.ArrayList;
import java.util.List;

/**
 * Static property extractor for endpoint resolution that refuses access to secret values.
 */
public class SecretRejectingStaticPropertyExtractor extends StaticPropertyExtractor {

  public SecretRejectingStaticPropertyExtractor(List<StaticProperty> staticProperties,
                                                List<SpDataStream> inputStreams,
                                                String appId) {
    super(makeInvocation(staticProperties, inputStreams, appId));
  }

  @Override
  public String secretValue(String internalName) {
    throw new SecretAccessNotAllowedException(internalName);
  }

  private static DataSinkInvocation makeInvocation(List<StaticProperty> staticProperties,
                                                   List<SpDataStream> inputStreams,
                                                   String appId) {
    var invocation = new DataSinkInvocation();
    invocation.setStaticProperties(staticProperties != null ? staticProperties : new ArrayList<>());
    invocation.setInputStreams(inputStreams != null ? inputStreams : new ArrayList<>());
    invocation.setAppId(appId);
    return invocation;
  }

  public static class SecretAccessNotAllowedException extends RuntimeException {

    public SecretAccessNotAllowedException(String internalName) {
      super("Endpoint resolvers must not read secret values (requested: " + internalName + ")");
    }
  }
}
