package io.RPGCraft.FableCraft.commands.playerCommands;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatsCommandTest {

  @Test
  void resolvesStatNamesWithoutCaseSensitivity() {
    assertEquals("AttackDamage", StatsCommand.resolveStat("attackdamage"));
    assertNull(StatsCommand.resolveStat("unknown"));
    assertNull(StatsCommand.resolveStat(null));
  }

  @Test
  void acceptsOnlyFiniteNonNegativeStatValues() {
    assertTrue(StatsCommand.isValidStatValue(0));
    assertTrue(StatsCommand.isValidStatValue(12.5));
    assertFalse(StatsCommand.isValidStatValue(-1));
    assertFalse(StatsCommand.isValidStatValue(Double.NaN));
    assertFalse(StatsCommand.isValidStatValue(Double.POSITIVE_INFINITY));
  }
}