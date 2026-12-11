package io.RPGCraft.FableCraft.core;

import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CustomItemRecipeUnlocksTest {

  @AfterEach
  void clearRecipeIndex() {
    CustomItemRecipeUnlocks.clear();
  }

  @Test
  void indexesRecipesByCustomItemIdCaseInsensitively() {
    NamespacedKey recipeKey = NamespacedKey.minecraft("arcane_blade");

    CustomItemRecipeUnlocks.registerIngredient("Arcane_Core", recipeKey);

    assertEquals(java.util.Set.of(recipeKey), CustomItemRecipeUnlocks.recipesFor("ARCANE_CORE"));
    assertTrue(CustomItemRecipeUnlocks.recipesFor("different_item").isEmpty());
  }

  @Test
  void ignoresMissingCustomItemIds() {
    CustomItemRecipeUnlocks.registerIngredient(null, NamespacedKey.minecraft("arcane_blade"));

    assertTrue(CustomItemRecipeUnlocks.recipesFor("arcane_core").isEmpty());
  }
}