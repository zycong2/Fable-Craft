package io.RPGCraft.FableCraft.listeners;

import io.RPGCraft.FableCraft.core.CustomItemRecipeUnlocks;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;

public class CustomItemRecipeUnlockListener implements Listener {

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onPickup(EntityPickupItemEvent event) {
    if (!(event.getEntity() instanceof Player player)) return;

    ItemStack item = event.getItem().getItemStack();
    if (item.getAmount() > event.getRemaining()) {
      CustomItemRecipeUnlocks.discoverFor(player, item);
    }
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onCraft(CraftItemEvent event) {
    if (event.getWhoClicked() instanceof Player player) {
      CustomItemRecipeUnlocks.discoverFor(player, event.getRecipe().getResult());
    }
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onInventoryClick(InventoryClickEvent event) {
    if (!(event.getWhoClicked() instanceof Player player)
      || event.getClickedInventory() == player.getInventory()) return;

    CustomItemRecipeUnlocks.discoverFor(player, event.getCurrentItem());
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onInventoryDrag(InventoryDragEvent event) {
    if (event.getWhoClicked() instanceof Player player) {
      CustomItemRecipeUnlocks.discoverFor(player, event.getOldCursor());
    }
  }

  @EventHandler
  public void onJoin(PlayerJoinEvent event) {
    CustomItemRecipeUnlocks.discoverFromInventory(event.getPlayer());
  }
}