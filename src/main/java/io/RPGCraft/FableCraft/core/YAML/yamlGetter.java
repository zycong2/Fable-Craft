package io.RPGCraft.FableCraft.core.YAML;

import net.kyori.adventure.text.Component;
import io.RPGCraft.FableCraft.Utils.BukkitRegistryLookup;
import io.RPGCraft.FableCraft.Utils.NumberUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static io.RPGCraft.FableCraft.RPGCraft.*;

public class yamlGetter {
  public static Collection<String> getNodes(String file, String path) {
    return Objects.requireNonNull(yamlManager.getInstance()
        .getFileConfig(file))
      .getConfigurationSection(path)
      .getKeys(false);
  }

  public static Object getConfig(String path, Player target, boolean round) {
    Object a = yamlManager.getInstance().getFileConfig("config").get(path);
    if (a == null) {
      return Colorize("&cOption not found");
    } else if (a instanceof String s) {
      return Placeholder.setPlaceholders(s, round, (Entity) target);
    } else {
      return a.toString();
    }
  }

  public static Object getConfig(String path) {
    Object a = yamlManager.getInstance().getFileConfig("config").get(path);
    if (a == null) {
      return Colorize("&cOption not found");
    } else if (a instanceof String s) {
      return s;
    } else {
      return a.toString();
    }
  }

  public static String getActionBar(Player target, boolean round) {
    Object a = yamlManager.getInstance().getFileConfig("config").get("actionbar.message");
    return getActionBar(a, target, round);
  }

  public static String getActionBar(Object a, Player target, boolean round) {
    if (a == null) {
      return Colorize("&cOption not found");
    } else if (a instanceof String s) {
      return Placeholder.setPlaceholders(s, round, (Entity) target);
    } else {
      return a.toString();
    }
  }

  public static @NotNull Component getMessage(String path, Player target, boolean round) {
    return getMessage(path, target, round, "&cOption not found");
  }

  public static @NotNull Component getMessage(
    String path,
    Player target,
    boolean round,
    String fallback
  ) {
    return MM(formatMessage(path, target, round, fallback, Map.of()));
  }

  public static @NotNull String formatMessage(
    String path,
    Player target,
    boolean round,
    String fallback,
    Map<String, ?> placeholders
  ) {
    YamlConfiguration messages = yamlManager.getInstance().getFileConfig("messages");
    String message = messages != null ? messages.getString(path, fallback) : fallback;
    for (Map.Entry<String, ?> placeholder : placeholders.entrySet()) {
      message = message.replace("%" + placeholder.getKey() + "%", NumberUtils.formatForDisplay(placeholder.getValue()));
    }
    if (target != null) {
      message = Placeholder.setPlaceholders(message, round, (Entity) target);
    }
    return message;
  }

  public static void sendMessage(CommandSender target, String path, String fallback) {
    sendMessage(target, path, fallback, Map.of(), null);
  }

  public static void sendMessage(
    CommandSender target,
    String path,
    String fallback,
    Map<String, ?> placeholders
  ) {
    sendMessage(target, path, fallback, placeholders, null);
  }

  public static void sendMessage(
    CommandSender target,
    String path,
    String fallback,
    Map<String, ?> placeholders,
    String soundCategory
  ) {
    Player player = target instanceof Player targetPlayer ? targetPlayer : null;
    target.sendMessage(MM(formatMessage(path, player, true, fallback, placeholders)));
    if (soundCategory != null) {
      if (player != null) playSound(player, soundCategory);
    }
  }

  public static void sendText(
    Player target,
    String message,
    Map<String, ?> placeholders,
    String soundCategory
  ) {
    target.sendMessage(MM(formatText(message, target, placeholders)));
    if (soundCategory != null) playSound(target, soundCategory);
  }

  private static String formatText(String message, Player target, Map<String, ?> placeholders) {
    for (Map.Entry<String, ?> placeholder : placeholders.entrySet()) {
      message = message.replace("%" + placeholder.getKey() + "%", NumberUtils.formatForDisplay(placeholder.getValue()));
    }
    return Placeholder.setPlaceholders(message, true, (Entity) target);
  }

  public static void playSound(Player target, String category) {
    YamlConfiguration messages = yamlManager.getInstance().getFileConfig("messages");
    String path = "messages.sounds." + category;
    if (messages == null || !messages.getBoolean(path + ".enabled", false)) return;

    String soundName = messages.getString(path + ".type", "ENTITY_EXPERIENCE_ORB_PICKUP");
    org.bukkit.Sound sound = BukkitRegistryLookup.sound(soundName);
    if (sound == null) {
      Bukkit.getLogger().warning("Invalid message sound '" + soundName + "' at " + path + ".type");
      return;
    }
    target.playSound(
      target.getLocation(),
      sound,
      (float) messages.getDouble(path + ".volume", 0.7),
      (float) messages.getDouble(path + ".pitch", 1.2)
    );
  }

  public static List<Object> getAllNodesInDB(String DBFolder, String path) {
    if (DBFileConfiguration.get(DBFolder) == null) {
      Bukkit.getLogger().warning("Config not found this can cause issues!");
      return null;
    }
    List<Object> nodes = new ArrayList<>();
    for (YamlConfiguration yaml : DBFileConfiguration.get(DBFolder)) {
      var section = yaml.getConfigurationSection(path);
      if (section != null) nodes.addAll(section.getKeys(false));
    }
    return nodes;
  }

  public static Object getPathInDB(String DBFolder, String path) {
    List<YamlConfiguration> Config = DBFileConfiguration.get(DBFolder);
    if (Config == null) {
      Bukkit.getLogger().severe("Couldn't find database " + DBFolder);
      return null;
    }

    for (YamlConfiguration yaml : Config) {
      if (yaml.get(path) != null) {
        return yaml.get(path);
      }
    }
    return null;
  }
}
