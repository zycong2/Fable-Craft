package io.RPGCraft.FableCraft.commands.mobs;

import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SweepAttackDeathRepairTest {
  @Test
  void detectsOnlyLethalSweepDamage() {
    assertTrue(mobs.isLethalSweepDamage(EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK, 4, 4));
    assertFalse(mobs.isLethalSweepDamage(EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK, 4, 3.9));
    assertFalse(mobs.isLethalSweepDamage(EntityDamageEvent.DamageCause.ENTITY_ATTACK, 4, 10));
    assertFalse(mobs.isLethalSweepDamage(EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK, 0, 10));
  }

  @Test
  void repairsOnlyValidLivingEntitiesStillAtZeroHealth() {
    assertTrue(mobs.needsSweepDeathRepair(true, false, 0));
    assertFalse(mobs.needsSweepDeathRepair(false, false, 0));
    assertFalse(mobs.needsSweepDeathRepair(true, true, 0));
    assertFalse(mobs.needsSweepDeathRepair(true, false, 1));
  }
}