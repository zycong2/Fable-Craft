package io.RPGCraft.FableCraft.commands;

import io.RPGCraft.FableCraft.RPGCraft;
import io.RPGCraft.FableCraft.Utils.commandHelper.CommandInterface;
import io.RPGCraft.FableCraft.core.YAML.yamlGetter;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.joml.SimplexNoise.noise;

public class buildHelper implements CommandInterface, Listener {
    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender commandSender, @NotNull Command command, @NotNull String s, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("perlinCyl", "randomItems");
        } else if (args[0].equals("perlinCyl") && args.length == 4){
            List<String> materials = new ArrayList<String>(List.of());
            for (Material mat : Material.values()){
                materials.add(mat.toString());
            }
            return materials;
        }
        return List.of();
    }
    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event){
        if (event.getPlayer().hasMetadata("randomItems")){
            event.getPlayer().getInventory().setHeldItemSlot(new Random().nextInt(9));
        }
    }
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage(yamlGetter.getMessage("messages.general.onlyPlayers", null, true));
            return true;
        }
        if (!p.hasPermission("rpgcraft.build")) {
            p.sendMessage(yamlGetter.getMessage("messages.error.noPermission", p, true));
            return true;
        }
        if (args.length == 0) {
            p.sendMessage(yamlGetter.getMessage("messages.error.noValidArgument", null, true));
            return true;
        }

        if (args[0].equals("randomItems")) {
            if (!p.hasMetadata("randomItems")) {
                p.setMetadata("randomItems", new FixedMetadataValue(RPGCraft.getPlugin(), true));
                p.sendMessage(yamlGetter.getMessage("messages.info.randomItems.enabled", p, true));
            } else {
                p.removeMetadata("randomItems", RPGCraft.getPlugin());
                p.sendMessage(yamlGetter.getMessage("messages.info.randomItems.disabled", p, true));
            }
            return true;
        }

        if (args[0].equals("perlinCyl")) {
            if (args.length != 4) {
                p.sendMessage(yamlGetter.getMessage("messages.error.noValidArgument", null, true));
                return true;
            }
            int size;
            try {
                size = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                p.sendMessage(yamlGetter.getMessage("messages.error.noValidArgument", null, true));
                return true;
            }
            int baseY = p.getLocation().getBlockY();
            World world = p.getWorld();
            Material blockMat = Material.getMaterial(args[2].toUpperCase());
            if (blockMat == null) {
                p.sendMessage(yamlGetter.getMessage("messages.error.noValidArgument", null, true));
                return true;
            }

            for (int x = -size / 2; x <= size / 2; x++) {
                for (int z = -size / 2; z <= size / 2; z++) {
                    int worldX = x + p.getLocation().getBlockX();
                    int worldZ = z + p.getLocation().getBlockZ();
                    Location loc = new Location(world, worldX, noise(worldX, worldZ) * 2 + baseY, worldZ);
                    world.getBlockAt(loc).setType(blockMat);
                }
            }
            p.sendMessage(yamlGetter.getMessage("messages.info.perlinCylSuccess", p, true));
            return true;
        }

        p.sendMessage(yamlGetter.getMessage("messages.error.noValidArgument", null, true));
        return true;
    }
}
