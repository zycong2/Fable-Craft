package io.RPGCraft.FableCraft.core.Helpers;

import io.RPGCraft.FableCraft.RPGCraft;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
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

  @Test
  void xpEntryProducesConfiguredPlayerLevelXpWithoutAnItem() {
    YamlConfiguration config = new YamlConfiguration();
    config.set("xpOnly.minItems", 1);
    config.set("xpOnly.maxItems", 1);
    config.set("xpOnly.items", List.of("xp:25:25:1"));
    RPGCraft.DBFileConfiguration.put("lootTables", new ArrayList<>(List.of(config)));

    lootTableHelper.LootTableDrops drops = lootTableHelper.getLootTableDrops("xpOnly");

    assertEquals(25, drops.xp());
    assertTrue(drops.items().isEmpty());
  }

  @Test
  void lootEntriesKeepTheirConfiguredAmountRange() {
    List<lootTableHelper.RolledLootEntry> rolls = lootTableHelper.rollLootEntries(
      List.of(new lootTableHelper.LootEntry("DIAMOND", 3, 3, 1, null)), 1, 1);

    assertEquals(1, rolls.size());
    assertEquals(3, rolls.getFirst().amount());
  }
}