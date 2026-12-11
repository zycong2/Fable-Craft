package io.RPGCraft.FableCraft.listeners.ItemEditor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnchantmentEditorTest {
  @Test
  void parsesAndBoundsBuiltInEffectValues() {
    assertEquals(0.05, EnchantmentEditor.parseBuiltInEffectValue("HEALPERCENT", "0.05"), 1.0E-9);
    assertEquals(0.2, EnchantmentEditor.parseBuiltInEffectValue("speedBonus", "0.2"), 1.0E-9);
    assertEquals(10, EnchantmentEditor.parseBuiltInEffectValue("bonusDamage", "10"), 1.0E-9);
  }

  @Test
  void rejectsUnknownNonNumericAndOutOfRangeEffectValues() {
    assertThrows(IllegalArgumentException.class,
      () -> EnchantmentEditor.parseBuiltInEffectValue("unsupported", "1"));
    assertThrows(IllegalArgumentException.class,
      () -> EnchantmentEditor.parseBuiltInEffectValue("chance", "sometimes"));
    assertThrows(IllegalArgumentException.class,
      () -> EnchantmentEditor.parseBuiltInEffectValue("chance", "1.1"));
    assertThrows(IllegalArgumentException.class,
      () -> EnchantmentEditor.parseBuiltInEffectValue("speedBonus", "NaN"));
    assertThrows(IllegalArgumentException.class,
      () -> EnchantmentEditor.parseBuiltInEffectValue("chance", null));
  }

  @Test
  void parsesConfigurablePotionEffectSettings() {
    EnchantmentEditor.PotionEffectSettings settings = EnchantmentEditor.parsePotionEffectSettings(
      "POISON", "100", "1", "0.25");

    assertEquals("minecraft:poison", settings.effectType());
    assertEquals(100, settings.durationTicks());
    assertEquals(1, settings.amplifier());
    assertEquals(0.25, settings.chance(), 1.0E-9);
  }

  @Test
  void rejectsInvalidPotionEffectSettings() {
    assertThrows(IllegalArgumentException.class,
      () -> EnchantmentEditor.parsePotionEffectSettings("not an effect", "100", "0", "1"));
    assertThrows(IllegalArgumentException.class,
      () -> EnchantmentEditor.parsePotionEffectSettings("poison", "0", "0", "1"));
    assertThrows(IllegalArgumentException.class,
      () -> EnchantmentEditor.parsePotionEffectSettings("poison", "100", "256", "1"));
    assertThrows(IllegalArgumentException.class,
      () -> EnchantmentEditor.parsePotionEffectSettings("poison", "100", "0", "1.1"));
    assertThrows(IllegalArgumentException.class,
      () -> EnchantmentEditor.parsePotionEffectSettings("poison", "100", "0", "NaN"));
  }
}