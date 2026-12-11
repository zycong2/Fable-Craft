package io.RPGCraft.FableCraft.core.Stats;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StatsTest {

  @Test
  void preservesBaseStatsWhenGearChangesBetweenSessions() {
    double withOldGear = Stats.reconcileStat(10, 0, 5);
    double savedBase = Stats.reconcileStat(withOldGear, 5, 0);
    double withNewGear = Stats.reconcileStat(savedBase, 0, 2);

    assertEquals(10, savedBase, 1e-9);
    assertEquals(12, withNewGear, 1e-9);
  }

  @Test
  void rescalesDisplayedHealthWhenMaxHealthChanges() {
    assertEquals(16.0, Stats.toVanillaHealth(80, 100), 1e-9);
    assertEquals(20.0 * 80 / 90, Stats.toVanillaHealth(80, 90), 1e-9);
  }

  @Test
  void clampsDisplayedHealthToVanillaBarRange() {
    assertEquals(0.0, Stats.toVanillaHealth(-1, 100));
    assertEquals(20.0, Stats.toVanillaHealth(120, 100));
    assertEquals(0.0, Stats.toVanillaHealth(10, 0));
  }
}