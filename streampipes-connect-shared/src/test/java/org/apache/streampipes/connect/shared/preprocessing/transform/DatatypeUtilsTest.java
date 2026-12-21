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

package org.apache.streampipes.connect.shared.preprocessing.transform;

import org.apache.streampipes.connect.shared.DatatypeUtils;
import org.apache.streampipes.vocabulary.XSD;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

public class DatatypeUtilsTest {

  private static final String TEST_ADAPTER_NAME = "test-adapter";

  /**
   * The following tests ensure that timestamps represented as strings are correctly parsed.
   * Often they are first parsed into floating point number before transformed back to long.
   * The data type for those values should be Double and not Float, because the transformation to Float might change
   * the value
   */
  @Test
  public void convertValue_StringToStringValue() {
    var inputValue = "testString";
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, inputValue, XSD.STRING.toString());

    assertEquals(inputValue, actualValue);
  }

  @Test
  public void convertValue_NullToStringValue() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, null, XSD.STRING.toString());

    assertNull(actualValue);
  }

  @Test
  public void convertValue_NullToNumericValue() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, null, XSD.DOUBLE.toString());

    assertNull(actualValue);
  }

  @Test
  public void convertValue_StringToDoubleValue() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, "1667904471000", XSD.DOUBLE.toString());

    assertEquals(1.667904471E12, actualValue);
  }

  @Test
  public void convertValue_IntegerToDoubleValue() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, 123, XSD.DOUBLE.toString());

    assertEquals(123.0d, actualValue);
  }

  @Test
  public void convertValue_StringToFloatValue() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, "123.45", XSD.FLOAT.toString());

    assertEquals(123.45f, actualValue);
  }

  @Test
  public void convertValue_StringToInteger() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, "1623871500", XSD.INTEGER.toString());

    assertEquals(1623871500, actualValue);
  }

  @Test
  public void convertValue_StringToIntegerValue() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, "123", XSD.INTEGER.toString());

    assertEquals(123, actualValue);
  }

  @Test
  public void convertValue_StringToLongValue() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, "1623871500000", XSD.LONG.toString());

    assertEquals(1623871500000L, actualValue);
  }

  @Test
  public void convertValue_StringToBooleanTrueValue() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, "true", XSD.BOOLEAN.toString());

    assertEquals(true, actualValue);
  }

  @Test
  public void convertValue_BooleanToBooleanValue() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, true, XSD.BOOLEAN.toString());

    assertEquals(true, actualValue);
  }

  @Test
  public void convertValue_StringToBooleanFalseValue() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, "false", XSD.BOOLEAN.toString());

    assertEquals(false, actualValue);
  }

  @Test
  public void convertValue_FloatToIntegerValue_Rounding() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, 123.45f, XSD.INTEGER.toString());

    assertEquals(123, actualValue);
  }

  @Test
  public void convertValue_DoubleToLongValue_Rounding1() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, 1234567890.12345, XSD.LONG.toString());

    assertEquals(1234567890L, actualValue);
  }

  @Test
  public void convertValue_DoubleToLongValue() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, 1.667904471E12, XSD.LONG.toString());

    assertEquals(1667904471000L, actualValue);
  }

  @Test
  public void convertValue_DoubleToLongValue_Rounding() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, 1234567890.12345, XSD.LONG.toString());

    assertEquals(1234567890L, actualValue);
  }

  @Test
  public void convertValue_UnsupportedDatatypeReturnsOriginalValue() {
    var inputValue = new Object();
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, inputValue, "unsupported");

    assertSame(inputValue, actualValue);
  }


  String booleanInputValue = "true";

  @Test
  public void getTypeClass_NoPrefereFloatingPointBoolean() {
    var result = DatatypeUtils.getTypeClass(booleanInputValue, false);
    assertEquals(Boolean.class, result);
  }

  @Test
  public void getTypeClass_WithPrefereFloatingPointBoolean() {
    var result = DatatypeUtils.getTypeClass(booleanInputValue, true);
    assertEquals(Boolean.class, result);
  }

  String integerInputValue = "1";

  @Test
  public void getTypeClass_NoPrefereFloatingPointInteger() {
    var result = DatatypeUtils.getTypeClass(integerInputValue, false);
    assertEquals(Integer.class, result);
  }

  @Test
  public void getTypeClass_WithPrefereFloatingPointInteger() {
    var result = DatatypeUtils.getTypeClass(integerInputValue, true);
    assertEquals(Float.class, result);
  }

  String floatInputValue = "1.0";

  @Test
  public void getTypeClass_NoPrefereFloatingPointFloat() {
    var result = DatatypeUtils.getTypeClass(floatInputValue, false);
    assertEquals(Float.class, result);
  }

  @Test
  public void getTypeClass_WithPrefereFloatingPointFloat() {
    var result = DatatypeUtils.getTypeClass(floatInputValue, true);
    assertEquals(Float.class, result);
  }


  String doubleInputValue = String.format(Locale.US, "%.2f", Double.MAX_VALUE);

  @Test
  public void getTypeClass_NoPrefereFloatingPointDouble() {
    var result = DatatypeUtils.getTypeClass(doubleInputValue, false);
    assertEquals(Double.class, result);
  }

  @Test
  public void getTypeClass_WithPrefereFloatingPointDouble() {
    var result = DatatypeUtils.getTypeClass(doubleInputValue, true);
    assertEquals(Double.class, result);
  }


  String longInputValue = "1667904471000";

  @Test
  public void getTypeClass_NoPrefereFloatingPointLong() {
    var result = DatatypeUtils.getTypeClass(longInputValue, false);
    assertEquals(Long.class, result);
  }

  @Test
  public void getTypeClass_WithPrefereFloatingPointLong() {
    var result = DatatypeUtils.getTypeClass(longInputValue, true);
    assertEquals(Double.class, result);
  }

  String stringInputValue = "one";

  @Test
  public void getTypeClass_NoPrefereFloatingPointString() {
    var result = DatatypeUtils.getTypeClass(stringInputValue, false);

    assertEquals(String.class, result);
  }

  @Test
  public void getTypeClass_WithPrefereFloatingPointString() {
    var result = DatatypeUtils.getTypeClass(stringInputValue, true);

    assertEquals(String.class, result);
  }

  @Test
  public void getTypeClass_Null() {
    var result = DatatypeUtils.getTypeClass(null, false);

    assertEquals(String.class, result);
  }

  // --- Tests for decimal separator support (issue #530) ---

  @Test
  public void getTypeClass_CommaDecimalSeparatorIsNumeric() {
    var result = DatatypeUtils.getTypeClass("3,14", false, ',');
    assertEquals(Float.class, result);
  }

  @Test
  public void getTypeClass_CommaDecimalSeparatorWithPreferFloat() {
    var result = DatatypeUtils.getTypeClass("3,14", true, ',');
    assertEquals(Float.class, result);
  }

  @Test
  public void getTypeClass_CommaSeparatorTreatsDotValueAsString() {
    // Strict behavior: when ',' is the configured decimal separator, a value using '.' is not a
    // valid number in that locale and must stay a string.
    var result = DatatypeUtils.getTypeClass("3.14", false, ',');
    assertEquals(String.class, result);
  }

  @Test
  public void getTypeClass_CommaSeparatorDotGroupingStaysString() {
    // Regression for review of PR #4878: "100.000" must not be parsed as float when ',' is selected.
    var result = DatatypeUtils.getTypeClass("100.000", false, ',');
    assertEquals(String.class, result);
  }

  @Test
  public void getTypeClass_CommaSeparatorPlainIntegerStillNumeric() {
    // An integer without any separator is still a valid number regardless of the configured separator.
    var result = DatatypeUtils.getTypeClass("42", false, ',');
    assertEquals(Integer.class, result);
  }

  @Test
  public void getTypeClass_CommaSeparatorMultipleCommasStaysString() {
    // Ambiguous grouping usage (e.g. thousands separator) must not be normalized.
    var result = DatatypeUtils.getTypeClass("1,000,000", false, ',');
    assertEquals(String.class, result);
  }

  @Test
  public void getTypeClass_DefaultSeparatorUnaffectedByCommaValue() {
    var result = DatatypeUtils.getTypeClass("3,14", false);
    assertEquals(String.class, result);
  }

  @Test
  public void getXsdDatatype_CommaDecimalSeparatorReturnsFloat() {
    var result = DatatypeUtils.getXsdDatatype("2,5", false, ',');
    assertEquals(XSD.FLOAT.toString(), result);
  }

  @Test
  public void convertValue_CommaSeparatorStringToFloat() {
    var actualValue = DatatypeUtils.convertValue(
        TEST_ADAPTER_NAME, "123,45", XSD.FLOAT.toString(), ',', new java.util.concurrent.atomic.AtomicBoolean(false));
    assertEquals(123.45f, actualValue);
  }

  @Test
  public void convertValue_CommaSeparatorStringToDouble() {
    var actualValue = DatatypeUtils.convertValue(
        TEST_ADAPTER_NAME, "123,45", XSD.DOUBLE.toString(), ',', new java.util.concurrent.atomic.AtomicBoolean(false));
    assertEquals(123.45d, actualValue);
  }

  @Test
  public void convertValue_DefaultSeparatorDotStillWorks() {
    var actualValue = DatatypeUtils.convertValue(TEST_ADAPTER_NAME, "123.45", XSD.FLOAT.toString());
    assertEquals(123.45f, actualValue);
  }

  @Test
  public void convertValue_CommaSeparatorKeepsDotValueAsString() {
    // With ',' selected, "100.000" is not numeric and the raw value is returned unchanged.
    var actualValue = DatatypeUtils.convertValue(
        TEST_ADAPTER_NAME, "100.000", XSD.STRING.toString(), ',', new java.util.concurrent.atomic.AtomicBoolean(false));
    assertEquals("100.000", actualValue);
  }

  @Test
  public void getTypeClass_OtherNumberNotationsStayString() {
    for (var value : new String[] {"12F", "12d", "1e5", "+6", "6.", " 6", "NaN", "Infinity"}) {
      assertSame(String.class, DatatypeUtils.getTypeClass(value, false), value);
      assertSame(String.class, DatatypeUtils.getTypeClass(value, true), value);
    }
  }
}
