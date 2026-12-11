package io.RPGCraft.FableCraft.core;

import io.RPGCraft.FableCraft.RPGCraft;
import kr.toxicity.hud.api.BetterHudAPI;
import kr.toxicity.hud.api.adapter.LocationWrapper;
import kr.toxicity.hud.api.adapter.WorldWrapper;
import kr.toxicity.hud.api.player.HudPlayer;
import kr.toxicity.hud.api.player.PointedLocation;
import kr.toxicity.hud.api.player.PointedLocationSource;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

final class BetterHudQuestWaypointIntegration {
  private static final String WAYPOINT_NAME = "quest";
  private static final ConcurrentMap<UUID, PointedLocation> locations = new ConcurrentHashMap<>();
  private static boolean initialized;

  private BetterHudQuestWaypointIntegration() {}

  static synchronized boolean initialize() {
    if (initialized) return true;
    Plugin betterHud = Bukkit.getPluginManager().getPlugin("BetterHud");
    if (betterHud == null || !betterHud.isEnabled() || BetterHudAPI.inst() == null) return false;

    BetterHudAPI.inst().getPlayerManager().addLocationProvider(player -> {
      PointedLocation location = locations.get(player.uuid());
      return location == null ? List.of() : List.of(location);
    });
    initialized = true;
    return true;
  }

  static void setWaypoint(UUID playerId, Location location) {
    if (!initialized || location.getWorld() == null) return;
    locations.put(playerId, new PointedLocation(
      PointedLocationSource.GPS,
      WAYPOINT_NAME,
      null,
      new LocationWrapper(new WorldWrapper(location.getWorld().getName()),
        location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch())
    ));
    updatePlayer(playerId);
  }

  static void clear(UUID playerId) {
    if (!initialized || locations.remove(playerId) == null) return;
    updatePlayer(playerId);
  }

  static void clearAll() {
    if (!initialized) return;
    for (UUID playerId : locations.keySet()) clear(playerId);
  }

  private static void updatePlayer(UUID playerId) {
    HudPlayer hudPlayer = BetterHudAPI.inst().getPlayerManager().getHudPlayer(playerId);
    if (hudPlayer != null) hudPlayer.update();
  }
}