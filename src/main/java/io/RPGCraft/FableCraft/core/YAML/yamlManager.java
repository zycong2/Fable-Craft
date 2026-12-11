package io.RPGCraft.FableCraft.core.YAML;

import io.RPGCraft.FableCraft.RPGCraft;
import io.RPGCraft.FableCraft.core.CustomEnchantments;
import io.RPGCraft.FableCraft.core.CustomItemRecipeUnlocks;
import io.RPGCraft.FableCraft.core.Helpers.PDCHelper;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemAttributeModifiers;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.logging.Logger;

import static io.RPGCraft.FableCraft.RPGCraft.*;
import static org.bukkit.Bukkit.getLogger;
import static org.bukkit.Bukkit.getServer;

public class yamlManager {
    private static FileConfiguration fileConfig;
    private static File cfile;

    private static yamlManager myInstance;
    private boolean isEditing = false;
    private String lastLoadErrorFile;

    private yamlManager() {}

    public static yamlManager getInstance() {
      if (myInstance == null){
        myInstance = new yamlManager();
      }
      return myInstance;
    }

    public void setEditing(boolean val){
      isEditing = val;
    }
    public boolean getEditing(){
      return isEditing;
    }

    public String getLastLoadErrorFile() {
      return lastLoadErrorFile;
    }

    public synchronized boolean saveData() {
        boolean ok = true;
        for (String config : RPGCraft.yamlFiles) {
            cfile = new File(RPGCraft.getPlugin().getDataFolder().getAbsolutePath(), config + ".yml");
            try {
                YamlConfiguration configuration = getFileConfig(config);
                if (configuration == null) {
                  Bukkit.getLogger().severe("Could not find loaded YAML configuration for " + config + ".yml");
                  ok = false;
                } else {
                  configuration.save(cfile);
                }
            } catch (IOException e) {
              Bukkit.getLogger().severe("Failed to save " + cfile.getName() + ": " + e.getMessage());
              ok = false;
            }
        }

        for (String folder : DBFolders){
          File dbFolder = new File(RPGCraft.getPlugin().getDataFolder().getAbsolutePath(), folder);
          int count = 0;
          for (File config : getAllFiles(dbFolder) ){
            YamlConfiguration configuration = getFileConfig(folder, count++);
            if (configuration == null) {
              Bukkit.getLogger().severe("Could not find loaded YAML configuration for " + config.getPath());
              ok = false;
              continue;
            }
            try {
              configuration.save(config);
            } catch (IOException e) {
              Bukkit.getLogger().severe("Failed to save " + config.getPath() + ": " + e.getMessage());
              ok = false;
            }
          }
        }

        return ok;
    }

    public synchronized boolean saveConfig(String config) {
      if (!RPGCraft.yamlFiles.contains(config)) return false;

      YamlConfiguration configuration = getFileConfig(config);
      if (configuration == null) return false;

      File configFile = new File(RPGCraft.getPlugin().getDataFolder(), config + ".yml");
      try {
        configuration.save(configFile);
        return true;
      } catch (IOException e) {
        Bukkit.getLogger().severe("Failed to save " + configFile.getName() + ": " + e.getMessage());
        return false;
      }
    }

    public boolean loadData() {
        Bukkit.getLogger().info("");
        List<String> toReset = new ArrayList<>();
        List<YamlConfiguration> previousConfigurations = new ArrayList<>(RPGCraft.fileConfigurationList);
        Map<String, List<YamlConfiguration>> previousDBConfigurations = new HashMap<>(RPGCraft.DBFileConfiguration);
        lastLoadErrorFile = null;

        // Clear old data before reloading to prevent stale entries on reload.
        RPGCraft.fileConfigurationList.clear();
        RPGCraft.DBFileConfiguration.clear();

        for (String config : RPGCraft.yamlFiles) {
            RPGCraft.fileConfigurationList.add(new YamlConfiguration());
            cfile = new File(RPGCraft.getPlugin().getDataFolder().getAbsolutePath(), config + ".yml");
            if (cfile.exists()) {
                int index = 0;
                for (String s : RPGCraft.yamlFiles) {
                    if (Objects.equals(s, config)) { break; }
                    index++;
                }
                YamlConfiguration loaded = loadYamlConfiguration(cfile);
                if (loaded == null) {
                  restoreConfigurations(previousConfigurations, previousDBConfigurations);
                  return false;
                }
                RPGCraft.fileConfigurationList.set(index, loaded);
                // If the file exists but is completely empty, fill it with defaults
                if (loaded.getKeys(true).isEmpty()) {
                  toReset.add(config);
                  Bukkit.getLogger().info("Config file '" + config + ".yml' is empty — filling with defaults.");
                }
            }
            else {
              try {
                cfile.getParentFile().mkdirs();
                if (cfile.createNewFile()) {
                  Bukkit.getLogger().info("Successfully made the '" + config + "' config folder.");
                  toReset.add(config);
                } else {
                  Bukkit.getLogger().severe("Could not make the '" + config + "' config folder.");
                }
              } catch (IOException ignored){}
            }
        }
        for(String s : DBFolders){
          File folder = new File(RPGCraft.getPlugin().getDataFolder().getAbsolutePath(), s);
          File defaultFile = new File(folder.getAbsolutePath(), "Default.yml");

          if (!folder.exists()){
            folder.mkdirs();
          }

          List<YamlConfiguration> list;

          if(!defaultFile.exists()){
            try{
              defaultFile.createNewFile();
              toReset.add(s);

              Bukkit.getLogger().info("Successfully made the '" + s + "' config data folder.");

              list = List.of(new YamlConfiguration());
            }catch (Exception e){
              Bukkit.getLogger().severe("Could not create data folder '" + s + "'.");
              e.printStackTrace();
              list = List.of();
            }
          }
          else {
            list = getAllFilesConfig(folder);
            if (lastLoadErrorFile != null) {
              restoreConfigurations(previousConfigurations, previousDBConfigurations);
              return false;
            }
            // If Default.yml exists but is completely empty, fill it with defaults
            if (!list.isEmpty() && list.get(0).getKeys(true).isEmpty()) {
              toReset.add(s);
              Bukkit.getLogger().info("Config file '" + s + "/Default.yml' is empty — filling with defaults.");
            }
          }
          DBFileConfiguration.put(s, list);
        }
        Bukkit.getLogger().info(DBFileConfiguration.toString());

        Bukkit.getLogger().info("");
        setEditing(true);
        for (String s : toReset){
          try {
            setDefaults(s);
            // Save the defaults to disk so the file is no longer empty
            if (RPGCraft.yamlFiles.contains(s)) {
              cfile = new File(RPGCraft.getPlugin().getDataFolder().getAbsolutePath(), s + ".yml");
              getFileConfig(s).save(cfile);
            } else if (RPGCraft.DBFolders.contains(s)) {
              File dbFolder = new File(RPGCraft.getPlugin().getDataFolder().getAbsolutePath(), s);
              cfile = new File(dbFolder.getAbsolutePath(), "Default.yml");
              getFileConfig(s, 0).save(cfile);
            }
            Bukkit.getLogger().info("Successfully set the default of the '" + s + "' config folder. ");
          } catch (NullPointerException e) {
            Bukkit.getLogger().warning("Failed to set the default of the '" + s + "' config folder.");
          } catch (IOException e) {
            Bukkit.getLogger().warning("Failed to save the '" + s + "' config file after setting defaults.");
          }
        }
        setEditing(false);
        Bukkit.getLogger().info("");

        // Refresh config and message defaults on every startup so existing files
        // receive new keys without replacing values customized by server owners.
        if (!setDefaults("config")) return false;
        if (!setDefaults("messages")) return false;

        return true;
    }

    @SuppressWarnings("DataFlowIssue")
    public boolean setDefaults(String fileName) {
        switch (fileName) {
          case("messages"): {
            {
              getFileConfig("messages").addDefault("messages.joinMessage", "&6%target% &ajoined the game!");
              getFileConfig("messages").addDefault("messages.firstJoinMessage", "&6%target% &ajoined the server for the first time!");
              getFileConfig("messages").addDefault("messages.quitMessage", "&6%target%&a left!");
              getFileConfig("messages").addDefault("messages.error.noPermissionCraft", "&cYou don't have permission to make this item!");
              getFileConfig("messages").addDefault("messages.error.noPermission", "&cYou don't have permission to execute this command!");
              getFileConfig("messages").addDefault("messages.error.noValidArgument", "&cInvalid arguments!");
              getFileConfig("messages").addDefault("messages.error.noLootTable", "&cThis block doesn't have a loot table!");
              getFileConfig("messages").addDefault("messages.error.questAlreadyStarted", "&cYou already activated this quest!");
              getFileConfig("messages").addDefault("messages.error.questNotStarted", "&cYou don't have a quest active with this name!");
              getFileConfig("messages").addDefault("messages.info.resetSuccess", "&aSuccessfully reset the stats of %target%!");
              getFileConfig("messages").addDefault("messages.info.randomItems.enabled", "&aEnabled random items!");
              getFileConfig("messages").addDefault("messages.info.randomItems.disabled", "&aDisabled random items!");
              getFileConfig("messages").addDefault("messages.info.perlinCylSuccess", "&aSuccessfully made a perlin cylinder!");
              getFileConfig("messages").addDefault("messages.info.quests.start", "&aNew quest started!");
              getFileConfig("messages").addDefault("messages.info.quests.disband", "&aYou successfully disbanded this quest!");
              getFileConfig("messages").addDefault("messages.info.quests.completed", "&aYou successfully completed a quest!");
              getFileConfig("messages").addDefault("messages.info.quests.track", "&aTracking quest: &f%quest%");

              getFileConfig("messages").addDefault("messages.itemeditor.rename.success", "&aYou successfully renamed this item!");
              getFileConfig("messages").addDefault("messages.itemeditor.rename.info", "&rRename the item to anything you want. Use anything you want hex color? Fine by me.");
              getFileConfig("messages").addDefault("messages.itemeditor.enchants.success", "&aYou successfully add/set/remove enchant this item!");
              getFileConfig("messages").addDefault("messages.itemeditor.enchants.notFound", "&aThere no such enchantment in this item!");
              getFileConfig("messages").addDefault("messages.itemeditor.enchants.info", "&rFirst enter the enchantment you want to add/set, then enter the level of the enchantment. &cExample: &fsharpness 5");
              getFileConfig("messages").addDefault("messages.itemeditor.custommodel.success", "&aYou successfully change the custom model data of this item!");
              getFileConfig("messages").addDefault("messages.itemeditor.custommodel.info", "&rEnter an Integer value for the custom model data. 0 to remove");
              getFileConfig("messages").addDefault("messages.itemeditor.craftingperm.success", "&aYou successfully change the crafting permission of this item!");
              getFileConfig("messages").addDefault("messages.itemeditor.craftingperm.info", "&rEnter the permission you want to set for this item (Enter remove to remove this). &cExample: &fcraft.wooden_sword");
              getFileConfig("messages").addDefault("messages.itemeditor.lore.success", "&aYou successfully changed the lore of this item");
              getFileConfig("messages").addDefault("messages.itemeditor.lore.info", "&rTo change the lore please enter one of the commands<newline>" +
                                                                                                      "#ADD <line> - add a new lore line<newline>" +
                                                                                                      "#SET <index> <line> - set a existing line or new one I forgot to put a check<newline>" +
                                                                                                      "#REMOVE <index> - remove a line of lore<newline>");
              getFileConfig("messages").addDefault("messages.itemeditor.general.noSpace", "&cYou cannot have space in your message!");
              getFileConfig("messages").addDefault("messages.itemeditor.general.fail", "&cYou failed to edit this item!");
              getFileConfig("messages").addDefault("messages.itemeditor.noItemSelected", "&cError: No item selected (or it no longer exists)!");
              getFileConfig("messages").addDefault("messages.itemeditor.itemNotFound", "&cCouldn't find that item in the item database.");
              getFileConfig("messages").addDefault("messages.itemeditor.input.current", "&7Current: &f%value%   (type cancel to go back)");
              getFileConfig("messages").addDefault("messages.itemeditor.input.cancelHint", "&7Type &fcancel &7to go back.");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.lore", "&7Also: &f#CLEAR &7removes all lore lines.");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.rarity", "&7Enter a rarity: &f%values%&7, or &fremove&7.");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.group", "&7Enter a group name, or &fremove&7.");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.enchantments", "&7Level &f0 &7removes the enchantment.");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.hideFlags", "&7Enter a flag to toggle it: &f%values%");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.stats", "&7Decimals are allowed. Type &fremove &7to delete the stat.");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.recipeType", "&7Enter &fshaped&7, &fshapeless &7or &fremove &7(disables the recipe).");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.recipeShape", "&7Rows separated by &f| &7and &f_ &7for an empty slot. Example: &f__W|_W_|S__");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.recipeIngredients", "&7Shaped: &f#ADD W:OAK_PLANKS &7(letter:item)\n&7Shapeless: &f#ADD DIAMOND:5 &7(item:amount)\n&7Use a custom item's ItemID instead of a material if needed.\n&7Also: &f#SET <n> <entry>&7, &f#REMOVE <n>&7, &f#CLEAR");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.color", "&7Enter &fR,G,B &7(0-255) or a hex like &f#FF8800&7, or &fremove&7. Leather armor only.");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.bookTitle", "&7Enter the title, or &fremove&7. Written books only.");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.bookAuthor", "&7Enter the author, or &fremove&7. Written books only.");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.bookPages", "&7#ADD <text>&7, &f#SET <n> <text>&7, &f#REMOVE <n>&7, &f#CLEAR\n&7Write &f\\n &7for a new line inside a page. Written books only.");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.nutrition", "&7Enter a whole number, or &fremove&7.");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.useCooldown", "&7Enter cooldown in seconds (e.g. &f2.5&7), or &fremove&7.");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.swingAnimation", "&7Enter type: &fDEFAULT&7, &fBOW&7, &fSPEAR&7, &fTOTEM&7, &fCROSSBOW&7, or &fremove&7.");
              getFileConfig("messages").addDefault("messages.itemeditor.input.extra.piercingWeapon", "&7Enter &ftrue &7or &ffalse&7, or &fremove&7.");
              getFileConfig("messages").addDefault("messages.itemeditor.value.removed", "&a%label% removed.");
              getFileConfig("messages").addDefault("messages.itemeditor.value.set", "&a%label% set to &f%value%");
              getFileConfig("messages").addDefault("messages.itemeditor.rarity.removed", "&aRarity removed.");
              getFileConfig("messages").addDefault("messages.itemeditor.rarity.invalid", "&cUnknown rarity. Options: &f%options%");
              getFileConfig("messages").addDefault("messages.itemeditor.rarity.set", "&aRarity set to &f%value%");
              getFileConfig("messages").addDefault("messages.itemeditor.cooldown.invalidNumber", "&cEnter a number (e.g. 2.5 for 2.5 seconds).");
              getFileConfig("messages").addDefault("messages.itemeditor.cooldown.negative", "&cCooldown must be 0 or greater.");
              getFileConfig("messages").addDefault("messages.itemeditor.cooldown.set", "&aUse cooldown set to &f%value%s");
              getFileConfig("messages").addDefault("messages.itemeditor.animation.invalid", "&cUnknown animation type. Options: &fDEFAULT, BOW, SPEAR, TOTEM, CROSSBOW");
              getFileConfig("messages").addDefault("messages.itemeditor.piercing.invalid", "&cEnter &ftrue &cor &ffalse&c.");
              getFileConfig("messages").addDefault("messages.itemeditor.color.invalid", "&cInvalid color. Use &fR,G,B &c(0-255) or a hex like &f#FF8800&c.");
              getFileConfig("messages").addDefault("messages.itemeditor.hide.invalid", "&cUnknown flag. Options: &f%options%");
              getFileConfig("messages").addDefault("messages.itemeditor.hide.updated", "&a%flag% is now %state%");
              getFileConfig("messages").addDefault("messages.itemeditor.pages.updated", "&aPages updated.");
              getFileConfig("messages").addDefault("messages.itemeditor.ingredients.updated", "&aIngredients updated. &7(Recipe changes apply after a restart/reload.)");
              getFileConfig("messages").addDefault("messages.itemeditor.lists.unknownCommand", "&cUnknown command. Use &f#ADD&c, &f#SET&c, &f#REMOVE &cor &f#CLEAR&c.");
              getFileConfig("messages").addDefault("messages.itemeditor.lists.emptyLine", "&cThat line is empty.");
              getFileConfig("messages").addDefault("messages.itemeditor.lists.validation", "&c%error%");
              getFileConfig("messages").addDefault("messages.itemeditor.recipe.type.set", "&aRecipe type set to &f%type%&a. &7(Recipe changes apply after a restart/reload.)");
              getFileConfig("messages").addDefault("messages.itemeditor.recipe.disabled", "&aRecipe disabled.");
              getFileConfig("messages").addDefault("messages.itemeditor.recipe.shape.removed", "&aRecipe shape removed.");
              getFileConfig("messages").addDefault("messages.itemeditor.recipe.shape.invalid", "&cInvalid shape. Use 1-3 rows of 1-3 characters, all the same length. Example: &f__W|_W_|S__");
              getFileConfig("messages").addDefault("messages.itemeditor.recipe.shape.set", "&aRecipe shape set to &f%shape%&a. &7(Recipe changes apply after a restart/reload.)");
              getFileConfig("messages").addDefault("messages.itemeditor.create.invalidId", "&cThe id can only contain letters, numbers, '_' and '-'.");
              getFileConfig("messages").addDefault("messages.itemeditor.create.duplicate", "&cAn item with that id already exists.");
              getFileConfig("messages").addDefault("messages.itemeditor.create.success", "&aItem created! (only the ID for now, edit it to be useful)");
              getFileConfig("messages").addDefault("messages.itemeditor.rebuild.failed", "&cCouldn't rebuild the item, check the console for details.");
              getFileConfig("messages").addDefault("messages.itemeditor.stats.success", "&aYou successfully set the stats value!");
              getFileConfig("messages").addDefault("messages.itemeditor.stats.info", "&rEnter the stat value");
              getFileConfig("messages").addDefault("messages.itemeditor.createItem", "&rPlease send the id/name of the item");
              getFileConfig("messages").addDefault("messages.itemeditor.type.success", "&aYou successfully set the new item type!");
              getFileConfig("messages").addDefault("messages.itemeditor.type.info", "&rEnter the new item type of the item in the chat.");
              getFileConfig("messages").addDefault("messages.itemeditor.type.fail", "&rUnknown item type, using the previous item type.");

              getFileConfig("messages").addDefault("messages.mobEditor.create.info", "&rPlease send the id/name of the mob you want to create.");
              getFileConfig("messages").addDefault("messages.mobEditor.create.success", "&aSuccessfully made the mob.");
              getFileConfig("messages").addDefault("messages.mobEditor.lootTable.success", "&aSuccessfully set the loot table of the entity.");
              getFileConfig("messages").addDefault("messages.mobEditor.lootTable.info", "&rEnter the name of the loot table you want to use for this mob.");
              getFileConfig("messages").addDefault("messages.mobEditor.health.success", "&aSuccessfully set the health of the mob.");
              getFileConfig("messages").addDefault("messages.mobEditor.health.fail", "&cFailed to set the health for the mob, nothing has changed.");
              getFileConfig("messages").addDefault("messages.mobEditor.health.info", "&rEnter the health for the mob in numbers.");
              getFileConfig("messages").addDefault("messages.mobEditor.damage.success", "&aSuccessfully set the damage of the mob.");
              getFileConfig("messages").addDefault("messages.mobEditor.damage.fail", "&cFailed to set the damage for the mob, nothing has changed.");
              getFileConfig("messages").addDefault("messages.mobEditor.damage.info", "&rEnter the damage for the mob in numbers.");
              getFileConfig("messages").addDefault("messages.mobEditor.speed.success", "&aSuccessfully set the speed of the mob.");
              getFileConfig("messages").addDefault("messages.mobEditor.speed.fail", "&cFailed to set the speed for the mob, nothing has changed.");
              getFileConfig("messages").addDefault("messages.mobEditor.speed.info", "&rEnter the speed for the mob in numbers.");
              getFileConfig("messages").addDefault("messages.mobEditor.type.success", "&aSuccessfully set the type of the mob.");
              getFileConfig("messages").addDefault("messages.mobEditor.type.fail", "&cFailed to set the type for the mob, nothing has changed.");
              getFileConfig("messages").addDefault("messages.mobEditor.type.info", "&rEnter the type for the mob.");
              getFileConfig("messages").addDefault("messages.mobEditor.rename.success", "&aSuccessfully renamed mob.");
              getFileConfig("messages").addDefault("messages.mobEditor.rename.info", "&rEnter the new name for the mob.");
              getFileConfig("messages").addDefault("messages.mobEditor.customName.rename.success", "&aSuccessfully set the custom name of the mob.");
              getFileConfig("messages").addDefault("messages.mobEditor.cancelHint", "&7Type &acancel&7 to go back.");
              getFileConfig("messages").addDefault("messages.mobEditor.spawnPoint.removed", "&aRemoved spawn point #%count%");
              getFileConfig("messages").addDefault("messages.mobEditor.spawnPoint.added", "&aAdded spawn point #%count% at %x%, %y%, %z%");
              getFileConfig("messages").addDefault("messages.mobEditor.delete.confirm", "&cClick &fDelete Mob &cagain to permanently delete &f%mob%&c.");
              getFileConfig("messages").addDefault("messages.mobEditor.delete.success", "&aDeleted mob &f%mob%&a.");
              getFileConfig("messages").addDefault("messages.mobEditor.number.allowedRange", "&7Allowed range: &f%min% - %max%&7. Type &acancel&7 to go back.");
              getFileConfig("messages").addDefault("messages.mobEditor.create.invalidId", "&cUse only letters, numbers, - and _ (max 32 characters). Try again or type &acancel&c.");
              getFileConfig("messages").addDefault("messages.mobEditor.create.duplicate", "&cA mob with that ID already exists. Try another or type &acancel&c.");

              // ======================================================================
              // GENERAL COMMAND MESSAGES
              // ======================================================================
              getFileConfig("messages").addDefault("messages.general.onlyPlayers", "&cThis command can only be used by players.");
              getFileConfig("messages").addDefault("messages.general.consoleNoPermission", "&cYou don't have permission.");
              getFileConfig("messages").addDefault("messages.ban.invalidDuration", "&cInvalid duration format. Use something like '1d2h30m' (days, hours, minutes).");
              getFileConfig("messages").addDefault("messages.ban.kick", "&cYou have been temporarily banned for %duration%.\nReason: %reason%\nExpires: %expires%");
              getFileConfig("messages").addDefault("messages.ban.temporary.success", "&aTemporarily banned %player% for %duration%. Reason: %reason%");
              getFileConfig("messages").addDefault("messages.lootTable.exists", "&7This block has loot table &e%table%");
              getFileConfig("messages").addDefault("messages.lootTable.xpReceived", "&aYou received &e%amount% XP&a!");

              // ======================================================================
              // EDITOR COMMAND
              // ======================================================================
              getFileConfig("messages").addDefault("messages.editor.noPermission", "&cYou don't have permission to access editors!");
              getFileConfig("messages").addDefault("messages.editor.itemdb.noPermission", "&cYou don't have permission to access the ItemDB editor!");
              getFileConfig("messages").addDefault("messages.editor.config.noPermission", "&cYou don't have permission to access the config editor!");
              getFileConfig("messages").addDefault("messages.editor.crafting.noPermission", "&cYou don't have permission to access the crafting editor!");
              getFileConfig("messages").addDefault("messages.editor.enchantments.noPermission", "&cYou don't have permission to browse enchantments!");
              getFileConfig("messages").addDefault("messages.editor.advancements.noPermission", "&cYou don't have permission to view advancements!");
              getFileConfig("messages").addDefault("messages.editor.mobs.noPermission", "&cYou don't have permission to access the mobs editor!");
              getFileConfig("messages").addDefault("messages.editor.quests.noPermission", "&cYou don't have permission to access the quests editor!");
              getFileConfig("messages").addDefault("messages.editor.lootTables.noPermission", "&cYou don't have permission to access the loot table editor!");
              getFileConfig("messages").addDefault("messages.editor.shops.noPermission", "&cYou don't have permission to access the shop editor!");
              getFileConfig("messages").addDefault("messages.editor.spells.noPermission", "&cYou don't have permission to access the spell editor!");
              getFileConfig("messages").addDefault("messages.editor.unknown", "&cUnknown editor: %name%");
              getFileConfig("messages").addDefault("messages.editor.unknown.help", "&7Type &6/rpgcraft editor&7 for a list of available editors.");
              getFileConfig("messages").addDefault("messages.editor.help.title", "&6&l=== RPGCraft Editors ===");
              getFileConfig("messages").addDefault("messages.editor.help.usage", "&7Open an editor with: &6/rpgcraft editor <name>");
              getFileConfig("messages").addDefault("messages.editor.help.available", "&7Available editors:");
              getFileConfig("messages").addDefault("messages.editor.help.itemdb", "  &fitemdb &8- &7Browse and edit custom items");
              getFileConfig("messages").addDefault("messages.editor.help.config", "  &fconfig &8- &7In-game config menu");
              getFileConfig("messages").addDefault("messages.editor.help.crafting", "  &fcrafting &8- &7Browse crafting stations");
              getFileConfig("messages").addDefault("messages.editor.help.enchantments", "  &fenchantments &8- &7Browse, create, edit, and delete enchantments");
              getFileConfig("messages").addDefault("messages.editor.help.advancements", "  &fadvancements &8- &7Create, edit, and delete achievements");
              getFileConfig("messages").addDefault("messages.editor.help.mobs", "  &fmobs &8- &7Browse and edit custom mobs");
              getFileConfig("messages").addDefault("messages.editor.help.quests", "  &fquests &8- &7View, create, edit, and delete quests");
              getFileConfig("messages").addDefault("messages.editor.help.lootTables", "  &flootTable &8- &7Create and edit loot tables");
              getFileConfig("messages").addDefault("messages.editor.help.shops", "  &fshops &8- &7Create and edit shops");
              getFileConfig("messages").addDefault("messages.editor.help.spells", "  &fspells &8- &7Create and edit spells and effects");

              // ======================================================================
              // NPC COMMANDS
              // ======================================================================
              getFileConfig("messages").addDefault("messages.npc.create.usage", "&fPlease enter the values [/createnpc <name> <skin> <type>]");
              getFileConfig("messages").addDefault("messages.npc.create.invalidType", "&cNot a valid NPC type!");
              getFileConfig("messages").addDefault("messages.npc.create.noCitizens", "&cCitizens is not installed, please install it to use this command");
              getFileConfig("messages").addDefault("messages.npc.skill.usageAdd", "&cUsage: /npc skill add <skillName>");
              getFileConfig("messages").addDefault("messages.npc.skill.added", "&aAdded skill '%name%' to NPC.");
              getFileConfig("messages").addDefault("messages.npc.skill.removed", "&aRemoved skill '%name%' from NPC.");
              getFileConfig("messages").addDefault("messages.npc.skill.removedAll", "&aRemoved all skills from NPC.");
              getFileConfig("messages").addDefault("messages.npc.skill.usageRemove", "&cUsage: /npc skill add|remove <skillName>");
              getFileConfig("messages").addDefault("messages.npc.notFound", "&cNo NPC found nearby.");
              getFileConfig("messages").addDefault("messages.npc.setPDC.set", "&aSet NPC type to &f%type%&a.");
              getFileConfig("messages").addDefault("messages.npc.setPDC.removed", "&aRemoved NPC type.");
              getFileConfig("messages").addDefault("messages.npc.setPDC.usage", "&cUsage: /setpdc set <type>");
 
              // ======================================================================
              // MONEY COMMAND
              // ======================================================================
              getFileConfig("messages").addDefault("messages.money.get", "&a%player% has %amount% money");

              // ======================================================================
              // PARTY COMMANDS
              // ======================================================================
              getFileConfig("messages").addDefault("messages.party.noPermission", "&cYou don't have permission to use party commands!");
              getFileConfig("messages").addDefault("messages.party.invite.usage", "&cUsage: /rpgcraft party invite <player>");
              getFileConfig("messages").addDefault("messages.party.invite.notFound", "&cPlayer not found or offline: %player%");
              getFileConfig("messages").addDefault("messages.party.decline.none", "&cYou have no pending party invites!");
              getFileConfig("messages").addDefault("messages.party.decline.declined", "&cYou declined the party invite from &e%inviter%");
              getFileConfig("messages").addDefault("messages.party.kick.usage", "&cUsage: /rpgcraft party kick <player>");
              getFileConfig("messages").addDefault("messages.party.kick.notFound", "&cPlayer not found or offline: %player%");
              getFileConfig("messages").addDefault("messages.party.list.notInParty", "&cYou are not in a party.");
              getFileConfig("messages").addDefault("messages.party.list.name", "&e&l%name%");
              getFileConfig("messages").addDefault("messages.party.list.leader", "&7Leader: &6%leader%");
              getFileConfig("messages").addDefault("messages.party.list.members", "&7Members:");
              getFileConfig("messages").addDefault("messages.party.list.member", "%status%%player%%role%");
              getFileConfig("messages").addDefault("messages.party.disband.notInParty", "&cYou are not in a party.");
              getFileConfig("messages").addDefault("messages.party.disband.notLeader", "&cOnly the party leader can disband the party.");
              getFileConfig("messages").addDefault("messages.party.unknown", "&cUnknown party subcommand: %sub%");
              getFileConfig("messages").addDefault("messages.party.unknown.help", "&7Available: create, invite, accept, decline, leave, kick, list, disband, gui");

              // ======================================================================
              // RELOAD COMMAND
              // ======================================================================
              getFileConfig("messages").addDefault("messages.reload.failed", "&cFailed to reload YAML files. Check console.");
              getFileConfig("messages").addDefault("messages.reload.success", "&aFableCraft configuration reloaded.");
              getFileConfig("messages").addDefault("messages.reload.error", "&cAn error occurred while reloading FableCraft. Check console.");

              // ======================================================================
              // RESET PDC COMMAND
              // ======================================================================
              getFileConfig("messages").addDefault("messages.resetPDC.success", "&aYou probably didn't want to do this but it has happened now :)");
              getFileConfig("messages").addDefault("messages.resetPDC.success.dev", "&aExcept if you are a dev on this plugin ofc");

              // ======================================================================
              // QUESTS COMMAND
              // ======================================================================
              getFileConfig("messages").addDefault("messages.quests.resetAll", "&aEvery player's quest has been reset!");

              // ======================================================================
              // MOBS COMMAND
              // ======================================================================
              getFileConfig("messages").addDefault("messages.mobs.onlyPlayers", "&cOnly players can use this.");
              getFileConfig("messages").addDefault("messages.mobs.spawn.usage", "&cUsage: /mobs spawn <mob>");
              getFileConfig("messages").addDefault("messages.mobs.killAll.success", "&aKilled all custom mobs.");
              getFileConfig("messages").addDefault("messages.mobs.reload.success", "&aReloaded random spawns and spawn points.");
              getFileConfig("messages").addDefault("messages.mobs.addSpawn.usage", "&cUsage: /mobs addspawn <mob>  (uses your current position)");
              getFileConfig("messages").addDefault("messages.mobs.addSpawn.success", "&aAdded spawn point #%count% for &f%mob%");
              getFileConfig("messages").addDefault("messages.mobs.removeSpawn.usage", "&cUsage: /mobs removespawn <mob> <number>  (see /mobs listspawns <mob>)");
              getFileConfig("messages").addDefault("messages.mobs.removeSpawn.notNumber", "&cThe number must be an integer.");
              getFileConfig("messages").addDefault("messages.mobs.removeSpawn.success", "&aRemoved spawn point #%number%");
              getFileConfig("messages").addDefault("messages.mobs.removeSpawn.notFound", "&cNo spawn point with that number.");
              getFileConfig("messages").addDefault("messages.mobs.listSpawns.usage", "&cUsage: /mobs listspawns <mob>");
              getFileConfig("messages").addDefault("messages.mobs.listSpawns.empty", "&7No spawn points for &f%mob%");
              getFileConfig("messages").addDefault("messages.mobs.listSpawns.entry", "&f%number%. &7%point%");

              // ======================================================================
              // MESSAGE COMMANDS (msg, broadcast, discord)
              // ======================================================================
              getFileConfig("messages").addDefault("messages.message.specifyMessage", "&c[!] Please specify the message to send to %player%");
              getFileConfig("messages").addDefault("messages.message.self", "&c[!] You can't send a message to yourself");
              getFileConfig("messages").addDefault("messages.message.sent", "&c[&a%sender% &2-> &a%receiver%&c] &f%message%");
              getFileConfig("messages").addDefault("messages.message.received", "&c[&a%sender% &2-> &a%receiver%&c] &f%message%");
              getFileConfig("messages").addDefault("messages.broadcast.specifyMessage", "&c[!] Please specify the message to broadcast");
              getFileConfig("messages").addDefault("messages.broadcast.blankLine", "&7 ");
              getFileConfig("messages").addDefault("messages.broadcast.border", "<gradient:#ff8480:#ff8670> -=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=-=--=-=-=-=-=-=-=-=-</gradient>");
              getFileConfig("messages").addDefault("messages.broadcast.title", "&c&lʙʀᴏᴀᴅᴄᴀꜱᴛ");
              getFileConfig("messages").addDefault("messages.discord.link", "&a[!] &r&d<click:open_url:'https://discord.gg/BUPSAhAy7W'>Our discord: https://discord.gg/BUPSAhAy7W</click>");

              // ======================================================================
              // MISC COMMANDS
              // ======================================================================
              getFileConfig("messages").addDefault("messages.misc.giveMenu.onlyPlayers", "&c[!] Only player can run this command");
              getFileConfig("messages").addDefault("messages.misc.giveMenu.success", "&a[!] You've been given the menu item");

              // ======================================================================
              // STATS COMMANDS
              // ======================================================================
              getFileConfig("messages").addDefault("messages.stats.mustBePlayer", "&cMust be a player to do this");
              getFileConfig("messages").addDefault("messages.stats.setSuccess", "&aSuccessfully set your %stat% stat");
              getFileConfig("messages").addDefault("messages.stats.invalidStat", "&cPlease input a valid stat");
              getFileConfig("messages").addDefault("messages.stats.setOtherSuccess", "&aSuccessfully set %player%'s %stat% stat");
              getFileConfig("messages").addDefault("messages.stats.setOtherFail", "&cIt's either that the stat doesn't exist OR the player provided doesn't exist");
              getFileConfig("messages").addDefault("messages.stats.memory.onlyPlayer", "&cOnly a player can send this command");

              // ======================================================================
              // QUEST MANAGER MESSAGES
              // ======================================================================
              getFileConfig("messages").addDefault("messages.quest.missingItems", "&cYou don't have the required items.");
              getFileConfig("messages").addDefault("messages.quest.noLongerHaveItems", "&cYou no longer have the required items.");
              getFileConfig("messages").addDefault("messages.quest.levelRequired", "&cYou need to be at least Player Level &6%required%&c to take this quest.");
              getFileConfig("messages").addDefault("messages.quest.prerequisiteRequired", "&cYou need to complete &e%quest% &cfirst to start this quest.");
              getFileConfig("messages").addDefault("messages.quest.levelRequirementMessages", List.of(
                "&cYou need to be at least Player Level &6%required%&c to take this quest.",
                "&7Your current Player Level is &e%playerLevel%&7; this quest requires &6%required%&7."
              ));
              getFileConfig("messages").addDefault("messages.quest.rewardMoney", "&aYou have received %amount% coin!");
             getFileConfig("messages").addDefault("messages.quest.rewardXP", "&aYou received &e%amount% XP&a!");

              // ======================================================================
              // ACHIEVEMENTS MESSAGES
              // ======================================================================
              getFileConfig("messages").addDefault("messages.achievement.unlocked", "&6&l[Achievement Unlocked!]");
              getFileConfig("messages").addDefault("messages.achievement.unlockedDetail", "%name% - %description%");
              getFileConfig("messages").addDefault("messages.achievement.reward", "&7Reward: &6%amount% coins");
              getFileConfig("messages").addDefault("messages.achievement.delete.confirm", "&7Enter 'confirm' to delete the &e%tree% &7tree:");
              getFileConfig("messages").addDefault("messages.achievement.delete.success", "&aDeleted tree &e%tree% &a!");
              getFileConfig("messages").addDefault("messages.achievement.delete.cancelled", "&cDeletion cancelled.");
              getFileConfig("messages").addDefault("messages.achievement.tree.createPrompt", "&7Enter the new tree name (e.g., combat, adventure):");
              getFileConfig("messages").addDefault("messages.achievement.tree.invalidName", "&cInvalid tree name! Use lowercase letters, numbers, and underscores only.");
              getFileConfig("messages").addDefault("messages.achievement.tree.alreadyExists", "&cTree &e%tree% &calready exists!");
              getFileConfig("messages").addDefault("messages.achievement.tree.created", "&aCreated tree &e%tree% &a! Now add a root achievement.");
              getFileConfig("messages").addDefault("messages.achievement.step.prompt", "&7Step %current%/%total%: %question%");
              getFileConfig("messages").addDefault("messages.achievement.step.cancelled", "&cAchievement creation cancelled.");
              getFileConfig("messages").addDefault("messages.achievement.created", "&aAchievement &e%id% &acreated!");
              getFileConfig("messages").addDefault("messages.achievement.edit.selectProperty", "&7Select a property to edit:");
              getFileConfig("messages").addDefault("messages.achievement.edit.prompt", "&7Enter the new %property%:");
              getFileConfig("messages").addDefault("messages.achievement.edit.saved", "&aAchievement &e%id% &asaved!");
              getFileConfig("messages").addDefault("messages.achievement.triggers.addPrompt", "&7Enter the trigger type (kill, mine, craft, fish, levelUp, death, join, money):");
              getFileConfig("messages").addDefault("messages.achievement.triggers.countPrompt", "&7Enter the count for %type% trigger:");
              getFileConfig("messages").addDefault("messages.achievement.triggers.added", "&aTrigger &e%type% &aadded with count %count%!");
              getFileConfig("messages").addDefault("messages.achievement.triggers.invalid", "&cInvalid trigger type! Valid: %types%");
              getFileConfig("messages").addDefault("messages.achievement.triggers.editPrompt", "&7Enter the new count for %type% trigger:");
              getFileConfig("messages").addDefault("messages.achievement.triggers.updated", "&aTrigger &e%type% &aupdated to count %count%!");
              getFileConfig("messages").addDefault("messages.achievement.triggers.deleted", "&aTrigger &e%type% &adeleted!");
              getFileConfig("messages").addDefault("messages.achievement.achievementDelete.confirm", "&7Enter 'confirm' to delete achievement &e%id%:");
              getFileConfig("messages").addDefault("messages.achievement.achievementDelete.success", "&aDeleted achievement &e%id% &a!");
              getFileConfig("messages").addDefault("messages.achievement.creator.title", "&6&l[Achievement Creator]");
              getFileConfig("messages").addDefault("messages.achievement.creator.invalidId", "&cInvalid ID! Use lowercase letters, numbers, and underscores.");
              getFileConfig("messages").addDefault("messages.achievement.creator.invalidIcon", "&cInvalid material! Defaulting to PAPER.");
              getFileConfig("messages").addDefault("messages.achievement.creator.invalidReward", "&cInvalid number! Defaulting to 0.");
              getFileConfig("messages").addDefault("messages.achievement.creator.invalidFrame", "&cInvalid frame! Defaulting to task.");
              getFileConfig("messages").addDefault("messages.achievement.creator.invalidBackground", "&cInvalid material! Skipping background.");
              getFileConfig("messages").addDefault("messages.achievement.notFound", "&cAchievement not found!");
              getFileConfig("messages").addDefault("messages.achievement.edit.invalidMaterial", "&cInvalid material!");
              getFileConfig("messages").addDefault("messages.achievement.edit.invalidNumber", "&cInvalid number!");
              getFileConfig("messages").addDefault("messages.achievement.edit.invalidFrame", "&cInvalid frame type!");
              getFileConfig("messages").addDefault("messages.achievement.edit.backgroundRemoved", "&aBackground removed!");
              getFileConfig("messages").addDefault("messages.achievement.triggers.invalidCount", "&cCount must be at least 1!");
              getFileConfig("messages").addDefault("messages.achievement.triggers.invalidNumber", "&cInvalid number!");
              getFileConfig("messages").addDefault("messages.achievement.triggers.duplicate", "&cA &f%type% &ctrigger already exists for this achievement!");

              // Configurable sounds for important player feedback
              getFileConfig("messages").addDefault("messages.sounds.success.enabled", true);
              getFileConfig("messages").addDefault("messages.sounds.success.type", "ENTITY_EXPERIENCE_ORB_PICKUP");
              getFileConfig("messages").addDefault("messages.sounds.success.volume", 0.7);
              getFileConfig("messages").addDefault("messages.sounds.success.pitch", 1.3);
              getFileConfig("messages").addDefault("messages.sounds.notification.enabled", true);
              getFileConfig("messages").addDefault("messages.sounds.notification.type", "BLOCK_NOTE_BLOCK_PLING");
              getFileConfig("messages").addDefault("messages.sounds.notification.volume", 0.7);
              getFileConfig("messages").addDefault("messages.sounds.notification.pitch", 1.2);
              getFileConfig("messages").addDefault("messages.sounds.error.enabled", false);
              getFileConfig("messages").addDefault("messages.sounds.error.type", "BLOCK_NOTE_BLOCK_BASS");
              getFileConfig("messages").addDefault("messages.sounds.error.volume", 0.7);
              getFileConfig("messages").addDefault("messages.sounds.error.pitch", 0.8);
              getFileConfig("messages").addDefault("messages.sounds.levelUp.enabled", true);
              getFileConfig("messages").addDefault("messages.sounds.levelUp.type", "ENTITY_PLAYER_LEVELUP");
              getFileConfig("messages").addDefault("messages.sounds.levelUp.volume", 1.0);
              getFileConfig("messages").addDefault("messages.sounds.levelUp.pitch", 1.0);
              getFileConfig("messages").addDefault("messages.sounds.achievement.enabled", true);
              getFileConfig("messages").addDefault("messages.sounds.achievement.type", "ENTITY_PLAYER_LEVELUP");
              getFileConfig("messages").addDefault("messages.sounds.achievement.volume", 1.0);
              getFileConfig("messages").addDefault("messages.sounds.achievement.pitch", 1.5);
              getFileConfig("messages").addDefault("messages.sounds.bankDeposit.enabled", true);
              getFileConfig("messages").addDefault("messages.sounds.bankDeposit.type", "BLOCK_NOTE_BLOCK_CHIME");
              getFileConfig("messages").addDefault("messages.sounds.bankDeposit.volume", 0.8);
              getFileConfig("messages").addDefault("messages.sounds.bankDeposit.pitch", 1.3);
              getFileConfig("messages").addDefault("messages.sounds.bankWithdraw.enabled", true);
              getFileConfig("messages").addDefault("messages.sounds.bankWithdraw.type", "BLOCK_NOTE_BLOCK_CHIME");
              getFileConfig("messages").addDefault("messages.sounds.bankWithdraw.volume", 0.8);
              getFileConfig("messages").addDefault("messages.sounds.bankWithdraw.pitch", 0.9);
              getFileConfig("messages").addDefault("messages.sounds.shopPurchase.enabled", true);
              getFileConfig("messages").addDefault("messages.sounds.shopPurchase.type", "ENTITY_ITEM_PICKUP");
              getFileConfig("messages").addDefault("messages.sounds.shopPurchase.volume", 0.7);
              getFileConfig("messages").addDefault("messages.sounds.shopPurchase.pitch", 1.1);
              getFileConfig("messages").addDefault("messages.sounds.shopSale.enabled", true);
              getFileConfig("messages").addDefault("messages.sounds.shopSale.type", "ENTITY_EXPERIENCE_ORB_PICKUP");
              getFileConfig("messages").addDefault("messages.sounds.shopSale.volume", 0.7);
              getFileConfig("messages").addDefault("messages.sounds.shopSale.pitch", 1.0);
              getFileConfig("messages").addDefault("messages.skill.levelup", "&a%skill% reached level %level%!");
              getFileConfig("messages").addDefault("messages.skill.bossbar.title", "&a%skill% &7Lv. %level% &8| &f%xp%/%required% XP");
              getFileConfig("messages").addDefault("messages.skill.levelup.title", "&6LEVEL UP!");
              getFileConfig("messages").addDefault("messages.skill.levelup.subtitle", "&e%skill% &7is now level &a%level%");
              getFileConfig("messages").addDefault("messages.playerLevel.levelup", "&6★ &fYou reached Player Level &a%level%&f!");
              getFileConfig("messages").addDefault("messages.playerLevel.bossbar.title", "&6★ &fPlayer Level %level% &8| &f%xp%/%required% XP");
              getFileConfig("messages").addDefault("messages.skillMenu.path.missingSkill", "&cThat skill does not exist.");
              getFileConfig("messages").addDefault("messages.skillMenu.path.completed", "&aYou have already reached level %level%!");
              getFileConfig("messages").addDefault("messages.skillMenu.path.reach", "&eReach level %level% in %skill% through gameplay.");
              getFileConfig("messages").addDefault("messages.betterhud.usage", "&cUsage: /rpgcraft betterhud");
              getFileConfig("messages").addDefault("messages.betterhud.noNearbyNpc", "&cNo nearby player Citizens NPC was found.");
              getFileConfig("messages").addDefault("messages.betterhud.unresolvedNpc", "&cCould not resolve the nearby Citizens NPC.");
              getFileConfig("messages").addDefault("messages.betterhud.updateFailed", "&cCould not update BetterHud. Check the server log for details.");
              getFileConfig("messages").addDefault("messages.betterhud.success", "&aConfigured BetterHud to display each Citizens NPC's own skin in its entity-health popup.");
              getFileConfig("messages").addDefault("messages.exampleGUI.listenerHint", "&eYou don't have to make another Listener; you can decide what you want here.");
              getFileConfig("messages").addDefault("messages.exampleGUI.rightClick", "&eYou right-clicked this name tag!");

              // Bank messages
              getFileConfig("messages").addDefault("bank.deathTax.message", "&cYou lost &6%amount% &ccoins on death!");
              getFileConfig("messages").addDefault("messages.bank.noCoinsToDeposit", "&cYou have no coins to deposit!");
              getFileConfig("messages").addDefault("messages.bank.depositSuccess", "&aDeposited &6%amount% &acoins into the bank!");
              getFileConfig("messages").addDefault("messages.bank.empty", "&cThe bank is empty!");
              getFileConfig("messages").addDefault("messages.bank.withdrawSuccess", "&aWithdrew &6%amount% &acoins from the bank!");

              // Shop messages
              getFileConfig("messages").addDefault("messages.shop.databaseNotLoaded", "&cThe shops database is not loaded.");
              getFileConfig("messages").addDefault("messages.shop.notConfigured", "&cNo shop is configured for NPC: %npc%");
              getFileConfig("messages").addDefault("messages.shop.buy.disabled", "&cYou cannot buy this item.");
              getFileConfig("messages").addDefault("messages.shop.buy.notForSale", "&cThis item is not for sale.");
              getFileConfig("messages").addDefault("messages.shop.buy.insufficientFunds", "&cYou don't have enough money.");
              getFileConfig("messages").addDefault("messages.shop.itemNotLoaded", "&cThis shop item could not be loaded.");
              getFileConfig("messages").addDefault("messages.shop.buy.success", "&aPurchased %amount% item(s) for %price% coins.");
              getFileConfig("messages").addDefault("messages.shop.sell.disabled", "&cYou cannot sell this item.");
              getFileConfig("messages").addDefault("messages.shop.sell.notBuying", "&cThis shop does not buy this item.");
              getFileConfig("messages").addDefault("messages.shop.sell.insufficientItems", "&cYou don't have enough of this item.");
              getFileConfig("messages").addDefault("messages.shop.sell.success", "&aSold %amount% item(s) for %price% coins.");

              // Crafting messages
              getFileConfig("messages").addDefault("messages.crafting.unknownStation", "&cUnknown crafting station: %station%");
              getFileConfig("messages").addDefault("messages.crafting.combatLevelRequired", "&cYou need Combat Level %level% to craft this!");
              getFileConfig("messages").addDefault("messages.crafting.coinsRequired", "&cYou need %amount% coins to craft this!");
              getFileConfig("messages").addDefault("messages.crafting.ingredientRequired", "&cYou need %amount%x %item%!");
              getFileConfig("messages").addDefault("messages.crafting.success", "&aSuccessfully crafted %item%!");

              // Party system messages
              getFileConfig("messages").addDefault("messages.party.system.alreadyInParty", "&cYou are already in a party!");
              getFileConfig("messages").addDefault("messages.party.system.created", "&a&lParty Created!");
              getFileConfig("messages").addDefault("messages.party.system.name", "&7Party: &e%name%");
              getFileConfig("messages").addDefault("messages.party.system.createHint", "&7Use /rpgcraft party invite <player> to invite members.");
              getFileConfig("messages").addDefault("messages.party.system.notInParty", "&cYou are not in a party!");
              getFileConfig("messages").addDefault("messages.party.system.targetAlreadyInParty", "&c%player% is already in a party!");
              getFileConfig("messages").addDefault("messages.party.system.full", "&cParty is full (max 5)!");
              getFileConfig("messages").addDefault("messages.party.system.inviteReceived", "&e%player% &7invited you to their party!");
              getFileConfig("messages").addDefault("messages.party.system.inviteAcceptHint", "&7Type &e/rpgcraft party accept&7 to join.");
              getFileConfig("messages").addDefault("messages.party.system.noPendingInvite", "&cYou have no pending party invites!");
              getFileConfig("messages").addDefault("messages.party.system.inviterOffline", "&cThe inviter is no longer online!");
              getFileConfig("messages").addDefault("messages.party.system.inviterNotInParty", "&cThe inviter is no longer in a party!");
              getFileConfig("messages").addDefault("messages.party.system.joined", "&a&lJoined Party!");
              getFileConfig("messages").addDefault("messages.party.system.joinedName", "&7Party: &e%name%");
              getFileConfig("messages").addDefault("messages.party.system.memberJoined", "&a%player% &7joined the party!");
              getFileConfig("messages").addDefault("messages.party.system.leadershipTransferred", "&eParty leadership transferred to &6%player%");
              getFileConfig("messages").addDefault("messages.party.system.disbanded", "&c&lParty Disbanded!");
              getFileConfig("messages").addDefault("messages.party.system.left", "&cYou left the party.");
              getFileConfig("messages").addDefault("messages.party.system.memberLeft", "&c%player% &7left the party.");
              getFileConfig("messages").addDefault("messages.party.system.leaderOnly", "&cOnly the party leader can kick members!");
              getFileConfig("messages").addDefault("messages.party.system.notMember", "&cThat player is not in your party!");
              getFileConfig("messages").addDefault("messages.party.system.kicked", "&cYou were kicked from the party by &c%player%");
              getFileConfig("messages").addDefault("messages.party.system.kickedMember", "&c%player% &7was kicked from the party.");
              getFileConfig("messages").addDefault("messages.party.system.coinShare", "&7Party share: &6+%amount% coins");
              getFileConfig("messages").addDefault("messages.party.system.invitePrompt", "&7Enter the name of the player to invite:");
              getFileConfig("messages").addDefault("messages.party.system.playerNotFound", "&cPlayer not found or offline: %player%");
              getFileConfig("messages").addDefault("messages.party.system.inviteDeclined", "&cYou declined the party invite from &e%player%");

              // Boss messages
              getFileConfig("messages").addDefault("messages.boss.alreadyActive", "&cA boss is already active!");
              getFileConfig("messages").addDefault("messages.boss.spawned", "&c&l⚠ BOSS SPAWNED! ⚠");
              getFileConfig("messages").addDefault("messages.boss.appeared", "&7%boss% has appeared!");
              getFileConfig("messages").addDefault("messages.boss.unknown", "&cUnknown boss: %boss%");
              getFileConfig("messages").addDefault("messages.boss.defeated", "&6&l[BOSS DEFEATED!]");
              getFileConfig("messages").addDefault("messages.boss.reward", "%rank% &7You earned &6%amount% &7coins!");
              getFileConfig("messages").addDefault("messages.boss.defeatedBroadcast", "&a&lThe boss has been defeated!");

              // Enchantment editor chat prompts and responses
              getFileConfig("messages").addDefault("messages.enchantmentEditor.create.idPrompt", "&7Enter the ID for the new enchantment (letters, numbers, underscores only):");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.create.invalidId", "&cInvalid ID. Use only letters, numbers, '_' and '-'.");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.create.duplicate", "&cAn enchantment with that ID already exists.");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.create.success", "&aEnchantment created! Opening editor...");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.reload.success", "&aEnchantments reloaded!");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.notFound", "&cEnchantment not found!");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.invalidNumber", "&cInvalid number!");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.unknownMaterial", "&cUnknown material!");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.invalidType", "&cUse 'treasure' or 'normal'!");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.level.format", "&cFormat: <level> <property> <value>");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.level.example", "&7Example: 1 damage 5");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.level.updated", "&aLevel %level% property %property% set to %value%");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.level.invalidNumber", "&cInvalid level number!");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.level.removeFormat", "&cFormat: <level> <property>");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.level.removed", "&aRemoved level %level% property %property%");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.potionEffectPrompt", "&7Enter <level> <effect> <durationTicks> <amplifier> <chance>; use <level> none to clear.");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.potionEffect.format", "&cFormat: <level> <effect> <durationTicks> <amplifier> <chance>; use <level> none to clear.");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.potionEffect.example", "&7Example: 1 POISON 100 0 0.25");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.potionEffect.invalidLevel", "&cLevel must be between 1 and %max%.");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.potionEffect.invalidValue", "&cInvalid duration, amplifier, chance, or effect key.");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.potionEffect.unknown", "&cUnknown potion effect type: %effect%.");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.potionEffect.updated", "&aPotion effect %effect% configured for level %level%.");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.potionEffect.removed", "&aPotion effect removed for level %level%.");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.delete.confirm", "&cAre you sure you want to delete enchantment '%id%'?");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.delete.hint", "&7Type &ayes &7to confirm.");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.delete.success", "&aEnchantment '%id%' deleted!");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.delete.cancelled", "&7Deletion cancelled.");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.namePrompt", "&7Enter the display name (color codes allowed):");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.descriptionPrompt", "&7Enter the description (color codes allowed):");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.maxLevelPrompt", "&7Enter the max level (1-10):");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.iconPrompt", "&7Enter a material name (e.g. BLAZE_POWDER):");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.typePrompt", "&7Enter 'treasure' or 'normal':");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.levelPropertiesPrompt", "&7Enter level number, then property name, then value.");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.removeLevelPropertyPrompt", "&7Enter level and property to remove.");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.compatiblePrompt", "Enter #ADD <material>, #REMOVE <n>, #SET <n> <material>, or #CLEAR");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.conflictsPrompt", "Enter #ADD <enchant>, #REMOVE <n>, #SET <n> <enchant>, or #CLEAR");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.current", "&7Current: &f%value%   (type cancel to go back)");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.updated", "&a%label% updated!");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.listPrompt", "&7Editing %label% for %id%:");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.listHint", "&7%hint%");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.listCurrent", "&7Current: &f%value%");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.listEmpty", "&7Current: &7(not set)");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.cancelHint", "&7Type &fcancel &7to go back.");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.usageAdd", "&cUsage: #ADD <value>");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.usageRemove", "&cUsage: #REMOVE <n>");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.usageSet", "&cUsage: #SET <n> <value>");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.invalidIndex", "&cInvalid index!");
              getFileConfig("messages").addDefault("messages.enchantmentEditor.input.unknownCommand", "&cUnknown command. Use #ADD, #REMOVE, #SET, or #CLEAR.");

              // Quest editor chat prompts and responses
              getFileConfig("messages").addDefault("messages.questEditor.reloadSuccess", "&aQuests reloaded!");
              getFileConfig("messages").addDefault("messages.questEditor.fileNotFound", "&cQuests file not found!");
              getFileConfig("messages").addDefault("messages.questEditor.notFound", "&cQuest not found!");
              getFileConfig("messages").addDefault("messages.questEditor.invalidNumber", "&cInvalid number!");
              getFileConfig("messages").addDefault("messages.questEditor.invalidPrerequisite", "&cNo quest exists with ID '%quest%'.");
              getFileConfig("messages").addDefault("messages.questEditor.stepNotFound", "&cStep %step% does not exist. Total steps: %amount%");
              getFileConfig("messages").addDefault("messages.questEditor.invalidStepType", "&cUse 'kill', 'get', or 'talkToNPC'!");
              getFileConfig("messages").addDefault("messages.questEditor.create.npcPrompt", "&7Enter the NPC name that will offer this quest (no dots):");
              getFileConfig("messages").addDefault("messages.questEditor.create.invalidNpc", "&cInvalid NPC name. Use only letters, numbers, '_' and '-'.");
              getFileConfig("messages").addDefault("messages.questEditor.create.idPrompt", "&7Enter the quest ID (letters, numbers, underscores, hyphens only):");
              getFileConfig("messages").addDefault("messages.questEditor.create.invalidId", "&cInvalid ID. Use only letters, numbers, '_' and '-'.");
              getFileConfig("messages").addDefault("messages.questEditor.create.duplicate", "&cA quest with that ID already exists under this NPC.");
              getFileConfig("messages").addDefault("messages.questEditor.create.success", "&aQuest created! Opening editor...");
              getFileConfig("messages").addDefault("messages.questEditor.delete.confirm", "&cAre you sure you want to delete quest '%quest%' under NPC '%npc%'?");
              getFileConfig("messages").addDefault("messages.questEditor.delete.hint", "&7Type &ayes &7to confirm.");
              getFileConfig("messages").addDefault("messages.questEditor.delete.success", "&aQuest '%quest%' deleted!");
              getFileConfig("messages").addDefault("messages.questEditor.delete.cancelled", "&7Deletion cancelled.");
              getFileConfig("messages").addDefault("messages.questEditor.rename.invalidNpc", "&cInvalid NPC name!");
              getFileConfig("messages").addDefault("messages.questEditor.rename.duplicate", "&cA quest with that ID already exists under NPC '%npc%'!");
              getFileConfig("messages").addDefault("messages.questEditor.rename.success", "&aQuest moved to NPC '%npc%'!");
              getFileConfig("messages").addDefault("messages.questEditor.location.removed", "&a%label% removed!");
              getFileConfig("messages").addDefault("messages.questEditor.location.format", "&cFormat: world x y z");
              getFileConfig("messages").addDefault("messages.questEditor.location.set", "&a%label% set!");
              getFileConfig("messages").addDefault("messages.questEditor.location.invalidCoordinates", "&cInvalid coordinates!");
              getFileConfig("messages").addDefault("messages.questEditor.input.current", "&7Current: &f%value%   (type cancel to go back)");
              getFileConfig("messages").addDefault("messages.questEditor.input.updated", "&a%label% updated!");
              getFileConfig("messages").addDefault("messages.questEditor.input.listPrompt", "&7Editing %label% for %quest%:");
              getFileConfig("messages").addDefault("messages.questEditor.input.listHint", "&7%hint%");
              getFileConfig("messages").addDefault("messages.questEditor.input.listFormat", "&7Format: &f%format%");
              getFileConfig("messages").addDefault("messages.questEditor.input.listCurrent", "&7Current: &f%value%");
              getFileConfig("messages").addDefault("messages.questEditor.input.listEmpty", "&7Current: &7(not set)");
              getFileConfig("messages").addDefault("messages.questEditor.input.cancelHint", "&7Type &fcancel &7to go back.");
              getFileConfig("messages").addDefault("messages.questEditor.input.usageAdd", "&cUsage: #ADD <value>");
              getFileConfig("messages").addDefault("messages.questEditor.input.usageRemove", "&cUsage: #REMOVE <n>");
              getFileConfig("messages").addDefault("messages.questEditor.input.usageSet", "&cUsage: #SET <n> <value>");
              getFileConfig("messages").addDefault("messages.questEditor.input.invalidIndex", "&cInvalid index!");
              getFileConfig("messages").addDefault("messages.questEditor.input.unknownCommand", "&cUnknown command. Use #ADD, #REMOVE, #SET, or #CLEAR.");
              getFileConfig("messages").addDefault("messages.questEditor.input.namePrompt", "&7Enter the quest name (color codes allowed):");
              getFileConfig("messages").addDefault("messages.questEditor.input.npcPrompt", "&7Enter the NPC name (no dots):");
              getFileConfig("messages").addDefault("messages.questEditor.input.orderPrompt", "&7Enter the order number (0 = file order):");
              getFileConfig("messages").addDefault("messages.questEditor.input.minLevelPrompt", "&7Enter the minimum level (0 = no requirement):");
              getFileConfig("messages").addDefault("messages.questEditor.input.requiresQuestPrompt", "&7Enter the prerequisite quest ID, or 'none' to remove:");
              getFileConfig("messages").addDefault("messages.questEditor.input.questLocationPrompt", "&7Enter location: world x y z");
              getFileConfig("messages").addDefault("messages.questEditor.input.stepTypePrompt", "&7Enter step type: kill, get, or talkToNPC:");
              getFileConfig("messages").addDefault("messages.questEditor.input.valuePrompt", "&7Enter the required value (amount):");
              getFileConfig("messages").addDefault("messages.questEditor.input.entityPrompt", "&7Enter entity type (e.g. spider, zombie) or NPC name:");
              getFileConfig("messages").addDefault("messages.questEditor.input.itemPrompt", "&7Enter item material (e.g. STRING, IRON_INGOT):");
              getFileConfig("messages").addDefault("messages.questEditor.input.stepNpcPrompt", "&7Enter the NPC name:");
              getFileConfig("messages").addDefault("messages.questEditor.input.stepLocationPrompt", "&7Enter location: world x y z (or 'remove'):");
              getFileConfig("messages").addDefault("messages.questEditor.input.rewardsPrompt", "Enter #ADD <reward>, #REMOVE <n>, #SET <n> <reward>, or #CLEAR");
              getFileConfig("messages").addDefault("messages.questEditor.input.rewardsFormat", "Enter rewards as ID:amount (e.g. DIAMOND:5, money:100, xp:250)");
              getFileConfig("messages").addDefault("messages.questEditor.input.dialoguePrompt", "Enter #ADD <line>, #REMOVE <n>, #SET <n> <line>, or #CLEAR");
              getFileConfig("messages").addDefault("messages.questEditor.input.dialogueFormat", "Dialogue lines with color codes (e.g. &e[NPC] &fHello!)");
              getFileConfig("messages").addDefault("messages.questEditor.input.removeItemsPrompt", "Enter #ADD <ID:amount>, #REMOVE <n>, #SET <n> <ID:amount>, or #CLEAR");
              getFileConfig("messages").addDefault("messages.questEditor.input.removeItemsFormat", "Items taken from player (e.g. STRING:10)");
              getFileConfig("messages").addDefault("messages.questEditor.input.giveItemsPrompt", "Enter #ADD <ID:amount>, #REMOVE <n>, #SET <n> <ID:amount>, or #CLEAR");
              getFileConfig("messages").addDefault("messages.questEditor.input.giveItemsFormat", "Items given to player (e.g. DIAMOND:1, money:100)");

              // In-game configuration menu feedback
              getFileConfig("messages").addDefault("messages.configMenu.noPermission", "&cYou don't have permission to access the config menu!");
              getFileConfig("messages").addDefault("messages.configMenu.reloaded", "&aConfiguration reloaded!");
              getFileConfig("messages").addDefault("messages.configMenu.prefix.prompt", "&7Enter the new server prefix:");
              getFileConfig("messages").addDefault("messages.configMenu.prefix.updated", "&aPrefix updated!");
              getFileConfig("messages").addDefault("messages.configMenu.general.hunger", "&aHunger removal %state%!");
              getFileConfig("messages").addDefault("messages.configMenu.general.autoMod", "&aAuto-mod %state%!");
              getFileConfig("messages").addDefault("messages.configMenu.general.vanillaSpawning", "&aVanilla spawning removal %state%!");
              getFileConfig("messages").addDefault("messages.configMenu.stats.prompt", "&7Enter the new default value for %stat%:");
              getFileConfig("messages").addDefault("messages.configMenu.stats.updated", "&a%stat% default set to %value%!");
              getFileConfig("messages").addDefault("messages.configMenu.invalidNumber", "&cInvalid number!");
              getFileConfig("messages").addDefault("messages.configMenu.bank.taxToggle", "&aDeath tax %state%!");
              getFileConfig("messages").addDefault("messages.configMenu.bank.percentPrompt", "&7Enter the death tax percentage (0-100):");
              getFileConfig("messages").addDefault("messages.configMenu.bank.percentUpdated", "&aDeath tax percent set to %value%%!");
              getFileConfig("messages").addDefault("messages.configMenu.bank.maxLossPrompt", "&7Enter the maximum coin loss on death (0 = no cap):");
              getFileConfig("messages").addDefault("messages.configMenu.bank.maxLossUpdated", "&aDeath tax max loss set to %value%!");
              getFileConfig("messages").addDefault("messages.configMenu.display.sidebarToggle", "&aSidebar %state%!");
              getFileConfig("messages").addDefault("messages.configMenu.display.actionbarToggle", "&aActionbar %state%!");
              getFileConfig("messages").addDefault("messages.configMenu.display.titlePrompt", "&7Enter the new sidebar title:");
              getFileConfig("messages").addDefault("messages.configMenu.display.titleUpdated", "&aSidebar title updated!");
              getFileConfig("messages").addDefault("messages.configMenu.items.unbreakableToggle", "&aUnbreakable items %state%!");
              getFileConfig("messages").addDefault("messages.configMenu.items.removeRecipesToggle", "&aRemove default recipes %state%!");
              getFileConfig("messages").addDefault("messages.configMenu.items.vanillaItemsToggle", "&aVanilla item removal %state%!");
              getFileConfig("messages").addDefault("messages.configMenu.items.vanillaSpawningToggle", "&aVanilla mob spawning %state%!");
              getFileConfig("messages").addDefault("messages.configMenu.items.vanillaAdvancementsToggle", "&aRemove vanilla advancements %state%!");
              getFileConfig("messages").addDefault("messages.configMenu.items.backgroundPrompt", "&7Enter the background material name (e.g., GRAY_STAINED_GLASS_PANE):");
              getFileConfig("messages").addDefault("messages.configMenu.items.invalidMaterial", "&cInvalid material name! Use the Minecraft material ID (e.g., GRAY_STAINED_GLASS_PANE).");
              getFileConfig("messages").addDefault("messages.configMenu.items.backgroundSet", "&aAchievements GUI background set to %material%!");
              getFileConfig("messages").addDefault("messages.configMenu.playerLevel.enabledToggle", "&aPlayer level system %state%!");
              getFileConfig("messages").addDefault("messages.configMenu.playerLevel.maxPrompt", "&7Enter the maximum player level:");
              getFileConfig("messages").addDefault("messages.configMenu.playerLevel.maxSet", "&aMax player level set to %value%!");
              getFileConfig("messages").addDefault("messages.configMenu.playerLevel.basePrompt", "&7Enter the base XP requirement:");
              getFileConfig("messages").addDefault("messages.configMenu.playerLevel.baseSet", "&aBase XP set to %value%!");
              getFileConfig("messages").addDefault("messages.configMenu.playerLevel.perLevelPrompt", "&7Enter the XP per level:");
              getFileConfig("messages").addDefault("messages.configMenu.playerLevel.perLevelSet", "&aXP per level set to %value%!");
              getFileConfig("messages").addDefault("messages.configMenu.playerLevel.multiplierPrompt", "&7Enter the XP multiplier:");
              getFileConfig("messages").addDefault("messages.configMenu.playerLevel.multiplierSet", "&aXP multiplier set to %value%!");
              copyMissingDefaults(getFileConfig("messages"));
            }
            break;
          }
          case("config"): {
            {
              var cfg = getFileConfig("config");

              // ======================================================================
              // GENERAL SETTINGS
              // ======================================================================
              cfg.setComments("prefix", List.of(
                "Prefix shown before plugin messages in chat"
              ));
              cfg.addDefault("prefix", "&bAfter&aDusk &6»");
              cfg.addDefault("food.removeHunger", true);
              cfg.addDefault("mobs.removeAllVanillaSpawning", true);
              cfg.addDefault("items.removeDefaultRecipes", true);
              cfg.addDefault("items.removeAllVanillaItems", false);

              // Auto-moderation
              cfg.setComments("autoMod", List.of(
                "Automatically moderate chat for banned words"
              ));
              cfg.addDefault("autoMod.enabled", true);
              cfg.addDefault("autoMod.bannedWords", List.of("nigger", "nigga", "niggas", "kys"));
              cfg.addDefault("autoMod.punishments.3.type", "tempBan");
              cfg.addDefault("autoMod.punishments.3.duration", "1D");
              cfg.addDefault("autoMod.punishments.5.type", "permBan");

              // ======================================================================
              // ITEMS
              // ======================================================================
              cfg.setComments("items", List.of(
                "Item-related settings"
              ));
              cfg.addDefault("items.unbreakable.enabled", true);
              cfg.addDefault("items.default.Item", "dirt");
              cfg.addDefault("items.default.File", "ItemDB/Default.yml");

              // Item rarity display names — add more if you want
              cfg.setComments("items.display.rarity", List.of(
                "Rarity display names shown in item lore. Add more rarities as needed."
              ));
              cfg.addDefault("items.display.rarity.common", "&f&lCOMMON");
              cfg.addDefault("items.display.rarity.uncommon", "&a&lUNCOMMON");
              cfg.addDefault("items.display.rarity.rare", "&9&lRARE");
              cfg.addDefault("items.display.rarity.epic", "&5&lEPIC");
              cfg.addDefault("items.display.rarity.legendary", "&6&lLEGENDARY");

              cfg.addDefault("items.lore.prefix", "&8-=-=-=-=-=-=-=-=-=-=-=-");
              cfg.addDefault("items.lore.suffix", "&8-=-=-=-=-=-=-=-=-=-=-=-");

              // ======================================================================
              // PLAYER STATS
              // ======================================================================
              cfg.setComments("stats", List.of(
                "Default stat values and display characters for the sidebar/actionbar"
              ));
              cfg.addDefault("stats.Health.default", 20);
              cfg.addDefault("stats.Health.char", "&c❤");
              cfg.addDefault("stats.Regeneration.default", 1);
              cfg.addDefault("stats.Regeneration.char", "&d\ud83d\udc9e");
              cfg.addDefault("stats.Defense.default", 0);
              cfg.addDefault("stats.Defense.char", "&7\ud83d\udee1");
              cfg.addDefault("stats.Mana.default", 5);
              cfg.addDefault("stats.Mana.char", "&9ᛄ");
              cfg.addDefault("stats.ManaRegeneration.default", 1);
              cfg.addDefault("stats.ManaRegeneration.char", "&9\uD83C\uDF00");
              cfg.addDefault("stats.AttackDamage.default", 1);
              cfg.addDefault("stats.AttackDamage.char", "&4⚔");
              cfg.addDefault("stats.MovementSpeed.default", 1);
              cfg.addDefault("stats.MovementSpeed.char", "&b\uD83E\uDEB6");
              cfg.addDefault("stats.Durability.char", "&7\uD83D\uDD28");
              cfg.addDefault("stats.Minuselevel.char", "&a⏺");

              // ======================================================================
              // SKILL DEFAULT LEVELS
              // ======================================================================
              cfg.addDefault("skills.general.default", 0);
              cfg.addDefault("skills.Combat.default", 0);
              cfg.addDefault("skills.Mining.default", 0);
              cfg.addDefault("skills.Foraging.default", 0);

              // ======================================================================
              // DISPLAY — ACTIONBAR & SIDEBAR
              // ======================================================================
              cfg.setComments("actionbar", List.of(
                "Actionbar shown at the bottom of the screen"
              ));
              cfg.addDefault("actionbar.message", "&c%currentHealth%/%maxHealth%❤&r   &9%currentMana%/%maxMana%ᛄ");
              cfg.addDefault("actionbar.enabled", true);

              cfg.setComments("sidebar", List.of(
                "Scoreboard sidebar shown on the right side of the screen"
              ));
              cfg.addDefault("sidebar.enabled", true);
              cfg.addDefault("sidebar.title", "&6&lRPG Craft");
              cfg.addDefault("sidebar.lines", List.of(
                "",
                "%rankPrefix%",
                "&7Coins: &6%money%",
                "",
                "&7Quest: &b%quest_name%",
                "&7Step: &a%quest_step%",
                "&7Distance: &d%quest_distance%",
                "",
                "&7Health: &c%currentHealth%/%maxHealth%",
                "&7Mana: &9%currentMana%/%maxMana%"
              ));

              // ======================================================================
              // BLOCK SAFETY — auto-restore broken/placed blocks
              // ======================================================================
              cfg.setComments("placing", List.of(
                "Automatically remove placed blocks after a delay"
              ));
              cfg.addDefault("placing.enabled", true);
              cfg.addDefault("placing.removeTime", 60);

              cfg.setComments("breaking", List.of(
                "Automatically restore broken blocks after a delay"
              ));
              cfg.addDefault("breaking.enabled", true);
              cfg.addDefault("breaking.removeTime", 60);

              // ======================================================================
              // QUESTS
              // ======================================================================
              cfg.addDefault("quests.npc.ask-before-start", false);
              cfg.addDefault("quests.npc.talk.delay", 40);
              cfg.setComments("quests.waypoints", List.of(
                "Where selected quest coordinates are displayed: locator_bar, betterhud, or disabled"
              ));
              cfg.addDefault("quests.waypoints.mode", "locator_bar");

              // ======================================================================
              // BANK — death tax on carried coins
              // ======================================================================
              cfg.setComments("bank", List.of(
                "Banking system settings",
                "Death tax only affects coins carried by the player, not banked coins"
              ));
              cfg.addDefault("bank.deathTax.enabled", true);
              cfg.addDefault("bank.deathTax.percent", 10.0);
              cfg.addDefault("bank.deathTax.maxLoss", 0);

              copyMissingDefaults(cfg);
              cfg.options().parseComments(true);
            }
            break;
          }
          case("advancements"): {
            {
              var cfg = getFileConfig("advancements");

              // ======================================================================
              // ADVANCEMENTS — integrated into the vanilla Minecraft advancement menu
              // Each tree creates a separate tab. The root defines the tab,
              // and children form the tree structure within that tab.
              //
              // FIELDS:
              //   id            — unique identifier (used for parent references)
              //   name          — display name (supports & color codes)
              //   description   — tooltip description
              //   icon          — item material shown for the advancement
              //   background    — tab background texture (root only)
              //   rewardCoins   — coins awarded on unlock
              //   frame         — task | goal | challenge
              //   parent        — parent advancement id (children only)
              //   triggers      — events that unlock this achievement (see below)
              //
              // TRIGGERS — define when an achievement unlocks:
              //   triggers:
              //     kill:
              //       type: kill
              //       count: 10        # unlocks after killing 10 mobs
              //
              //   Supported trigger types:
              //     kill      — player kills a mob
              //     mine      — player mines a block
              //     craft     — player crafts an item
              //     fish      — player catches fish
              //     levelUp   — player levels up
              //     death     — player dies
              //     join      — player joins the server
              //     money     — player has X coins (checked periodically)
              // ======================================================================
              cfg.setComments("", List.of(
                "Advancement configuration — loaded into the vanilla Minecraft advancement menu.",
                "Each key under 'trees' creates a separate tab in the menu.",
                "See the README for a full YAML example."
              ));
              cfg.addDefault("removeVanilla", false);
              cfg.addDefault("guiBackground", "GRAY_STAINED_GLASS_PANE");

              cfg.setComments("trees", List.of(
                "----------------------------------------------------------------",
                "ADVANCEMENT TREES — each key is a separate tab in the vanilla menu",
                "----------------------------------------------------------------",
                "",
                "Example: adding a new tree called 'adventure':",
                "",
                "  trees:",
                "    adventure:",
                "      root:",
                "        id: explore_1",
                "        name: \"&2&lExplorer\"",
                "        description: \"Visit your first biome.\"",
                "        icon: COMPASS",
                "        background: GRASS_BLOCK",
                "        rewardCoins: 20",
                "        frame: task",
                "        triggers:",
                "          join:",
                "            type: join",
                "            count: 1",
                "      children:",
                "        explore_10:",
                "          id: explore_10",
                "          name: \"&2&lWorld Traveler\"",
                "          description: \"Visit 10 different biomes.\"",
                "          icon: MAP",
                "          parent: explore_1",
                "          rewardCoins: 100",
                "          frame: challenge",
                "          triggers:",
                "            kill:",
                "              type: kill",
                "              count: 50",
                "",
                "  Trigger types: kill, mine, craft, fish, levelUp, death, join, money",
                "----------------------------------------------------------------"
              ));

              // -- Combat tree (tab) --
              cfg.addDefault("trees.combat.root.id", "first_kill");
              cfg.addDefault("trees.combat.root.name", "&c&lFirst Blood");
              cfg.addDefault("trees.combat.root.description", "Kill your first mob.");
              cfg.addDefault("trees.combat.root.icon", "REDSTONE");
              cfg.addDefault("trees.combat.root.background", "REDSTONE_BLOCK");
              cfg.addDefault("trees.combat.root.rewardCoins", 10);
              cfg.addDefault("trees.combat.root.frame", "task");
              cfg.addDefault("trees.combat.root.triggers.kill.type", "kill");
              cfg.addDefault("trees.combat.root.triggers.kill.count", 1);
              cfg.addDefault("trees.combat.children.kill_10.id", "kill_10");
              cfg.addDefault("trees.combat.children.kill_10.name", "&c&lWarrior");
              cfg.addDefault("trees.combat.children.kill_10.description", "Kill 10 mobs.");
              cfg.addDefault("trees.combat.children.kill_10.icon", "IRON_SWORD");
              cfg.addDefault("trees.combat.children.kill_10.parent", "first_kill");
              cfg.addDefault("trees.combat.children.kill_10.rewardCoins", 25);
              cfg.addDefault("trees.combat.children.kill_10.frame", "task");
              cfg.addDefault("trees.combat.children.kill_10.triggers.kill.type", "kill");
              cfg.addDefault("trees.combat.children.kill_10.triggers.kill.count", 10);
              cfg.addDefault("trees.combat.children.kill_100.id", "kill_100");
              cfg.addDefault("trees.combat.children.kill_100.name", "&c&lSlayer");
              cfg.addDefault("trees.combat.children.kill_100.description", "Kill 100 mobs.");
              cfg.addDefault("trees.combat.children.kill_100.icon", "DIAMOND_SWORD");
              cfg.addDefault("trees.combat.children.kill_100.parent", "kill_10");
              cfg.addDefault("trees.combat.children.kill_100.rewardCoins", 100);
              cfg.addDefault("trees.combat.children.kill_100.frame", "challenge");
              cfg.addDefault("trees.combat.children.kill_100.triggers.kill.type", "kill");
              cfg.addDefault("trees.combat.children.kill_100.triggers.kill.count", 100);

              // -- Mining tree (tab) --
              cfg.addDefault("trees.mining.root.id", "mine_10");
              cfg.addDefault("trees.mining.root.name", "&7&lMiner");
              cfg.addDefault("trees.mining.root.description", "Mine 10 blocks.");
              cfg.addDefault("trees.mining.root.icon", "IRON_PICKAXE");
              cfg.addDefault("trees.mining.root.background", "IRON_BLOCK");
              cfg.addDefault("trees.mining.root.rewardCoins", 15);
              cfg.addDefault("trees.mining.root.frame", "task");
              cfg.addDefault("trees.mining.root.triggers.mine.type", "mine");
              cfg.addDefault("trees.mining.root.triggers.mine.count", 10);
              cfg.addDefault("trees.mining.children.mine_100.id", "mine_100");
              cfg.addDefault("trees.mining.children.mine_100.name", "&7&lQuarry Master");
              cfg.addDefault("trees.mining.children.mine_100.description", "Mine 100 blocks.");
              cfg.addDefault("trees.mining.children.mine_100.icon", "DIAMOND_PICKAXE");
              cfg.addDefault("trees.mining.children.mine_100.parent", "mine_10");
              cfg.addDefault("trees.mining.children.mine_100.rewardCoins", 50);
              cfg.addDefault("trees.mining.children.mine_100.frame", "challenge");
              cfg.addDefault("trees.mining.children.mine_100.triggers.mine.type", "mine");
              cfg.addDefault("trees.mining.children.mine_100.triggers.mine.count", 100);

              // -- Crafting tree (tab) --
              cfg.addDefault("trees.crafting.root.id", "craft_10");
              cfg.addDefault("trees.crafting.root.name", "&e&lCraftsman");
              cfg.addDefault("trees.crafting.root.description", "Craft 10 items.");
              cfg.addDefault("trees.crafting.root.icon", "CRAFTING_TABLE");
              cfg.addDefault("trees.crafting.root.background", "CRAFTING_TABLE");
              cfg.addDefault("trees.crafting.root.rewardCoins", 20);
              cfg.addDefault("trees.crafting.root.frame", "goal");
              cfg.addDefault("trees.crafting.root.triggers.craft.type", "craft");
              cfg.addDefault("trees.crafting.root.triggers.craft.count", 10);

              // -- Fishing tree (tab) --
              cfg.addDefault("trees.fishing.root.id", "fish_1");
              cfg.addDefault("trees.fishing.root.name", "&b&lFisherman");
              cfg.addDefault("trees.fishing.root.description", "Catch your first fish.");
              cfg.addDefault("trees.fishing.root.icon", "FISHING_ROD");
              cfg.addDefault("trees.fishing.root.background", "DEEPSLATE_COPPER_BLOCK");
              cfg.addDefault("trees.fishing.root.rewardCoins", 10);
              cfg.addDefault("trees.fishing.root.frame", "task");
              cfg.addDefault("trees.fishing.root.triggers.fish.type", "fish");
              cfg.addDefault("trees.fishing.root.triggers.fish.count", 1);
              cfg.addDefault("trees.fishing.children.fish_50.id", "fish_50");
              cfg.addDefault("trees.fishing.children.fish_50.name", "&b&lMaster Angler");
              cfg.addDefault("trees.fishing.children.fish_50.description", "Catch 50 fish.");
              cfg.addDefault("trees.fishing.children.fish_50.icon", "COD");
              cfg.addDefault("trees.fishing.children.fish_50.parent", "fish_1");
              cfg.addDefault("trees.fishing.children.fish_50.rewardCoins", 75);
              cfg.addDefault("trees.fishing.children.fish_50.frame", "challenge");
              cfg.addDefault("trees.fishing.children.fish_50.triggers.fish.type", "fish");
              cfg.addDefault("trees.fishing.children.fish_50.triggers.fish.count", 50);

              // -- Wealth tree (tab) --
              cfg.addDefault("trees.wealth.root.id", "rich");
              cfg.addDefault("trees.wealth.root.name", "&6&lRich");
              cfg.addDefault("trees.wealth.root.description", "Have 1000 coins at once.");
              cfg.addDefault("trees.wealth.root.icon", "GOLD_BLOCK");
              cfg.addDefault("trees.wealth.root.background", "GOLD_BLOCK");
              cfg.addDefault("trees.wealth.root.rewardCoins", 50);
              cfg.addDefault("trees.wealth.root.frame", "goal");
              cfg.addDefault("trees.wealth.root.triggers.money.type", "money");
              cfg.addDefault("trees.wealth.root.triggers.money.count", 1000);

              // -- Completionist tree (tab) --
              cfg.addDefault("trees.completionist.root.id", "all_achievements");
              cfg.addDefault("trees.completionist.root.name", "&5&lCompletionist");
              cfg.addDefault("trees.completionist.root.description", "Get all other achievements.");
              cfg.addDefault("trees.completionist.root.icon", "ENDER_EYE");
              cfg.addDefault("trees.completionist.root.background", "ENDER_CHEST");
              cfg.addDefault("trees.completionist.root.rewardCoins", 500);
              cfg.addDefault("trees.completionist.root.frame", "challenge");

              copyMissingDefaults(cfg);
              cfg.options().parseComments(true);
            }
            break;
          }
          case("itemDB"): {
            {
              getFileConfig("itemDB").addDefault("woodenSword.itemType", "WOODEN_SWORD");
              getFileConfig("itemDB").addDefault("woodenSword.ItemID", "just_a_sword");
              getFileConfig("itemDB").addDefault("woodenSword.name", "just a sword");
              getFileConfig("itemDB").addDefault("woodenSword.lore", List.of("Just a sword"));
              getFileConfig("itemDB").addDefault("woodenSword.customModelData", 1);
              getFileConfig("itemDB").addDefault("woodenSword.enchantments", List.of("mending:1", "fire_aspect:10"));
              getFileConfig("itemDB").addDefault("woodenSword.customEnchantments", List.of());
              getFileConfig("itemDB").addDefault("woodenSword.AttackDamage", 10);
              getFileConfig("itemDB").addDefault("woodenSword.MinLevel", 2);
              getFileConfig("itemDB").addDefault("woodenSword.hide", List.of("ENCHANTS", "ATTRIBUTES", "DYE", "PLACED_ON", "DESTROYS", "ARMOR_TRIM"));
              getFileConfig("itemDB").addDefault("woodenSword.group", "swords");
              getFileConfig("itemDB").addDefault("woodenSword.rarity", "common");
              getFileConfig("itemDB").addDefault("woodenSword.recipe.type", "shaped");
              getFileConfig("itemDB").addDefault("woodenSword.recipe.shape", List.of("  W", " W ", "S  "));
              getFileConfig("itemDB").addDefault("woodenSword.recipe.ingredients", List.of("W:OAK_PLANKS", "S:STICK"));
              getFileConfig("itemDB").addDefault("woodenSword.recipe.permission", "craft.wooden_sword");

              getFileConfig("itemDB").addDefault("leatherChestplate.itemType", "LEATHER_CHESTPLATE");
              getFileConfig("itemDB").addDefault("leatherChestplate.ItemID", "cool_chestplate");
              getFileConfig("itemDB").addDefault("leatherChestplate.Health", 10);
              getFileConfig("itemDB").addDefault("leatherChestplate.Defense", 10);
              getFileConfig("itemDB").addDefault("leatherChestplate.Mana", 10);
              getFileConfig("itemDB").addDefault("leatherChestplate.Durability", 5);
              getFileConfig("itemDB").addDefault("leatherChestplate.color", "10,10,10");
              getFileConfig("itemDB").addDefault("leatherChestplate.recipe.type", "shapeless");
              getFileConfig("itemDB").addDefault("leatherChestplate.recipe.ingredients", List.of("DIAMOND:5", "LEATHER:2", "BLACK_DYE:1"));
              getFileConfig("itemDB").addDefault("customBook.itemType", "WRITTEN_BOOK");
              getFileConfig("itemDB").addDefault("customBook.ItemID", "cool_book");
              getFileConfig("itemDB").addDefault("customBook.group", "books");
              getFileConfig("itemDB").addDefault("customBook.title", "title");
              getFileConfig("itemDB").addDefault("customBook.author", "author");
              getFileConfig("itemDB").addDefault("customBook.pages", List.of("Page1", "Page2\nwith an enter"));
              getFileConfig("itemDB").addDefault("customBread.itemType", "BREAD");
              getFileConfig("itemDB").addDefault("customBread.ItemID", "bread_is_cool");
              getFileConfig("itemDB").addDefault("customBread.group", "food");
              getFileConfig("itemDB").addDefault("customBread.nutrition", 5);
              copyMissingDefaults(getFileConfig("itemDB"));
            }
            break;
          }
          case ("mobDB"): {
            {
              YamlConfiguration mobDB = getDefaultDB("mobDB");

              // Example mob: spider
              mobDB.addDefault("spider.type", "SPIDER");
              mobDB.addDefault("spider.customName.name", "&aSpider &c%entitycurrentHealth%/%entitymaxHealth%");
              mobDB.addDefault("spider.customName.visible", true);
              mobDB.addDefault("spider.glowing", false);
              mobDB.addDefault("spider.invulnerable", false);
              mobDB.addDefault("spider.health", 100);
              mobDB.addDefault("spider.damage", 10);
              mobDB.addDefault("spider.speed", 2);
              mobDB.addDefault("spider.lootTable", "spiderDrops");
              mobDB.addDefault("spider.randomSpawns.frequency", 1);
              mobDB.addDefault("spider.randomSpawns.options.spawnOn", List.of("GRASS_BLOCK"));
              mobDB.addDefault("spider.randomSpawns.options.biomes", List.of("PLAINS", "FOREST"));
              mobDB.addDefault("spider.bossBar.color", "RED");
              mobDB.addDefault("spider.bossBar.barStyle", "SOLID");
              mobDB.addDefault("spider.spawnPoints.respawnSeconds", 60);
              mobDB.addDefault("spider.spawnPoints.maxAlive", 1);
              mobDB.addDefault("spider.spawnPoints.activationRange", 48);
              mobDB.addDefault("spider.spawnPoints.locations", List.of());

              // Example mob: zombie_king — demonstrates all available options
              mobDB.addDefault("zombie_king.type", "ZOMBIE");
              mobDB.addDefault("zombie_king.health", 200);
              mobDB.addDefault("zombie_king.damage", 15);
              mobDB.addDefault("zombie_king.speed", 0.25);
              mobDB.addDefault("zombie_king.glowing", true);
              mobDB.addDefault("zombie_king.invulnerable", false);
              mobDB.addDefault("zombie_king.customName.name", "<gradient:#ff0000:#ff8800>Zombie King</gradient>");
              mobDB.addDefault("zombie_king.customName.visible", true);
              mobDB.addDefault("zombie_king.bossBar.color", "RED");
              mobDB.addDefault("zombie_king.bossBar.barStyle", "SOLID");
              mobDB.addDefault("zombie_king.lootTable", "zombieKingDrops");
              mobDB.addDefault("zombie_king.skills", List.of("fireAttack", "berserker", "glowingAura"));
              mobDB.addDefault("zombie_king.randomSpawns.frequency", 0.05);
              mobDB.addDefault("zombie_king.randomSpawns.options.spawnOn", List.of("SOUL_SAND", "SOIL"));
              mobDB.addDefault("zombie_king.randomSpawns.options.biomes", List.of("minecraft:swamp", "minecraft:dark_forest"));
              mobDB.addDefault("zombie_king.spawnPoints.respawnSeconds", 60);
              mobDB.addDefault("zombie_king.spawnPoints.maxAlive", 1);
              mobDB.addDefault("zombie_king.spawnPoints.activationRange", 48);
              mobDB.addDefault("zombie_king.spawnPoints.locations", List.of("world, 100.5, 64, -200.5", "world, 150.5, 70, -180.5, 90"));

              copyMissingDefaults(mobDB);
            }
            break;
          }
          case("lootTables"): {
            {
              getFileConfig("lootTables").addDefault("spiderDrops.maxItems", 10);
              getFileConfig("lootTables").addDefault("spiderDrops.minItems", 1);
              getFileConfig("lootTables").addDefault("spiderDrops.items", List.of("STRING:1:5:9", "customBook:1:4:1"));
              getFileConfig("lootTables").setComments("spiderDrops.items", List.of("First number: minimal amount of item (default 1)", "Second number: maximal amount of item", "Third number: weight of the item (default 1)"));

              getFileConfig("lootTables").addDefault("quest1.maxItems", 10);
              getFileConfig("lootTables").addDefault("quest1.minItems", 1);
              getFileConfig("lootTables").addDefault("quest1.items", List.of("GOLD:1:5:9", "DIAMOND:1:4:1"));

              copyMissingDefaults(getFileConfig("lootTables"));
              getFileConfig("lootTables").options().parseComments(true);
            }
            break;
          }
          case("data"): {
            {
              getFileConfig("data").addDefault("customMobs", List.of());
              copyMissingDefaults(getFileConfig("data"));
            }
            break;
          }

          case("quests"): {
            {
              var cfg = getFileConfig("quests");

              // ==================================================================
              // STRUCTURE:  <NpcName>.quest.<questId>.<options>
              //
              //  - The NPC name is the NPC that hands out the quests (case-insensitive, no dots).
              //  - Quest ids must be unique across ALL NPCs (they are what is stored on the player).
              //  - An NPC hands out its quests one after another: click again after
              //    finishing quest1 and quest2 starts. Order = "order" if set, else file order.
              //
              // QUEST OPTIONS
              //   name            display name (free text)
              //   order           optional, lower numbers are handed out first
              //   min-level       optional, minimum player level to start this quest
              //   steps           numbered entries are detected automatically (1, 2, 3, ...)
              //   reward/rewards  either a loot table name (String) or a list of "ID:amount"
              //                   ("money:100", "DIAMOND:5", "myCustomItem:2"). Both keys work.
              //
              //   location        optional default location for the quest (world, x, y, z)
              //                   steps without their own location inherit this one;
              //                   used for tracker beacons, sidebar distance, etc.
              //
              // STEP OPTIONS (steps.<n>.<option>)
              //   type = kill       value (how many), entity, location
              //          entity: an EntityType ("spider"), a Citizens NPC name ("Bandit"),
              //                  or "NPC" for any Citizens NPC
              //   type = get        value (how many), item (vanilla material), location
              //   type = talkToNPC  NPCName (the NPC to talk to - can be a different NPC
              //                     than the quest giver), location,
              //          actions.talk         list of dialogue lines (&-color codes work)
              //          actions.removeItems  "ID:amount" (single string OR list) taken from the player
              //          actions.giveItems    list of "ID:amount" given to the player
              //   location (optional on every step)   x, y, z, world
              // ==================================================================

              // ------------------------------------------------------------------
              // John, quest 1 - one step of every type, loot table reward
              // ------------------------------------------------------------------
              String q1 = "John.quest.quest1.";
              cfg.addDefault(q1 + "name", "Kill 10 spiders");
              cfg.addDefault(q1 + "order", 1);
              cfg.addDefault(q1 + "min-level", 1);
              // Quest-level default location — steps without their own location inherit this one
              cfg.addDefault(q1 + "location.world", "world");
              cfg.addDefault(q1 + "location.x", 0);
              cfg.addDefault(q1 + "location.y", 200);
              cfg.addDefault(q1 + "location.z", 0);

              // step 1: kill a vanilla entity
              cfg.addDefault(q1 + "steps.1.type", "kill");
              cfg.addDefault(q1 + "steps.1.value", 10);
              cfg.addDefault(q1 + "steps.1.entity", "spider");
              cfg.addDefault(q1 + "steps.1.location.x", 0);
              cfg.addDefault(q1 + "steps.1.location.y", 200);
              cfg.addDefault(q1 + "steps.1.location.z", 0);
              cfg.addDefault(q1 + "steps.1.location.world", "world");

              // step 2: collect items
              cfg.addDefault(q1 + "steps.2.type", "get");
              cfg.addDefault(q1 + "steps.2.value", 10);
              cfg.addDefault(q1 + "steps.2.item", "STRING");
              cfg.addDefault(q1 + "steps.2.location.x", 0);
              cfg.addDefault(q1 + "steps.2.location.y", 200);
              cfg.addDefault(q1 + "steps.2.location.z", 0);
              cfg.addDefault(q1 + "steps.2.location.world", "world");

              // step 3: hand in to the NPC (dialogue + take items + give items)
              cfg.addDefault(q1 + "steps.3.type", "talkToNPC");
              cfg.addDefault(q1 + "steps.3.NPCName", "John");
              cfg.addDefault(q1 + "steps.3.actions.talk", List.of("&e[John] &fHello", "&e[John] &fI am John", "&e[John] &fThanks for the string!"));
              cfg.addDefault(q1 + "steps.3.actions.removeItems", List.of("STRING:10"));
              cfg.addDefault(q1 + "steps.3.actions.giveItems", List.of("WOODEN_AXE:1"));
              cfg.addDefault(q1 + "steps.3.location.x", 0);
              cfg.addDefault(q1 + "steps.3.location.y", 200);
              cfg.addDefault(q1 + "steps.3.location.z", 0);
              cfg.addDefault(q1 + "steps.3.location.world", "world");

              // reward as a loot table name
              cfg.addDefault(q1 + "reward", "quest1:1");

              // ------------------------------------------------------------------
              // John, quest 2 - starts when John is clicked after quest 1 is completed.
              // Shows: intro dialogue on step 1, kill a Citizens NPC by name,
              //        a step without location, hand-in to a DIFFERENT NPC,
              //        removeItems as a single string, rewards as a list.
              // ------------------------------------------------------------------
              String q2 = "John.quest.quest2.";
              cfg.addDefault(q2 + "name", "Bandit trouble");
              cfg.addDefault(q2 + "order", 2);
              cfg.addDefault(q2 + "min-level", 3);
              // Quest-level default location — steps 1, 3 (no location) inherit these coords
              cfg.addDefault(q2 + "location.world", "world");
              cfg.addDefault(q2 + "location.x", 100);
              cfg.addDefault(q2 + "location.y", 70);
              cfg.addDefault(q2 + "location.z", -40);

              // step 1: intro dialogue (plays on the same click that starts the quest)
              cfg.addDefault(q2 + "steps.1.type", "talkToNPC");
              cfg.addDefault(q2 + "steps.1.NPCName", "John");
              cfg.addDefault(q2 + "steps.1.actions.talk", List.of("&e[John] &fThanks for helping with the spiders.", "&e[John] &fNow bandits are scaring off my customers.", "&e[John] &fTake this, you'll need it."));
              cfg.addDefault(q2 + "steps.1.actions.giveItems", List.of("WOODEN_SWORD:1"));

              // step 2: kill a Citizens NPC by its name ("NPC" would match any Citizens NPC)
              cfg.addDefault(q2 + "steps.2.type", "kill");
              cfg.addDefault(q2 + "steps.2.value", 3);
              cfg.addDefault(q2 + "steps.2.entity", "Bandit");
              cfg.addDefault(q2 + "steps.2.location.x", 100);
              cfg.addDefault(q2 + "steps.2.location.y", 70);
              cfg.addDefault(q2 + "steps.2.location.z", -40);
              cfg.addDefault(q2 + "steps.2.location.world", "world");

              // step 3: collect items (no location = no tracker target)
              cfg.addDefault(q2 + "steps.3.type", "get");
              cfg.addDefault(q2 + "steps.3.value", 5);
              cfg.addDefault(q2 + "steps.3.item", "IRON_INGOT");

              // step 4: deliver to Mary (different NPC). removeItems as a plain string instead of a list.
              cfg.addDefault(q2 + "steps.4.type", "talkToNPC");
              cfg.addDefault(q2 + "steps.4.NPCName", "Mary");
              cfg.addDefault(q2 + "steps.4.actions.talk", List.of("&d[Mary] &fIs that iron from John?", "&d[Mary] &fHere is something for your trouble."));
              cfg.addDefault(q2 + "steps.4.actions.removeItems", "IRON_INGOT:5");
              cfg.addDefault(q2 + "steps.4.actions.giveItems", List.of("money:50"));
              cfg.addDefault(q2 + "steps.4.location.x", 20);
              cfg.addDefault(q2 + "steps.4.location.y", 65);
              cfg.addDefault(q2 + "steps.4.location.z", 20);
              cfg.addDefault(q2 + "steps.4.location.world", "world");

              // rewards as a list (items and money); "rewards" and "reward" are interchangeable
              cfg.addDefault(q2 + "rewards", List.of("DIAMOND:2", "money:250"));

              // ------------------------------------------------------------------
              // Mary, quest 3 - a different NPC with its own quest chain.
              // Shows: "reward" (singular) holding a list, giveItems on the last step.
              // ------------------------------------------------------------------
              String q3 = "Mary.quest.quest3.";
              cfg.addDefault(q3 + "name", "Zombie trouble");
              cfg.addDefault(q3 + "min-level", 5);
              // Quest-level default location
              cfg.addDefault(q3 + "location.world", "world");
              cfg.addDefault(q3 + "location.x", 20);
              cfg.addDefault(q3 + "location.y", 65);
              cfg.addDefault(q3 + "location.z", 20);

              cfg.addDefault(q3 + "steps.1.type", "talkToNPC");
              cfg.addDefault(q3 + "steps.1.NPCName", "Mary");
              cfg.addDefault(q3 + "steps.1.actions.talk", List.of("&d[Mary] &fZombies keep wandering into the village!"));

              cfg.addDefault(q3 + "steps.2.type", "kill");
              cfg.addDefault(q3 + "steps.2.value", 5);
              cfg.addDefault(q3 + "steps.2.entity", "zombie");

              cfg.addDefault(q3 + "steps.3.type", "talkToNPC");
              cfg.addDefault(q3 + "steps.3.NPCName", "Mary");
              cfg.addDefault(q3 + "steps.3.actions.talk", List.of("&d[Mary] &fThank you, the village is safe again!"));
              cfg.addDefault(q3 + "steps.3.actions.giveItems", List.of("COOKED_BEEF:5"));

              cfg.addDefault(q3 + "reward", List.of("money:100", "IRON_SWORD:1"));

              copyMissingDefaults(cfg);
            }
            break;
          }


          case("format"): {
            {
              getFileConfig("format").addDefault("chat",
                "%rankPrefix% <reset>" +
                  "<click:suggest_command:/dm a><hover:show_text:'<#B3EBF2>Click to message this player!'>%target%</hover></click> " +
                  "<green>⏵</green> <reset>%message%");
              getFileConfig("format").addDefault("skill.foraging.max_level", 100);
              getFileConfig("format").addDefault("skill.foraging.reward.all", List.of("health:2"));
              getFileConfig("format").addDefault("skill.foraging.reward.5", List.of("health:5"));
              copyMissingDefaults(getFileConfig("format"));
            }
            break;
          }
          case ("shops"): {
            {
              YamlConfiguration shopConfig = getDefaultDB("shops");
              shopConfig.addDefault("blacksmith.npc-name", "Blacksmith");
              shopConfig.addDefault("blacksmith.title", "&8Blacksmith Shop");
              shopConfig.addDefault("blacksmith.rows", 3);

            // Custom item: buy and sell enabled
            shopConfig.addDefault(
              "blacksmith.items.wooden_sword.custom-item", "woodenSword");
            shopConfig.addDefault(
              "blacksmith.items.wooden_sword.amount", 1);
            shopConfig.addDefault(
              "blacksmith.items.wooden_sword.buy-enabled", true);
            shopConfig.addDefault(
              "blacksmith.items.wooden_sword.buy-price", 100);
            shopConfig.addDefault(
              "blacksmith.items.wooden_sword.sell-enabled", true);
            shopConfig.addDefault(
              "blacksmith.items.wooden_sword.sell-price", 25);

            // Vanilla item: buy only
            shopConfig.addDefault(
              "blacksmith.items.diamond.material", "DIAMOND");
            shopConfig.addDefault(
              "blacksmith.items.diamond.amount", 1);
            shopConfig.addDefault(
              "blacksmith.items.diamond.buy-enabled", true);
            shopConfig.addDefault(
              "blacksmith.items.diamond.buy-price", 250);
            shopConfig.addDefault(
              "blacksmith.items.diamond.sell-enabled", false);

            // Vanilla item: sell only
            shopConfig.addDefault(
              "blacksmith.items.iron_ingot.material", "IRON_INGOT");
            shopConfig.addDefault(
              "blacksmith.items.iron_ingot.amount", 1);
            shopConfig.addDefault(
              "blacksmith.items.iron_ingot.buy-enabled", false);
            shopConfig.addDefault(
              "blacksmith.items.iron_ingot.sell-enabled", true);
            shopConfig.addDefault(
              "blacksmith.items.iron_ingot.sell-price", 10);

            // Second shop
            shopConfig.addDefault(
              "weapon_vendor.npc-name", "Weapon Vendor");
            shopConfig.addDefault(
              "weapon_vendor.title", "&8Weapon Vendor");

            shopConfig.addDefault(
              "weapon_vendor.items.sword.custom-item", "woodenSword");
            shopConfig.addDefault(
              "weapon_vendor.items.sword.amount", 1);
            shopConfig.addDefault(
              "weapon_vendor.items.sword.buy-enabled", true);
            shopConfig.addDefault(
              "weapon_vendor.items.sword.buy-price", 150);
            shopConfig.addDefault(
              "weapon_vendor.items.sword.sell-enabled", false);

            copyMissingDefaults(shopConfig);
            }
            break;
          }

          case ("enchantments"): {
            YamlConfiguration enchants = getDefaultDB("enchantments");
            {

            // Life Steal
            enchants.addDefault("lifeSteal.name", "&c&lLife Steal");
            enchants.addDefault("lifeSteal.description", "&7Heal yourself when you deal damage");
            enchants.addDefault("lifeSteal.maxLevel", 3);
            enchants.addDefault("lifeSteal.icon", "REDSTONE");
            enchants.addDefault("lifeSteal.type", "normal");
            enchants.addDefault("lifeSteal.compatibleItems", List.of("DIAMOND_SWORD", "NETHERITE_SWORD", "IRON_SWORD"));
            enchants.addDefault("lifeSteal.levels.1.healPercent", 0.05);
            enchants.addDefault("lifeSteal.levels.2.healPercent", 0.10);
            enchants.addDefault("lifeSteal.levels.3.healPercent", 0.15);

            // Haste
            enchants.addDefault("haste.name", "&e&lHaste");
            enchants.addDefault("haste.description", "&7Increases attack speed");
            enchants.addDefault("haste.maxLevel", 2);
            enchants.addDefault("haste.icon", "GOLDEN_SWORD");
            enchants.addDefault("haste.type", "normal");
            enchants.addDefault("haste.compatibleItems", List.of("DIAMOND_SWORD", "NETHERITE_SWORD", "IRON_SWORD", "STONE_SWORD"));
            enchants.addDefault("haste.levels.1.speedBonus", 0.1);
            enchants.addDefault("haste.levels.2.speedBonus", 0.2);

            // Thorns of Fate
            enchants.addDefault("thornsOfFate.name", "&2&lThorns of Fate");
            enchants.addDefault("thornsOfFate.description", "&7Chance to reflect damage back to attacker");
            enchants.addDefault("thornsOfFate.maxLevel", 3);
            enchants.addDefault("thornsOfFate.icon", "IRON_CHESTPLATE");
            enchants.addDefault("thornsOfFate.type", "normal");
            enchants.addDefault("thornsOfFate.compatibleItems", List.of("DIAMOND_CHESTPLATE", "NETHERITE_CHESTPLATE", "IRON_CHESTPLATE"));
            enchants.addDefault("thornsOfFate.levels.1.chance", 0.1);
            enchants.addDefault("thornsOfFate.levels.1.reflectedPercent", 0.25);
            enchants.addDefault("thornsOfFate.levels.2.chance", 0.2);
            enchants.addDefault("thornsOfFate.levels.2.reflectedPercent", 0.5);
            enchants.addDefault("thornsOfFate.levels.3.chance", 0.35);
            enchants.addDefault("thornsOfFate.levels.3.reflectedPercent", 0.75);

            // Soul Fire (treasure)
            enchants.addDefault("soulFire.name", "&9&lSoul Fire");
            enchants.addDefault("soulFire.description", "&7Deals extra damage to low-health enemies");
            enchants.addDefault("soulFire.maxLevel", 2);
            enchants.addDefault("soulFire.icon", "BLAZE_ROD");
            enchants.addDefault("soulFire.type", "treasure");
            enchants.addDefault("soulFire.compatibleItems", List.of("DIAMOND_SWORD", "NETHERITE_SWORD"));
            enchants.addDefault("soulFire.levels.1.threshold", 0.3);
            enchants.addDefault("soulFire.levels.1.bonusDamage", 5);
            enchants.addDefault("soulFire.levels.2.threshold", 0.5);
            enchants.addDefault("soulFire.levels.2.bonusDamage", 10);

            copyMissingDefaults(enchants);
            }
            break;
          }

          case ("craftingStations"): {
            {
            YamlConfiguration stations = getDefaultDB("craftingStations");

            // Anvil Station
            stations.addDefault("anvil.name", "Anvil");
            stations.addDefault("anvil.item", "ANVIL");
            stations.addDefault("anvil.title", "&7Anvil Crafting");
            stations.addDefault("anvil.rows", 3);

            // Reinforced Sword recipe
            stations.addDefault("anvil.recipes.reinforced_sword.result", "DIAMOND_SWORD");
            stations.addDefault("anvil.recipes.reinforced_sword.resultAmount", 1);
            stations.addDefault("anvil.recipes.reinforced_sword.resultName", "&7Reinforced Sword");
            stations.addDefault("anvil.recipes.reinforced_sword.resultLore", List.of("&7A stronger sword forged at the anvil"));
            stations.addDefault("anvil.recipes.reinforced_sword.pattern", List.of(" D ", "DSD", " I "));
            stations.addDefault("anvil.recipes.reinforced_sword.ingredients", List.of("D:DIAMOND", "S:STICK", "I:IRON_INGOT"));
            stations.addDefault("anvil.recipes.reinforced_sword.requirements.combatLevel", 10);
            stations.addDefault("anvil.recipes.reinforced_sword.requirements.coins", 500);

            // Netherite Upgrade recipe
            stations.addDefault("anvil.recipes.netherite_upgrade.result", "NETHERITE_INGOT");
            stations.addDefault("anvil.recipes.netherite_upgrade.resultAmount", 1);
            stations.addDefault("anvil.recipes.netherite_upgrade.resultName", "&8Netherite Ingot");
            stations.addDefault("anvil.recipes.netherite_upgrade.resultLore", List.of("&7Crafted from ancient debris"));
            stations.addDefault("anvil.recipes.netherite_upgrade.ingredients", List.of("A:ANCIENT_DEBRIS", "G:GOLD_INGOT"));
            stations.addDefault("anvil.recipes.netherite_upgrade.requirements.coins", 1000);

            // Furnace Station
            stations.addDefault("furnace.name", "Furnace");
            stations.addDefault("furnace.item", "FURNACE");
            stations.addDefault("furnace.title", "&6Furnace Crafting");
            stations.addDefault("furnace.rows", 2);

            // Smelted Armor recipe
            stations.addDefault("furnace.recipes.smelted_armor.result", "DIAMOND_CHESTPLATE");
            stations.addDefault("furnace.recipes.smelted_armor.resultAmount", 1);
            stations.addDefault("furnace.recipes.smelted_armor.resultName", "&6Smelted Chestplate");
            stations.addDefault("furnace.recipes.smelted_armor.resultLore", List.of("&6Hardened in the flames"));
            stations.addDefault("furnace.recipes.smelted_armor.ingredients", List.of("D:DIAMOND", "L:LAVA_BUCKET"));
            stations.addDefault("furnace.recipes.smelted_armor.requirements.coins", 300);

            copyMissingDefaults(stations);
            }
            break;
          }

          case ("mobSkills"): {
            YamlConfiguration mobSkills = getDefaultDB("mobSkills");
            {

            // Fire Attack — deals extra fire damage and sets targets on fire
            mobSkills.addDefault("fireAttack.name", "Fire Attack");
            mobSkills.addDefault("fireAttack.description", "Deals extra fire damage and sets targets on fire");
            mobSkills.addDefault("fireAttack.effects.attackDamageBonus", 5.0);
            mobSkills.addDefault("fireAttack.effects.setOnFire", true);
            mobSkills.addDefault("fireAttack.effects.fireTicks", 100);
            mobSkills.addDefault("fireAttack.cooldown", 40);
            mobSkills.addDefault("fireAttack.trigger", "onAttack");

            // Speed Boost — moves significantly faster
            mobSkills.addDefault("speedBoost.name", "Haste");
            mobSkills.addDefault("speedBoost.description", "Moves significantly faster");
            mobSkills.addDefault("speedBoost.effects.movementSpeedBonus", 0.3);
            mobSkills.addDefault("speedBoost.cooldown", 0);
            mobSkills.addDefault("speedBoost.trigger", "onSpawn");

            // Heal Over Time — heals periodically
            mobSkills.addDefault("healOverTime.name", "Regeneration");
            mobSkills.addDefault("healOverTime.description", "Heals 1 heart every 10 seconds");
            mobSkills.addDefault("healOverTime.effects.healAmount", 2.0);
            mobSkills.addDefault("healOverTime.cooldown", 100);
            mobSkills.addDefault("healOverTime.trigger", "periodic");
            mobSkills.addDefault("healOverTime.interval", 200);

            // Tank — massive health boost
            mobSkills.addDefault("tank.name", "Iron Skin");
            mobSkills.addDefault("tank.description", "Massive health boost");
            mobSkills.addDefault("tank.effects.healthBonus", 100.0);
            mobSkills.addDefault("tank.cooldown", 0);
            mobSkills.addDefault("tank.trigger", "onSpawn");

            // Berserker — high damage and speed
            mobSkills.addDefault("berserker.name", "Berserker");
            mobSkills.addDefault("berserker.description", "High damage and speed");
            mobSkills.addDefault("berserker.effects.attackDamageBonus", 10.0);
            mobSkills.addDefault("berserker.effects.movementSpeedBonus", 0.2);
            mobSkills.addDefault("berserker.cooldown", 0);
            mobSkills.addDefault("berserker.trigger", "onSpawn");

            // Glowing Aura — entity glows visibly
            mobSkills.addDefault("glowingAura.name", "Glowing Aura");
            mobSkills.addDefault("glowingAura.description", "Entity glows visibly");
            mobSkills.addDefault("glowingAura.effects.glowing", true);
            mobSkills.addDefault("glowingAura.cooldown", 0);
            mobSkills.addDefault("glowingAura.trigger", "onSpawn");

            copyMissingDefaults(mobSkills);
            }
            break;
          }

          case ("skills"): {
            {
            YamlConfiguration skills = getDefaultDB("skills");

            // FISHING
            skills.addDefault("fishing.name", "&bFishing");
            skills.addDefault("fishing.icon", "FISHING_ROD");
            skills.addDefault("fishing.max-level", 100);
            skills.addDefault("fishing.description", List.of(
              "&7Master the art of fishing.",
              "&7Earn levels by catching fish."
            ));

            skills.addDefault("fishing.rewards.1.Health", 1);
            skills.addDefault("fishing.rewards.1.Mana", 1);
            skills.addDefault("fishing.rewards.5.Regeneration", 1);
            skills.addDefault("fishing.rewards.10.ManaRegeneration", 1);
            skills.addDefault("fishing.rewards.25.Health", 5);
            skills.addDefault("fishing.rewards.25.Defense", 2);
            skills.addDefault("fishing.rewards.50.AttackDamage", 2);
            skills.addDefault("fishing.rewards.100.Health", 10);
            skills.addDefault("fishing.rewards.100.Mana", 10);

            // FORAGING
            skills.addDefault("foraging.name", "&aForaging");
            skills.addDefault("foraging.icon", "IRON_AXE");
            skills.addDefault("foraging.max-level", 100);
            skills.addDefault("foraging.description", List.of(
              "&7Gather wood and natural resources.",
              "&7Become an expert gatherer."
            ));

            skills.addDefault("foraging.rewards.1.Health", 1);
            skills.addDefault("foraging.rewards.5.MovementSpeed", 0.01);
            skills.addDefault("foraging.rewards.10.AttackDamage", 1);
            skills.addDefault("foraging.rewards.25.Health", 5);
            skills.addDefault("foraging.rewards.25.Defense", 2);
            skills.addDefault("foraging.rewards.50.MovementSpeed", 0.02);
            skills.addDefault("foraging.rewards.100.Health", 10);
            skills.addDefault("foraging.rewards.100.AttackDamage", 3);

            // COMBAT
            skills.addDefault("combat.name", "&cCombat");
            skills.addDefault("combat.icon", "IRON_SWORD");
            skills.addDefault("combat.max-level", 100);
            skills.addDefault("combat.description", List.of(
              "&7Fight enemies to gain experience.",
              "&7Become a stronger warrior."
            ));

            skills.addDefault("combat.rewards.1.AttackDamage", 1);
            skills.addDefault("combat.rewards.1.Health", 1);
            skills.addDefault("combat.rewards.5.Defense", 1);
            skills.addDefault("combat.rewards.10.AttackDamage", 2);
            skills.addDefault("combat.rewards.25.Health", 5);
            skills.addDefault("combat.rewards.25.Regeneration", 1);
            skills.addDefault("combat.rewards.50.AttackDamage", 5);
            skills.addDefault("combat.rewards.50.Defense", 3);
            skills.addDefault("combat.rewards.100.Health", 20);
            skills.addDefault("combat.rewards.100.AttackDamage", 10);

            // MINING
            skills.addDefault("mining.name", "&7Mining");
            skills.addDefault("mining.icon", "IRON_PICKAXE");
            skills.addDefault("mining.max-level", 100);
            skills.addDefault("mining.description", List.of(
              "&7Mine ores and valuable materials.",
              "&7Improve your mining abilities."
            ));

            skills.addDefault("mining.rewards.1.Health", 1);
            skills.addDefault("mining.rewards.5.Defense", 1);
            skills.addDefault("mining.rewards.10.Mana", 2);
            skills.addDefault("mining.rewards.25.Health", 5);
            skills.addDefault("mining.rewards.25.Defense", 2);
            skills.addDefault("mining.rewards.50.ManaRegeneration", 2);
            skills.addDefault("mining.rewards.100.Health", 10);
            skills.addDefault("mining.rewards.100.Defense", 5);

// XP progression
            skills.addDefault("progression.base-xp", 100.0);
            skills.addDefault("progression.xp-per-level", 25.0);
            skills.addDefault("progression.xp-multiplier", 1.0);

// Boss bar
            skills.addDefault("display.bossbar.enabled", true);
            skills.addDefault("display.bossbar.color", "GREEN");
            skills.addDefault("display.bossbar.style", "PROGRESS");
            skills.addDefault("display.bossbar.duration-ticks", 80L);
            skills.addDefault(
              "display.bossbar.title",
              "&a%skill% &7Lv. %level% &8| &f%xp%/%required% XP"
            );

// Level-up title
            skills.addDefault("display.levelup.enabled", true);
            skills.addDefault("display.levelup.title", "&6&lLEVEL UP!");
            skills.addDefault(
              "display.levelup.subtitle",
              "&e%skill% &7is now level &a%level%"
            );
            skills.addDefault("display.levelup.fade-in-ticks", 10L);
            skills.addDefault("display.levelup.stay-ticks", 40L);
            skills.addDefault("display.levelup.fade-out-ticks", 10L);

// Level-up sound
            skills.addDefault("display.levelup.sound.enabled", true);
            skills.addDefault(
              "display.levelup.sound.type",
              "ENTITY_PLAYER_LEVELUP"
            );
            skills.addDefault("display.levelup.sound.volume", 1.0);
            skills.addDefault("display.levelup.sound.pitch", 1.0);

// Level-up chat message
            skills.addDefault("display.levelup.chat.enabled", true);
            skills.addDefault(
              "display.levelup.chat.message",
              "&a%skill% reached level %level%!"
            );
            // FARMING
            skills.addDefault("farming.name", "&aFarming");
            skills.addDefault("farming.icon", "DIAMOND_HOE");
            skills.addDefault("farming.max-level", 100);
            skills.addDefault("farming.description", List.of(
              "&7Harvest crops to gain experience.",
              "&7Become a master farmer."
            ));

            skills.addDefault("farming.rewards.1.Health", 1);
            skills.addDefault("farming.rewards.5.Regeneration", 1);
            skills.addDefault("farming.rewards.10.Mana", 2);
            skills.addDefault("farming.rewards.25.Health", 5);
            skills.addDefault("farming.rewards.25.Defense", 2);
            skills.addDefault("farming.rewards.50.Regeneration", 2);
            skills.addDefault("farming.rewards.100.Health", 10);

// FARMING XP: XP awarded for fully grown crops.
            skills.addDefault("xp-gains.farming.crops.WHEAT", 2.0);
            skills.addDefault("xp-gains.farming.crops.CARROTS", 2.0);
            skills.addDefault("xp-gains.farming.crops.POTATOES", 2.0);
            skills.addDefault("xp-gains.farming.crops.BEETROOTS", 3.0);
            skills.addDefault("xp-gains.farming.crops.NETHER_WART", 4.0);
            skills.addDefault("xp-gains.farming.crops.COCOA", 3.0);
            skills.addDefault("xp-gains.farming.crops.MELON", 5.0);
            skills.addDefault("xp-gains.farming.crops.PUMPKIN", 5.0);
            skills.addDefault("xp-gains.farming.crops.SWEET_BERRY_BUSH", 2.0);

// COMBAT XP: XP awarded for killing vanilla mobs.
            skills.addDefault("xp-gains.combat.vanilla.ZOMBIE", 5.0);
            skills.addDefault("xp-gains.combat.vanilla.SKELETON", 5.0);
            skills.addDefault("xp-gains.combat.vanilla.SPIDER", 4.0);
            skills.addDefault("xp-gains.combat.vanilla.CREEPER", 6.0);
            skills.addDefault("xp-gains.combat.vanilla.ENDERMAN", 10.0);
            skills.addDefault("xp-gains.combat.vanilla.BLAZE", 12.0);
            skills.addDefault("xp-gains.combat.vanilla.WITHER_SKELETON", 15.0);
            skills.addDefault("xp-gains.combat.vanilla.ENDER_DRAGON", 500.0);
            skills.addDefault("xp-gains.combat.vanilla.WITHER", 250.0);

// CUSTOM MOB XP: Keys are the IDs used in your mobDB.
// These IDs are case-sensitive in the current event handler.
            skills.addDefault("xp-gains.combat.custom-mobs.spider", 25.0);

// Additional examples for custom mobs:
            skills.addDefault("xp-gains.combat.custom-mobs.goblin", 15.0);
            skills.addDefault("xp-gains.combat.custom-mobs.boss", 100.0);
            // FISHING XP
            skills.addDefault("xp-gains.fishing.items.COD", 3.0);
            skills.addDefault("xp-gains.fishing.items.SALMON", 5.0);
            skills.addDefault("xp-gains.fishing.items.TROPICAL_FISH", 8.0);
            skills.addDefault("xp-gains.fishing.items.PUFFERFISH", 8.0);
            skills.addDefault("xp-gains.fishing.items.ENCHANTED_BOOK", 15.0);
            skills.addDefault("xp-gains.fishing.items.NAME_TAG", 10.0);
            skills.addDefault("xp-gains.fishing.items.NAUTILUS_SHELL", 12.0);

// FORAGING XP
            skills.addDefault("xp-gains.foraging.blocks.OAK_LOG", 2.0);
            skills.addDefault("xp-gains.foraging.blocks.SPRUCE_LOG", 2.0);
            skills.addDefault("xp-gains.foraging.blocks.BIRCH_LOG", 2.0);
            skills.addDefault("xp-gains.foraging.blocks.JUNGLE_LOG", 3.0);
            skills.addDefault("xp-gains.foraging.blocks.ACACIA_LOG", 3.0);
            skills.addDefault("xp-gains.foraging.blocks.DARK_OAK_LOG", 3.0);
            skills.addDefault("xp-gains.foraging.blocks.MANGROVE_LOG", 4.0);
            skills.addDefault("xp-gains.foraging.blocks.CHERRY_LOG", 4.0);
            skills.addDefault("xp-gains.foraging.blocks.CRIMSON_STEM", 4.0);
            skills.addDefault("xp-gains.foraging.blocks.WARPED_STEM", 4.0);

// MINING XP
            skills.addDefault("xp-gains.mining.blocks.COAL_ORE", 2.0);
            skills.addDefault("xp-gains.mining.blocks.DEEPSLATE_COAL_ORE", 3.0);
            skills.addDefault("xp-gains.mining.blocks.COPPER_ORE", 3.0);
            skills.addDefault("xp-gains.mining.blocks.DEEPSLATE_COPPER_ORE", 4.0);
            skills.addDefault("xp-gains.mining.blocks.IRON_ORE", 4.0);
            skills.addDefault("xp-gains.mining.blocks.DEEPSLATE_IRON_ORE", 5.0);
            skills.addDefault("xp-gains.mining.blocks.GOLD_ORE", 5.0);
            skills.addDefault("xp-gains.mining.blocks.DEEPSLATE_GOLD_ORE", 6.0);
            skills.addDefault("xp-gains.mining.blocks.REDSTONE_ORE", 4.0);
            skills.addDefault("xp-gains.mining.blocks.DEEPSLATE_REDSTONE_ORE", 5.0);
            skills.addDefault("xp-gains.mining.blocks.LAPIS_ORE", 5.0);
            skills.addDefault("xp-gains.mining.blocks.DEEPSLATE_LAPIS_ORE", 6.0);
            skills.addDefault("xp-gains.mining.blocks.DIAMOND_ORE", 10.0);
            skills.addDefault("xp-gains.mining.blocks.DEEPSLATE_DIAMOND_ORE", 12.0);
            skills.addDefault("xp-gains.mining.blocks.EMERALD_ORE", 12.0);
            skills.addDefault("xp-gains.mining.blocks.DEEPSLATE_EMERALD_ORE", 14.0);
            skills.addDefault("xp-gains.mining.blocks.NETHER_GOLD_ORE", 4.0);
            skills.addDefault("xp-gains.mining.blocks.NETHER_QUARTZ_ORE", 3.0);
            skills.addDefault("xp-gains.mining.blocks.ANCIENT_DEBRIS", 20.0);



            copyMissingDefaults(skills);
            }
            break;
          }

          case ("spells"): {
            {
            YamlConfiguration spells = getDefaultDB("spells");

            // FIREBALL — Classic fire damage spell with particle effects
            spells.addDefault("fireball.manaCost", 15.0);
            spells.addDefault("fireball.cooldown", 60);
            spells.addDefault("fireball.castSound", "ENTITY_FIREBALL_SHOOT");
            spells.addDefault("fireball.effects.fireDamage.type", "damage");
            spells.addDefault("fireball.effects.fireDamage.amount", 8.0);
            spells.addDefault("fireball.effects.fireDamage.damageType", "MAGIC");
            spells.addDefault("fireball.effects.fireDamage.radius", 2.0);
            spells.addDefault("fireball.effects.fireEffect.type", "fire");
            spells.addDefault("fireball.effects.fireEffect.duration", 100);
            spells.addDefault("fireball.effects.fireEffect.damageOverTime", 2.0);
            spells.addDefault("fireball.effects.fireParticles.type", "particle");
            spells.addDefault("fireball.effects.fireParticles.particle", "FLAME");
            spells.addDefault("fireball.effects.fireParticles.amount", 30);
            spells.addDefault("fireball.effects.fireParticles.offsetY", 1.0);
            spells.addDefault("fireball.effects.fireParticles.speed", 0.3);
            spells.addDefault("fireball.effects.fireParticles.color", "255,100,0");
            spells.addDefault("fireball.effects.fireParticles.ring", 1.5);
            spells.addDefault("fireball.effects.fireSound.type", "sound");
            spells.addDefault("fireball.effects.fireSound.sound", "BLOCK_FIRE_AMBIENT");
            spells.addDefault("fireball.effects.fireSound.volume", 1.0);
            spells.addDefault("fireball.effects.fireSound.pitch", 0.8);

            // ICE SHARD — Frost damage with slow effect
            spells.addDefault("iceShard.manaCost", 10.0);
            spells.addDefault("iceShard.cooldown", 40);
            spells.addDefault("iceShard.castSound", "ENTITY_GENERIC_EAT");
            spells.addDefault("iceShard.effects.iceDamage.type", "damage");
            spells.addDefault("iceShard.effects.iceDamage.amount", 5.0);
            spells.addDefault("iceShard.effects.iceDamage.damageType", "MAGIC");
            spells.addDefault("iceShard.effects.slowEffect.type", "potion");
            spells.addDefault("iceShard.effects.slowEffect.effectType", "SLOW");
            spells.addDefault("iceShard.effects.slowEffect.duration", 100);
            spells.addDefault("iceShard.effects.slowEffect.amplifier", 1);
            spells.addDefault("iceShard.effects.slowEffect.ambient", true);
            spells.addDefault("iceShard.effects.slowEffect.particles", true);
            spells.addDefault("iceShard.effects.iceParticles.type", "particle");
            spells.addDefault("iceShard.effects.iceParticles.particle", "SQUID_INK");
            spells.addDefault("iceShard.effects.iceParticles.amount", 20);
            spells.addDefault("iceShard.effects.iceParticles.offsetY", 0.5);
            spells.addDefault("iceShard.effects.iceParticles.speed", 0.2);
            spells.addDefault("iceShard.effects.iceParticles.color", "150,200,255");

            // LIGHTNING BOLT — High damage lightning strike
            spells.addDefault("lightningBolt.manaCost", 25.0);
            spells.addDefault("lightningBolt.cooldown", 120);
            spells.addDefault("lightningBolt.castSound", "ENTITY_LIGHTNING_BOLT_THUNDER");
            spells.addDefault("lightningBolt.effects.lightningDamage.type", "damage");
            spells.addDefault("lightningBolt.effects.lightningDamage.amount", 15.0);
            spells.addDefault("lightningBolt.effects.lightningDamage.damageType", "LIGHTNING_BOLT");
            spells.addDefault("lightningBolt.effects.lightningDamage.radius", 3.0);
            spells.addDefault("lightningBolt.effects.lightningFire.type", "fire");
            spells.addDefault("lightningBolt.effects.lightningFire.duration", 60);
            spells.addDefault("lightningBolt.effects.lightningParticles.type", "particle");
            spells.addDefault("lightningBolt.effects.lightningParticles.particle", "ELECTRIC_SPARK");
            spells.addDefault("lightningBolt.effects.lightningParticles.amount", 40);
            spells.addDefault("lightningBolt.effects.lightningParticles.offsetY", 2.0);
            spells.addDefault("lightningBolt.effects.lightningParticles.speed", 0.5);
            spells.addDefault("lightningBolt.effects.lightningParticles.ring", 2.0);

            // HEAL — Restores health to the caster
            spells.addDefault("heal.manaCost", 20.0);
            spells.addDefault("heal.cooldown", 200);
            spells.addDefault("heal.castSound", "ENTITY_PLAYER_LEVELUP");
            spells.addDefault("heal.effects.healParticle.type", "particle");
            spells.addDefault("heal.effects.healParticle.particle", "HEART");
            spells.addDefault("heal.effects.healParticle.amount", 15);
            spells.addDefault("heal.effects.healParticle.offsetY", 1.0);
            spells.addDefault("heal.effects.healParticle.speed", 0.1);
            spells.addDefault("heal.effects.healParticle.color", "255,0,100");
            spells.addDefault("heal.effects.regenPotion.type", "potion");
            spells.addDefault("heal.effects.regenPotion.effectType", "REGENERATION");
            spells.addDefault("heal.effects.regenPotion.duration", 100);
            spells.addDefault("heal.effects.regenPotion.amplifier", 1);
            spells.addDefault("heal.effects.regenPotion.ambient", true);
            spells.addDefault("heal.effects.regenPotion.particles", true);

            // SUMMON ZOMBIE — Summons a zombie ally
            spells.addDefault("summonZombie.manaCost", 30.0);
            spells.addDefault("summonZombie.cooldown", 300);
            spells.addDefault("summonZombie.castSound", "ENTITY_ZOMBIE_AMBIENT");
            spells.addDefault("summonZombie.effects.zombieSummon.type", "summon");
            spells.addDefault("summonZombie.effects.zombieSummon.mobType", "ZOMBIE");
            spells.addDefault("summonZombie.effects.zombieSummon.amount", 1);
            spells.addDefault("summonZombie.effects.zombieSummon.owner", "caster");
            spells.addDefault("summonZombie.effects.summonParticles.type", "particle");
            spells.addDefault("summonZombie.effects.summonParticles.particle", "SOUL");
            spells.addDefault("summonZombie.effects.summonParticles.amount", 25);
            spells.addDefault("summonZombie.effects.summonParticles.offsetY", 1.0);
            spells.addDefault("summonZombie.effects.summonParticles.speed", 0.2);
            spells.addDefault("summonZombie.effects.summonParticles.ring", 1.0);

            // STRENGTH BUFF — Temporary attack damage boost
            spells.addDefault("strengthBuff.manaCost", 12.0);
            spells.addDefault("strengthBuff.cooldown", 180);
            spells.addDefault("strengthBuff.castSound", "ENTITY_PLAYER_LEVELUP");
            spells.addDefault("strengthBuff.effects.strengthAttr.type", "attribute");
            spells.addDefault("strengthBuff.effects.strengthAttr.attribute", "GENERIC_ATTACK_DAMAGE");
            spells.addDefault("strengthBuff.effects.strengthAttr.amount", 5.0);
            spells.addDefault("strengthBuff.effects.strengthAttr.duration", 6000);
            spells.addDefault("strengthBuff.effects.strengthPotion.type", "potion");
            spells.addDefault("strengthBuff.effects.strengthPotion.effectType", "INCREASE_DAMAGE");
            spells.addDefault("strengthBuff.effects.strengthPotion.duration", 6000);
            spells.addDefault("strengthBuff.effects.strengthPotion.amplifier", 0);
            spells.addDefault("strengthBuff.effects.strengthPotion.ambient", true);
            spells.addDefault("strengthBuff.effects.strengthPotion.particles", true);
            spells.addDefault("strengthBuff.effects.buffParticles.type", "particle");
            spells.addDefault("strengthBuff.effects.buffParticles.particle", "VILLAGER_HAPPY");
            spells.addDefault("strengthBuff.effects.buffParticles.amount", 10);
            spells.addDefault("strengthBuff.effects.buffParticles.offsetY", 1.5);
            spells.addDefault("strengthBuff.effects.buffParticles.speed", 0.1);

            // GLOW ARROW — Marks targets with glow effect
            spells.addDefault("glowArrow.manaCost", 8.0);
            spells.addDefault("glowArrow.cooldown", 80);
            spells.addDefault("glowArrow.castSound", "ENTITY_ARROW_SHOOT");
            spells.addDefault("glowArrow.effects.glowEffect.type", "glow");
            spells.addDefault("glowArrow.effects.glowEffect.duration", 200);
            spells.addDefault("glowArrow.effects.glowParticles.type", "particle");
            spells.addDefault("glowArrow.effects.glowParticles.particle", "GLOW_SQUID_INK");
            spells.addDefault("glowArrow.effects.glowParticles.amount", 15);
            spells.addDefault("glowArrow.effects.glowParticles.offsetY", 0.5);
            spells.addDefault("glowArrow.effects.glowParticles.speed", 0.2);

            // KNOCKBACK BLAST — Pushes enemies away
            spells.addDefault("knockbackBlast.manaCost", 10.0);
            spells.addDefault("knockbackBlast.cooldown", 60);
            spells.addDefault("knockbackBlast.castSound", "ENTITY_GENERIC_EXPLODE");
            spells.addDefault("knockbackBlast.effects.knockbackEffect.type", "knockback");
            spells.addDefault("knockbackBlast.effects.knockbackEffect.strength", 2.0);
            spells.addDefault("knockbackBlast.effects.knockbackEffect.height", 1.0);
            spells.addDefault("knockbackBlast.effects.blastDamage.type", "damage");
            spells.addDefault("knockbackBlast.effects.blastDamage.amount", 3.0);
            spells.addDefault("knockbackBlast.effects.blastDamage.damageType", "MAGIC");
            spells.addDefault("knockbackBlast.effects.blastParticles.type", "particle");
            spells.addDefault("knockbackBlast.effects.blastParticles.particle", "CLOUD");
            spells.addDefault("knockbackBlast.effects.blastParticles.amount", 20);
            spells.addDefault("knockbackBlast.effects.blastParticles.speed", 0.3);
            spells.addDefault("knockbackBlast.effects.blastParticles.ring", 1.5);

            copyMissingDefaults(spells);
            }
            break;
          }

        }

        saveData();
        return true;
    }

    /**
     * Copies default values added via addDefault() into the config,
     * preserving any user-set values. Uses the standard Bukkit API.
     */
    private void copyMissingDefaults(YamlConfiguration config) {
      if (config == null) return;
      // copyDefaults(true) sets values from addDefault() only where the key is null,
      // preserving any user-set values. Then we recurse into nested sections.
      config.options().copyDefaults(true);
      copyMissingDefaultsRecursive(config);
    }

    private void copyMissingDefaultsRecursive(YamlConfiguration config) {
      // After copyDefaults(true), nested sections may still have missing keys
      // because copyDefaults doesn't recurse into existing sections.
      // We manually recurse to fill in new keys in sections the user already has.
      for (String key : config.getKeys(false)) {
        Object value = config.get(key);
        if (value instanceof YamlConfiguration section) {
          section.options().copyDefaults(true);
          copyMissingDefaultsRecursive(section);
        }
      }
    }


    public static YamlConfiguration getFileConfig(String ymlFile) {
        int index = 0;
        try {
          for (String s : RPGCraft.yamlFiles) {
            if (Objects.equals(s, ymlFile)) {
              return RPGCraft.fileConfigurationList.get(index);
            }
            index++;
          }
          for (String s : DBFolders) {
            if (Objects.equals(DBFileConfiguration.get(s), DBFileConfiguration.get(ymlFile)) && DBFileConfiguration.get(s) != null) {
              //Bukkit.getLogger().info(DBFileConfiguration.get(s).get(0).getCurrentPath());
              return DBFileConfiguration.get(s).get(0);
            }
          }
        } catch(IndexOutOfBoundsException ignored){}

        return null;
    }

    public static YamlConfiguration getFileConfig(String ymlFile, int fileCount) {
      int index = 0;
      try {
        for (String s : RPGCraft.yamlFiles) {
          if (Objects.equals(s, ymlFile)) {
            return RPGCraft.fileConfigurationList.get(index);
          }
        index++;
        }
        for (String s : DBFolders) {
          if (Objects.equals(DBFileConfiguration.get(s), DBFileConfiguration.get(ymlFile)) && DBFileConfiguration.get(s) != null) {
            return DBFileConfiguration.get(s).get(fileCount);
          }
        }
      } catch(IndexOutOfBoundsException ignored){}

      return null;
    }

    public static void setDB(String DB, String filePath, String path, String value){
      if(Objects.equals(filePath, "Default.yml")){
        getDefaultDB(DB).set(path, value);
      }else{
        List<YamlConfiguration> yamls = DBFileConfiguration.get(DB);
        if(yamls == null) return;
        File file = new File(getPlugin().getDataFolder().getAbsolutePath() + "/" + DB, filePath);
      }
    }

    public static YamlConfiguration getDefaultDB(String DBFile) {
        /*File file = new File(RPGCraft.getPlugin().getDataFolder().getAbsolutePath(), DBFile);
        File Defaultfile = new File(file.getAbsolutePath(), "Default.yml");
        if(!file.exists()){
          file.mkdir();
        }
        if (!Defaultfile.exists()){
          try {
            Defaultfile.createNewFile();
          }catch (IOException e){
            Bukkit.getLogger().warning("Fail to get default.yml in DB");
            e.printStackTrace();
            return null;
          }
        }
        return YamlConfiguration.loadConfiguration(Defaultfile);
        */

        return DBFileConfiguration.get(DBFile).getFirst();
    }


  public List<YamlConfiguration> getAllFilesConfig(File directory) {
    List<YamlConfiguration> configs = new ArrayList<>();

    File[] files = directory.listFiles();

    if (files == null) {
      return configs;
    }

    for (File file : files) {
      if (lastLoadErrorFile != null) return configs;
      if (file.isDirectory()) {
        configs.addAll(getAllFilesConfig(file));
        if (lastLoadErrorFile != null) return configs;
      } else if (file.isFile()
        && file.getName().toLowerCase(java.util.Locale.ROOT)
        .endsWith(".yml")) {
        YamlConfiguration configuration = loadYamlConfiguration(file);
        if (configuration == null) return configs;
        configs.add(configuration);
      }
    }

    return configs;
  }

  private YamlConfiguration loadYamlConfiguration(File file) {
    YamlConfiguration configuration = new YamlConfiguration();
    try {
      configuration.load(file);
      return configuration;
    } catch (IOException | InvalidConfigurationException e) {
      lastLoadErrorFile = RPGCraft.getPlugin().getDataFolder().toPath()
        .relativize(file.toPath()).toString().replace(File.separatorChar, '/');
      Bukkit.getLogger().severe("Failed to load YAML file '" + lastLoadErrorFile + "': " + e.getMessage());
      return null;
    }
  }

  private void restoreConfigurations(
    List<YamlConfiguration> previousConfigurations,
    Map<String, List<YamlConfiguration>> previousDBConfigurations
  ) {
    RPGCraft.fileConfigurationList.clear();
    RPGCraft.fileConfigurationList.addAll(previousConfigurations);
    RPGCraft.DBFileConfiguration.clear();
    RPGCraft.DBFileConfiguration.putAll(previousDBConfigurations);
  }

  public List<File> getAllFiles(File directory) {
    List<File> filesFound = new ArrayList<>();

    File[] files = directory.listFiles();

    if (files == null) {
      return filesFound;
    }

    for (File file : files) {
      if (file.isDirectory()) {
        filesFound.addAll(getAllFiles(file));
      } else if (file.isFile()
        && file.getName().toLowerCase(java.util.Locale.ROOT)
        .endsWith(".yml")) {
        filesFound.add(file);
      }
    }

    return filesFound;
  }


  public Object getOption(String file, String path){
        if (getFileConfig(file).get(path) == null){
          for (String s : DBFolders) {
            if (Objects.equals(DBFileConfiguration.get(s), DBFileConfiguration.get(file)) && DBFileConfiguration.get(s) != null) {
              //Bukkit.getLogger().info(DBFileConfiguration.get(s).get(0).getCurrentPath());
              for (YamlConfiguration config : DBFileConfiguration.get(s)){
                if (config.get(path.replace("[", "").replace("]", "")) != null){
                  return config.get(path.replace("[", "").replace("]", ""));
                }
              }
            }
          }
        }
        return getFileConfig(file).get(path);
    }
    public void setOption(String file, String path, Object option){
      try {
        getFileConfig(file).set(path, option);
      } catch (NullPointerException e){
        for (String s : DBFolders) {
          if (Objects.equals(DBFileConfiguration.get(s), DBFileConfiguration.get(file)) && DBFileConfiguration.get(s) != null) {
            for (YamlConfiguration config : DBFileConfiguration.get(s)){
              try {
                getFileConfig(file).set(path, option);
                saveData();
                return;
              } catch (NullPointerException er){
                er.fillInStackTrace();
              }
            }
          }
        }
      }
      saveData();
    }
    public void setOption(String path, Object val, String db){
      getDefaultDB(db).set(path, val);
      saveData();
    }

    public void deleteOption(String file, String path){ getFileConfig(file).set(path, null); }


  public List<ItemStack> getCustomItems() {
    List<ItemStack> items = new ArrayList<>();
    CustomItemRecipeUnlocks.clear();

    List<YamlConfiguration> itemDB =
      DBFileConfiguration.get("itemDB");

    if (itemDB == null || itemDB.isEmpty()) {
      Bukkit.getLogger().warning("No itemDB files loaded.");
      return items;
    }

    // Rebuild the cache from the newly loaded YAML files.
    ItemDB.clear();

    for (YamlConfiguration config : itemDB) {
      if (config == null) {
        continue;
      }

      for (String name : config.getKeys(false)) {
        if (!config.contains(name + ".ItemID")) {
          continue;
        }

        ItemStack item = getItem(name);

        if (item != null) {
          items.add(item);
        }
      }
    }

    Bukkit.getLogger().info(
      "Reloaded " + items.size() + " custom item definitions."
    );

    return items;
  }



  public static ItemStack getItem(String name) {
    if (name == null || name.isBlank()) {
      return null;
    }

    List<YamlConfiguration> itemDB = DBFileConfiguration.get("itemDB");
    if (itemDB == null || itemDB.isEmpty()) {
      Bukkit.getLogger().warning("Item database is not loaded.");
      return null;
    }

    YamlConfiguration itemFile = null;

    for (YamlConfiguration yaml : itemDB) {
      if (yaml != null && yaml.contains(name + ".ItemID")) {
        itemFile = yaml;
        break;
      }
    }

    if (itemFile == null) {
      Bukkit.getLogger().warning("Item not found in itemDB: " + name);
      return null;
    }

    return createItem(name, itemFile, true);
  }

  private static ItemStack createItem(
    String name,
    YamlConfiguration itemFile,
    boolean registerRecipe
  ) {
    String itemTypeName = itemFile.getString(name + ".itemType");
    Material material = itemTypeName == null
      ? null
      : Material.matchMaterial(itemTypeName);

    if (material == null || !material.isItem()) {
      Bukkit.getLogger().warning(
        "Invalid item material '" + itemTypeName
          + "' for custom item '" + name + "'."
      );
      return null;
    }

    String itemID = itemFile.getString(name + ".ItemID");
    if (itemID == null || itemID.isBlank()) {
      Bukkit.getLogger().warning(
        "Custom item '" + name + "' has no ItemID."
      );
      return null;
    }

    ItemStack item = new ItemStack(material);
    ItemMeta meta = item.getItemMeta();

    if (meta == null) {
      return null;
    }

    List<String> lore = new ArrayList<>();
    List<String> pdc = new ArrayList<>();

    ItemDB.put(itemID, itemFile);

    pdc.add("ItemID;" + itemID);

    applyLore(name, itemFile, lore);

    int attributes = applyStats(name, itemFile, lore, pdc);
    if (attributes > 0) {
      lore.add(0, "");
    }

    applyNameAndModelData(name, itemFile, meta);
    applyEnchantments(name, itemFile, meta);
    applyHideFlags(name, itemFile, meta);
    applyEnchantmentGlintOverride(name, itemFile, meta);
    applyRarity(name, itemFile, lore);
    applySpecialMeta(name, itemFile, item, meta);

    meta.lore(lore.isEmpty() ? null : MM(lore));
    item.setItemMeta(meta);
    CustomEnchantments.applyConfiguredEnchantments(item, itemFile.getStringList(name + ".customEnchantments"));
    if (itemFile.get(name + ".AttackDamage") != null) {
      removeBaseAttackDamageModifier(item);
    }

    String permission = itemFile.getString(
      name + ".recipe.permission"
    );

    if (permission != null && !permission.isBlank()) {
      pdc.add("craftPerms;" + permission);
    }

    for (String entry : pdc) {
      String[] parts = entry.split(";", 2);

      if (parts.length == 2) {
        PDCHelper.setItemPDC(parts[0], item, parts[1]);
      }
    }

    PDCHelper.setItemPDC("customItemName", item, name);

    // Register the recipe separately from checking whether this
    // particular ItemStack happens to have recipes associated with it.
    if (registerRecipe && itemFile.contains(name + ".recipe.type")) {
      addRecipe(name, itemFile, item);
    }

    return item;
  }

  private static void addRecipe(
    String name,
    YamlConfiguration file,
    ItemStack item
  ) {
    String type = file.getString(name + ".recipe.type", "")
      .toLowerCase(java.util.Locale.ROOT);

    if (type.isBlank()) {
      return;
    }

    try {
      NamespacedKey key = new NamespacedKey(RPGCraft.getPlugin(), name);

      // Do not register the same recipe twice.
      org.bukkit.inventory.Recipe existingRecipe = Bukkit.getRecipe(key);
      if (existingRecipe != null) {
        CustomItemRecipeUnlocks.register(existingRecipe);
        return;
      }

      boolean registered = switch (type) {
        case "shaped" -> addShapedRecipe(name, file, item, key);
        case "shapeless" -> addShapelessRecipe(name, file, item, key);
        default -> {
          Bukkit.getLogger().warning(
            "Unknown recipe type '" + type + "' for custom item '" + name + "'."
          );
          yield false;
        }
      };

      if (!registered) {
        Bukkit.getLogger().warning(
          "Recipe for custom item '" + name + "' was not registered."
        );
        return;
      }
    } catch (IllegalArgumentException | IllegalStateException exception) {
      Bukkit.getLogger().warning(
        "Could not register recipe for custom item '" + name + "': "
          + exception.getMessage()
      );
    }
  }

  private static boolean addShapedRecipe(
    String name,
    YamlConfiguration file,
    ItemStack item,
    NamespacedKey key
  ) {
    List<String> shape = file.getStringList(name + ".recipe.shape");
    if (!isValidRecipeShape(shape)) {
      Bukkit.getLogger().warning(
        "Invalid shaped recipe pattern for custom item '" + name + "'."
      );
      return false;
    }

    Set<Character> usedSymbols = new HashSet<>();
    for (String row : shape) {
      for (char symbol : row.toCharArray()) {
        if (!Character.isWhitespace(symbol)) usedSymbols.add(symbol);
      }
    }

    Map<Character, RecipeChoice> ingredients = new HashMap<>();
    for (String entry : file.getStringList(name + ".recipe.ingredients")) {
      String[] parts = entry.split(":", 2);
      if (parts.length != 2 || parts[0].trim().length() != 1) {
        Bukkit.getLogger().warning(
          "Invalid shaped ingredient '" + entry + "' for custom item '" + name + "'."
        );
        return false;
      }

      char symbol = parts[0].trim().charAt(0);
      if (Character.isWhitespace(symbol) || symbol == '_'
        || !usedSymbols.contains(symbol) || ingredients.containsKey(symbol)) {
        Bukkit.getLogger().warning(
          "Invalid shaped ingredient symbol in '" + entry
            + "' for custom item '" + name + "'."
        );
        return false;
      }

      RecipeChoice choice = getRecipeChoice(name, parts[1].trim());
      if (choice == null) return false;
      ingredients.put(symbol, choice);
    }

    if (!ingredients.keySet().containsAll(usedSymbols)) {
      Bukkit.getLogger().warning(
        "Missing shaped recipe ingredients for custom item '" + name + "'."
      );
      return false;
    }

    ShapedRecipe recipe = new ShapedRecipe(key, item);
    recipe.shape(shape.toArray(String[]::new));
    ingredients.forEach(recipe::setIngredient);
    boolean registered = Bukkit.addRecipe(recipe);
    if (registered) CustomItemRecipeUnlocks.register(recipe);
    return registered;
  }

  private static boolean addShapelessRecipe(
    String name,
    YamlConfiguration file,
    ItemStack item,
    NamespacedKey key
  ) {
    List<String> entries = file.getStringList(name + ".recipe.ingredients");
    if (entries.isEmpty()) {
      Bukkit.getLogger().warning(
        "Shapeless recipe for custom item '" + name + "' has no ingredients."
      );
      return false;
    }

    ShapelessRecipe recipe = new ShapelessRecipe(key, item);
    int totalIngredients = 0;
    for (String entry : entries) {
      int separator = entry.lastIndexOf(':');
      if (separator <= 0 || separator == entry.length() - 1) {
        Bukkit.getLogger().warning(
          "Invalid shapeless ingredient '" + entry + "' for custom item '" + name + "'."
        );
        return false;
      }

      String itemReference = entry.substring(0, separator).trim();
      int amount;
      try {
        amount = Integer.parseInt(entry.substring(separator + 1).trim());
      } catch (NumberFormatException exception) {
        Bukkit.getLogger().warning(
          "Invalid shapeless ingredient amount in '" + entry
            + "' for custom item '" + name + "'."
        );
        return false;
      }

      if (amount < 1 || amount > 9 || totalIngredients + amount > 9) {
        Bukkit.getLogger().warning(
          "Shapeless recipe for custom item '" + name
            + "' must use between 1 and 9 ingredient slots."
        );
        return false;
      }

      RecipeChoice choice = getRecipeChoice(name, itemReference);
      if (choice == null) return false;

      for (int i = 0; i < amount; i++) {
        recipe.addIngredient(choice);
      }
      totalIngredients += amount;
    }

    boolean registered = Bukkit.addRecipe(recipe);
    if (registered) CustomItemRecipeUnlocks.register(recipe);
    return registered;
  }

  private static boolean isValidRecipeShape(List<String> shape) {
    if (shape == null || shape.isEmpty() || shape.size() > 3) return false;
    String firstRow = shape.getFirst();
    if (firstRow == null) return false;
    int width = firstRow.length();
    if (width < 1 || width > 3) return false;

    boolean hasIngredient = false;
    for (String row : shape) {
      if (row == null || row.length() != width) return false;
      for (char symbol : row.toCharArray()) {
        if (!Character.isWhitespace(symbol)) hasIngredient = true;
      }
    }
    return hasIngredient;
  }

  private static RecipeChoice getRecipeChoice(String owner, String itemReference) {
    RecipeIngredientDefinition ingredient = resolveRecipeIngredient(
      itemReference,
      DBFileConfiguration.get("itemDB")
    );
    if (ingredient == null) {
      Bukkit.getLogger().warning(
        "Unknown recipe ingredient '" + itemReference
          + "' for custom item '" + owner + "'."
      );
      return null;
    }

    if (ingredient.customItem() != null) {
      CustomItemDefinition customItem = ingredient.customItem();
      ItemStack customStack = createItem(
        customItem.name(), customItem.file(), false
      );
      if (customStack == null) {
        Bukkit.getLogger().warning(
          "Could not load custom recipe ingredient '" + itemReference
            + "' for custom item '" + owner + "'."
        );
        return null;
      }
      return new RecipeChoice.ExactChoice(customStack);
    }

    return new RecipeChoice.MaterialChoice(ingredient.material());
  }

  static RecipeIngredientDefinition resolveRecipeIngredient(
    String reference,
    List<YamlConfiguration> itemFiles
  ) {
    CustomItemDefinition customItem = findCustomItemDefinition(itemFiles, reference);
    if (customItem != null) {
      return new RecipeIngredientDefinition(null, customItem);
    }

    if (reference == null || reference.isBlank()) return null;
    Material material = Material.matchMaterial(reference.trim());
    if (material == null || !material.isItem()) return null;
    return new RecipeIngredientDefinition(material, null);
  }

  public static boolean isCustomItemReference(String reference) {
    return findCustomItemDefinition(
      DBFileConfiguration.get("itemDB"), reference
    ) != null;
  }

  private static CustomItemDefinition findCustomItemDefinition(
    List<YamlConfiguration> itemFiles,
    String reference
  ) {
    if (itemFiles == null || reference == null || reference.isBlank()) return null;
    String normalized = reference.trim();

    for (YamlConfiguration file : itemFiles) {
      if (file == null) continue;
      for (String name : file.getKeys(false)) {
        if (file.contains(name + ".ItemID")
          && normalized.equalsIgnoreCase(file.getString(name + ".ItemID", "").trim())) {
          return new CustomItemDefinition(name, file);
        }
      }
    }

    for (YamlConfiguration file : itemFiles) {
      if (file == null) continue;
      for (String name : file.getKeys(false)) {
        if (file.contains(name + ".ItemID") && normalized.equalsIgnoreCase(name)) {
          return new CustomItemDefinition(name, file);
        }
      }
    }

    return null;
  }

  static record CustomItemDefinition(String name, YamlConfiguration file) {}

  static record RecipeIngredientDefinition(
    Material material,
    CustomItemDefinition customItem
  ) {}


  /**
   * Converts camel-case stat keys to readable display names.
   * Examples:
   * AttackDamage -> Attack Damage
   * ManaRegeneration -> Mana Regeneration
   */
  private static String formatStatName(String stat) {
    if (stat == null || stat.isBlank()) {
      return "";
    }

    return stat.replaceAll("([a-z0-9])([A-Z])", "$1 $2");
  }

  private static int applyStats(
    String name,
    YamlConfiguration itemFile,
    List<String> lore,
    List<String> pdc
  ) {
    int count = 0;

    for (String stat : RPGCraft.itemStats) {
      String path = name + "." + stat;

      if (!itemFile.contains(path)) {
        continue;
      }

      Object rawValue = itemFile.get(path);
      if (rawValue == null) {
        continue;
      }

      String value = String.valueOf(rawValue);
      Object rawSymbol = yamlGetter.getConfig(
        "stats." + stat + ".char", null, true
      );
      String symbol = rawSymbol == null
        ? ""
        : String.valueOf(rawSymbol);

      lore.add("&8" + formatStatName(stat) + ": &f+" + value + symbol);

      pdc.add(stat + ";" + value);
      count++;
    }

    return count;
  }

  private static void removeBaseAttackDamageModifier(ItemStack item) {
    ItemAttributeModifiers modifiers = item.getData(DataComponentTypes.ATTRIBUTE_MODIFIERS);
    Collection<ItemAttributeModifiers.Entry> entries = modifiers == null
      ? List.of()
      : modifiers.modifiers();
    ItemAttributeModifiers.Builder replacement = ItemAttributeModifiers.itemAttributes();

    for (ItemAttributeModifiers.Entry entry : withoutAttackDamageModifiers(
      entries,
      modifier -> modifier.attribute().getKey().toString()
    )) {
      replacement.addModifier(entry.attribute(), entry.modifier(), entry.getGroup(), entry.display());
    }

    item.setData(DataComponentTypes.ATTRIBUTE_MODIFIERS, replacement);
  }

  static <T> List<T> withoutAttackDamageModifiers(
    Collection<T> modifiers,
    Function<T, String> attributeKey
  ) {
    if (modifiers == null || modifiers.isEmpty()) {
      return List.of();
    }

    return modifiers.stream()
      .filter(modifier -> !"minecraft:attack_damage".equals(attributeKey.apply(modifier)))
      .toList();
  }

  private static void applyNameAndModelData(
    String name,
    YamlConfiguration file,
    ItemMeta meta
  ) {
    String displayName = file.getString(name + ".name");

    if (displayName != null) {
      meta.itemName(MM(displayName));
    }

    if (file.contains(name + ".customModelData")) {
      meta.setCustomModelData(
        file.getInt(name + ".customModelData")
      );
    }
  }

  private static void applyEnchantments(
    String name,
    YamlConfiguration file,
    ItemMeta meta
  ) {
    for (String entry : file.getStringList(name + ".enchantments")) {
      String[] parts = entry.split(":", 2);

      if (parts.length != 2) {
        Bukkit.getLogger().warning(
          "Invalid enchantment '" + entry
            + "' on custom item '" + name + "'."
        );
        continue;
      }

      Enchantment enchantment = Enchantment.getByName(
        parts[0].trim().toUpperCase(java.util.Locale.ROOT)
      );

      if (enchantment == null) {
        // Also accept modern namespaced enchantment keys.
        org.bukkit.NamespacedKey key =
          org.bukkit.NamespacedKey.fromString(
            parts[0].trim().toLowerCase(java.util.Locale.ROOT)
          );

        if (key != null) {
          enchantment = org.bukkit.Registry.ENCHANTMENT.get(key);
        }
      }

      try {
        int level = Integer.parseInt(parts[1].trim());

        if (enchantment != null && level > 0) {
          meta.addEnchant(enchantment, level, true);
        } else {
          Bukkit.getLogger().warning(
            "Invalid enchantment or level '" + entry
              + "' on custom item '" + name + "'."
          );
        }
      } catch (NumberFormatException ex) {
        Bukkit.getLogger().warning(
          "Invalid enchantment level '" + entry
            + "' on custom item '" + name + "'."
        );
      }
    }
  }

  private static void applyHideFlags(
    String name,
    YamlConfiguration file,
    ItemMeta meta
  ) {
    for (String entry : file.getStringList(name + ".hide")) {
      String flagName = entry.trim().toUpperCase(
        java.util.Locale.ROOT
      );

      if (!flagName.startsWith("HIDE_")) {
        flagName = "HIDE_" + flagName;
      }

      try {
        meta.addItemFlags(ItemFlag.valueOf(flagName));
      } catch (IllegalArgumentException ex) {
        Bukkit.getLogger().warning(
          "Invalid item hide flag '" + entry
            + "' on custom item '" + name + "'."
        );
      }
    }
  }

  private static void applyEnchantmentGlintOverride(
    String name,
    YamlConfiguration file,
    ItemMeta meta
  ) {
    String path = name + ".enchantmentGlintOverride";
    if (file.contains(path)) {
      meta.setEnchantmentGlintOverride(file.getBoolean(path));
    }
  }

  private static void applyLore(
    String name,
    YamlConfiguration file,
    List<String> lore
  ) {
    if (!file.contains(name + ".lore")) {
      return;
    }

    if (isConfigSet("items.lore.prefix")) {
      lore.add(String.valueOf(yamlGetter.getConfig("items.lore.prefix", null, true)));
    }

    for (String line : file.getStringList(name + ".lore")) {
      lore.add(line);
    }

    if (isConfigSet("items.lore.suffix")) {
      lore.add(String.valueOf(yamlGetter.getConfig("items.lore.suffix", null, true)));
    }
  }

  private static void applyRarity(
    String name,
    YamlConfiguration file,
    List<String> lore
  ) {
    String rarity = file.getString(name + ".rarity");

    if (rarity == null || rarity.isBlank()) {
      return;
    }

    String rarityText = getFileConfig("config").getString(
      "items.display.rarity." + rarity
    );

    if (rarityText != null) {
      lore.add("");
      lore.add(rarityText);
      lore.add("");
    }
  }

  private static void applySpecialMeta(
    String name,
    YamlConfiguration file,
    ItemStack item,
    ItemMeta meta
  ) {
    if (meta instanceof LeatherArmorMeta leatherMeta
      && file.contains(name + ".color")) {

      String[] rgb = file.getString(name + ".color", "").split(",");

      if (rgb.length == 3) {
        try {
          int red = Integer.parseInt(rgb[0].trim());
          int green = Integer.parseInt(rgb[1].trim());
          int blue = Integer.parseInt(rgb[2].trim());

          if (red >= 0 && red <= 255
            && green >= 0 && green <= 255
            && blue >= 0 && blue <= 255) {
            leatherMeta.setColor(Color.fromRGB(red, green, blue));
          }
        } catch (NumberFormatException ex) {
          Bukkit.getLogger().warning(
            "Invalid leather armor color for item '" + name + "'."
          );
        }
      }
    }

    if (meta instanceof BookMeta bookMeta) {
      if (file.contains(name + ".title")) {
        bookMeta.setTitle(file.getString(name + ".title", ""));
      }

      if (file.contains(name + ".author")) {
        bookMeta.setAuthor(file.getString(name + ".author", ""));
      }

      if (file.contains(name + ".pages")) {
        bookMeta.pages(MM(file.getStringList(name + ".pages")));
      }
    }
  }


  public boolean isItemSetInAnyITEMDBFile(String path) {
      List<YamlConfiguration> itemDB = DBFileConfiguration.get("itemDB");
      YamlConfiguration itemFile = null;
      for (YamlConfiguration yaml : itemDB) {
        if (yaml.get(path) != null) {
          itemFile = yaml;
          break;
        }
      }
      return itemFile.get(path) != null;
    }

    public boolean isItemSet(String path, FileConfiguration itemFile) {
      return itemFile.get(path) != null;
    }

    public static boolean isConfigSet(String path) {
        return getFileConfig("config").get(path) != null;
    }

}
