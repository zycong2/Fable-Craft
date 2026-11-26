package io.RPGCraft.FableCraft.commands;

import io.RPGCraft.FableCraft.RPGCraft;
import io.RPGCraft.FableCraft.Utils.commandHelper.CommandInterface;
import io.RPGCraft.FableCraft.core.Integrations.BetterHudIntegration;
import io.RPGCraft.FableCraft.core.YAML.yamlGetter;
import net.citizensnpcs.api.CitizensAPI;
import net.citizensnpcs.api.npc.NPC;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.List;

import static io.RPGCraft.FableCraft.Utils.Utils.isCitizensNPC;

public class betterhud implements CommandInterface {
  @Override
  public boolean isEnabled() {
    return RPGCraft.IsBetterHud && RPGCraft.IsCitizen && BetterHudIntegration.isInitialized();
  }

  @Override
  public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
    if (!(sender instanceof Player player)) {
      sender.sendMessage(yamlGetter.getMessage("messages.general.onlyPlayers", null, true));
      return true;
    }
    if (!player.hasPermission("rpgcraft.npc")) {
      player.sendMessage(yamlGetter.getMessage("messages.error.noPermission", player, true));
      return true;
    }
    if (args.length != 0) {
      yamlGetter.sendMessage(player, "messages.betterhud.usage", "&cUsage: /rpgcraft betterhud");
      return true;
    }

    Entity nearestEntity = player.getNearbyEntities(10, 10, 10).stream()
      .filter(entity -> entity.getType() == EntityType.PLAYER && isCitizensNPC(entity))
      .min(Comparator.comparingDouble(entity -> entity.getLocation().distanceSquared(player.getLocation())))
      .orElse(null);
    if (nearestEntity == null) {
      yamlGetter.sendMessage(player, "messages.betterhud.noNearbyNpc", "&cNo nearby player Citizens NPC was found.");
      return true;
    }

    NPC npc = CitizensAPI.getNPCRegistry().getNPC(nearestEntity);
    if (npc == null) {
      yamlGetter.sendMessage(player, "messages.betterhud.unresolvedNpc", "&cCould not resolve the nearby Citizens NPC.");
      return true;
    }

    if (!BetterHudIntegration.configureNpcHeads()) {
      yamlGetter.sendMessage(player, "messages.betterhud.updateFailed", "&cCould not update BetterHud. Check the server log for details.");
      return true;
    }

    yamlGetter.sendMessage(player, "messages.betterhud.success",
      "&aConfigured BetterHud to display each Citizens NPC's own skin in its entity-health popup.");
    return true;
  }

  @Override
  public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
    return List.of();
  }
}