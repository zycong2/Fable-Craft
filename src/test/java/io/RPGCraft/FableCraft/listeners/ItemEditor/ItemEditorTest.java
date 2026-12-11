package io.RPGCraft.FableCraft.listeners.ItemEditor;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemEditorTest {
  @Test
  void customEnchantmentEditsReplaceOrRemoveTheMatchingEntry() {
    List<String> existing = List.of("haste:1", "LifeSteal:1", "lifeSteal:2");

    assertEquals(List.of("haste:1", "lifeSteal:3"),
      ItemEditor.updateCustomEnchantments(existing, "lifeSteal", 3));
    assertEquals(List.of("haste:1"),
      ItemEditor.updateCustomEnchantments(existing, "lifeSteal", 0));
  }
}