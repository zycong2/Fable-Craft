package io.RPGCraft.FableCraft.core;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MainGUIItemGroupingTest {

  @Test
  void groupsItemsByTagAndPlacesUntaggedItemsLast() {
    YamlConfiguration yaml = new YamlConfiguration();
    yaml.set("sword.group", "Weapons");
    yaml.set("axe.group", "weapons");
    yaml.set("potion.group", "consumables");
    yaml.set("armor.group", "armor");
    yaml.set("blankGroup.group", " ");

    assertEquals(List.of("armor", "potion", "axe", "sword", "blankGroup", "untagged"),
      MainGUI.sortItemNamesByGroup(yaml,
        List.of("sword", "untagged", "potion", "blankGroup", "axe", "armor")));
  }
}