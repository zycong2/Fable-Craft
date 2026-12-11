package io.RPGCraft.FableCraft.commands.quest;

import org.bukkit.inventory.ItemStack;

import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

final class QuestItemInventory {
  private QuestItemInventory() { }

  static int countMatching(ItemStack[] contents, Predicate<ItemStack> matches) {
    return countMatching(contents, matches, item -> item.getType().isAir(), ItemStack::getAmount);
  }

  static <T> int countMatching(
    T[] contents,
    Predicate<T> matches,
    Predicate<T> isAir,
    ToIntFunction<T> getAmount
  ) {
    int total = 0;
    if (contents == null || matches == null || isAir == null || getAmount == null) return total;

    for (T item : contents) {
      if (item != null && !isAir.test(item) && matches.test(item)) {
        total += getAmount.applyAsInt(item);
      }
    }
    return total;
  }

  static boolean removeMatching(
    ItemStack[] contents,
    Predicate<ItemStack> matches,
    int amount
  ) {
    return removeMatching(contents, matches, amount,
      item -> item.getType().isAir(), ItemStack::getAmount, ItemStack::setAmount);
  }

  static <T> boolean removeMatching(
    T[] contents,
    Predicate<T> matches,
    int amount,
    Predicate<T> isAir,
    ToIntFunction<T> getAmount,
    ObjIntConsumer<T> setAmount
  ) {
    if (contents == null || matches == null || isAir == null || getAmount == null
      || setAmount == null || amount <= 0
      || countMatching(contents, matches, isAir, getAmount) < amount) return false;

    int remaining = amount;
    for (int slot = 0; slot < contents.length && remaining > 0; slot++) {
      T item = contents[slot];
      if (item == null || isAir.test(item) || !matches.test(item)) continue;

      int itemAmount = getAmount.applyAsInt(item);
      int taken = Math.min(itemAmount, remaining);
      remaining -= taken;
      if (taken == itemAmount) {
        contents[slot] = null;
      } else {
        setAmount.accept(item, itemAmount - taken);
      }
    }
    return remaining == 0;
  }
}