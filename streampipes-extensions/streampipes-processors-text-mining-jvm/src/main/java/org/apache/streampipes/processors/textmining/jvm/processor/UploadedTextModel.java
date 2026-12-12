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

package org.apache.streampipes.processors.textmining.jvm.processor;

import org.apache.streampipes.commons.exceptions.SpRuntimeException;
import org.apache.streampipes.extensions.api.pe.context.EventProcessorRuntimeContext;
import org.apache.streampipes.extensions.api.pe.param.IDataProcessorParameters;

import opennlp.tools.util.model.BaseModel;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

public final class UploadedTextModel {

  private UploadedTextModel() {
  }

  public static byte[] fetch(IDataProcessorParameters params,
                             EventProcessorRuntimeContext context,
                             String fileProperty) {
    String filename = params.extractor().selectedFilename(fileProperty);
    return context.getStreamPipesClient().fileApi().getFileContent(filename);
  }

  public static <ModelT extends BaseModel> ModelT parse(byte[] modelContent, ModelReader<ModelT> reader) {
    try (InputStream input = new ByteArrayInputStream(modelContent)) {
      return reader.read(input);
    } catch (IOException e) {
      throw new SpRuntimeException("Error when loading the uploaded model.", e);
    }
  }

  @FunctionalInterface
  public interface ModelReader<ModelT extends BaseModel> {
    ModelT read(InputStream input) throws IOException;
  }
}
