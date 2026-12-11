package io.RPGCraft.FableCraft.commands.quest;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestPrerequisiteTest {
  @Test
  void noConfiguredPrerequisiteIsSatisfied() {
    assertTrue(questManager.hasCompletedPrerequisite(null, List.of()));
    assertTrue(questManager.hasCompletedPrerequisite(" ", List.of()));
  }

  @Test
  void requiresMatchingCompletedQuestIdIgnoringCaseAndSpacing() {
    assertTrue(questManager.hasCompletedPrerequisite("First Quest", List.of("firstquest")));
    assertFalse(questManager.hasCompletedPrerequisite("secondQuest", List.of("firstquest")));
  }

  @Test
  void missingCompletionListDoesNotSatisfyPrerequisite() {
    assertFalse(questManager.hasCompletedPrerequisite("firstQuest", null));
  }
}