package io.RPGCraft.FableCraft.commands;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SpellEditorTest {

  @Test
  void parsesValuesUsingSpellManagerExpectedTypes() {
    assertEquals(Double.valueOf(8.0), SpellEditor.parseEffectValue("amount", "8", null, "damage"));
    assertEquals(Integer.valueOf(20), SpellEditor.parseEffectValue("amount", "20", null, "particle"));
    assertEquals(Integer.valueOf(100), SpellEditor.parseEffectValue("duration", "100", null, "potion"));
    assertEquals(Boolean.TRUE, SpellEditor.parseEffectValue("ambient", "true", null, "potion"));
  }

  @Test
  void rejectsInvalidTypedValues() {
    assertThrows(IllegalArgumentException.class,
      () -> SpellEditor.parseEffectValue("amount", "many", null, "damage"));
    assertThrows(IllegalArgumentException.class,
      () -> SpellEditor.parseEffectValue("ambient", "sometimes", null, "potion"));
  }
}