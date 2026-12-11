package io.RPGCraft.FableCraft.core.Helpers;

import io.RPGCraft.FableCraft.Utils.LocationUtil;
import io.RPGCraft.FableCraft.core.PlayerLevel.PlayerLevel;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import static io.RPGCraft.FableCraft.RPGCraft.DBFileConfiguration;
import static io.RPGCraft.FableCraft.RPGCraft.getPlugin;


public class lootTableHelper implements Listener, CommandInterface{
    static Map<Location, Map<Player, Inventory>> generatedChests = new HashMap<>();

    public record LootTableDrops(List<ItemStack> items, int xp) {
        public LootTableDrops {
            items = List.copyOf(items);
        }
    }

    record LootEntry(String id, int minAmount, int maxAmount, int weight, Material material) {}
    record RolledLootEntry(LootEntry entry, int amount) {}
  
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
                      Map<Player, Inventory> data = generatedChests.get(event.getClickedBlock().getLocation());
                      Inventory inv = data.get(p);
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
        Map<Player, Inventory> data = generatedChests.get(loc);
        data.replace(p, toSaveInv);
      }
    }
    
    public static Inventory getLootTable(Player p, String lootTableName) {
        Inventory inv = Bukkit.createInventory(p, 27);

        LootTableDrops drops = getLootTableDrops(lootTableName);
        for (ItemStack item : drops.items()) {
            if (inv.firstEmpty() == -1) {
                p.getWorld().dropItemNaturally(p.getLocation(), item);
                continue;
            }
            int index = ThreadLocalRandom.current().nextInt(inv.getSize());
            while(inv.getItem(index) != null){
                index = ThreadLocalRandom.current().nextInt(inv.getSize());
            }
            inv.setItem(index, item);
        }

        if (drops.xp() > 0) {
            PlayerLevel.addRewardXP(p, drops.xp());
            yamlGetter.sendMessage(p, "messages.lootTable.xpReceived",
              "&aYou received &e%amount% XP&a!", Map.of("amount", String.valueOf(drops.xp())));
        }
        
        return inv;
    }


    public static List<ItemStack> getLootTable(String lootTable){
        return getLootTableDrops(lootTable).items();
    }

    public static LootTableDrops getLootTableDrops(String lootTable) {
        int minItems = getLootTableLimit(lootTable, "minItems", 1);
        int maxItems = getLootTableLimit(lootTable, "maxItems", minItems);
        if (minItems < 0 || maxItems < minItems || maxItems > 10_000) {
            Bukkit.getLogger().warning("Invalid minItems/maxItems in loot table '" + lootTable + "'.");
            return new LootTableDrops(List.of(), 0);
        }

        Object configuredItems = yamlGetter.getPathInDB("lootTables", lootTable + ".items");
        if (!(configuredItems instanceof List<?> itemList)) return new LootTableDrops(List.of(), 0);

        List<LootEntry> entries = new ArrayList<>();
        long totalWeight = 0;
        for (Object entry : itemList) {
            if (!(entry instanceof String configuredEntry)) continue;
            String[] values = configuredEntry.split(":", -1);
            if (values.length != 4) continue;

            String id = values[0].trim();
            int minAmount;
            int maxAmount;
            int weight;
            try {
                minAmount = Integer.parseInt(values[1]);
                maxAmount = Integer.parseInt(values[2]);
                weight = Integer.parseInt(values[3]);
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (minAmount < 1 || maxAmount < minAmount || weight < 1) continue;

            if (id.equalsIgnoreCase("xp")) {
                if (maxAmount > 10_000) continue;
                entries.add(new LootEntry("xp", minAmount, maxAmount, weight, null));
                totalWeight += weight;
                continue;
            }

            Material material = Material.matchMaterial(id);
            if (material != null && !material.isAir()) {
                if (maxAmount > 64) continue;
                entries.add(new LootEntry(id, minAmount, maxAmount, weight, material));
                totalWeight += weight;
            } else if (isCustomItem(id) && maxAmount <= 64) {
                entries.add(new LootEntry(id, minAmount, maxAmount, weight, null));
                totalWeight += weight;
            }
        }

        if (entries.isEmpty()) return new LootTableDrops(List.of(), 0);

        int itemCount = ThreadLocalRandom.current().nextInt(minItems, maxItems + 1);
        List<ItemStack> items = new ArrayList<>();
        int xp = 0;
        for (RolledLootEntry roll : rollLootEntries(entries, itemCount, totalWeight)) {
            LootEntry selected = roll.entry();
            int amount = roll.amount();
            if (selected.id().equals("xp")) {
                xp += amount;
            } else {
                ItemStack item = selected.material() == null
                    ? yamlManager.getInstance().getItem(selected.id())
                    : new ItemStack(selected.material());
                if (item != null && !item.getType().isAir()) {
                    item = item.clone();
                    item.setAmount(amount);
                    items.add(item);
                }
            }
        }
        return new LootTableDrops(items, xp);
    }

    static List<RolledLootEntry> rollLootEntries(List<LootEntry> entries, int itemCount, long totalWeight) {
        if (entries.isEmpty() || itemCount <= 0 || totalWeight <= 0) return List.of();

        List<RolledLootEntry> rolls = new ArrayList<>();
        for (int i = 0; i < itemCount; i++) {
            long selectedWeight = ThreadLocalRandom.current().nextLong(totalWeight);
            LootEntry selected = null;
            for (LootEntry candidate : entries) {
                selectedWeight -= candidate.weight();
                if (selectedWeight < 0) {
                    selected = candidate;
                    break;
                }
            }
            if (selected == null) continue;

            int amount = ThreadLocalRandom.current().nextInt(selected.minAmount(), selected.maxAmount() + 1);
            rolls.add(new RolledLootEntry(selected, amount));
        }
        return rolls;
    }

    private static boolean isCustomItem(String id) {
        List<YamlConfiguration> itemFiles = DBFileConfiguration.get("itemDB");
        if (itemFiles == null) return false;
        for (YamlConfiguration file : itemFiles) {
            if (file != null && file.contains(id)) return true;
        }
        return false;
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
