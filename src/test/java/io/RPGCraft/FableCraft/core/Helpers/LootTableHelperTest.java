package io.RPGCraft.FableCraft.core.Helpers;

import io.RPGCraft.FableCraft.RPGCraft;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LootTableHelperTest {

  private final List<YamlConfiguration> previousLootTables = RPGCraft.DBFileConfiguration.get("lootTables");

  @AfterEach
  void restoreLootTables() {
    if (previousLootTables == null) {
      RPGCraft.DBFileConfiguration.remove("lootTables");
    } else {
      RPGCraft.DBFileConfiguration.put("lootTables", previousLootTables);
    }
  }

  @Test
  void missingTableLimitsAndItemsDoNotThrowWhenMobDies() {
    YamlConfiguration config = new YamlConfiguration();
    config.createSection("incomplete");
    RPGCraft.DBFileConfiguration.put("lootTables", new ArrayList<>(List.of(config)));

    assertDoesNotThrow(() -> assertTrue(lootTableHelper.getLootTable("incomplete").isEmpty()));
  }
}