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
  private final Set<Class<? extends CommandInterface>> tabCompleteClasses;
  private final Map<String, Class<? extends CommandInterface>> commandClasses;

  public CommandManager() {
    Set<Class<? extends CommandInterface>> allClasses =
      new Reflections("io.RPGCraft.FableCraft").getSubTypesOf(CommandInterface.class);
    tabCompleteClasses = new Reflections("io.RPGCraft.FableCraft.commands")
      .getSubTypesOf(CommandInterface.class);

    Map<String, Class<? extends CommandInterface>> classesByName = new HashMap<>();
    for (Class<? extends CommandInterface> clazz : allClasses) {
      classesByName.putIfAbsent(makeCommandName(clazz.getName()), clazz);
    }
    commandClasses = Map.copyOf(classesByName);
  }

  @Override
  public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
    if (!(sender instanceof Player p)) {
      yamlGetter.sendMessage(sender, "messages.general.onlyPlayers", "&cThis command can only be used by players.");
      return true;
    }
    if (args.length == 0) {
      p.sendMessage(yamlGetter.getMessage("messages.error.noValidArgument", p, true));
      return true;
    }
    if (!p.hasPermission("rpgcraft.command")) {
      p.sendMessage(yamlGetter.getMessage("messages.error.noPermission", p, true));
      return true;
    }


    Class<? extends CommandInterface> commandClass = commandClasses.get(args[0]);
    if (commandClass == null) {
      return true;
    }

    CommandInterface instance = createInstance(commandClass);
    if (instance.isEnabled()) {
      instance.onCommand(sender, command, label, Arrays.copyOfRange(args, 1, args.length));
    }
    return true;
  }

  @Override
  public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
    if (args.length == 1){
      List<String> commands = new ArrayList<>(List.of());
      for (Class<? extends CommandInterface> clazz : tabCompleteClasses) {
        CommandInterface instance = createInstance(clazz);
        if (instance.isEnabled()) {
          commands.add(makeCommandName(clazz.getName()));
        }
      }
      return commands;
    } else {
      Class<? extends CommandInterface> commandClass = commandClasses.get(args[0]);
      if (commandClass == null) {
        return List.of();
      }

      CommandInterface instance = createInstance(commandClass);
      if (instance.isEnabled()) {
        return instance.onTabComplete(sender, command, label, Arrays.copyOfRange(args, 1, args.length));
      }
    }
    return List.of();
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
