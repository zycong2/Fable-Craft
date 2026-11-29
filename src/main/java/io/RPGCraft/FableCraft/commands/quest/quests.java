package io.RPGCraft.FableCraft.commands.quest;

import io.RPGCraft.FableCraft.Utils.GUI.GUI;
import io.RPGCraft.FableCraft.Utils.GUI.GUIItem;
import io.RPGCraft.FableCraft.Utils.commandHelper.CommandInterface;
import io.RPGCraft.FableCraft.core.YAML.yamlGetter;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static io.RPGCraft.FableCraft.RPGCraft.Colorize;
import static io.RPGCraft.FableCraft.commands.quest.questManager.*;
import static io.RPGCraft.FableCraft.core.Helpers.PDCHelper.getPlayerPDC;
import static io.RPGCraft.FableCraft.core.Helpers.PDCHelper.setPlayerPDC;

public class quests implements CommandInterface, Listener {

  @Override
  public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
    if (!(sender instanceof Player p)) {
      sender.sendMessage(yamlGetter.getMessage("messages.general.onlyPlayers", null, true));
      return true;
    }

    if (args.length == 0) {
      // Default: open the quests GUI
      if (p.hasPermission("rpgcraft.quests")) {
        openQuestsGUI(p);
      } else {
        p.sendMessage(yamlGetter.getMessage("messages.error.noPermission", p, true));
      }
      return true;
    }

    if (args[0].equalsIgnoreCase("accept") || args[0].equalsIgnoreCase("deny")) {
      if (args.length < 2) {
        p.sendMessage(yamlGetter.getMessage("messages.error.noValidArgument", null, true));
        return true;
      }
      respondToQuestOffer(p, args[0], args[1]);
      return true;
    }

    switch (args[0]) {
      case "gui" -> {
        if (p.hasPermission("rpgcraft.quests")) {
          openQuestsGUI(p);
        } else {
          p.sendMessage(yamlGetter.getMessage("messages.error.noPermission", p, true));
        }
      }
      case "startNew" -> {
        if (!p.hasPermission("rpgcraft.quests")) {
          p.sendMessage(yamlGetter.getMessage("messages.error.noPermission", p, true));
          return true;
        }
        if (args.length < 2) {
          p.sendMessage(yamlGetter.getMessage("messages.error.noValidArgument", null, true));
          return true;
        }
        startQuest(p, args[1]);
      }
      case "disband" -> {
        if (!p.hasPermission("rpgcraft.quests")) {
          p.sendMessage(yamlGetter.getMessage("messages.error.noPermission", p, true));
          return true;
        }
        if (args.length < 2) {
          p.sendMessage(yamlGetter.getMessage("messages.error.noValidArgument", null, true));
          return true;
        }
        if (disbandQuest(p, args[1])) {
          p.sendMessage(yamlGetter.getMessage("messages.info.quests.disband", p, true));
          refreshOpenQuestsGUI(p);
        } else {
          p.sendMessage(yamlGetter.getMessage("messages.error.questNotStarted", null, true));
        }
      }
      case "resetAllPlayersQuests" -> {
        if (!p.hasPermission("rpgcraft.resetQuests")) {
          p.sendMessage(yamlGetter.getMessage("messages.error.noPermission", p, true));
          return true;
        }
        for (Player pla : Bukkit.getOnlinePlayers()) {
          setPlayerPDC("quests", pla, "");
          setPlayerPDC("completed_quests", pla, "");
          setPlayerPDC("selected_quest", pla, null);
        }
        p.sendMessage(yamlGetter.getMessage("messages.quests.resetAll", p, true));
      }
      default -> p.sendMessage(yamlGetter.getMessage("messages.error.noValidArgument", null, true));
    }

    return true;
  }

  @Override
  public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
    if (!(sender instanceof Player p)) return List.of();

    if (args.length == 1) {
      List<String> subs = new ArrayList<>(List.of("gui", "startNew", "disband"));
      if (p.hasPermission("rpgcraft.resetQuests")) {
        subs.add("resetAllPlayersQuests");
      }
      return subs;
    } else if (args.length == 2) {
      if (args[0].equalsIgnoreCase("startNew")) {
        List<String> arguments = new ArrayList<>();
        for (Object o : yamlGetter.getAllNodesInDB("quests", "")) {
          if (o instanceof String st) arguments.add(st);
        }
        return arguments;
      } else if (args[0].equalsIgnoreCase("disband")) {
        return getActiveQuests(p);
      }
    }
    return List.of();
  }

  // ------------------------------------------------------------------
  // GUI — Quests browser
  // ------------------------------------------------------------------

  /** Refreshes the active quest inventory when it is currently open. */
  public static void refreshOpenQuestsGUI(Player p) {
    if (p.getOpenInventory().getTopInventory().getHolder() instanceof GUI gui
      && "&6&lActive Quests".equals(gui.getTitle())) {
      openQuestsGUI(p);
    }
  }

  /** Opens a GUI showing only active quests with scalable size. */
  public static void openQuestsGUI(Player p) {
    List<String> active = getActiveQuests(p);
    List<String> completed = getCompletedQuests(p);
    String selectedQuest = getSelectedQuest(p);

    // Calculate inventory size based on active quests
    // Minimum 2 rows: bottom row is always the button bar, quests go above
    int questRows = (int) Math.ceil((double) active.size() / 9);
    int rowCount = Math.max(2, questRows + 1); // +1 for the button bar row
    if (rowCount > 6) rowCount = 6;
    GUI.Rows rows;
    if (rowCount == 2) rows = GUI.Rows.TWO;
    else if (rowCount == 3) rows = GUI.Rows.THREE;
    else if (rowCount == 4) rows = GUI.Rows.FOUR;
    else if (rowCount == 5) rows = GUI.Rows.FIVE;
    else rows = GUI.Rows.SIX;

    GUI gui = new GUI("&6&lActive Quests", rows);
    int totalSlots = rows.getValue() * 9;

    int slot = 0;
    for (String questId : active) {
      String name = (String) questOption(questId, "name");
      if (name == null) name = questId;

      int step = getStep(p, questId);
      int total = questManager.getTotalSteps(questId);
      int progress = toInt(getPlayerPDC(questId + ".progress", p), 0);
      int required = toInt(stepOption(questId, step, "value"), 0);
      boolean selected = questId.equals(selectedQuest);

      List<String> lore = new ArrayList<>();
      lore.add(Colorize(name));
      lore.add("");
      lore.add("&a&lACTIVE");
      if (selected) lore.add("&e&lSELECTED FOR TRACKING");
      lore.add("&7Step: &f" + step + "/" + total);
      if (required > 0) {
        lore.add("&7Progress: &f" + progress + "/" + required);
      }
      lore.add("");
      lore.add("&7Left-click to track this quest");
      lore.add("&7Right-click to disband this quest");

      final String fqId = questId;
      final String questName = name;
      gui.setItem(slot, new GUIItem(Material.EMERALD)
        .name(lore.remove(0))
        .lore(lore)
        .clickEvent(ce -> {
          boolean changed = false;
          if (ce.isRightClick()) {
            if (disbandQuest(ce.player(), fqId)) {
              ce.player().sendMessage(yamlGetter.getMessage("messages.info.quests.disband", ce.player(), true));
              changed = true;
            }
          } else if (ce.isLeftClick()) {
            if (selectQuest(ce.player(), fqId)) {
              yamlGetter.sendMessage(ce.player(), "messages.info.quests.track",
                "&aTracking quest: &f%quest%", Map.of("quest", questName));
              changed = true;
            }
          }
          if (changed) {
            Bukkit.getScheduler().runTask(io.RPGCraft.FableCraft.RPGCraft.getPlugin(),
              () -> refreshOpenQuestsGUI(ce.player()));
          }
        }));
      slot++;
    }

    // Completed quests button (bottom left)
    int completedButtonSlot = totalSlots - 9; // First slot of bottom row
    gui.setItem(completedButtonSlot, new GUIItem(Material.LIME_DYE)
      .name("&a&lCompleted Quests")
      .lore("&7View your completed quests",
            "&7Completed: &6" + completed.size())
      .clickEvent(ce -> {
        ce.player().closeInventory();
        openCompletedQuestsGUI(ce.player());
      }));

    // Close button (bottom right)
    gui.setItem(totalSlots - 1, new GUIItem(Material.BARRIER)
      .name("&cClose Menu")
      .clickEvent(ce -> ce.player().closeInventory()));

    gui.open(p);
  }

  /** Opens a GUI showing completed quests. */
  public static void openCompletedQuestsGUI(Player p) {
    List<String> completed = getCompletedQuests(p);

    // Calculate inventory size based on completed quests
    // Minimum 2 rows: bottom row is always the button bar, quests go above
    int questRows = (int) Math.ceil((double) completed.size() / 9);
    int rowCount = Math.max(2, questRows + 1); // +1 for the button bar row
    if (rowCount > 6) rowCount = 6;
    GUI.Rows rows;
    if (rowCount == 2) rows = GUI.Rows.TWO;
    else if (rowCount == 3) rows = GUI.Rows.THREE;
    else if (rowCount == 4) rows = GUI.Rows.FOUR;
    else if (rowCount == 5) rows = GUI.Rows.FIVE;
    else rows = GUI.Rows.SIX;

    GUI gui = new GUI("&a&lCompleted Quests", rows);
    int totalSlots = rows.getValue() * 9;

    int slot = 0;
    for (String questId : completed) {
      String name = (String) questOption(questId, "name");
      if (name == null) name = questId;

      List<String> lore = new ArrayList<>();
      lore.add(Colorize(name));
      lore.add("");
      lore.add("&a&lCOMPLETED");

      gui.setItem(slot, new GUIItem(Material.LIME_DYE)
        .name(lore.remove(0))
        .lore(lore));
      slot++;
    }

    // Back button (bottom left)
    int backButtonSlot = totalSlots - 9;
    gui.setItem(backButtonSlot, new GUIItem(Material.ARROW)
      .name("&eBack to Active Quests")
      .clickEvent(ce -> {
        ce.player().closeInventory();
        openQuestsGUI(ce.player());
      }));

    // Close button (bottom right)
    gui.setItem(totalSlots - 1, new GUIItem(Material.BARRIER)
      .name("&cClose Menu")
      .clickEvent(ce -> ce.player().closeInventory()));

    gui.open(p);
  }
}
