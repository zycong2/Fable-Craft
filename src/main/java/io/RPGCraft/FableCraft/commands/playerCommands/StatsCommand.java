package io.RPGCraft.FableCraft.commands.playerCommands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.RPGCraft.FableCraft.RPGCraft;
import io.RPGCraft.FableCraft.Utils.NumberUtils;
import io.RPGCraft.FableCraft.commands.resetStats;
import io.RPGCraft.FableCraft.core.Stats.Stats;
import io.RPGCraft.FableCraft.core.YAML.yamlGetter;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.List;
import java.util.Locale;

import static io.RPGCraft.FableCraft.RPGCraft.MM;
import static io.RPGCraft.FableCraft.RPGCraft.itemStats;
import static io.RPGCraft.FableCraft.core.Helpers.PDCHelper.getPlayerPDC;
import static io.RPGCraft.FableCraft.core.Helpers.PDCHelper.setPlayerPDC;
import static io.RPGCraft.FableCraft.core.YAML.yamlGetter.getMessage;

public class StatsCommand {

  public static List<LiteralCommandNode<CommandSourceStack>> commands(){
    return List.of(
      Commands.literal("resetStats")
        .requires(sender -> sender.getExecutor().isOp() || sender.getExecutor().hasPermission("rpgcraft.resetStats"))
        .then(io.papermc.paper.command.brigadier.Commands.argument("player", ArgumentTypes.player())
          .suggests((ctx, builder) -> {
            Bukkit.getOnlinePlayers().stream()
              .map(Player::getName)
              .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(builder.getRemainingLowerCase()))
              .forEach(builder::suggest);
            return builder.buildFuture();
          })
          .executes(ctx -> {
            final Player player = getPlayer(ctx);
            for (String s : itemStats){
              if (getPlayerPDC(s, player) == null) {
                player.setMetadata(s, new FixedMetadataValue(RPGCraft.getPlugin(), yamlGetter.getConfig("stats." + s + ".default", player, true).toString()));
              }
            }
            return Command.SINGLE_SUCCESS;
          })
        ).build(),


      Commands.literal("setStat")
        .requires(source -> source.getSender().hasPermission("rpgcraft.setStat"))
        .then(io.papermc.paper.command.brigadier.Commands.argument("stats", StringArgumentType.word())
          .suggests((ctx, build) -> {
            RPGCraft.itemStats.stream()
              .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(build.getRemainingLowerCase()))
              .forEach(build::suggest);
            return build.buildFuture();
          })
          .then(io.papermc.paper.command.brigadier.Commands.argument("value", DoubleArgumentType.doubleArg(0))
            .executes(ctx -> setStat(ctx, null))
            .then(io.papermc.paper.command.brigadier.Commands.argument("player", ArgumentTypes.player())
              .suggests((ctx, build) -> {
                Bukkit.getOnlinePlayers().stream()
                  .map(Player::getName)
                  .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(build.getRemainingLowerCase()))
                  .forEach(build::suggest);
                return build.buildFuture();
              })
              .executes(ctx -> setStat(ctx, getPlayer(ctx)))
            )
          )
        )
        .build(),


      Commands.literal("sendStatsMemory")
        .requires(sender -> sender.getExecutor().isOp() || sender.getExecutor().hasPermission("rpgcraft.debug"))
        .executes(ctx -> {
          Entity executor = getExecutor(ctx);
          if(executor instanceof Player p){
            for (String s : itemStats) {
              sendMessage(p, NumberUtils.formatForDisplay(getPlayerPDC(s, p)));
            }
            return Command.SINGLE_SUCCESS;
          }
          executor.sendMessage(getMessage("messages.stats.memory.onlyPlayer", executor instanceof Player pl ? pl : null, true));
          return Command.SINGLE_SUCCESS;
        })
        .build(),


      Commands.literal("doNothing")
        .build()
    );
  }

  private static Player getPlayer(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    return ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource()).getFirst();
  }

  static String resolveStat(String input) {
    if (input == null) return null;
    return RPGCraft.itemStats.stream()
      .filter(stat -> stat.equalsIgnoreCase(input))
      .findFirst()
      .orElse(null);
  }

  static boolean isValidStatValue(double value) {
    return Double.isFinite(value) && value >= 0;
  }

  private static int setStat(CommandContext<CommandSourceStack> ctx, Player target) throws CommandSyntaxException {
    CommandSender sender = ctx.getSource().getSender();
    String stat = resolveStat(ctx.getArgument("stats", String.class));
    double value = ctx.getArgument("value", Double.class);

    if (stat == null) {
      sender.sendMessage(MM("&cInvalid stat. Valid stats: " + String.join(", ", RPGCraft.itemStats)));
      return 0;
    }
    if (!isValidStatValue(value)) {
      sender.sendMessage(MM("&cStat values must be finite and non-negative."));
      return 0;
    }

    Player player = target;
    if (player == null) {
      Entity executor = getExecutor(ctx);
      if (!(executor instanceof Player executorPlayer)) {
        sender.sendMessage(MM("&cSpecify a player when using this command from console."));
        return 0;
      }
      player = executorPlayer;
    }

    Stats.refresh(player);
    setPlayerPDC(stat, player, String.valueOf(value));
    resetStats.checkCurrentStats(player);
    if (stat.equals("Health")) Stats.syncHealthDisplay(player);

    sender.sendMessage(MM("&aSet " + player.getName() + "'s " + stat + " to " + value + "."));
    if (!sender.equals(player)) {
      player.sendMessage(MM("&aYour " + stat + " stat was set to " + value + "."));
    }
    return Command.SINGLE_SUCCESS;
  }

  private static Entity getExecutor(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    return ctx.getSource().getExecutor();
  }

  private static void sendMessage(Entity entity, String input){
    entity.sendMessage(MM(input));
  }

}
