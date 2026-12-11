package io.RPGCraft.FableCraft.core;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointTransmitRangeStateTest {

  @Test
  void suppressesAndRestoresTheOriginalRange() {
    WaypointTransmitRangeState state = new WaypointTransmitRangeState();
    UUID playerId = UUID.randomUUID();
    AtomicReference<Double> range = new AtomicReference<>(60_000_000D);

    state.suppress(playerId, range.get(), range::set);
    assertEquals(0D, range.get());

    state.restore(playerId, range.get(), range::set);
    assertEquals(60_000_000D, range.get());
  }

  @Test
  void preservesUpdatedRangeWhileSuppressionIsActive() {
    WaypointTransmitRangeState state = new WaypointTransmitRangeState();
    UUID playerId = UUID.randomUUID();
    AtomicReference<Double> range = new AtomicReference<>(500D);

    state.suppress(playerId, range.get(), range::set);
    range.set(250D);
    state.suppress(playerId, range.get(), range::set);
    assertEquals(0D, range.get());

    state.restore(playerId, range.get(), range::set);
    assertEquals(250D, range.get());
  }

  @Test
  void doesNotOverwriteRangeChangedBeforeRestoration() {
    WaypointTransmitRangeState state = new WaypointTransmitRangeState();
    UUID playerId = UUID.randomUUID();
    AtomicReference<Double> range = new AtomicReference<>(500D);

    state.suppress(playerId, range.get(), range::set);
    range.set(250D);
    state.restore(playerId, range.get(), range::set);

    assertEquals(250D, range.get());
  }
}