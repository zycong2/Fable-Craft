package io.RPGCraft.FableCraft.core;

import io.RPGCraft.FableCraft.RPGCraft;
import io.RPGCraft.FableCraft.Utils.ChatInputManager;
import io.RPGCraft.FableCraft.Utils.GUI.GUI;
import io.RPGCraft.FableCraft.Utils.GUI.GUIItem;
import io.RPGCraft.FableCraft.Utils.NumberUtils;
import io.RPGCraft.FableCraft.core.YAML.yamlGetter;
import io.RPGCraft.FableCraft.core.YAML.yamlManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * In-game configuration menu: allows players with permission to view and
 * modify plugin settings directly through a GUI without touching config files.
 */
public class ConfigMenu implements Listener {

  private static final String PERMISSION = "rpgcraft.config";

  // ------------------------------------------------------------------
  // Main config browser
  // ------------------------------------------------------------------

  public static void openConfigMenu(Player p) {
    if (!p.hasPermission(PERMISSION)) {
      sendConfigMessage(p, "noPermission", "&cYou don't have permission to access the config menu!");
      return;
    }

    GUI gui = new GUI("&6&lIn-Game Configuration", GUI.Rows.FIVE).requirePermission(PERMISSION);

    // Categories
    gui.setItem(10, new GUIItem()
      .material(Material.REDSTONE_BLOCK)
      .name("&c&lGeneral Settings")
      .lore("&7Prefix, messages, auto-mod",
            "",
            "&eClick to configure")
      .clickEvent(ctx -> openGeneralConfig(p)));

    gui.setItem(12, new GUIItem()
      .material(Material.IRON_BLOCK)
      .name("&7&lStats Settings")
      .lore("&7Health, Mana, Defense, etc.",
            "",
            "&eClick to configure")
      .clickEvent(ctx -> openStatsConfig(p)));

    gui.setItem(14, new GUIItem()
      .material(Material.GOLD_BLOCK)
      .name("&6&lBank Settings")
      .lore("&7Death tax, bank options",
            "",
            "&eClick to configure")
      .clickEvent(ctx -> openBankConfig(p)));

    gui.setItem(16, new GUIItem()
      .material(Material.EMERALD_BLOCK)
      .name("&a&lSkills Settings")
      .lore("&7Skill defaults, XP progression",
            "",
            "&eClick to configure")
      .clickEvent(ctx -> openSkillsConfig(p)));

    gui.setItem(20, new GUIItem()
      .material(Material.LAPIS_BLOCK)
      .name("&9&lSidebar & Actionbar")
      .lore("&7Scoreboard and actionbar settings",
            "",
            "&eClick to configure")
      .clickEvent(ctx -> openDisplayConfig(p)));

    gui.setItem(22, new GUIItem()
      .material(Material.DIAMOND_BLOCK)
      .name("&b&lItems & Mobs")
      .lore("&7Item settings, mob spawning",
            "",
            "&eClick to configure")
      .clickEvent(ctx -> openItemsMobsConfig(p)));

    gui.setItem(24, new GUIItem()
      .material(Material.OBSIDIAN)
      .name("&8&lPlayer Level")
      .lore("&7Player level XP, boss bar",
            "",
            "&eClick to configure")
      .clickEvent(ctx -> openPlayerLevelConfig(p)));

    gui.setItem(26, new GUIItem()
      .material(Material.OAK_SAPLING)
      .name("&2&lBlock & Quest Settings")
      .lore("&7Block restoration and quest NPCs",
            "",
            "&eClick to configure")
      .clickEvent(ctx -> openBlockQuestConfig(p)));

    // Reload button
    gui.setItem(36, new GUIItem()
      .material(Material.LIME_DYE)
      .name("&a&lReload Config")
      .lore("&7Reload all configuration files",
            "",
            "&eClick to reload")
      .clickEvent(ctx -> {
        yamlManager.getInstance().setEditing(true);
        yamlManager.getInstance().loadData();
        QuestWaypointManager.refreshOnlinePlayers();
        sendConfigMessage(p, "reloaded", "&aConfiguration reloaded!");
        openConfigMenu(p);
      }));

    // Close button
    gui.setItem(40, new GUIItem()
      .material(Material.BARRIER)
      .name("&c&lClose")
      .lore("&7Close the config menu")
      .clickEvent(ctx -> ctx.player().closeInventory()));

    // Fillers
    for (int i = 0; i < 45; i++) {
      if (gui.getInventory().getItem(i) != null) continue;
      if (i >= 9 && i <= 17 && i % 2 == 0) continue;
      if (i >= 18 && i <= 26 && i % 2 == 0) continue;
      gui.setItem(i, new GUIItem()
        .material(Material.GRAY_STAINED_GLASS_PANE)
        .name("&8."));
    }

    gui.open(p);
  }

  // ------------------------------------------------------------------
  // General Settings
  // ------------------------------------------------------------------

  private static void openGeneralConfig(Player p) {
    GUI gui = new GUI("&c&lGeneral Settings", GUI.Rows.FIVE).requirePermission(PERMISSION);
    YamlConfiguration config = yamlManager.getInstance().getFileConfig("config");

    String prefix = config.getString("prefix", "&bAfter&aDusk &6»");

    gui.setItem(10, new GUIItem()
      .material(Material.NAME_TAG)
      .name("&7Server Prefix")
      .lore("&7Current: " + prefix,
            "",
            "&eLeft-click to change")
      .clickEvent(ctx -> {
        p.closeInventory();
        sendConfigMessage(p, "prefix.prompt", "&7Enter the new server prefix:");
        ChatInputManager.waitForNextMessage(p, PERMISSION, (pl, msg) -> {
          yamlManager.getInstance().setEditing(true);
          config.set("prefix", io.RPGCraft.FableCraft.RPGCraft.deMM(msg).toString());
          yamlManager.getInstance().saveData();
          sendConfigMessage(pl, "prefix.updated", "&aPrefix updated!");
        });
      }));

    boolean removeHunger = config.getBoolean("food.removeHunger", true);
    gui.setItem(12, new GUIItem()
      .material(removeHunger ? Material.COOKED_BEEF : Material.CRACKED_STONE_BRICKS)
      .name("&7Remove Hunger")
      .lore("&7Current: " + (removeHunger ? "&aEnabled" : "&cDisabled"),
            "",
            "&eClick to toggle")
      .clickEvent(ctx -> {
        yamlManager.getInstance().setEditing(true);
        config.set("food.removeHunger", !removeHunger);
        yamlManager.getInstance().saveData();
        sendConfigMessage(p, "general.hunger", "&aHunger removal %state%!", "state", !removeHunger ? "enabled" : "disabled");
        openGeneralConfig(p);
      }));

    boolean autoMod = config.getBoolean("autoMod.enabled", true);
    gui.setItem(14, new GUIItem()
      .material(autoMod ? Material.SHIELD : Material.CAULDRON)
      .name("&7Auto-Mod")
      .lore("&7Current: " + (autoMod ? "&aEnabled" : "&cDisabled"),
            "",
            "&eClick to toggle")
      .clickEvent(ctx -> {
        yamlManager.getInstance().setEditing(true);
        config.set("autoMod.enabled", !autoMod);
        yamlManager.getInstance().saveData();
        sendConfigMessage(p, "general.autoMod", "&aAuto-mod %state%!", "state", !autoMod ? "enabled" : "disabled");
        openGeneralConfig(p);
      }));

    boolean removeVanillaSpawning = config.getBoolean("mobs.removeAllVanillaSpawning", true);
    gui.setItem(16, new GUIItem()
      .material(removeVanillaSpawning ? Material.SPAWNER : Material.STONE)
      .name("&7Remove Vanilla Spawning")
      .lore("&7Current: " + (removeVanillaSpawning ? "&aEnabled" : "&cDisabled"),
            "",
            "&eClick to toggle")
      .clickEvent(ctx -> {
        yamlManager.getInstance().setEditing(true);
        config.set("mobs.removeAllVanillaSpawning", !removeVanillaSpawning);
        yamlManager.getInstance().saveData();
        sendConfigMessage(p, "general.vanillaSpawning", "&aVanilla spawning removal %state%!",
          "state", !removeVanillaSpawning ? "enabled" : "disabled");
        openGeneralConfig(p);
      }));

    addListSetting(gui, p, config, "autoMod.bannedWords", 20, Material.PAPER,
      "Banned Words", ",", "Enter banned words separated by commas:");
    addChoiceSetting(gui, p, config, "autoMod.punishments.3.type", 22, Material.ANVIL,
      "Warning 3 Punishment", "Choose the warning 3 punishment:",
      config.getString("autoMod.punishments.3.type", "tempBan"), List.of("tempBan", "permBan"));
    addStringSetting(gui, p, config, "autoMod.punishments.3.duration", 24, Material.CLOCK,
      "Warning 3 Ban Duration", "Enter the temporary ban duration (e.g. 1D):", "1D");
    addChoiceSetting(gui, p, config, "autoMod.punishments.5.type", 26, Material.BARRIER,
      "Warning 5 Punishment", "Choose the warning 5 punishment:",
      config.getString("autoMod.punishments.5.type", "permBan"), List.of("tempBan", "permBan"));
    addStringSetting(gui, p, config, "autoMod.punishments.5.duration", 28, Material.CLOCK,
      "Warning 5 Ban Duration", "Enter the temporary ban duration (e.g. 1D):", "1D");

    // Back button
    gui.setItem(40, new GUIItem()
      .material(Material.ARROW)
      .name("&e&lBack")
      .lore("&7Return to main config menu")
      .clickEvent(ctx -> openConfigMenu(p)));

    // Fillers
    for (int i = 0; i < 45; i++) {
      if (gui.getInventory().getItem(i) != null) continue;
      gui.setItem(i, new GUIItem()
        .material(Material.GRAY_STAINED_GLASS_PANE)
        .name("&8."));
    }

    gui.open(p);
  }

  // ------------------------------------------------------------------
  // Stats Settings
  // ------------------------------------------------------------------

  private static void openStatsConfig(Player p) {
    GUI gui = new GUI("&7&lStats Settings", GUI.Rows.FIVE).requirePermission(PERMISSION);
    YamlConfiguration config = yamlManager.getInstance().getFileConfig("config");

    List<String> stats = List.of("Health", "Mana", "Regeneration", "Defense",
      "ManaRegeneration", "AttackDamage", "MovementSpeed");

    int slot = 0;
    for (String stat : stats) {
      Object defaultVal = config.get("stats." + stat + ".default");
      if (defaultVal == null) defaultVal = 0;

      gui.setItem(slot, new GUIItem()
        .material(getStatMaterial(stat))
        .name("&7" + stat)
        .lore("&7Default Value: &f" + defaultVal,
              "",
              "&eLeft-click to change default")
        .clickEvent(ctx -> {
          p.closeInventory();
          sendConfigMessage(p, "stats.prompt", "&7Enter the new default value for %stat%:", "stat", stat);
          ChatInputManager.waitForNextMessage(p, PERMISSION, (pl, msg) -> {
            try {
              double value = Double.parseDouble(io.RPGCraft.FableCraft.RPGCraft.plaintext(msg).toString());
              yamlManager.getInstance().setEditing(true);
              config.set("stats." + stat + ".default", value);
              yamlManager.getInstance().saveData();
              sendConfigMessage(pl, "stats.updated", "&a%stat% default set to %value%!", "stat", stat, "value", value);
            } catch (NumberFormatException e) {
              sendConfigMessage(pl, "invalidNumber", "&cInvalid number!");
            }
          });
        }));
      slot++;
    }

    List<String> displayedStats = List.of("Health", "Regeneration", "Defense", "Mana",
      "ManaRegeneration", "AttackDamage", "MovementSpeed", "Durability", "Minuselevel");
    for (int i = 0; i < displayedStats.size(); i++) {
      String stat = displayedStats.get(i);
      addStringSetting(gui, p, config, "stats." + stat + ".char", 9 + i, getStatMaterial(stat),
        stat + " Display Character", "Enter the character or text to display for " + stat + ":",
        config.getString("stats." + stat + ".char", ""));
    }

    // Back button
    gui.setItem(40, new GUIItem()
      .material(Material.ARROW)
      .name("&e&lBack")
      .lore("&7Return to main config menu")
      .clickEvent(ctx -> openConfigMenu(p)));

    // Fillers
    for (int i = 0; i < 45; i++) {
      if (gui.getInventory().getItem(i) != null) continue;
      gui.setItem(i, new GUIItem()
        .material(Material.GRAY_STAINED_GLASS_PANE)
        .name("&8."));
    }

    gui.open(p);
  }

  private static Material getStatMaterial(String stat) {
    return switch (stat.toLowerCase()) {
      case "health" -> Material.REDSTONE;
      case "mana" -> Material.LAPIS_LAZULI;
      case "regeneration" -> Material.POTION;
      case "defense" -> Material.IRON_INGOT;
      case "manaregeneration" -> Material.LAPIS_LAZULI;
      case "attackdamage" -> Material.IRON_SWORD;
      case "movementspeed" -> Material.FEATHER;
      default -> Material.GRAY_DYE;
    };
  }

  // ------------------------------------------------------------------
  // Bank Settings
  // ------------------------------------------------------------------

  private static void openBankConfig(Player p) {
    GUI gui = new GUI("&6&lBank Settings", GUI.Rows.THREE).requirePermission(PERMISSION);
    YamlConfiguration config = yamlManager.getInstance().getFileConfig("config");

    boolean deathTaxEnabled = config.getBoolean("bank.deathTax.enabled", true);
    double deathTaxPercent = config.getDouble("bank.deathTax.percent", 10.0);
    int deathTaxMaxLoss = config.getInt("bank.deathTax.maxLoss", 0);

    gui.setItem(0, new GUIItem()
      .material(deathTaxEnabled ? Material.GOLD_BLOCK : Material.GOLD_INGOT)
      .name("&7Death Tax")
      .lore("&7Current: " + (deathTaxEnabled ? "&aEnabled" : "&cDisabled"),
            "",
            "&eClick to toggle")
      .clickEvent(ctx -> {
        yamlManager.getInstance().setEditing(true);
        config.set("bank.deathTax.enabled", !deathTaxEnabled);
        yamlManager.getInstance().saveData();
        sendConfigMessage(p, "bank.taxToggle", "&aDeath tax %state%!", "state", !deathTaxEnabled ? "enabled" : "disabled");
        openBankConfig(p);
      }));

    gui.setItem(2, new GUIItem()
      .material(Material.GOLD_INGOT)
      .name("&7Death Tax Percent")
      .lore("&7Current: &f" + deathTaxPercent + "%",
            "",
            "&eLeft-click to change")
      .clickEvent(ctx -> {
        p.closeInventory();
        sendConfigMessage(p, "bank.percentPrompt", "&7Enter the death tax percentage (0-100):");
        ChatInputManager.waitForNextMessage(p, PERMISSION, (pl, msg) -> {
          try {
            double value = Double.parseDouble(io.RPGCraft.FableCraft.RPGCraft.plaintext(msg).toString());
            value = Math.max(0, Math.min(100, value));
            yamlManager.getInstance().setEditing(true);
            config.set("bank.deathTax.percent", value);
            yamlManager.getInstance().saveData();
            sendConfigMessage(pl, "bank.percentUpdated", "&aDeath tax percent set to %value%%!", "value", value);
          } catch (NumberFormatException e) {
            sendConfigMessage(pl, "invalidNumber", "&cInvalid number!");
          }
        });
      }));

    gui.setItem(4, new GUIItem()
      .material(Material.GOLD_NUGGET)
      .name("&7Death Tax Max Loss")
      .lore("&7Current: &f" + (deathTaxMaxLoss == 0 ? "No cap" : deathTaxMaxLoss + " coins"),
            "",
            "&eLeft-click to change (0 = no cap)")
      .clickEvent(ctx -> {
        p.closeInventory();
        sendConfigMessage(p, "bank.maxLossPrompt", "&7Enter the maximum coin loss on death (0 = no cap):");
        ChatInputManager.waitForNextMessage(p, PERMISSION, (pl, msg) -> {
          try {
            int value = Integer.parseInt(io.RPGCraft.FableCraft.RPGCraft.plaintext(msg).toString());
            yamlManager.getInstance().setEditing(true);
            config.set("bank.deathTax.maxLoss", value);
            yamlManager.getInstance().saveData();
            sendConfigMessage(pl, "bank.maxLossUpdated", "&aDeath tax max loss set to %value%!",
              "value", value == 0 ? "no cap" : value + " coins");
          } catch (NumberFormatException e) {
            sendConfigMessage(pl, "invalidNumber", "&cInvalid number!");
          }
        });
      }));

    // Back button
    gui.setItem(13, new GUIItem()
      .material(Material.ARROW)
      .name("&e&lBack")
      .lore("&7Return to main config menu")
      .clickEvent(ctx -> openConfigMenu(p)));

    // Fillers
    for (int i = 0; i < 27; i++) {
      if (gui.getInventory().getItem(i) != null) continue;
      gui.setItem(i, new GUIItem()
        .material(Material.GRAY_STAINED_GLASS_PANE)
        .name("&8."));
    }

    gui.open(p);
  }

  // ------------------------------------------------------------------
  // Skills Settings
  // ------------------------------------------------------------------

  private static void openSkillsConfig(Player p) {
    GUI gui = new GUI("&a&lSkills Settings", GUI.Rows.FIVE).requirePermission(PERMISSION);
    YamlConfiguration config = yamlManager.getInstance().getFileConfig("config");

    List<String> skills = List.of("general", "Combat", "Mining", "Foraging");
    for (int i = 0; i < skills.size(); i++) {
      String skill = skills.get(i);
      addIntegerSetting(gui, p, config, "skills." + skill + ".default", i * 2,
        Material.EXPERIENCE_BOTTLE, skill + " Default Level",
        "Enter the default level for " + skill + ":", config.getInt("skills." + skill + ".default", 0), 0);
    }

    gui.setItem(40, new GUIItem()
      .material(Material.ARROW)
      .name("&e&lBack")
      .lore("&7Return to main config menu")
      .clickEvent(ctx -> openConfigMenu(p)));

    for (int i = 0; i < 45; i++) {
      if (gui.getInventory().getItem(i) != null) continue;
      gui.setItem(i, new GUIItem()
        .material(Material.GRAY_STAINED_GLASS_PANE)
        .name("&8."));
    }

    gui.open(p);
  }

  // ------------------------------------------------------------------
  // Display Settings (Sidebar & Actionbar)
  // ------------------------------------------------------------------

  private static void openDisplayConfig(Player p) {
    GUI gui = new GUI("&9&lDisplay Settings", GUI.Rows.THREE).requirePermission(PERMISSION);
    YamlConfiguration config = yamlManager.getInstance().getFileConfig("config");

    boolean sidebarEnabled = config.getBoolean("sidebar.enabled", true);
    boolean actionbarEnabled = config.getBoolean("actionbar.enabled", true);

    gui.setItem(0, new GUIItem()
      .material(sidebarEnabled ? Material.PAPER : Material.BOOK)
      .name("&7Sidebar")
      .lore("&7Current: " + (sidebarEnabled ? "&aEnabled" : "&cDisabled"),
            "",
            "&eClick to toggle")
      .clickEvent(ctx -> {
        yamlManager.getInstance().setEditing(true);
        config.set("sidebar.enabled", !sidebarEnabled);
        yamlManager.getInstance().saveData();
        sendConfigMessage(p, "display.sidebarToggle", "&aSidebar %state%!", "state", !sidebarEnabled ? "enabled" : "disabled");
        openDisplayConfig(p);
      }));

    gui.setItem(2, new GUIItem()
      .material(actionbarEnabled ? Material.PAPER : Material.BOOK)
      .name("&7Actionbar")
      .lore("&7Current: " + (actionbarEnabled ? "&aEnabled" : "&cDisabled"),
            "",
            "&eClick to toggle")
      .clickEvent(ctx -> {
        yamlManager.getInstance().setEditing(true);
        config.set("actionbar.enabled", !actionbarEnabled);
        yamlManager.getInstance().saveData();
        sendConfigMessage(p, "display.actionbarToggle", "&aActionbar %state%!", "state", !actionbarEnabled ? "enabled" : "disabled");
        openDisplayConfig(p);
      }));

    String sidebarTitle = config.getString("sidebar.title", "&6&lRPG Craft");
    gui.setItem(4, new GUIItem()
      .material(Material.NAME_TAG)
      .name("&7Sidebar Title")
      .lore("&7Current: " + sidebarTitle,
            "",
            "&eLeft-click to change")
      .clickEvent(ctx -> {
        p.closeInventory();
        sendConfigMessage(p, "display.titlePrompt", "&7Enter the new sidebar title:");
        ChatInputManager.waitForNextMessage(p, PERMISSION, (pl, msg) -> {
          yamlManager.getInstance().setEditing(true);
          config.set("sidebar.title", io.RPGCraft.FableCraft.RPGCraft.deMM(msg).toString());
          yamlManager.getInstance().saveData();
          sendConfigMessage(pl, "display.titleUpdated", "&aSidebar title updated!");
        });
      }));

    addStringSetting(gui, p, config, "actionbar.message", 6, Material.NAME_TAG,
      "Actionbar Message", "Enter the actionbar message template:",
      config.getString("actionbar.message", ""));
    addListSetting(gui, p, config, "sidebar.lines", 8, Material.WRITABLE_BOOK,
      "Sidebar Lines", "|", "Enter sidebar lines separated by | (empty lines can be left blank):");

    // Back button
    gui.setItem(13, new GUIItem()
      .material(Material.ARROW)
      .name("&e&lBack")
      .lore("&7Return to main config menu")
      .clickEvent(ctx -> openConfigMenu(p)));

    for (int i = 0; i < 27; i++) {
      if (gui.getInventory().getItem(i) != null) continue;
      gui.setItem(i, new GUIItem()
        .material(Material.GRAY_STAINED_GLASS_PANE)
        .name("&8."));
    }

    gui.open(p);
  }

  // ------------------------------------------------------------------
  // Items & Mobs Settings
  // ------------------------------------------------------------------

  private static void openItemsMobsConfig(Player p) {
    GUI gui = new GUI("&b&lItems & Mobs", GUI.Rows.THREE).requirePermission(PERMISSION);
    YamlConfiguration config = yamlManager.getInstance().getFileConfig("config");

    boolean unbreakable = config.getBoolean("items.unbreakable.enabled", true);
    boolean removeRecipes = config.getBoolean("items.removeDefaultRecipes", true);

    gui.setItem(0, new GUIItem()
      .material(unbreakable ? Material.NETHERITE_INGOT : Material.IRON_INGOT)
      .name("&7Unbreakable Items")
      .lore("&7Current: " + (unbreakable ? "&aEnabled" : "&cDisabled"),
            "",
            "&eClick to toggle")
      .clickEvent(ctx -> {
        yamlManager.getInstance().setEditing(true);
        config.set("items.unbreakable.enabled", !unbreakable);
        yamlManager.getInstance().saveData();
        sendConfigMessage(p, "items.unbreakableToggle", "&aUnbreakable items %state%!", "state", !unbreakable ? "enabled" : "disabled");
        openItemsMobsConfig(p);
      }));

    gui.setItem(2, new GUIItem()
      .material(removeRecipes ? Material.CRAFTING_TABLE : Material.CHEST)
      .name("&7Remove Default Recipes")
      .lore("&7Current: " + (removeRecipes ? "&aEnabled" : "&cDisabled"),
            "",
            "&eClick to toggle")
      .clickEvent(ctx -> {
        yamlManager.getInstance().setEditing(true);
        config.set("items.removeDefaultRecipes", !removeRecipes);
        yamlManager.getInstance().saveData();
        sendConfigMessage(p, "items.removeRecipesToggle", "&aRemove default recipes %state%!",
          "state", !removeRecipes ? "enabled" : "disabled");
        openItemsMobsConfig(p);
      }));

    boolean removeVanillaSpawning = config.getBoolean("mobs.removeAllVanillaSpawning", true);
    gui.setItem(4, new GUIItem()
      .material(removeVanillaSpawning ? Material.SPAWNER : Material.STONE)
      .name("&7Remove Vanilla Mob Spawning")
      .lore("&7Current: " + (removeVanillaSpawning ? "&aEnabled" : "&cDisabled"),
            "",
            "&eClick to toggle")
      .clickEvent(ctx -> {
        yamlManager.getInstance().setEditing(true);
        config.set("mobs.removeAllVanillaSpawning", !removeVanillaSpawning);
        yamlManager.getInstance().saveData();
        sendConfigMessage(p, "items.vanillaSpawningToggle", "&aVanilla mob spawning %state%!",
          "state", !removeVanillaSpawning ? "removed" : "restored");
        openItemsMobsConfig(p);
      }));

    YamlConfiguration advConfig = yamlManager.getInstance().getFileConfig("advancements");
    boolean removeVanillaAdvancements = advConfig.getBoolean("removeVanilla", false);
    gui.setItem(6, new GUIItem()
      .material(removeVanillaAdvancements ? Material.EMERALD_BLOCK : Material.EMERALD)
      .name("&7Remove Vanilla Advancements")
      .lore("&7Current: " + (removeVanillaAdvancements ? "&aEnabled" : "&cDisabled"),
            "&7Revokes all vanilla Minecraft",
            "&7advancements when a player joins",
            "",
            "&eClick to toggle")
      .clickEvent(ctx -> {
        yamlManager.getInstance().setEditing(true);
        advConfig.set("removeVanilla", !removeVanillaAdvancements);
        yamlManager.getInstance().saveData();
        sendConfigMessage(p, "items.vanillaAdvancementsToggle", "&aRemove vanilla advancements %state%!",
          "state", !removeVanillaAdvancements ? "enabled" : "disabled");
        openItemsMobsConfig(p);
      }));

    String guiBackground = advConfig.getString("guiBackground", "GRAY_STAINED_GLASS_PANE");
    Material backgroundMat;
    try {
      backgroundMat = Material.matchMaterial(guiBackground);
      if (backgroundMat == null) backgroundMat = Material.GRAY_STAINED_GLASS_PANE;
    } catch (Exception e) {
      backgroundMat = Material.GRAY_STAINED_GLASS_PANE;
    }
    gui.setItem(8, new GUIItem()
      .material(backgroundMat)
      .name("&7Achievements GUI Background")
      .lore("&7Current: &f" + guiBackground,
            "&7Background item for the",
            "&7achievements menu",
            "",
            "&eLeft-click to change via chat")
      .clickEvent(ctx -> {
        p.closeInventory();
        sendConfigMessage(p, "items.backgroundPrompt", "&7Enter the background material name (e.g., GRAY_STAINED_GLASS_PANE):");
        ChatInputManager.waitForNextMessage(p, PERMISSION, (pl, msg) -> {
          String materialName = io.RPGCraft.FableCraft.RPGCraft.plaintext(msg).toString().toUpperCase().trim();
          Material tested = Material.matchMaterial(materialName);
          if (tested == null || tested == Material.AIR) {
            sendConfigMessage(pl, "items.invalidMaterial", "&cInvalid material name! Use the Minecraft material ID (e.g., GRAY_STAINED_GLASS_PANE).");
            return;
          }
          yamlManager.getInstance().setEditing(true);
          advConfig.set("guiBackground", materialName);
          yamlManager.getInstance().saveData();
          sendConfigMessage(pl, "items.backgroundSet", "&aAchievements GUI background set to %material%!", "material", materialName);
        });
      }));

    gui.setItem(10, new GUIItem()
      .material(Material.ITEM_FRAME)
      .name("&7Item Defaults & Display")
      .lore("&7Default item values and lore",
            "&7rarity display names",
            "",
            "&eClick to configure")
      .clickEvent(ctx -> openItemDefaultsConfig(p)));

    boolean removeVanillaItems = config.getBoolean("items.removeAllVanillaItems", false);
    gui.setItem(12, new GUIItem()
      .material(removeVanillaItems ? Material.BARRIER : Material.APPLE)
      .name("&7Remove Vanilla Items")
      .lore("&7Current: " + (removeVanillaItems ? "&aEnabled" : "&cDisabled"),
            "&7Clears vanilla items from player",
            "&7inventories when they join",
            "&7Custom plugin items are preserved.",
            "",
            "&eClick to toggle")
      .clickEvent(ctx -> {
        yamlManager.getInstance().setEditing(true);
        config.set("items.removeAllVanillaItems", !removeVanillaItems);
        yamlManager.getInstance().saveData();
        sendConfigMessage(p, "items.vanillaItemsToggle", "&aVanilla item removal %state%!",
          "state", !removeVanillaItems ? "enabled" : "disabled");
        openItemsMobsConfig(p);
      }));

    // Back button
    gui.setItem(13, new GUIItem()
      .material(Material.ARROW)
      .name("&e&lBack")
      .lore("&7Return to main config menu")
      .clickEvent(ctx -> openConfigMenu(p)));

    for (int i = 0; i < 27; i++) {
      if (gui.getInventory().getItem(i) != null) continue;
      gui.setItem(i, new GUIItem()
        .material(Material.GRAY_STAINED_GLASS_PANE)
        .name("&8."));
    }

    gui.open(p);
  }

  private static void openItemDefaultsConfig(Player p) {
    GUI gui = new GUI("&b&lItem Defaults & Display", GUI.Rows.FIVE).requirePermission(PERMISSION);
    YamlConfiguration config = yamlManager.getInstance().getFileConfig("config");

    List<String> paths = List.of(
      "items.default.Item", "items.default.File",
      "items.display.rarity.common", "items.display.rarity.uncommon",
      "items.display.rarity.rare", "items.display.rarity.epic",
      "items.display.rarity.legendary", "items.lore.prefix", "items.lore.suffix"
    );
    List<String> names = List.of(
      "Default Item Material", "Default Item File", "Common Rarity Name",
      "Uncommon Rarity Name", "Rare Rarity Name", "Epic Rarity Name",
      "Legendary Rarity Name", "Item Lore Prefix", "Item Lore Suffix"
    );
    for (int i = 0; i < paths.size(); i++) {
      String path = paths.get(i);
      String value = config.getString(path, "");
      addStringSetting(gui, p, config, path, i, Material.NAME_TAG, names.get(i),
        "Enter the new value for " + names.get(i) + ":", value);
    }

    gui.setItem(40, new GUIItem()
      .material(Material.ARROW)
      .name("&e&lBack")
      .lore("&7Return to item settings")
      .clickEvent(ctx -> openItemsMobsConfig(p)));
    fillConfigGui(gui, 45);
    gui.open(p);
  }

  private static void openBlockQuestConfig(Player p) {
    GUI gui = new GUI("&2&lBlock & Quest Settings", GUI.Rows.FIVE).requirePermission(PERMISSION);
    YamlConfiguration config = yamlManager.getInstance().getFileConfig("config");

    addBooleanSetting(gui, p, config, "placing.enabled", 0, Material.BRICKS, true,
      "Placed Block Restoration", () -> openBlockQuestConfig(p));
    addIntegerSetting(gui, p, config, "placing.removeTime", 2, Material.CLOCK,
      "Placed Block Removal Delay", "Enter placed block removal delay in seconds:",
      config.getInt("placing.removeTime", 60), 0);
    addBooleanSetting(gui, p, config, "breaking.enabled", 4, Material.STONE, true,
      "Broken Block Restoration", () -> openBlockQuestConfig(p));
    addIntegerSetting(gui, p, config, "breaking.removeTime", 6, Material.CLOCK,
      "Broken Block Restore Delay", "Enter broken block restore delay in seconds:",
      config.getInt("breaking.removeTime", 60), 0);
    addBooleanSetting(gui, p, config, "quests.npc.ask-before-start", 8, Material.WRITABLE_BOOK, false,
      "Ask Before Starting Quests", () -> openBlockQuestConfig(p));
    addIntegerSetting(gui, p, config, "quests.npc.talk.delay", 10, Material.REPEATER,
      "Quest NPC Talk Delay", "Enter the quest NPC talk delay in ticks:",
      config.getInt("quests.npc.talk.delay", 40), 0);

    gui.setItem(40, new GUIItem()
      .material(Material.ARROW)
      .name("&e&lBack")
      .lore("&7Return to main config menu")
      .clickEvent(ctx -> openConfigMenu(p)));
    fillConfigGui(gui, 45);
    gui.open(p);
  }

  // ------------------------------------------------------------------
  // Player Level Settings
  // ------------------------------------------------------------------

  private static void openPlayerLevelConfig(Player p) {
    GUI gui = new GUI("&8&lPlayer Level Settings", GUI.Rows.FIVE).requirePermission(PERMISSION);
    YamlConfiguration config = yamlManager.getInstance().getFileConfig("config");

    boolean enabled = config.getBoolean("playerLevel.enabled", true);
    int maxLevel = config.getInt("playerLevel.max-level", 100);
    double baseXp = config.getDouble("playerLevel.base-xp", 100);
    double xpPerLevel = config.getDouble("playerLevel.xp-per-level", 50);
    double xpMultiplier = config.getDouble("playerLevel.xp-multiplier", 1.2);

    gui.setItem(0, new GUIItem()
      .material(enabled ? Material.EMERALD : Material.EMERALD_BLOCK)
      .name("&7Player Level System")
      .lore("&7Current: " + (enabled ? "&aEnabled" : "&cDisabled"),
            "",
            "&eClick to toggle")
      .clickEvent(ctx -> {
        yamlManager.getInstance().setEditing(true);
        config.set("playerLevel.enabled", !enabled);
        yamlManager.getInstance().saveData();
        sendConfigMessage(p, "playerLevel.enabledToggle", "&aPlayer level system %state%!", "state", !enabled ? "enabled" : "disabled");
        openPlayerLevelConfig(p);
      }));

    gui.setItem(2, new GUIItem()
      .material(Material.EXPERIENCE_BOTTLE)
      .name("&7Max Player Level")
      .lore("&7Current: &f" + maxLevel,
            "",
            "&eLeft-click to change")
      .clickEvent(ctx -> {
        p.closeInventory();
        sendConfigMessage(p, "playerLevel.maxPrompt", "&7Enter the maximum player level:");
        ChatInputManager.waitForNextMessage(p, PERMISSION, (pl, msg) -> {
          try {
            int value = Integer.parseInt(io.RPGCraft.FableCraft.RPGCraft.plaintext(msg).toString());
            yamlManager.getInstance().setEditing(true);
            config.set("playerLevel.max-level", value);
            yamlManager.getInstance().saveData();
            sendConfigMessage(pl, "playerLevel.maxSet", "&aMax player level set to %value%!", "value", value);
          } catch (NumberFormatException e) {
            sendConfigMessage(pl, "invalidNumber", "&cInvalid number!");
          }
        });
      }));

    gui.setItem(4, new GUIItem()
      .material(Material.GLOW_INK_SAC)
      .name("&7Base XP")
      .lore("&7Current: &f" + baseXp,
            "&7XP needed for level 1 -> 2",
            "",
            "&eLeft-click to change")
      .clickEvent(ctx -> {
        p.closeInventory();
        sendConfigMessage(p, "playerLevel.basePrompt", "&7Enter the base XP requirement:");
        ChatInputManager.waitForNextMessage(p, PERMISSION, (pl, msg) -> {
          try {
            double value = Double.parseDouble(io.RPGCraft.FableCraft.RPGCraft.plaintext(msg).toString());
            yamlManager.getInstance().setEditing(true);
            config.set("playerLevel.base-xp", value);
            yamlManager.getInstance().saveData();
            sendConfigMessage(pl, "playerLevel.baseSet", "&aBase XP set to %value%!", "value", value);
          } catch (NumberFormatException e) {
            sendConfigMessage(pl, "invalidNumber", "&cInvalid number!");
          }
        });
      }));

    gui.setItem(6, new GUIItem()
      .material(Material.SLIME_BALL)
      .name("&7XP Per Level")
      .lore("&7Current: &f" + xpPerLevel,
            "&7Additional XP per level",
            "",
            "&eLeft-click to change")
      .clickEvent(ctx -> {
        p.closeInventory();
        sendConfigMessage(p, "playerLevel.perLevelPrompt", "&7Enter the XP per level:");
        ChatInputManager.waitForNextMessage(p, PERMISSION, (pl, msg) -> {
          try {
            double value = Double.parseDouble(io.RPGCraft.FableCraft.RPGCraft.plaintext(msg).toString());
            yamlManager.getInstance().setEditing(true);
            config.set("playerLevel.xp-per-level", value);
            yamlManager.getInstance().saveData();
            sendConfigMessage(pl, "playerLevel.perLevelSet", "&aXP per level set to %value%!", "value", value);
          } catch (NumberFormatException e) {
            sendConfigMessage(pl, "invalidNumber", "&cInvalid number!");
          }
        });
      }));

    gui.setItem(8, new GUIItem()
      .material(Material.MAGENTA_CONCRETE_POWDER)
      .name("&7XP Multiplier")
      .lore("&7Current: &f" + xpMultiplier,
            "&7Exponential multiplier per level",
            "",
            "&eLeft-click to change")
      .clickEvent(ctx -> {
        p.closeInventory();
        sendConfigMessage(p, "playerLevel.multiplierPrompt", "&7Enter the XP multiplier:");
        ChatInputManager.waitForNextMessage(p, PERMISSION, (pl, msg) -> {
          try {
            double value = Double.parseDouble(io.RPGCraft.FableCraft.RPGCraft.plaintext(msg).toString());
            yamlManager.getInstance().setEditing(true);
            config.set("playerLevel.xp-multiplier", value);
            yamlManager.getInstance().saveData();
            sendConfigMessage(pl, "playerLevel.multiplierSet", "&aXP multiplier set to %value%!", "value", value);
          } catch (NumberFormatException e) {
            sendConfigMessage(pl, "invalidNumber", "&cInvalid number!");
          }
        });
      }));

    addDoubleSetting(gui, p, config, "playerLevel.vanilla-xp-multiplier", 18,
      Material.EXPERIENCE_BOTTLE, "Vanilla XP Multiplier",
      "Enter the multiplier for vanilla XP:", config.getDouble("playerLevel.vanilla-xp-multiplier", 1.0), 0);
    addDoubleSetting(gui, p, config, "playerLevel.skill-xp-multiplier", 20,
      Material.ENCHANTED_BOOK, "Skill XP Multiplier",
      "Enter the multiplier for skill XP:", config.getDouble("playerLevel.skill-xp-multiplier", 0.5), 0);
    addDoubleSetting(gui, p, config, "playerLevel.skill-levelup-bonus", 22,
      Material.GOLDEN_APPLE, "Skill Level-Up XP Bonus",
      "Enter the player-level XP bonus for a skill level-up:",
      config.getDouble("playerLevel.skill-levelup-bonus", 100), 0);
    addBooleanSetting(gui, p, config, "playerLevel.bossbar.enabled", 24,
      Material.BEACON, true, "Player Level Boss Bar", () -> openPlayerLevelConfig(p));
    addStringSetting(gui, p, config, "playerLevel.bossbar.title", 26, Material.NAME_TAG,
      "Boss Bar Title", "Enter the boss bar title template:",
      config.getString("playerLevel.bossbar.title", "&6⭐ &fPlayer Level %level% &8| &f%xp%/%required% XP"));
    addChoiceSetting(gui, p, config, "playerLevel.bossbar.color", 28, Material.GREEN_DYE,
      "Boss Bar Color", "Enter a boss bar color:", config.getString("playerLevel.bossbar.color", "GREEN"),
      List.of("PINK", "BLUE", "RED", "GREEN", "YELLOW", "PURPLE", "WHITE"));
    addChoiceSetting(gui, p, config, "playerLevel.bossbar.style", 30, Material.IRON_BARS,
      "Boss Bar Style", "Enter a boss bar style:", config.getString("playerLevel.bossbar.style", "PROGRESS"),
      List.of("PROGRESS", "NOTCHED_6", "NOTCHED_10", "NOTCHED_12", "NOTCHED_20"));
    addIntegerSetting(gui, p, config, "playerLevel.bossbar.duration-ticks", 32,
      Material.CLOCK, "Boss Bar Duration", "Enter the boss bar duration in ticks:",
      config.getInt("playerLevel.bossbar.duration-ticks", 80), 1);

    // Back button
    gui.setItem(40, new GUIItem()
      .material(Material.ARROW)
      .name("&e&lBack")
      .lore("&7Return to main config menu")
      .clickEvent(ctx -> openConfigMenu(p)));

    for (int i = 0; i < 45; i++) {
      if (gui.getInventory().getItem(i) != null) continue;
      gui.setItem(i, new GUIItem()
        .material(Material.GRAY_STAINED_GLASS_PANE)
        .name("&8."));
    }

    gui.open(p);
  }

  private static void addStringSetting(GUI gui, Player player, YamlConfiguration config, String path,
                                       int slot, Material material, String name, String prompt,
                                       String defaultValue) {
    String current = config.getString(path, defaultValue);
    gui.setItem(slot, new GUIItem()
      .material(material)
      .name("&7" + name)
      .lore("&7Current: &f" + current,
        "",
        "&eClick to change via chat")
      .clickEvent(ctx -> {
        player.closeInventory();
        player.sendMessage(RPGCraft.MM(prompt));
        ChatInputManager.waitForNextMessage(player, PERMISSION, (pl, msg) -> {
          String value = RPGCraft.plaintext(msg).toString();
          yamlManager.getInstance().setEditing(true);
          config.set(path, value);
          yamlManager.getInstance().saveData();
          pl.sendMessage(RPGCraft.MM("&a" + name + " updated."));
        });
      }));
  }

  private static void addListSetting(GUI gui, Player player, YamlConfiguration config, String path,
                                     int slot, Material material, String name, String delimiter,
                                     String prompt) {
    List<String> current = config.getStringList(path);
    gui.setItem(slot, new GUIItem()
      .material(material)
      .name("&7" + name)
      .lore("&7Current: &f" + String.join(delimiter.equals("|") ? " | " : delimiter + " ", current),
        "",
        "&eClick to edit the list via chat")
      .clickEvent(ctx -> {
        player.closeInventory();
        player.sendMessage(RPGCraft.MM(prompt));
        ChatInputManager.waitForNextMessage(player, PERMISSION, (pl, msg) -> {
          List<String> values = parseDelimitedList(RPGCraft.plaintext(msg).toString(), delimiter);
          yamlManager.getInstance().setEditing(true);
          config.set(path, values);
          yamlManager.getInstance().saveData();
          pl.sendMessage(RPGCraft.MM("&a" + name + " updated."));
        });
      }));
  }

  static List<String> parseDelimitedList(String input, String delimiter) {
    if (input.isBlank()) return List.of();
    return Arrays.stream(input.split(Pattern.quote(delimiter), -1))
      .map(String::trim)
      .toList();
  }

  private static void addIntegerSetting(GUI gui, Player player, YamlConfiguration config, String path,
                                        int slot, Material material, String name, String prompt,
                                        int current, int minimum) {
    gui.setItem(slot, new GUIItem()
      .material(material)
      .name("&7" + name)
      .lore("&7Current: &f" + current,
        "",
        "&eClick to change via chat")
      .clickEvent(ctx -> {
        player.closeInventory();
        player.sendMessage(RPGCraft.MM(prompt));
        ChatInputManager.waitForNextMessage(player, PERMISSION, (pl, msg) -> {
          try {
            int value = Integer.parseInt(RPGCraft.plaintext(msg).toString().trim());
            if (value < minimum) throw new NumberFormatException();
            yamlManager.getInstance().setEditing(true);
            config.set(path, value);
            yamlManager.getInstance().saveData();
            pl.sendMessage(RPGCraft.MM(NumberUtils.formatNumbersInText(
              "&a" + name + " set to " + value + "."
            )));
          } catch (NumberFormatException e) {
            pl.sendMessage(RPGCraft.MM("&cInvalid number. Enter a whole number of at least " + minimum + "."));
          }
        });
      }));
  }

  private static void addDoubleSetting(GUI gui, Player player, YamlConfiguration config, String path,
                                       int slot, Material material, String name, String prompt,
                                       double current, double minimum) {
    gui.setItem(slot, new GUIItem()
      .material(material)
      .name("&7" + name)
      .lore("&7Current: &f" + current,
        "",
        "&eClick to change via chat")
      .clickEvent(ctx -> {
        player.closeInventory();
        player.sendMessage(RPGCraft.MM(prompt));
        ChatInputManager.waitForNextMessage(player, PERMISSION, (pl, msg) -> {
          try {
            double value = Double.parseDouble(RPGCraft.plaintext(msg).toString().trim());
            if (!Double.isFinite(value) || value < minimum) throw new NumberFormatException();
            yamlManager.getInstance().setEditing(true);
            config.set(path, value);
            yamlManager.getInstance().saveData();
            pl.sendMessage(RPGCraft.MM(NumberUtils.formatNumbersInText(
              "&a" + name + " set to " + value + "."
            )));
          } catch (NumberFormatException e) {
            pl.sendMessage(RPGCraft.MM(NumberUtils.formatNumbersInText(
              "&cInvalid number. Enter a number of at least " + minimum + "."
            )));
          }
        });
      }));
  }

  private static void addBooleanSetting(GUI gui, Player player, YamlConfiguration config, String path,
                                        int slot, Material material, boolean defaultValue, String name,
                                        Runnable reopen) {
    boolean current = config.getBoolean(path, defaultValue);
    gui.setItem(slot, new GUIItem()
      .material(current ? material : Material.GRAY_DYE)
      .name("&7" + name)
      .lore("&7Current: " + (current ? "&aEnabled" : "&cDisabled"),
        "",
        "&eClick to toggle")
      .clickEvent(ctx -> {
        yamlManager.getInstance().setEditing(true);
        config.set(path, !current);
        yamlManager.getInstance().saveData();
        reopen.run();
      }));
  }

  private static void addChoiceSetting(GUI gui, Player player, YamlConfiguration config, String path,
                                       int slot, Material material, String name, String prompt,
                                       String current, List<String> choices) {
    gui.setItem(slot, new GUIItem()
      .material(material)
      .name("&7" + name)
      .lore("&7Current: &f" + current,
        "&7Options: &f" + String.join(", ", choices),
        "",
        "&eClick to change via chat")
      .clickEvent(ctx -> {
        player.closeInventory();
        player.sendMessage(RPGCraft.MM(prompt + " Options: " + String.join(", ", choices)));
        ChatInputManager.waitForNextMessage(player, PERMISSION, (pl, msg) -> {
          String input = RPGCraft.plaintext(msg).toString().trim();
          String value = choices.stream()
            .filter(choice -> choice.equalsIgnoreCase(input))
            .findFirst()
            .orElse(null);
          if (value == null) {
            pl.sendMessage(RPGCraft.MM("&cInvalid option. Choose one of: " + String.join(", ", choices)));
            return;
          }
          yamlManager.getInstance().setEditing(true);
          config.set(path, value);
          yamlManager.getInstance().saveData();
          pl.sendMessage(RPGCraft.MM(NumberUtils.formatNumbersInText(
            "&a" + name + " set to " + value + "."
          )));
        });
      }));
  }

  private static void fillConfigGui(GUI gui, int size) {
    for (int i = 0; i < size; i++) {
      if (gui.getInventory().getItem(i) != null) continue;
      gui.setItem(i, new GUIItem()
        .material(Material.GRAY_STAINED_GLASS_PANE)
        .name("&8."));
    }
  }

  private static void sendConfigMessage(Player player, String key, String fallback, Object... replacements) {
    Map<String, Object> placeholders = new HashMap<>();
    for (int i = 0; i + 1 < replacements.length; i += 2) {
      placeholders.put(String.valueOf(replacements[i]), replacements[i + 1]);
    }
    yamlGetter.sendMessage(player, "messages.configMenu." + key, fallback, placeholders);
  }
}
