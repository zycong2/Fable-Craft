package io.RPGCraft.FableCraft.commands;

import io.RPGCraft.FableCraft.RPGCraft;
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

public class ShopEditor implements Listener {

  private static final int PAGE_SIZE = 36;
  private static final int MAX_SHOP_ITEMS = 45;
  private static final int MAX_ITEM_AMOUNT = 64;

  private enum Mode {
    CREATE_SHOP,
    SET_NPC_NAME,
    SET_TITLE,
    ADD_ITEM,
    SET_ITEM_DEFINITION,
    SET_ITEM_AMOUNT,
    SET_BUY_PRICE,
    SET_SELL_PRICE
  }

  private record ShopRef(YamlConfiguration config, String id) {}
  private record Session(Mode mode, ShopRef shop, String itemId) {}
  private record DeleteRef(ShopRef shop, String itemId) {}
  private record ItemDefinition(boolean custom, String value) {}

  private abstract static class MenuHolder implements InventoryHolder {
    Inventory inventory;

    @Override
    public @NotNull Inventory getInventory() {
      return inventory;
    }
  }

  private static final class ListHolder extends MenuHolder {
    final int page;
    final Map<Integer, ShopRef> slotToShop = new HashMap<>();

    ListHolder(int page) {
      this.page = page;
    }
  }

  private static final class ShopHolder extends MenuHolder {
    final ShopRef shop;
    final int page;
    final Map<Integer, String> slotToItem = new HashMap<>();

    ShopHolder(ShopRef shop, int page) {
      this.shop = shop;
      this.page = page;
    }
  }

  private static final class ItemHolder extends MenuHolder {
    final ShopRef shop;
    final String itemId;
    final int shopPage;

    ItemHolder(ShopRef shop, String itemId, int shopPage) {
      this.shop = shop;
      this.itemId = itemId;
      this.shopPage = shopPage;
    }
  }

  private static final Map<UUID, Session> sessions = new ConcurrentHashMap<>();
  private static final Map<UUID, DeleteRef> pendingDelete = new ConcurrentHashMap<>();

  public static void openShops(Player player) {
    if (!requirePermission(player)) return;
    sessions.remove(player.getUniqueId());
    pendingDelete.remove(player.getUniqueId());
    openList(player, 0);
  }

  private static List<ShopRef> getShops() {
    List<ShopRef> shops = new ArrayList<>();
    List<YamlConfiguration> configs = RPGCraft.DBFileConfiguration.get("shops");
    if (configs == null) return shops;

    for (YamlConfiguration config : configs) {
      if (config == null) continue;
      for (String id : config.getKeys(false)) {
        if (config.isConfigurationSection(id)) shops.add(new ShopRef(config, id));
      }
    }
    shops.sort(Comparator.comparing(ShopRef::id, String.CASE_INSENSITIVE_ORDER));
    return shops;
  }

  private static ConfigurationSection shopSection(ShopRef shop) {
    return shop == null ? null : shop.config().getConfigurationSection(shop.id());
  }

  private static List<String> getItemIds(ShopRef shop) {
    ConfigurationSection section = shopSection(shop);
    ConfigurationSection items = section == null ? null : section.getConfigurationSection("items");
    if (items == null) return new ArrayList<>();

    List<String> ids = new ArrayList<>();
    for (String id : items.getKeys(false)) {
      if (items.isConfigurationSection(id)) ids.add(id);
    }
    ids.sort(String.CASE_INSENSITIVE_ORDER);
    return ids;
  }

  private static void openList(Player player, int requestedPage) {
    if (!requirePermission(player)) return;
    List<ShopRef> shops = getShops();
    int lastPage = Math.max(0, (shops.size() - 1) / PAGE_SIZE);
    int page = Math.max(0, Math.min(requestedPage, lastPage));
    ListHolder holder = new ListHolder(page);
    Inventory inventory = Bukkit.createInventory(holder, 45, Component.text("Shop Editor"));
    holder.inventory = inventory;

    for (int i = 0; i < PAGE_SIZE; i++) {
      int index = page * PAGE_SIZE + i;
      if (index >= shops.size()) break;
      ShopRef shop = shops.get(index);
      ConfigurationSection section = shopSection(shop);
      ItemStack item = new ItemStack(Material.CHEST);
      ItemMeta meta = item.getItemMeta();
      meta.displayName(MM("&f" + shop.id()));
      meta.lore(MM(List.of(
        "&7NPC: " + section.getString("npc-name", "Not set"),
        "&7Items: " + getItemIds(shop).size(),
        "&eClick to edit"
      )));
      item.setItemMeta(meta);
      inventory.setItem(i, item);
      holder.slotToShop.put(i, shop);
    }

    int pageCount = lastPage + 1;
    inventory.setItem(36, button(Material.ARROW, "&aPrevious page", "&7Page " + (page + 1) + "/" + pageCount));
    inventory.setItem(40, button(Material.PAPER, "&fShops", "&7" + shops.size() + " shop(s)"));
    inventory.setItem(41, button(Material.ARROW, "&aNext page", "&7Page " + (page + 1) + "/" + pageCount));
    inventory.setItem(44, button(Material.EMERALD, "&aCreate shop", "&7Enter a new shop ID in chat"));
    player.openInventory(inventory);
  }

  private static void openShop(Player player, ShopRef shop, int requestedPage) {
    if (!requirePermission(player)) return;
    ConfigurationSection section = shopSection(shop);
    if (section == null) {
      player.sendMessage(MM("&cThat shop no longer exists."));
      openList(player, 0);
      return;
    }

    List<String> itemIds = getItemIds(shop);
    int lastPage = Math.max(0, (itemIds.size() - 1) / PAGE_SIZE);
    int page = Math.max(0, Math.min(requestedPage, lastPage));
    ShopHolder holder = new ShopHolder(shop, page);
    Inventory inventory = Bukkit.createInventory(holder, 54, Component.text("Shop: " + shop.id()));
    holder.inventory = inventory;

    ConfigurationSection items = section.getConfigurationSection("items");
    for (int i = 0; i < PAGE_SIZE; i++) {
      int index = page * PAGE_SIZE + i;
      if (index >= itemIds.size()) break;
      String itemId = itemIds.get(index);
      ConfigurationSection itemSection = items.getConfigurationSection(itemId);
      if (itemSection == null) continue;
      inventory.setItem(i, itemIcon(itemId, itemSection));
      holder.slotToItem.put(i, itemId);
    }

    int pageCount = lastPage + 1;
    inventory.setItem(45, button(Material.NAME_TAG, "&aNPC name", "&7Current: " + section.getString("npc-name", "Not set"), "&eClick to change"));
    inventory.setItem(46, button(Material.PAPER, "&aShop title", "&7Current: " + section.getString("title", "&8Shop"), "&eClick to change"));
    inventory.setItem(47, button(Material.EMERALD, "&aAdd item", "&7Enter entryId:item:amount:buyPrice:sellPrice"));
    inventory.setItem(48, button(Material.ARROW, "&eBack to shops", "&7Return to the shop list"));
    inventory.setItem(49, button(Material.BOOK, "&fShop items", "&7Click an item to edit it", "&7Use -1 for a disabled price"));
    inventory.setItem(50, button(Material.ARROW, "&aPrevious page", "&7Page " + (page + 1) + "/" + pageCount));
    inventory.setItem(52, button(Material.ARROW, "&aNext page", "&7Page " + (page + 1) + "/" + pageCount));
    inventory.setItem(53, button(Material.BARRIER, "&cDelete shop", "&cClick twice to confirm"));
    player.openInventory(inventory);
  }

  private static void openItem(Player player, ShopRef shop, String itemId, int shopPage) {
    if (!requirePermission(player)) return;
    ConfigurationSection section = shopSection(shop);
    ConfigurationSection itemSection = section == null
      ? null
      : section.getConfigurationSection("items." + itemId);
    if (itemSection == null) {
      player.sendMessage(MM("&cThat shop item no longer exists."));
      openShop(player, shop, shopPage);
      return;
    }

    ItemHolder holder = new ItemHolder(shop, itemId, shopPage);
    Inventory inventory = Bukkit.createInventory(holder, 45, Component.text("Shop item: " + itemId));
    holder.inventory = inventory;
    inventory.setItem(13, itemIcon(itemId, itemSection));
    inventory.setItem(20, button(Material.NAME_TAG, "&aItem type / ID", "&7Current: " + itemDescription(itemSection), "&eClick to change"));
    inventory.setItem(22, button(Material.COMPARATOR, "&aAmount: " + itemSection.getInt("amount", 1), "&eClick to change"));
    inventory.setItem(24, button(Material.EMERALD, "&aBuy price: " + itemSection.getInt("buy-price", -1), "&7Enabled: " + enabledText(isTradeEnabled(itemSection, "buy")), "&eClick to change"));
    inventory.setItem(30, button(Material.GOLD_INGOT, "&aSell price: " + itemSection.getInt("sell-price", -1), "&7Enabled: " + enabledText(isTradeEnabled(itemSection, "sell")), "&eClick to change"));
    inventory.setItem(32, button(Material.LIME_DYE, "&aToggle buying", "&7Currently: " + enabledText(isTradeEnabled(itemSection, "buy")), "&eClick to toggle"));
    inventory.setItem(34, button(Material.RED_DYE, "&aToggle selling", "&7Currently: " + enabledText(isTradeEnabled(itemSection, "sell")), "&eClick to toggle"));
    inventory.setItem(40, button(Material.ARROW, "&eBack to shop", "&7Return to the item list"));
    inventory.setItem(44, button(Material.BARRIER, "&cDelete item", "&cClick twice to confirm"));
    player.openInventory(inventory);
  }

  private static ItemStack itemIcon(String itemId, ConfigurationSection section) {
    ItemStack item;
    String customItem = section.getString("custom-item");
    if (customItem != null && !customItem.isBlank()) {
      item = yamlManager.getItem(customItem);
    } else {
      Material material = Material.matchMaterial(section.getString("material", "PAPER"));
      item = material == null || !material.isItem() ? null : new ItemStack(material);
    }

    if (item == null) item = new ItemStack(Material.PAPER);
    else item = item.clone();
    item.setAmount(Math.max(1, Math.min(MAX_ITEM_AMOUNT, section.getInt("amount", 1))));

    ItemMeta meta = item.getItemMeta();
    if (meta != null) {
      meta.displayName(MM("&f" + itemId));
      List<String> lore = new ArrayList<>();
      lore.add("&7Item: " + itemDescription(section));
      lore.add("&7Amount: " + section.getInt("amount", 1));
      lore.add("&7Buy: " + priceDescription(section, "buy"));
      lore.add("&7Sell: " + priceDescription(section, "sell"));
      lore.add("&eClick to edit");
      meta.lore(MM(lore));
      item.setItemMeta(meta);
    }
    return item;
  }

  private static String itemDescription(ConfigurationSection section) {
    String customItem = section.getString("custom-item");
    if (customItem != null && !customItem.isBlank()) return "custom/" + customItem;
    return "material/" + section.getString("material", "Unknown");
  }

  private static String priceDescription(ConfigurationSection section, String type) {
    String priceKey = type + "-price";
    if (!isTradeEnabled(section, type)) return "disabled";
    return section.getInt(priceKey) + " coins";
  }

  private static boolean isTradeEnabled(ConfigurationSection section, String type) {
    return section.getBoolean(type + "-enabled", true)
      && section.getInt(type + "-price", -1) >= 0;
  }

  private static String enabledText(boolean enabled) {
    return enabled ? "&aYes" : "&cNo";
  }

  private static ItemStack button(Material material, String name, String... lore) {
    ItemStack item = new ItemStack(material);
    ItemMeta meta = item.getItemMeta();
    meta.displayName(MM(name));
    if (lore.length > 0) meta.lore(MM(List.of(lore)));
    item.setItemMeta(meta);
    return item;
  }

  @EventHandler
  public void onInventoryClick(InventoryClickEvent event) {
    if (!(event.getWhoClicked() instanceof Player player)) return;
    InventoryHolder holder = event.getInventory().getHolder();
    if (!(holder instanceof MenuHolder)) return;
    event.setCancelled(true);
    if (!requirePermission(player)) return;
    if (event.getClickedInventory() != event.getView().getTopInventory()) return;

    int slot = event.getRawSlot();
    if (holder instanceof ListHolder list) handleListClick(player, list, slot);
    else if (holder instanceof ShopHolder shop) handleShopClick(player, shop, slot);
    else if (holder instanceof ItemHolder item) handleItemClick(player, item, slot);
  }

  @EventHandler
  public void onInventoryDrag(InventoryDragEvent event) {
    if (event.getInventory().getHolder() instanceof MenuHolder) event.setCancelled(true);
  }

  private static void handleListClick(Player player, ListHolder list, int slot) {
    switch (slot) {
      case 36 -> { if (list.page > 0) openList(player, list.page - 1); }
      case 41 -> { if ((list.page + 1) * PAGE_SIZE < getShops().size()) openList(player, list.page + 1); }
      case 44 -> startChat(player, new Session(Mode.CREATE_SHOP, null, null),
        "&eEnter a shop ID using letters, numbers, underscores, or hyphens.");
      default -> {
        ShopRef shop = list.slotToShop.get(slot);
        if (shop != null) openShop(player, shop, 0);
      }
    }
  }

  private static void handleShopClick(Player player, ShopHolder holder, int slot) {
    if (slot != 53) pendingDelete.remove(player.getUniqueId());
    ShopRef shop = holder.shop;
    switch (slot) {
      case 45 -> startChat(player, new Session(Mode.SET_NPC_NAME, shop, null), "&eEnter the NPC name that opens this shop.");
      case 46 -> startChat(player, new Session(Mode.SET_TITLE, shop, null), "&eEnter the shop GUI title.");
      case 47 -> startChat(player, new Session(Mode.ADD_ITEM, shop, null),
        "&eEnter entryId:item:amount:buyPrice:sellPrice. Example: diamond:material/DIAMOND:1:250:-1");
      case 48 -> openList(player, 0);
      case 50 -> { if (holder.page > 0) openShop(player, shop, holder.page - 1); }
      case 52 -> {
        int itemCount = getItemIds(shop).size();
        if ((holder.page + 1) * PAGE_SIZE < itemCount) openShop(player, shop, holder.page + 1);
      }
      case 53 -> deleteShop(player, shop);
      default -> {
        String itemId = holder.slotToItem.get(slot);
        if (itemId != null) openItem(player, shop, itemId, holder.page);
      }
    }
  }

  private static void handleItemClick(Player player, ItemHolder holder, int slot) {
    if (slot != 44) pendingDelete.remove(player.getUniqueId());
    ConfigurationSection section = shopSection(holder.shop);
    ConfigurationSection item = section == null
      ? null
      : section.getConfigurationSection("items." + holder.itemId);
    if (item == null) {
      openShop(player, holder.shop, holder.shopPage);
      return;
    }

    switch (slot) {
      case 20 -> startChat(player, new Session(Mode.SET_ITEM_DEFINITION, holder.shop, holder.itemId),
        "&eEnter material/NAME or custom/ID. Example: material/DIAMOND");
      case 22 -> startChat(player, new Session(Mode.SET_ITEM_AMOUNT, holder.shop, holder.itemId), "&eEnter an item amount from 1 to " + MAX_ITEM_AMOUNT + ".");
      case 24 -> startChat(player, new Session(Mode.SET_BUY_PRICE, holder.shop, holder.itemId), "&eEnter a buy price (0 or more), or -1 to disable buying.");
      case 30 -> startChat(player, new Session(Mode.SET_SELL_PRICE, holder.shop, holder.itemId), "&eEnter a sell price (0 or more), or -1 to disable selling.");
      case 32 -> toggleEnabled(player, holder, item, "buy");
      case 34 -> toggleEnabled(player, holder, item, "sell");
      case 40 -> openShop(player, holder.shop, holder.shopPage);
      case 44 -> deleteItem(player, holder.shop, holder.itemId, holder.shopPage);
      default -> { }
    }
  }

  private static void toggleEnabled(Player player, ItemHolder holder, ConfigurationSection item, String type) {
    String enabledKey = type + "-enabled";
    String priceKey = type + "-price";
    boolean enabled = isTradeEnabled(item, type);
    if (!enabled && item.getInt(priceKey, -1) < 0) {
      player.sendMessage(MM("&cSet a non-negative " + type + " price before enabling it."));
      openItem(player, holder.shop, holder.itemId, holder.shopPage);
      return;
    }
    item.set(enabledKey, !enabled);
    yamlManager.getInstance().saveData();
    openItem(player, holder.shop, holder.itemId, holder.shopPage);
  }

  private static void deleteShop(Player player, ShopRef shop) {
    DeleteRef deletion = new DeleteRef(shop, null);
    if (deletion.equals(pendingDelete.put(player.getUniqueId(), deletion))) {
      shop.config().set(shop.id(), null);
      pendingDelete.remove(player.getUniqueId());
      yamlManager.getInstance().saveData();
      player.sendMessage(MM("&aDeleted shop &f" + shop.id() + "&a."));
      openList(player, 0);
    } else {
      player.sendMessage(MM("&cClick delete again to permanently remove shop &f" + shop.id() + "&c."));
    }
  }

  private static void deleteItem(Player player, ShopRef shop, String itemId, int shopPage) {
    DeleteRef deletion = new DeleteRef(shop, itemId);
    if (deletion.equals(pendingDelete.put(player.getUniqueId(), deletion))) {
      ConfigurationSection section = shopSection(shop);
      if (section != null) section.set("items." + itemId, null);
      pendingDelete.remove(player.getUniqueId());
      yamlManager.getInstance().saveData();
      player.sendMessage(MM("&aDeleted shop item &f" + itemId + "&a."));
      openShop(player, shop, shopPage);
    } else {
      player.sendMessage(MM("&cClick delete again to permanently remove item &f" + itemId + "&c."));
    }
  }

  private static void startChat(Player player, Session session, String prompt) {
    sessions.put(player.getUniqueId(), session);
    player.closeInventory();
    player.sendMessage(MM(prompt));
    player.sendMessage(MM("&7Type &ccancel&7 to return without making changes."));
  }

  @EventHandler
  public void onChat(AsyncChatEvent event) {
    Player player = event.getPlayer();
    if (!sessions.containsKey(player.getUniqueId())) return;
    event.setCancelled(true);
    String input = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
    Bukkit.getScheduler().runTask(RPGCraft.getPlugin(), () -> handleChatInput(player, input));
  }

  private static void handleChatInput(Player player, String input) {
    Session session = sessions.remove(player.getUniqueId());
    if (session == null) return;
    if (!requirePermission(player)) return;
    if (input.equalsIgnoreCase("cancel")) {
      returnToMenu(player, session);
      return;
    }

    if (session.mode() == Mode.CREATE_SHOP) {
      createShop(player, input);
      return;
    }

    ConfigurationSection shop = shopSection(session.shop());
    if (shop == null) {
      player.sendMessage(MM("&cThat shop no longer exists."));
      openList(player, 0);
      return;
    }

    switch (session.mode()) {
      case SET_NPC_NAME -> updateTextField(player, session, shop, "npc-name", input, 64);
      case SET_TITLE -> updateTextField(player, session, shop, "title", input, 128);
      case ADD_ITEM -> addItem(player, session.shop(), shop, input);
      case SET_ITEM_DEFINITION -> updateItemDefinition(player, session, input);
      case SET_ITEM_AMOUNT -> updateItemAmount(player, session, input);
      case SET_BUY_PRICE -> updateItemPrice(player, session, input, "buy");
      case SET_SELL_PRICE -> updateItemPrice(player, session, input, "sell");
      default -> openShop(player, session.shop(), 0);
    }
  }

  private static void createShop(Player player, String id) {
    if (!isValidId(id)) {
      player.sendMessage(MM("&cInvalid shop ID. Use up to 32 letters, numbers, underscores, or hyphens."));
      openList(player, 0);
      return;
    }
    if (getShops().stream().anyMatch(shop -> shop.id().equalsIgnoreCase(id))) {
      player.sendMessage(MM("&cA shop with that ID already exists."));
      openList(player, 0);
      return;
    }

    List<YamlConfiguration> configs = RPGCraft.DBFileConfiguration.get("shops");
    if (configs == null || configs.isEmpty() || configs.getFirst() == null) {
      player.sendMessage(MM("&cShop storage is unavailable."));
      return;
    }
    YamlConfiguration config = configs.getFirst();
    ConfigurationSection section = config.createSection(id);
    section.set("npc-name", id);
    section.set("title", "&8" + id);
    section.createSection("items");
    yamlManager.getInstance().saveData();
    openShop(player, new ShopRef(config, id), 0);
  }

  private static void updateTextField(Player player, Session session, ConfigurationSection shop,
                                      String key, String input, int maxLength) {
    if (input.isBlank() || input.length() > maxLength) {
      player.sendMessage(MM("&cValue must contain 1 to " + maxLength + " characters."));
      openShop(player, session.shop(), 0);
      return;
    }
    shop.set(key, input);
    yamlManager.getInstance().saveData();
    openShop(player, session.shop(), 0);
  }

  private static void addItem(Player player, ShopRef shop, ConfigurationSection shopSection, String input) {
    List<String> itemIds = getItemIds(shop);
    if (itemIds.size() >= MAX_SHOP_ITEMS) {
      player.sendMessage(MM("&cA shop can contain at most " + MAX_SHOP_ITEMS + " items."));
      openShop(player, shop, Math.max(0, (itemIds.size() - 1) / PAGE_SIZE));
      return;
    }

    String[] values = input.split(":", -1);
    if (values.length != 5) {
      player.sendMessage(MM("&cUse entryId:item:amount:buyPrice:sellPrice, e.g. diamond:material/DIAMOND:1:250:-1."));
      openShop(player, shop, 0);
      return;
    }

    String itemId = values[0].trim();
    ItemDefinition definition = parseItemDefinition(values[1].trim());
    Integer amount = parseInteger(values[2]);
    Integer buyPrice = parseInteger(values[3]);
    Integer sellPrice = parseInteger(values[4]);
    ConfigurationSection items = shopSection.getConfigurationSection("items");
    if (items == null) items = shopSection.createSection("items");
    if (!isValidId(itemId) || items.contains(itemId)) {
      player.sendMessage(MM("&cInvalid item ID or an item with that ID already exists."));
      openShop(player, shop, 0);
      return;
    }
    if (definition == null || amount == null || buyPrice == null || sellPrice == null
      || amount < 1 || amount > MAX_ITEM_AMOUNT || buyPrice < -1 || sellPrice < -1) {
      player.sendMessage(MM("&cUse a valid item, amount 1-" + MAX_ITEM_AMOUNT + ", and prices of -1 or more."));
      openShop(player, shop, 0);
      return;
    }

    ConfigurationSection item = items.createSection(itemId);
    applyItemDefinition(item, definition);
    item.set("amount", amount);
    item.set("buy-price", buyPrice);
    item.set("buy-enabled", buyPrice >= 0);
    item.set("sell-price", sellPrice);
    item.set("sell-enabled", sellPrice >= 0);
    yamlManager.getInstance().saveData();
    openShop(player, shop, Math.max(0, itemIds.size() / PAGE_SIZE));
  }

  private static void updateItemDefinition(Player player, Session session, String input) {
    ConfigurationSection item = getItemSection(session.shop(), session.itemId());
    ItemDefinition definition = parseItemDefinition(input.trim());
    if (item == null) {
      openShop(player, session.shop(), 0);
      return;
    }
    if (definition == null) {
      player.sendMessage(MM("&cUse a valid item ID, such as material/DIAMOND or custom/woodenSword."));
      openItem(player, session.shop(), session.itemId(), 0);
      return;
    }
    applyItemDefinition(item, definition);
    yamlManager.getInstance().saveData();
    openItem(player, session.shop(), session.itemId(), 0);
  }

  private static void updateItemAmount(Player player, Session session, String input) {
    Integer amount = parseInteger(input);
    ConfigurationSection item = getItemSection(session.shop(), session.itemId());
    if (item == null) {
      openShop(player, session.shop(), 0);
      return;
    }
    if (amount == null || amount < 1 || amount > MAX_ITEM_AMOUNT) {
      player.sendMessage(MM("&cAmount must be a whole number from 1 to " + MAX_ITEM_AMOUNT + "."));
      openItem(player, session.shop(), session.itemId(), 0);
      return;
    }
    item.set("amount", amount);
    yamlManager.getInstance().saveData();
    openItem(player, session.shop(), session.itemId(), 0);
  }

  private static void updateItemPrice(Player player, Session session, String input, String type) {
    Integer price = parseInteger(input);
    ConfigurationSection item = getItemSection(session.shop(), session.itemId());
    if (item == null) {
      openShop(player, session.shop(), 0);
      return;
    }
    if (price == null || price < -1) {
      player.sendMessage(MM("&cPrice must be a whole number of -1 or more."));
      openItem(player, session.shop(), session.itemId(), 0);
      return;
    }
    item.set(type + "-price", price);
    item.set(type + "-enabled", price >= 0);
    yamlManager.getInstance().saveData();
    openItem(player, session.shop(), session.itemId(), 0);
  }

  private static ConfigurationSection getItemSection(ShopRef shop, String itemId) {
    ConfigurationSection section = shopSection(shop);
    return section == null ? null : section.getConfigurationSection("items." + itemId);
  }

  private static void applyItemDefinition(ConfigurationSection section, ItemDefinition definition) {
    section.set("custom-item", definition.custom() ? definition.value() : null);
    section.set("material", definition.custom() ? null : definition.value());
  }

  private static ItemDefinition parseItemDefinition(String input) {
    if (input == null || input.isBlank()) return null;
    String value = input.trim();
    if (value.regionMatches(true, 0, "custom/", 0, 7)) {
      String id = value.substring(7).trim();
      return isCustomItem(id) ? new ItemDefinition(true, id) : null;
    }
    if (value.regionMatches(true, 0, "material/", 0, 9)) {
      return materialDefinition(value.substring(9));
    }

    ItemDefinition material = materialDefinition(value);
    if (material != null) return material;
    return isCustomItem(value) ? new ItemDefinition(true, value) : null;
  }

  private static ItemDefinition materialDefinition(String input) {
    Material material = Material.matchMaterial(input.trim());
    if (material == null || !material.isItem() || material.isAir()) return null;
    return new ItemDefinition(false, material.name());
  }

  private static boolean isCustomItem(String id) {
    if (id == null || id.isBlank()) return false;
    List<YamlConfiguration> configs = RPGCraft.DBFileConfiguration.get("itemDB");
    if (configs == null) return false;
    for (YamlConfiguration config : configs) {
      if (config != null && config.contains(id + ".ItemID")) return true;
    }
    return false;
  }

  private static Integer parseInteger(String value) {
    try {
      return Integer.parseInt(value.trim());
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private static boolean isValidId(String id) {
    return id != null && id.length() <= 32 && id.matches("[A-Za-z0-9_-]+");
  }

  private static void returnToMenu(Player player, Session session) {
    if (session.mode() == Mode.SET_ITEM_DEFINITION || session.mode() == Mode.SET_ITEM_AMOUNT
      || session.mode() == Mode.SET_BUY_PRICE || session.mode() == Mode.SET_SELL_PRICE) {
      openItem(player, session.shop(), session.itemId(), 0);
    } else if (session.shop() != null) {
      openShop(player, session.shop(), 0);
    } else {
      openList(player, 0);
    }
  }

  private static boolean requirePermission(Player player) {
    if (player.hasPermission("rpgcraft.shopEdit")) return true;
    sessions.remove(player.getUniqueId());
    pendingDelete.remove(player.getUniqueId());
    player.closeInventory();
    player.sendMessage(MM("&cYou don't have permission to edit shops."));
    return false;
  }

  @EventHandler
  public void onPlayerQuit(PlayerQuitEvent event) {
    UUID playerId = event.getPlayer().getUniqueId();
    sessions.remove(playerId);
    pendingDelete.remove(playerId);
  }
}