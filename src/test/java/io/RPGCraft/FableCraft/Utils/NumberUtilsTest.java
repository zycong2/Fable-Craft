package io.RPGCraft.FableCraft.Utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NumberUtilsTest {

  @Test
  void formatsDecimalValuesToOnePlace() {
    assertEquals("12.3", NumberUtils.formatDecimal(12.345));
    assertEquals("-2.4", NumberUtils.formatDecimal(-2.35));
  }

  @Test
  void formatsDecimalNumbersWithinDisplayText() {
    assertEquals("&aXP: 12.3, Level 4", NumberUtils.formatNumbersInText("&aXP: 12.345, Level 4"));
  }

  @Test
  void formatsNumericPlaceholdersWithoutChangingIntegers() {
    assertEquals("12.3", NumberUtils.formatForDisplay("12.345"));
    assertEquals("12", NumberUtils.formatForDisplay(12));
    assertEquals("12.3", NumberUtils.formatForDisplay(12.345));
  }
}