package io.RPGCraft.FableCraft.core;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CustomEnchantmentsTest {
  @Test
  void readsKnownEffectValuesAndIgnoresInvalidValues() {
    CustomEnchantments.EnchantmentDef enchantment = new CustomEnchantments.EnchantmentDef(
      "lifeSteal", "Life Steal", "", 1, Material.ENCHANTED_BOOK, false,
      List.of(), List.of(), Map.of(1, Map.of("healPercent", 0.15, "speedBonus", Double.NaN))
    );

    assertEquals(0.15, CustomEnchantments.effectValue(enchantment, 1, "healPercent"), 1.0E-9);
    assertEquals(0, CustomEnchantments.effectValue(enchantment, 1, "speedBonus"), 1.0E-9);
    assertEquals(0, CustomEnchantments.effectValue(enchantment, 2, "healPercent"), 1.0E-9);
  }

  @Test
  void lifeStealIsBasedOnMaxHealthAndClamped() {
    assertEquals(3.0, CustomEnchantments.lifeStealAmount(20, 0.15), 1.0E-9);
    assertEquals(20, CustomEnchantments.lifeStealAmount(20, 2), 1.0E-9);
    assertEquals(0, CustomEnchantments.lifeStealAmount(-1, 0.5), 1.0E-9);
  }

  @Test
  void soulFireOnlyAddsDamageAtOrBelowTheHealthThreshold() {
    assertEquals(10, CustomEnchantments.soulFireBonus(10, 20, 0.5, 10), 1.0E-9);
    assertEquals(0, CustomEnchantments.soulFireBonus(11, 20, 0.5, 10), 1.0E-9);
    assertEquals(0, CustomEnchantments.soulFireBonus(1, 0, 0.5, 10), 1.0E-9);
  }

  @Test
  void reflectedDamageIsNonNegativeAndPercentageBounded() {
    assertEquals(5, CustomEnchantments.reflectedDamage(10, 0.5), 1.0E-9);
    assertEquals(10, CustomEnchantments.reflectedDamage(10, 2), 1.0E-9);
    assertEquals(0, CustomEnchantments.reflectedDamage(-10, 0.5), 1.0E-9);
  }

  @Test
  void validatesCustomEnchantmentLevelsAgainstTheirDefinition() {
    CustomEnchantments.EnchantmentDef enchantment = new CustomEnchantments.EnchantmentDef(
      "lifeSteal", "Life Steal", "", 3, Material.ENCHANTED_BOOK, false,
      List.of(), List.of(), Map.of()
    );

    assertTrue(CustomEnchantments.isValidCustomEnchantLevel(enchantment, 1));
    assertTrue(CustomEnchantments.isValidCustomEnchantLevel(enchantment, 3));
    assertFalse(CustomEnchantments.isValidCustomEnchantLevel(enchantment, 0));
    assertFalse(CustomEnchantments.isValidCustomEnchantLevel(enchantment, 4));
    assertFalse(CustomEnchantments.isValidCustomEnchantLevel(null, 1));
  }

  @Test
  void readsConfigurablePotionEffectSettingsForAnEnchantmentLevel() {
    CustomEnchantments.EnchantmentDef enchantment = new CustomEnchantments.EnchantmentDef(
      "venom", "Venom", "", 1, Material.ENCHANTED_BOOK, false,
      List.of(), List.of(), Map.of(1, Map.of(
        "potionEffect", "minecraft:poison", "potionDuration", 100,
        "potionAmplifier", 1, "potionChance", 0.35
      ))
    );

    CustomEnchantments.PotionEffectSettings settings = CustomEnchantments.potionEffectSettings(enchantment, 1);

    assertEquals("minecraft:poison", settings.effectType());
    assertEquals(100, settings.durationTicks());
    assertEquals(1, settings.amplifier());
    assertEquals(0.35, settings.chance(), 1.0E-9);
  }

  @Test
  void ignoresMalformedPotionEffectSettings() {
    CustomEnchantments.EnchantmentDef enchantment = new CustomEnchantments.EnchantmentDef(
      "venom", "Venom", "", 1, Material.ENCHANTED_BOOK, false,
      List.of(), List.of(), Map.of(1, Map.of(
        "potionEffect", "poison", "potionDuration", 0, "potionAmplifier", -1, "potionChance", 2.0
      ))
    );

    assertNull(CustomEnchantments.potionEffectSettings(enchantment, 1));
  }
}