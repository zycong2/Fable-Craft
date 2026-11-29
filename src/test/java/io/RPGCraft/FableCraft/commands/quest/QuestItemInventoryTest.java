package io.RPGCraft.FableCraft.commands.quest;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestItemInventoryTest {
  @Test
  void countsVanillaAndCustomMatchesTogether() {
    ItemStack vanilla = new ItemStack(Material.DIAMOND, 2);
    ItemStack custom = new ItemStack(Material.EMERALD, 3);
    ItemStack unrelated = new ItemStack(Material.STICK, 8);
    ItemStack[] contents = {vanilla, custom, unrelated};

    int total = QuestItemInventory.countMatching(contents,
      item -> item.getType() == Material.DIAMOND || item.getType() == Material.EMERALD);

    assertEquals(5, total);
  }

  @Test
  void removesRequiredAmountAcrossVanillaAndCustomMatches() {
    ItemStack vanilla = new ItemStack(Material.DIAMOND, 2);
    ItemStack custom = new ItemStack(Material.EMERALD, 3);
    ItemStack[] contents = {vanilla, custom};

    boolean removed = QuestItemInventory.removeMatching(contents,
      item -> item.getType() == Material.DIAMOND || item.getType() == Material.EMERALD, 4);

    assertTrue(removed);
    assertNull(contents[0]);
    assertEquals(1, custom.getAmount());
  }

  @Test
  void leavesInventoryUnchangedWhenCombinedAmountIsInsufficient() {
    ItemStack vanilla = new ItemStack(Material.DIAMOND, 2);
    ItemStack custom = new ItemStack(Material.EMERALD, 1);
    ItemStack[] contents = {vanilla, custom};

    boolean removed = QuestItemInventory.removeMatching(contents,
      item -> item.getType() == Material.DIAMOND || item.getType() == Material.EMERALD, 4);

    assertFalse(removed);
    assertEquals(2, vanilla.getAmount());
    assertEquals(1, custom.getAmount());
  }
}