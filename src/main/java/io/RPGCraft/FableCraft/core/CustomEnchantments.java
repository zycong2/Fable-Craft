package io.RPGCraft.FableCraft.core;

import io.RPGCraft.FableCraft.RPGCraft;
import io.RPGCraft.FableCraft.Utils.BukkitRegistryLookup;
import io.RPGCraft.FableCraft.Utils.GUI.GUI;
import io.RPGCraft.FableCraft.Utils.GUI.GUIItem;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

import static io.RPGCraft.FableCraft.core.Helpers.PDCHelper.getPlayerPDC;

/**
 * Custom enchantment system: defines unique enchantments beyond vanilla Minecraft.
 * Enchantments are stored in the "enchantments" database folder (YAML).
 *
 * YAML layout (enchantments/Default.yml):
 * <pre>
 * FireAspect:
 *   name: "&c&lFire Aspect"
 *   description: "&7Sets enemies on fire on hit"
 *   maxLevel: 2
 *   icon: "BLAZE_POWDER"
 *   type: "treasure"    # treasure or normal
 *   compatibleItems: ["DIAMOND_SWORD", "NETHERITE_SWORD"]
 *   conflicts: ["Smite"]
 *   levels:
 *     1:
 *       damage: 3        # extra fire damage
 *       duration: 100     # fire duration in ticks
 *     2:
 *       damage: 6
 *       duration: 200
 * </pre>
 */
public class CustomEnchantments implements Listener {

  private static final String HASTE_MODIFIER = "custom_enchantment_haste";
  private static final String PROJECTILE_ENCHANTS_METADATA = "custom_enchantment_projectile_enchants";
  private static final Set<UUID> REFLECTED_DAMAGERS = new HashSet<>();

  // Cache of loaded enchantment definitions
  private static final Map<String, EnchantmentDef> ENCHANTMENTS = new HashMap<>();

  // ------------------------------------------------------------------
  // Enchantment definition
  // ------------------------------------------------------------------

  public static class EnchantmentDef {
    public final String id;
    public final String name;
    public final String description;
    public final int maxLevel;
    public final Material icon;
    public final boolean isTreasure;
    public final List<String> compatibleItems;
    public final List<String> conflicts;
    public final Map<Integer, Map<String, Object>> levels;

    public EnchantmentDef(String id, String name, String description, int maxLevel,
                          Material icon, boolean isTreasure, List<String> compatibleItems,
                          List<String> conflicts, Map<Integer, Map<String, Object>> levels) {
      this.id = id;
      this.name = name;
      this.description = description;
      this.maxLevel = maxLevel;
      this.icon = icon;
      this.isTreasure = isTreasure;
      this.compatibleItems = compatibleItems;
      this.conflicts = conflicts;
      this.levels = levels;
    }
  }

  record PotionEffectSettings(String effectType, int durationTicks, int amplifier, double chance) { }

  // ------------------------------------------------------------------
  // Loading
  // ------------------------------------------------------------------

  public static void loadEnchantments() {
    ENCHANTMENTS.clear();

    List<org.bukkit.configuration.file.YamlConfiguration> files =
      RPGCraft.DBFileConfiguration.get("enchantments");

    if (files == null || files.isEmpty()) {
      Bukkit.getLogger().info("[CustomEnchantments] No enchantments database loaded.");
      return;
    }

    for (org.bukkit.configuration.file.YamlConfiguration file : files) {
      if (file == null) continue;
      for (String id : file.getKeys(false)) {
        String path = id + ".";

        String name = file.getString(path + "name", "&f" + id);
        String description = file.getString(path + "description", "&7Custom enchantment");
        int maxLevel = Math.max(1, Math.min(100, file.getInt(path + "maxLevel", 1)));
        String iconName = file.getString(path + "icon", "ENCHANTED_BOOK");
        Material icon = Material.matchMaterial(iconName);
        if (icon == null) icon = Material.ENCHANTED_BOOK;

        boolean isTreasure = file.getString(path + "type", "normal").equalsIgnoreCase("treasure");

        List<String> compatibleItems = file.getStringList(path + "compatibleItems");
        List<String> conflicts = file.getStringList(path + "conflicts");

        Map<Integer, Map<String, Object>> levels = new HashMap<>();
        for (int i = 1; i <= maxLevel; i++) {
          String levelPath = path + "levels." + i + ".";
          Map<String, Object> levelData = new HashMap<>();
          org.bukkit.configuration.ConfigurationSection levelSection =
            file.getConfigurationSection(path + "levels." + i);
          if (levelSection == null) {
            levels.put(i, levelData);
            continue;
          }
          for (String key : levelSection.getKeys(false)) {
            levelData.put(key, file.get(levelPath + key));
          }
          levels.put(i, levelData);
        }

        ENCHANTMENTS.put(id.toLowerCase(Locale.ROOT), new EnchantmentDef(
          id, name, description, maxLevel, icon, isTreasure,
          compatibleItems, conflicts, levels
        ));
      }
    }

    Bukkit.getLogger().info("[CustomEnchantments] Loaded " + ENCHANTMENTS.size() + " custom enchantments.");
  }

  public static EnchantmentDef getEnchantment(String id) {
    return id == null ? null : ENCHANTMENTS.get(id.toLowerCase(Locale.ROOT));
  }

  public static boolean isValidCustomEnchantLevel(EnchantmentDef enchantment, int level) {
    return enchantment != null && level > 0 && level <= enchantment.maxLevel;
  }

  public static Collection<EnchantmentDef> getAllEnchantments() {
    return Collections.unmodifiableCollection(ENCHANTMENTS.values());
  }

  static double effectValue(EnchantmentDef enchantment, int level, String field) {
    if (enchantment == null || field == null) return 0;
    Map<String, Object> values = enchantment.levels.get(level);
    if (values == null) return 0;

    Object raw = levelValue(values, field);
    if (raw == null) return 0;

    double value;
    try {
      value = raw instanceof Number number ? number.doubleValue() : Double.parseDouble(raw.toString());
    } catch (NumberFormatException ignored) {
      return 0;
    }
    if (!Double.isFinite(value)) return 0;

    return switch (field.toLowerCase(Locale.ROOT)) {
      case "healpercent", "chance", "reflectedpercent", "threshold" -> clamp(value, 0, 1);
      case "speedbonus" -> clamp(value, 0, 10);
      case "bonusdamage" -> clamp(value, 0, 1024);
      default -> 0;
    };
  }

  static PotionEffectSettings potionEffectSettings(EnchantmentDef enchantment, int level) {
    if (enchantment == null) return null;
    Map<String, Object> values = enchantment.levels.get(level);
    if (values == null) return null;

    Object typeValue = levelValue(values, "potionEffect");
    if (typeValue == null || typeValue.toString().isBlank()) return null;

    Integer duration = integerValue(levelValue(values, "potionDuration"), 100);
    Integer amplifier = integerValue(levelValue(values, "potionAmplifier"), 0);
    Double chance = numberValue(levelValue(values, "potionChance"), 1.0);
    if (duration == null || duration < 1 || duration > 72000
      || amplifier == null || amplifier < 0 || amplifier > 255
      || chance == null || chance < 0 || chance > 1) return null;

    return new PotionEffectSettings(typeValue.toString().trim(), duration, amplifier, chance);
  }

  public static PotionEffectType getPotionEffectType(String effectType) {
    if (effectType == null || effectType.isBlank()) return null;
    String normalized = effectType.trim().toLowerCase(Locale.ROOT);
    try {
      NamespacedKey key = normalized.contains(":")
        ? NamespacedKey.fromString(normalized)
        : NamespacedKey.minecraft(normalized);
      return key == null ? null : Registry.MOB_EFFECT.get(key);
    } catch (IllegalArgumentException ignored) {
      return null;
    }
  }

  private static Object levelValue(Map<String, Object> values, String field) {
    Object value = values.get(field);
    if (value != null) return value;
    return values.entrySet().stream()
      .filter(entry -> entry.getKey().equalsIgnoreCase(field))
      .map(Map.Entry::getValue)
      .findFirst()
      .orElse(null);
  }

  private static Integer integerValue(Object raw, int defaultValue) {
    if (raw == null) return defaultValue;
    Double value = numberValue(raw, Double.NaN);
    if (value == null || !Double.isFinite(value) || value != Math.rint(value)
      || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) return null;
    return value.intValue();
  }

  private static Double numberValue(Object raw, double defaultValue) {
    if (raw == null) return defaultValue;
    try {
      double value = raw instanceof Number number ? number.doubleValue() : Double.parseDouble(raw.toString());
      return Double.isFinite(value) ? value : null;
    } catch (NumberFormatException ignored) {
      return null;
    }
  }

  static double lifeStealAmount(double maxHealth, double healPercent) {
    if (!Double.isFinite(maxHealth) || !Double.isFinite(healPercent)) return 0;
    return Math.max(0, maxHealth) * clamp(healPercent, 0, 1);
  }

  static double soulFireBonus(double targetHealth, double maxHealth, double threshold, double bonusDamage) {
    if (!Double.isFinite(targetHealth) || !Double.isFinite(maxHealth) || maxHealth <= 0) return 0;
    return targetHealth / maxHealth <= clamp(threshold, 0, 1)
      ? clamp(bonusDamage, 0, 1024)
      : 0;
  }

  static double reflectedDamage(double incomingDamage, double reflectedPercent) {
    if (!Double.isFinite(incomingDamage) || !Double.isFinite(reflectedPercent)) return 0;
    return Math.max(0, incomingDamage) * clamp(reflectedPercent, 0, 1);
  }

  private static double clamp(double value, double min, double max) {
    return Math.max(min, Math.min(max, value));
  }

  @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
  void onWeaponAttack(EntityDamageByEntityEvent event) {
    if (REFLECTED_DAMAGERS.contains(event.getDamager().getUniqueId())) return;
    Player attacker = attackingPlayer(event.getDamager());
    if (attacker == null || event.getDamage() <= 0 || event.getFinalDamage() <= 0
      || !(event.getEntity() instanceof LivingEntity target)) return;
    Map<String, Integer> weaponEnchants = weaponEnchants(event.getDamager(), attacker);
    double healPercent = 0;
    List<PotionEffect> potionEffects = new ArrayList<>();

    for (Map.Entry<String, Integer> entry : weaponEnchants.entrySet()) {
      EnchantmentDef definition = getEnchantment(entry.getKey());
      if (definition == null) continue;
      int level = entry.getValue();

      healPercent += effectValue(definition, level, "healPercent");
      PotionEffectSettings potionSettings = potionEffectSettings(definition, level);
      if (potionSettings != null && ThreadLocalRandom.current().nextDouble() < potionSettings.chance()) {
        PotionEffectType effectType = getPotionEffectType(potionSettings.effectType());
        if (effectType != null) {
          potionEffects.add(new PotionEffect(effectType, potionSettings.durationTicks(),
            potionSettings.amplifier(), false, true, true));
        }
      }

      double threshold = effectValue(definition, level, "threshold");
      double bonusDamage = effectValue(definition, level, "bonusDamage");
      if (threshold > 0 && bonusDamage > 0) {
        Attribute attribute = BukkitRegistryLookup.attribute("MAX_HEALTH");
        AttributeInstance maxHealth = attribute != null ? target.getAttribute(attribute) : null;
        double maximum = maxHealth != null ? maxHealth.getValue() : 20;
        double extra = soulFireBonus(target.getHealth(), maximum, threshold, bonusDamage);
        if (extra > 0) event.setDamage(event.getDamage() + extra);
      }
    }

    double healAmount = lifeStealAmount(maxHealth(attacker), healPercent);
    if (healAmount > 0) {
      Bukkit.getScheduler().runTask(RPGCraft.getPlugin(), () -> {
        if (attacker.isOnline() && !event.isCancelled()) healPlayer(attacker, healAmount);
      });
    }

    if (!potionEffects.isEmpty()) {
      List<PotionEffect> effectsToApply = List.copyOf(potionEffects);
      Bukkit.getScheduler().runTask(RPGCraft.getPlugin(), () -> {
        if (event.isCancelled() || target.isDead() || !target.isValid()) return;
        effectsToApply.forEach(target::addPotionEffect);
      });
    }
  }

  @EventHandler
  void onBowShoot(EntityShootBowEvent event) {
    if (!(event.getProjectile() instanceof Projectile projectile)) return;
    Map<String, Integer> enchants = getAllCustomEnchants(event.getBow());
    projectile.setMetadata(PROJECTILE_ENCHANTS_METADATA,
      new FixedMetadataValue(RPGCraft.getPlugin(), Map.copyOf(enchants)));
  }

  private static Map<String, Integer> weaponEnchants(Entity damager, Player attacker) {
    if (damager instanceof Projectile projectile) {
      for (MetadataValue metadata : projectile.getMetadata(PROJECTILE_ENCHANTS_METADATA)) {
        if (metadata.getOwningPlugin() != RPGCraft.getPlugin()) continue;
        if (!(metadata.value() instanceof Map<?, ?> stored)) return Map.of();

        Map<String, Integer> enchants = new HashMap<>();
        stored.forEach((id, level) -> {
          if (id instanceof String enchantmentId && level instanceof Integer enchantmentLevel && enchantmentLevel > 0) {
            enchants.put(enchantmentId, enchantmentLevel);
          }
        });
        return enchants;
      }
    }
    return getAllCustomEnchants(attacker.getInventory().getItemInMainHand());
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  void onArmorHit(EntityDamageByEntityEvent event) {
    if (!(event.getEntity() instanceof LivingEntity defender)) return;
    LivingEntity attacker = attackingLivingEntity(event.getDamager());
    if (attacker == null || attacker == defender || attacker.isDead()
      || REFLECTED_DAMAGERS.contains(event.getDamager().getUniqueId())) return;

    double incomingDamage = event.getFinalDamage();
    if (incomingDamage <= 0) return;

    for (ItemStack armor : defender.getEquipment().getArmorContents()) {
      if (armor == null || armor.getType().isAir()) continue;
      for (Map.Entry<String, Integer> entry : getAllCustomEnchants(armor).entrySet()) {
        EnchantmentDef definition = getEnchantment(entry.getKey());
        if (definition == null) continue;
        double chance = effectValue(definition, entry.getValue(), "chance");
        double percent = effectValue(definition, entry.getValue(), "reflectedPercent");
        if (chance <= 0 || percent <= 0 || ThreadLocalRandom.current().nextDouble() >= chance) continue;

        double reflected = reflectedDamage(incomingDamage, percent);
        if (reflected <= 0 || attacker.isDead()) continue;
        UUID reflectedDamager = defender.getUniqueId();
        REFLECTED_DAMAGERS.add(reflectedDamager);
        try {
          attacker.damage(reflected, defender);
        } finally {
          REFLECTED_DAMAGERS.remove(reflectedDamager);
        }
      }
    }
  }

  private static Player attackingPlayer(Entity damager) {
    if (damager instanceof Player player) return player;
    if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player player) return player;
    return null;
  }

  private static LivingEntity attackingLivingEntity(Entity damager) {
    if (damager instanceof LivingEntity living) return living;
    if (damager instanceof Projectile projectile && projectile.getShooter() instanceof LivingEntity living) return living;
    return null;
  }

  private static double maxHealth(Player player) {
    try {
      String configured = getPlayerPDC("Health", player);
      double value = Double.parseDouble(configured);
      if (Double.isFinite(value) && value > 0) return value;
    } catch (NumberFormatException | NullPointerException ignored) { }

    Attribute attribute = BukkitRegistryLookup.attribute("MAX_HEALTH");
    AttributeInstance maxHealth = attribute != null ? player.getAttribute(attribute) : null;
    return maxHealth != null ? maxHealth.getValue() : 20;
  }

  private static void healPlayer(Player player, double amount) {
    if (amount <= 0 || player.isDead()) return;
    List<MetadataValue> healthValues = player.getMetadata("currentHealth");
    if (!healthValues.isEmpty()) {
      double maximum = maxHealth(player);
      double current = healthValues.getFirst().asDouble();
      double updated = Math.min(maximum, Math.max(0, current) + amount);
      player.setMetadata("currentHealth", new FixedMetadataValue(RPGCraft.getPlugin(), updated));
      player.setHealth(Math.max(0, Math.min(20, 20.0 / maximum * updated)));
      return;
    }

    Attribute attribute = BukkitRegistryLookup.attribute("MAX_HEALTH");
    AttributeInstance maxHealth = attribute != null ? player.getAttribute(attribute) : null;
    double maximum = maxHealth != null ? maxHealth.getValue() : 20;
    player.setHealth(Math.min(maximum, player.getHealth() + amount));
  }

  @EventHandler
  void onHeldItemChange(PlayerItemHeldEvent event) {
    refreshAttackSpeedNextTick(event.getPlayer());
  }

  @EventHandler
  void onHandSwap(PlayerSwapHandItemsEvent event) {
    refreshAttackSpeedNextTick(event.getPlayer());
  }

  @EventHandler
  void onInventoryClick(InventoryClickEvent event) {
    if (event.getWhoClicked() instanceof Player player) refreshAttackSpeedNextTick(player);
  }

  @EventHandler
  void onInventoryDrag(InventoryDragEvent event) {
    if (event.getWhoClicked() instanceof Player player) refreshAttackSpeedNextTick(player);
  }

  @EventHandler
  void onJoin(PlayerJoinEvent event) {
    refreshAttackSpeedNextTick(event.getPlayer());
  }

  @EventHandler
  void onQuit(PlayerQuitEvent event) {
    removeAttackSpeedBonus(event.getPlayer());
  }

  private void refreshAttackSpeedNextTick(Player player) {
    Bukkit.getScheduler().runTask(RPGCraft.getPlugin(), () -> {
      if (player.isOnline()) refreshAttackSpeed(player);
    });
  }

  private void refreshOnlineAttackSpeed() {
    for (Player player : Bukkit.getOnlinePlayers()) refreshAttackSpeed(player);
  }

  private void refreshAttackSpeed(Player player) {
    Attribute attribute = BukkitRegistryLookup.attribute("ATTACK_SPEED");
    AttributeInstance attackSpeed = attribute != null ? player.getAttribute(attribute) : null;
    if (attackSpeed == null) return;

    double bonus = 0;
    for (Map.Entry<String, Integer> entry : getAllCustomEnchants(player.getInventory().getItemInMainHand()).entrySet()) {
      EnchantmentDef definition = getEnchantment(entry.getKey());
      if (definition != null) bonus += effectValue(definition, entry.getValue(), "speedBonus");
    }
    bonus = clamp(bonus, 0, 10);
    applyAttackSpeedBonus(attackSpeed, bonus);
  }

  private static void removeAttackSpeedBonus(Player player) {
    Attribute attribute = BukkitRegistryLookup.attribute("ATTACK_SPEED");
    AttributeInstance attackSpeed = attribute != null ? player.getAttribute(attribute) : null;
    if (attackSpeed != null) applyAttackSpeedBonus(attackSpeed, 0);
  }

  private static void applyAttackSpeedBonus(AttributeInstance attribute, double bonus) {
    NamespacedKey key = new NamespacedKey(RPGCraft.getPlugin(), HASTE_MODIFIER);
    List<AttributeModifier> existing = attribute.getModifiers().stream()
      .filter(modifier -> key.equals(modifier.getKey()))
      .toList();
    if (existing.size() == 1 && Math.abs(existing.getFirst().getAmount() - bonus) < 1.0E-9) return;

    existing.forEach(attribute::removeModifier);
    if (bonus > 0) {
      attribute.addModifier(new AttributeModifier(key, bonus, AttributeModifier.Operation.ADD_NUMBER));
    }
  }

  // ------------------------------------------------------------------
  // PDC helpers — store custom enchantments on items
  // ------------------------------------------------------------------

  /** Stores a custom enchantment on an item: "enchantId:level" */
  public static void addCustomEnchant(ItemStack item, String enchantId, int level) {
    if (item == null || item.getItemMeta() == null) return;

    ItemMeta meta = item.getItemMeta();
    NamespacedKey key = new NamespacedKey(RPGCraft.getPlugin(), "custom_enchant_" + enchantId.toLowerCase(Locale.ROOT));
    meta.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, level);
    item.setItemMeta(meta);
  }

  public static void applyConfiguredEnchantments(ItemStack item, List<String> entries) {
    if (item == null || item.getType().isAir() || entries == null || entries.isEmpty()) return;

    boolean added = false;
    for (String entry : entries) {
      String[] parts = entry == null ? new String[0] : entry.split(":", 2);
      if (parts.length != 2) {
        Bukkit.getLogger().warning("Invalid custom enchantment entry '" + entry + "'. Expected <id>:<level>.");
        continue;
      }

      EnchantmentDef definition = getEnchantment(parts[0].trim());
      int level;
      try {
        level = Integer.parseInt(parts[1].trim());
      } catch (NumberFormatException ignored) {
        level = -1;
      }
      if (definition == null || !isValidCustomEnchantLevel(definition, level)) {
        Bukkit.getLogger().warning("Invalid custom enchantment entry '" + entry + "' on item " + item.getType() + ".");
        continue;
      }

      addCustomEnchant(item, definition.id, level);
      added = true;
    }

    if (added) updateEnchantLore(item);
  }

  /** Gets the level of a custom enchantment on an item, or 0 if not present */
  public static int getCustomEnchantLevel(ItemStack item, String enchantId) {
    if (item == null || item.getItemMeta() == null) return 0;

    org.bukkit.persistence.PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
    NamespacedKey key = new NamespacedKey(RPGCraft.getPlugin(), "custom_enchant_" + enchantId.toLowerCase(Locale.ROOT));
    return pdc.getOrDefault(key, PersistentDataType.INTEGER, 0);
  }

  /** Returns all custom enchantments on an item as a map of enchantId -> level */
  public static Map<String, Integer> getAllCustomEnchants(ItemStack item) {
    Map<String, Integer> enchants = new HashMap<>();
    if (item == null || item.getItemMeta() == null) return enchants;

    org.bukkit.persistence.PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
    for (NamespacedKey key : pdc.getKeys()) {
      if (key.getKey().startsWith("custom_enchant_")) {
        String enchantId = key.getKey().substring("custom_enchant_".length());
        Integer level = pdc.get(key, PersistentDataType.INTEGER);
        if (level != null && level > 0) {
          enchants.put(enchantId, level);
        }
      }
    }
    return enchants;
  }

  // ------------------------------------------------------------------
  // GUI — Enchantment browser
  // ------------------------------------------------------------------

  public static void openEnchantmentsGUI(Player p) {
    // Route to the unified EnchantmentEditor browser (browse + edit + delete)
    if (p.hasPermission("rpgcraft.enchantEdit")) {
      io.RPGCraft.FableCraft.listeners.ItemEditor.EnchantmentEditor.makeEnchantmentBrowser().open(p);
    } else {
      // Read-only view for players without edit permission
      GUI gui = new GUI("&d&lCustom Enchantments", GUI.Rows.SIX);

      int slot = 0;
      for (EnchantmentDef def : ENCHANTMENTS.values()) {
        List<String> lore = new ArrayList<>();
        lore.add(def.description);
        lore.add("");
        lore.add("&7Max Level: &e" + def.maxLevel);
        lore.add("&7Type: " + (def.isTreasure ? "&cTreasure" : "&aNormal"));

        if (!def.compatibleItems.isEmpty()) {
          lore.add("&7Compatible: &f" + String.join(", ", def.compatibleItems));
        }
        if (!def.conflicts.isEmpty()) {
          lore.add("&7Conflicts: &c" + String.join(", ", def.conflicts));
        }

        gui.setItem(slot, new GUIItem()
          .material(def.icon)
          .name(def.name)
          .lore(lore));
        slot++;
      }

      // Info button
      gui.setItem(48, new GUIItem()
        .material(Material.BOOK)
        .name("&e&lEnchanting Info")
        .lore("&7Normal custom enchantments can be",
              "&7randomly applied to compatible items",
              "&7",
              "&7when enchanting at an enchanting table."));

      gui.open(p);
    }
  }

  // ------------------------------------------------------------------
  // Enchanting table integration
  // ------------------------------------------------------------------

  @EventHandler
  public void onEnchant(EnchantItemEvent event) {
    // Apply a random custom enchantment based on the enchantment table level
    ItemStack item = event.getItem();
    if (item != null && !item.getType().isAir()) {
      // Use a random level between 1-3 for enchanting table
      applyRandomCustomEnchant(item, new Random().nextInt(3) + 1);
    }
  }

  private static void applyRandomCustomEnchant(ItemStack item, int level) {
    if (item == null || item.getType().isAir()) return;

    List<EnchantmentDef> eligible = new ArrayList<>();
    String materialName = item.getType().name();

    for (EnchantmentDef def : ENCHANTMENTS.values()) {
      if (def.isTreasure) continue;
      if (!def.compatibleItems.isEmpty() && !def.compatibleItems.contains(materialName)) continue;
      if (level <= def.maxLevel) {
        eligible.add(def);
      }
    }

    if (eligible.isEmpty()) return;

    Random rand = new Random();
    EnchantmentDef chosen = eligible.get(rand.nextInt(eligible.size()));
    int enchantLevel = Math.min(level, chosen.maxLevel);

    addCustomEnchant(item, chosen.id, enchantLevel);

    // Update lore to show the enchantment
    updateEnchantLore(item);
  }

  private static void updateEnchantLore(ItemStack item) {
    if (item == null || item.getItemMeta() == null) return;

    ItemMeta meta = item.getItemMeta();
    List<Component> lore = meta.lore() != null ? new ArrayList<>(meta.lore()) : new ArrayList<>();

    // Remove old custom enchant lines
    lore.removeIf(line -> RPGCraft.plaintext(line).startsWith("✦ "));

    // Add custom enchant lines
    for (Map.Entry<String, Integer> entry : getAllCustomEnchants(item).entrySet()) {
      EnchantmentDef def = getEnchantment(entry.getKey());
      if (def != null) {
        String roman = toRoman(entry.getValue());
        lore.add(RPGCraft.MM("&8✦ " + def.name + " " + roman));
      }
    }

    meta.lore(lore.isEmpty() ? null : lore);
    item.setItemMeta(meta);
  }

  private static String toRoman(int num) {
    if (num <= 0 || num > 20) return String.valueOf(num);
    String[] romans = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X",
      "XI", "XII", "XIII", "XIV", "XV", "XVI", "XVII", "XVIII", "XIX", "XX"};
    return romans[num];
  }

  // ------------------------------------------------------------------
  // Init
  // ------------------------------------------------------------------

  public void init() {
    loadEnchantments();
    Bukkit.getScheduler().runTaskTimer(RPGCraft.getPlugin(), this::refreshOnlineAttackSpeed, 20L, 20L);
  }
}
