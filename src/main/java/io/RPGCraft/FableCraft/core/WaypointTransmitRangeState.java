package io.RPGCraft.FableCraft.core;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.DoubleConsumer;

final class WaypointTransmitRangeState {
  private final Map<UUID, Double> originalRanges = new HashMap<>();

  void suppress(UUID playerId, double currentRange, DoubleConsumer setRange) {
    Double originalRange = originalRanges.putIfAbsent(playerId, currentRange);
    if (originalRange != null && currentRange != 0D) {
      originalRanges.put(playerId, currentRange);
    }
    if (currentRange != 0D) setRange.accept(0D);
  }

  void restore(UUID playerId, double currentRange, DoubleConsumer setRange) {
    Double originalRange = originalRanges.remove(playerId);
    if (originalRange != null && currentRange == 0D) setRange.accept(originalRange);
  }

  Set<UUID> trackedPlayerIds() {
    return Set.copyOf(originalRanges.keySet());
  }

  void forget(UUID playerId) {
    originalRanges.remove(playerId);
  }
}