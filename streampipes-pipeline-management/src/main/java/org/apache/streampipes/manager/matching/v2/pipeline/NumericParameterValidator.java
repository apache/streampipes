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

package org.apache.streampipes.manager.matching.v2.pipeline;

import org.apache.streampipes.model.base.ConsumableStreamPipesEntity;
import org.apache.streampipes.model.base.InvocableStreamPipesEntity;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineElementValidationInfo;
import org.apache.streampipes.model.staticproperty.CollectionStaticProperty;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.model.staticproperty.StaticPropertyAlternative;
import org.apache.streampipes.model.staticproperty.StaticPropertyAlternatives;
import org.apache.streampipes.model.staticproperty.StaticPropertyGroup;
import org.apache.streampipes.storage.api.pipeline.IPipelineElementDescriptionStorage;
import org.apache.streampipes.vocabulary.XSD;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

public final class NumericParameterValidator {

  private final List<PipelineElementValidationInfo> errors;

  NumericParameterValidator(List<PipelineElementValidationInfo> errors) {
    this.errors = errors;
  }

  /**
   * Full pipeline writes can skip editor verification. Prefer the installed element's bounds
   * even when the submitted property omits them.
   */
  public static List<PipelineElementValidationInfo> validatePipeline(Pipeline pipeline,
                                                                     IPipelineElementDescriptionStorage storage) {
    var errors = new ArrayList<PipelineElementValidationInfo>();
    var validator = new NumericParameterValidator(errors);
    pipeline.getSepas().forEach(processor -> validator.validateElement(processor, storage::getDataProcessorById));
    pipeline.getActions().forEach(sink -> validator.validateElement(sink, storage::getDataSinkById));
    return errors;
  }

  private void validateElement(InvocableStreamPipesEntity element,
                               Function<String, ConsumableStreamPipesEntity> lookup) {
    if (element.getStaticProperties() == null || element.getStaticProperties().isEmpty()) {
      return;
    }
    var description = element.getBelongsTo() == null ? null : lookup.apply(element.getBelongsTo());
    validateProperties(element.getStaticProperties(), description == null ? null : description.getStaticProperties());
  }

  private void validateProperties(List<? extends StaticProperty> properties,
                                  List<? extends StaticProperty> declarations) {
    if (properties == null) {
      return;
    }
    for (var property : properties) {
      StaticProperty declaration = null;
      if (declarations != null) {
        declaration = declarations.stream()
            .filter(d -> Objects.equals(d.getInternalName(), property.getInternalName()))
            .findFirst()
            .orElse(null);
      }
      validate(property, declaration);
    }
  }

  void validate(StaticProperty property) {
    validate(property, null);
  }

  private void validate(StaticProperty property, StaticProperty declaration) {
    switch (property) {
      case FreeTextStaticProperty input -> {
        var bounds = declaration instanceof FreeTextStaticProperty field && hasBounds(field) ? field : input;
        if (hasBounds(bounds)) {
          validateValue(bounds, input.getValue());
        }
      }
      case StaticPropertyAlternatives choices -> validateProperties(choices.getAlternatives(),
          declaration instanceof StaticPropertyAlternatives declared ? declared.getAlternatives() : null);
      case StaticPropertyAlternative choice -> {
        if (choice.getSelected() && choice.getStaticProperty() != null) {
          validate(choice.getStaticProperty(),
              declaration instanceof StaticPropertyAlternative declared ? declared.getStaticProperty() : null);
        }
      }
      case StaticPropertyGroup group -> validateProperties(group.getStaticProperties(),
          declaration instanceof StaticPropertyGroup declared ? declared.getStaticProperties() : null);
      case CollectionStaticProperty collection -> {
        var template = declaration instanceof CollectionStaticProperty declared
            ? declared.getStaticPropertyTemplate() : collection.getStaticPropertyTemplate();
        if (collection.getMembers() != null) {
          collection.getMembers().forEach(member -> validate(member, template));
        }
      }
      default -> { }
    }
  }

  private boolean hasBounds(FreeTextStaticProperty property) {
    return property.getMinValue() != null || property.getMaxValue() != null;
  }

  private void validateValue(FreeTextStaticProperty property, String value) {
    if (value == null || value.isEmpty()) {
      if (!property.isOptional()) {
        addError(property, "requires a value");
      }
      return;
    }

    double number;
    var datatype = property.getRequiredDatatype();
    try {
      if (XSD.INTEGER.equals(datatype)) {
        number = Integer.parseInt(value);
      } else if (XSD.LONG.equals(datatype)) {
        number = Long.parseLong(value);
      } else {
        number = Double.parseDouble(value);
      }
    } catch (NumberFormatException e) {
      boolean integer = XSD.INTEGER.equals(datatype) || XSD.LONG.equals(datatype);
      addError(property, integer ? "must be an integer" : "must be a number");
      return;
    }

    if (!Double.isFinite(number)) {
      addError(property, "must be a finite number");
    } else if (property.getMinValue() != null && number < property.getMinValue()) {
      addError(property, "must be at least " + property.getMinValue());
    } else if (property.getMaxValue() != null && number > property.getMaxValue()) {
      addError(property, "must be at most " + property.getMaxValue());
    }
  }

  private void addError(FreeTextStaticProperty property, String message) {
    errors.add(PipelineElementValidationInfo.error(
        "Configuration \"" + property.getInternalName() + "\" " + message + "."));
  }
}
