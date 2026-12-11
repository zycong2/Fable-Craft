package io.RPGCraft.FableCraft.Utils;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillProgressionCombatXPTest {

  @Test
  void readsCustomMobXPFromTheDocumentedSkillSection() {
    YamlConfiguration config = new YamlConfiguration();
    config.set("combat.xp-gains.combat.custom-mobs.SPIDER", 25.0);

    assertEquals(25.0,
      SkillProgression.getConfiguredCombatXP(config, "custom-mobs", "spider"));
  }

  @Test
  void readsXPFromTheRootLayoutUsedByGeneratedDefaults() {
    YamlConfiguration config = new YamlConfiguration();
    config.set("xp-gains.combat.custom-mobs.Spider", 15.0);

    assertEquals(15.0,
      SkillProgression.getConfiguredCombatXP(config, "custom-mobs", "spider"));
  }

  @Test
  void missingCombatXPDefaultsToZero() {
    assertEquals(0,
      SkillProgression.getConfiguredCombatXP(new YamlConfiguration(), "custom-mobs", "missing"));
  }

  @Test
  void parsesValidNpcXPAndRejectsInvalidOrNegativeValues() {
    assertEquals(12.5, SkillProgression.parseCombatXP("12.5"));
    assertEquals(0, SkillProgression.parseCombatXP("not-a-number"));
    assertEquals(0, SkillProgression.parseCombatXP(-1));
    assertEquals(0, SkillProgression.parseCombatXP(Double.NaN));
  }
}