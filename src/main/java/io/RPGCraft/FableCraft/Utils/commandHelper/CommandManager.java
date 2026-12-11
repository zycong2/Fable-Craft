package io.RPGCraft.FableCraft.Utils.commandHelper;

import io.RPGCraft.FableCraft.core.YAML.yamlGetter;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.reflections.Reflections;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CommandManager implements CommandExecutor, TabCompleter {
  private static final String COMMAND_PACKAGE = "io.RPGCraft.FableCraft.commands";

  private final Map<String, Class<? extends CommandInterface>> commandClasses;

  public CommandManager() {
    Set<Class<? extends CommandInterface>> commandTypes = new Reflections(COMMAND_PACKAGE)
      .getSubTypesOf(CommandInterface.class);

    Map<String, Class<? extends CommandInterface>> classesByName = new HashMap<>();
    for (Class<? extends CommandInterface> clazz : commandTypes) {
      classesByName.putIfAbsent(makeCommandName(clazz.getName()), clazz);
    }
    commandClasses = Map.copyOf(classesByName);
  }

  @Override
  public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
    if (!(sender instanceof Player player)) {
      yamlGetter.sendMessage(sender, "messages.general.onlyPlayers", "&cThis command can only be used by players.");
      return true;
    }
    if (args.length == 0) {
      player.sendMessage(yamlGetter.getMessage("messages.error.noValidArgument", player, true));
      return true;
    }
    if (!player.hasPermission("rpgcraft.command")) {
      player.sendMessage(yamlGetter.getMessage("messages.error.noPermission", player, true));
      return true;
    }

    CommandInterface handler = createEnabledHandler(commandClasses.get(args[0]));
    if (handler != null) {
      handler.onCommand(sender, command, label, subcommandArgs(args));
    }
    return true;
  }

  @Override
  public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
    if (args.length == 1) {
      List<String> commands = new ArrayList<>();
      for (Class<? extends CommandInterface> clazz : commandClasses.values()) {
        if (createEnabledHandler(clazz) != null) {
          commands.add(makeCommandName(clazz.getName()));
        }
      }
      return commands;
    }

    if (args.length > 1) {
      CommandInterface handler = createEnabledHandler(commandClasses.get(args[0]));
      if (handler != null) {
        return handler.onTabComplete(sender, command, label, subcommandArgs(args));
      }
    }
    return List.of();
  }

  private CommandInterface createEnabledHandler(Class<? extends CommandInterface> clazz) {
    if (clazz == null) return null;

    CommandInterface handler = createInstance(clazz);
    return handler.isEnabled() ? handler : null;
  }

  private static String[] subcommandArgs(String[] args) {
    return Arrays.copyOfRange(args, 1, args.length);
  }

  private CommandInterface createInstance(Class<? extends CommandInterface> clazz) {
    try {
      return clazz.getDeclaredConstructor().newInstance();
    } catch (InstantiationException | IllegalAccessException | InvocationTargetException |
             NoSuchMethodException e) {
      throw new RuntimeException(e);
    }
  }

  private String makeCommandName(String input){
    return Arrays.stream(input.split("\\.")).toList().getLast();
  }
}
