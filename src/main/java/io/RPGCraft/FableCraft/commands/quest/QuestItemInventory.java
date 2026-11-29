package io.RPGCraft.FableCraft.commands.quest;

import org.bukkit.inventory.ItemStack;

import java.util.function.Predicate;

final class QuestItemInventory {
  private QuestItemInventory() { }

  static int countMatching(ItemStack[] contents, Predicate<ItemStack> matches) {
    int total = 0;
    if (contents == null || matches == null) return total;

    for (ItemStack item : contents) {
      if (item != null && !item.getType().isAir() && matches.test(item)) {
        total += item.getAmount();
      }
    }
    return total;
  }

  static boolean removeMatching(
    ItemStack[] contents,
    Predicate<ItemStack> matches,
    int amount
  ) {
    if (contents == null || matches == null || amount <= 0
      || countMatching(contents, matches) < amount) return false;

    int remaining = amount;
    for (int slot = 0; slot < contents.length && remaining > 0; slot++) {
      ItemStack item = contents[slot];
      if (item == null || item.getType().isAir() || !matches.test(item)) continue;

      int taken = Math.min(item.getAmount(), remaining);
      remaining -= taken;
      if (taken == item.getAmount()) {
        contents[slot] = null;
      } else {
        item.setAmount(item.getAmount() - taken);
      }
    }
    return remaining == 0;
  }
}