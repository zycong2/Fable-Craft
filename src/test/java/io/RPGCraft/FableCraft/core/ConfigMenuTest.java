package io.RPGCraft.FableCraft.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConfigMenuTest {

  @Test
  void parsesDelimitedListAndKeepsEmptySidebarLines() {
    assertEquals(List.of("first", "", "third"),
      ConfigMenu.parseDelimitedList("first |  | third", "|"));
  }

  @Test
  void parsesCommaSeparatedBannedWords() {
    assertEquals(List.of("first", "second"),
      ConfigMenu.parseDelimitedList("first, second", ","));
  }
}