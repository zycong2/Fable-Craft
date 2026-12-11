package io.RPGCraft.FableCraft.core;

import io.RPGCraft.FableCraft.RPGCraft;
import io.RPGCraft.FableCraft.Utils.skript.onQuestComplete;
import io.RPGCraft.FableCraft.Utils.skript.onQuestStart;
import io.RPGCraft.FableCraft.Utils.skript.onQuestUpdate;
import io.RPGCraft.FableCraft.commands.quest.questManager;
import io.RPGCraft.FableCraft.core.YAML.yamlManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class QuestWaypointManager implements Listener {
  private static final double MAX_WAYPOINT_RANGE = 60_000_000D;
  private static QuestWaypointManager instance;

  private final Plugin plugin;
  private final Map<UUID, NativeMarker> nativeMarkers = new HashMap<>();
  private final Map<ChunkKey, ChunkTicket> chunkTickets = new HashMap<>();
  private final WaypointTransmitRangeState playerWaypointRanges = new WaypointTransmitRangeState();
  private boolean warnedBetterHudUnavailable;

  public QuestWaypointManager(Plugin plugin) {
    this.plugin = plugin;
  }

  public void initialize() {
    instance = this;
    if (configuredMode() == QuestWaypointMode.BETTERHUD) ensureBetterHudProvider();
    Bukkit.getScheduler().runTaskLater(plugin, QuestWaypointManager::refreshOnlinePlayers, 1L);
  }

  public static void refreshOnlinePlayers() {
    if (instance == null) return;
    for (Player player : Bukkit.getOnlinePlayers()) {
      instance.refreshPlayer(player);
    }
  }

  public static void shutdown() {
    if (instance == null) return;
    instance.restoreAllPlayerWaypointRanges();
    instance.clearAllNativeMarkers();
    if (RPGCraft.IsBetterHud) BetterHudQuestWaypointIntegration.clearAll();
    instance = null;
  }

  @EventHandler
  public void onQuestStart(onQuestStart event) {
    refreshPlayer(event.getPlayer());
  }

  @EventHandler
  public void onQuestUpdate(onQuestUpdate event) {
    refreshPlayer(event.getPlayer());
  }

  @EventHandler
  public void onQuestComplete(onQuestComplete event) {
    refreshPlayer(event.getPlayer());
  }

  @EventHandler
  public void onJoin(PlayerJoinEvent event) {
    Player joiningPlayer = event.getPlayer();
    synchronizePlayerWaypointRange(joiningPlayer, configuredMode());
    for (Map.Entry<UUID, NativeMarker> entry : nativeMarkers.entrySet()) {
      if (!entry.getKey().equals(joiningPlayer.getUniqueId())) {
        joiningPlayer.hideEntity(plugin, entry.getValue().entity());
      }
    }
    Bukkit.getScheduler().runTaskLater(plugin, () -> {
      if (joiningPlayer.isOnline()) refreshPlayer(joiningPlayer);
    }, 1L);
  }

  @EventHandler
  public void onQuit(PlayerQuitEvent event) {
    UUID playerId = event.getPlayer().getUniqueId();
    restorePlayerWaypointRange(event.getPlayer());
    removeNativeMarker(playerId);
    if (RPGCraft.IsBetterHud) BetterHudQuestWaypointIntegration.clear(playerId);
  }

  private void refreshPlayer(Player player) {
    QuestWaypointMode mode = configuredMode();
    synchronizePlayerWaypointRange(player, mode);
    if (mode == QuestWaypointMode.DISABLED) {
      clearPlayerMarker(player.getUniqueId());
      return;
    }

    String quest = questManager.getSelectedQuest(player);
    Location location = quest == null ? null : questManager.stepLocation(quest, questManager.getStep(player, quest));
    if (location == null || location.getWorld() == null) {
      clearPlayerMarker(player.getUniqueId());
      return;
    }

    if (mode == QuestWaypointMode.BETTERHUD) {
      removeNativeMarker(player.getUniqueId());
      if (!RPGCraft.IsBetterHud || !ensureBetterHudProvider()) {
        if (!warnedBetterHudUnavailable) {
          plugin.getLogger().warning("Quest waypoint mode is set to BetterHud, but BetterHud is unavailable; quest coordinates will not be displayed.");
          warnedBetterHudUnavailable = true;
        }
        return;
      }
      BetterHudQuestWaypointIntegration.setWaypoint(player.getUniqueId(), location);
      return;
    }

    if (RPGCraft.IsBetterHud) BetterHudQuestWaypointIntegration.clear(player.getUniqueId());
    updateNativeMarker(player, location);
  }

  private void synchronizePlayerWaypointRange(Player player, QuestWaypointMode mode) {
    AttributeInstance waypointRange = waypointTransmitRange(player);
    if (waypointRange == null) return;

    UUID playerId = player.getUniqueId();
    if (mode == QuestWaypointMode.LOCATOR_BAR) {
      playerWaypointRanges.suppress(playerId, waypointRange.getBaseValue(), waypointRange::setBaseValue);
    } else {
      playerWaypointRanges.restore(playerId, waypointRange.getBaseValue(), waypointRange::setBaseValue);
    }
  }

  private void restorePlayerWaypointRange(Player player) {
    AttributeInstance waypointRange = waypointTransmitRange(player);
    UUID playerId = player.getUniqueId();
    if (waypointRange == null) {
      playerWaypointRanges.forget(playerId);
      return;
    }
    playerWaypointRanges.restore(playerId, waypointRange.getBaseValue(), waypointRange::setBaseValue);
  }

  private static AttributeInstance waypointTransmitRange(LivingEntity entity) {
    try {
      return entity.getAttribute(Attribute.valueOf("WAYPOINT_TRANSMIT_RANGE"));
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  private void restoreAllPlayerWaypointRanges() {
    for (UUID playerId : playerWaypointRanges.trackedPlayerIds()) {
      Player player = Bukkit.getPlayer(playerId);
      if (player == null) {
        playerWaypointRanges.forget(playerId);
      } else {
        restorePlayerWaypointRange(player);
      }
    }
  }

  private boolean ensureBetterHudProvider() {
    if (!RPGCraft.IsBetterHud) return false;
    try {
      return BetterHudQuestWaypointIntegration.initialize();
    } catch (LinkageError | RuntimeException e) {
      plugin.getLogger().warning("Could not initialize quest waypoint support for BetterHud: " + e.getMessage());
      return false;
    }
  }

  private static QuestWaypointMode configuredMode() {
    return QuestWaypointMode.parse(yamlManager.getFileConfig("config").getString("quests.waypoints.mode", "locator_bar"));
  }

  private void updateNativeMarker(Player owner, Location target) {
    UUID ownerId = owner.getUniqueId();
    NativeMarker current = nativeMarkers.get(ownerId);
    if (current != null && (!current.entity().isValid() || !current.world().equals(target.getWorld()))) {
      removeNativeMarker(ownerId);
      current = null;
    }

    ChunkKey newChunk = chunkKey(target);
    if (current == null) {
      spawnNativeMarker(owner, target, newChunk);
      return;
    }

    boolean movedChunk = !current.chunkKey().equals(newChunk);
    if (movedChunk) acquireChunkTicket(target.getWorld(), newChunk);
    if (!current.entity().teleport(target)) {
      if (movedChunk) releaseChunkTicket(target.getWorld(), newChunk);
      removeNativeMarker(ownerId);
      spawnNativeMarker(owner, target, newChunk);
      return;
    }

    if (movedChunk) {
      nativeMarkers.put(ownerId, new NativeMarker(current.entity(), target.getWorld(), newChunk));
      releaseChunkTicket(current.world(), current.chunkKey());
    }
  }

  private void spawnNativeMarker(Player owner, Location target, ChunkKey key) {
    World world = target.getWorld();
    acquireChunkTicket(world, key);
    try {
      ArmorStand marker = world.spawn(target, ArmorStand.class, stand -> {
        stand.setInvisible(true);
        stand.setMarker(true);
        stand.setBasePlate(false);
        stand.setArms(false);
        stand.setGravity(false);
        stand.setSilent(true);
        stand.setInvulnerable(true);
        stand.setPersistent(false);
        AttributeInstance waypointRange = waypointTransmitRange(stand);
        if (waypointRange != null) waypointRange.setBaseValue(MAX_WAYPOINT_RANGE);
      });
      nativeMarkers.put(owner.getUniqueId(), new NativeMarker(marker, world, key));
      for (Player viewer : Bukkit.getOnlinePlayers()) {
        if (!viewer.getUniqueId().equals(owner.getUniqueId())) viewer.hideEntity(plugin, marker);
      }
    } catch (RuntimeException e) {
      releaseChunkTicket(world, key);
      plugin.getLogger().warning("Could not create a native quest waypoint for " + owner.getName() + ": " + e.getMessage());
    }
  }

  private void clearPlayerMarker(UUID playerId) {
    removeNativeMarker(playerId);
    if (RPGCraft.IsBetterHud) BetterHudQuestWaypointIntegration.clear(playerId);
  }

  private void removeNativeMarker(UUID playerId) {
    NativeMarker marker = nativeMarkers.remove(playerId);
    if (marker == null) return;
    marker.entity().remove();
    releaseChunkTicket(marker.world(), marker.chunkKey());
  }

  private void clearAllNativeMarkers() {
    for (UUID playerId : nativeMarkers.keySet().toArray(UUID[]::new)) {
      removeNativeMarker(playerId);
    }
  }

  private void acquireChunkTicket(World world, ChunkKey key) {
    ChunkTicket ticket = chunkTickets.get(key);
    if (ticket == null) {
      world.addPluginChunkTicket(key.x(), key.z(), plugin);
      chunkTickets.put(key, new ChunkTicket(world, 1));
    } else {
      chunkTickets.put(key, new ChunkTicket(ticket.world(), ticket.references() + 1));
    }
  }

  private void releaseChunkTicket(World world, ChunkKey key) {
    ChunkTicket ticket = chunkTickets.get(key);
    if (ticket == null) return;
    if (ticket.references() > 1) {
      chunkTickets.put(key, new ChunkTicket(ticket.world(), ticket.references() - 1));
      return;
    }
    world.removePluginChunkTicket(key.x(), key.z(), plugin);
    chunkTickets.remove(key);
  }

  private static ChunkKey chunkKey(Location location) {
    return new ChunkKey(location.getWorld().getUID(), location.getBlockX() >> 4, location.getBlockZ() >> 4);
  }

  private record ChunkKey(UUID worldId, int x, int z) {}
  private record ChunkTicket(World world, int references) {}
  private record NativeMarker(ArmorStand entity, World world, ChunkKey chunkKey) {}
}