package io.RPGCraft.FableCraft.core;

import java.util.Locale;

public enum QuestWaypointMode {
  LOCATOR_BAR,
  BETTERHUD,
  DISABLED;

  public static QuestWaypointMode parse(String value) {
    if (value == null || value.isBlank()) return LOCATOR_BAR;

    return switch (value.trim().toLowerCase(Locale.ROOT).replace('-', '_')) {
      case "locator_bar", "locatorbar" -> LOCATOR_BAR;
      case "betterhud" -> BETTERHUD;
      case "disabled", "none", "off" -> DISABLED;
      default -> LOCATOR_BAR;
    };
  }
}