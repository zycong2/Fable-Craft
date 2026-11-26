package io.RPGCraft.FableCraft.Utils.GUI;

import io.RPGCraft.FableCraft.core.YAML.yamlGetter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

import java.util.function.Consumer;

public class GUIListener implements Listener {

    @EventHandler
    void onInventoryClick(InventoryClickEvent e){
        if(e.getInventory().getHolder() instanceof GUI eventGUI) {
            e.setCancelled(!eventGUI.getCanBeModified());
            Player player = (Player) e.getWhoClicked();
            String permission = eventGUI.getRequiredPermission();
            if (permission != null && !player.hasPermission(permission)) {
                e.setCancelled(true);
                player.closeInventory();
                player.sendMessage(yamlGetter.getMessage("messages.error.noPermission", player, true));
                return;
            }
            int slot = e.getSlot();
            if (eventGUI.getItemMap().containsKey(slot)) {
                GUIItem guiItem = eventGUI.getItemMap().get(slot);
                Consumer<GUIItem.ClickContext> clickEvent = guiItem.clickEvent();
                if(clickEvent == null) return;
                clickEvent.accept(new GUIItem.ClickContext(
                        player,
                        e.getClick(),
                        eventGUI,
                        guiItem
                ));
            }
        }
    }

    @EventHandler
    void onInventoryDrag(InventoryDragEvent e) {
        if (!(e.getInventory().getHolder() instanceof GUI eventGUI)) return;
        Player player = (Player) e.getWhoClicked();
        String permission = eventGUI.getRequiredPermission();
        if (permission != null && !player.hasPermission(permission)) {
            e.setCancelled(true);
            player.closeInventory();
            player.sendMessage(yamlGetter.getMessage("messages.error.noPermission", player, true));
            return;
        }
        if (!eventGUI.getCanBeModified()) e.setCancelled(true);
    }
}
