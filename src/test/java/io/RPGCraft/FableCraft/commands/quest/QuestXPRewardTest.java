package io.RPGCraft.FableCraft.commands.quest;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestXPRewardTest {
  @Test
  void recognizesXpRewardsIgnoringCase() {
    assertTrue(questManager.isExperienceReward("xp"));
    assertTrue(questManager.isExperienceReward("XP"));
  }

  @Test
  void doesNotTreatOtherRewardsAsXp() {
    assertFalse(questManager.isExperienceReward("DIAMOND"));
    assertFalse(questManager.isExperienceReward("money"));
    assertFalse(questManager.isExperienceReward(null));
  }
}