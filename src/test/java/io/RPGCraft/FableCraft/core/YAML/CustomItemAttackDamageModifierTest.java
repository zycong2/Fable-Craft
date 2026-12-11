package io.RPGCraft.FableCraft.core.YAML;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CustomItemAttackDamageModifierTest {

  @Test
  void removesOnlyAttackDamageModifiers() {
    List<String> modifiers = List.of("minecraft:attack_damage", "minecraft:movement_speed");

    List<String> remaining = yamlManager.withoutAttackDamageModifiers(modifiers, key -> key);

    assertEquals(List.of("minecraft:movement_speed"), remaining);
  }
}