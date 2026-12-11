package io.RPGCraft.FableCraft.core.YAML;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class CustomItemRecipeLookupTest {

  @Test
  void resolvesCustomIngredientsByItemIdAndYamlKeyCaseInsensitively() {
    YamlConfiguration items = new YamlConfiguration();
    items.set("arcaneCore.ItemID", "arcane_core");
    List<YamlConfiguration> itemFiles = List.of(items);

    yamlManager.RecipeIngredientDefinition byId =
      yamlManager.resolveRecipeIngredient("ARCANE_CORE", itemFiles);
    yamlManager.RecipeIngredientDefinition byKey =
      yamlManager.resolveRecipeIngredient("ARcaneCore", itemFiles);

    assertNotNull(byId);
    assertEquals("arcaneCore", byId.customItem().name());
    assertNull(byId.material());
    assertNotNull(byKey);
    assertEquals("arcaneCore", byKey.customItem().name());
  }

  @Test
  void rejectsUnknownIngredients() {
    assertNull(yamlManager.resolveRecipeIngredient("not_an_item", List.of()));
  }
}