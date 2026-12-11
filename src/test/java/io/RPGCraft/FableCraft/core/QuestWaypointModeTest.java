package io.RPGCraft.FableCraft.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QuestWaypointModeTest {

  @Test
  void parsesConfiguredDisplayModesCaseInsensitively() {
    assertEquals(QuestWaypointMode.LOCATOR_BAR, QuestWaypointMode.parse("locator_bar"));
    assertEquals(QuestWaypointMode.BETTERHUD, QuestWaypointMode.parse("BetterHud"));
    assertEquals(QuestWaypointMode.DISABLED, QuestWaypointMode.parse("disabled"));
  }

  @Test
  void defaultsMissingOrInvalidModeToNativeLocatorBar() {
    assertEquals(QuestWaypointMode.LOCATOR_BAR, QuestWaypointMode.parse(null));
    assertEquals(QuestWaypointMode.LOCATOR_BAR, QuestWaypointMode.parse("unknown"));
  }
}