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
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static io.RPGCraft.FableCraft.RPGCraft.MM;

public class SpellEditor implements Listener {

  private static final int PAGE_SIZE = 36;
  private static final Set<String> EFFECT_TYPES = Set.of(
    "damage", "particle", "fire", "glow", "attribute", "summon", "potion", "sound", "knockback"
  );

  private enum Mode { CREATE_SPELL, SET_SPELL_FIELD, ADD_EFFECT, SET_EFFECT_FIELD, ADD_EFFECT_FIELD }

  private record SpellRef(YamlConfiguration config, String id) {}
  private record Session(Mode mode, SpellRef spell, String effectId, String field) {}
  private record DeleteRef(SpellRef spell, String effectId) {}

  private abstract static class MenuHolder implements InventoryHolder {
    Inventory inventory;
    @Override public @NotNull Inventory getInventory() { return inventory; }
  }

  private static final class ListHolder extends MenuHolder {
    final int page;
    final Map<Integer, SpellRef> slotToSpell = new HashMap<>();
    ListHolder(int page) { this.page = page; }
  }

  private static final class SpellHolder extends MenuHolder {
    final SpellRef spell;
    final int page;
    final Map<Integer, String> slotToEffect = new HashMap<>();
    SpellHolder(SpellRef spell, int page) {
      this.spell = spell;
      this.page = page;
    }
  }

  private static final class EffectHolder extends MenuHolder {
    final SpellRef spell;
    final String effectId;
    final int page;
    final Map<Integer, String> slotToField = new HashMap<>();
    EffectHolder(SpellRef spell, String effectId, int page) {
      this.spell = spell;
      this.effectId = effectId;
      this.page = page;
    }
  }

  private static final Map<UUID, Session> sessions = new ConcurrentHashMap<>();
  private static final Map<UUID, DeleteRef> pendingDelete = new ConcurrentHashMap<>();

  public static void openSpells(Player player) {
    if (!requirePermission(player)) return;
    sessions.remove(player.getUniqueId());
    pendingDelete.remove(player.getUniqueId());
    openList(player, 0);
  }

  private static List<SpellRef> getSpells() {
    List<SpellRef> spells = new ArrayList<>();
    List<YamlConfiguration> configs = RPGCraft.DBFileConfiguration.get("spells");
    if (configs == null) return spells;

    for (YamlConfiguration config : configs) {
      for (String id : config.getKeys(false)) {
        if (config.isConfigurationSection(id)) spells.add(new SpellRef(config, id));
      }
    }
    spells.sort(Comparator.comparing(SpellRef::id, String.CASE_INSENSITIVE_ORDER));
    return spells;
  }

  private static ConfigurationSection spellSection(SpellRef spell) {
    return spell == null ? null : spell.config().getConfigurationSection(spell.id());
  }

  private static List<String> getEffects(SpellRef spell) {
    ConfigurationSection section = spellSection(spell);
    ConfigurationSection effects = section == null ? null : section.getConfigurationSection("effects");
    if (effects == null) return new ArrayList<>();
    return effects.getKeys(false).stream()
      .filter(effects::isConfigurationSection)
      .sorted(String.CASE_INSENSITIVE_ORDER)
      .toList();
  }

  private static void openList(Player player, int requestedPage) {
    if (!requirePermission(player)) return;
    List<SpellRef> spells = getSpells();
    int lastPage = Math.max(0, (spells.size() - 1) / PAGE_SIZE);
    int page = Math.max(0, Math.min(requestedPage, lastPage));
    ListHolder holder = new ListHolder(page);
    Inventory inventory = Bukkit.createInventory(holder, 45, Component.text("Spell Editor"));
    holder.inventory = inventory;

    for (int slot = 0; slot < PAGE_SIZE; slot++) {
      int index = page * PAGE_SIZE + slot;
      if (index >= spells.size()) break;
      SpellRef spell = spells.get(index);
      ConfigurationSection section = spellSection(spell);
      ItemStack item = button(Material.ENCHANTED_BOOK, "&d" + spell.id(),
        "&7Mana: " + section.get("manaCost", 0),
        "&7Cooldown: " + section.get("cooldown", 0) + " ticks",
        "&7Effects: " + getEffects(spell).size(),
        "&eClick to edit");
      inventory.setItem(slot, item);
      holder.slotToSpell.put(slot, spell);
    }

    int pageCount = lastPage + 1;
    inventory.setItem(36, button(Material.ARROW, "&aPrevious page", "&7Page " + (page + 1) + "/" + pageCount));
    inventory.setItem(40, button(Material.PAPER, "&fSpells", "&7" + spells.size() + " spell(s)"));
    inventory.setItem(41, button(Material.ARROW, "&aNext page", "&7Page " + (page + 1) + "/" + pageCount));
    inventory.setItem(44, button(Material.EMERALD, "&aCreate spell", "&7Enter a new spell ID in chat"));
    player.openInventory(inventory);
  }

  private static void openSpell(Player player, SpellRef spell, int requestedPage) {
    if (!requirePermission(player)) return;
    ConfigurationSection section = spellSection(spell);
    if (section == null) {
      player.sendMessage(MM("&cThat spell no longer exists."));
      openList(player, 0);
      return;
    }

    List<String> effects = getEffects(spell);
    int lastPage = Math.max(0, (effects.size() - 1) / PAGE_SIZE);
    int page = Math.max(0, Math.min(requestedPage, lastPage));
    SpellHolder holder = new SpellHolder(spell, page);
    Inventory inventory = Bukkit.createInventory(holder, 54, Component.text("Spell: " + spell.id()));
    holder.inventory = inventory;

    for (int slot = 0; slot < PAGE_SIZE; slot++) {
      int index = page * PAGE_SIZE + slot;
      if (index >= effects.size()) break;
      String effectId = effects.get(index);
      ConfigurationSection effect = section.getConfigurationSection("effects." + effectId);
      String type = effect.getString("type", "unknown");
      inventory.setItem(slot, button(effectIcon(type), "&f" + effectId,
        "&7Type: " + type,
        "&eClick to edit effect"));
      holder.slotToEffect.put(slot, effectId);
    }

    int pageCount = lastPage + 1;
    inventory.setItem(45, button(Material.ARROW, "&eBack to spells"));
    inventory.setItem(46, button(Material.GOLD_NUGGET, "&aMana cost: " + section.get("manaCost", 0), "&7Click to change"));
    inventory.setItem(47, button(Material.CLOCK, "&aCooldown: " + section.get("cooldown", 0) + " ticks", "&7Click to change"));
    inventory.setItem(48, button(Material.NOTE_BLOCK, "&aCast sound: " + section.getString("castSound", "none"), "&7Click to change or type remove"));
    inventory.setItem(49, button(Material.PAPER, "&fSpell: " + spell.id(), "&7Select an effect to edit its fields"));
    inventory.setItem(50, button(Material.ARROW, "&aPrevious page", "&7Page " + (page + 1) + "/" + pageCount));
    inventory.setItem(51, button(Material.EMERALD, "&aAdd effect", "&7Enter effect ID and type in chat", "&7Example: fireDamage:damage"));
    inventory.setItem(52, button(Material.ARROW, "&aNext page", "&7Page " + (page + 1) + "/" + pageCount));
    inventory.setItem(53, button(Material.BARRIER, "&cDelete spell", "&cClick twice to confirm"));
    player.openInventory(inventory);
  }

  private static void openEffect(Player player, SpellRef spell, String effectId, int requestedPage) {
    if (!requirePermission(player)) return;
    ConfigurationSection spellSection = spellSection(spell);
    ConfigurationSection effect = spellSection == null
      ? null
      : spellSection.getConfigurationSection("effects." + effectId);
    if (effect == null) {
      player.sendMessage(MM("&cThat spell effect no longer exists."));
      openSpell(player, spell, 0);
      return;
    }

    List<String> fields = effect.getKeys(false).stream()
      .filter(key -> !(effect.get(key) instanceof ConfigurationSection))
      .sorted(String.CASE_INSENSITIVE_ORDER)
      .toList();
    int lastPage = Math.max(0, (fields.size() - 1) / PAGE_SIZE);
    int page = Math.max(0, Math.min(requestedPage, lastPage));
    EffectHolder holder = new EffectHolder(spell, effectId, page);
    Inventory inventory = Bukkit.createInventory(holder, 54,
      Component.text("Effect: " + effectId + " (" + effect.getString("type", "unknown") + ")"));
    holder.inventory = inventory;

    for (int slot = 0; slot < PAGE_SIZE; slot++) {
      int index = page * PAGE_SIZE + slot;
      if (index >= fields.size()) break;
      String field = fields.get(index);
      inventory.setItem(slot, button(Material.PAPER, "&f" + field,
        "&7Value: " + String.valueOf(effect.get(field)),
        "&eClick to edit (type remove to delete)"));
      holder.slotToField.put(slot, field);
    }

    int pageCount = lastPage + 1;
    inventory.setItem(45, button(Material.ARROW, "&eBack to spell"));
    inventory.setItem(46, button(Material.EMERALD, "&aAdd property", "&7Enter key=value in chat"));
    inventory.setItem(48, button(Material.ARROW, "&aPrevious page", "&7Page " + (page + 1) + "/" + pageCount));
    inventory.setItem(49, button(Material.PAPER, "&fEffect: " + effectId,
      "&7Type: " + effect.getString("type", "unknown"),
      "&7Properties: " + fields.size()));
    inventory.setItem(50, button(Material.ARROW, "&aNext page", "&7Page " + (page + 1) + "/" + pageCount));
    inventory.setItem(53, button(Material.BARRIER, "&cDelete effect", "&cClick twice to confirm"));
    player.openInventory(inventory);
  }

  private static Material effectIcon(String type) {
    return switch (type.toLowerCase(Locale.ROOT)) {
      case "damage" -> Material.IRON_SWORD;
      case "particle" -> Material.FIREWORK_STAR;
      case "fire" -> Material.FLINT_AND_STEEL;
      case "glow" -> Material.GLOWSTONE_DUST;
      case "attribute" -> Material.POTION;
      case "summon" -> Material.ZOMBIE_HEAD;
      case "potion" -> Material.SPLASH_POTION;
      case "sound" -> Material.NOTE_BLOCK;
      case "knockback" -> Material.PISTON;
      default -> Material.BOOK;
    };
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
  void onInventoryClick(InventoryClickEvent event) {
    if (!(event.getWhoClicked() instanceof Player player)) return;
    InventoryHolder holder = event.getInventory().getHolder();
    if (!(holder instanceof MenuHolder)) return;
    event.setCancelled(true);
    if (!requirePermission(player)) return;
    if (event.getClickedInventory() != event.getView().getTopInventory()) return;

    int slot = event.getRawSlot();
    if (holder instanceof ListHolder list) handleListClick(player, list, slot);
    else if (holder instanceof SpellHolder spell) handleSpellClick(player, spell, slot);
    else if (holder instanceof EffectHolder effect) handleEffectClick(player, effect, slot);
  }

  @EventHandler
  void onInventoryDrag(InventoryDragEvent event) {
    if (event.getInventory().getHolder() instanceof MenuHolder) event.setCancelled(true);
  }

  private static void handleListClick(Player player, ListHolder list, int slot) {
    switch (slot) {
      case 36 -> { if (list.page > 0) openList(player, list.page - 1); }
      case 41 -> { if ((list.page + 1) * PAGE_SIZE < getSpells().size()) openList(player, list.page + 1); }
      case 44 -> startChat(player, new Session(Mode.CREATE_SPELL, null, null, null),
        "&eEnter a spell ID using letters, numbers, underscores, or hyphens.");
      default -> {
        SpellRef spell = list.slotToSpell.get(slot);
        if (spell != null) openSpell(player, spell, 0);
      }
    }
  }

  private static void handleSpellClick(Player player, SpellHolder holder, int slot) {
    if (slot != 53) pendingDelete.remove(player.getUniqueId());
    switch (slot) {
      case 45 -> openList(player, 0);
      case 46 -> startChat(player, new Session(Mode.SET_SPELL_FIELD, holder.spell, null, "manaCost"),
        "&eEnter a non-negative mana cost.");
      case 47 -> startChat(player, new Session(Mode.SET_SPELL_FIELD, holder.spell, null, "cooldown"),
        "&eEnter a non-negative cooldown in ticks.");
      case 48 -> startChat(player, new Session(Mode.SET_SPELL_FIELD, holder.spell, null, "castSound"),
        "&eEnter a sound name, or type remove to clear the cast sound.");
      case 50 -> { if (holder.page > 0) openSpell(player, holder.spell, holder.page - 1); }
      case 51 -> startChat(player, new Session(Mode.ADD_EFFECT, holder.spell, null, null),
        "&eEnter effect as id:type. Types: damage, particle, fire, glow, attribute, summon, potion, sound, knockback.");
      case 52 -> {
        int effectCount = getEffects(holder.spell).size();
        if ((holder.page + 1) * PAGE_SIZE < effectCount) openSpell(player, holder.spell, holder.page + 1);
      }
      case 53 -> deleteSpell(player, holder.spell);
      default -> {
        String effectId = holder.slotToEffect.get(slot);
        if (effectId != null) openEffect(player, holder.spell, effectId, 0);
      }
    }
  }

  private static void handleEffectClick(Player player, EffectHolder holder, int slot) {
    if (slot != 53) pendingDelete.remove(player.getUniqueId());
    switch (slot) {
      case 45 -> openSpell(player, holder.spell, 0);
      case 46 -> startChat(player, new Session(Mode.ADD_EFFECT_FIELD, holder.spell, holder.effectId, null),
        "&eEnter a property as key=value. Use type=damage, particle, fire, glow, attribute, summon, potion, sound, or knockback to change the effect type.");
      case 48 -> { if (holder.page > 0) openEffect(player, holder.spell, holder.effectId, holder.page - 1); }
      case 50 -> {
        ConfigurationSection effect = getEffectSection(holder.spell, holder.effectId);
        if (effect == null) return;
        long fieldCount = effect.getKeys(false).stream()
          .filter(key -> !(effect.get(key) instanceof ConfigurationSection)).count();
        if ((holder.page + 1) * PAGE_SIZE < fieldCount) openEffect(player, holder.spell, holder.effectId, holder.page + 1);
      }
      case 53 -> deleteEffect(player, holder.spell, holder.effectId);
      default -> {
        String field = holder.slotToField.get(slot);
        if (field != null) startChat(player,
          new Session(Mode.SET_EFFECT_FIELD, holder.spell, holder.effectId, field),
          "&eEnter a new value for &f" + field + "&e, or type remove to delete it.");
      }
    }
  }

  private static ConfigurationSection getEffectSection(SpellRef spell, String effectId) {
    ConfigurationSection section = spellSection(spell);
    return section == null ? null : section.getConfigurationSection("effects." + effectId);
  }

  private static void deleteSpell(Player player, SpellRef spell) {
    DeleteRef deletion = new DeleteRef(spell, null);
    if (deletion.equals(pendingDelete.put(player.getUniqueId(), deletion))) {
      spell.config().set(spell.id(), null);
      yamlManager.getInstance().saveData();
      pendingDelete.remove(player.getUniqueId());
      player.sendMessage(MM("&aDeleted spell &f" + spell.id() + "&a."));
      openList(player, 0);
    } else {
      player.sendMessage(MM("&cClick delete again to permanently remove spell &f" + spell.id() + "&c."));
    }
  }

  private static void deleteEffect(Player player, SpellRef spell, String effectId) {
    DeleteRef deletion = new DeleteRef(spell, effectId);
    if (deletion.equals(pendingDelete.put(player.getUniqueId(), deletion))) {
      ConfigurationSection section = spellSection(spell);
      if (section != null) section.set("effects." + effectId, null);
      yamlManager.getInstance().saveData();
      pendingDelete.remove(player.getUniqueId());
      player.sendMessage(MM("&aDeleted effect &f" + effectId + "&a."));
      openSpell(player, spell, 0);
    } else {
      player.sendMessage(MM("&cClick delete again to permanently remove effect &f" + effectId + "&c."));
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
    if (!sessions.containsKey(player.getUniqueId())) return;
    event.setCancelled(true);
    String message = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
    Bukkit.getScheduler().runTask(RPGCraft.getPlugin(), () -> handleChatInput(player, message));
  }

  private static void handleChatInput(Player player, String input) {
    Session session = sessions.remove(player.getUniqueId());
    if (session == null) return;
    if (!requirePermission(player)) return;
    if (input.equalsIgnoreCase("cancel")) {
      returnToMenu(player, session);
      return;
    }

    if (session.mode() == Mode.CREATE_SPELL) {
      createSpell(player, input);
      return;
    }

    ConfigurationSection spell = spellSection(session.spell());
    if (spell == null) {
      player.sendMessage(MM("&cThat spell no longer exists."));
      openList(player, 0);
      return;
    }

    switch (session.mode()) {
      case SET_SPELL_FIELD -> updateSpellField(player, session, spell, input);
      case ADD_EFFECT -> createEffect(player, session.spell(), input);
      case SET_EFFECT_FIELD -> updateEffectField(player, session, input);
      case ADD_EFFECT_FIELD -> addEffectField(player, session, input);
      default -> openSpell(player, session.spell(), 0);
    }
  }

  private static void createSpell(Player player, String id) {
    if (id.length() > 32 || !id.matches("[A-Za-z0-9_-]+")) {
      player.sendMessage(MM("&cInvalid ID. Use up to 32 letters, numbers, underscores, or hyphens."));
      openList(player, 0);
      return;
    }
    if (getSpells().stream().anyMatch(spell -> spell.id().equalsIgnoreCase(id))) {
      player.sendMessage(MM("&cA spell with that ID already exists."));
      openList(player, 0);
      return;
    }

    List<YamlConfiguration> configs = RPGCraft.DBFileConfiguration.get("spells");
    if (configs == null || configs.isEmpty()) {
      player.sendMessage(MM("&cSpell storage is unavailable."));
      return;
    }
    YamlConfiguration config = configs.getFirst();
    ConfigurationSection section = config.createSection(id);
    section.set("manaCost", 0.0);
    section.set("cooldown", 0);
    section.createSection("effects");
    yamlManager.getInstance().saveData();
    openSpell(player, new SpellRef(config, id), 0);
  }

  private static void updateSpellField(Player player, Session session, ConfigurationSection spell, String input) {
    String field = session.field();
    if (field.equals("manaCost")) {
      double value;
      try {
        value = Double.parseDouble(input);
      } catch (NumberFormatException ex) {
        player.sendMessage(MM("&cMana cost must be a number."));
        openSpell(player, session.spell(), 0);
        return;
      }
      if (!Double.isFinite(value) || value < 0) {
        player.sendMessage(MM("&cMana cost must be a finite, non-negative number."));
        openSpell(player, session.spell(), 0);
        return;
      }
      spell.set(field, value);
    } else if (field.equals("cooldown")) {
      int value;
      try {
        value = Integer.parseInt(input);
      } catch (NumberFormatException ex) {
        player.sendMessage(MM("&cCooldown must be a whole number."));
        openSpell(player, session.spell(), 0);
        return;
      }
      if (value < 0) {
        player.sendMessage(MM("&cCooldown must not be negative."));
        openSpell(player, session.spell(), 0);
        return;
      }
      spell.set(field, value);
    } else if (field.equals("castSound")) {
      if (input.equalsIgnoreCase("remove")) spell.set(field, null);
      else if (input.isBlank()) {
        player.sendMessage(MM("&cSound cannot be empty."));
        openSpell(player, session.spell(), 0);
        return;
      } else spell.set(field, input.toUpperCase(Locale.ROOT));
    }
    yamlManager.getInstance().saveData();
    openSpell(player, session.spell(), 0);
  }

  private static void createEffect(Player player, SpellRef spell, String input) {
    String[] parts = input.split(":", 2);
    if (parts.length != 2 || parts[0].length() > 32 || !parts[0].matches("[A-Za-z0-9_-]+")) {
      player.sendMessage(MM("&cUse effectId:type, for example fireDamage:damage."));
      openSpell(player, spell, 0);
      return;
    }
    String effectId = parts[0];
    String type = parts[1].trim().toLowerCase(Locale.ROOT);
    if (!EFFECT_TYPES.contains(type)) {
      player.sendMessage(MM("&cUnknown effect type. Choose: " + String.join(", ", EFFECT_TYPES) + "."));
      openSpell(player, spell, 0);
      return;
    }

    ConfigurationSection section = spellSection(spell);
    if (section == null) {
      openList(player, 0);
      return;
    }
    ConfigurationSection effects = section.getConfigurationSection("effects");
    if (effects == null) effects = section.createSection("effects");
    if (effects.contains(effectId)) {
      player.sendMessage(MM("&cAn effect with that ID already exists in this spell."));
      openSpell(player, spell, 0);
      return;
    }

    ConfigurationSection effect = effects.createSection(effectId);
    effect.set("type", type);
    yamlManager.getInstance().saveData();
    openEffect(player, spell, effectId, 0);
  }

  private static void updateEffectField(Player player, Session session, String input) {
    ConfigurationSection effect = getEffectSection(session.spell(), session.effectId());
    if (effect == null) {
      openSpell(player, session.spell(), 0);
      return;
    }
    String field = session.field();
    if (input.equalsIgnoreCase("remove")) {
      if (field.equals("type")) {
        player.sendMessage(MM("&cAn effect must have a type."));
        openEffect(player, session.spell(), session.effectId(), 0);
        return;
      }
      effect.set(field, null);
    } else {
      try {
        Object value = parseEffectValue(field, input, effect.get(field), effect.getString("type", ""));
        if (field.equals("type") && !EFFECT_TYPES.contains(value.toString().toLowerCase(Locale.ROOT))) {
          throw new IllegalArgumentException("Unknown effect type");
        }
        effect.set(field, field.equals("type") ? value.toString().toLowerCase(Locale.ROOT) : value);
      } catch (IllegalArgumentException ex) {
        player.sendMessage(MM("&cInvalid value for &f" + field + "&c: " + ex.getMessage()));
        openEffect(player, session.spell(), session.effectId(), 0);
        return;
      }
    }
    yamlManager.getInstance().saveData();
    openEffect(player, session.spell(), session.effectId(), 0);
  }

  private static void addEffectField(Player player, Session session, String input) {
    int separator = input.indexOf('=');
    if (separator <= 0) {
      player.sendMessage(MM("&cUse key=value, for example amount=8.0."));
      openEffect(player, session.spell(), session.effectId(), 0);
      return;
    }
    String field = input.substring(0, separator).trim();
    String valueInput = input.substring(separator + 1).trim();
    if (field.length() > 32 || !field.matches("[A-Za-z0-9_-]+") || valueInput.isEmpty()) {
      player.sendMessage(MM("&cProperty keys must use letters, numbers, underscores, or hyphens; values cannot be empty."));
      openEffect(player, session.spell(), session.effectId(), 0);
      return;
    }
    ConfigurationSection effect = getEffectSection(session.spell(), session.effectId());
    if (effect == null) {
      openSpell(player, session.spell(), 0);
      return;
    }
    if (effect.contains(field)) {
      player.sendMessage(MM("&cThat property already exists. Click it to edit its value."));
      openEffect(player, session.spell(), session.effectId(), 0);
      return;
    }
    try {
      effect.set(field, parseEffectValue(field, valueInput, null, effect.getString("type", "")));
    } catch (IllegalArgumentException ex) {
      player.sendMessage(MM("&cInvalid value: " + ex.getMessage()));
      openEffect(player, session.spell(), session.effectId(), 0);
      return;
    }
    yamlManager.getInstance().saveData();
    openEffect(player, session.spell(), session.effectId(), 0);
  }

  static Object parseEffectValue(String field, String input, Object existing, String effectType) {
    if (field.equals("type")) return input.trim().toLowerCase(Locale.ROOT);
    if (existing instanceof Boolean || field.equals("ambient") || field.equals("particles")) {
      if (input.equalsIgnoreCase("true")) return true;
      if (input.equalsIgnoreCase("false")) return false;
      throw new IllegalArgumentException("use true or false");
    }

    boolean integer = field.equals("duration") || field.equals("amplifier")
      || (field.equals("amount") && (effectType.equalsIgnoreCase("particle") || effectType.equalsIgnoreCase("summon")));
    boolean decimal = field.equals("radius") || field.equals("damageOverTime") || field.equals("speed")
      || field.equals("offsetX") || field.equals("offsetY") || field.equals("offsetZ") || field.equals("ring")
      || field.equals("strength") || field.equals("height") || field.equals("amount")
      || field.equals("volume") || field.equals("pitch");

    if (integer) {
      try {
        return Integer.parseInt(input);
      } catch (NumberFormatException ex) {
        throw new IllegalArgumentException("use a whole number");
      }
    }
    if (decimal) {
      try {
        double value = Double.parseDouble(input);
        if (!Double.isFinite(value)) throw new IllegalArgumentException("number must be finite");
        return value;
      } catch (NumberFormatException ex) {
        throw new IllegalArgumentException("use a number");
      }
    }
    if (existing instanceof Integer) {
      try { return Integer.parseInt(input); }
      catch (NumberFormatException ex) { throw new IllegalArgumentException("use a whole number"); }
    }
    if (existing instanceof Long) {
      try { return Long.parseLong(input); }
      catch (NumberFormatException ex) { throw new IllegalArgumentException("use a whole number"); }
    }
    if (existing instanceof Double || existing instanceof Float) {
      try {
        double value = Double.parseDouble(input);
        if (!Double.isFinite(value)) throw new IllegalArgumentException("number must be finite");
        return value;
      } catch (NumberFormatException ex) {
        throw new IllegalArgumentException("use a number");
      }
    }
    if (input.equalsIgnoreCase("true") || input.equalsIgnoreCase("false")) return Boolean.parseBoolean(input);
    return input;
  }

  private static void returnToMenu(Player player, Session session) {
    if (session.mode() == Mode.CREATE_SPELL) {
      openList(player, 0);
    } else if (session.effectId() == null) {
      openSpell(player, session.spell(), 0);
    } else {
      openEffect(player, session.spell(), session.effectId(), 0);
    }
  }

  private static boolean requirePermission(Player player) {
    if (player.hasPermission("rpgcraft.spells")) return true;
    sessions.remove(player.getUniqueId());
    pendingDelete.remove(player.getUniqueId());
    player.closeInventory();
    player.sendMessage(MM("&cYou don't have permission to edit spells."));
    return false;
  }

  @EventHandler
  void onQuit(PlayerQuitEvent event) {
    UUID playerId = event.getPlayer().getUniqueId();
    sessions.remove(playerId);
    pendingDelete.remove(playerId);
  }
}