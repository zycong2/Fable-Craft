package io.RPGCraft.FableCraft;

import ch.njol.skript.Skript;
import ch.njol.skript.lang.Effect;
import ch.njol.skript.lang.Expression;
import ch.njol.skript.lang.util.SimpleEvent;
import io.RPGCraft.FableCraft.Tasks.Actionbar;
import io.RPGCraft.FableCraft.Tasks.Sidebar;
import io.RPGCraft.FableCraft.Utils.ChatInputManager;
import io.RPGCraft.FableCraft.Utils.ColorUtils;
import io.RPGCraft.FableCraft.Utils.GUI.GUIListener;
import io.RPGCraft.FableCraft.Utils.Placeholders.PlaceholderAPI.DefensePlaceholder;
import io.RPGCraft.FableCraft.Utils.Placeholders.PlaceholderAPI.ManaPlaceholder;
import io.RPGCraft.FableCraft.Utils.Placeholders.PlaceholdersRegistry;
import io.RPGCraft.FableCraft.Utils.SkillProgression;
import io.RPGCraft.FableCraft.Utils.commandHelper.CommandManager;
import io.RPGCraft.FableCraft.Utils.money.BankManager;
import io.RPGCraft.FableCraft.Utils.money.ShopManager;
import io.RPGCraft.FableCraft.Utils.skript.onAchievementUnlock;
import io.RPGCraft.FableCraft.Utils.skript.EffAddCoins;
import io.RPGCraft.FableCraft.Utils.skript.EffAddSkillXP;
import io.RPGCraft.FableCraft.Utils.skript.EffGiveCustomItem;
import io.RPGCraft.FableCraft.Utils.skript.EffRemoveCoins;
import io.RPGCraft.FableCraft.Utils.skript.EffSetStat;
import io.RPGCraft.FableCraft.Utils.skript.ExprPlayerCoins;
import io.RPGCraft.FableCraft.Utils.skript.ExprPlayerLevel;
import io.RPGCraft.FableCraft.Utils.skript.ExprPlayerParty;
import io.RPGCraft.FableCraft.Utils.skript.ExprPlayerStat;
import io.RPGCraft.FableCraft.Utils.skript.ExprSkillXP;
import io.RPGCraft.FableCraft.Utils.skript.customItem;
import io.RPGCraft.FableCraft.Utils.skript.customMob;
import io.RPGCraft.FableCraft.Utils.skript.onMoneyChange;
import io.RPGCraft.FableCraft.Utils.skript.onPartyJoin;
import io.RPGCraft.FableCraft.Utils.skript.onPartyLeave;
import io.RPGCraft.FableCraft.Utils.skript.onPlayerLevelUp;
import io.RPGCraft.FableCraft.Utils.skript.onQuestComplete;
import io.RPGCraft.FableCraft.Utils.skript.onQuestStart;
import io.RPGCraft.FableCraft.Utils.skript.onQuestUpdate;
import io.RPGCraft.FableCraft.Utils.skript.onSkillXPGain;
import io.RPGCraft.FableCraft.commands.NPC.NPChandler.TypeHandler;
import io.RPGCraft.FableCraft.commands.NPC.NPChandler.setPDC;
import io.RPGCraft.FableCraft.commands.playerCommands.StatsCommand;
import io.RPGCraft.FableCraft.commands.buildHelper;
import io.RPGCraft.FableCraft.commands.LootTableEditor;
import io.RPGCraft.FableCraft.commands.ShopEditor;
import io.RPGCraft.FableCraft.commands.SpellEditor;
import io.RPGCraft.FableCraft.commands.mobs.mobs;
import io.RPGCraft.FableCraft.commands.mobs.mobsEditor;
import io.RPGCraft.FableCraft.commands.quest.questEvents;
import io.RPGCraft.FableCraft.core.Achievements;
import io.RPGCraft.FableCraft.core.ConfigMenu;
import io.RPGCraft.FableCraft.core.CustomEnchantments;
import io.RPGCraft.FableCraft.core.CraftingStations;
import io.RPGCraft.FableCraft.core.InventoryManager;
import io.RPGCraft.FableCraft.core.MobSkillManager;
import io.RPGCraft.FableCraft.core.PartyManager;
import io.RPGCraft.FableCraft.core.QuestWaypointManager;
import io.RPGCraft.FableCraft.core.SpellManager;
import io.RPGCraft.FableCraft.core.Helpers.lootTableHelper;
import io.RPGCraft.FableCraft.core.Integrations.BetterHudIntegration;
import io.RPGCraft.FableCraft.core.MainGUI;
import io.RPGCraft.FableCraft.core.PlayerLevel.PlayerLevel;
import io.RPGCraft.FableCraft.core.Stats.Stats;
import io.RPGCraft.FableCraft.core.YAML.yamlManager;
import io.RPGCraft.FableCraft.listeners.*;
import io.RPGCraft.FableCraft.listeners.Chat.Chat;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.skriptlang.skript.addon.SkriptAddon;
import org.skriptlang.skript.bukkit.lang.eventvalue.EventValue;
import org.skriptlang.skript.bukkit.lang.eventvalue.EventValueRegistry;
import org.skriptlang.skript.bukkit.registration.BukkitSyntaxInfos;
import org.skriptlang.skript.registration.DefaultSyntaxInfos;
import org.skriptlang.skript.registration.SyntaxInfo;
import org.skriptlang.skript.registration.SyntaxRegistry;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitScheduler;

import java.sql.Connection;
import java.util.*;

import static io.RPGCraft.FableCraft.core.Helpers.PDCHelper.getPlayerPDC;

public final class RPGCraft extends JavaPlugin {
  private static RPGCraft instance;

  public static boolean IsLuckperms = false;
  public static boolean IsCitizen = false;
  public static boolean IsPlaceholderAPI = false;
  public static boolean IsBetterHud = false;

  public static List<String> itemStats = List.of("AttackDamage", "Health", "Regeneration", "Mana", "ManaRegeneration", "Defense", "MovementSpeed");
  public static List<LivingEntity> customMobs = new java.util.ArrayList<>(List.of());
  public static List<String> spawns = new java.util.ArrayList<>(List.of());

  public static List<String> yamlFiles = List.of("config", "data", "messages", "format", "advancements");
  public static List<String> DBFolders = List.of("itemDB", "mobDB", "lootTables", "skills", "quests", "abilities", "shops", "enchantments", "craftingStations", "mobSkills", "spells");
  public static Map<String, List<YamlConfiguration>> DBFileConfiguration = new HashMap<>();
  public static Map<YamlConfiguration, String> DBFilePath = new HashMap<>();
  public static Map<String, YamlConfiguration> ItemDB = new HashMap<>();
  public static List<YamlConfiguration> fileConfigurationList = new java.util.ArrayList<>(List.of());

  public static Plugin getPlugin() { return Bukkit.getServer().getPluginManager().getPlugin("RPGCraft"); }

  @Override
  public void onEnable() {
    if (!yamlManager.getInstance().loadData()) { //don't ever put code in the line before this one otherwise you WILL get errors
      Bukkit.getLogger().severe("Failed to load config!");
    }

    IsCitizen = doesPluginExist("Citizens");
    IsBetterHud = doesPluginExist("BetterHud");
    if (IsBetterHud) {
      BetterHudIntegration.initialize();
    }

    if (yamlManager.getInstance().getFileConfig("config").getBoolean("items.removeDefaultRecipes")) {Bukkit.clearRecipes();} else {Bukkit.resetRecipes();}
    CustomEnchantments customEnchantments = new CustomEnchantments();
    customEnchantments.init();
    yamlManager.getInstance().getCustomItems();
    mobs.reloadSpawns();
    setPDC.initializeNPCs();
    MobSkillManager.loadSkills();

    new PlaceholdersRegistry().init();
    PartyManager.getInstance().init();
    InventoryManager.getInstance().init();
    new CraftingStations().init();
    Achievements.loadAdvancements(this);

    CommandManager commandManager = new CommandManager();
    this.getCommand("RPGCraft").setTabCompleter(commandManager);
    this.getCommand("RPGCraft").setExecutor(commandManager);

    getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
      StatsCommand.commands().stream()
        .filter(command -> command.getName().equals("setStat"))
        .forEach(event.registrar()::register));

    QuestWaypointManager questWaypointManager = new QuestWaypointManager(this);
    questWaypointManager.initialize();
    registerListeners(
      Sidebar.getInstance(),
      new mainListeners(),
      new buildHelper(),
      new mobs(),
      new skills(),
      new lootTableHelper(),
      new Chat(),
      new TypeHandler(),
      new questEvents(),
      questWaypointManager,
      new Stats(),
      new ChatInputManager(),
      new GUIListener(),
      new mobsEditor(),
      new LootTableEditor(),
      new ShopEditor(),
      new SpellEditor(),
      new buildingBreaking(),
      new abilities(),
      new MainGUI(),
      new SkillProgression(),
      new PlayerLevel(),
      new CustomItemUpdateListener(this),
      new CustomItemRecipeUnlockListener(),
      new BankManager(),
      new Achievements(),
      PartyManager.getInstance(),
      InventoryManager.getInstance(),
      customEnchantments,
      new CraftingStations(),
      new ConfigMenu(),
      new MobSkillManager(),
      new SpellManager()
    );

    try{
      DatabaseManager.createDBFile("player-info");
      Connection c1 = DatabaseManager.getDBConnection("player-info");
      DatabaseManager.createTable(c1, "player_stats",
        "uuid TEXT PRIMARY KEY, " +
          "data TEXT," +
        "skills TEXT");
      getServer().getLogger().info("&aSuccessfully created/loaded the Player Stats's Data");
      getServer().getLogger().info("&aSuccessfully created/loaded the Plugin's Database files");
    }catch (Exception e){
      getPlugin().getComponentLogger().warn(MM("&e&iUnable to create database file &4"));
      e.printStackTrace();
    }

    BukkitScheduler scheduler = this.getServer().getScheduler();
    scheduler.scheduleSyncRepeatingTask(this, Actionbar.getActionInstance(), 20L, 20L);
    scheduler.scheduleSyncRepeatingTask(this, Sidebar.getInstance(), 20L, 20L);
    scheduler.scheduleSyncRepeatingTask(this, () -> {
      for (Player p : Bukkit.getOnlinePlayers()) {
        if (p.isDead()) continue; // never touch dead players
        try {
          List<org.bukkit.metadata.MetadataValue> healthMeta = p.getMetadata("currentHealth");
          List<org.bukkit.metadata.MetadataValue> manaMeta = p.getMetadata("currentMana");
          if (healthMeta.isEmpty() || manaMeta.isEmpty()) continue;

          double maxHealth = Double.parseDouble(getPlayerPDC("Health", p));
          double maxMana = Double.parseDouble(getPlayerPDC("Mana", p));
          double currentHealth = healthMeta.getFirst().asDouble();
          double currentMana = manaMeta.getFirst().asDouble();

          if (currentHealth < maxHealth) {
            double amount = Double.parseDouble(getPlayerPDC("Regeneration", p));
            currentHealth = Math.min(maxHealth, currentHealth + 20.0 / maxHealth * amount);
            p.setMetadata("currentHealth", new FixedMetadataValue(RPGCraft.getPlugin(), currentHealth));
            if (currentHealth <= 0) {
              p.setHealth(0);
            } else {
              p.setHealth(Math.min(20.0, 20.0 / maxHealth * currentHealth));
            }
          } else if (currentHealth > maxHealth) {
            p.setMetadata("currentHealth", new FixedMetadataValue(RPGCraft.getPlugin(), maxHealth));
          }

          if (currentMana < maxMana) {
            double amount = Double.parseDouble(getPlayerPDC("ManaRegeneration", p));
            currentMana = Math.min(maxMana, currentMana + 20.0 / maxMana * amount);
            p.setMetadata("currentMana", new FixedMetadataValue(RPGCraft.getPlugin(), currentMana));
          } else if (currentMana > maxMana) {
            p.setMetadata("currentMana", new FixedMetadataValue(RPGCraft.getPlugin(), maxMana));
          }
        } catch (NumberFormatException | NullPointerException | java.util.NoSuchElementException ignored) {}
      }
    }, 20L, 20L);

    //Skript support - only register if Skript is loaded
    if (doesPluginExist("Skript")) {
      try {
        registerSkriptSupport();
      } catch (Exception e) {
        getLogger().warning("Failed to register Skript events (Skript may not be fully loaded yet).");
      }
    } else {
      getLogger().info("Skript not found, skipping Skript integration.");
    }


    ShopManager.register();



    RPGCraft.wait(5, new BukkitRunnable() {
      @Override
      public void run() {
        if (doesPluginExist("LuckPerms")) {
          IsLuckperms = true;
        }
        if (doesPluginExist("Citizens")) {
          IsCitizen = true;
        }
        if (doesPluginExist("PlaceholderAPI")) {
          IsPlaceholderAPI = true;
          new DefensePlaceholder().register();
          new ManaPlaceholder().register();
        }
      }
    });
  }

  @SuppressWarnings("removal")
  private void registerSkriptSupport() {
    SkriptAddon addon = Skript.registerAddon(this);
    SyntaxRegistry syntaxRegistry = addon.syntaxRegistry();

    registerSkriptEvent(syntaxRegistry, "quest start", onQuestStart.class);
    registerSkriptEvent(syntaxRegistry, "quest complete", onQuestComplete.class);
    registerSkriptEvent(syntaxRegistry, "quest update", onQuestUpdate.class);
    registerSkriptEvent(syntaxRegistry, "achievement unlock", onAchievementUnlock.class);
    registerSkriptEvent(syntaxRegistry, "player level up", onPlayerLevelUp.class);
    registerSkriptEvent(syntaxRegistry, "party join", onPartyJoin.class);
    registerSkriptEvent(syntaxRegistry, "party leave", onPartyLeave.class);
    registerSkriptEvent(syntaxRegistry, "money change", onMoneyChange.class);
    registerSkriptEvent(syntaxRegistry, "skill XP gain", onSkillXPGain.class);

    EventValueRegistry eventValues = addon.registry(EventValueRegistry.class);
    eventValues.register(EventValue.simple(onQuestStart.class, Player.class, onQuestStart::getPlayer));
    eventValues.register(EventValue.simple(onQuestStart.class, String.class, onQuestStart::getContextString));
    eventValues.register(EventValue.simple(onQuestComplete.class, Player.class, onQuestComplete::getPlayer));
    eventValues.register(EventValue.simple(onQuestComplete.class, String.class, onQuestComplete::getContextString));
    eventValues.register(EventValue.simple(onQuestUpdate.class, Player.class, onQuestUpdate::getPlayer));
    eventValues.register(EventValue.simple(onQuestUpdate.class, String.class, onQuestUpdate::getContextString));
    eventValues.register(EventValue.simple(onQuestUpdate.class, Location.class, onQuestUpdate::getLocation));
    eventValues.register(EventValue.simple(onAchievementUnlock.class, Player.class, onAchievementUnlock::getPlayer));
    eventValues.register(EventValue.simple(onAchievementUnlock.class, String.class, onAchievementUnlock::getAchievementId));
    eventValues.register(EventValue.simple(onPlayerLevelUp.class, Player.class, onPlayerLevelUp::getPlayer));
    eventValues.register(EventValue.simple(onPartyJoin.class, Player.class, onPartyJoin::getPlayer));
    eventValues.register(EventValue.simple(onPartyLeave.class, Player.class, onPartyLeave::getPlayer));
    eventValues.register(EventValue.simple(onMoneyChange.class, Player.class, onMoneyChange::getPlayer));
    eventValues.register(EventValue.simple(onSkillXPGain.class, Player.class, onSkillXPGain::getPlayer));
    eventValues.register(EventValue.simple(onSkillXPGain.class, String.class, onSkillXPGain::getSkillName));

    registerSkriptEffect(addon, EffAddCoins.class,
      "add %number% to (player's coins|the player's money)");
    registerSkriptEffect(addon, EffRemoveCoins.class,
      "remove %number% from (player's coins|the player's money)");
    registerSkriptEffect(addon, EffSetStat.class,
      "set stat %string% of %player% to %number%");
    registerSkriptEffect(addon, EffAddSkillXP.class,
      "add %number% to (player's|the player's) skill XP %string%");
    registerSkriptEffect(addon, EffGiveCustomItem.class,
      "give custom item %string% to %player%");
    registerSkriptEffect(addon, customMob.class,
      "spawn custom mob %string% at %location%");

    registerSkriptExpression(addon, ExprPlayerCoins.class, Number.class,
      "(player's coins|the player's money)", "player's coins", "the player's money");
    registerSkriptExpression(addon, ExprPlayerLevel.class, Number.class,
      "(player's level|the player's level)");
    registerSkriptExpression(addon, ExprPlayerStat.class, Number.class,
      "(player's stat|the player's stat) %string%");
    registerSkriptExpression(addon, ExprPlayerParty.class, String.class,
      "(player's party|the player's party)");
    registerSkriptExpression(addon, ExprSkillXP.class, Number.class,
      "(player's skill XP|the player's skill XP) %string%");
    registerSkriptExpression(addon, customItem.class, ItemStack.class,
      "custom item %string%");
  }

  private static void registerSkriptEvent(
    SyntaxRegistry syntaxRegistry,
    String name,
    Class<? extends org.bukkit.event.Event> eventClass
  ) {
    syntaxRegistry.register(BukkitSyntaxInfos.Event.KEY,
      BukkitSyntaxInfos.Event.builder(SimpleEvent.class, name)
        .supplier(SimpleEvent::new)
        .addEvent(eventClass)
        .addPattern(name)
        .build());
  }

  private static <E extends Effect> void registerSkriptEffect(
    SkriptAddon addon,
    Class<E> effectClass,
    String pattern
  ) {
    addon.syntaxRegistry().register(SyntaxRegistry.EFFECT,
      SyntaxInfo.builder(effectClass).addPattern(pattern).build());
  }

  private static <E extends Expression<R>, R> void registerSkriptExpression(
    SkriptAddon addon,
    Class<E> expressionClass,
    Class<R> returnType,
    String... patterns
  ) {
    DefaultSyntaxInfos.Expression<E, R> syntaxInfo =
      DefaultSyntaxInfos.Expression.builder(expressionClass, returnType)
        .priority(SyntaxInfo.SIMPLE)
        .addPatterns(patterns)
        .build();
    addon.syntaxRegistry().register(SyntaxRegistry.EXPRESSION, syntaxInfo);
  }

  private void registerListeners(Listener... l) {
    Arrays.asList(l).forEach(I-> getServer().getPluginManager().registerEvents(I, this));
  }

  public void onDisable() {
    QuestWaypointManager.shutdown();
    yamlManager.getInstance().setOption("data", "customMobs", customMobs);
    if (!yamlManager.getInstance().saveData()) {
      Bukkit.getLogger().severe("Failed to save data!");
    } else {
      Bukkit.getLogger().info("Saved data.");
    }
    buildingBreaking.restorePendingBlocks();
    Achievements.unregisterAdvancements(this);
  }

  public static ItemStack createGuiItem(Material material, String name, String... lore) {
    ItemStack item = new ItemStack(material, 1);
    ItemMeta meta = item.getItemMeta();
    meta.displayName(MM(name));
    meta.lore(MM(Arrays.asList(lore)));
    item.setItemMeta(meta);
    return item;
  }

  @Deprecated
  public static ItemStack createGuiHead(Player p, String name, String... lore) {
    ItemStack item = new ItemStack(Material.PLAYER_HEAD, 1);
    SkullMeta skullMeta = (SkullMeta) item.getItemMeta();
    skullMeta.displayName(MM(name));
    skullMeta.lore(MM(Arrays.asList(lore)));
    skullMeta.setOwningPlayer(p);
    item.setItemMeta(skullMeta);
    return item;
  }

  public boolean doesPluginExist(String pluginName) {
    Plugin plugin = Bukkit.getServer().getPluginManager().getPlugin(pluginName);
    return plugin != null && plugin.isEnabled();
  }

  public Plugin getPluginInstance(String pluginName) {
    Plugin instance = Bukkit.getServer().getPluginManager().getPlugin(pluginName);
    if(instance != null && instance.isEnabled()) {
      return instance;
    } else {
      Bukkit.getLogger().warning(pluginName + " is not enabled or does not exist!");
      return null;
    }
  }

  public static String Colorize(String input) {
    return ColorUtils.colorize(input, '&');
  }
  public static List<String> Colorize(List<String> input) {
    return input.stream().map(RPGCraft::Colorize).toList();
  }

  public static Component MM(String input){
    return ColorUtils.convertToComponent(input);
  }
  public static List<Component> MM(Collection<String> input) {
    return input.stream().map(RPGCraft::MM).toList();
  }

  public static String deMM(Component input){
    return MiniMessage.miniMessage().serialize(input);
  }
  public static Collection<String> deMM(Collection<Component> input){
    return input.stream().map(RPGCraft::deMM).toList();
  }

  public static String plaintext(Component input){return PlainTextComponentSerializer.plainText().serialize(input);}
  public static Collection<String> plaintext(Collection<Component> input){return input.stream().map(RPGCraft::plaintext).toList();}

  public static void wait(int ticks, Runnable task) {
    new BukkitRunnable() {
      @Override
      public void run() {
        task.run();
      }
    }.runTaskLater(RPGCraft.getPlugin(), ticks);
  }
}
