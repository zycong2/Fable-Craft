package io.RPGCraft.FableCraft.commands.quest;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestStartDefaultTest {
  @Test
  void usesConfigDefaultWhenQuestSettingIsMissing() {
    assertTrue(questManager.resolveAskBeforeStart(null, true));
    assertFalse(questManager.resolveAskBeforeStart(null, false));
  }

  @Test
  void explicitQuestSettingOverridesConfigDefault() {
    assertTrue(questManager.resolveAskBeforeStart(true, false));
    assertFalse(questManager.resolveAskBeforeStart(false, true));
  }
}