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

package org.apache.streampipes.export;

import org.apache.streampipes.model.staticproperty.AnyStaticProperty;
import org.apache.streampipes.model.staticproperty.CodeInputStaticProperty;
import org.apache.streampipes.model.staticproperty.CollectionStaticProperty;
import org.apache.streampipes.model.staticproperty.ColorPickerStaticProperty;
import org.apache.streampipes.model.staticproperty.FileStaticProperty;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.MappingPropertyNary;
import org.apache.streampipes.model.staticproperty.MappingPropertyUnary;
import org.apache.streampipes.model.staticproperty.MatchingStaticProperty;
import org.apache.streampipes.model.staticproperty.OneOfStaticProperty;
import org.apache.streampipes.model.staticproperty.Option;
import org.apache.streampipes.model.staticproperty.RuntimeResolvableGroupStaticProperty;
import org.apache.streampipes.model.staticproperty.RuntimeResolvableTreeInputStaticProperty;
import org.apache.streampipes.model.staticproperty.SecretStaticProperty;
import org.apache.streampipes.model.staticproperty.SlideToggleStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.model.staticproperty.StaticPropertyAlternative;
import org.apache.streampipes.model.staticproperty.StaticPropertyAlternatives;
import org.apache.streampipes.model.staticproperty.StaticPropertyGroup;
import org.apache.streampipes.model.staticproperty.StaticPropertyVisitor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Extracts adapter configuration values generically from {@link StaticProperty} definitions
 * without coupling core to any specific extension or configuration key.
 * Values from {@link SecretStaticProperty} entries are always redacted.
 */
public final class AdapterConfigExtractor {

  static final String REDACTED_VALUE = "[REDACTED]";

  private AdapterConfigExtractor() {
  }

  public static Map<String, Object> extract(List<StaticProperty> properties) {
    Map<String, Object> values = new LinkedHashMap<>();
    if (properties == null) {
      return values;
    }
    for (var property : properties) {
      if (property == null) {
        continue;
      }
      var key = resolveKey(property);
      var value = extractValue(property);
      if (key != null && value != null) {
        values.put(key, value);
      }
    }
    return values;
  }

  private static Object extractValue(StaticProperty property) {
    var visitor = new ValueExtractingVisitor();
    property.accept(visitor);
    return visitor.value;
  }

  private static String resolveKey(StaticProperty property) {
    if (property.getInternalName() != null && !property.getInternalName().isBlank()) {
      return property.getInternalName();
    }
    if (property.getLabel() != null && !property.getLabel().isBlank()) {
      return property.getLabel();
    }
    return null;
  }

  private static String resolveOptionValue(Option option) {
    if (option.getInternalName() != null && !option.getInternalName().isBlank()) {
      return option.getInternalName();
    }
    return option.getName();
  }

  private static final class ValueExtractingVisitor implements StaticPropertyVisitor {

    private Object value;

    @Override
    public void visit(AnyStaticProperty property) {
      if (property.getOptions() == null) {
        return;
      }
      this.value = property.getOptions().stream()
          .filter(Objects::nonNull)
          .filter(Option::isSelected)
          .map(AdapterConfigExtractor::resolveOptionValue)
          .filter(Objects::nonNull)
          .toList();
    }

    @Override
    public void visit(CodeInputStaticProperty property) {
      this.value = property.getValue();
    }

    @Override
    public void visit(CollectionStaticProperty property) {
      if (property.getMembers() == null || property.getMembers().isEmpty()) {
        return;
      }
      var extractedMembers = new ArrayList<>();
      for (var member : property.getMembers()) {
        if (member == null) {
          continue;
        }
        var extracted = extractValue(member);
        if (extracted != null) {
          extractedMembers.add(extracted);
        }
      }
      this.value = extractedMembers;
    }

    @Override
    public void visit(ColorPickerStaticProperty property) {
      this.value = property.getSelectedColor();
    }

    @Override
    public void visit(FileStaticProperty property) {
      this.value = property.getLocationPath();
    }

    @Override
    public void visit(FreeTextStaticProperty property) {
      this.value = property.getValue();
    }

    @Override
    public void visit(MappingPropertyNary property) {
      this.value = property.getSelectedProperties();
    }

    @Override
    public void visit(MappingPropertyUnary property) {
      this.value = property.getSelectedProperty();
    }

    @Override
    public void visit(MatchingStaticProperty property) {
      if (property.getMatchLeft() == null && property.getMatchRight() == null) {
        return;
      }
      Map<String, Object> match = new LinkedHashMap<>();
      if (property.getMatchLeft() != null) {
        match.put("matchLeft", property.getMatchLeft().toString());
      }
      if (property.getMatchRight() != null) {
        match.put("matchRight", property.getMatchRight().toString());
      }
      this.value = match;
    }

    @Override
    public void visit(OneOfStaticProperty property) {
      if (property.getOptions() == null) {
        return;
      }
      this.value = property.getOptions().stream()
          .filter(Objects::nonNull)
          .filter(Option::isSelected)
          .map(AdapterConfigExtractor::resolveOptionValue)
          .filter(Objects::nonNull)
          .findFirst()
          .orElse(null);
    }

    @Override
    public void visit(SecretStaticProperty property) {
      if (property.getValue() != null && !property.getValue().isEmpty()) {
        this.value = REDACTED_VALUE;
      }
    }

    @Override
    public void visit(StaticPropertyAlternative property) {
      if (!Boolean.TRUE.equals(property.getSelected())) {
        return;
      }
      if (property.getStaticProperty() != null) {
        var nestedKey = resolveKey(property.getStaticProperty());
        var nestedValue = extractValue(property.getStaticProperty());
        if (nestedKey != null && nestedValue != null) {
          Map<String, Object> nested = new LinkedHashMap<>();
          nested.put(nestedKey, nestedValue);
          this.value = nested;
          return;
        }
      }
      this.value = Boolean.TRUE;
    }

    @Override
    public void visit(StaticPropertyAlternatives property) {
      if (property.getAlternatives() == null) {
        return;
      }
      Map<String, Object> selectedAlternatives = new LinkedHashMap<>();
      for (var alternative : property.getAlternatives()) {
        if (alternative == null || !Boolean.TRUE.equals(alternative.getSelected())) {
          continue;
        }
        var altKey = resolveKey(alternative);
        var altValue = extractValue(alternative);
        if (altKey != null && altValue != null) {
          selectedAlternatives.put(altKey, altValue);
        }
      }
      if (!selectedAlternatives.isEmpty()) {
        this.value = selectedAlternatives;
      }
    }

    @Override
    public void visit(StaticPropertyGroup property) {
      var nested = extract(property.getStaticProperties());
      if (!nested.isEmpty()) {
        this.value = nested;
      }
    }

    @Override
    public void visit(SlideToggleStaticProperty property) {
      this.value = property.isSelected();
    }

    @Override
    public void visit(RuntimeResolvableTreeInputStaticProperty property) {
      if (property.getSelectedNodesInternalNames() != null) {
        this.value = property.getSelectedNodesInternalNames();
      }
    }

    @Override
    public void visit(RuntimeResolvableGroupStaticProperty property) {
      visit((StaticPropertyGroup) property);
    }
  }
}
