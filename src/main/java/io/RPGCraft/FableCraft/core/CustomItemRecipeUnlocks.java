package io.RPGCraft.FableCraft.core;

import io.RPGCraft.FableCraft.core.Helpers.PDCHelper;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class CustomItemRecipeUnlocks {

  private static final Map<String, Set<NamespacedKey>> RECIPES_BY_INGREDIENT = new HashMap<>();

  private CustomItemRecipeUnlocks() {}

  public static void clear() {
    RECIPES_BY_INGREDIENT.clear();
  }

  public static void register(Recipe recipe) {
    if (!(recipe instanceof Keyed keyed)) return;

    for (RecipeChoice choice : recipeChoices(recipe)) {
      if (!(choice instanceof RecipeChoice.ExactChoice exactChoice)) continue;

      for (ItemStack ingredient : exactChoice.getChoices()) {
        String itemId = PDCHelper.getItemPDC("ItemID", ingredient);
        registerIngredient(itemId, keyed.getKey());
      }
    }
  }

  static void registerIngredient(String itemId, NamespacedKey recipeKey) {
    if (itemId == null || itemId.isBlank() || recipeKey == null) return;
    RECIPES_BY_INGREDIENT
      .computeIfAbsent(normalize(itemId), ignored -> new HashSet<>())
      .add(recipeKey);
  }

  static Set<NamespacedKey> recipesFor(String itemId) {
    if (itemId == null || itemId.isBlank()) return Set.of();
    return Set.copyOf(RECIPES_BY_INGREDIENT.getOrDefault(normalize(itemId), Set.of()));
  }

  public static void discoverFor(Player player, ItemStack item) {
    if (player == null || item == null || item.isEmpty() || item.getType().isAir()) return;

    String itemId = PDCHelper.getItemPDC("ItemID", item);
    for (NamespacedKey key : recipesFor(itemId)) {
      if (Bukkit.getRecipe(key) != null) player.discoverRecipe(key);
    }
  }

  public static void discoverIfInInventory(Player player, ItemStack item) {
    if (player == null || item == null || item.isEmpty() || item.getType().isAir()) return;

    String itemId = PDCHelper.getItemPDC("ItemID", item);
    if (itemId == null) return;

    ItemStack probe = item.clone();
    probe.setAmount(1);
    if (player.getInventory().containsAtLeast(probe, 1)) {
      discoverFor(player, item);
    }
  }

  public static void discoverFromInventory(Player player) {
    if (player == null) return;
    for (ItemStack item : player.getInventory().getContents()) {
      discoverFor(player, item);
    }
    discoverFor(player, player.getItemOnCursor());
  }

  private static Collection<RecipeChoice> recipeChoices(Recipe recipe) {
    if (recipe instanceof ShapedRecipe shaped) return shaped.getChoiceMap().values();
    if (recipe instanceof ShapelessRecipe shapeless) return shapeless.getChoiceList();
    return List.of();
  }

  private static String normalize(String itemId) {
    return itemId.trim().toLowerCase(Locale.ROOT);
  }
}