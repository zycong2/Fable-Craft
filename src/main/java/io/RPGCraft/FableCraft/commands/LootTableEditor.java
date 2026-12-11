package io.RPGCraft.FableCraft.commands;

import io.RPGCraft.FableCraft.RPGCraft;
import io.RPGCraft.FableCraft.core.YAML.yamlGetter;
import io.RPGCraft.FableCraft.core.YAML.yamlManager;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static io.RPGCraft.FableCraft.RPGCraft.MM;

public class LootTableEditor implements Listener {

  private static final int PAGE_SIZE = 36;
  private static final int MAX_TABLE_ITEMS = 10_000;
  private static final int MAX_STACK_AMOUNT = 64;
  private static final int MAX_XP_AMOUNT = 10_000;

  private enum Mode { CREATE, SET_MIN, SET_MAX, ADD_ITEM, EDIT_ITEM }

  private record TableRef(YamlConfiguration config, String name) {}
  private record Session(Mode mode, TableRef table, int itemIndex) {}

  private abstract static class MenuHolder implements InventoryHolder {
    Inventory inv;
    @Override public @NotNull Inventory getInventory() { return inv; }
  }

  private static final class ListHolder extends MenuHolder {
    final int page;
    final Map<Integer, TableRef> slotToTable = new HashMap<>();
    ListHolder(int page) { this.page = page; }
  }

  private static final class EditorHolder extends MenuHolder {
    final TableRef table;
    final int page;
    final Map<Integer, Integer> slotToItem = new HashMap<>();
    EditorHolder(TableRef table, int page) {
      this.table = table;
      this.page = page;
    }
  }

  private static final Map<UUID, Session> sessions = new ConcurrentHashMap<>();
  private static final Map<UUID, TableRef> pendingDelete = new ConcurrentHashMap<>();

  public static void openLootTables(Player player) {
    if (!requirePermission(player)) return;
    sessions.remove(player.getUniqueId());
    pendingDelete.remove(player.getUniqueId());
    openList(player, 0);
  }

  private static List<TableRef> getTables() {
    List<TableRef> tables = new ArrayList<>();
    List<YamlConfiguration> configs = RPGCraft.DBFileConfiguration.get("lootTables");
    if (configs == null) return tables;

    for (YamlConfiguration config : configs) {
      for (String name : config.getKeys(false)) {
        if (config.isConfigurationSection(name)) tables.add(new TableRef(config, name));
      }
    }
    tables.sort(Comparator.comparing(TableRef::name, String.CASE_INSENSITIVE_ORDER));
    return tables;
  }

  private static void openList(Player player, int requestedPage) {
    if (!requirePermission(player)) return;
    List<TableRef> tables = getTables();
    int lastPage = Math.max(0, (tables.size() - 1) / PAGE_SIZE);
    int page = Math.max(0, Math.min(requestedPage, lastPage));
    ListHolder holder = new ListHolder(page);
    Inventory inv = Bukkit.createInventory(holder, 45, Component.text("Loot Tables"));
    holder.inv = inv;

    for (int i = 0; i < PAGE_SIZE; i++) {
      int index = page * PAGE_SIZE + i;
      if (index >= tables.size()) break;
      TableRef table = tables.get(index);
      ConfigurationSection section = table.config().getConfigurationSection(table.name());
      ItemStack item = new ItemStack(Material.CHEST);
      ItemMeta meta = item.getItemMeta();
      meta.displayName(MM("&f" + table.name()));
      meta.lore(List.of(
        MM("&7Entries: " + section.getStringList("items").size()),
        MM("&7Click to edit")
      ));
      item.setItemMeta(meta);
      inv.setItem(i, item);
      holder.slotToTable.put(i, table);
    }

    int pageCount = lastPage + 1;
    inv.setItem(36, button(Material.ARROW, "&aPrevious page", "&7Page " + (page + 1) + "/" + pageCount));
    inv.setItem(40, button(Material.PAPER, "&fLoot table list", "&7" + tables.size() + " table(s)"));
    inv.setItem(41, button(Material.ARROW, "&aNext page", "&7Page " + (page + 1) + "/" + pageCount));
    inv.setItem(44, button(Material.EMERALD, "&aCreate loot table", "&7Enter a new table ID in chat"));
    player.openInventory(inv);
  }

  private static void openEditor(Player player, TableRef table, int requestedPage) {
    if (!requirePermission(player)) return;
    ConfigurationSection section = table.config().getConfigurationSection(table.name());
    if (section == null) {
      yamlGetter.sendMessage(player, "messages.editor.lootTables.notFound", "&cThat loot table no longer exists.");
      openList(player, 0);
      return;
    }

    List<String> items = section.getStringList("items");
    int lastPage = Math.max(0, (items.size() - 1) / PAGE_SIZE);
    int page = Math.max(0, Math.min(requestedPage, lastPage));
    EditorHolder holder = new EditorHolder(table, page);
    Inventory inv = Bukkit.createInventory(holder, 54, Component.text("Loot Table: " + table.name()));
    holder.inv = inv;

    for (int i = 0; i < PAGE_SIZE; i++) {
      int index = page * PAGE_SIZE + i;
      if (index >= items.size()) break;
      String entry = items.get(index);
      ItemStack item = entryIcon(entry);
      inv.setItem(i, item);
      holder.slotToItem.put(i, index);
    }

    int minItems = section.getInt("minItems", 1);
    int maxItems = section.getInt("maxItems", 1);
    int pageCount = lastPage + 1;
    inv.setItem(45, button(Material.SLIME_BALL, "&aMinimum drops: " + minItems, "&7Click to change"));
    inv.setItem(46, button(Material.MAGMA_CREAM, "&aMaximum drops: " + maxItems, "&7Click to change"));
    inv.setItem(47, button(Material.EMERALD, "&aAdd entry", "&7Enter id:min:max:weight in chat", "&7Use xp for Player Level XP"));
    inv.setItem(48, button(Material.ARROW, "&eBack to loot tables", "&7Return to the list"));
    inv.setItem(49, button(Material.PAPER, "&fLoot table entries", "&7Click an entry to edit it", "&7Type remove to delete an entry"));
    inv.setItem(50, button(Material.ARROW, "&aPrevious page", "&7Page " + (page + 1) + "/" + pageCount));
    inv.setItem(52, button(Material.ARROW, "&aNext page", "&7Page " + (page + 1) + "/" + pageCount));
    inv.setItem(53, button(Material.BARRIER, "&cDelete loot table", "&cClick twice to confirm"));
    player.openInventory(inv);
  }

  private static ItemStack entryIcon(String entry) {
    String[] values = entry.split(":", -1);
    String id = values.length > 0 ? values[0] : "Invalid entry";
    boolean xpEntry = id.equalsIgnoreCase("xp");
    Material material = xpEntry ? Material.EXPERIENCE_BOTTLE : Material.matchMaterial(id);
    int amount = parseIconAmount(values);
    ItemStack item = new ItemStack(material == null || material.isAir() ? Material.PAPER : material, amount);
    ItemMeta meta = item.getItemMeta();
    meta.displayName(MM(xpEntry ? "&aPlayer Level XP" : "&f" + id));
    meta.lore(List.of(
      MM("&7Min amount: " + valueOrQuestion(values, 1)),
      MM("&7Max amount: " + valueOrQuestion(values, 2)),
      MM("&7Weight: " + valueOrQuestion(values, 3)),
      MM("&eClick to edit")
    ));
    item.setItemMeta(meta);
    return item;
  }

  private static int parseIconAmount(String[] values) {
    if (values.length < 3) return 1;
    try {
      return Math.max(1, Math.min(MAX_STACK_AMOUNT, Integer.parseInt(values[2])));
    } catch (NumberFormatException ignored) {
      return 1;
    }
  }

  private static String valueOrQuestion(String[] values, int index) {
    return values.length > index ? values[index] : "?";
  }

  private static ItemStack button(Material material, String name, String... lore) {
    ItemStack item = new ItemStack(material);
    ItemMeta meta = item.getItemMeta();
    meta.displayName(MM(name));
    if (lore.length > 0) {
      meta.lore(MM(List.of(lore)));
    }
    item.setItemMeta(meta);
    return item;
  }

  @EventHandler
  void onInventoryClick(InventoryClickEvent event) {
    if (!(event.getWhoClicked() instanceof Player player)) return;
    InventoryHolder holder = event.getInventory().getHolder();
    if (!(holder instanceof MenuHolder)) return;
    event.setCancelled(true);
    if (!requirePermission(player)) return;
    if (event.getClickedInventory() != event.getView().getTopInventory()) return;

    int slot = event.getRawSlot();
    if (holder instanceof ListHolder list) handleListClick(player, list, slot);
    else if (holder instanceof EditorHolder editor) handleEditorClick(player, editor, slot);
  }

  @EventHandler
  void onInventoryDrag(InventoryDragEvent event) {
    if (event.getInventory().getHolder() instanceof MenuHolder) event.setCancelled(true);
  }

  private static void handleListClick(Player player, ListHolder list, int slot) {
    switch (slot) {
      case 36 -> { if (list.page > 0) openList(player, list.page - 1); }
      case 41 -> { if ((list.page + 1) * PAGE_SIZE < getTables().size()) openList(player, list.page + 1); }
      case 44 -> startChat(player, new Session(Mode.CREATE, null, -1),
        "&eEnter a loot table ID using letters, numbers, underscores, or hyphens.");
      default -> {
        TableRef table = list.slotToTable.get(slot);
        if (table != null) openEditor(player, table, 0);
      }
    }
  }

  private static void handleEditorClick(Player player, EditorHolder editor, int slot) {
    TableRef table = editor.table;
    if (slot != 53) pendingDelete.remove(player.getUniqueId());
    switch (slot) {
      case 45 -> startChat(player, new Session(Mode.SET_MIN, table, -1),
        "&eEnter a minimum drop count from 0 to " + MAX_TABLE_ITEMS + ".");
      case 46 -> startChat(player, new Session(Mode.SET_MAX, table, -1),
        "&eEnter a maximum drop count from 0 to " + MAX_TABLE_ITEMS + ".");
      case 47 -> startChat(player, new Session(Mode.ADD_ITEM, table, -1),
        "&eEnter as id:minAmount:maxAmount:weight. Example: DIAMOND:1:3:2 or xp:10:25:1");
      case 48 -> openList(player, 0);
      case 50 -> { if (editor.page > 0) openEditor(player, table, editor.page - 1); }
      case 52 -> {
        int itemCount = table.config().getStringList(table.name() + ".items").size();
        if ((editor.page + 1) * PAGE_SIZE < itemCount) openEditor(player, table, editor.page + 1);
      }
      case 53 -> {
        TableRef pending = pendingDelete.put(player.getUniqueId(), table);
        if (table.equals(pending)) {
          table.config().set(table.name(), null);
          yamlManager.getInstance().saveData();
          pendingDelete.remove(player.getUniqueId());
          yamlGetter.sendMessage(player, "messages.editor.lootTables.delete.success",
            "&aDeleted loot table &f%table%&a.", Map.of("table", table.name()));
          openList(player, 0);
        } else {
          yamlGetter.sendMessage(player, "messages.editor.lootTables.delete.confirm",
            "&cClick delete again to permanently remove &f%table%&c.", Map.of("table", table.name()));
        }
      }
      default -> {
        Integer itemIndex = editor.slotToItem.get(slot);
        if (itemIndex != null) {
          startChat(player, new Session(Mode.EDIT_ITEM, table, itemIndex),
            "&eEnter id:minAmount:maxAmount:weight, or type remove to delete this entry.");
        }
      }
    }
  }

  private static void startChat(Player player, Session session, String prompt) {
    sessions.put(player.getUniqueId(), session);
    player.closeInventory();
    player.sendMessage(MM(prompt));
    player.sendMessage(MM("&7Type &ccancel&7 to return without making changes."));
  }

  @EventHandler
  void onChat(AsyncChatEvent event) {
    Player player = event.getPlayer();
    Session session = sessions.get(player.getUniqueId());
    if (session == null) return;

    event.setCancelled(true);
    String message = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
    Bukkit.getScheduler().runTask(RPGCraft.getPlugin(), () -> handleChatInput(player, message));
  }

  private static void handleChatInput(Player player, String message) {
    Session session = sessions.remove(player.getUniqueId());
    if (session == null) return;
    if (!requirePermission(player)) return;

    if (message.equalsIgnoreCase("cancel")) {
      returnToMenu(player, session);
      return;
    }

    if (session.mode() == Mode.CREATE) {
      createTable(player, message);
      return;
    }

    TableRef table = session.table();
    ConfigurationSection section = table == null ? null : table.config().getConfigurationSection(table.name());
    if (section == null) {
      yamlGetter.sendMessage(player, "messages.editor.lootTables.notFound", "&cThat loot table no longer exists.");
      openList(player, 0);
      return;
    }

    switch (session.mode()) {
      case SET_MIN -> updateTableLimit(player, table, section, "minItems", message);
      case SET_MAX -> updateTableLimit(player, table, section, "maxItems", message);
      case ADD_ITEM, EDIT_ITEM -> updateItem(player, table, section, session, message);
      default -> openEditor(player, table, 0);
    }
  }

  private static void createTable(Player player, String name) {
    if (name.length() > 32 || !name.matches("[A-Za-z0-9_-]+")) {
      player.sendMessage(MM("&cInvalid ID. Use up to 32 letters, numbers, underscores, or hyphens."));
      openList(player, 0);
      return;
    }
    if (getTables().stream().anyMatch(table -> table.name().equalsIgnoreCase(name))) {
      player.sendMessage(MM("&cA loot table with that ID already exists."));
      openList(player, 0);
      return;
    }

    List<YamlConfiguration> configs = RPGCraft.DBFileConfiguration.get("lootTables");
    if (configs == null || configs.isEmpty()) {
      player.sendMessage(MM("&cLoot table storage is unavailable."));
      return;
    }
    YamlConfiguration config = configs.getFirst();
    ConfigurationSection section = config.createSection(name);
    section.set("minItems", 1);
    section.set("maxItems", 1);
    section.set("items", new ArrayList<String>());
    yamlManager.getInstance().saveData();
    openEditor(player, new TableRef(config, name), 0);
  }

  private static void updateTableLimit(Player player, TableRef table, ConfigurationSection section,
                                       String key, String input) {
    int value;
    try {
      value = Integer.parseInt(input);
    } catch (NumberFormatException ex) {
      player.sendMessage(MM("&cEnter a whole number."));
      openEditor(player, table, 0);
      return;
    }
    int currentMin = section.getInt("minItems", 1);
    int currentMax = section.getInt("maxItems", 1);
    if (value < 0 || value > MAX_TABLE_ITEMS || (key.equals("minItems") && value > currentMax)
      || (key.equals("maxItems") && value < currentMin)) {
      player.sendMessage(MM("&cThe minimum must not exceed the maximum, and both must be between 0 and "
        + MAX_TABLE_ITEMS + "."));
      openEditor(player, table, 0);
      return;
    }
    section.set(key, value);
    yamlManager.getInstance().saveData();
    openEditor(player, table, 0);
  }

  private static void updateItem(Player player, TableRef table, ConfigurationSection section,
                                 Session session, String input) {
    List<String> items = new ArrayList<>(section.getStringList("items"));
    if (session.mode() == Mode.EDIT_ITEM && input.equalsIgnoreCase("remove")) {
      if (session.itemIndex() < 0 || session.itemIndex() >= items.size()) {
        player.sendMessage(MM("&cThat item entry no longer exists."));
      } else {
        items.remove(session.itemIndex());
        section.set("items", items);
        yamlManager.getInstance().saveData();
      }
      openEditor(player, table, 0);
      return;
    }

    String[] values = input.split(":", -1);
    if (values.length != 4) {
      player.sendMessage(MM("&cUse id:minAmount:maxAmount:weight, for example DIAMOND:1:3:2 or xp:10:25:1."));
      openEditor(player, table, 0);
      return;
    }
    String id = values[0].trim();
    int minAmount;
    int maxAmount;
    int weight;
    try {
      minAmount = Integer.parseInt(values[1]);
      maxAmount = Integer.parseInt(values[2]);
      weight = Integer.parseInt(values[3]);
    } catch (NumberFormatException ex) {
      player.sendMessage(MM("&cAmounts and weight must be whole numbers."));
      openEditor(player, table, 0);
      return;
    }

    boolean xpEntry = id.equalsIgnoreCase("xp");
    Material material = xpEntry ? null : Material.matchMaterial(id);
    if (material != null) id = material.name();
    if (xpEntry) id = "xp";
    int maxAllowedAmount = xpEntry ? MAX_XP_AMOUNT : MAX_STACK_AMOUNT;
    if (id.isBlank() || id.contains(" ") || !isValidItemId(id) || minAmount < 1
      || maxAmount < minAmount || maxAmount > maxAllowedAmount || weight < 1 || weight > 1_000) {
      player.sendMessage(MM("&cUse a valid material/custom item or xp, amount 1-" + maxAllowedAmount + ", and weight 1-1000."));
      openEditor(player, table, 0);
      return;
    }

    String entry = id + ":" + minAmount + ":" + maxAmount + ":" + weight;
    if (session.mode() == Mode.ADD_ITEM) {
      items.add(entry);
    } else if (session.itemIndex() >= 0 && session.itemIndex() < items.size()) {
      items.set(session.itemIndex(), entry);
    } else {
      player.sendMessage(MM("&cThat item entry no longer exists."));
      openEditor(player, table, 0);
      return;
    }
    section.set("items", items);
    yamlManager.getInstance().saveData();
    openEditor(player, table, Math.max(0, (items.size() - 1) / PAGE_SIZE));
  }

  private static boolean isValidItemId(String id) {
    if (id.equalsIgnoreCase("xp")) return true;
    Material material = Material.matchMaterial(id);
    if (material != null) return !material.isAir();
    List<Object> itemIds = yamlGetter.getAllNodesInDB("itemDB", "");
    return itemIds != null && itemIds.stream().anyMatch(itemId -> itemId.toString().equals(id));
  }

  private static void returnToMenu(Player player, Session session) {
    if (session.mode() == Mode.CREATE) openList(player, 0);
    else openEditor(player, session.table(), 0);
  }

  private static boolean requirePermission(Player player) {
    if (player.hasPermission("rpgcraft.lootTable")) return true;
    sessions.remove(player.getUniqueId());
    pendingDelete.remove(player.getUniqueId());
    player.closeInventory();
    player.sendMessage(MM("&cYou don't have permission to edit loot tables."));
    return false;
  }

  @EventHandler
  void onQuit(PlayerQuitEvent event) {
    UUID id = event.getPlayer().getUniqueId();
    sessions.remove(id);
    pendingDelete.remove(id);
  }
}