package io.RPGCraft.FableCraft.commands.quest;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestItemInventoryTest {
  @Test
  void countsVanillaAndCustomMatchesTogether() {
    TestItem vanilla = new TestItem("diamond", 2);
    TestItem custom = new TestItem("emerald", 3);
    TestItem unrelated = new TestItem("stick", 8);
    TestItem[] contents = {vanilla, custom, unrelated};

    int total = QuestItemInventory.countMatching(contents, QuestItemInventoryTest::matches,
      TestItem::isAir, TestItem::getAmount);

    assertEquals(5, total);
  }

  @Test
  void removesRequiredAmountAcrossVanillaAndCustomMatches() {
    TestItem vanilla = new TestItem("diamond", 2);
    TestItem custom = new TestItem("emerald", 3);
    TestItem[] contents = {vanilla, custom};

    boolean removed = QuestItemInventory.removeMatching(contents, QuestItemInventoryTest::matches, 4,
      TestItem::isAir, TestItem::getAmount, TestItem::setAmount);

    assertTrue(removed);
    assertNull(contents[0]);
    assertEquals(1, custom.getAmount());
  }

  @Test
  void leavesInventoryUnchangedWhenCombinedAmountIsInsufficient() {
    TestItem vanilla = new TestItem("diamond", 2);
    TestItem custom = new TestItem("emerald", 1);
    TestItem[] contents = {vanilla, custom};

    boolean removed = QuestItemInventory.removeMatching(contents, QuestItemInventoryTest::matches, 4,
      TestItem::isAir, TestItem::getAmount, TestItem::setAmount);

    assertFalse(removed);
    assertEquals(2, vanilla.getAmount());
    assertEquals(1, custom.getAmount());
  }

  private static boolean matches(TestItem item) {
    return item.type.equals("diamond") || item.type.equals("emerald");
  }

  private static final class TestItem {
    private final String type;
    private int amount;

    private TestItem(String type, int amount) {
      this.type = type;
      this.amount = amount;
    }

    private boolean isAir() {
      return type.equals("air");
    }

    private int getAmount() {
      return amount;
    }

    private void setAmount(int amount) {
      this.amount = amount;
    }
  }
}