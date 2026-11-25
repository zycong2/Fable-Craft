package io.RPGCraft.FableCraft.core.Integrations;

import io.RPGCraft.FableCraft.RPGCraft;
import io.RPGCraft.FableCraft.core.YAML.yamlManager;
import kr.toxicity.hud.api.BetterHudAPI;
import kr.toxicity.hud.api.placeholder.HudPlaceholder;
import kr.toxicity.hud.api.plugin.ReloadFlagType;
import kr.toxicity.hud.api.plugin.ReloadState;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class BetterHudIntegration {
  private static final String SKIN_PLACEHOLDER = "rpgcraft_npc_skin";
  private static final String SKIN_DATA_PATH = "betterhud.npcSkin";
  private static final String HEAD_ID = "rpgcraft_npc_head";
  private static volatile String selectedSkinName = "";
  private static boolean initialized;

  private BetterHudIntegration() {}

  public static void initialize() {
    if (!RPGCraft.IsBetterHud) return;

    try {
      selectedSkinName = yamlManager.getInstance().getFileConfig("data").getString(SKIN_DATA_PATH, "");
      BetterHudAPI.inst().getPlaceholderManager().getStringContainer().addPlaceholder(
        SKIN_PLACEHOLDER,
        HudPlaceholder.of((args, reason) -> player -> selectedSkinName)
      );
      initialized = true;
      Plugin betterHud = Bukkit.getPluginManager().getPlugin("BetterHud");
      if (betterHud != null && betterHud.isEnabled()) {
        verifyCustomMobHeads(betterHud);
      }
      RPGCraft.getPlugin().getLogger().info("BetterHud NPC head integration enabled.");
    } catch (RuntimeException e) {
      RPGCraft.getPlugin().getLogger().severe("Could not initialize the BetterHud NPC head integration: " + e.getMessage());
    }
  }

  private static void verifyCustomMobHeads(Plugin betterHud) {
    List<YamlConfiguration> mobConfigs = RPGCraft.DBFileConfiguration.get("mobDB");
    if (mobConfigs == null || mobConfigs.isEmpty()) return;

    File headConfigFile = new File(new File(betterHud.getDataFolder(), "images"), "entity-head-image.yml");
    if (!headConfigFile.isFile()) {
      RPGCraft.getPlugin().getLogger().warning("Could not verify custom mob heads: BetterHud's images/entity-head-image.yml was not found.");
      return;
    }

    try {
      YamlConfiguration headConfig = new YamlConfiguration();
      headConfig.load(headConfigFile);

      ConfigurationSection playerImage = headConfig.getConfigurationSection("player");
      ConfigurationSection playerSettings = playerImage == null ? null : playerImage.getConfigurationSection("setting");
      Set<String> followedHeads = new HashSet<>();
      boolean followsEntityType = playerSettings != null
        && "entity_type".equalsIgnoreCase(playerSettings.getString("follow", ""));
      if (playerSettings != null) {
        for (String head : playerSettings.getStringList("children")) {
          followedHeads.add(normalizeHeadId(head));
        }
      }

      Set<String> imageHeads = new HashSet<>();
      for (String head : headConfig.getKeys(false)) {
        ConfigurationSection image = headConfig.getConfigurationSection(head);
        if (image != null && !image.getString("file", "").isBlank()) {
          imageHeads.add(normalizeHeadId(head));
        }
      }

      Set<String> missingHeads = new LinkedHashSet<>();
      int mobCount = 0;
      for (YamlConfiguration mobConfig : mobConfigs) {
        for (String mobId : mobConfig.getKeys(false)) {
          ConfigurationSection mob = mobConfig.getConfigurationSection(mobId);
          if (mob == null) continue;

          String typeName = mob.getString("type", "").trim();
          if (typeName.isEmpty()) continue;
          mobCount++;

          String headId = getBetterHudHeadId(typeName);
          if (headId == null) {
            missingHeads.add(mobId + " (" + typeName + ")");
            continue;
          }
          String normalizedHeadId = normalizeHeadId(headId);
          if (!imageHeads.contains(normalizedHeadId) || !followsEntityType || !followedHeads.contains(normalizedHeadId)) {
            missingHeads.add(mobId + " (" + typeName + ")");
          }
        }
      }

      if (missingHeads.isEmpty()) {
        RPGCraft.getPlugin().getLogger().info("Verified BetterHud entity-head mappings for " + mobCount + " custom mob definitions.");
      } else {
        RPGCraft.getPlugin().getLogger().warning("BetterHud is missing entity-head mappings for custom mobs: " + String.join(", ", missingHeads)
          + ". Check images/entity-head-image.yml and its player setting children list.");
      }
    } catch (IOException | InvalidConfigurationException e) {
      RPGCraft.getPlugin().getLogger().warning("Could not verify BetterHud custom mob heads: " + e.getMessage());
    }
  }

  private static String getBetterHudHeadId(String entityTypeName) {
    String entityType;
    try {
      entityType = EntityType.valueOf(entityTypeName.toUpperCase(Locale.ROOT)).name();
    } catch (IllegalArgumentException e) {
      return null;
    }

    return switch (entityType) {
      case "COD", "SALMON", "TROPICAL_FISH", "PUFFERFISH" -> "fish";
      case "CAVE_SPIDER" -> "spider";
      case "POLAR_BEAR" -> "bear";
      default -> entityType;
    };
  }

  private static String normalizeHeadId(String headId) {
    return headId.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
  }

  public static boolean isInitialized() {
    return initialized;
  }

  public static boolean addNpcSkin(String skinName) {
    if (!initialized || skinName == null || skinName.isBlank()) return false;

    Plugin betterHud = Bukkit.getPluginManager().getPlugin("BetterHud");
    if (betterHud == null || !betterHud.isEnabled()) return false;

    File layoutFile = new File(new File(betterHud.getDataFolder(), "layouts"), "entity-layout.yml");
    if (!layoutFile.isFile()) {
      RPGCraft.getPlugin().getLogger().severe("Could not find BetterHud's layouts/entity-layout.yml.");
      return false;
    }

    try {
      YamlConfiguration layoutConfig = new YamlConfiguration();
      layoutConfig.options().parseComments(true);
      layoutConfig.load(layoutFile);

      ConfigurationSection entityHealthImage = layoutConfig.getConfigurationSection("entity_health_image");
      if (entityHealthImage == null) {
        RPGCraft.getPlugin().getLogger().severe("BetterHud's entity-layout.yml does not define entity_health_image.");
        return false;
      }

      double x = 0;
      double y = -20;
      double scale = 2;
      boolean playerImageFound = false;
      ConfigurationSection images = entityHealthImage.getConfigurationSection("images");
      if (images != null) {
        for (String key : images.getKeys(false)) {
          ConfigurationSection image = images.getConfigurationSection(key);
          if (image != null && "player".equalsIgnoreCase(image.getString("name", ""))) {
            playerImageFound = true;
            x = image.getDouble("x", x);
            y = image.getDouble("y", y);
            scale = image.getDouble("scale", scale);
            images.set(key, null);
            break;
          }
        }
      }

      ConfigurationSection heads = entityHealthImage.getConfigurationSection("heads");
      if (heads == null) {
        heads = entityHealthImage.createSection("heads");
      }

      String headKey = null;
      for (String key : heads.getKeys(false)) {
        ConfigurationSection head = heads.getConfigurationSection(key);
        if (head != null && HEAD_ID.equals(head.getString("name"))) {
          headKey = key;
          break;
        }
      }
      if (headKey == null) {
        int nextKey = 1;
        while (heads.contains(String.valueOf(nextKey))) nextKey++;
        headKey = String.valueOf(nextKey);
      }

      ConfigurationSection head = heads.getConfigurationSection(headKey);
      if (head == null) {
        head = heads.createSection(headKey);
      } else if (!playerImageFound) {
        x = head.getDouble("x", x);
        y = head.getDouble("y", y);
        scale = head.getDouble("scale", scale);
      }
      head.set("name", HEAD_ID);
      head.set("follow", SKIN_PLACEHOLDER);
      head.set("cancel-if-follower-not-exists", false);
      head.set("x", x);
      head.set("y", y);
      head.set("scale", scale);

      File headsFolder = new File(betterHud.getDataFolder(), "heads");
      if (!headsFolder.exists() && !headsFolder.mkdirs()) {
        RPGCraft.getPlugin().getLogger().severe("Could not create BetterHud's heads folder.");
        return false;
      }
      File headDefinitionFile = new File(headsFolder, HEAD_ID + ".yml");
      if (!headDefinitionFile.exists()) {
        YamlConfiguration headDefinition = new YamlConfiguration();
        headDefinition.set("pixel", 1);
        headDefinition.save(headDefinitionFile);
      }

      layoutConfig.save(layoutFile);

      YamlConfiguration dataConfig = yamlManager.getInstance().getFileConfig("data");
      dataConfig.set(SKIN_DATA_PATH, skinName);
      if (!yamlManager.getInstance().saveConfig("data")) {
        RPGCraft.getPlugin().getLogger().severe("Could not persist the selected BetterHud NPC skin.");
        return false;
      }

      selectedSkinName = skinName;
      ReloadState reloadState = BetterHudAPI.inst().reload(ReloadFlagType.FORCE_GENERATE_RESOURCE_PACK);
      if (reloadState instanceof ReloadState.Failure failure) {
        RPGCraft.getPlugin().getLogger().severe("BetterHud could not reload the NPC head layout: " + failure.throwable().getMessage());
        return false;
      }
      return true;
    } catch (IOException | InvalidConfigurationException | RuntimeException e) {
      RPGCraft.getPlugin().getLogger().severe("Could not add the NPC head to BetterHud: " + e.getMessage());
      return false;
    }
  }
}