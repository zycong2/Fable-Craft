package io.RPGCraft.FableCraft.commands.quest;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QuestStepCountTest {
  @Test
  void detectsHighestNumberedStepAndIgnoresLegacyAmount() {
    assertEquals(3, questManager.highestStepNumber(List.of("1", "2", "3", "amount")));
  }

  @Test
  void returnsHighestStepNumberWhenEntriesHaveGaps() {
    assertEquals(4, questManager.highestStepNumber(List.of("1", "4")));
  }

  @Test
  void returnsZeroWhenThereAreNoNumberedSteps() {
    assertEquals(0, questManager.highestStepNumber(List.of("amount", "location")));
    assertEquals(0, questManager.highestStepNumber(List.of()));
  }
}