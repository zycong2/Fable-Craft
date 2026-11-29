package io.RPGCraft.FableCraft.commands.quest;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class QuestOfferRegistry {
  record Offer(String token, String quest, String npc) {}

  private final Map<UUID, Offer> offers = new ConcurrentHashMap<>();

  Offer create(UUID playerId, String quest, String npc) {
    Offer offer = new Offer(UUID.randomUUID().toString(), quest, npc);
    offers.put(playerId, offer);
    return offer;
  }

  boolean hasOffer(UUID playerId) {
    return offers.containsKey(playerId);
  }

  Offer consume(UUID playerId, String token) {
    Offer offer = offers.get(playerId);
    if (offer == null || !offer.token().equals(token)) return null;
    return offers.remove(playerId, offer) ? offer : null;
  }

  boolean expire(UUID playerId, Offer offer) {
    return offers.remove(playerId, offer);
  }
}