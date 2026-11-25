package io.RPGCraft.FableCraft.commands;

import io.RPGCraft.FableCraft.RPGCraft;
import io.RPGCraft.FableCraft.Utils.commandHelper.CommandInterface;
import io.RPGCraft.FableCraft.core.Integrations.BetterHudIntegration;
import io.RPGCraft.FableCraft.core.YAML.yamlGetter;
import net.citizensnpcs.api.CitizensAPI;
import net.citizensnpcs.api.npc.NPC;
import net.citizensnpcs.trait.SkinTrait;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

import static io.RPGCraft.FableCraft.RPGCraft.MM;
import static io.RPGCraft.FableCraft.Utils.Utils.isCitizensNPC;

public class betterhud implements CommandInterface {
  private static final Pattern SKIN_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{1,16}");

  @Override
  public boolean isEnabled() {
    return RPGCraft.IsBetterHud && RPGCraft.IsCitizen && BetterHudIntegration.isInitialized();
  }

  @Override
  public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
    if (!(sender instanceof Player player)) {
      sender.sendMessage("This command can only be used by players.");
      return true;
    }
    if (!player.hasPermission("rpgcraft.npc")) {
      player.sendMessage(yamlGetter.getMessage("messages.error.noPermission", player, true));
      return true;
    }
    if (args.length != 0) {
      player.sendMessage(MM("<red>Usage: /rpgcraft betterhud"));
      return true;
    }

    Entity nearestEntity = player.getNearbyEntities(10, 10, 10).stream()
      .filter(entity -> entity.getType() == EntityType.PLAYER && isCitizensNPC(entity))
      .min(Comparator.comparingDouble(entity -> entity.getLocation().distanceSquared(player.getLocation())))
      .orElse(null);
    if (nearestEntity == null) {
      player.sendMessage(MM("<red>No nearby player Citizens NPC was found."));
      return true;
    }

    NPC npc = CitizensAPI.getNPCRegistry().getNPC(nearestEntity);
    if (npc == null) {
      player.sendMessage(MM("<red>Could not resolve the nearby Citizens NPC."));
      return true;
    }

    SkinTrait skinTrait = npc.getOrAddTrait(SkinTrait.class);
    String skinName = skinTrait.getSkinName();
    if (skinName == null || skinName.isBlank()) {
      String texture = skinTrait.getTexture();
      if (texture != null && !texture.isBlank()) {
        player.sendMessage(MM("<red>This NPC uses a custom texture without a Minecraft skin name, which BetterHud cannot resolve."));
        return true;
      }
      skinName = npc.getName();
    }
    if (skinName == null || !SKIN_NAME_PATTERN.matcher(skinName).matches()) {
      player.sendMessage(MM("<red>The nearest NPC does not have a valid Minecraft skin name."));
      return true;
    }

    if (!BetterHudIntegration.addNpcSkin(skinName)) {
      player.sendMessage(MM("<red>Could not update BetterHud. Check the server log for details."));
      return true;
    }

    player.sendMessage(MM("<green>Added the head texture for <white>" + npc.getName() + "</white> to BetterHud's entity-health popup."));
    return true;
  }

  @Override
  public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
    return List.of();
  }
}