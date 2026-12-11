package io.RPGCraft.FableCraft.core;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AchievementsTest {

  @Test
  void createsTreeRootAsAnEmptyConfigurationSection() {
    YamlConfiguration config = new YamlConfiguration();

    Achievements.createTreeRoot(config, "combat");

    ConfigurationSection root = config.getConfigurationSection("trees.combat.root");
    assertNotNull(root);
    assertTrue(root.getKeys(false).isEmpty());
  }

  @Test
  void calculatesPageCountWithoutOverflowingMenuCapacity() {
    assertEquals(1, Achievements.getPageCount(0, 27));
    assertEquals(1, Achievements.getPageCount(27, 27));
    assertEquals(2, Achievements.getPageCount(28, 27));
  }
}