package io.RPGCraft.FableCraft.Tasks;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SidebarRenderCacheTest {
  @Test
  void reusesColorizedTextUntilResolvedValuesChange() {
    SidebarRenderCache cache = new SidebarRenderCache();
    UUID playerId = UUID.randomUUID();
    Object scoreboard = new Object();
    AtomicInteger colorizationCount = new AtomicInteger();
    Function<String, String> colorizer = text -> {
      colorizationCount.incrementAndGet();
      return text.toUpperCase(Locale.ROOT);
    };

    SidebarRenderCache.RenderedText first = cache.prepareRenderedText(
      playerId,
      "RPG Craft",
      List.of("Health: 20"),
      Function.identity(),
      colorizer
    );
    assertFalse(cache.matches(playerId, first, scoreboard));
    cache.store(playerId, first, scoreboard);

    SidebarRenderCache.RenderedText unchanged = cache.prepareRenderedText(
      playerId,
      "RPG Craft",
      List.of("Health: 20"),
      Function.identity(),
      colorizer
    );
    assertEquals(2, colorizationCount.get());
    assertTrue(cache.matches(playerId, unchanged, scoreboard));

    SidebarRenderCache.RenderedText changed = cache.prepareRenderedText(
      playerId,
      "RPG Craft",
      List.of("Health: 19"),
      Function.identity(),
      colorizer
    );
    assertEquals("HEALTH: 19", changed.lines().getFirst());
    assertEquals(3, colorizationCount.get());
    assertFalse(cache.matches(playerId, changed, scoreboard));
    assertFalse(cache.matches(playerId, unchanged, new Object()));

    cache.remove(playerId);
    assertFalse(cache.matches(playerId, unchanged, scoreboard));
  }
}