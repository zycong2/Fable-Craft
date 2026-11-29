package io.RPGCraft.FableCraft.commands.quest;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestOfferRegistryTest {
  @Test
  void consumesOnlyMatchingOfferOnce() {
    QuestOfferRegistry registry = new QuestOfferRegistry();
    UUID playerId = UUID.randomUUID();
    QuestOfferRegistry.Offer offer = registry.create(playerId, "quest1", "John");

    assertNull(registry.consume(playerId, "stale-token"));
    assertNull(registry.consume(UUID.randomUUID(), offer.token()));
    assertTrue(registry.hasOffer(playerId));
    assertSame(offer, registry.consume(playerId, offer.token()));
    assertNull(registry.consume(playerId, offer.token()));
    assertFalse(registry.hasOffer(playerId));
  }

  @Test
  void oldExpiryCannotRemoveReplacementOffer() {
    QuestOfferRegistry registry = new QuestOfferRegistry();
    UUID playerId = UUID.randomUUID();
    QuestOfferRegistry.Offer oldOffer = registry.create(playerId, "quest1", "John");
    QuestOfferRegistry.Offer newOffer = registry.create(playerId, "quest2", "John");

    assertFalse(registry.expire(playerId, oldOffer));
    assertNull(registry.consume(playerId, oldOffer.token()));
    assertSame(newOffer, registry.consume(playerId, newOffer.token()));
  }

  @Test
  void expiresCurrentOffer() {
    QuestOfferRegistry registry = new QuestOfferRegistry();
    UUID playerId = UUID.randomUUID();
    QuestOfferRegistry.Offer offer = registry.create(playerId, "quest1", "John");

    assertTrue(registry.expire(playerId, offer));
    assertNull(registry.consume(playerId, offer.token()));
  }
}