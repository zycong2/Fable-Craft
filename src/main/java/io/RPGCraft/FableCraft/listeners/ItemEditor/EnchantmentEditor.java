package io.RPGCraft.FableCraft.listeners.ItemEditor;

import io.RPGCraft.FableCraft.RPGCraft;
import io.RPGCraft.FableCraft.Utils.ChatInputManager;
import io.RPGCraft.FableCraft.Utils.GUI.GUI;
import io.RPGCraft.FableCraft.Utils.GUI.GUIItem;
import io.RPGCraft.FableCraft.core.CustomEnchantments;
import io.RPGCraft.FableCraft.core.YAML.yamlGetter;
import io.RPGCraft.FableCraft.core.YAML.yamlManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import static io.RPGCraft.FableCraft.RPGCraft.*;

/**
 * In-game editor for custom enchantments in the enchantments database folder.
 * Allows creating, editing, and deleting enchantment definitions via GUI.
 */
public class EnchantmentEditor {
  private static final Map<String, double[]> BUILT_IN_EFFECT_RANGES = Map.of(
    "healPercent", new double[]{0, 1},
    "speedBonus", new double[]{0, 10},
    "chance", new double[]{0, 1},
    "reflectedPercent", new double[]{0, 1},
    "threshold", new double[]{0, 1},
    "bonusDamage", new double[]{0, 1024}
  );

  // ------------------------------------------------------------------
  // Browser GUI — list all enchantments
  // ------------------------------------------------------------------

  public static GUI makeEnchantmentBrowser() {
    GUI gui = new GUI("&d&lEnchantment Editor", GUI.Rows.SIX).requirePermission("rpgcraft.enchantEdit");

    List<YamlConfiguration> files = RPGCraft.DBFileConfiguration.get("enchantments");
    if (files == null) return gui;

    int slot = 0;
    for (YamlConfiguration file : files) {
      if (file == null) continue;
      for (String id : file.getKeys(false)) {
        if (slot >= 50) break;

        String name = file.getString(id + ".name", id);
        Material icon = Material.matchMaterial(file.getString(id + ".icon", "ENCHANTED_BOOK"));
        if (icon == null) icon = Material.ENCHANTED_BOOK;

        List<String> lore = new ArrayList<>();
        lore.add("&7ID: &f" + id);
        lore.add("&7Name: " + name);
        lore.add("&7Icon: &f" + file.getString(id + ".icon", "ENCHANTED_BOOK"));
        lore.add("&7Max Level: &f" + file.getInt(id + ".maxLevel", 1));
        lore.add("&7Type: " + (file.getString(id + ".type", "normal").equalsIgnoreCase("treasure") ? "&cTreasure" : "&aNormal"));
        lore.add("");
        lore.add("&eLeft-click to edit");
        lore.add("&cRight-click to delete");

        final String fid = id;
        final YamlConfiguration ffile = file;
        gui.setItem(slot, new GUIItem(icon)
          .name(name)
          .lore(lore)
          .clickEvent(ce -> {
            if (ce.isLeftClick()) {
              openEnchantmentEditor(ce.player(), fid);
            } else if (ce.isRightClick()) {
              deleteEnchantment(ce.player(), fid, ffile);
            }
          }));
        slot++;
      }
    }

    // Create new button
    gui.setItem(45, new GUIItem(Material.LIME_DYE)
      .name("&a&lCreate New Enchantment")
      .lore("&7Click to create a new enchantment")
      .clickEvent(ce -> {
        ce.player().closeInventory();
        sendEditorMessage(ce.player(), "create.idPrompt", "&7Enter the ID for the new enchantment (letters, numbers, underscores only):");
        ChatInputManager.waitForNextMessage(ce.player(), "rpgcraft.enchantEdit", (pl, msg) -> {
          String newId = plaintext(msg).trim();
          if (newId.isEmpty() || !newId.matches("[A-Za-z0-9_\\-]+")) {
            sendEditorMessage(pl, "create.invalidId", "&cInvalid ID. Use only letters, numbers, '_' and '-'.");
            return;
          }
          // Check for duplicates
          for (YamlConfiguration f : RPGCraft.DBFileConfiguration.get("enchantments")) {
            if (f != null && f.contains(newId + ".name")) {
              sendEditorMessage(pl, "create.duplicate", "&cAn enchantment with that ID already exists.");
              return;
            }
          }
          yamlManager.getInstance().setEditing(true);
          yamlManager.getInstance().getDefaultDB("enchantments").set(newId + ".name", "&f" + newId);
          yamlManager.getInstance().saveData();
          CustomEnchantments.loadEnchantments();
          sendEditorMessage(pl, "create.success", "&aEnchantment created! Opening editor...");
          RPGCraft.wait(1, new BukkitRunnable() {
            @Override
            public void run() {
              openEnchantmentEditor(pl, newId);
            }
          });
        });
      }));

    // Reload button
    gui.setItem(49, new GUIItem(Material.BOOK)
      .name("&e&lReload Enchantments")
      .lore("&7Reload enchantments from disk")
      .clickEvent(ce -> {
        yamlManager.getInstance().setEditing(true);
        yamlManager.getInstance().loadData();
        CustomEnchantments.loadEnchantments();
        sendEditorMessage(ce.player(), "reload.success", "&aEnchantments reloaded!");
        ce.player().closeInventory();
        makeEnchantmentBrowser().open(ce.player());
      }));

    // Close button
    gui.setItem(53, new GUIItem(Material.BARRIER)
      .name("&cClose Menu")
      .clickEvent(ce -> ce.player().closeInventory()));

    return gui;
  }

  // ------------------------------------------------------------------
  // Editor GUI — edit a single enchantment
  // ------------------------------------------------------------------

  public static void openEnchantmentEditor(Player p, String id) {
    if (!p.hasPermission("rpgcraft.enchantEdit")) {
      sendEditorMessage(p, "noPermission", "&cYou don't have permission to edit enchantments.");
      return;
    }
    YamlConfiguration file = findEnchantmentFile(id);
    if (file == null) {
      sendEditorMessage(p, "notFound", "&cEnchantment not found!");
      return;
    }

    GUI gui = new GUI("&eEdit: " + file.getString(id + ".name", id), GUI.Rows.FIVE)
      .requirePermission("rpgcraft.enchantEdit");

    // Preview
    Material icon = Material.matchMaterial(file.getString(id + ".icon", "ENCHANTED_BOOK"));
    if (icon == null) icon = Material.ENCHANTED_BOOK;
    String name = file.getString(id + ".name", id);
    String desc = file.getString(id + ".description", "&7No description");

    gui.setItem(4, new GUIItem(icon)
      .name(name)
      .lore(Colorize(desc)));

    // Row 1: Basic properties
    gui.setItem(9, button("&aDisplay Name", Material.NAME_TAG, "Rename the enchantment.",
      player -> startInput(player, "input.namePrompt", "Enter the display name (color codes allowed):", id, n -> "name",
        (pl, key, in) -> setAndReopen(pl, key, "name", deMM(in), "Display name"))));

    gui.setItem(10, button("&dDescription", Material.BOOK, "Set the description.",
      player -> startInput(player, "input.descriptionPrompt", "Enter the description (color codes allowed):", id, n -> "description",
        (pl, key, in) -> setAndReopen(pl, key, "description", deMM(in), "Description"))));

    gui.setItem(11, button("&bMax Level", Material.EXPERIENCE_BOTTLE, "Set the maximum level.",
      player -> startInput(player, "input.maxLevelPrompt", "Enter the max level (1-10):", id, n -> "maxLevel",
        (pl, key, in) -> {
          try {
            int val = Integer.parseInt(plaintext(in).trim());
            val = Math.max(1, Math.min(10, val));
            setAndReopen(pl, key, "maxLevel", val, "Max level");
          } catch (NumberFormatException e) {
            sendEditorMessage(pl, "invalidNumber", "&cInvalid number!");
          }
        })));

    gui.setItem(12, button("&6Icon", Material.ENCHANTED_BOOK, "Set the icon material.",
      player -> startInput(player, "input.iconPrompt", "Enter a material name (e.g. BLAZE_POWDER):", id, n -> "icon",
        (pl, key, in) -> {
          String mat = plaintext(in).trim().toUpperCase();
          Material m = Material.matchMaterial(mat);
          if (m == null) {
            sendEditorMessage(pl, "unknownMaterial", "&cUnknown material!");
            return;
          }
          setAndReopen(pl, key, "icon", mat, "Icon");
        })));

    gui.setItem(13, button("&5Type", Material.NETHER_STAR, "Treasure or Normal.",
      player -> startInput(player, "input.typePrompt", "Enter 'treasure' or 'normal':", id, n -> "type",
        (pl, key, in) -> {
          String type = plaintext(in).trim().toLowerCase();
          if (!type.equals("treasure") && !type.equals("normal")) {
            sendEditorMessage(pl, "invalidType", "&cUse 'treasure' or 'normal'!");
            return;
          }
          setAndReopen(pl, key, "type", type, "Type");
        })));

    // Row 2: Lists
    gui.setItem(18, button("&3Compatible Items", Material.IRON_SWORD, "Items this enchant can apply to.",
      player -> startListInput(player, "input.compatiblePrompt", id, "compatibleItems", "Compatible Items",
        "Enter #ADD <material>, #REMOVE <n>, #SET <n> <material>, or #CLEAR")));

    gui.setItem(19, button("&cConflicts", Material.BARRIER, "Enchantments that conflict.",
      player -> startListInput(player, "input.conflictsPrompt", id, "conflicts", "Conflicts",
        "Enter #ADD <enchant>, #REMOVE <n>, #SET <n> <enchant>, or #CLEAR")));

    // Row 3: Level properties
    gui.setItem(27, button("&eLevel Properties", Material.KNOWLEDGE_BOOK, "Edit per-level properties.",
      player -> startInput(player, "input.levelPropertiesPrompt", "Enter level number, then property name, then value.", id, n -> "levels",
        (pl, key, in) -> {
          String[] parts = plaintext(in).trim().split("\\s+");
          if (parts.length < 3) {
            sendEditorMessage(pl, "level.format", "&cFormat: <level> <property> <value>");
            sendEditorMessage(pl, "level.example", "&7Example: 1 damage 5");
            return;
          }
          try {
            int level = Integer.parseInt(parts[0]);
            String prop = parts[1];
            String val = parts[2];
            // Try to parse as number
            Object stored;
            try {
              stored = Double.parseDouble(val);
              if (stored.equals((int) stored)) stored = (int) stored;
            } catch (NumberFormatException e) {
              stored = val;
            }
            yamlManager.getInstance().setEditing(true);
            file.set(key + ".levels." + level + "." + prop, stored);
            yamlManager.getInstance().saveData();
            CustomEnchantments.loadEnchantments();
            sendEditorMessage(pl, "level.updated", "&aLevel %level% property %property% set to %value%",
              "level", level, "property", prop, "value", stored);
            reopenLater(pl, key);
          } catch (NumberFormatException e) {
            sendEditorMessage(pl, "level.invalidNumber", "&cInvalid level number!");
          }
        })));

    gui.setItem(28, button("&cRemove Level Property", Material.ENDER_EYE, "Remove a per-level property.",
      player -> startInput(player, "input.removeLevelPropertyPrompt", "Enter level and property to remove.", id, n -> "levels",
        (pl, key, in) -> {
          String[] parts = plaintext(in).trim().split("\\s+");
          if (parts.length < 2) {
            sendEditorMessage(pl, "level.removeFormat", "&cFormat: <level> <property>");
            return;
          }
          try {
            int level = Integer.parseInt(parts[0]);
            String prop = parts[1];
            yamlManager.getInstance().setEditing(true);
            file.set(key + ".levels." + level + "." + prop, null);
            yamlManager.getInstance().saveData();
            CustomEnchantments.loadEnchantments();
            sendEditorMessage(pl, "level.removed", "&aRemoved level %level% property %property%",
              "level", level, "property", prop);
            reopenLater(pl, key);
          } catch (NumberFormatException e) {
            sendEditorMessage(pl, "level.invalidNumber", "&cInvalid level number!");
          }
        })));

    gui.setItem(29, button("&6Built-in Effects", Material.BLAZE_POWDER,
      "Edit effects: healing, haste, thorns, low-health damage. Ranges: ratios 0-1, speed 0-10, damage 0-1024.",
      player -> startInput(player, "input.effectPrompt",
        "Enter level, effect field, and value. Supported: healPercent, speedBonus, chance, reflectedPercent, threshold, bonusDamage.",
        id, n -> "levels", (pl, key, in) -> {
          String[] parts = plaintext(in).trim().split("\\s+", 3);
          if (parts.length != 3) {
            sendEditorMessage(pl, "effect.format", "&cFormat: <level> <effect> <value>");
            sendEditorMessage(pl, "effect.example", "&7Example: 1 healPercent 0.05");
            return;
          }

          int level = parseInt(parts[0], -1);
          int maxLevel = file.getInt(key + ".maxLevel", 1);
          if (level < 1 || level > maxLevel) {
            sendEditorMessage(pl, "effect.invalidLevel", "&cLevel must be between 1 and %max%.", "max", maxLevel);
            return;
          }

          String effect = canonicalEffectName(parts[1]);
          if (effect == null) {
            sendEditorMessage(pl, "effect.unknown", "&cUnknown built-in effect field.");
            return;
          }

          double value;
          try {
            value = parseBuiltInEffectValue(effect, parts[2]);
          } catch (IllegalArgumentException e) {
            sendEditorMessage(pl, "effect.invalidValue", "&cInvalid value for %effect%.", "effect", effect);
            return;
          }

          yamlManager.getInstance().setEditing(true);
          file.set(key + ".levels." + level + "." + effect, value);
          yamlManager.getInstance().saveData();
          CustomEnchantments.loadEnchantments();
          sendEditorMessage(pl, "effect.updated", "&aEffect %effect% updated for level %level%.",
            "effect", effect, "level", level);
          reopenLater(pl, key);
        })));

    gui.setItem(30, button("&dPotion Effect On Hit", Material.POTION,
      "Apply a configurable status effect to the target when this enchantment hits.",
      player -> startInput(player, "input.potionEffectPrompt",
        "Enter <level> <effect> <durationTicks> <amplifier> <chance>; use <level> none to clear.", id, n -> "levels", (pl, key, in) -> {
          String[] parts = plaintext(in).trim().split("\\s+");
          int level = parts.length > 0 ? parseInt(parts[0], -1) : -1;
          int maxLevel = file.getInt(key + ".maxLevel", 1);
          if (level < 1 || level > maxLevel) {
            sendEditorMessage(pl, "potionEffect.invalidLevel", "&cLevel must be between 1 and %max%.", "max", maxLevel);
            return;
          }

          String levelPath = key + ".levels." + level + ".";
          if (parts.length == 2 && parts[1].equalsIgnoreCase("none")) {
            yamlManager.getInstance().setEditing(true);
            file.set(levelPath + "potionEffect", null);
            file.set(levelPath + "potionDuration", null);
            file.set(levelPath + "potionAmplifier", null);
            file.set(levelPath + "potionChance", null);
            yamlManager.getInstance().saveData();
            CustomEnchantments.loadEnchantments();
            sendEditorMessage(pl, "potionEffect.removed", "&aPotion effect removed for level %level%.", "level", level);
            reopenLater(pl, key);
            return;
          }

          if (parts.length != 5) {
            sendEditorMessage(pl, "potionEffect.format", "&cFormat: <level> <effect> <durationTicks> <amplifier> <chance>; use <level> none to clear.");
            sendEditorMessage(pl, "potionEffect.example", "&7Example: 1 POISON 100 0 0.25");
            return;
          }

          PotionEffectSettings settings;
          try {
            settings = parsePotionEffectSettings(parts[1], parts[2], parts[3], parts[4]);
          } catch (IllegalArgumentException e) {
            sendEditorMessage(pl, "potionEffect.invalidValue", "&cInvalid duration, amplifier, chance, or effect key.");
            return;
          }
          if (CustomEnchantments.getPotionEffectType(settings.effectType()) == null) {
            sendEditorMessage(pl, "potionEffect.unknown", "&cUnknown potion effect type: %effect%.", "effect", parts[1]);
            return;
          }

          yamlManager.getInstance().setEditing(true);
          file.set(levelPath + "potionEffect", settings.effectType());
          file.set(levelPath + "potionDuration", settings.durationTicks());
          file.set(levelPath + "potionAmplifier", settings.amplifier());
          file.set(levelPath + "potionChance", settings.chance());
          yamlManager.getInstance().saveData();
          CustomEnchantments.loadEnchantments();
          sendEditorMessage(pl, "potionEffect.updated", "&aPotion effect %effect% configured for level %level%.",
            "effect", settings.effectType(), "level", level);
          reopenLater(pl, key);
        })));

    // Back button
    gui.setItem(40, new GUIItem(Material.ARROW)
      .name("&e&lBack")
      .lore("&7Return to enchantment list")
      .clickEvent(ce -> makeEnchantmentBrowser().open(ce.player())));

    // Close button
    gui.setItem(44, new GUIItem(Material.BARRIER)
      .name("&cClose Menu")
      .clickEvent(ce -> ce.player().closeInventory()));

    gui.open(p);
  }

  // ------------------------------------------------------------------
  // Helpers
  // ------------------------------------------------------------------

  private static YamlConfiguration findEnchantmentFile(String id) {
    List<YamlConfiguration> files = RPGCraft.DBFileConfiguration.get("enchantments");
    if (files == null || id == null || id.isBlank()) return null;

    for (YamlConfiguration yaml : files) {
      if (yaml != null && yaml.contains(id + ".name")) {
        return yaml;
      }
    }
    return null;
  }

  private static void deleteEnchantment(Player p, String id, YamlConfiguration file) {
    sendEditorMessage(p, "delete.confirm", "&cAre you sure you want to delete enchantment '%id%'?", "id", id);
    sendEditorMessage(p, "delete.hint", "&7Type &ayes &7to confirm.");
    ChatInputManager.waitForNextMessage(p, "rpgcraft.enchantEdit", (pl, msg) -> {
      if (plaintext(msg).trim().equalsIgnoreCase("yes")) {
        yamlManager.getInstance().setEditing(true);
        file.set(id, null);
        yamlManager.getInstance().saveData();
        CustomEnchantments.loadEnchantments();
        sendEditorMessage(pl, "delete.success", "&aEnchantment '%id%' deleted!", "id", id);
        makeEnchantmentBrowser().open(pl);
      } else {
        sendEditorMessage(pl, "delete.cancelled", "&7Deletion cancelled.");
        makeEnchantmentBrowser().open(pl);
      }
    });
  }

  @FunctionalInterface
  private interface InputHandler {
    void handle(Player p, String key, Component input);
  }

  private static void startInput(Player p, String promptKey, String prompt, String id,
                                  java.util.function.Function<String, String> current,
                                  InputHandler handler) {
    p.closeInventory();
    sendEditorMessage(p, promptKey, "&7" + prompt);

    YamlConfiguration file = findEnchantmentFile(id);
    if (file != null) {
      Object val = file.get(id + "." + current.apply(id));
      if (val != null) {
        sendEditorMessage(p, "input.current", "&7Current: &f%value%   (type cancel to go back)", "value", val);
      }
    }

    ChatInputManager.waitForNextMessage(p, "rpgcraft.enchantEdit", (pl, msg) -> {
      if (plaintext(msg).trim().equalsIgnoreCase("cancel")) {
        reopenLater(pl, id);
        return;
      }
      handler.handle(p, id, msg);
    });
  }

  private static void setAndReopen(Player p, String key, String path, Object value, String label) {
    if (!p.hasPermission("rpgcraft.enchantEdit")) {
      sendEditorMessage(p, "noPermission", "&cYou don't have permission to edit enchantments.");
      return;
    }
    yamlManager.getInstance().setEditing(true);
    YamlConfiguration file = findEnchantmentFile(key);
    if (file == null) {
      sendEditorMessage(p, "notFound", "&cEnchantment not found!");
      return;
    }
    file.set(key + "." + path, value);
    yamlManager.getInstance().saveData();
    CustomEnchantments.loadEnchantments();
    sendEditorMessage(p, "input.updated", "&a%label% updated!", "label", label);
    reopenLater(p, key);
  }

  private static void startListInput(Player p, String promptKey, String id, String path, String label, String hint) {
    p.closeInventory();
    sendEditorMessage(p, "input.listPrompt", "&7Editing %label% for %id%:", "label", label, "id", id);
    sendEditorMessage(p, promptKey, "&7" + hint);

    YamlConfiguration file = findEnchantmentFile(id);
    if (file == null) {
      sendEditorMessage(p, "notFound", "&cEnchantment not found!");
      return;
    }

    List<String> currentList = file.getStringList(id + "." + path);
    if (!currentList.isEmpty()) {
      sendEditorMessage(p, "input.listCurrent", "&7Current: &f%value%", "value", String.join(", ", currentList));
    } else {
      sendEditorMessage(p, "input.listEmpty", "&7Current: &7(not set)");
    }
    sendEditorMessage(p, "input.cancelHint", "&7Type &fcancel &7to go back.");

    final YamlConfiguration fFile = file;
    ChatInputManager.waitForNextMessage(p, "rpgcraft.enchantEdit", (pl, msg) -> {
      if (plaintext(msg).trim().equalsIgnoreCase("cancel")) {
        reopenLater(pl, id);
        return;
      }
      String raw = plaintext(msg).trim();
      String[] parts = raw.split("\\s+", 3);
      String command = parts[0].toUpperCase();

      List<String> list = new ArrayList<>(fFile.getStringList(id + "." + path));

      switch (command) {
        case "#ADD" -> {
          if (parts.length < 2) {
            sendEditorMessage(pl, "input.usageAdd", "&cUsage: #ADD <value>");
            return;
          }
          list.add(parts[1].trim());
        }
        case "#REMOVE" -> {
          if (parts.length < 2) {
            sendEditorMessage(pl, "input.usageRemove", "&cUsage: #REMOVE <n>");
            return;
          }
          int idx = parseInt(parts[1], -1);
          if (idx < 1 || idx > list.size()) {
            sendEditorMessage(pl, "input.invalidIndex", "&cInvalid index!");
            return;
          }
          list.remove(idx - 1);
        }
        case "#SET" -> {
          if (parts.length < 3) {
            sendEditorMessage(pl, "input.usageSet", "&cUsage: #SET <n> <value>");
            return;
          }
          int idx = parseInt(parts[1], -1);
          if (idx < 1 || idx > list.size()) {
            sendEditorMessage(pl, "input.invalidIndex", "&cInvalid index!");
            return;
          }
          list.set(idx - 1, parts[2].trim());
        }
        case "#CLEAR" -> list.clear();
        default -> {
          sendEditorMessage(pl, "input.unknownCommand", "&cUnknown command. Use #ADD, #REMOVE, #SET, or #CLEAR.");
          return;
        }
      }

      yamlManager.getInstance().setEditing(true);
      fFile.set(id + "." + path, list.isEmpty() ? null : list);
      yamlManager.getInstance().saveData();
      sendEditorMessage(pl, "input.updated", "&a%label% updated!", "label", label);
      reopenLater(pl, id);
    });
  }

  private static void sendEditorMessage(Player player, String key, String fallback, Object... replacements) {
    Map<String, Object> placeholders = new HashMap<>();
    for (int i = 0; i + 1 < replacements.length; i += 2) {
      placeholders.put(String.valueOf(replacements[i]), replacements[i + 1]);
    }
    yamlGetter.sendMessage(player, "messages.enchantmentEditor." + key, fallback, placeholders);
  }

  private static GUIItem button(String name, Material mat, String description, Consumer<Player> onClick) {
    return GUIItem.IStoGUIItem(ItemEditor.createButton(name, mat, "&f" + description, "&8Click to edit"))
      .clickEvent(ce -> onClick.accept(ce.player()));
  }

  private static void reopenLater(Player p, String id) {
    RPGCraft.wait(1, new BukkitRunnable() {
      @Override
      public void run() {
        openEnchantmentEditor(p, id);
      }
    });
  }

  private static int parseInt(String s, int fallback) {
    try {
      return Integer.parseInt(s);
    } catch (NumberFormatException e) {
      return fallback;
    }
  }

  static double parseBuiltInEffectValue(String effect, String input) {
    String canonical = canonicalEffectName(effect);
    if (canonical == null) throw new IllegalArgumentException("Unknown effect field");
    if (input == null) throw new IllegalArgumentException("Effect value must be numeric");
    double value;
    try {
      value = Double.parseDouble(input.trim());
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("Effect value must be numeric", e);
    }
    double[] range = BUILT_IN_EFFECT_RANGES.get(canonical);
    if (!Double.isFinite(value) || value < range[0] || value > range[1]) {
      throw new IllegalArgumentException("Effect value out of range");
    }
    return value;
  }

  private static String canonicalEffectName(String effect) {
    if (effect == null) return null;
    return BUILT_IN_EFFECT_RANGES.keySet().stream()
      .filter(name -> name.equalsIgnoreCase(effect.trim()))
      .findFirst()
      .orElse(null);
  }

  static record PotionEffectSettings(String effectType, int durationTicks, int amplifier, double chance) { }

  static PotionEffectSettings parsePotionEffectSettings(String effectType, String duration, String amplifier, String chance) {
    if (effectType == null || duration == null || amplifier == null || chance == null) {
      throw new IllegalArgumentException("Potion effect settings are required");
    }
    String normalizedType = effectType.trim().toLowerCase(Locale.ROOT);
    if (!normalizedType.contains(":")) normalizedType = "minecraft:" + normalizedType;
    if (!normalizedType.matches("[a-z0-9._-]+:[a-z0-9/._-]+")) {
      throw new IllegalArgumentException("Invalid potion effect key");
    }

    int durationTicks;
    int effectAmplifier;
    double effectChance;
    try {
      durationTicks = Integer.parseInt(duration.trim());
      effectAmplifier = Integer.parseInt(amplifier.trim());
      effectChance = Double.parseDouble(chance.trim());
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("Invalid potion effect setting", e);
    }
    if (durationTicks < 1 || durationTicks > 72000 || effectAmplifier < 0 || effectAmplifier > 255
      || !Double.isFinite(effectChance) || effectChance < 0 || effectChance > 1) {
      throw new IllegalArgumentException("Potion effect setting is out of range");
    }
    return new PotionEffectSettings(normalizedType, durationTicks, effectAmplifier, effectChance);
  }

  private static YamlConfiguration getDefaultDB(String db) {
    List<YamlConfiguration> files = RPGCraft.DBFileConfiguration.get(db);
    if (files == null || files.isEmpty()) return null;
    return files.get(0);
  }
}
