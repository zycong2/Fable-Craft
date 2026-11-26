package io.RPGCraft.FableCraft.core.Integrations;

import io.RPGCraft.FableCraft.RPGCraft;
import io.RPGCraft.FableCraft.Utils.Utils;
import kr.toxicity.hud.api.BetterHudAPI;
import kr.toxicity.hud.api.bukkit.update.BukkitEventUpdateEvent;
import kr.toxicity.hud.api.player.HudPlayer;
import kr.toxicity.hud.api.placeholder.HudPlaceholder;
import kr.toxicity.hud.api.plugin.ReloadFlagType;
import kr.toxicity.hud.api.plugin.ReloadState;
import kr.toxicity.hud.api.update.PopupUpdateEvent;
import kr.toxicity.hud.api.update.UpdateEvent;
import kr.toxicity.hud.manager.PlayerHeadManager;
import kr.toxicity.hud.player.head.PlayerSkinProvider;
import net.citizensnpcs.api.CitizensAPI;
import net.citizensnpcs.api.event.NPCSpawnEvent;
import net.citizensnpcs.api.npc.NPC;
import net.citizensnpcs.npc.skin.Skin;
import net.citizensnpcs.trait.SkinTrait;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.plugin.Plugin;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import javax.imageio.ImageIO;

public final class BetterHudIntegration {
  private static final String SKIN_PLACEHOLDER = "rpgcraft_npc_skin";
  private static final String NPC_HEAD_VISIBLE_PLACEHOLDER = "rpgcraft_npc_head_visible";
  private static final String NPC_HEAD_CONDITION = "rpgcraft_npc_head_visibility";
  private static final String HEAD_ID = "rpgcraft_npc_head";
  private static final String ZOMBIE_HEAD_FILE = "rpgcraft/entity/head/zombie_head.png";
  private static final ConcurrentMap<String, String> skinTextures = new ConcurrentHashMap<>();
  private static final ConcurrentMap<UUID, String> npcSkinLookupKeys = new ConcurrentHashMap<>();
  private static final ConcurrentMap<UUID, String> entitySkinLookupKeys = new ConcurrentHashMap<>();
  private static boolean initialized;
  private static boolean skinProviderRegistered;
  private static boolean npcSpawnListenerRegistered;

  private BetterHudIntegration() {}

  public static void initialize() {
    if (!RPGCraft.IsBetterHud) return;

    try {
      registerSkinProvider();
      BetterHudAPI.inst().getPlaceholderManager().getStringContainer().addPlaceholder(
        SKIN_PLACEHOLDER,
        HudPlaceholder.of((args, reason) -> player -> {
          String lookupKey = getNpcSkinLookupKey(reason);
          return lookupKey == null ? "" : lookupKey;
        })
      );
      BetterHudAPI.inst().getPlaceholderManager().getBooleanContainer().addPlaceholder(
        NPC_HEAD_VISIBLE_PLACEHOLDER,
        HudPlaceholder.of((args, reason) -> player -> getNpcSkinLookupKey(reason) != null)
      );
      initialized = true;
      if (RPGCraft.IsCitizen) {
        registerNpcSpawnListener();
        Bukkit.getScheduler().runTask(RPGCraft.getPlugin(), BetterHudIntegration::preloadNpcHeads);
      }
      Plugin betterHud = Bukkit.getPluginManager().getPlugin("BetterHud");
      if (betterHud != null && betterHud.isEnabled()) {
        if (verifyCustomMobHeads(betterHud)) {
          ReloadState reloadState = BetterHudAPI.inst().reload(ReloadFlagType.FORCE_GENERATE_RESOURCE_PACK);
          if (reloadState instanceof ReloadState.Failure failure) {
            RPGCraft.getPlugin().getLogger().warning("BetterHud could not reload repaired mob head mappings: " + failure.throwable().getMessage());
          }
        }
      }
      RPGCraft.getPlugin().getLogger().info("BetterHud per-NPC head integration enabled.");
    } catch (RuntimeException e) {
      RPGCraft.getPlugin().getLogger().severe("Could not initialize the BetterHud NPC head integration: " + e.getMessage());
    }
  }

  private static void registerSkinProvider() {
    if (skinProviderRegistered) return;

    PlayerHeadManager.INSTANCE.addSkinProvider(new PlayerSkinProvider() {
      @Override
      public String provide(HudPlayer player) {
        return null;
      }

      @Override
      public String provide(String playerName) {
        return playerName == null ? null : skinTextures.get(playerName);
      }
    });
    skinProviderRegistered = true;
  }

  private static String getNpcSkinLookupKey(UpdateEvent updateEvent) {
    Entity target = getDamageTarget(updateEvent);
    if (!RPGCraft.IsCitizen || target == null || target.getType() != EntityType.PLAYER) return null;

    NPC npc = Utils.isCitizensNPC(target) ? CitizensAPI.getNPCRegistry().getNPC(target) : null;
    String lookupKey = getNpcSkinLookupKey(npc);
    return lookupKey == null ? entitySkinLookupKeys.get(target.getUniqueId()) : lookupKey;
  }

  private static String getNpcSkinLookupKey(NPC npc) {
    if (npc == null) return null;

    UUID npcId = npc.getUniqueId();
    String previousLookupKey = npcSkinLookupKeys.get(npcId);
    SkinTrait skinTrait = npc.getTraitNullable(SkinTrait.class);
    if (skinTrait == null) return cacheSpawnedEntitySkinLookupKey(npc, previousLookupKey);
    String skinName = skinTrait.getSkinName();
    String cachedSkinName = npc.data().get(Skin.CACHED_SKIN_UUID_NAME_METADATA);
    if (skinName == null || skinName.isBlank() || cachedSkinName == null || !cachedSkinName.equalsIgnoreCase(skinName)) {
      return cacheSpawnedEntitySkinLookupKey(npc, previousLookupKey);
    }

    String skinTexture = skinTrait.getTexture();
    if (skinTexture == null || !isValidSkinTexture(skinTexture)) return cacheSpawnedEntitySkinLookupKey(npc, previousLookupKey);

    String skinVersion = UUID.nameUUIDFromBytes(skinTexture.getBytes(StandardCharsets.UTF_8)).toString();
    String lookupKey = SKIN_PLACEHOLDER + ":" + npcId + ":" + skinVersion;
    previousLookupKey = npcSkinLookupKeys.put(npcId, lookupKey);
    skinTextures.put(lookupKey, skinTexture);
    if (previousLookupKey != null && !previousLookupKey.equals(lookupKey)) {
      skinTextures.remove(previousLookupKey);
    }
    return cacheSpawnedEntitySkinLookupKey(npc, lookupKey);
  }

  private static String cacheSpawnedEntitySkinLookupKey(NPC npc, String lookupKey) {
    if (lookupKey != null && npc.isSpawned()) {
      Entity entity = npc.getEntity();
      if (entity != null) {
        entitySkinLookupKeys.put(entity.getUniqueId(), lookupKey);
      }
    }
    return lookupKey;
  }

  private static void registerNpcSpawnListener() {
    if (npcSpawnListenerRegistered) return;

    Bukkit.getPluginManager().registerEvents(new Listener() {
      @EventHandler
      public void onNpcSpawn(NPCSpawnEvent event) {
        NPC npc = event.getNPC();
        Bukkit.getScheduler().runTaskLater(RPGCraft.getPlugin(), () -> preloadNpcHead(npc, 50), 1L);
      }
    }, RPGCraft.getPlugin());
    npcSpawnListenerRegistered = true;
  }

  private static void preloadNpcHeads() {
    for (NPC npc : CitizensAPI.getNPCRegistry()) {
      preloadNpcHead(npc, 50);
    }
  }

  private static void preloadNpcHead(NPC npc, int attemptsRemaining) {
    String lookupKey = getNpcSkinLookupKey(npc);
    if (lookupKey != null) {
      PlayerHeadManager.INSTANCE.provideHead(lookupKey);
      return;
    }

    SkinTrait skinTrait = npc == null ? null : npc.getTraitNullable(SkinTrait.class);
    if (attemptsRemaining <= 0 || npc == null || !npc.isSpawned() || skinTrait == null) return;
    String skinName = skinTrait.getSkinName();
    if (skinName == null || skinName.isBlank()) return;

    Bukkit.getScheduler().runTaskLater(RPGCraft.getPlugin(), () -> preloadNpcHead(npc, attemptsRemaining - 1), 2L);
  }

  private static Entity getDamageTarget(UpdateEvent updateEvent) {
    while (updateEvent instanceof PopupUpdateEvent popupUpdateEvent) {
      updateEvent = popupUpdateEvent.source();
    }
    if (!(updateEvent instanceof BukkitEventUpdateEvent bukkitEvent)
      || !(bukkitEvent.event() instanceof EntityDamageByEntityEvent damageEvent)) {
      return null;
    }
    return damageEvent.getEntity();
  }

  private static boolean verifyCustomMobHeads(Plugin betterHud) {
    File headConfigFile = new File(new File(betterHud.getDataFolder(), "images"), "entity-head-image.yml");
    if (!headConfigFile.isFile()) {
      RPGCraft.getPlugin().getLogger().warning("Could not verify custom mob heads: BetterHud's images/entity-head-image.yml was not found.");
      return false;
    }

    try {
      YamlConfiguration headConfig = new YamlConfiguration();
      headConfig.options().parseComments(true);
      headConfig.load(headConfigFile);

      ConfigurationSection playerImage = headConfig.getConfigurationSection("player");
      if (playerImage == null) {
        RPGCraft.getPlugin().getLogger().warning("Could not repair BetterHud mob heads: entity-head-image.yml has no player image entry.");
        return false;
      }

      boolean changed = ensureZombieHeadImage(betterHud, headConfig);
      ConfigurationSection playerSettings = playerImage.getConfigurationSection("setting");
      if (playerSettings == null) {
        playerSettings = playerImage.createSection("setting");
        changed = true;
      }
      if (!"entity_type".equalsIgnoreCase(playerSettings.getString("follow", ""))) {
        playerSettings.set("follow", "entity_type");
        changed = true;
      }

      Set<String> followedHeads = new HashSet<>();
      if (playerSettings != null) {
        for (String head : playerSettings.getStringList("children")) {
          followedHeads.add(normalizeHeadId(head));
        }
      }

      Set<String> imageHeads = new HashSet<>();
      Set<String> imageHeadIds = new LinkedHashSet<>();
      for (String head : headConfig.getKeys(false)) {
        ConfigurationSection image = headConfig.getConfigurationSection(head);
        if (image != null && !head.equalsIgnoreCase("player") && !image.getString("file", "").isBlank()) {
          imageHeads.add(normalizeHeadId(head));
          imageHeadIds.add(head);
        }
      }

      List<String> children = new ArrayList<>(playerSettings.getStringList("children"));
      for (String head : imageHeadIds) {
        if (followedHeads.add(normalizeHeadId(head))) {
          children.add(head);
          changed = true;
        }
      }
      if (changed) {
        playerSettings.set("children", children);
        try {
          headConfig.save(headConfigFile);
          RPGCraft.getPlugin().getLogger().info("Repaired BetterHud entity-type head mappings from the configured head image catalog.");
        } catch (IOException e) {
          RPGCraft.getPlugin().getLogger().warning("Could not save repaired BetterHud mob head mappings: " + e.getMessage());
          return false;
        }
      }

      Set<String> missingHeads = new LinkedHashSet<>();
      int mobCount = 0;
      List<YamlConfiguration> mobConfigs = RPGCraft.DBFileConfiguration.get("mobDB");
      if (mobConfigs == null) mobConfigs = List.of();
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
          if (!imageHeads.contains(normalizedHeadId) || !followedHeads.contains(normalizedHeadId)) {
            missingHeads.add(mobId + " (" + typeName + ")");
          }
        }
      }

      if (missingHeads.isEmpty()) {
        RPGCraft.getPlugin().getLogger().info("Verified BetterHud entity-head mappings for " + mobCount + " custom mob definitions.");
      } else {
        RPGCraft.getPlugin().getLogger().warning("BetterHud is missing entity-head mappings for custom mobs: " + String.join(", ", missingHeads)
          + ". Add matching head image definitions to images/entity-head-image.yml; BetterHud has no built-in head art for these entity types.");
      }
      return changed;
    } catch (IOException | InvalidConfigurationException e) {
      RPGCraft.getPlugin().getLogger().warning("Could not verify BetterHud custom mob heads: " + e.getMessage());
      return false;
    }
  }

  private static boolean ensureZombieHeadImage(Plugin betterHud, YamlConfiguration headConfig) throws IOException {
    ConfigurationSection zombieImage = headConfig.getConfigurationSection("zombie");
    if (zombieImage == null) return false;

    File assetsFolder = new File(betterHud.getDataFolder(), "assets");
    String configuredFile = zombieImage.getString("file", "").trim();
    if (configuredFile.isEmpty()) return false;

    File targetFile = resolveAssetFile(assetsFolder, ZOMBIE_HEAD_FILE);
    if (targetFile == null) return false;

    boolean changed = false;
    if (ZOMBIE_HEAD_FILE.equals(configuredFile)) {
      BufferedImage existingHead = null;
      if (targetFile.isFile()) {
        existingHead = ImageIO.read(targetFile);
      }
      if (existingHead == null || existingHead.getWidth() != 8 || existingHead.getHeight() != 8) {
        File originalFile = resolveAssetFile(assetsFolder, "entity/head/zombie.png");
        BufferedImage original = originalFile == null || !originalFile.isFile() ? null : ImageIO.read(originalFile);
        if (!isZombieSkin(original)) {
          RPGCraft.getPlugin().getLogger().warning("Could not create BetterHud's zombie head image: the original 64x64 zombie skin was not found or is invalid.");
          return false;
        }
        writeZombieHead(targetFile, cropZombieHead(original));
        changed = true;
      }
    } else {
      File originalFile = resolveAssetFile(assetsFolder, configuredFile);
      BufferedImage original = originalFile == null || !originalFile.isFile() ? null : ImageIO.read(originalFile);
      if (original == null) {
        RPGCraft.getPlugin().getLogger().warning("Could not create BetterHud's zombie head image: the configured zombie image was not found or is invalid.");
        return false;
      }
      if (original.getWidth() != 8 || original.getHeight() != 8) {
        if (!isZombieSkin(original)) {
          RPGCraft.getPlugin().getLogger().warning("Could not create BetterHud's zombie head image: the configured zombie image is neither an 8x8 head nor a valid Minecraft skin.");
          return false;
        }
        writeZombieHead(targetFile, cropZombieHead(original));
        zombieImage.set("file", ZOMBIE_HEAD_FILE);
        changed = true;
      }
    }

    ConfigurationSection settings = zombieImage.getConfigurationSection("setting");
    if (settings == null) {
      settings = zombieImage.createSection("setting");
      changed = true;
    }
    if (settings.getDouble("scale", 1.0) != 1.0) {
      settings.set("scale", 1.0);
      changed = true;
    }
    return changed;
  }

  private static File resolveAssetFile(File assetsFolder, String relativePath) {
    Path root = assetsFolder.toPath().toAbsolutePath().normalize();
    Path asset = root.resolve(relativePath).normalize();
    return asset.startsWith(root) ? asset.toFile() : null;
  }

  private static boolean isZombieSkin(BufferedImage image) {
    return image != null
      && image.getWidth() >= 64
      && image.getHeight() >= 64
      && image.getWidth() % 64 == 0
      && image.getHeight() % 64 == 0
      && image.getWidth() / 64 == image.getHeight() / 64;
  }

  private static BufferedImage cropZombieHead(BufferedImage skin) {
    int scale = skin.getWidth() / 64;
    BufferedImage head = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
    for (int y = 0; y < 8; y++) {
      for (int x = 0; x < 8; x++) {
        int sourceX = (8 + x) * scale + scale / 2;
        int sourceY = (8 + y) * scale + scale / 2;
        head.setRGB(x, y, skin.getRGB(sourceX, sourceY));
      }
    }
    return head;
  }

  private static void writeZombieHead(File targetFile, BufferedImage head) throws IOException {
    File parent = targetFile.getParentFile();
    if (!parent.exists() && !parent.mkdirs()) {
      throw new IOException("Could not create BetterHud's zombie head asset directory.");
    }
    if (!ImageIO.write(head, "png", targetFile)) {
      throw new IOException("No PNG writer is available for BetterHud's zombie head image.");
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

  public static boolean configureNpcHeads() {
    if (!initialized) return false;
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
      double scale = 1;
      boolean playerImageFound = false;
      ConfigurationSection images = entityHealthImage.getConfigurationSection("images");
      if (images != null) {
        for (String key : images.getKeys(false)) {
          ConfigurationSection image = images.getConfigurationSection(key);
          if (image != null && "player".equalsIgnoreCase(image.getString("name", ""))) {
            setNpcHeadVisibilityCondition(image, false);
            if (!playerImageFound) {
              playerImageFound = true;
              x = image.getDouble("x", x);
              y = image.getDouble("y", y);
              scale = image.getDouble("scale", scale);
            }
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
        if (head != null) {
          if (headKey == null) {
            headKey = key;
            if (!playerImageFound) {
              x = head.getDouble("x", x);
              y = head.getDouble("y", y);
              scale = head.getDouble("scale", scale);
            }
          }
        }
      }

      if (!playerImageFound) {
        if (images == null) {
          images = entityHealthImage.createSection("images");
        }
        int imageKey = 1;
        while (images.contains(String.valueOf(imageKey))) imageKey++;
        ConfigurationSection playerImage = images.createSection(String.valueOf(imageKey));
        playerImage.set("name", "player");
        playerImage.set("x", x);
        playerImage.set("y", y);
        setNpcHeadVisibilityCondition(playerImage, false);
      }

      for (String key : heads.getKeys(false)) {
        heads.set(key, null);
      }
      if (headKey == null) {
        headKey = "1";
      }
      ConfigurationSection head = heads.createSection(headKey);
      head.set("name", HEAD_ID);
      head.set("follow", SKIN_PLACEHOLDER);
      head.set("cancel-if-follower-not-exists", false);
      head.set("x", x);
      head.set("y", y);
      head.set("scale", scale);
      setNpcHeadVisibilityCondition(head, true);

      File headsFolder = new File(betterHud.getDataFolder(), "heads");
      if (!headsFolder.exists() && !headsFolder.mkdirs()) {
        RPGCraft.getPlugin().getLogger().severe("Could not create BetterHud's heads folder.");
        return false;
      }
      File headDefinitionFile = new File(headsFolder, HEAD_ID + ".yml");
      YamlConfiguration headDefinition = new YamlConfiguration();
      headDefinition.options().parseComments(true);
      if (headDefinitionFile.isFile()) {
        headDefinition.load(headDefinitionFile);
      }
      ConfigurationSection headDefinitionSection = headDefinition.getConfigurationSection(HEAD_ID);
      if (headDefinitionSection == null) {
        headDefinition = new YamlConfiguration();
        headDefinitionSection = headDefinition.createSection(HEAD_ID);
      }
      if (headDefinitionSection.getInt("pixel", -1) != 2) {
        headDefinitionSection.set("pixel", 2);
      }
      headDefinition.save(headDefinitionFile);

      layoutConfig.save(layoutFile);

      ReloadState reloadState = BetterHudAPI.inst().reload(ReloadFlagType.FORCE_GENERATE_RESOURCE_PACK);
      if (reloadState instanceof ReloadState.Failure failure) {
        RPGCraft.getPlugin().getLogger().severe("BetterHud could not reload the per-NPC head layout: " + failure.throwable().getMessage());
        return false;
      }
      return true;
    } catch (IOException | InvalidConfigurationException | RuntimeException e) {
      RPGCraft.getPlugin().getLogger().severe("Could not configure NPC heads in BetterHud: " + e.getMessage());
      return false;
    }
  }

  private static boolean isValidSkinTexture(String skinTexture) {
    try {
      String textureJson = new String(Base64.getDecoder().decode(skinTexture), StandardCharsets.UTF_8);
      return textureJson.contains("\"textures\"") && textureJson.contains("\"SKIN\"") && textureJson.contains("\"url\"");
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  private static void setNpcHeadVisibilityCondition(ConfigurationSection section, boolean visibleForNpc) {
    String conditionPath = "conditions." + NPC_HEAD_CONDITION;
    section.set(conditionPath + ".first", NPC_HEAD_VISIBLE_PLACEHOLDER);
    section.set(conditionPath + ".second", "true");
    section.set(conditionPath + ".operation", visibleForNpc ? "==" : "!=");
  }
}
