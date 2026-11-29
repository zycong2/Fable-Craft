package io.RPGCraft.FableCraft.Tasks;

import io.RPGCraft.FableCraft.Utils.ColorUtils;
import io.RPGCraft.FableCraft.commands.quest.questManager;
import io.RPGCraft.FableCraft.core.YAML.yamlManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

import java.util.List;
import java.util.UUID;

import static io.RPGCraft.FableCraft.core.YAML.Placeholder.setPlaceholders;

public class Sidebar implements Runnable, Listener {

  private static final Sidebar instance = new Sidebar();
  private final SidebarRenderCache renderCache = new SidebarRenderCache();

  public static Sidebar getInstance() {
    return instance;
  }

  @Override
  public void run() {
    yamlManager manager = yamlManager.getInstance();
    if (!Boolean.valueOf(manager.getOption("config", "sidebar.enabled").toString())) {
      return;
    }

    String title = manager.getOption("config", "sidebar.title").toString();
    List<String> lines = buildSidebarLines(manager.getOption("config", "sidebar.lines"));
    boolean needsQuest = containsAny(title, lines,
      "%quest_name%", "%quest_step%", "%quest_distance%");
    boolean needsCoins = containsAny(title, lines, "%coins%");
    boolean needsRankPrefix = containsAny(title, lines, "%rank_prefix%");
    boolean needsPlayerName = containsAny(title, lines, "%player%");

    for (Player p : Bukkit.getOnlinePlayers()) {
      QuestDisplay questDisplay = needsQuest ? getQuestDisplay(p) : null;
      String coins = needsCoins ? String.valueOf(getMoneyStatic(p)) : null;
      String rankPrefix = needsRankPrefix ? getRankPrefixStatic(p) : null;
      String playerName = needsPlayerName ? p.getName() : null;
      updateSidebar(p, title, lines, questDisplay, coins, rankPrefix, playerName);
    }
  }

  private void updateSidebar(
    Player p,
    String title,
    List<String> lines,
    QuestDisplay questDisplay,
    String coins,
    String rankPrefix,
    String playerName
  ) {
    UUID playerId = p.getUniqueId();
    SidebarRenderCache.RenderedText renderedText = renderCache.prepareRenderedText(
      playerId,
      title,
      lines,
      text -> resolvePlaceholders(text, p, questDisplay, coins, rankPrefix, playerName),
      text -> ColorUtils.colorize(text, '&')
    );
    Scoreboard currentScoreboard = p.getScoreboard();
    if (renderCache.matches(playerId, renderedText, currentScoreboard)) {
      return;
    }

    String renderedTitle = renderedText.title();
    List<String> renderedLines = renderedText.lines();

    // Create a new scoreboard each time to avoid stale teams from previous updates
    Scoreboard scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();

    // Create new sidebar objective
    Objective objective = scoreboard.registerNewObjective("RPGCraftSidebar", "dummy", renderedTitle);
    objective.setDisplaySlot(DisplaySlot.SIDEBAR);

    // Build the lines (scoreboard is rendered highest score at top, so we assign descending scores)
    int score = lines.size();

    for (String renderedLine : renderedLines) {
      // Each line gets its own team; text goes in the suffix (no length limit)
      // The entry is a single space — unique because each line has its own team
      String teamName = "t" + score;
      org.bukkit.scoreboard.Team team = scoreboard.registerNewTeam(teamName);
      team.setPrefix(renderedLine);
      team.setSuffix("");
      // Entry name must be unique across the scoreboard — use score-based unique name
      String entryName = String.valueOf((char)(0x200B + score));
      team.addEntry(entryName);
      objective.getScore(entryName).setScore(score);
      score--;
    }

    p.setScoreboard(scoreboard);
    renderCache.store(playerId, renderedText, scoreboard);
  }

  @EventHandler
  public void onPlayerQuit(PlayerQuitEvent event) {
    renderCache.remove(event.getPlayer().getUniqueId());
  }

  private List<String> buildSidebarLines(Object template) {
    if (template instanceof List<?> list) {
      return list.stream().map(Object::toString).toList();
    }
    if (template instanceof String s) {
      // Single line config — wrap in list
      return List.of(s);
    }
    return List.of();
  }

  private QuestDisplay getQuestDisplay(Player p) {
    String currentQuest = questManager.getSelectedQuest(p);
    if (currentQuest == null) {
      return new QuestDisplay("No active quest", "0/0", "N/A");
    }

    int currentStep = questManager.getStep(p, currentQuest);
    Object questNameObj = questManager.questOption(currentQuest, "name");
    String questName = questNameObj != null ? questNameObj.toString() : currentQuest;
    int totalSteps = questManager.getTotalSteps(currentQuest);
    Location stepLoc = questManager.stepLocation(currentQuest, currentStep);
    String distance = stepLoc != null
      ? String.valueOf((int) p.getLocation().distance(stepLoc)) + " blocks"
      : "N/A";
    return new QuestDisplay(questName, currentStep + "/" + totalSteps, distance);
  }

  private String resolvePlaceholders(
    String text,
    Player p,
    QuestDisplay questDisplay,
    String coins,
    String rankPrefix,
    String playerName
  ) {
    if (questDisplay != null) {
      text = text.replace("%quest_name%", questDisplay.name());
      text = text.replace("%quest_step%", questDisplay.stepInfo());
      text = text.replace("%quest_distance%", questDisplay.distance());
    }

    // Use the existing placeholder system for %money%, %rankPrefix%, %currentHealth%, %maxHealth%, %currentMana%, %maxMana%, etc.
    text = setPlaceholders(text, false, p);

    // Handle legacy aliases for backwards compatibility with old config format
    if (coins != null) text = text.replace("%coins%", coins);
    if (rankPrefix != null) text = text.replace("%rank_prefix%", rankPrefix);
    if (playerName != null) text = text.replace("%player%", playerName);

    return text;
  }

  private boolean containsAny(String title, List<String> lines, String... placeholders) {
    for (String placeholder : placeholders) {
      if (title.contains(placeholder)) return true;
      for (String line : lines) {
        if (line.contains(placeholder)) return true;
      }
    }
    return false;
  }

  private record QuestDisplay(String name, String stepInfo, String distance) {}

  private static int getMoneyStatic(Player p) {
    return io.RPGCraft.FableCraft.Utils.money.moneyManager.getMoney(p);
  }

  private static String getRankPrefixStatic(Player p) {
    return io.RPGCraft.FableCraft.Utils.Placeholders.PlaceholderTypes.PlayerPlaceholders.rankPrefix(p);
  }
}
