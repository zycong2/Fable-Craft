package io.RPGCraft.FableCraft.commands.quest;

import io.RPGCraft.FableCraft.RPGCraft;
import io.RPGCraft.FableCraft.Utils.NumberUtils;
import io.RPGCraft.FableCraft.Utils.skript.onQuestComplete;
import io.RPGCraft.FableCraft.Utils.skript.onQuestStart;
import io.RPGCraft.FableCraft.Utils.skript.onQuestUpdate;
import io.RPGCraft.FableCraft.core.CustomItemRecipeUnlocks;
import io.RPGCraft.FableCraft.core.Helpers.PDCHelper;
import io.RPGCraft.FableCraft.core.Helpers.lootTableHelper;
import io.RPGCraft.FableCraft.core.PlayerLevel.PlayerLevel;
import io.RPGCraft.FableCraft.core.Stats.Stats;
import io.RPGCraft.FableCraft.core.YAML.yamlGetter;
import io.RPGCraft.FableCraft.core.YAML.yamlManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static io.RPGCraft.FableCraft.RPGCraft.MM;
import static io.RPGCraft.FableCraft.Utils.money.moneyManager.addMoney;
import static io.RPGCraft.FableCraft.core.Helpers.PDCHelper.getPlayerPDC;
import static io.RPGCraft.FableCraft.core.YAML.yamlGetter.getAllNodesInDB;

/**
 * YAML layout (quests file):
 *
 * <pre>
 * John:                      <- NPC that offers the quests (no dots in the name)
 *   quest:
 *     quest1:                <- quest id, must be unique across ALL npcs
 *       name: ...
 *       order: 1             <- optional, default = position in the file
 *       requires-quest: ...  <- optional quest id that must be completed first
 *       steps: ...
 *       reward: ...
 *     quest2:                <- starts when John is clicked after quest1 is completed
 *       ...
 * </pre>
 */
public class questManager {

  /** The node between the NPC name and the quest id: npc.quest.questId */
  private static final String QUEST_NODE = "quest";
  private static final String SELECTED_QUEST_KEY = "selected_quest";
  private static final long QUEST_OFFER_EXPIRY_TICKS = 20 * 60L;
  private static final QuestOfferRegistry pendingQuestOffers = new QuestOfferRegistry();

  // ------------------------------------------------------------------
  // Quest lookup: questId -> "NpcName.quest.questId"
  // ------------------------------------------------------------------

  private static volatile Map<String, String> questIndex = null;
  private static volatile long lastIndexBuild = 0;
  private static final long INDEX_REBUILD_COOLDOWN_MS = 2000;

  /** Lower-case, no ',' ';' or spaces. Player data (PDC keys) can't contain uppercase. */
  static String normalizeId(String id) {
    return id.replace(",", "").replace(";", "").replace(" ", "").toLowerCase(Locale.ROOT);
  }

  /** Call this after reloading the quests file so new/removed quests are picked up. */
  public static void reloadQuests() {
    questIndex = null;
  }

  /**
   * Direct children of a path in the quests file.
   * Works whether getAllNodesInDB returns plain keys or full paths.
   */
  static List<String> childKeys(String path) {
    var all = getAllNodesInDB("quests", path);
    if (all == null) return new ArrayList<>();
    List<String> keys = new ArrayList<>();
    Set<String> seen = new HashSet<>();

    for (Object node : all) {
      for (String raw : node.toString().replace("[", "").replace("]", "").split(", ")) {
        String key = raw.trim();
        if (key.isEmpty()) continue;
        if (!path.isEmpty() && key.startsWith(path + ".")) key = key.substring(path.length() + 1);
        int dot = key.indexOf('.');
        if (dot > 0) key = key.substring(0, dot);
        if (!key.isEmpty() && seen.add(key)) keys.add(key);
      }
    }
    return keys;
  }

  private static Map<String, String> buildIndex() {
    Map<String, String> index = new HashMap<>();
    for (String npcKey : childKeys("")) {
      for (String id : childKeys(npcKey + "." + QUEST_NODE)) {
        String norm = normalizeId(id);
        String path = npcKey + "." + QUEST_NODE + "." + id;
        if (index.putIfAbsent(norm, path) != null) {
          Bukkit.getLogger().warning("[Quests] Duplicate quest id '" + id + "' under " + npcKey
            + " - quest ids must be unique across all NPCs. Ignoring this one.");
        }
      }
    }
    return index;
  }

  /** "John.quest.quest1" for quest id "quest1", or null if no such quest exists. */
  public static String questPath(String quest) {
    if (quest == null) return null;
    String key = normalizeId(quest);

    Map<String, String> index = questIndex;
    long now = System.currentTimeMillis();
    if (index == null || (!index.containsKey(key) && now - lastIndexBuild > INDEX_REBUILD_COOLDOWN_MS)) {
      index = buildIndex();
      questIndex = index;
      lastIndexBuild = now;
    }
    return index.get(key);
  }

  /** quests.<npc>.quest.<quest>.<field> (e.g. field "name"). Null if missing. */
  public static Object questOption(String quest, String field) {
    String root = questPath(quest);
    return root == null ? null : yamlGetter.getPathInDB("quests", root + "." + field);
  }

  /** Highest configured numbered step for a quest, or zero when it has no numbered steps. */
  public static int getTotalSteps(String quest) {
    String path = questPath(quest);
    return path == null ? 0 : highestStepNumber(childKeys(path + ".steps"));
  }

  static int highestStepNumber(Collection<String> stepKeys) {
    int highest = 0;
    if (stepKeys == null) return highest;

    for (String key : stepKeys) {
      try {
        highest = Math.max(highest, Integer.parseInt(key));
      } catch (NumberFormatException ignored) {
        // Ignore legacy keys such as "amount" and other non-step entries.
      }
    }
    return highest;
  }

  public static boolean shouldAskBeforeStart(String quest) {
    Object questSetting = questOption(quest, "ask-before-start");
    var config = yamlManager.getInstance().getFileConfig("config");
    boolean configuredDefault = config != null && config.getBoolean("quests.npc.ask-before-start", false);
    return resolveAskBeforeStart(questSetting, configuredDefault);
  }

  static boolean resolveAskBeforeStart(Object questSetting, boolean configuredDefault) {
    return questSetting == null ? configuredDefault : Boolean.parseBoolean(String.valueOf(questSetting));
  }

  /** Case/colour-insensitive lookup of the NPC's section in the quests file. */
  private static String findNpcKey(String npc) {
    if (npc == null) return null;
    String wanted = ChatColor.stripColor(npc).trim();
    for (String key : childKeys("")) {
      if (ChatColor.stripColor(key).trim().equalsIgnoreCase(wanted)) return key;
    }
    return null;
  }

  /** The quest ids an NPC offers, in the order they are handed out. */
  private static List<String> questsOf(String npcKey) {
    String base = npcKey + "." + QUEST_NODE;
    List<String> ids = childKeys(base);

    Map<String, Integer> rank = new HashMap<>();
    for (int i = 0; i < ids.size(); i++) {
      Object order = yamlGetter.getPathInDB("quests", base + "." + ids.get(i) + ".order");
      rank.put(ids.get(i), toInt(order, i + 1));
    }
    ids.sort(Comparator.comparingInt(rank::get)); // stable: ties keep file order
    return ids;
  }

  // ------------------------------------------------------------------
  // State helpers
  // ------------------------------------------------------------------

  /** ";quest1;quest2" -> ["quest1", "quest2"] (never contains empty strings). */
  private static List<String> readList(String key, Player p) {
    List<String> out = new ArrayList<>();
    String raw = getPlayerPDC(key, p);
    if (raw == null) return out;
    for (String s : raw.split(";")) {
      if (!s.isEmpty()) out.add(s);
    }
    return out;
  }

  private static void writeList(String key, Player p, List<String> list) {
    PDCHelper.setPlayerPDC(key, p, list.isEmpty() ? "" : ";" + String.join(";", list));
  }

  public static List<String> getActiveQuests(Player p) {
    List<String> active = readList("quests", p);
    Set<String> completed = new HashSet<>();
    for (String quest : getCompletedQuests(p)) {
      completed.add(normalizeId(quest));
    }

    if (active.removeIf(quest -> completed.contains(normalizeId(quest)))) {
      writeList("quests", p, active);
    }
    return active;
  }

  public static List<String> getCompletedQuests(Player p) {
    // lowercase on purpose: NamespacedKey rejects uppercase characters
    return readList("completed_quests", p);
  }

  static boolean hasCompletedPrerequisite(Object requiredQuest, Collection<String> completedQuests) {
    if (requiredQuest == null || requiredQuest.toString().isBlank()) return true;
    return isQuestCompleted(requiredQuest.toString(), completedQuests);
  }

  static boolean isQuestCompleted(String quest, Collection<String> completedQuests) {
    if (quest == null || quest.isBlank() || completedQuests == null) return false;

    String normalizedQuest = normalizeId(quest);
    for (String completedQuest : completedQuests) {
      if (completedQuest != null && normalizeId(completedQuest).equals(normalizedQuest)) return true;
    }
    return false;
  }

  public static boolean meetsQuestPrerequisite(Player p, String quest) {
    return hasCompletedPrerequisite(questOption(quest, "requires-quest"), getCompletedQuests(p));
  }

  private static void sendQuestPrerequisiteMessage(Player p, String quest) {
    Object requiredQuest = questOption(quest, "requires-quest");
    if (requiredQuest == null || requiredQuest.toString().isBlank()) return;

    String requiredName = requiredQuest.toString();
    Object configuredName = questOption(requiredName, "name");
    if (configuredName != null) requiredName = configuredName.toString();
    yamlGetter.sendMessage(p, "messages.quest.prerequisiteRequired",
      "&cYou need to complete &e%quest% &cfirst to start this quest.",
      Map.of("quest", requiredName));
  }

  /** Selected quest for tracking, falling back to the first active quest. */
  public static String getSelectedQuest(Player p) {
    List<String> active = getActiveQuests(p);
    if (active.isEmpty()) return null;

    String selected = getPlayerPDC(SELECTED_QUEST_KEY, p);
    if (selected != null) {
      String normalized = normalizeId(selected);
      if (active.contains(normalized)) return normalized;
    }
    return active.get(0);
  }

  /** Select an active quest and notify Skript that the tracked quest changed. */
  public static boolean selectQuest(Player p, String quest) {
    String normalized = normalizeId(quest);
    if (!getActiveQuests(p).contains(normalized)) return false;

    PDCHelper.setPlayerPDC(SELECTED_QUEST_KEY, p, normalized);
    Bukkit.getPluginManager().callEvent(new onQuestUpdate(p, normalized,
      stepLocation(normalized, getStep(p, normalized))));
    return true;
  }

  /** Remove an active quest and its progress. Returns false if it was not active. */
  public static boolean disbandQuest(Player p, String quest) {
    String normalized = normalizeId(quest);
    List<String> active = getActiveQuests(p);
    if (!active.remove(normalized)) return false;

    String selected = getSelectedQuest(p);
    writeList("quests", p, active);
    PDCHelper.setPlayerPDC(normalized + ".step", p, null);
    PDCHelper.setPlayerPDC(normalized + ".progress", p, null);

    if (normalized.equals(selected)) {
      if (active.isEmpty()) {
        PDCHelper.setPlayerPDC(SELECTED_QUEST_KEY, p, null);
        Bukkit.getPluginManager().callEvent(new onQuestUpdate(p, normalized, null));
      } else {
        selectQuest(p, active.get(0));
      }
    }
    return true;
  }

  /** Current step as a real int (0 if the player has no step stored). */
  public static int getStep(Player p, String quest) {
    return toInt(getPlayerPDC(quest + ".step", p), 0);
  }

  /** quests.<npc>.quest.<quest>.steps.<step>.<field> from the quests YAML (null if missing). */
  static Object stepOption(String quest, int step, String field) {
    return questOption(quest, "steps." + step + "." + field);
  }

  /**
   * ...steps.<step>.actions.<key> as a list.
   * YAML allows both "removeItems: STRING:10" and a "- STRING:10" list - both work.
   */
  private static List<Object> actionList(String quest, int step, String key) {
    Object value = stepOption(quest, step, "actions." + key);
    if (value == null) return List.of();
    if (value instanceof List<?> list) return new ArrayList<Object>(list);
    return List.of(value);
  }

  /** YAML numbers arrive as Integer, PDC values as String - handle both. */
  public static int toInt(Object o, int fallback) {
    if (o instanceof Number n) return n.intValue();
    if (o == null) return fallback;
    try {
      return Integer.parseInt(o.toString().trim());
    } catch (NumberFormatException e) {
      return fallback;
    }
  }

  static String color(String s) {
    return ChatColor.translateAlternateColorCodes('&', s);
  }

  /** Flip to false once quests behave. */
  static final boolean DEBUG = true;

  static void debug(String msg) {
    if (DEBUG) Bukkit.getLogger().info("[Quests] " + msg);
  }

  // ------------------------------------------------------------------
  // Start / progress / finish
  // ------------------------------------------------------------------

  public static boolean startQuest(Player p, String quest) {
    quest = normalizeId(quest);

    if (questPath(quest) == null) {
      Bukkit.getLogger().warning("[Quests] Tried to start unknown quest '" + quest + "'");
      return false;
    }

    List<String> active = getActiveQuests(p);
    if (active.contains(quest)) { // exact match, not substring ("quest1" vs "quest10")
      p.sendMessage(yamlGetter.getMessage("messages.error.questAlreadyStarted", null, true));
      return false;
    }

    if (!meetsQuestPrerequisite(p, quest)) {
      sendQuestPrerequisiteMessage(p, quest);
      return false;
    }

    active.add(quest);
    writeList("quests", p, active);
    String selected = getPlayerPDC(SELECTED_QUEST_KEY, p);
    if (selected == null || !active.contains(normalizeId(selected))) {
      PDCHelper.setPlayerPDC(SELECTED_QUEST_KEY, p, active.get(0));
    }
    PDCHelper.setPlayerPDC(quest + ".step", p, "1");
    PDCHelper.setPlayerPDC(quest + ".progress", p, "0");
    p.sendMessage(yamlGetter.getMessage("messages.info.quests.start", p, true));

    Bukkit.getPluginManager().callEvent(new onQuestStart(p, quest));
    return true;
  }

  /** Move to the next step, or finish the quest if that was the last one. */
  public static void advanceStep(Player p, String quest) {
    int next = getStep(p, quest) + 1;
    int total = getTotalSteps(quest);

    if (next > total) {
      finishedQuest(p, quest);
      return;
    }

    PDCHelper.setPlayerPDC(quest + ".step", p, String.valueOf(next));
    PDCHelper.setPlayerPDC(quest + ".progress", p, "0");

    Location loc = stepLocation(quest, next); // null if none
    Bukkit.getPluginManager().callEvent(new onQuestUpdate(p, quest, loc));
  }

  /** Used by kill / get steps. Advances the step once progress reaches "value". */
  public static void addProgress(Player p, String quest, int amount) {
    int step = getStep(p, quest);
    int required = toInt(stepOption(quest, step, "value"), 1);
    int progress = toInt(getPlayerPDC(quest + ".progress", p), 0) + amount;
    debug(quest + " step " + step + " progress " + progress + "/" + required);

    if (progress >= required) {
      advanceStep(p, quest);
    } else {
      PDCHelper.setPlayerPDC(quest + ".progress", p, String.valueOf(progress));

      // Refresh trackers / Skript on every kill or pickup, not only when the step changes
      Location loc = stepLocation(quest, step);
      Bukkit.getPluginManager().callEvent(new onQuestUpdate(p, quest, loc));
    }
  }

  public static void finishedQuest(Player p, String quest) {
    quest = normalizeId(quest);
    String selected = getSelectedQuest(p);
    p.sendMessage(yamlGetter.getMessage("messages.info.quests.completed", p, true));

    // "reward" (loot table name or list) or "rewards" - accept both.
    Object rewards = questOption(quest, "rewards");
    if (rewards == null) rewards = questOption(quest, "reward");

    if (rewards instanceof String table) {
      lootTableHelper.LootTableDrops drops = lootTableHelper.getLootTableDrops(table);
      for (ItemStack item : drops.items()) giveOrDrop(p, item);
      if (drops.xp() > 0) giveExperienceReward(p, drops.xp());
    } else if (rewards instanceof List<?> list) {
      for (Object entry : list) giveReward(p, entry.toString());
    }

    // The quest is no longer active, but remember that it was done.
    List<String> active = getActiveQuests(p);
    active.remove(quest);
    writeList("quests", p, active);

    List<String> done = getCompletedQuests(p);
    if (!isQuestCompleted(quest, done)) {
      done.add(quest);
      writeList("completed_quests", p, done);
    }

    // Always fire - even for quests without rewards.
    Bukkit.getPluginManager().callEvent(new onQuestComplete(p, quest));
    if (quest.equals(selected)) {
      if (active.isEmpty()) {
        PDCHelper.setPlayerPDC(SELECTED_QUEST_KEY, p, null);
      } else {
        selectQuest(p, active.get(0));
      }
    }
  }

  // ------------------------------------------------------------------
  // NPC interaction
  // ------------------------------------------------------------------

  private enum TalkResult {
    NO_MATCH, // this quest's current step has nothing to do with this NPC
    BLOCKED,  // it does, but the player is missing the required items
    STARTED   // dialogue is playing, the step will complete when it ends
  }

  /**
   * While an NPC is talking (and for a short moment after), further clicks are ignored.
   * This stops click spam and the main-hand/off-hand double interact event
   * from replaying the dialogue or starting things twice.
   */
  private static final long MIN_TALK_COOLDOWN_MS = 500;
  private static final Map<UUID, Long> talkLockUntil = new ConcurrentHashMap<>();

  private static boolean isTalkLocked(Player p) {
    Long until = talkLockUntil.get(p.getUniqueId());
    if (until == null) return false;
    if (System.currentTimeMillis() >= until) {
      talkLockUntil.remove(p.getUniqueId());
      return false;
    }
    return true;
  }

  private static void lockTalk(Player p, int dialogueTicks) {
    long until = System.currentTimeMillis() + dialogueTicks * 50L + MIN_TALK_COOLDOWN_MS;
    talkLockUntil.merge(p.getUniqueId(), until, Long::max);
  }

  private static void sendMissingItems(Player p) {
    p.sendMessage(yamlGetter.getMessage("messages.quest.missingItems", p, true));
  }

  public static void talkedNPC(Player p, String NPC) {
    if (isTalkLocked(p) || pendingQuestOffers.hasOffer(p.getUniqueId())) return;

    List<String> active = getActiveQuests(p);
    boolean blocked = false;

    for (String quest : active) {
      TalkResult result = handleTalkStep(p, quest, NPC);

      if (result == TalkResult.STARTED) return; // one conversation per click
      if (result == TalkResult.BLOCKED) blocked = true;
    }

    // This NPC belongs to an active quest, but the player isn't ready yet.
    if (blocked) {
      sendMissingItems(p);
      lockTalk(p, 0);
      return;
    }

    // Only look for new quests if this NPC wasn't part of an active one.
    tryNewQuest(active, p, NPC);
  }

  /**
   * If the quest's CURRENT step is a talkToNPC step for this NPC and the player has
   * the required items: play the dialogue, then (once it is over) take the items,
   * hand out the rewards and advance the quest.
   */
  private static TalkResult handleTalkStep(Player p, String quest, String npc) {
    int step = getStep(p, quest);
    Object type = stepOption(quest, step, "type");
    Object npcName = stepOption(quest, step, "NPCName");

    if (type == null || npcName == null) return TalkResult.NO_MATCH;
    if (!type.toString().equalsIgnoreCase("talkToNPC")) return TalkResult.NO_MATCH;
    if (!npc.equalsIgnoreCase(npcName.toString())) return TalkResult.NO_MATCH;

    // Nothing is consumed yet - this only checks, so a failed check leaves the quest untouched.
    if (!hasRequiredItems(p, quest, step)) {
      debug(quest + " step " + step + ": " + p.getName() + " is missing required items");
      return TalkResult.BLOCKED;
    }

    int talkDelay = toInt(yamlGetter.getConfig("quests.npc.talk.delay"), 20);
    int delay = 0;

    for (Object line : actionList(quest, step, "talk")) {
      String text = color(line.toString());
      if (delay == 0) {
        p.sendMessage(text);
      } else {
        Bukkit.getScheduler().runTaskLater(RPGCraft.getPlugin(), () -> p.sendMessage(text), delay);
      }
      delay += talkDelay;
    }

    lockTalk(p, delay);
    debug(quest + " step " + step + ": talking to " + npc + " (" + delay + " ticks of dialogue)");

    // Finish after the last line so "quest completed" never shows up mid-conversation.
    if (delay == 0) {
      completeTalkStep(p, quest, step);
    } else {
      Bukkit.getScheduler().runTaskLater(RPGCraft.getPlugin(), () -> completeTalkStep(p, quest, step), delay);
    }
    return TalkResult.STARTED;
  }

  /** Runs when the dialogue is over: re-check, take items, give items, advance. */
  private static void completeTalkStep(Player p, String quest, int step) {
    if (!p.isOnline()) return; // nothing was consumed, they can simply talk again later

    // Quest state could have changed while the NPC was talking.
    if (!getActiveQuests(p).contains(quest) || getStep(p, quest) != step) return;

    // The player may have dropped the items during the dialogue.
    if (!hasRequiredItems(p, quest, step) || !removeItems(p, quest, step)) {
      p.sendMessage(yamlGetter.getMessage("messages.quest.noLongerHaveItems", p, true));
      return;
    }

    for (Object raw : actionList(quest, step, "giveItems")) {
      giveReward(p, raw.toString());
    }

    advanceStep(p, quest); // moves on, or finishes the quest
  }

  /**
   * Returns the minimum player level required for a quest, or 0 if none is set.
   * Configured via: quests.<npc>.quest.<questId>.min-level
   */
  public static int getMinLevel(String quest) {
    Object val = questOption(quest, "min-level");
    return toInt(val, 0);
  }

  /**
   * Returns the quest-level default location, or null if not configured.
   * Configured via: quests.<npc>.quest.<questId>.location (world, x, y, z)
   * Steps without their own location inherit this one.
   */
  public static Location getQuestLocation(String quest) {
    String root = questPath(quest);
    if (root == null) return null;
    return parseLocationAt(root + ".location");
  }

  /**
   * Checks if the player meets the minimum level requirement for a quest.
   * Returns true if no level requirement is set or the player meets it.
   */
  public static boolean meetsLevelRequirement(Player p, String quest) {
    int minLevel = getMinLevel(quest);
    if (minLevel <= 0) return true;
    return PlayerLevel.getLevel(p) >= minLevel;
  }

  /**
   * Sends a random configured message to the player when they are below the required level.
   * Messages are configured in messages.yml under messages.quest.levelRequirementMessages.
   * Supports %required% and %playerLevel% placeholders.
   */
  static void sendLevelRequirementMessage(Player p, int requiredLevel) {
    List<String> messages = yamlManager.getInstance().getFileConfig("messages")
      .getStringList("messages.quest.levelRequirementMessages");

    if (messages.isEmpty()) {
      yamlGetter.sendMessage(p, "messages.quest.levelRequired",
        "&cYou need level %required% to start this quest!", Map.of("required", requiredLevel));
      return;
    }

    String message = messages.get((int) (Math.random() * messages.size()));
    yamlGetter.sendText(p, message, Map.of(
      "required", requiredLevel,
      "playerLevel", PlayerLevel.getLevel(p)
    ), null);
  }

  /**
   * Hands out the NPC's next quest.
   *
   * The NPC's quests are checked in order (quest1, quest2, ...):
   *  - completed            -> look at the next one
   *  - active               -> stop, the player is still busy with it (don't start the next one yet)
   *  - not started          -> start this one (if level requirement is met)
   *
   * So clicking an NPC after finishing quest1 starts quest2, and so on.
   */
  static void tryNewQuest(List<String> activeQuests, Player p, String NPC) {
    String npcKey = findNpcKey(NPC);
    if (npcKey == null) return; // this NPC has no quests

    List<String> done = getCompletedQuests(p);

    for (String id : questsOf(npcKey)) {
      String quest = normalizeId(id);

      if (isQuestCompleted(quest, done)) continue;
      if (activeQuests.contains(quest)) return;

      if (!meetsQuestPrerequisite(p, quest)) {
        sendQuestPrerequisiteMessage(p, quest);
        lockTalk(p, 0);
        return;
      }

      // Check level requirement before starting the quest
      if (!meetsLevelRequirement(p, quest)) {
        int minLevel = getMinLevel(quest);
        sendLevelRequirementMessage(p, minLevel);
        lockTalk(p, 0);
        return;
      }

      if (shouldAskBeforeStart(quest)) {
        sendQuestOffer(p, quest, NPC);
      } else {
        startOfferedQuest(p, quest, NPC);
      }
      return; // one new quest per click
    }
  }

  private static void sendQuestOffer(Player p, String quest, String npc) {
    UUID playerId = p.getUniqueId();
    QuestOfferRegistry.Offer offer = pendingQuestOffers.create(playerId, quest, npc);
    Bukkit.getScheduler().runTaskLater(RPGCraft.getPlugin(),
      () -> pendingQuestOffers.expire(playerId, offer), QUEST_OFFER_EXPIRY_TICKS);

    Object configuredName = questOption(quest, "name");
    String questName = configuredName == null ? quest : configuredName.toString();
    Component message = MM("&e" + npc + " &fwould like you to start &6" + questName + "&f. ")
      .append(MM("&a[Accept]").clickEvent(ClickEvent.runCommand(
        "/rpgcraft quests accept " + offer.token())))
      .append(MM(" &c[Deny]").clickEvent(ClickEvent.runCommand(
        "/rpgcraft quests deny " + offer.token())));
    p.sendMessage(message);
    lockTalk(p, 0);
  }

  /** Responds only to the player's current, one-time NPC quest offer. */
  public static void respondToQuestOffer(Player p, String action, String token) {
    if (!action.equalsIgnoreCase("accept") && !action.equalsIgnoreCase("deny")) return;

    UUID playerId = p.getUniqueId();
    QuestOfferRegistry.Offer offer = pendingQuestOffers.consume(playerId, token);
    if (offer == null) {
      p.sendMessage(MM("&cThat quest offer has expired, is no longer available, or was already answered."));
      return;
    }

    if (action.equalsIgnoreCase("deny")) {
      p.sendMessage(MM("&7You declined the quest offer."));
      return;
    }

    if (!isNextQuestOffer(p, offer)) {
      p.sendMessage(MM("&cThis quest offer is no longer available."));
      return;
    }
    if (!meetsLevelRequirement(p, offer.quest())) {
      sendLevelRequirementMessage(p, getMinLevel(offer.quest()));
      return;
    }

    startOfferedQuest(p, offer.quest(), offer.npc());
  }

  private static boolean isNextQuestOffer(Player p, QuestOfferRegistry.Offer offer) {
    String npcKey = findNpcKey(offer.npc());
    if (npcKey == null || questPath(offer.quest()) == null) return false;

    List<String> completed = getCompletedQuests(p);
    List<String> active = getActiveQuests(p);
    for (String id : questsOf(npcKey)) {
      String quest = normalizeId(id);
      if (isQuestCompleted(quest, completed)) continue;
      if (active.contains(quest)) return false;
      return quest.equals(offer.quest());
    }
    return false;
  }

  private static void startOfferedQuest(Player p, String quest, String npc) {
    String normalizedQuest = normalizeId(quest);
    if (getActiveQuests(p).contains(normalizedQuest)) return;

    if (!startQuest(p, quest)) return;
    if (!getActiveQuests(p).contains(normalizedQuest)) return;
    lockTalk(p, 0);

    // The quest giver usually opens with a talkToNPC step 1: play it right away,
    // so accepting the offer (or starting immediately) also gives the intro dialogue.
    if (handleTalkStep(p, quest, npc) == TalkResult.BLOCKED) {
      sendMissingItems(p);
    }
  }

  // ------------------------------------------------------------------
  // Inventory checks
  // ------------------------------------------------------------------

  /**
   * Counts matching items across all storage slots.
   * Works with items spread across multiple stacks and custom item metadata.
   */
  private static int countMatching(Player p, String itemId) {
    return QuestItemInventory.countMatching(p.getInventory().getStorageContents(),
      item -> questEvents.matchesQuestItem(item, itemId));
  }

  /**
   * Removes the requested amount across multiple slots.
   * Returns true only if the full amount was removed.
   */
  private static boolean removeMatching(Player p, String itemId, int amount) {
    ItemStack[] contents = p.getInventory().getStorageContents();
    if (!QuestItemInventory.removeMatching(contents,
      item -> questEvents.matchesQuestItem(item, itemId), amount)) return false;
    p.getInventory().setStorageContents(contents);
    return true;
  }

  /**
   * Can this step's removeItems be paid?
   * If the step consumes items, the "get" steps right before it must also still be
   * satisfied - so a player can't collect the items, drop them, and still hand in.
   * Steps without removeItems have nothing to verify.
   */
  private static boolean hasRequiredItems(Player p, String quest, int step) {
    List<Object> toRemove = actionList(quest, step, "removeItems");
    if (toRemove.isEmpty()) return true;

    // The items this step will consume.
    for (Object raw : toRemove) {
      Entry e = Entry.parse(raw);
      if (countMatching(p, e.id()) < e.amount()) {
        return false;
      }
    }

    // Consecutive "get" steps directly before this one.
    for (int previous = step - 1; previous >= 1; previous--) {
      Object type = stepOption(quest, previous, "type");

      if (type == null || !type.toString().equalsIgnoreCase("get")) {
        break;
      }

      Object itemId = stepOption(quest, previous, "item");
      int required = toInt(stepOption(quest, previous, "value"), 1);

      if (itemId == null) return false;

      if (countMatching(p, itemId.toString()) < required) {
        return false;
      }
    }

    return true;
  }

  /** Takes every removeItems entry of the step. False if any of them can't be paid. */
  private static boolean removeItems(Player p, String quest, int step) {
    for (Object raw : actionList(quest, step, "removeItems")) {
      Entry e = Entry.parse(raw);
      if (!removeMatching(p, e.id(), e.amount())) {
        Bukkit.getLogger().warning(
          "[Quests] Could not remove " + e.amount() + "x " + e.id()
            + " for " + p.getName() + " in quest " + quest + " step " + step
        );
        return false;
      }
    }
    return true;
  }

  // ------------------------------------------------------------------
  // Items / rewards
  // ------------------------------------------------------------------

  /** "DIAMOND:5", "myCustomItem:2", "money:100" - amount defaults to 1. */
  private record Entry(String id, int amount) {
    static Entry parse(Object raw) {
      String[] parts = raw.toString().replace("[", "").replace("]", "").trim().split(":");
      int amount = 1;
      if (parts.length > 1) {
        try {
          amount = Math.max(1, Integer.parseInt(parts[1].trim()));
        } catch (NumberFormatException ignored) { }
      }
      return new Entry(parts[0].trim(), amount);
    }
  }

  /** Vanilla material (case-insensitive) or custom item. Always returns a fresh copy. */
  private static ItemStack buildStack(String id, int amount) {
    Material mat = Material.matchMaterial(id);
    if (mat != null) return new ItemStack(mat, amount);

    ItemStack custom = yamlManager.getItem(id);
    if (custom == null) return null;

    ItemStack copy = custom.clone(); // never mutate the registered template
    copy.setAmount(amount);
    return copy;
  }

  static void giveReward(Player p, String raw) {
    Entry e = Entry.parse(raw);

    if (e.id().equalsIgnoreCase("money")) { // check this first
      addMoney(p, e.amount());
      p.sendMessage(MM(yamlManager.getInstance().getFileConfig("messages").getString("messages.quest.rewardMoney", "").replace("%amount%", NumberUtils.formatForDisplay(e.amount()))));
      return;
    }

    if (isExperienceReward(e.id())) {
      giveExperienceReward(p, e.amount());
      return;
    }

    ItemStack stack = buildStack(e.id(), e.amount());
    if (stack == null) {
      Bukkit.getLogger().warning("[Quests] Unknown reward '" + e.id() + "'");
      return;
    }
    giveOrDrop(p, stack);
  }

  static boolean isExperienceReward(String id) {
    return id != null && id.equalsIgnoreCase("xp");
  }

  private static void giveExperienceReward(Player p, int amount) {
    if (amount <= 0) return;
    PlayerLevel.addRewardXP(p, amount);
    yamlGetter.sendMessage(p, "messages.quest.rewardXP", "&aYou received &e%amount% XP&a!",
      Map.of("amount", String.valueOf(amount)));
  }

  /** addItem returns what didn't fit - drop it instead of silently losing it. */
  static void giveOrDrop(Player p, ItemStack item) {
    ItemStack itemToUnlock = item.clone();
    Map<Integer, ItemStack> leftover = p.getInventory().addItem(item);
    CustomItemRecipeUnlocks.discoverIfInInventory(p, itemToUnlock);
    Stats.refreshNextTick(p); //update stats
    for (ItemStack rest : leftover.values()) {
      p.getWorld().dropItemNaturally(p.getLocation(), rest);
    }
  }

  // ------------------------------------------------------------------
  // Locations
  // ------------------------------------------------------------------

  /** The location of a quest step, or null if the step has none / it is incomplete.
   *
   * If the step does not define its own location, falls back to the quest-level
   * default location (quests.<npc>.quest.<questId>.location).
   */
  public static Location stepLocation(String quest, int step) {
    String root = questPath(quest);
    if (root == null) return null;

    // Try step-specific location first
    Location stepLoc = parseLocationAt(root + ".steps." + step + ".location");
    if (stepLoc != null) return stepLoc;

    // Fall back to quest-level default location
    return parseLocationAt(root + ".location");
  }

  /**
   * Accepts the old style "quest1.steps.2.location" as well as a full path
   * "John.quest.quest1.steps.2.location". Returns null if incomplete.
   */
  static Location parseLocation(String path) {
    int dot = path.indexOf('.');
    String root = dot > 0 ? questPath(path.substring(0, dot)) : null;
    return parseLocationAt(root != null ? root + path.substring(dot) : path);
  }

  private static Location parseLocationAt(String fullPath) {
    Object world = yamlGetter.getPathInDB("quests", fullPath + ".world");
    Double x = num(yamlGetter.getPathInDB("quests", fullPath + ".x"));
    Double y = num(yamlGetter.getPathInDB("quests", fullPath + ".y"));
    Double z = num(yamlGetter.getPathInDB("quests", fullPath + ".z"));
    if (world == null || x == null || y == null || z == null) return null;

    World w = Bukkit.getWorld(world.toString());
    if (w == null) return null;
    return new Location(w, x, y, z);
  }

  private static Double num(Object o) {
    return o instanceof Number n ? Double.valueOf(n.doubleValue()) : null;
  }
}
