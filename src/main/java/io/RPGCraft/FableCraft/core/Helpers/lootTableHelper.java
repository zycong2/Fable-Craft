package io.RPGCraft.FableCraft.core.Helpers;

import io.RPGCraft.FableCraft.Utils.LocationUtil;
import io.RPGCraft.FableCraft.core.YAML.yamlGetter;
import io.RPGCraft.FableCraft.core.YAML.yamlManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import io.RPGCraft.FableCraft.Utils.commandHelper.CommandInterface;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static io.RPGCraft.FableCraft.RPGCraft.DBFileConfiguration;
import static io.RPGCraft.FableCraft.RPGCraft.getPlugin;


public class lootTableHelper implements Listener, CommandInterface{
    static HashMap<Location, HashMap<Player, Inventory>> generatedChests = new HashMap<>();
  
    @Override
    public boolean onCommand(@NotNull CommandSender commandSender, @NotNull Command command, @NotNull String s, @NotNull String[] args) {
        Player p = (Player) commandSender;
        if (!p.hasPermission("rpgcraft.lootTable")){
            p.sendMessage(yamlGetter.getMessage("messages.error.noPermission", p, true));
            return true;
        } if (args.length == 0){
            p.sendMessage(yamlGetter.getMessage("messages.error.noValidArgument", null, true));
            return true;
        }

        if (args[0].equals("addLootTable")){
            if (args.length == 2){
                Block block = p.getTargetBlock(null, 10);
                PDCHelper.setBlockPDC("lootTable", block, args[1]);
                return true;
            } else {
                p.sendMessage(yamlGetter.getMessage("messages.error.noValidArgument", null, true));
            }
        } else if (args[0].equals("removeLootTable")) {
            if (args.length == 1){
                Block block = p.getTargetBlock(null, 10);
                PDCHelper.setBlockPDC("lootTable", block, null);
                return true;
            } else {
                p.sendMessage(yamlGetter.getMessage("messages.error.noValidArgument", null, true));
            }
        } else if (args[0].equals("getLootTable")){
            Block block = p.getTargetBlock(null, 10);
            if (PDCHelper.getBlockPDC("lootTable", block) != null){
                yamlGetter.sendMessage(p, "messages.lootTable.exists", "&7This block has loot table &e%table%",
                  Map.of("table", PDCHelper.getBlockPDC("lootTable", block)));
            } else {
                p.sendMessage(yamlGetter.getMessage("messages.error.noLootTable", null, true));
            }
        }
        
        
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender commandSender, @NotNull Command command, @NotNull String s, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("addLootTable", "removeLootTable", "getLootTable");
        }
        if (args.length == 2 && args[0].equals("addLootTable")) {
            List<String> lootTables = new java.util.ArrayList<>();
            for (Object o : yamlGetter.getAllNodesInDB("lootTables", "")) {
                if (o instanceof String st) lootTables.add(st);
            }
            return lootTables;
        }
        return List.of();
    }
    
    @EventHandler
    public void onRightClick(PlayerInteractEvent event){
        Player p = event.getPlayer();
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK){
            if (event.getClickedBlock().getType() == Material.CHEST){
                if (PDCHelper.getBlockPDC("lootTable", event.getClickedBlock()) != null){
                    event.setCancelled(true);
                    if (!chestGenerated(event.getClickedBlock().getLocation())){
                      Inventory inv = lootTableHelper.getLootTable(p, PDCHelper.getBlockPDC("lootTable", event.getClickedBlock()));
                      HashMap<Player, Inventory> tempHash = new HashMap<>();
                      tempHash.put(p, inv);
                      generatedChests.put(event.getClickedBlock().getLocation(), tempHash);
                      p.openInventory(inv);
                      p.setMetadata("chestLootOpen", new FixedMetadataValue(getPlugin(), event.getClickedBlock().getLocation().toString()));
                    } else{
                      HashMap data = generatedChests.get(event.getClickedBlock().getLocation());
                      Inventory inv = (Inventory) data.get(p);
                      p.openInventory(inv);
                      p.setMetadata("chestLootOpen", new FixedMetadataValue(getPlugin(), event.getClickedBlock().getLocation().toString()));
                    }
                }
            }
        }
    }
    public static boolean chestGenerated(Location loc){
      if (generatedChests.get(loc) == null){
        return false;
      }
      return true;
    }
    @EventHandler
    void onInvClose(InventoryCloseEvent event){
      Player p = (Player) event.getPlayer();
      if (p.hasMetadata("chestLootOpen")){
        p.removeMetadata("chestLootOpen", getPlugin());
        Location loc = LocationUtil.stringToLocation(p.getMetadata("chestLootOpen").getFirst().asString());
        Inventory toSaveInv = event.getInventory();
        HashMap data = generatedChests.get(loc);
        data.replace(p, toSaveInv);
      }
    }
    
    public static Inventory getLootTable(Player p, String lootTableName) {
        Inventory inv = Bukkit.createInventory(p, 27);

        List<ItemStack> items = getLootTable(lootTableName);
        for (ItemStack item : items) {
            int index = new Random().nextInt(inv.getSize());
            while(inv.getItem(index) != null){
                index = new Random().nextInt(inv.getSize());
            }
            inv.setItem(index, item);
        }
        
        return inv;
    }


    public static List<ItemStack> getLootTable(String lootTable){
        List<ItemStack> items = new java.util.ArrayList<>(List.of());
        int minItems = getLootTableLimit(lootTable, "minItems", 1);
        int maxItems = getLootTableLimit(lootTable, "maxItems", minItems);
        if (minItems < 0 || maxItems < minItems) {
            Bukkit.getLogger().warning("Invalid minItems/maxItems in loot table '" + lootTable + "'.");
            return items;
        }

        int itemCount = new Random().nextInt(maxItems - minItems + 1) + minItems;

        Object configuredItems = yamlGetter.getPathInDB("lootTables", lootTable + ".items");
        if (!(configuredItems instanceof List<?> itemList)) return items;

        for (Object entry : itemList){
            if (!(entry instanceof String s)) continue;
            String[] values = s.split(":");
            if (values.length < 4) continue;
            if (Material.getMaterial(values[0]) != null){ //if it is  a normal item
                for (int i = 0; i < Integer.parseInt(values[3]); i++) { //always chooses the max number?
                  items.add(ItemStack.of(Material.getMaterial(values[0])));
                }
            } else {
              for(YamlConfiguration file : DBFileConfiguration.get("itemDB")) {
                if (file.getConfigurationSection("").getKeys(false).contains(values[0])) {
                  for (int i = 0; i < Integer.parseInt(values[3]); i++) { //again always max?
                    items.add(yamlManager.getInstance().getItem(values[0]));
                  }
                }
              }
            }
        }
        List<ItemStack> finalItems = new java.util.ArrayList<>(List.of());
        if (!items.isEmpty()) {
            for (int i = 0; i < itemCount; i++) {
                int ItemId = new Random().nextInt(items.size());
                finalItems.add(items.get(ItemId));
            }
        }
        return finalItems;
    }

    private static int getLootTableLimit(String lootTable, String limit, int fallback) {
        Object value = yamlGetter.getPathInDB("lootTables", lootTable + "." + limit);
        if (value instanceof Number number) return number.intValue();
        if (value instanceof String string) {
            try {
                return Integer.parseInt(string);
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }
}
