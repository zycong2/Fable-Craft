package io.RPGCraft.FableCraft.Utils;

import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;

import java.util.Locale;

public final class BukkitRegistryLookup {
  private BukkitRegistryLookup() { }

  public static Sound sound(String name) {
    return find(name, Registry.SOUND_EVENT, false);
  }

  public static Attribute attribute(String name) {
    return find(name, Registry.ATTRIBUTE, true);
  }

  private static <T extends Keyed> T find(String name, Registry<T> registry, boolean attribute) {
    if (name == null || name.isBlank()) return null;

    String normalized = name.trim();
    NamespacedKey key = NamespacedKey.fromString(normalized.toLowerCase(Locale.ROOT));
    if (key != null) {
      T value = registry.get(key);
      if (value != null) return value;
    }

    String normalizedLegacyName = toLegacyName(normalized, attribute);
    for (T value : registry) {
      String legacyName = toLegacyName(value.getKey().getKey(), attribute);
      if (legacyName.equals(normalizedLegacyName)) return value;
    }
    return null;
  }

  private static String toLegacyName(String name, boolean attribute) {
    String legacyName = name.replace('.', '_').toUpperCase(Locale.ROOT);
    if (!attribute) return legacyName;

    for (String prefix : new String[]{"GENERIC_", "HORSE_", "ZOMBIE_"}) {
      if (legacyName.startsWith(prefix)) return legacyName.substring(prefix.length());
    }
    return legacyName;
  }
}