package com.arber.pvmtools;

import com.google.inject.Provides;
import java.awt.Canvas;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumSet;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.FontID;
import net.runelite.api.GameState;
import net.runelite.api.GameObject;
import net.runelite.api.InventoryID;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemID;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Player;
import net.runelite.api.Renderable;
import net.runelite.api.Scene;
import net.runelite.api.Skill;
import net.runelite.api.SoundEffectVolume;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.VarPlayer;
import net.runelite.api.WidgetNode;
import net.runelite.api.WorldType;
import net.runelite.api.coords.WorldArea;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GraphicChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ItemDespawned;
import net.runelite.api.events.ItemQuantityChanged;
import net.runelite.api.events.ItemSpawned;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.PostClientTick;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.widgets.ComponentID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.callback.Hooks;
import net.runelite.client.Notifier;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.FlashNotification;
import net.runelite.client.config.Notification;
import net.runelite.client.config.NotificationSound;
import net.runelite.client.config.RequestFocusType;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ClientShutdown;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.events.ServerNpcLoot;
import net.runelite.client.externalplugins.ExternalPluginManager;
import net.runelite.client.externalplugins.PluginHubManifest;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.game.ItemStats;
import net.runelite.client.game.ItemVariationMapping;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDependency;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.slayer.SlayerPlugin;
import net.runelite.client.plugins.slayer.SlayerPluginService;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.infobox.InfoBoxManager;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.QuantityFormatter;
import net.runelite.client.util.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import static net.runelite.client.util.RSTimeUnit.GAME_TICKS;

@PluginDescriptor(
	name = "PvM Toolkit",
	configName = PvmToolsConfig.GROUP,
	description = "Combat potion timers, drop reminders, Slayer history, and a persistent PvM statistics panel.",
	tags = {"pvm", "combat", "slayer", "potions", "timers", "prayer", "inventory", "superior", "cannon", "clock", "loot", "drops", "stats"},
	enabledByDefault = true
)
@PluginDependency(SlayerPlugin.class)
public class PvmToolsPlugin extends Plugin
{
	private static final Logger log = LoggerFactory.getLogger(PvmToolsPlugin.class);
	private static final int FLASH_COUNT = 3;
	private static final int MAX_WARNING_ALPHA = 255;
	private static final int POISON_TICK_LENGTH = 30;
	private static final int OVERLOAD_TICK_LENGTH = 25;
	private static final int ANTIFIRE_TICK_LENGTH = 30;
	private static final int SUPER_ANTIFIRE_TICK_LENGTH = 20;
	private static final int REGULAR_ANTIFIRE_TICKS = 600;
	private static final int REGULAR_SUPER_ANTIFIRE_TICKS = 300;
	private static final int INVENTORY_SIZE = 28;
	private static final int CANNON_STATE_PLACED = 4;
	private static final int COLLECTION_LOG_POPUP_WIDGET = 660;
	private static final int COLLECTION_LOG_POPUP_SCRIPT = 3343;
	private static final int COLLECTION_LOG_POPUP_LAYER = 3;
	private static final int COLLECTION_LOG_POPUP_RESIZED_CHILD = 13;
	private static final int COLLECTION_LOG_POPUP_FIXED_CHILD = 43;
	private static final int COLLECTION_LOG_POPUP_CONTENT_CHILD = 1;
	private static final int NPC_DROP_TICK_WINDOW = 8;
	private static final int NPC_DROP_DISTANCE = 8;
	private static final int PENDING_PICKUP_TICK_WINDOW = 50;
	private static final int PICKUP_REACH_TILES = 1;
	private static final int DESPAWN_TIMER_TOLERANCE_TICKS = 2;
	private static final int OWN_DROP_SPAWN_TICKS = 2;
	private static final int OWN_DROP_DISTANCE = 2;
	private static final int UNTIMED_DROP_LIFETIME_TICKS = 600;
	private static final int PENDING_SERVER_LOOT_TICK_WINDOW = 200;
	private static final int PENDING_SERVER_LOOT_MAX_DISTANCE = 32;
	private static final int ACTIVE_COMBAT_SOURCE_TICK_WINDOW = 200;
	static final String NO_CANNON_TEXT = "No cannon";
	static final String ITEM_NAME_LOADING_TEXT = "Loading...";
	private static final String COMBAT_LOOT_EXCLUSIONS_KEY = "combatLootExclusionsV1";
	private static final int DIRECT_CURRENCY_LOOT_TICK_WINDOW = 3;
	private static final String SUPERIOR_SPAWN_CHAT_MESSAGE = "A superior foe has appeared...";
	private static final int SUPERIOR_SPAWN_CONFIRMATION_TICKS = 3;
	private static final int COMBAT_WARNING_GRACE_TICKS = 16;
	private static final int CANNON_PICKUP_SUPPRESS_TICKS = 6;
	private static final int UPDATE_SCROLL_READY_TICKS = 2;
	private static final int SLAYER_TASK_COMPLETION_CONFIRM_TICKS = 5;
	private static final int SLAYER_TASK_LAST_DROP_TICKS = 12;
	private static final int SLAYER_TASK_LAST_LOOT_TICKS = 200;
	private static final long SLAYER_TASK_INACTIVITY_TIMEOUT_MILLIS = Duration.ofMinutes(2).toMillis();
	private static final long SLAYER_TASK_CHECKPOINT_INTERVAL_MILLIS = Duration.ofSeconds(45).toMillis();
	// Logout, hop, account switch, shutdown and client close all force a flush, so this only bounds a crash.
	private static final long STATS_PERSISTENCE_CHECKPOINT_INTERVAL_MILLIS = Duration.ofSeconds(30).toMillis();
	private static final long TRACKER_PERSISTENCE_CHECKPOINT_INTERVAL_MILLIS = Duration.ofSeconds(30).toMillis();
	private static final long STATS_PANEL_REFRESH_INTERVAL_MILLIS = 500L;
	private static final int ITEM_NAME_LOAD_ATTEMPTS = 20;
	private static final long CANNON_ESTIMATE_WINDOW_MILLIS = Duration.ofMinutes(5).toMillis();
	private static final long MIN_CANNON_ESTIMATE_WINDOW_MILLIS = Duration.ofSeconds(20).toMillis();
	private static final String SAVED_LOOT_TRACKER_KEY = "savedLootTrackerValue";
	private static final String SAVED_SUPPLY_COST_TRACKER_KEY = "savedSupplyCostTrackerValue";
	private static final String SAVED_SUPPLY_COST_BREAKDOWN_KEY = "savedSupplyCostTrackerBreakdown";
	private static final String SAVED_COMBAT_XP_TRACKER_KEY = "savedCombatXpTrackerValuesV2";
	private static final String SAVED_SLAYER_XP_TRACKER_KEY = "savedSlayerXpTrackerValueV2";
	private static final String COLLAPSED_PANEL_CARDS_KEY = "collapsedPanelCards";
	private static final String SAVED_STATS_DAY_KEY = "savedStatsDayV1";
	private static final String SAVED_STATS_WEEK_KEY = "savedStatsWeekV1";
	private static final String SAVED_STATS_MONTH_KEY = "savedStatsMonthV1";
	private static final String SAVED_STATS_YEAR_KEY = "savedStatsYearV1";
	private static final String SAVED_STATS_ALL_TIME_KEY = "savedStatsAllTimeV1";
	private static final String SAVED_CURRENT_SLAYER_TASK_KEY = "savedCurrentSlayerTaskV1";
	private static final String SAVED_SLAYER_TASK_HISTORY_KEY = "savedSlayerTaskHistoryV1";
	private static final String TRACKER_DEFAULTS_INITIALIZED_KEY = "trackerDefaultsInitializedV1";
	private static final String SEEN_UPDATE_SCROLL_VERSION_KEY = "seenUpdateScrollVersionV3";
	private static final String LEGACY_TRADE_CLOCK_KEY = "tradeButtonClock";
	private static final String LEGACY_DROP_TIMER_MODE_KEY = "groundItemLifetimeMode";
	private static final String DROP_TIMER_MINIMUM_KEY = "groundItemLifetimeThreshold";
	private static final String DROP_TIMER_MINIMUM_MIGRATED_KEY = "dropTimerMinimumMigratedV1";
	private static final int LEGACY_DROP_TIMER_MINIMUM_DEFAULT = 10_000;
	private static final String TASK_HISTORY_ENTRY_SEPARATOR = "\n";
	private static final String TASK_HISTORY_ENTRY_SEPARATOR_PATTERN = "\\R";
	private static final String TASK_STATE_SEPARATOR = "\t";
	private static final String TOOLKIT_UI_COORDINATION_GROUP = "arberToolkitUi";
	private static final String TOOLKIT_UI_OWNER_KEY = "activeOwner";
	private static final String TOOLKIT_UI_OWNER_TICK_KEY = "activeOwnerTick";
	private static final String TOOLKIT_UI_LAST_TOGGLE_TICK_KEY = "lastToggleTick";
	private static final String TOOLKIT_UI_SESSION_KEY = "activeSession";
	private static final String TOOLKIT_UI_OWNER_SOURCE_KEY = "ownerSource";
	private static final String TOOLKIT_UI_PVM_CHAT_TABS_DISABLED_KEY = "pvmChatTabsDisabled";
	private static final String TOOLKIT_UI_SKILLING_CHAT_TABS_DISABLED_KEY = "skillingChatTabsDisabled";
	private static final String TOOLKIT_UI_OWNER_LEASE_UNTIL_KEY = "ownerLeaseUntilMillis";
	private static final String TOOLKIT_UI_SESSION_PROPERTY = "arber.toolkit.ui.session";
	private static final String TOOLKIT_UI_OWNER_PVM = "PVM";
	private static final String TOOLKIT_UI_OWNER_SKILLING = "SKILLING";
	private static final String TOOLKIT_UI_SOURCE_ACTIVITY = "ACTIVITY";
	private static final String TOOLKIT_UI_SOURCE_MANUAL = "MANUAL";
	private static final long TOOLKIT_UI_ACTIVITY_LEASE_MILLIS = Duration.ofSeconds(30).toMillis();
	private static final long TOOLKIT_UI_LEASE_RENEW_WINDOW_MILLIS = Duration.ofSeconds(10).toMillis();
	private static final long TOOLKIT_UI_ACTIVITY_CHECK_INTERVAL_MILLIS = Duration.ofSeconds(1).toMillis();
	private static final String[] PVM_PLUGIN_CLASS_NAMES = {
		"com.arber.pvmtools.PvmToolsPlugin",
		"com.arber.prayerpottimer.CombatPotionTimersPlugin"
	};
	private static final String SKILLING_PLUGIN_CLASS_NAME = "com.arber.skillingtoolkit.SkillingToolkitPlugin";
	private static final int LOOT_TRACKER_COLOR = 0x00FF00;
	private static final int SUPPLY_TRACKER_COLOR = 0xFF4040;
	private static final int COMBAT_XP_TRACKER_COLOR = 0xFFFF00;
	private static final int SLAYER_XP_TRACKER_COLOR = 0x40E0FF;
	private static final int DEFAULT_CHAT_TAB_COLOR = 0xFFFFFF;
	private static final int CHAT_TAB_VALUE_Y_OFFSET = 0;
	private static final int CHAT_TAB_LABEL_Y_OFFSET = 10;
	private static final int CHAT_TAB_TRACKER_TEXT_HEIGHT = 14;
	private static final int CHAT_TAB_LABEL_COLOR = 0xC8BFA7;
	private static final int STATS_NAVIGATION_PRIORITY = 0;
	private static final int STATS_NAVIGATION_ICON_SIZE = 24;
	private static final int CHAT_ONSETUPCHANGE_SCRIPT = 113;
	private static final int REDRAW_CHAT_BUTTONS_SCRIPT = 178;
	private static final int CHATBOX_INIT_SCRIPT = 925;
	// Only what is new in this version. Notes from earlier versions are removed, not kept.
	private static final String[] UPDATE_SCROLL_NOTES = {
		"Reward chests are tracked: the three raids, Barrows, the Lunar Chest and the Fortis Colosseum.",
		"New Raid & Chest Log: chests, supplies, profit per chest and unique rewards.",
		"Loot from the last kill of a Slayer task now counts on the task.",
		"Profit and XP per hour on the task card and in the Slayer log.",
		"Potion doses are priced correctly, and a potion drunk just before a fight counts on it.",
		"Serpentine helm scales are counted.",
		"Click a section title to fold it away. Copy summary copies a card for Discord.",
		"Fixed loot miscounts when you drop an item, spam Take or leave drops behind."
	};
	private static final int[] CHAT_TAB_TRACKER_SLOT_COMPONENTS = {
		ComponentID.CHATBOX_TAB_CLAN,
		ComponentID.CHATBOX_TAB_CHANNEL,
		ComponentID.CHATBOX_TAB_PRIVATE,
		ComponentID.CHATBOX_TAB_PUBLIC,
		ComponentID.CHATBOX_TAB_GAME
	};
	private static final String[] CHAT_TAB_TRACKER_SLOT_NAMES = {
		"clan",
		"channel",
		"private",
		"public",
		"game"
	};
	static final Skill[] COMBAT_TRACKER_SKILLS = {
		Skill.ATTACK,
		Skill.STRENGTH,
		Skill.DEFENCE,
		Skill.RANGED,
		Skill.MAGIC,
		Skill.HITPOINTS
	};
	private static final Notification SOUND_ONLY_NOTIFICATION = Notification.ON
		.withInitialized(true)
		.withOverride(true)
		.withTray(false)
		.withRequestFocus(RequestFocusType.OFF)
		.withSound(NotificationSound.CUSTOM)
		.withVolume(100)
		.withGameMessage(false)
		.withFlash(FlashNotification.DISABLED)
		.withSendWhenFocused(true);
	private static final Notification VALUABLE_DROP_SOUND_NOTIFICATION = Notification.ON
		.withInitialized(true)
		.withOverride(true)
		.withTray(false)
		.withRequestFocus(RequestFocusType.OFF)
		.withSound(NotificationSound.NATIVE)
		.withVolume(100)
		.withGameMessage(false)
		.withFlash(FlashNotification.DISABLED)
		.withSendWhenFocused(true);
	private static final DateTimeFormatter TRADE_CLOCK_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
	@Inject
	private Client client;

	@Inject
	private PvmToolsConfig config;

	@Inject
	private SlayerPluginService slayerPluginService;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ItemManager itemManager;

	@Inject
	private InfoBoxManager infoBoxManager;

	@Inject
	private ClientThread clientThread;

	@Inject
	private PluginManager pluginManager;

	@Inject
	private Hooks hooks;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private CombatPotionWarningOverlay warningOverlay;

	@Inject
	private GroundItemHighlightOverlay groundItemHighlightOverlay;

	@Inject
	private GroundItemLifetimeTextOverlay groundItemLifetimeTextOverlay;

	@Inject
	private SaturatedHeartInventoryOverlay saturatedHeartInventoryOverlay;

	@Inject
	private PvmToolsUpdatePanel updatePanel;

	@Inject
	private Notifier notifier;

	@Inject
	private ClientToolbar clientToolbar;

	private final Map<CombatPotionTimerType, CombatPotionTimerInfoBox> timers = new EnumMap<>(CombatPotionTimerType.class);
	private final Hooks.RenderableDrawListener drawListener = this::shouldDrawRenderable;
	private final Map<Integer, Map<Widget, PvmChatTabWidgetState>> chatTabOriginalStates = new HashMap<>();
	private GroundItemVisibilityFilter groundItemVisibilityFilter;
	private int groundItemVisibilityFilterTick = -1;
	private final Map<Integer, Widget> chatTabRoots = new HashMap<>();
	private final List<ChatTabTrackerType> activeChatTabTrackerOrder = new ArrayList<>();
	private final List<NpcDeathDropSource> recentNpcDeaths = new ArrayList<>();
	private final List<PendingGroundItemPickup> pendingGroundItemPickups = new ArrayList<>();
	private final List<PendingNpcLootSource> pendingNpcLootSources = new ArrayList<>();
	private final List<PendingDirectCurrencyGain> pendingDirectCurrencyGains = new ArrayList<>();
	private final Map<GroundItemKey, Integer> npcDropQuantities = new HashMap<>();
	private final Map<GroundItemKey, NpcDeathDropSource> npcDropSources = new HashMap<>();
	private final Map<GroundItemKey, Integer> npcDropExpiryTicks = new HashMap<>();
	private final Map<GroundItemKey, Integer> ownDroppedQuantities = new HashMap<>();
	private final Map<GroundItemKey, Integer> ownDroppedTicks = new HashMap<>();
	private final Map<Integer, Integer> ownDropClickTicks = new HashMap<>();
	// Item id to {tick, quantity} of what appeared on the ground near the player.
	private final Map<Integer, int[]> recentGroundSpawns = new HashMap<>();
	private final Map<Integer, Integer> inventoryItemCounts = new HashMap<>();
	private final Set<String> excludedCombatLootItems = new HashSet<>();
	private PvmSupplyIgnoreList ignoredSupplyItems = PvmSupplyIgnoreList.empty();
	private final Set<GroundItemKey> valuableDropAlertKeys = new HashSet<>();
	private final Map<Integer, String> itemDisplayNames = new ConcurrentHashMap<>();
	private final Set<Integer> pendingItemDisplayNames = ConcurrentHashMap.newKeySet();
	private final EnumMap<Skill, Integer> lastSkillExperience = new EnumMap<>(Skill.class);
	private int xpTrackerInitializationTicks;
	private final EnumMap<Skill, Long> combatXpGainedBySkill = new EnumMap<>(Skill.class);
	private final EnumMap<PvmToolsStatsPeriod, PvmToolsStats> statsByPeriod = new EnumMap<>(PvmToolsStatsPeriod.class);
	private final PvmStatsPersistenceCheckpoint statsPersistenceCheckpoint = new PvmStatsPersistenceCheckpoint();
	private final Map<Integer, Long> lootItemUnitValueCache = new HashMap<>();
	private final Map<Integer, Long> supplyItemUnitValueCache = new HashMap<>();
	private int itemValueCacheTick = Integer.MIN_VALUE;
	private List<Tile> cachedGroundItemTiles = Collections.emptyList();
	private Scene cachedGroundItemScene;
	private int cachedGroundItemPlane = -1;
	private int cachedGroundItemTick = Integer.MIN_VALUE;
	private final Deque<PvmTaskHistoryEntry> taskHistory = new ArrayDeque<>();
	private final Deque<CannonballUsageSample> cannonballUsageSamples = new ArrayDeque<>();
	private final SlayerTaskPersistenceCheckpoint slayerTaskPersistenceCheckpoint =
		new SlayerTaskPersistenceCheckpoint();

	private int nextPoisonTick = -1;
	private int nextOverloadRefreshTick = -1;
	private int nextAntifireTick = -1;
	private int nextSuperAntifireTick = -1;
	private int lastAntifireTicks = -1;
	private int lastSuperAntifireTicks = -1;
	private long estimatedPrayerEndTimeMillis;
	private int lastPrayerLevel = -1;
	private int lastPrayerBonus = Integer.MIN_VALUE;
	private int lastPrayerDrainEffect = -1;
	private boolean prayerCountdownActive;
	private boolean prayerExpirySoundTriggered;
	private boolean inventoryItemCountsInitialized;
	private NPC pendingSuperiorSpawn;
	private int pendingSuperiorSpawnTick = -1;
	private int superiorSpawnMessageTick = -1;
	private String activeCombatLootSourceName = "";
	private int activeCombatLootSourceLevel;
	private int activeCombatLootSourceTick = -1;
	private long flashSequenceStartMillis = -1L;
	private boolean flashSequenceOneShot;
	private long valuableDropFlashSequenceStartMillis = -1L;
	private WidgetNode warningPopupWidgetNode;
	private boolean antiVenomPlusActive;
	private CombatPotionTimerType antifireType;
	private CombatPotionTimerType superAntifireType;
	private InventorySpacesInfoBox inventorySpacesInfoBox;
	private int lastInventorySignature = Integer.MIN_VALUE;
	private volatile boolean started;
	/** Immediate latch used while ConfigChanged is still queued on the client thread. */
	private volatile boolean chatTabOverridesSuppressed;
	private int toolkitUiGeneration;
	/** Client-thread half of the last shutDown, until it has run. */
	private volatile Runnable pendingShutdownCleanup;
	private int lastToolkitOwnerCheckTick = Integer.MIN_VALUE;
	private final PvmPanelRefreshCheckpoint statsPanelRefreshCheckpoint = new PvmPanelRefreshCheckpoint();
	private long lastToolkitActivityCheckMillis;
	private volatile boolean updateScrollVisible;
	private volatile boolean updateScrollDisplayScheduled;
	private int updateScrollReadyTicks;
	private int updateScrollGeneration;
	private String pluginVersion;
	private boolean inventoryFullWarningTriggered;
	private boolean hitpointsThresholdWarningTriggered;
	private boolean prayerThresholdWarningTriggered;
	private boolean hitpointsAudioWarningTriggered;
	private boolean prayerAudioWarningTriggered;
	private boolean cannonPlaced;
	private boolean cannonEmptyWarningTriggered;
	private boolean cannonRepairWarningTriggered;
	private boolean cannonNeedsRepair;
	private int cannonballsLeft;
	private int pendingCannonEmptyWarningTick = -1;
	private int cannonPickupSuppressUntilTick = -1;
	private WorldArea cannonPosition;
	private int loadedCannonballItemId = ItemID.STEEL_CANNONBALL;
	private int cannonLoadTick = -1;
	private int removedCannonballItemId = -1;
	private int removedCannonballTick = -1;
	private long npcLootValue;
	private long supplyCostValue;
	private long deathFeesValue;
	private boolean flushingDeathFeePayments;
	private final PvmDeathFeeTracker deathFeeTracker = new PvmDeathFeeTracker(this::recordDeathFee);
	private long potionSupplyCostValue;
	private long foodSupplyCostValue;
	private long cannonballSupplyCostValue;
	private long runeSupplyCostValue;
	private long ammoSupplyCostValue;
	private long zulrahScaleSupplyCostValue;
	private long potionSupplyDoseCount;
	private long foodSupplyCount;
	private long cannonballSupplyCount;
	private long runeSupplyCount;
	private long ammoSupplyCount;
	private long zulrahScaleSupplyCount;
	private long trackerPersistenceLastMillis;
	private boolean lootTrackerPersistenceDirty;
	private boolean supplyTrackerPersistenceDirty;
	private boolean combatXpTrackerPersistenceDirty;
	private boolean slayerXpTrackerPersistenceDirty;
	private long slayerXpGained;
	private String currentSlayerTaskName = "";
	private String currentSlayerTaskLocation = "";
	private final Set<String> currentSlayerTaskTargetNames = new HashSet<>();
	private boolean raidChestRecorded;
	private final List<PrefightPotion> prefightPotions = new ArrayList<>();
	private Set<String> collapsedPanelCards;
	private boolean lastLoadingIntoInstance;
	private String lastRaidChestName = "";
	private long lastRaidChestMillis;
	private boolean slayerTaskCompletionMessageSeen;
	private int currentSlayerTaskAmount;
	private int currentSlayerTaskInitialAmount;
	private long currentSlayerTaskStartMillis;
	private long currentSlayerTaskElapsedMillis;
	private long currentSlayerTaskActiveSinceMillis;
	private long currentSlayerTaskLastActivityMillis;
	private long currentSlayerTaskLootValue;
	private long currentSlayerTaskSupplyCostValue;
	private long currentSlayerTaskCombatXp;
	private long currentSlayerTaskSlayerXp;
	private long currentSlayerTaskPotionDoseCount;
	private long currentSlayerTaskFoodCount;
	private long currentSlayerTaskCannonballCount;
	private long currentSlayerTaskRuneCount;
	private long currentSlayerTaskAmmoCount;
	private long currentSlayerTaskZulrahScaleCount;
	private boolean slayerTaskObservedActive;
	private int pendingSlayerTaskCompletionTicks;
	// Tick the task was completed on while its last loot is still on the ground, else -1.
	private int slayerTaskCompletedTick = -1;
	private boolean trackerValuesLoaded;
	private PvmAccountPersistence accountPersistence;
	private long accountPersistenceGeneration;
	private PvmToolsStatsPanel statsPanel;
	private NavigationButton statsNavigationButton;
	private int lastCombatActivityTick = Integer.MIN_VALUE;
	private int lastCombatXpTick = Integer.MIN_VALUE;
	private PvmSupplyUsageTracker supplyUsageTracker;
	private final PvmConsumableUsageTracker consumableUsageTracker = new PvmConsumableUsageTracker();
	private final EnumSet<CombatPotionTimerType> warningTriggered = EnumSet.noneOf(CombatPotionTimerType.class);
	private final EnumSet<CombatPotionTimerType> potionExpirySoundTriggered = EnumSet.noneOf(CombatPotionTimerType.class);

	@Provides
	PvmToolsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(PvmToolsConfig.class);
	}

	private void addStatsNavigation()
	{
		if (statsNavigationButton != null)
		{
			return;
		}

		statsPanel = new PvmToolsStatsPanel(this);
		BufferedImage icon = loadNavigationIcon();
		statsNavigationButton = NavigationButton.builder()
				.tooltip("PvM Toolkit Stats")
			.icon(icon)
			.panel(statsPanel)
			.priority(STATS_NAVIGATION_PRIORITY)
			.build();
		clientToolbar.addNavigation(statsNavigationButton);
		if (isDeveloperMode())
		{
			SwingUtilities.invokeLater(() -> clientToolbar.openPanel(statsNavigationButton));
		}
	}

	private void removeStatsNavigation()
	{
		if (statsNavigationButton != null)
		{
			clientToolbar.removeNavigation(statsNavigationButton);
			statsNavigationButton = null;
		}

		statsPanel = null;
	}

	private BufferedImage loadNavigationIcon()
	{
		try
		{
			BufferedImage icon = ImageUtil.loadImageResource(PvmToolsPlugin.class, "/com/arber/pvmtools/icon.png");
			if (icon == null)
			{
				icon = ImageUtil.loadImageResource(PvmToolsPlugin.class, "/icon.png");
			}

			if (icon != null)
			{
				return ImageUtil.resizeImage(icon, STATS_NAVIGATION_ICON_SIZE, STATS_NAVIGATION_ICON_SIZE, true);
			}
		}
		catch (RuntimeException ignored)
		{
			// Missing resources should never prevent the plugin itself from starting.
		}

		return itemManager.getImage(ItemID.COINS_995);
	}

	private boolean isDeveloperMode()
	{
		return System.getProperty("sun.java.command", "").contains("--developer-mode");
	}

	private void updateUpdateScroll()
	{
		String version = getPluginVersion();
		String seenVersion = configManager.getConfiguration(
			PvmToolsConfig.GROUP,
			SEEN_UPDATE_SCROLL_VERSION_KEY);
		if (!shouldShowUpdateScroll(version, seenVersion, config.dontShowUpdateScroll()))
		{
			return;
		}

		if (!isUpdateScrollWorldReady())
		{
			updateScrollReadyTicks = 0;
			return;
		}

		if (updateScrollVisible || updateScrollDisplayScheduled)
		{
			return;
		}

		updateScrollReadyTicks++;
		if (updateScrollReadyTicks < UPDATE_SCROLL_READY_TICKS)
		{
			return;
		}

		showUpdateScroll();
	}

	static boolean shouldShowUpdateScroll(String currentVersion, String seenVersion, boolean dontShowUpdates)
	{
		return !dontShowUpdates
			&& currentVersion != null
			&& !currentVersion.equals(seenVersion);
	}

	private boolean isUpdateScrollWorldReady()
	{
		if (!started || !isLoggedIn() || client.getLocalPlayer() == null || client.getCanvas() == null)
		{
			return false;
		}

		return !isClickToPlayScreenVisible();
	}

	private boolean isClickToPlayScreenVisible()
	{
		Widget clickToPlayRoot = client.getWidget(InterfaceID.WELCOME_SCREEN, 0);
		return clickToPlayRoot != null
			&& !clickToPlayRoot.isHidden()
			&& clickToPlayRoot.getWidth() > 0
			&& clickToPlayRoot.getHeight() > 0;
	}

	private void showUpdateScroll()
	{
		Canvas canvas = client.getCanvas();
		if (canvas == null)
		{
			return;
		}

		String version = getPluginVersion();
		int generation = ++updateScrollGeneration;
		updateScrollDisplayScheduled = true;
		SwingUtilities.invokeLater(() ->
		{
			if (!started || generation != updateScrollGeneration)
			{
				updateScrollDisplayScheduled = false;
				return;
			}

			boolean shown = updatePanel.showPanel(
				canvas,
				version,
				UPDATE_SCROLL_NOTES,
				() -> dismissUpdateScroll(version),
				() -> disableUpdateScroll(version));
			updateScrollVisible = shown;
			updateScrollDisplayScheduled = false;
			if (!shown)
			{
				updateScrollReadyTicks = 0;
			}
		});
	}

	private void dismissUpdateScroll(String version)
	{
		updateScrollVisible = false;
		updateScrollReadyTicks = 0;
		configManager.setConfiguration(
			PvmToolsConfig.GROUP,
			SEEN_UPDATE_SCROLL_VERSION_KEY,
			version);
	}

	private void disableUpdateScroll(String version)
	{
		configManager.setConfiguration(
			PvmToolsConfig.GROUP,
			"dontShowUpdateScroll",
			true);
		dismissUpdateScroll(version);
	}

	private void migrateUpdateScrollSetting()
	{
		String oldValue = configManager.getConfiguration(
			PvmToolsConfig.GROUP,
			"showUpdateScroll");
		String newValue = configManager.getConfiguration(
			PvmToolsConfig.GROUP,
			"dontShowUpdateScroll");
		if (oldValue != null && newValue == null)
		{
			configManager.setConfiguration(
				PvmToolsConfig.GROUP,
				"dontShowUpdateScroll",
				!Boolean.parseBoolean(oldValue));
		}

		configManager.unsetConfiguration(
			PvmToolsConfig.GROUP,
			"showUpdateScroll");
	}

	private void migratePriceSourceSettings()
	{
		if (configManager.getConfiguration(PvmToolsConfig.GROUP, "supplyPriceSource") != null)
		{
			return;
		}

		ToolkitMarketPriceSource supplySource = config.priceSource() == ToolkitPriceSource.RUNELITE
			? ToolkitMarketPriceSource.RUNELITE
			: ToolkitMarketPriceSource.GE_GUIDE;
		configManager.setConfiguration(PvmToolsConfig.GROUP, "supplyPriceSource", supplySource);
	}

	// "Automatic Trade clock" is gone: a clock that was switched off becomes a normal Trade tab.
	private void migrateTradeClockSetting()
	{
		String tradeClock = configManager.getConfiguration(PvmToolsConfig.GROUP, LEGACY_TRADE_CLOCK_KEY);
		if (tradeClock == null)
		{
			return;
		}

		if (!Boolean.parseBoolean(tradeClock) && config.tradeChatTabDisplay() == ChatTabDisplay.AUTOMATIC)
		{
			configManager.setConfiguration(PvmToolsConfig.GROUP, "tradeChatTabDisplay", ChatTabDisplay.VANILLA);
		}
		configManager.unsetConfiguration(PvmToolsConfig.GROUP, LEGACY_TRADE_CLOCK_KEY);
	}

	// "Drop timer mode" is gone: a minimum of 0 now means every visible drop.
	private void migrateDropTimerMinimum()
	{
		if (configManager.getConfiguration(PvmToolsConfig.GROUP, DROP_TIMER_MINIMUM_MIGRATED_KEY) != null)
		{
			return;
		}

		String mode = configManager.getConfiguration(PvmToolsConfig.GROUP, LEGACY_DROP_TIMER_MODE_KEY);
		if (mode == null || "ALL_VISIBLE".equals(mode))
		{
			configManager.setConfiguration(PvmToolsConfig.GROUP, DROP_TIMER_MINIMUM_KEY, 0);
		}
		else if (configManager.getConfiguration(PvmToolsConfig.GROUP, DROP_TIMER_MINIMUM_KEY) == null)
		{
			// The value threshold mode was on with the old default, which is no longer the default.
			configManager.setConfiguration(
				PvmToolsConfig.GROUP, DROP_TIMER_MINIMUM_KEY, LEGACY_DROP_TIMER_MINIMUM_DEFAULT);
		}
		configManager.unsetConfiguration(PvmToolsConfig.GROUP, LEGACY_DROP_TIMER_MODE_KEY);
		configManager.setConfiguration(PvmToolsConfig.GROUP, DROP_TIMER_MINIMUM_MIGRATED_KEY, true);
	}

	private void hideUpdateScroll()
	{
		updateScrollGeneration++;
		updateScrollVisible = false;
		updateScrollDisplayScheduled = false;
		if (updatePanel != null)
		{
			updatePanel.hidePanel();
		}
	}

	private String getPluginVersion()
	{
		if (pluginVersion != null)
		{
			return pluginVersion;
		}

		try (InputStream stream = PvmToolsPlugin.class.getResourceAsStream("plugin.properties"))
		{
			if (stream != null)
			{
				Properties properties = new Properties();
				properties.load(stream);
				String resourceVersion = properties.getProperty("version");
				if (resourceVersion != null && !resourceVersion.isBlank())
				{
					pluginVersion = resourceVersion;
					return pluginVersion;
				}
			}
		}
		catch (IOException exception)
		{
			log.debug("Unable to read the bundled PvM Toolkit version", exception);
		}

		PluginHubManifest.DisplayData displayData =
			ExternalPluginManager.getDisplayData(PvmToolsPlugin.class);
		if (displayData != null
			&& displayData.getVersion() != null
			&& !displayData.getVersion().isBlank())
		{
			pluginVersion = displayData.getVersion();
			return pluginVersion;
		}

		pluginVersion = "dev";
		return pluginVersion;
	}

	@Override
	protected void startUp()
	{
		try
		{
			// A restart can beat the client thread to the previous shutDown's save and state reset.
			Runnable shutdownCleanup = pendingShutdownCleanup;
			if (shutdownCleanup != null)
			{
				shutdownCleanup.run();
				pendingShutdownCleanup = null;
			}
			started = true;
			// The latch is otherwise left at its old value when the setting changed while the plugin was off.
			chatTabOverridesSuppressed = !config.chatTabOverridesEnabled();
			setSharedChatTabSuppression(chatTabOverridesSuppressed);
			trackerPersistenceLastMillis = System.currentTimeMillis();
			supplyUsageTracker = new PvmSupplyUsageTracker(client, itemManager, this::recordTrackedSupplyUsage);
			toolkitUiGeneration++;
			updateScrollVisible = false;
			updateScrollDisplayScheduled = false;
			updateScrollReadyTicks = 0;
			updateScrollGeneration++;
			slayerTaskObservedActive = false;
			pendingSlayerTaskCompletionTicks = 0;
			slayerTaskCompletedTick = -1;
			clearPluginInfoBoxes();
			hooks.registerRenderableDrawListener(drawListener);
			overlayManager.remove(warningOverlay);
			overlayManager.add(warningOverlay);
			overlayManager.remove(groundItemHighlightOverlay);
			overlayManager.add(groundItemHighlightOverlay);
			overlayManager.remove(groundItemLifetimeTextOverlay);
			overlayManager.add(groundItemLifetimeTextOverlay);
			overlayManager.remove(saturatedHeartInventoryOverlay);
			overlayManager.add(saturatedHeartInventoryOverlay);
			resetFamilyState();
			initializeTrackerDefaults();
			accountPersistence = new PvmAccountPersistence(configManager);
			loadTrackerValues();
			loadStatsValues();
			beginXpTrackerInitialization();
			loadCombatLootExclusions();
			reloadIgnoredSupplyItems();
			loadCurrentSlayerTaskState();
			loadSlayerTaskHistory();
			migratePriceSourceSettings();
			migrateUpdateScrollSetting();
			migrateTradeClockSetting();
			migrateDropTimerMinimum();
			addStatsNavigation();
			initializeClientStateLater();
		}
		catch (RuntimeException exception)
		{
			shutDown();
			throw exception;
		}
	}

	private void initializeTrackerDefaults()
	{
		if (config.trackerDefaultsInitialized())
		{
			return;
		}

		configManager.setConfiguration(PvmToolsConfig.GROUP, "trackerMode", TrackerPersistenceMode.FOREVER);
		configManager.setConfiguration(PvmToolsConfig.GROUP, TRACKER_DEFAULTS_INITIALIZED_KEY, true);
	}

	@Override
	protected void shutDown()
	{
		started = false;
		runShutdownStep("publish disabled chat tab status", () -> setSharedChatTabSuppression(true));
		runShutdownStep("hide the update scroll", this::hideUpdateScroll);
		runShutdownStep("unregister the render listener", () -> hooks.unregisterRenderableDrawListener(drawListener));
		runShutdownStep("remove the warning overlay", () -> overlayManager.remove(warningOverlay));
		runShutdownStep("remove the ground item highlight overlay", () -> overlayManager.remove(groundItemHighlightOverlay));
		runShutdownStep("remove the ground item timer overlay", () -> overlayManager.remove(groundItemLifetimeTextOverlay));
		runShutdownStep("remove the Saturated Heart inventory overlay", () -> overlayManager.remove(saturatedHeartInventoryOverlay));
		runShutdownStep("close the warning popup", this::closeWarningPopupInterface);
		runShutdownStep("remove the side panel", this::removeStatsNavigation);
		runShutdownStep("remove plugin infoboxes", this::clearPluginInfoBoxes);
		runShutdownStep("clear item name caches", () ->
		{
			itemDisplayNames.clear();
			pendingItemDisplayNames.clear();
		});
		runShutdownStep("finish on the client thread", this::finishShutdownOnClientThreadLater);
	}

	// shutDown runs on the Swing thread while the client thread may still be changing this state.
	private void saveAndClearStateAfterShutdown()
	{
		runShutdownStep("save the current Slayer task", this::saveTrackedProgress);
		runShutdownStep("reset ground item timers", () -> groundItemLifetimeTextOverlay.reset());
		runShutdownStep("clear timers", this::clearTimers);
		runShutdownStep("remove the inventory infobox", this::removeInventoryInfoBox);
		runShutdownStep("clear NPC drop tracking", this::clearNpcDropTracking);
		runShutdownStep("reset supply usage tracking", () ->
		{
			if (supplyUsageTracker != null)
			{
				supplyUsageTracker.reset();
			}
		});
		runShutdownStep("reset runtime state", this::resetFamilyState);
	}

	private void runShutdownStep(String description, Runnable step)
	{
		try
		{
			step.run();
		}
		catch (RuntimeException exception)
		{
			log.warn("Unable to {} while stopping PvM Toolkit", description, exception);
		}
	}

	private void initializeClientStateLater()
	{
		clientThread.invokeLater(() ->
		{
			if (!started)
			{
				return;
			}

			synchronizeAccountPersistence(false);
			reconcileLifetimeTrackers();
			ensureToolkitOwnerAvailable();
			if (!isToolkitUiManuallySelected() && !ownsToolkitUi())
			{
				setToolkitUiOwner(TOOLKIT_UI_OWNER_PVM, TOOLKIT_UI_SOURCE_ACTIVITY);
			}
			syncSlayerTaskFromRuneLite();
			syncAllTimers();
			cacheTrackedItemDisplayNames();
			refreshStatsPanel();
			updateChatTabTrackers();
			if (isLoggedIn() && supplyUsageTracker != null)
			{
				supplyUsageTracker.initialize();
				supplyUsageTracker.rebaseMagicXpBaseline();
			}
			initializeInventoryItemCounts();
		});
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOADING)
		{
			// Entering or leaving an instance is what makes the next chest a new one; the
			// same rule as RuneLite's loot tracker. A reconnect inside the room is not.
			boolean intoInstance = client.isInInstancedRegion();
			if (intoInstance != lastLoadingIntoInstance)
			{
				lastLoadingIntoInstance = intoInstance;
				raidChestRecorded = false;
			}
			// A teleport clears the ground around the player; that is not a pickup.
			pendingGroundItemPickups.forEach(PendingGroundItemPickup::cancelContainerCheck);
		}
		if (event.getGameState() == GameState.LOGGED_IN)
		{
			synchronizeAccountPersistence(false);
		}
		if (event.getGameState() == GameState.LOGGING_IN || event.getGameState() == GameState.HOPPING
			|| event.getGameState() == GameState.CONNECTION_LOST)
		{
			beginXpTrackerInitialization();
		}
		if (event.getGameState() == GameState.LOGGED_IN)
		{
			if (supplyUsageTracker != null)
			{
				supplyUsageTracker.initialize();
				supplyUsageTracker.rebaseMagicXpBaseline();
			}
			initializeInventoryItemCounts();
			syncAllTimers();
			cacheTrackedItemDisplayNames();
			refreshStatsPanel();
			return;
		}

		if (isResetGameState(event.getGameState()))
		{
			flushDeathFeePayments();
			if (supplyUsageTracker != null)
			{
				supplyUsageTracker.reset();
			}
			hideUpdateScroll();
			updateScrollReadyTicks = 0;
			slayerTaskObservedActive = false;
			pendingSlayerTaskCompletionTicks = 0;
			slayerTaskCompletedTick = -1;
			pauseCurrentSlayerTaskTimer();
			checkpointStatsPersistence(System.currentTimeMillis(), true);
			checkpointTrackerPersistence(System.currentTimeMillis(), true);
			persistCurrentSlayerTaskState();
			if (groundItemLifetimeTextOverlay != null)
			{
				groundItemLifetimeTextOverlay.reset();
			}
			restoreChatTabOverrides();
			clearNpcDropTracking();
			clearTimers();
			removeInventoryInfoBox();
			resetFamilyState();
		}
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		synchronizeAccountPersistenceLater();
	}

	@Subscribe
	public void onProfileChanged(ProfileChanged event)
	{
		synchronizeAccountPersistenceLater();
	}

	private void synchronizeAccountPersistenceLater()
	{
		clientThread.invokeLater(() ->
		{
			if (started)
			{
				synchronizeAccountPersistence(false);
			}
		});
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (PvmToolsConfig.GROUP.equals(event.getGroup())
			&& "chatTabOverridesEnabled".equals(event.getKey())
			&& event.getNewValue() != null)
		{
			chatTabOverridesSuppressed = !Boolean.parseBoolean(event.getNewValue());
			setSharedChatTabSuppression(chatTabOverridesSuppressed);
		}
		if (PvmToolsConfig.GROUP.equals(event.getGroup())
			&& PvmAccountPersistence.isPersistenceKey(event.getKey()))
		{
			return;
		}
		if (!TOOLKIT_UI_COORDINATION_GROUP.equals(event.getGroup())
			&& !PvmToolsConfig.GROUP.equals(event.getGroup()))
		{
			return;
		}
		clientThread.invokeLater(() ->
		{
			if (started)
			{
				onConfigChangedOnClientThread(event);
			}
		});
	}

	private void onConfigChangedOnClientThread(ConfigChanged event)
	{
		synchronizeAccountPersistence(false);
		if (TOOLKIT_UI_COORDINATION_GROUP.equals(event.getGroup())
			&& TOOLKIT_UI_OWNER_KEY.equals(event.getKey()))
		{
			refreshToolkitUiOwnershipLater();
			return;
		}

		if (PvmToolsConfig.GROUP.equals(event.getGroup()))
		{
			if (isLoggedIn() && "hitpointsWarningSound".equals(event.getKey()))
			{
				playResourceWarningSound(config.hitpointsWarningSound());
			}
			if (isLoggedIn() && "prayerWarningSound".equals(event.getKey()))
			{
				playResourceWarningSound(config.prayerWarningSound());
			}
			if ("dontShowUpdateScroll".equals(event.getKey()))
			{
				if (config.dontShowUpdateScroll())
				{
					hideUpdateScroll();
				}
				else
				{
					updateScrollReadyTicks = 0;
				}
			}

			if ("slayerTrackingEnabled".equals(event.getKey()) && !config.slayerTrackingEnabled())
			{
				// Nothing resumes or pauses the task clock while tracking is off, so stop it here.
				pauseCurrentSlayerTaskTimer();
				persistCurrentSlayerTaskState();
			}

			if ("showPotionTimers".equals(event.getKey()) && !config.showPotionTimers())
			{
				removePotionTimers();
				removePrayerTimer();
				resetPrayerCountdown();
			}

			if ("showInventorySpaces".equals(event.getKey()))
			{
				clientThread.invokeLater(() ->
				{
					if (!started)
					{
						return;
					}
					if (config.showInventorySpaces())
					{
						syncInventoryInfoBox();
					}
					else
					{
						removeInventoryInfoBox();
					}
				});
			}

			if ("priceSource".equals(event.getKey()) || "supplyPriceSource".equals(event.getKey()))
			{
				clearItemValueCaches();
				lastInventorySignature = Integer.MIN_VALUE;
				syncInventoryInfoBox();
			}

			if ("ignoredSupplyItems".equals(event.getKey()))
			{
				reloadIgnoredSupplyItems();
			}

			if (isChatTabTrackerConfigKey(event.getKey()))
			{
				updateChatTabTrackersLater();
			}

			if ("trackerMode".equals(event.getKey()))
			{
				loadTrackerValues();
				reconcileLifetimeTrackers();
			}

			syncAllTimersLater();
			refreshStatsPanel();
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (!isAccountActivityReady())
		{
			return;
		}
		if (isLoggedIn() && supplyUsageTracker != null)
		{
			if (isInventoryTransferInterfaceOpen())
			{
				supplyUsageTracker.initialize();
			}
			else
			{
				supplyUsageTracker.onItemContainerChanged(event);
			}
		}
		if (event.getContainerId() == InventoryID.INVENTORY.getId())
		{
			trackDirectNpcCurrencyLoot(event.getItemContainer());
			confirmConsumableUsage(event.getItemContainer());
			syncInventoryInfoBox();
		}
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (!PvmRaidLoot.isRewardInterface(event.getGroupId()) || !isAccountActivityReady() || !isLoggedIn())
		{
			return;
		}
		String chestName = PvmRaidLoot.chestForRewardInterface(event.getGroupId(), currentTemplateRegionId());
		if (chestName == null)
		{
			return;
		}

		// A raid chest can be opened again before leaving, and must count once. Logging back
		// in next to it resets the flag, so the time of the last chest is checked as well.
		boolean oncePerVisit = PvmRaidLoot.isOncePerVisit(chestName);
		long now = System.currentTimeMillis();
		if (oncePerVisit)
		{
			if (raidChestRecorded)
			{
				return;
			}
			if (PvmRaidLoot.isSameChest(chestName, lastRaidChestName, now, lastRaidChestMillis))
			{
				raidChestRecorded = true;
				return;
			}
		}

		boolean recorded = recordRaidChestLoot(
			chestName, client.getItemContainer(PvmRaidLoot.rewardChest(chestName)), currentRaidScore(chestName));
		if (recorded && oncePerVisit)
		{
			raidChestRecorded = true;
			lastRaidChestName = chestName;
			lastRaidChestMillis = now;
		}
	}

	// The raid level of the Tombs and the player's own points in the Chambers, read while
	// the reward chest is open. Kept as the best result for that raid.
	private int currentRaidScore(String chestName)
	{
		if (PvmRaidLoot.TOMBS_OF_AMASCUT.equals(chestName))
		{
			return Math.max(0, client.getVarbitValue(VarbitID.TOA_CLIENT_RAID_LEVEL));
		}
		if (PvmRaidLoot.CHAMBERS_OF_XERIC.equals(chestName))
		{
			return Math.max(0, client.getVarpValue(VarPlayerID.RAIDS_PLAYERSCORE));
		}
		return 0;
	}

	private String currentRaidName()
	{
		if (!isLoggedIn())
		{
			return null;
		}
		return PvmRaidLoot.raidInProgress(
			client.getVarbitValue(VarbitID.RAIDS_CLIENT_INDUNGEON),
			client.getVarbitValue(VarbitID.TOB_CLIENT_PARTYSTATUS),
			currentTemplateRegionId());
	}

	// Raids are instanced, so the scene position is mapped back to the real map first.
	private int currentTemplateRegionId()
	{
		Player localPlayer = client.getLocalPlayer();
		if (localPlayer == null || localPlayer.getLocalLocation() == null)
		{
			return -1;
		}
		WorldPoint point = WorldPoint.fromLocalInstance(client, localPlayer.getLocalLocation());
		return point == null ? -1 : point.getRegionID();
	}

	private boolean recordRaidChestLoot(String raidName, ItemContainer chest, int raidScore)
	{
		if (chest == null || chest.getItems() == null
			|| accountPersistence().needsReload() || !accountPersistence().hasProfile())
		{
			return false;
		}

		Map<Integer, Integer> quantities = new LinkedHashMap<>();
		for (Item item : chest.getItems())
		{
			if (item != null && item.getId() > 0 && item.getQuantity() > 0)
			{
				quantities.merge(item.getId(), item.getQuantity(), Integer::sum);
			}
		}
		if (quantities.isEmpty())
		{
			return false;
		}

		List<PvmDropStat> drops = new ArrayList<>();
		for (Map.Entry<Integer, Integer> entry : quantities.entrySet())
		{
			int itemId = entry.getKey();
			int quantity = entry.getValue();
			long value = Math.max(0L, getLootItemValue(itemId, quantity));
			cacheItemDisplayName(itemId);
			npcLootValue += value;
			addLootStats(itemId, quantity, value, raidName);
			drops.add(new PvmDropStat(itemId, quantity, value, 1L));
		}

		markPvmActivity();
		addCombatLootStats(raidName, raidScore, drops, true);
		if (isForeverTrackerMode())
		{
			persistLootTrackerValue();
		}
		refreshStatsPanel();
		return true;
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		if (!isSuperiorSlayerMonster(event.getNpc()))
		{
			return;
		}

		pendingSuperiorSpawn = event.getNpc();
		pendingSuperiorSpawnTick = client.getTickCount();
		tryShowConfirmedSuperiorAlert();
	}

	private void saveTrackedProgress()
	{
		flushDeathFeePayments();
		pauseCurrentSlayerTaskTimer();
		persistCurrentSlayerTaskState();
		checkpointStatsPersistence(System.currentTimeMillis(), true);
		checkpointTrackerPersistence(System.currentTimeMillis(), true);
	}

	// shutDown does not run when the client closes, so the last seconds are saved here.
	@Subscribe
	public void onClientShutdown(ClientShutdown event)
	{
		if (started)
		{
			saveTrackedProgress();
		}
	}

	@Subscribe
	public void onActorDeath(ActorDeath event)
	{
		if (!isAccountActivityReady())
		{
			return;
		}
		if (!isLoggedIn() || !(event.getActor() instanceof NPC))
		{
			return;
		}

		NPC npc = (NPC) event.getActor();
		// Other players' kills nearby are not this player's combat.
		Player localPlayer = client.getLocalPlayer();
		// Only the NPC the player is actively attacking can claim a ground drop.
		// A nearby minion (for example Zulrah's snakeling) may be attacking the
		// player at the same time, but it cannot be the source of the boss loot.
		String npcName = Text.removeTags(npc.getName() == null ? "Unknown" : npc.getName());
		if (localPlayer != null && canClaimGroundLoot(
			npcName,
			localPlayer.getInteracting() == npc,
			npc.getInteracting() == localPlayer,
			isCurrentTaskTarget(npcName) || npcName.equalsIgnoreCase(activeCombatLootSourceName)))
		{
			markCombatActivity();
			setActiveCombatLootSource(npc);
			getOrCreateNpcLootSource(
				npc.getWorldLocation(),
				client.getTickCount(),
				npcName,
				npc.getCombatLevel(), false);
		}
	}

	// Multi-target spells kill monsters the player is not targeting, so a monster of
	// the kind being fought that was attacking the player counts as well. Death
	// Spawns drop nothing and die on top of the Nechryael loot.
	static boolean canClaimGroundLoot(String npcName, boolean playerTargetsNpc, boolean npcTargetsPlayer, boolean sameKindAsFight)
	{
		if ("death spawn".equalsIgnoreCase(npcName.trim()))
		{
			return false;
		}
		return playerTargetsNpc || (npcTargetsPlayer && sameKindAsFight);
	}

	@Subscribe
	public void onServerNpcLoot(ServerNpcLoot event)
	{
		if (!isAccountActivityReady())
		{
			return;
		}
		NPCComposition composition = event.getComposition();
		if (!isLoggedIn() || composition == null || event.getItems() == null || event.getItems().isEmpty())
		{
			return;
		}

		String sourceName = Text.removeTags(composition.getName());
		if (sourceName == null || sourceName.isBlank() || "null".equalsIgnoreCase(sourceName))
		{
			return;
		}
		sourceName = resolveServerLootSourceName(
			sourceName,
			activeCombatLootSourceName,
			client.getTickCount() - activeCombatLootSourceTick);

		Map<Integer, Integer> itemQuantities = new HashMap<>();
		for (ItemStack item : event.getItems())
		{
			if (item != null && item.getId() > 0 && item.getQuantity() > 0)
			{
				itemQuantities.merge(item.getId(), item.getQuantity(), Integer::sum);
				cacheItemDisplayName(item.getId());
			}
		}
		if (itemQuantities.isEmpty())
		{
			return;
		}

		Player localPlayer = client.getLocalPlayer();
		WorldPoint origin = localPlayer == null ? null : localPlayer.getWorldLocation();
		PendingNpcLootSource pendingLoot = new PendingNpcLootSource(
			getOrCreateNpcLootSource(origin, client.getTickCount(), sourceName, composition.getCombatLevel(), true),
			itemQuantities,
			client.getTickCount());
		for (int itemId : itemQuantities.keySet())
		{
			int[] spawn = recentGroundSpawns.get(itemId);
			if (spawn != null && spawn[0] == client.getTickCount())
			{
				pendingLoot.markGround(itemId, spawn[1]);
			}
		}
		pendingNpcLootSources.add(pendingLoot);
		reconcilePendingDirectCurrencyLoot();
	}

	static String resolveServerLootSourceName(String serverSourceName, String activeSourceName, int ticksSinceActiveSource)
	{
		if (serverSourceName == null || activeSourceName == null
			|| !"snakeling".equalsIgnoreCase(serverSourceName.trim())
			|| activeSourceName.isBlank()
			|| "snakeling".equalsIgnoreCase(activeSourceName.trim())
			|| ticksSinceActiveSource < 0
			|| ticksSinceActiveSource > NPC_DROP_TICK_WINDOW)
		{
			return serverSourceName;
		}

		return activeSourceName.trim();
	}

	private NpcDeathDropSource getOrCreateNpcLootSource(
		WorldPoint worldPoint, int tick, String name, int combatLevel, boolean serverLoot)
	{
		for (NpcDeathDropSource source : recentNpcDeaths)
		{
			if ((serverLoot ? source.serverLootObserved : source.deathObserved)
				|| Math.abs(tick - source.getTick()) > NPC_DROP_TICK_WINDOW
				|| !source.getName().equalsIgnoreCase(name)
				|| source.getCombatLevel() != Math.max(0, combatLevel))
			{
				continue;
			}
			WorldPoint origin = source.getWorldPoint();
			if (origin != null && worldPoint != null
				&& (origin.getPlane() != worldPoint.getPlane()
					|| origin.distanceTo2D(worldPoint) > PENDING_SERVER_LOOT_MAX_DISTANCE))
			{
				continue;
			}
			if (serverLoot)
			{
				source.serverLootObserved = true;
			}
			else
			{
				source.deathObserved = true;
				source.worldPoint = worldPoint;
			}
			return source;
		}

		NpcDeathDropSource source = new NpcDeathDropSource(worldPoint, tick, name, combatLevel);
		source.serverLootObserved = serverLoot;
		source.deathObserved = !serverLoot;
		recentNpcDeaths.add(source);
		return source;
	}

	@Subscribe
	public void onItemSpawned(ItemSpawned event)
	{
		if (!isAccountActivityReady())
		{
			return;
		}
		groundItemLifetimeTextOverlay.onItemSpawned(event.getTile(), event.getItem());

		if (!isLoggedIn())
		{
			return;
		}
		if (noteOwnDroppedItem(event.getTile(), event.getItem().getId(), event.getItem().getQuantity()))
		{
			return;
		}
		noteGroundSpawnNearPlayer(event.getTile(), event.getItem().getId(), event.getItem().getQuantity());
		if (!isNearRecentNpcDeath(event.getTile().getWorldLocation()))
		{
			return;
		}

		addNpcDropQuantity(event.getTile(), event.getItem(), event.getItem().getQuantity());
	}

	@Subscribe
	public void onItemQuantityChanged(ItemQuantityChanged event)
	{
		if (!isAccountActivityReady())
		{
			return;
		}
		if (!isLoggedIn())
		{
			return;
		}

		int quantityChange = event.getNewQuantity() - event.getOldQuantity();
		if (quantityChange > 0 && noteOwnDroppedItem(event.getTile(), event.getItem().getId(), quantityChange))
		{
			return;
		}
		if (quantityChange > 0 && isNearRecentNpcDeath(event.getTile().getWorldLocation()))
		{
			addNpcDropQuantity(event.getTile(), event.getItem(), quantityChange);
			return;
		}

		if (quantityChange < 0)
		{
			countPickedUpNpcDrop(event.getTile(), event.getItem(), -quantityChange);
		}
	}

	@Subscribe
	public void onItemDespawned(ItemDespawned event)
	{
		if (!isAccountActivityReady())
		{
			return;
		}
		groundItemLifetimeTextOverlay.onItemDespawned(event.getTile(), event.getItem());

		if (!isLoggedIn())
		{
			return;
		}

		countPickedUpNpcDrop(event.getTile(), event.getItem(), event.getItem().getQuantity());
	}

	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned event)
	{
		if (isOwnBrokenCannon(event.getGameObject()))
		{
			setCannonNeedsRepair(true);
		}
	}

	@Subscribe
	public void onGameObjectDespawned(GameObjectDespawned event)
	{
		if (isOwnBrokenCannon(event.getGameObject()))
		{
			setCannonNeedsRepair(false);
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		if (!isAccountActivityReady())
		{
			return;
		}
		if (isLoggedIn() && supplyUsageTracker != null)
		{
			supplyUsageTracker.onMenuOptionClicked(event);
		}
		if (handleToolkitTabToggle(event))
		{
			return;
		}

		if (isNpcCombatInteraction(event))
		{
			markCombatActivity();
			setActiveCombatLootSource(event.getMenuEntry().getNpc());
		}

		if (isCannonPickupInteraction(event))
		{
			suppressCannonPickupWarnings();
		}

		trackGroundItemTake(event);
		trackOwnItemDrop(event);
		trackSupplyConsumption(event);

		if (!config.superiorExamineHints() || event.getMenuAction() != MenuAction.EXAMINE_NPC)
		{
			return;
		}

		NPC npc = event.getMenuEntry().getNpc();
		SuperiorSlayerHint hint = getSuperiorSlayerHint(npc);
		if (hint == null)
		{
			return;
		}

		client.addChatMessage(
			ChatMessageType.GAMEMESSAGE,
			"",
				"PvM Toolkit tip: " + hint.getTip(),
			null
		);
	}

	@Subscribe
	public void onPostMenuSort(PostMenuSort event)
	{
		prioritizeVisibleLootUnderNpcs();
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (!isAccountActivityReady())
		{
			return;
		}
		if (!isLoggedIn())
		{
			return;
		}
		if (supplyUsageTracker != null)
		{
			if (isInventoryTransferInterfaceOpen())
			{
				supplyUsageTracker.initialize();
			}
			else
			{
				supplyUsageTracker.onVarbitChanged(event);
			}
		}

		if (event.getVarpId() == VarPlayer.POISON)
		{
			syncAntiVenomTimer();
		}

		if (event.getVarpId() == VarPlayerID.ROCKTHROWER)
		{
			updateCannonballs(event.getValue());
		}
		else if (event.getVarpId() == VarPlayerID.OWNEDMCANNON)
		{
			WorldPoint cannonWorldPoint = WorldPoint.fromCoord(event.getValue());
			cannonPosition = buildCannonWorldArea(cannonWorldPoint);
		}
		else if (event.getVarpId() == VarPlayerID.DROPCANNON)
		{
			cannonPlaced = event.getValue() == CANNON_STATE_PLACED;
			if (!cannonPlaced)
			{
				suppressCannonPickupWarnings();
				resetCannonState();
			}
		}

		switch (event.getVarbitId())
		{
			case VarbitID.NZONE_OVERLOAD_POTION_EFFECTS:
			case VarbitID.RAIDS_OVERLOAD_TIMER:
			case VarbitID.DEADMAN_OVERLOAD_POTION_EFFECTS:
			case VarbitID.RAIDS_CLIENT_INDUNGEON:
				syncOverloadTimers();
				break;
			case VarbitID.ANTIFIRE_POTION:
				syncAntifireTimers();
				break;
			case VarbitID.SUPER_ANTIFIRE_POTION:
				syncSuperAntifireTimers();
				break;
			case VarbitID.DIVINEATTACK_POTION_TIME:
			case VarbitID.DIVINESTRENGTH_POTION_TIME:
			case VarbitID.DIVINEDEFENCE_POTION_TIME:
			case VarbitID.DIVINERANGE_POTION_TIME:
			case VarbitID.DIVINEMAGIC_POTION_TIME:
			case VarbitID.DIVINECOMBAT_POTION_TIME:
			case VarbitID.DIVINEBASTION_POTION_TIME:
			case VarbitID.DIVINEBATTLEMAGE_POTION_TIME:
				syncDivineTimers();
				break;
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		if (!isLoggedIn())
		{
			return;
		}
		synchronizeAccountPersistence(false);
		if (!accountPersistence().hasProfile())
		{
			return;
		}
		if (xpTrackerInitializationTicks > 0)
		{
			return;
		}
		if (supplyUsageTracker != null)
		{
			supplyUsageTracker.onStatChanged(event);
		}

		updateTrackedSkillXp(event.getSkill(), event.getXp());
	}

	@Subscribe
	public void onGraphicChanged(GraphicChanged event)
	{
		Player localPlayer = client.getLocalPlayer();
		if (localPlayer == null || event.getActor() != localPlayer || !isLoggedIn()
			|| supplyUsageTracker == null || !isAccountActivityReady())
		{
			return;
		}

		updateCombatSourceFromInteraction(localPlayer);
		supplyUsageTracker.onGraphicChanged(localPlayer);
	}

	@Subscribe
	public void onProjectileMoved(ProjectileMoved event)
	{
		if (isLoggedIn() && supplyUsageTracker != null)
		{
			supplyUsageTracker.onProjectileMoved(event);
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (!isLoggedIn())
		{
			return;
		}
		synchronizeAccountPersistence(false);
		boolean xpTrackerReady = xpTrackerInitializationTicks <= 0;
		if (!xpTrackerReady)
		{
			advanceXpTrackerInitialization();
			xpTrackerReady = xpTrackerInitializationTicks <= 0;
		}
		updateCombatSourceFromInteraction(client.getLocalPlayer());
		if (supplyUsageTracker != null)
		{
			if (isInventoryTransferInterfaceOpen())
			{
				supplyUsageTracker.initialize();
				// Banking in between means the potion was not for the next fight.
				prefightPotions.clear();
			}
			else
			{
				supplyUsageTracker.onGameTick(isGainingCombatXp());
			}
		}
		consumableUsageTracker.expire(client.getTickCount());
		deathFeeTracker.onGameTick(client.getTickCount());
		updateResourceWarningAudio();
		syncPrayerTimer();
		syncInventoryInfoBox();
		cleanupNpcDropTracking();
		cleanupSuperiorSpawnConfirmation();
		if (xpTrackerReady)
		{
			syncTrackerSkillBaselines();
		}
		syncSlayerTaskFromRuneLite();
		syncSlayerTaskTargetNames();
		pauseInactiveCurrentSlayerTaskTimer();
		if (currentSlayerTaskActiveSinceMillis > 0L)
		{
			markCurrentSlayerTaskStateDirty();
			// Keeps the task clock moving without rebuilding the open log views.
			if (statsPanel != null && statsPanel.isMainViewVisible())
			{
				refreshStatsPanel();
			}
		}
		long nowMillis = System.currentTimeMillis();
		checkpointCurrentSlayerTaskState(nowMillis);
		checkpointStatsPersistence(nowMillis, false);
		checkpointTrackerPersistence(nowMillis, false);
		checkPendingCannonEmptyWarning();
		cleanupCannonballUsageSamples(System.currentTimeMillis());
		updateUpdateScroll();
		drainStatsPanelRefresh(System.currentTimeMillis(), false);
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (!isLoggedIn() || !isPotionMessage(event.getType()) || !isAccountActivityReady())
		{
			return;
		}

		String plainMessage = Text.removeTags(event.getMessage());
		if (isSlayerTaskCompletionMessage(plainMessage))
		{
			slayerTaskCompletionMessageSeen = true;
		}
		deathFeeTracker.onChatMessage(event.getType(), plainMessage, client.getTickCount(), isDeathReclaimInterfaceOpen());
		if (SUPERIOR_SPAWN_CHAT_MESSAGE.equalsIgnoreCase(plainMessage.trim()))
		{
			superiorSpawnMessageTick = client.getTickCount();
			tryShowConfirmedSuperiorAlert();
		}

		String message = plainMessage.toLowerCase(Locale.ENGLISH);
		handleCannonChatMessage(message);

		if (!message.startsWith("you drink"))
		{
			return;
		}

		if (message.contains("anti-venom+"))
		{
			antiVenomPlusActive = true;
			syncAntiVenomTimer();
			return;
		}

		if (message.contains("anti-venom"))
		{
			antiVenomPlusActive = false;
			syncAntiVenomTimer();
		}
	}

	@Subscribe
	public void onClientTick(ClientTick event)
	{
		if (!isLoggedIn())
		{
			restoreChatTabOverrides();
			return;
		}

		int currentTick = client.getTickCount();
		if (!accountPersistence().needsReload() && accountPersistence().hasProfile() && isDeathReclaimInterfaceOpen())
		{
			deathFeeTracker.onReclaimInterfaceSeen(currentTick);
		}
		if (currentTick != lastToolkitOwnerCheckTick)
		{
			lastToolkitOwnerCheckTick = currentTick;
			ensureToolkitOwnerAvailable();
		}

		updatePrayerTimerDisplay();
		checkPotionExpirySounds();
	}

	@Subscribe
	public void onPostClientTick(PostClientTick event)
	{
		if (!isLoggedIn())
		{
			restoreChatTabOverrides();
			return;
		}

		// Hovering a tab makes the game redraw it between game ticks, so the displays are
		// applied every client tick. Both calls only restore the native tab when they are off.
		updateTradeButtonClock();
		updateChatTabTrackers();
	}

	@Subscribe
	public void onScriptPreFired(ScriptPreFired event)
	{
		// Native chat setup/redraw reads and rewrites the same children we override.
		// Restore before it runs so resize/filter/hover changes use native geometry
		// and become the next snapshot, including the current On/Off/Filtered text.
		if (event.getScriptId() == CHAT_ONSETUPCHANGE_SCRIPT || event.getScriptId() == REDRAW_CHAT_BUTTONS_SCRIPT
			|| event.getScriptId() == CHATBOX_INIT_SCRIPT)
		{
			restoreChatTabOverrides();
		}
	}

	Color getScreenFlashColor()
	{
		long now = System.currentTimeMillis();
		int warningAlpha = getWarningFlashAlpha(now);
		if (!config.flashScreenWarning())
		{
			warningAlpha = 0;
		}
		int valuableDropAlpha = getValuableDropFlashAlpha(now);
		if (valuableDropAlpha > 0)
		{
			return new Color(0, 255, 80, valuableDropAlpha);
		}

		return warningAlpha > 0 ? new Color(255, 0, 0, warningAlpha) : null;
	}

	boolean shouldHighlightGroundItems()
	{
		return started && isLoggedIn() && config.highlightGroundItems();
	}

	List<Tile> getGroundItemTiles()
	{
		Scene scene = client.getScene();
		Tile[][][] tiles = scene == null ? null : scene.getTiles();
		int plane = client.getPlane();
		int tick = client.getTickCount();
		if (scene == cachedGroundItemScene
			&& plane == cachedGroundItemPlane
			&& tick == cachedGroundItemTick)
		{
			return cachedGroundItemTiles;
		}

		cachedGroundItemScene = scene;
		cachedGroundItemPlane = plane;
		cachedGroundItemTick = tick;
		if (tiles == null || plane < 0 || plane >= tiles.length || tiles[plane] == null)
		{
			cachedGroundItemTiles = Collections.emptyList();
			return cachedGroundItemTiles;
		}

		List<Tile> result = new ArrayList<>();
		Set<Tile> seen = Collections.newSetFromMap(new IdentityHashMap<>());
		for (Tile[] row : tiles[plane])
		{
			if (row == null)
			{
				continue;
			}

			for (Tile tile : row)
			{
				addGroundItemTile(result, seen, tile);
				if (tile != null)
				{
					addGroundItemTile(result, seen, tile.getBridge());
				}
			}
		}

		cachedGroundItemTiles = result;
		return cachedGroundItemTiles;
	}

	private static void addGroundItemTile(List<Tile> result, Set<Tile> seen, Tile tile)
	{
		if (tile != null && tile.getGroundItems() != null && !tile.getGroundItems().isEmpty() && seen.add(tile))
		{
			result.add(tile);
		}
	}

	Color getGroundItemHighlightColor()
	{
		Color color = config.groundItemHighlightColor();
		return color != null ? color : new Color(255, 170, 0);
	}

	boolean meetsGroundItemHighlightMinimum(TileItem item)
	{
		if (item == null)
		{
			return false;
		}

		long minimum = Math.max(0L, config.groundItemHighlightMinimum());
		return minimum == 0L || getLootItemValue(item.getId(), Math.max(1, item.getQuantity())) >= minimum;
	}

	boolean shouldShowGroundItemLifetimeText()
	{
		return started && isLoggedIn() && config.groundItemLifetimeText();
	}

	boolean shouldShowGroundItemLifetime(int itemId, int quantity)
	{
		if (!shouldShowGroundItemLifetimeText())
		{
			return false;
		}

		long minimum = Math.max(0L, config.groundItemLifetimeThreshold());
		return minimum == 0L || getLootItemValue(itemId, Math.max(1, quantity)) >= minimum;
	}

	private int getWarningFlashAlpha(long now)
	{
		boolean hasWarning = false;
		boolean startFlashSequence = false;
		List<String> warningMessages = null;
		warningTriggered.retainAll(timers.keySet());

		Iterator<Map.Entry<CombatPotionTimerType, CombatPotionTimerInfoBox>> iterator = timers.entrySet().iterator();
		while (iterator.hasNext())
		{
			Map.Entry<CombatPotionTimerType, CombatPotionTimerInfoBox> entry = iterator.next();
			CombatPotionTimerType type = entry.getKey();
			CombatPotionTimerInfoBox timer = entry.getValue();
			if (!shouldFlashTimer(type))
			{
				warningTriggered.remove(type);
				continue;
			}

			if (timer.isInWarningWindow())
			{
				hasWarning = true;
				if (!warningTriggered.contains(type))
				{
					warningTriggered.add(type);
					startFlashSequence = true;
					warningMessages = addWarningMessage(warningMessages, getTimerWarningMessage(type, timer));
				}
			}
			else
			{
				warningTriggered.remove(type);
			}
		}

		boolean inventoryFullWarning = config.flashInventoryFull()
			&& inventorySpacesInfoBox != null
			&& inventorySpacesInfoBox.getFreeSpaces() == 0;
		if (inventoryFullWarning)
		{
			hasWarning = true;
			if (!inventoryFullWarningTriggered)
			{
				inventoryFullWarningTriggered = true;
				startFlashSequence = true;
				warningMessages = addWarningMessage(warningMessages, "Make inventory space.");
			}
		}
		else
		{
			inventoryFullWarningTriggered = false;
		}

		boolean hitpointsThresholdWarning = isHitpointsThresholdWarningActive();
		if (hitpointsThresholdWarning)
		{
			hasWarning = true;
			if (!hitpointsThresholdWarningTriggered)
			{
				hitpointsThresholdWarningTriggered = true;
				startFlashSequence = true;
				warningMessages = addWarningMessage(warningMessages, getHitpointsThresholdWarningMessage());
			}
		}
		else
		{
			hitpointsThresholdWarningTriggered = false;
		}

		boolean prayerThresholdWarning = isPrayerThresholdWarningActive();
		if (prayerThresholdWarning)
		{
			hasWarning = true;
			if (!prayerThresholdWarningTriggered)
			{
				prayerThresholdWarningTriggered = true;
				startFlashSequence = true;
				warningMessages = addWarningMessage(warningMessages, getPrayerThresholdWarningMessage());
			}
		}
		else
		{
			prayerThresholdWarningTriggered = false;
		}

		if (config.warnCannonEmpty() && cannonPlaced && cannonballsLeft <= 0 && cannonEmptyWarningTriggered)
		{
			hasWarning = true;
		}

		if (config.warnCannonRepair() && cannonNeedsRepair && cannonRepairWarningTriggered)
		{
			hasWarning = true;
		}

		if (startFlashSequence)
		{
			startFlashSequence(now);
			showWarningPopup("Warning", warningMessages);
		}

		if (flashSequenceStartMillis < 0L)
		{
			return 0;
		}

		if (!hasWarning && !flashSequenceOneShot)
		{
			resetFlashSequence();
			closeWarningPopupInterface();
			return 0;
		}

		long elapsed = now - flashSequenceStartMillis;
		long totalSequenceDuration = getWarningSequenceDurationMillis();
		if (elapsed >= totalSequenceDuration)
		{
			resetFlashSequence();
			return 0;
		}

		long phase = elapsed / (getWarningFlashSeconds() * 1000L);
		return phase % 2L == 0L ? getWarningAlpha() : 0;
	}

	private int getValuableDropFlashAlpha(long now)
	{
		if (!config.valuableDropFlash() || valuableDropAlertKeys.isEmpty())
		{
			valuableDropAlertKeys.clear();
			valuableDropFlashSequenceStartMillis = -1L;
			return 0;
		}

		if (valuableDropFlashSequenceStartMillis < 0L)
		{
			return 0;
		}

		long elapsed = now - valuableDropFlashSequenceStartMillis;
		if (elapsed >= getWarningSequenceDurationMillis())
		{
			valuableDropFlashSequenceStartMillis = -1L;
			return 0;
		}

		long phase = elapsed / (getWarningFlashSeconds() * 1000L);
		return phase % 2L == 0L ? Math.max(90, getWarningAlpha()) : 0;
	}

	private void startFlashSequence()
	{
		startFlashSequence(System.currentTimeMillis(), true);
	}

	private void startFlashSequence(long now)
	{
		startFlashSequence(now, false);
	}

	private void startFlashSequence(long now, boolean oneShot)
	{
		flashSequenceStartMillis = now;
		flashSequenceOneShot = oneShot;
	}

	private void resetFlashSequence()
	{
		flashSequenceStartMillis = -1L;
		flashSequenceOneShot = false;
	}

	private void showWarningPopup(String title, String message)
	{
		showWarningPopup(title, Collections.singletonList(message));
	}

	private void showWarningPopup(String title, List<String> messages)
	{
		if (messages == null || messages.isEmpty())
		{
			return;
		}

		if (!config.warningPopup())
		{
			return;
		}

		String description = buildCollectionLogPopupDescription(title, messages);
			clientThread.invokeLater(() -> openCollectionLogPopup("PvM Toolkit", description));
	}

	private String buildCollectionLogPopupDescription(String title, List<String> messages)
	{
		StringBuilder description = new StringBuilder();
		description
			.append("<col=ff4040>")
			.append(title)
			.append("</col><br><br><col=ffffff>");

		for (int i = 0; i < messages.size(); i++)
		{
			if (i > 0)
			{
				description.append("<br>");
			}

			description.append(messages.get(i));
		}

		description.append("</col>");
		return description.toString();
	}

	private void openCollectionLogPopup(String title, String description)
	{
		if (!started || !config.warningPopup() || client.getGameState() == GameState.LOGIN_SCREEN)
		{
			return;
		}

		int topLevelInterfaceId = client.getTopLevelInterfaceId();
		if (topLevelInterfaceId < 0)
		{
			return;
		}

		closeWarningPopupInterface();

		int componentId = topLevelInterfaceId << 16
			| (client.isResized() ? COLLECTION_LOG_POPUP_RESIZED_CHILD : COLLECTION_LOG_POPUP_FIXED_CHILD);
		warningPopupWidgetNode = client.openInterface(componentId, COLLECTION_LOG_POPUP_WIDGET, COLLECTION_LOG_POPUP_LAYER);
		String popupTitle = ColorUtil.wrapWithColorTag(title, ColorUtil.fromHex("ffb000"));
		client.runScript(COLLECTION_LOG_POPUP_SCRIPT, popupTitle, description, -1);
		WidgetNode widgetNode = warningPopupWidgetNode;
		clientThread.invokeLater(() -> closeWarningPopupWhenDone(widgetNode));
	}

	private boolean closeWarningPopupWhenDone(WidgetNode widgetNode)
	{
		Widget widget = client.getWidget(COLLECTION_LOG_POPUP_WIDGET, COLLECTION_LOG_POPUP_CONTENT_CHILD);
		if (widget != null && widget.getWidth() > 0)
		{
			return false;
		}

		if (warningPopupWidgetNode == widgetNode)
		{
			closeWarningPopupInterface();
		}

		return true;
	}

	private void closeWarningPopupInterface()
	{
		WidgetNode widgetNode = warningPopupWidgetNode;
		if (widgetNode == null)
		{
			return;
		}

		warningPopupWidgetNode = null;
		if (client.isClientThread())
		{
			closeWarningPopupNode(widgetNode);
		}
		else
		{
			clientThread.invokeLater(() -> closeWarningPopupNode(widgetNode));
		}
	}

	private void closeWarningPopupNode(WidgetNode widgetNode)
	{
		try
		{
			client.closeInterface(widgetNode, true);
		}
		catch (IllegalArgumentException ignored)
		{
			// The popup can already be gone by the time RuneLite asks us to clean it up.
		}
	}

	private static List<String> addWarningMessage(List<String> messages, String message)
	{
		if (messages == null)
		{
			messages = new ArrayList<>();
		}

		messages.add(message);
		return messages;
	}

	private String getTimerWarningMessage(CombatPotionTimerType type, CombatPotionTimerInfoBox timer)
	{
		if (type == CombatPotionTimerType.PRAYER)
		{
			return "Drink prayer potion.";
		}

		return "Re-dose " + type.getDisplayName() + ".";
	}

	private boolean isHitpointsThresholdWarningActive()
	{
		if (!isLoggedIn() || client.getLocalPlayer() == null)
		{
			return false;
		}

		int thresholdPercent = Math.max(0, Math.min(99, config.hitpointsWarningThresholdPercent()));
		int maximum = client.getRealSkillLevel(Skill.HITPOINTS);
		int current = client.getBoostedSkillLevel(Skill.HITPOINTS);
		return isHitpointsThresholdReached(current, maximum, thresholdPercent);
	}

	private boolean isPrayerThresholdWarningActive()
	{
		// Skill levels read 0 until they load after login, which is not an empty prayer bar.
		if (!isLoggedIn() || client.getLocalPlayer() == null || client.getRealSkillLevel(Skill.PRAYER) <= 0)
		{
			return false;
		}

		int threshold = Math.max(0, Math.min(99, config.prayerWarningThreshold()));
		int current = client.getBoostedSkillLevel(Skill.PRAYER);
		return isPrayerThresholdReached(current, threshold);
	}

	private void updateResourceWarningAudio()
	{
		if (!isLoggedIn() || client.getLocalPlayer() == null)
		{
			hitpointsAudioWarningTriggered = false;
			prayerAudioWarningTriggered = false;
			return;
		}

		boolean hitpointsWarning = isHitpointsThresholdWarningActive();
		if (hitpointsWarning)
		{
			ResourceWarningSound sound = config.hitpointsWarningSound();
			if (shouldPlayWarningAudio(true, hitpointsAudioWarningTriggered, sound != ResourceWarningSound.OFF))
			{
				playResourceWarningSound(sound);
			}
			hitpointsAudioWarningTriggered = true;
		}
		else
		{
			hitpointsAudioWarningTriggered = false;
		}

		boolean prayerWarning = isPrayerThresholdWarningActive();
		if (prayerWarning)
		{
			ResourceWarningSound sound = config.prayerWarningSound();
			if (shouldPlayWarningAudio(true, prayerAudioWarningTriggered, sound != ResourceWarningSound.OFF))
			{
				playResourceWarningSound(sound);
			}
			prayerAudioWarningTriggered = true;
		}
		else
		{
			prayerAudioWarningTriggered = false;
		}
	}

	private void playResourceWarningSound(ResourceWarningSound sound)
	{
		if (sound != ResourceWarningSound.OFF)
		{
			client.playSoundEffect(sound.getSoundEffectId(), SoundEffectVolume.HIGH);
		}
	}

	static boolean shouldPlayWarningAudio(boolean warningActive, boolean alreadyTriggered, boolean soundEnabled)
	{
		return warningActive && !alreadyTriggered && soundEnabled;
	}

	static boolean isHitpointsThresholdReached(int current, int maximum, int thresholdPercent)
	{
		return thresholdPercent > 0 && maximum > 0 && current > 0
			&& (long) current * 100L <= (long) maximum * thresholdPercent;
	}

	static boolean isPrayerThresholdReached(int current, int threshold)
	{
		return threshold > 0 && current >= 0 && current <= threshold;
	}

	private String getHitpointsThresholdWarningMessage()
	{
		return "Hitpoints low (" + client.getBoostedSkillLevel(Skill.HITPOINTS) + "/"
			+ client.getRealSkillLevel(Skill.HITPOINTS) + ").";
	}

	private String getPrayerThresholdWarningMessage()
	{
		return "Prayer low (" + client.getBoostedSkillLevel(Skill.PRAYER) + ").";
	}

	int getWarningSeconds()
	{
		return Math.max(3, Math.min(60, config.warningSeconds()));
	}

	private int getWarningAlpha()
	{
		int intensity = Math.max(0, Math.min(100, config.warningIntensity()));
		return MAX_WARNING_ALPHA * intensity / 100;
	}

	private long getWarningFlashSeconds()
	{
		return 1L;
	}

	private long getWarningSequenceDurationMillis()
	{
		return getWarningFlashSeconds() * 1000L * FLASH_COUNT * 2L;
	}

	private void syncAllTimers()
	{
		if (!isLoggedIn())
		{
			clearTimers();
			removeInventoryInfoBox();
			resetFamilyState();
			return;
		}

		syncOverloadTimers();
		syncAntifireTimers();
		syncSuperAntifireTimers();
		syncAntiVenomTimer();
		syncDivineTimers();
		syncPrayerTimer();
		syncInventoryInfoBox();
		syncCannonState();
		syncTrackerSkillBaselines();
	}

	private void syncAllTimersLater()
	{
		clientThread.invokeLater(() ->
		{
			if (started)
			{
				syncAllTimers();
			}
		});
	}

	private void syncOverloadTimers()
	{
		int tickCount = client.getTickCount();
		int blightedOverload = client.getVarbitValue(VarbitID.DEADMAN_OVERLOAD_POTION_EFFECTS);
		int normalOverload = Math.max(
			client.getVarbitValue(VarbitID.NZONE_OVERLOAD_POTION_EFFECTS),
			client.getVarbitValue(VarbitID.RAIDS_OVERLOAD_TIMER)
		);

		if (blightedOverload > 0)
		{
			if (nextOverloadRefreshTick - tickCount <= 0)
			{
				nextOverloadRefreshTick = tickCount + OVERLOAD_TICK_LENGTH;
			}

			updateTimer(
				CombatPotionTimerType.BLIGHTED_OVERLOAD,
				nextOverloadRefreshTick - tickCount + (blightedOverload - 1) * OVERLOAD_TICK_LENGTH
			);
			removeTimers(CombatPotionTimerType.OVERLOAD, CombatPotionTimerType.RAID_OVERLOAD);
		}
		else if (normalOverload > 0)
		{
			if (nextOverloadRefreshTick - tickCount <= 0)
			{
				nextOverloadRefreshTick = tickCount + OVERLOAD_TICK_LENGTH;
			}

			CombatPotionTimerType overloadType = client.getVarbitValue(VarbitID.RAIDS_CLIENT_INDUNGEON) == 1
				? CombatPotionTimerType.RAID_OVERLOAD
				: CombatPotionTimerType.OVERLOAD;
			updateTimer(
				overloadType,
				nextOverloadRefreshTick - tickCount + (normalOverload - 1) * OVERLOAD_TICK_LENGTH
			);
			removeTimer(overloadType == CombatPotionTimerType.RAID_OVERLOAD ? CombatPotionTimerType.OVERLOAD : CombatPotionTimerType.RAID_OVERLOAD);
			removeTimer(CombatPotionTimerType.BLIGHTED_OVERLOAD);
		}
		else
		{
			nextOverloadRefreshTick = -1;
			expireTimers(CombatPotionTimerType.OVERLOAD, CombatPotionTimerType.RAID_OVERLOAD, CombatPotionTimerType.BLIGHTED_OVERLOAD);
		}

	}

	private void syncAntifireTimers()
	{
		int antifireValue = client.getVarbitValue(VarbitID.ANTIFIRE_POTION);
		int tickCount = client.getTickCount();

		if (antifireValue <= 0)
		{
			nextAntifireTick = -1;
			lastAntifireTicks = -1;
			antifireType = null;
			expireTimers(CombatPotionTimerType.ANTIFIRE, CombatPotionTimerType.EXTENDED_ANTIFIRE);
			return;
		}

		if (nextAntifireTick - tickCount <= 0)
		{
			nextAntifireTick = tickCount + ANTIFIRE_TICK_LENGTH;
		}

		int ticks = nextAntifireTick - tickCount + (antifireValue - 1) * ANTIFIRE_TICK_LENGTH;
		boolean increased = ticks > lastAntifireTicks;
		if (antifireType == CombatPotionTimerType.EXTENDED_ANTIFIRE && !increased)
		{
			antifireType = CombatPotionTimerType.EXTENDED_ANTIFIRE;
		}
		else
		{
			antifireType = ticks > REGULAR_ANTIFIRE_TICKS ? CombatPotionTimerType.EXTENDED_ANTIFIRE : CombatPotionTimerType.ANTIFIRE;
		}

		lastAntifireTicks = ticks;
		removeTimers(CombatPotionTimerType.ANTIFIRE, CombatPotionTimerType.EXTENDED_ANTIFIRE);
		updateTimer(antifireType, ticks);
	}

	private void syncSuperAntifireTimers()
	{
		int superAntifireValue = client.getVarbitValue(VarbitID.SUPER_ANTIFIRE_POTION);
		int tickCount = client.getTickCount();

		if (superAntifireValue <= 0)
		{
			nextSuperAntifireTick = -1;
			lastSuperAntifireTicks = -1;
			superAntifireType = null;
			expireTimers(CombatPotionTimerType.SUPER_ANTIFIRE, CombatPotionTimerType.EXTENDED_SUPER_ANTIFIRE);
			return;
		}

		if (nextSuperAntifireTick - tickCount <= 0)
		{
			nextSuperAntifireTick = tickCount + SUPER_ANTIFIRE_TICK_LENGTH;
		}

		int ticks = nextSuperAntifireTick - tickCount + (superAntifireValue - 1) * SUPER_ANTIFIRE_TICK_LENGTH;
		boolean increased = ticks > lastSuperAntifireTicks;
		if (superAntifireType == CombatPotionTimerType.EXTENDED_SUPER_ANTIFIRE && !increased)
		{
			superAntifireType = CombatPotionTimerType.EXTENDED_SUPER_ANTIFIRE;
		}
		else
		{
			superAntifireType = ticks > REGULAR_SUPER_ANTIFIRE_TICKS
				? CombatPotionTimerType.EXTENDED_SUPER_ANTIFIRE
				: CombatPotionTimerType.SUPER_ANTIFIRE;
		}

		lastSuperAntifireTicks = ticks;
		removeTimers(CombatPotionTimerType.SUPER_ANTIFIRE, CombatPotionTimerType.EXTENDED_SUPER_ANTIFIRE);
		updateTimer(superAntifireType, ticks);
	}

	private void syncAntiVenomTimer()
	{
		int poisonValue = client.getVarpValue(VarPlayer.POISON);
		int tickCount = client.getTickCount();
		if (!isAntiVenomActive(poisonValue))
		{
			nextPoisonTick = -1;
			antiVenomPlusActive = false;
			expireTimer(CombatPotionTimerType.ANTI_VENOM_PLUS);
			return;
		}

		if (nextPoisonTick - tickCount <= 0)
		{
			nextPoisonTick = tickCount + POISON_TICK_LENGTH;
		}

		int ticks = nextPoisonTick - tickCount + Math.abs((poisonValue + 39) * POISON_TICK_LENGTH);
		if (!antiVenomPlusActive)
		{
			removeTimer(CombatPotionTimerType.ANTI_VENOM_PLUS);
			return;
		}

		updateTimer(CombatPotionTimerType.ANTI_VENOM_PLUS, ticks);
	}

	private void syncDivineTimers()
	{
		int divineAttack = client.getVarbitValue(VarbitID.DIVINEATTACK_POTION_TIME);
		int divineStrength = client.getVarbitValue(VarbitID.DIVINESTRENGTH_POTION_TIME);
		int divineDefence = client.getVarbitValue(VarbitID.DIVINEDEFENCE_POTION_TIME);
		int divineRanging = client.getVarbitValue(VarbitID.DIVINERANGE_POTION_TIME);
		int divineMagic = client.getVarbitValue(VarbitID.DIVINEMAGIC_POTION_TIME);
		int divineCombat = client.getVarbitValue(VarbitID.DIVINECOMBAT_POTION_TIME);
		int divineBastion = client.getVarbitValue(VarbitID.DIVINEBASTION_POTION_TIME);
		int divineBattlemage = client.getVarbitValue(VarbitID.DIVINEBATTLEMAGE_POTION_TIME);

		updateEnabledTimer(
			CombatPotionTimerType.DIVINE_SUPER_ATTACK,
			!(divineCombat >= divineAttack && divineCombat > 0),
			divineAttack
		);
		updateEnabledTimer(
			CombatPotionTimerType.DIVINE_SUPER_STRENGTH,
			!(divineCombat >= divineStrength && divineCombat > 0),
			divineStrength
		);
		updateEnabledTimer(
			CombatPotionTimerType.DIVINE_SUPER_DEFENCE,
			!(divineCombat >= divineDefence && divineCombat > 0)
				&& !(divineBastion >= divineDefence && divineBastion > 0)
				&& !(divineBattlemage >= divineDefence && divineBattlemage > 0),
			divineDefence
		);
		updateEnabledTimer(
			CombatPotionTimerType.DIVINE_RANGING,
			!(divineBastion >= divineRanging && divineBastion > 0),
			divineRanging
		);
		updateEnabledTimer(
			CombatPotionTimerType.DIVINE_MAGIC,
			!(divineBattlemage >= divineMagic && divineBattlemage > 0),
			divineMagic
		);
		updateEnabledTimer(CombatPotionTimerType.DIVINE_SUPER_COMBAT, true, divineCombat);
		updateEnabledTimer(CombatPotionTimerType.DIVINE_BASTION, true, divineBastion);
		updateEnabledTimer(CombatPotionTimerType.DIVINE_BATTLEMAGE, true, divineBattlemage);
	}

	private void syncPrayerTimer()
	{
		if (!config.showPotionTimers())
		{
			removePrayerTimer();
			resetPrayerCountdown();
			return;
		}

		if (!isAnyPrayerActive())
		{
			if (client.getBoostedSkillLevel(Skill.PRAYER) <= 0 && (prayerCountdownActive || lastPrayerLevel > 0))
			{
				triggerPrayerExpiryPing();
			}

			removePrayerTimer();
			resetPrayerCountdown();
			return;
		}

		int drainEffect = getPrayerDrainEffect();
		if (drainEffect <= 0)
		{
			removePrayerTimer();
			resetPrayerCountdown();
			return;
		}

		int prayerBonus = getPrayerBonus();
		int currentPrayer = client.getBoostedSkillLevel(Skill.PRAYER);
		if (currentPrayer > lastPrayerLevel)
		{
			prayerExpirySoundTriggered = false;
		}

		updatePrayerCountdownAnchor(currentPrayer, prayerBonus, drainEffect);
		updatePrayerTimerDisplay();
	}

	private void syncInventoryInfoBox()
	{
		if (!isLoggedIn() || !config.showInventorySpaces() || !isToolkitUiReady())
		{
			removeInventoryInfoBox();
			return;
		}

		ItemContainer inventory = client.getItemContainer(InventoryID.INVENTORY);
		if (inventory == null)
		{
			removeInventoryInfoBox();
			return;
		}

		int occupiedSlots = getOccupiedInventorySlots(inventory);
		if (occupiedSlots == 0)
		{
			removeInventoryInfoBox();
			return;
		}

		int freeSpaces = Math.max(0, INVENTORY_SIZE - occupiedSlots);
		int inventorySignature = getInventorySignature(inventory);
		if (inventorySpacesInfoBox != null && inventorySignature == lastInventorySignature)
		{
			return;
		}

		long inventoryValue = getInventoryValue(inventory);
		lastInventorySignature = inventorySignature;
		if (inventorySpacesInfoBox == null)
		{
			inventorySpacesInfoBox = new InventorySpacesInfoBox(freeSpaces, this);
			infoBoxManager.addInfoBox(inventorySpacesInfoBox);
		}
		else
		{
			if (inventorySpacesInfoBox.setFreeSpaces(freeSpaces))
			{
				infoBoxManager.updateInfoBoxImage(inventorySpacesInfoBox);
			}
		}

		inventorySpacesInfoBox.setTooltip(buildInventoryTooltip(inventoryValue));
	}

	private void updatePrayerTimerDisplay()
	{
		if (!prayerCountdownActive || !config.showPotionTimers())
		{
			removePrayerTimer();
			return;
		}

		long remainingMillis = Math.max(0L, estimatedPrayerEndTimeMillis - System.currentTimeMillis());
		if (remainingMillis <= 0L)
		{
			removePrayerTimer();
			return;
		}

		long pseudoTicks = Math.max(1L, (remainingMillis + 599L) / 600L);
		updateDurationTimer(CombatPotionTimerType.PRAYER, Duration.ofMillis(remainingMillis), pseudoTicks);
	}

	private void updatePrayerCountdownAnchor(int currentPrayer, int prayerBonus, int drainEffect)
	{
		boolean prayerJumped = lastPrayerLevel >= 0 && Math.abs(currentPrayer - lastPrayerLevel) > 1;
		boolean shouldResetCountdown = !prayerCountdownActive
			|| currentPrayer > lastPrayerLevel
			|| prayerJumped
			|| prayerBonus != lastPrayerBonus
			|| drainEffect != lastPrayerDrainEffect;

		if (shouldResetCountdown)
		{
			long durationMillis = Math.max(0L, Math.round(getEstimatedPrayerSecondsRemaining(currentPrayer, prayerBonus, drainEffect) * 1000d));
			estimatedPrayerEndTimeMillis = System.currentTimeMillis() + durationMillis;
			prayerCountdownActive = true;
		}

		lastPrayerLevel = currentPrayer;
		lastPrayerBonus = prayerBonus;
		lastPrayerDrainEffect = drainEffect;
	}

	private boolean isAnyPrayerActive()
	{
		for (PrayerDrainEntry prayerDrainEntry : PrayerDrainEntry.values())
		{
			if (prayerDrainEntry.isActive(client))
			{
				return true;
			}
		}

		return false;
	}

	private int getPrayerDrainEffect()
	{
		int drainEffect = 0;

		for (PrayerDrainEntry prayerDrainEntry : PrayerDrainEntry.values())
		{
			if (prayerDrainEntry.isActive(client))
			{
				drainEffect += prayerDrainEntry.getDrainEffect();
			}
		}

		return drainEffect;
	}

	private int getPrayerBonus()
	{
		ItemContainer equipped = client.getItemContainer(InventoryID.EQUIPMENT);
		if (equipped == null)
		{
			return 0;
		}

		int totalPrayerBonus = 0;
		for (Item item : equipped.getItems())
		{
			ItemStats itemStats = itemManager.getItemStats(item.getId());
			if (itemStats != null && itemStats.getEquipment() != null)
			{
				totalPrayerBonus += itemStats.getEquipment().getPrayer();
			}
		}

		return totalPrayerBonus;
	}

	private double getEstimatedPrayerSecondsRemaining(int currentPrayer, int prayerBonus, int drainEffect)
	{
		int drainResistance = 2 * prayerBonus + 60;
		return Math.max(0d, currentPrayer * 0.6d * ((double) drainResistance / drainEffect));
	}

	private void updateEnabledTimer(CombatPotionTimerType type, boolean enabled, int ticks)
	{
		if (!enabled || ticks <= 0)
		{
			if (enabled && ticks <= 0)
			{
				expireTimer(type);
			}
			else
			{
				removeTimer(type);
			}

			return;
		}

		updateTimer(type, ticks);
	}

	private void updateTimer(CombatPotionTimerType type, int ticks)
	{
		updateDurationTimer(type, Duration.of(ticks, GAME_TICKS), ticks);
	}

	private void updateDurationTimer(CombatPotionTimerType type, Duration duration, long sortValue)
	{
		if (!isTypeVisible(type) || sortValue <= 0)
		{
			removeTimer(type);
			return;
		}

		CombatPotionTimerInfoBox timer = timers.get(type);
		if (timer == null || sortValue > timer.getSortValue())
		{
			removeTimer(type);
			timer = new CombatPotionTimerInfoBox(type, duration, itemManager.getImage(type.getImageItemId()), this);
			infoBoxManager.addInfoBox(timer);
			timers.put(type, timer);
		}
		else
		{
			timer.updateDuration(duration);
		}

		timer.setSortValue(sortValue);
		if (isPotionTimerType(type) && isPositive(timer.getRemainingDuration()))
		{
			potionExpirySoundTriggered.remove(type);
		}
	}

	private void checkPotionExpirySounds()
	{
		potionExpirySoundTriggered.retainAll(timers.keySet());
		if (!config.soundPotionExpired())
		{
			potionExpirySoundTriggered.clear();
			return;
		}

		for (Map.Entry<CombatPotionTimerType, CombatPotionTimerInfoBox> entry : timers.entrySet())
		{
			CombatPotionTimerType type = entry.getKey();
			if (!isPotionTimerType(type))
			{
				continue;
			}

			CombatPotionTimerInfoBox timer = entry.getValue();
			Duration remaining = timer.getRemainingDuration();
			if (!isPositive(remaining) && !potionExpirySoundTriggered.contains(type))
			{
				potionExpirySoundTriggered.add(type);
				playWarningPing();
			}
			else if (isPositive(remaining))
			{
				potionExpirySoundTriggered.remove(type);
			}
		}
	}

	private void triggerPrayerExpiryPing()
	{
		if (!config.soundPotionExpired() || prayerExpirySoundTriggered)
		{
			return;
		}

		prayerExpirySoundTriggered = true;
		playWarningPing();
	}

	private void syncCannonState()
	{
		cannonballsLeft = client.getVarpValue(VarPlayerID.ROCKTHROWER);
		cannonPlaced = client.getVarpValue(VarPlayerID.DROPCANNON) == CANNON_STATE_PLACED;
		int cannonCoord = client.getVarpValue(VarPlayerID.OWNEDMCANNON);
		if (cannonCoord > 0)
		{
			cannonPosition = buildCannonWorldArea(WorldPoint.fromCoord(cannonCoord));
		}
	}

	private void updateCannonballs(int newCannonballsLeft)
	{
		int oldCannonballsLeft = cannonballsLeft;
		cannonballsLeft = newCannonballsLeft;
		if (newCannonballsLeft > oldCannonballsLeft)
		{
			cannonLoadTick = client.getTickCount();
			confirmLoadedCannonballType();
		}
		trackCannonballSupplyCost(oldCannonballsLeft, newCannonballsLeft);
		if (!cannonPlaced || !isCannonCurrentlyPlaced() || isCannonPickupSuppressed())
		{
			cannonEmptyWarningTriggered = false;
			pendingCannonEmptyWarningTick = -1;
			return;
		}

		if (cannonballsLeft > 0)
		{
			cannonEmptyWarningTriggered = false;
			pendingCannonEmptyWarningTick = -1;
			return;
		}

		if (oldCannonballsLeft > 0 || !cannonEmptyWarningTriggered)
		{
			pendingCannonEmptyWarningTick = client.getTickCount() + 2;
		}
	}

	private void checkPendingCannonEmptyWarning()
	{
		if (pendingCannonEmptyWarningTick < 0 || client.getTickCount() < pendingCannonEmptyWarningTick)
		{
			return;
		}

		pendingCannonEmptyWarningTick = -1;
		if (cannonPlaced && isCannonCurrentlyPlaced() && !isCannonPickupSuppressed() && cannonballsLeft <= 0)
		{
			triggerCannonEmptyWarning();
		}
	}

	private void triggerCannonEmptyWarning()
	{
		if (cannonEmptyWarningTriggered || !cannonPlaced || !isCannonCurrentlyPlaced() || isCannonPickupSuppressed())
		{
			return;
		}

		cannonEmptyWarningTriggered = true;
		if (config.warnCannonEmpty())
		{
			startFlashSequence(System.currentTimeMillis());
			showWarningPopup("Cannon", "Reload cannon.");
		}

		if (config.soundCannonEmpty())
		{
			playWarningPing();
		}

		if (config.notifyCannonWarnings())
		{
			notifier.notify("Your cannon is out of ammo.");
		}
	}

	private void setCannonNeedsRepair(boolean needsRepair)
	{
		cannonNeedsRepair = needsRepair;
		if (!needsRepair)
		{
			cannonRepairWarningTriggered = false;
			return;
		}

		if (!cannonRepairWarningTriggered)
		{
			cannonRepairWarningTriggered = true;
			if (config.warnCannonRepair())
			{
				startFlashSequence(System.currentTimeMillis());
				showWarningPopup("Cannon", "Repair cannon.");
			}

			if (config.notifyCannonWarnings())
			{
				notifier.notify("Your cannon needs repair.");
			}
		}
	}

	private void resetCannonState()
	{
		cannonPlaced = false;
		cannonPosition = null;
		cannonNeedsRepair = false;
		cannonEmptyWarningTriggered = false;
		cannonRepairWarningTriggered = false;
		cannonballsLeft = 0;
		pendingCannonEmptyWarningTick = -1;
		cannonballUsageSamples.clear();
		loadedCannonballItemId = ItemID.STEEL_CANNONBALL;
		cannonLoadTick = -1;
		removedCannonballItemId = -1;
		removedCannonballTick = -1;
	}

	private static boolean isMulticannonAmmo(int itemId)
	{
		return itemId == ItemID.STEEL_CANNONBALL || itemId == ItemID.GRANITE_CANNONBALL;
	}

	private void noteCannonballsLeftInventory(int itemId)
	{
		removedCannonballItemId = itemId;
		removedCannonballTick = client.getTickCount();
		confirmLoadedCannonballType();
	}

	// The cannon's ammo counter and the inventory update arrive separately, in either order.
	private void confirmLoadedCannonballType()
	{
		if (cannonLoadTick >= 0 && removedCannonballTick >= 0
			&& Math.abs(cannonLoadTick - removedCannonballTick) <= 1)
		{
			loadedCannonballItemId = removedCannonballItemId;
		}
	}

	private static WorldArea buildCannonWorldArea(WorldPoint worldPoint)
	{
		return new WorldArea(worldPoint.getX(), worldPoint.getY(), 3, 3, worldPoint.getPlane());
	}

	private void suppressCannonPickupWarnings()
	{
		cannonPickupSuppressUntilTick = client.getTickCount() + CANNON_PICKUP_SUPPRESS_TICKS;
		pendingCannonEmptyWarningTick = -1;
		cannonEmptyWarningTriggered = false;
	}

	private boolean isCannonPickupSuppressed()
	{
		return cannonPickupSuppressUntilTick >= client.getTickCount();
	}

	private void handleCannonChatMessage(String message)
	{
		if (message.contains("your cannon is out of ammo"))
		{
			if (cannonPlaced && isCannonCurrentlyPlaced() && !isCannonPickupSuppressed())
			{
				triggerCannonEmptyWarning();
			}
			return;
		}

		if (message.contains("pick") && message.contains("cannon"))
		{
			suppressCannonPickupWarnings();
			resetCannonState();
			return;
		}

		if (cannonPlaced && (message.contains("cannon has broken") || message.contains("cannon has decayed")))
		{
			setCannonNeedsRepair(true);
			return;
		}

		if (message.contains("repair") && message.contains("cannon"))
		{
			setCannonNeedsRepair(false);
		}
	}

	private boolean isOwnBrokenCannon(GameObject gameObject)
	{
		if (gameObject == null
			|| !cannonPlaced
			|| cannonPosition == null
			|| gameObject.getId() != ObjectID.BROKEN_MULTICANNON)
		{
			return false;
		}

		return cannonPosition.contains2D(gameObject.getWorldLocation());
	}

	private void updateTradeButtonClock()
	{
		ChatTabDisplay display = config.tradeChatTabDisplay();
		if (!isToolkitUiReady() || chatTabOverridesSuppressed || isOtherPluginChatTabsSuppressed()
			|| !config.chatTabOverridesEnabled() || display == ChatTabDisplay.VANILLA)
		{
			restoreChatTabOverride(ComponentID.CHATBOX_TAB_TRADE);
			return;
		}
		if (display != ChatTabDisplay.AUTOMATIC)
		{
			applyConfiguredChatTab(ComponentID.CHATBOX_TAB_TRADE, "trade", display);
			return;
		}

		String clockText = LocalTime.now().format(TRADE_CLOCK_FORMATTER);
		applyChatTabOverride(ComponentID.CHATBOX_TAB_TRADE, "trade", clockText, DEFAULT_CHAT_TAB_COLOR);
	}

	private void updateChatTabTrackers()
	{
		if (!isToolkitUiReady() || chatTabOverridesSuppressed || isOtherPluginChatTabsSuppressed()
			|| !config.chatTabOverridesEnabled())
		{
			restoreChatTabTrackerOverrides();
			return;
		}

		updateChatTabTrackerOrder();
		int automaticSlot = 0;

		for (int i = 0; i < CHAT_TAB_TRACKER_SLOT_COMPONENTS.length; i++)
		{
			int componentId = CHAT_TAB_TRACKER_SLOT_COMPONENTS[i];
			ChatTabDisplay display = getConfiguredChatTabDisplay(i);
			if (display != ChatTabDisplay.AUTOMATIC)
			{
				applyConfiguredChatTab(componentId, CHAT_TAB_TRACKER_SLOT_NAMES[i], display);
				continue;
			}
			ChatTabTrackerType trackerType = automaticSlot < activeChatTabTrackerOrder.size()
				? activeChatTabTrackerOrder.get(automaticSlot++)
				: null;

			if (trackerType == null)
			{
				restoreChatTabOverride(componentId);
				continue;
			}

			applyChatTabTrackerOverride(componentId, CHAT_TAB_TRACKER_SLOT_NAMES[i], getChatTabTrackerText(trackerType), getChatTabTrackerLabel(trackerType), getChatTabTrackerColor(trackerType));
		}
	}

	private ChatTabDisplay getConfiguredChatTabDisplay(int slot)
	{
		switch (slot)
		{
			case 0: return config.clanChatTabDisplay();
			case 1: return config.channelChatTabDisplay();
			case 2: return config.privateChatTabDisplay();
			case 3: return config.publicChatTabDisplay();
			case 4: return config.gameChatTabDisplay();
			default: return ChatTabDisplay.VANILLA;
		}
	}

	private void applyConfiguredChatTab(int componentId, String tabName, ChatTabDisplay display)
	{
		if (display == null || display == ChatTabDisplay.VANILLA)
		{
			restoreChatTabOverride(componentId);
			return;
		}
		if (display == ChatTabDisplay.CLOCK)
		{
			applyChatTabOverride(componentId, tabName, LocalTime.now().format(TRADE_CLOCK_FORMATTER), DEFAULT_CHAT_TAB_COLOR);
			return;
		}
		String label;
		long value;
		int color = COMBAT_XP_TRACKER_COLOR;
		switch (display)
		{
			case LOOT: value = npcLootValue; label = "Loot"; color = LOOT_TRACKER_COLOR; break;
			case SUPPLY_COST: value = supplyCostValue; label = "Cost"; color = SUPPLY_TRACKER_COLOR; break;
			case DEATH_FEES: value = deathFeesValue; label = "Death fees"; color = SUPPLY_TRACKER_COLOR; break;
			case NET_PROFIT:
				value = getChatNetProfit(); label = "Profit";
				color = value < 0 ? SUPPLY_TRACKER_COLOR : LOOT_TRACKER_COLOR; break;
			case COMBAT_XP: value = getCombatXpGained(); label = "Combat"; break;
			case SLAYER_XP: value = slayerXpGained; label = "Slayer"; color = SLAYER_XP_TRACKER_COLOR; break;
			case TOP_XP_SKILL: value = getTopXpSkillValue(); label = getTopXpSkill() == null ? "Top skill" : getTopXpSkillText(); break;
			default:
				Skill skill = Skill.valueOf(display.name().replace("_XP", ""));
				value = combatXpGainedBySkill.getOrDefault(skill, 0L);
				label = skill.getName();
		}
		applyChatTabTrackerOverride(componentId, tabName, formatShortValue(value), label, color);
	}

	private boolean isCannonCurrentlyPlaced()
	{
		return client.getVarpValue(VarPlayerID.DROPCANNON) == CANNON_STATE_PLACED;
	}

	private void restoreChatTabTrackerOverrides()
	{
		for (int componentId : CHAT_TAB_TRACKER_SLOT_COMPONENTS)
		{
			restoreChatTabOverride(componentId);
		}
	}

	private void updateChatTabTrackerOrder()
	{
		for (ChatTabTrackerType trackerType : ChatTabTrackerType.values())
		{
			boolean active = isChatTabTrackerActive(trackerType);
			if (active && !activeChatTabTrackerOrder.contains(trackerType))
			{
				activeChatTabTrackerOrder.add(trackerType);
			}
			else if (!active)
			{
				activeChatTabTrackerOrder.remove(trackerType);
			}
		}
	}

	private boolean isChatTabTrackerActive(ChatTabTrackerType trackerType)
	{
		switch (trackerType)
		{
			case LOOT:
				return npcLootValue > 0;
			case SUPPLY_COST:
				return supplyCostValue > 0;
			case COMBAT_XP:
				return getCombatXpGained() > 0;
			case SLAYER_XP:
				return slayerXpGained > 0;
			case TOP_XP_SKILL:
				return getTopXpSkill() != null;
			default:
				return false;
		}
	}

	private String getChatTabTrackerText(ChatTabTrackerType trackerType)
	{
		switch (trackerType)
		{
			case LOOT:
				return formatShortValue(npcLootValue);
			case SUPPLY_COST:
				return formatShortValue(supplyCostValue);
			case COMBAT_XP:
				return formatShortValue(getCombatXpGained());
			case SLAYER_XP:
				return formatShortValue(slayerXpGained);
			case TOP_XP_SKILL:
				return formatShortValue(getTopXpSkillValue());
			default:
				return "";
		}
	}

	private int getChatTabTrackerColor(ChatTabTrackerType trackerType)
	{
		switch (trackerType)
		{
			case LOOT:
				return LOOT_TRACKER_COLOR;
			case SUPPLY_COST:
				return SUPPLY_TRACKER_COLOR;
			case COMBAT_XP:
				return COMBAT_XP_TRACKER_COLOR;
			case SLAYER_XP:
				return SLAYER_XP_TRACKER_COLOR;
			case TOP_XP_SKILL:
				return COMBAT_XP_TRACKER_COLOR;
			default:
				return DEFAULT_CHAT_TAB_COLOR;
		}
	}

	private String getChatTabTrackerLabel(ChatTabTrackerType trackerType)
	{
		switch (trackerType)
		{
			case LOOT:
				return "Loot";
			case SUPPLY_COST:
				return "Cost";
			case COMBAT_XP:
				return "Combat";
			case SLAYER_XP:
				return "Slayer";
			case TOP_XP_SKILL:
				return getTopXpSkillText();
			default:
				return "";
		}
	}

	private void applyChatTabOverride(int componentId, String tabName, String text, int textColor)
	{
		Widget tab = client.getWidget(componentId);
		if (tab == null)
		{
			return;
		}
		prepareChatTabOverride(componentId, tab);

		List<Widget> widgets = new ArrayList<>();
		collectChatTabWidgets(tab, widgets, Collections.newSetFromMap(new IdentityHashMap<>()));
		Widget textWidget = findChatTabTextWidget(widgets, tabName);
		boolean appliedToTextWidget = false;

		for (Widget widget : widgets)
		{
			String widgetText = widget.getText();
			if (widgetText == null || widgetText.isEmpty())
			{
				continue;
			}

			rememberChatTabWidget(componentId, widget);
			if (!appliedToTextWidget && widget == textWidget)
			{
				if (!text.equals(widgetText))
				{
					widget.setText(text);
				}

				applyChatTabStyle(widget, textColor);
				appliedToTextWidget = true;
			}
			else
			{
				widget.setText("");
			}
		}

		if (!appliedToTextWidget)
		{
			rememberChatTabWidget(componentId, tab);
			tab.setText(text);
			applyChatTabStyle(tab, textColor);
		}
	}

	private void applyChatTabTrackerOverride(int componentId, String tabName, String valueText, String labelText, int textColor)
	{
		Widget tab = client.getWidget(componentId);
		if (tab == null)
		{
			return;
		}
		prepareChatTabOverride(componentId, tab);

		List<Widget> widgets = new ArrayList<>();
		collectChatTabWidgets(tab, widgets, Collections.newSetFromMap(new IdentityHashMap<>()));
		List<Widget> textWidgets = findChatTabTextWidgets(widgets, tabName);
		if (textWidgets.isEmpty())
		{
			rememberChatTabWidget(componentId, tab);
			tab.setText(valueText + "<br>" + labelText);
			applyChatTabValueStyle(tab, textColor);
			tab.setOriginalHeight(CHAT_TAB_TRACKER_TEXT_HEIGHT * 2);
			tab.setHeight(CHAT_TAB_TRACKER_TEXT_HEIGHT * 2);
			return;
		}

		Widget valueWidget = textWidgets.get(0);
		Widget labelWidget = textWidgets.size() > 1 ? textWidgets.get(1) : null;
		int textX = valueWidget.getOriginalX();
		int textWidth = valueWidget.getOriginalWidth() > 0 ? valueWidget.getOriginalWidth() : valueWidget.getWidth();

		for (Widget widget : widgets)
		{
			String widgetText = widget.getText();
			if (widgetText == null || widgetText.isEmpty())
			{
				continue;
			}

			rememberChatTabWidget(componentId, widget);
			if (widget == valueWidget)
			{
				if (!valueText.equals(widgetText))
				{
					widget.setText(valueText);
				}

				applyChatTabValueStyle(widget, textColor);
				positionChatTabTrackerText(widget, textX, CHAT_TAB_VALUE_Y_OFFSET, textWidth);
			}
			else if (widget == labelWidget)
			{
				if (!labelText.equals(widgetText))
				{
					widget.setText(labelText);
				}

				applyChatTabLabelStyle(widget);
				positionChatTabTrackerText(widget, textX, CHAT_TAB_LABEL_Y_OFFSET, textWidth);
			}
			else
			{
				widget.setText("");
			}
		}

		if (labelWidget == null)
		{
			valueWidget.setText(valueText + "<br>" + labelText);
			applyChatTabValueStyle(valueWidget, textColor);
			valueWidget.setOriginalHeight(CHAT_TAB_TRACKER_TEXT_HEIGHT * 2);
			valueWidget.setHeight(CHAT_TAB_TRACKER_TEXT_HEIGHT * 2);
		}
	}

	private void collectChatTabWidgets(Widget widget, List<Widget> widgets, Set<Widget> visitedWidgets)
	{
		if (widget == null || !visitedWidgets.add(widget))
		{
			return;
		}

		widgets.add(widget);
		collectChatTabWidgets(widget.getChildren(), widgets, visitedWidgets);
		collectChatTabWidgets(widget.getDynamicChildren(), widgets, visitedWidgets);
		collectChatTabWidgets(widget.getStaticChildren(), widgets, visitedWidgets);
		collectChatTabWidgets(widget.getNestedChildren(), widgets, visitedWidgets);
	}

	private void collectChatTabWidgets(Widget[] widgets, List<Widget> collectedWidgets, Set<Widget> visitedWidgets)
	{
		if (widgets == null)
		{
			return;
		}

		for (Widget widget : widgets)
		{
			collectChatTabWidgets(widget, collectedWidgets, visitedWidgets);
		}
	}

	private Widget findChatTabTextWidget(List<Widget> widgets, String tabName)
	{
		Widget firstTextWidget = null;
		for (Widget widget : widgets)
		{
			String text = widget.getText();
			if (text == null || text.isBlank())
			{
				continue;
			}

			if (firstTextWidget == null)
			{
				firstTextWidget = widget;
			}

			String cleanText = Text.removeTags(text).toLowerCase(Locale.ENGLISH);
			if (cleanText.contains(tabName))
			{
				return widget;
			}
		}

		return firstTextWidget;
	}

	private List<Widget> findChatTabTextWidgets(List<Widget> widgets, String tabName)
	{
		List<Widget> textWidgets = new ArrayList<>();
		List<Widget> matchingWidgets = new ArrayList<>();
		for (Widget widget : widgets)
		{
			String text = widget.getText();
			if (text == null || text.isBlank())
			{
				continue;
			}

			textWidgets.add(widget);
			String cleanText = Text.removeTags(text).toLowerCase(Locale.ENGLISH);
			if (cleanText.contains(tabName))
			{
				matchingWidgets.add(widget);
			}
		}

		if (matchingWidgets.size() >= 2)
		{
			return matchingWidgets;
		}

		if (matchingWidgets.size() == 1 && textWidgets.size() >= 2)
		{
			int index = textWidgets.indexOf(matchingWidgets.get(0));
			if (index >= 0 && index + 1 < textWidgets.size())
			{
				return textWidgets.subList(index, index + 2);
			}
		}

		return textWidgets.size() > 2 ? textWidgets.subList(0, 2) : textWidgets;
	}

	private void prepareChatTabOverride(int componentId, Widget tab)
	{
		if (chatTabRoots.containsKey(componentId) && chatTabRoots.get(componentId) != tab)
		{
			restoreChatTabOverride(componentId);
		}
		chatTabRoots.put(componentId, tab);
	}

	private void rememberChatTabWidget(int componentId, Widget widget)
	{
		chatTabOriginalStates.computeIfAbsent(componentId, id -> new IdentityHashMap<>())
			.computeIfAbsent(widget, PvmChatTabWidgetState::new);
	}

	private void applyChatTabStyle(Widget widget, int textColor)
	{
		applyChatTabValueStyle(widget, textColor);
	}

	private void applyChatTabValueStyle(Widget widget, int textColor)
	{
		widget.setFontId(FontID.PLAIN_12);
		widget.setTextColor(textColor);
		widget.setTextShadowed(true);
		widget.setXTextAlignment(1);
		widget.setYTextAlignment(1);
	}

	private void applyChatTabLabelStyle(Widget widget)
	{
		widget.setFontId(FontID.PLAIN_11);
		widget.setTextColor(CHAT_TAB_LABEL_COLOR);
		widget.setTextShadowed(true);
		widget.setXTextAlignment(1);
		widget.setYTextAlignment(1);
	}

	private void positionChatTabTrackerText(Widget widget, int x, int y, int width)
	{
		widget.setOriginalX(x);
		widget.setRelativeX(x);
		widget.setOriginalY(y);
		widget.setRelativeY(y);
		if (width > 0)
		{
			widget.setOriginalWidth(width);
			widget.setWidth(width);
		}

		widget.setOriginalHeight(CHAT_TAB_TRACKER_TEXT_HEIGHT);
		widget.setHeight(CHAT_TAB_TRACKER_TEXT_HEIGHT);
	}

	private void updateChatTabTrackersLater()
	{
		clientThread.invokeLater(() ->
		{
			if (started)
			{
				restoreChatTabOverrides();
				updateTradeButtonClock();
				updateChatTabTrackers();
			}
		});
	}

	private void refreshToolkitUiOwnershipLater()
	{
		clientThread.invokeLater(() ->
		{
			if (!started)
			{
				return;
			}

			syncInventoryInfoBox();
			updateChatTabTrackers();
		});
	}

	private void finishShutdownOnClientThreadLater()
	{
		int generation = toolkitUiGeneration;
		AtomicBoolean cleanedUp = new AtomicBoolean();
		Runnable cleanup = () ->
		{
			if (cleanedUp.compareAndSet(false, true))
			{
				saveAndClearStateAfterShutdown();
			}
		};
		pendingShutdownCleanup = cleanup;
		clientThread.invokeLater(() ->
		{
			cleanup.run();
			if (started || generation != toolkitUiGeneration)
			{
				return;
			}
			// Keep the disabled status published while PvM is stopped. Skilling
			// must restore native tabs instead of taking over these widgets.
			setSharedChatTabSuppression(true);

			restoreChatTabOverrides();
			removeInventoryInfoBox();
			if (!ownsToolkitUi())
			{
				return;
			}

			if (isToolkitPluginEnabled(SKILLING_PLUGIN_CLASS_NAME))
			{
				long nowMillis = System.currentTimeMillis();
				configManager.setConfiguration(
					TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_TICK_KEY, Integer.toString(client.getTickCount()));
				configManager.setConfiguration(
					TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_SOURCE_KEY, TOOLKIT_UI_SOURCE_ACTIVITY);
				configManager.setConfiguration(
					TOOLKIT_UI_COORDINATION_GROUP,
					TOOLKIT_UI_OWNER_LEASE_UNTIL_KEY,
					Long.toString(ToolkitUiLeasePolicy.newLeaseUntil(nowMillis, TOOLKIT_UI_ACTIVITY_LEASE_MILLIS)));
				configManager.setConfiguration(
					TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_KEY, TOOLKIT_UI_OWNER_SKILLING);
			}
			else
			{
				configManager.unsetConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_KEY);
				configManager.unsetConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_TICK_KEY);
				configManager.unsetConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_SOURCE_KEY);
				configManager.unsetConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_LEASE_UNTIL_KEY);
			}
		});
	}

	private void restoreChatTabOverride(int componentId)
	{
		Map<Widget, PvmChatTabWidgetState> states = chatTabOriginalStates.remove(componentId);
		if (states != null)
		{
			states.values().forEach(PvmChatTabWidgetState::restore);
		}
		chatTabRoots.remove(componentId);
	}

	private void restoreChatTabOverrides()
	{
		for (Integer componentId : new ArrayList<>(chatTabOriginalStates.keySet()))
		{
			restoreChatTabOverride(componentId);
		}
		forgetChatTabOverrideState();
	}

	private void forgetChatTabOverrideState()
	{
		chatTabOriginalStates.clear();
		chatTabRoots.clear();
	}

	private void loadTrackerValues()
	{
		loadLootTrackerValue();
		loadSupplyCostTrackerValue();
		loadCombatXpTrackerValues();
		loadSlayerXpTrackerValue();
		deathFeesValue = isForeverTrackerMode() ? getStats(PvmToolsStatsPeriod.ALL_TIME).getDeathFeesValue() : 0L;
		syncTrackerSkillBaselines();
		trackerValuesLoaded = true;
	}

	private PvmAccountPersistence accountPersistence()
	{
		if (accountPersistence == null)
		{
			accountPersistence = new PvmAccountPersistence(configManager);
		}
		return accountPersistence;
	}

	private String readAccountValue(String key)
	{
		return accountPersistence().read(key);
	}

	private void writeAccountValue(String key, String value)
	{
		accountPersistence().write(key, value);
	}

	private boolean isAccountActivityReady()
	{
		if (accountPersistence().needsReload())
		{
			synchronizeAccountPersistence(false);
			// Discard this ambiguous transition event before walking any old-account
			// pending lists. Later events use the new account's clean baselines.
			return false;
		}
		return accountPersistence().hasProfile();
	}

	private void synchronizeAccountPersistence(boolean force)
	{
		PvmAccountPersistence persistence = accountPersistence();
		if (!force && !persistence.needsReload())
		{
			return;
		}

		// RuneLite may already have selected the next account/config profile. These
		// writes still use the captured old RuneScape profile, never that new one.
		if (persistence.hasProfile())
		{
			flushDeathFeePayments();
			pauseCurrentSlayerTaskTimer();
			persistCurrentSlayerTaskState();
			persistSlayerTaskHistory();
			checkpointStatsPersistence(System.currentTimeMillis(), true);
			checkpointTrackerPersistence(System.currentTimeMillis(), true);
		}

		statsByPeriod.clear();
		statsPersistenceCheckpoint.reset();
		trackerValuesLoaded = false;
		lootTrackerPersistenceDirty = false;
		supplyTrackerPersistenceDirty = false;
		combatXpTrackerPersistenceDirty = false;
		slayerXpTrackerPersistenceDirty = false;
		trackerPersistenceLastMillis = System.currentTimeMillis();
		clearCurrentSlayerTaskState();
		taskHistory.clear();
		clearNpcDropTracking();
		clearTimers();
		resetFamilyState();
		activeChatTabTrackerOrder.clear();
		lastToolkitActivityCheckMillis = 0L;
		lastCombatActivityTick = Integer.MIN_VALUE;
		if (supplyUsageTracker != null)
		{
			supplyUsageTracker.reset();
		}

		persistence.selectCurrentProfile();
		accountPersistenceGeneration++;
		loadTrackerValues();
		loadStatsValues();
		loadCurrentSlayerTaskState();
		loadSlayerTaskHistory();
		loadCombatLootExclusions();
		reloadIgnoredSupplyItems();
		reconcileLifetimeTrackers();
		beginXpTrackerInitialization();
		refreshStatsPanel(true);
		updateChatTabTrackersLater();
	}

	private void loadStatsValues()
	{
		for (PvmToolsStatsPeriod period : PvmToolsStatsPeriod.values())
		{
			statsByPeriod.put(period, PvmToolsStats.deserialize(getSavedStatsValue(period), getCurrentStatsPeriodId(period)));
			// Rewrite sanitized data so removed legacy-only loot cannot return on the next startup.
			persistStatsValue(period);
		}
		refreshStatsPanel();
	}

	private void reconcileLifetimeTrackers()
	{
		if (!isForeverTrackerMode() || !accountPersistence().hasProfile())
		{
			return;
		}
		PvmToolsStats lifetime = getStats(PvmToolsStatsPeriod.ALL_TIME);
		if (lifetime.recoverLifetimeTrackerTotals(npcLootValue, supplyCostValue, combatXpGainedBySkill, slayerXpGained))
		{
			persistStatsValue(PvmToolsStatsPeriod.ALL_TIME);
		}
		npcLootValue = lifetime.getLootValue();
		supplyCostValue = lifetime.getSupplyCostValue();
		for (Skill skill : COMBAT_TRACKER_SKILLS)
		{
			combatXpGainedBySkill.put(skill, lifetime.getCombatXp(skill));
		}
		slayerXpGained = lifetime.getSlayerXp();
		persistLootTrackerValue();
		persistSupplyCostTrackerValue();
		persistCombatXpTrackerValues();
		persistSlayerXpTrackerValue();
	}

	PvmToolsStats getStatsSnapshot(PvmToolsStatsPeriod period)
	{
		return getStats(period).copy();
	}

	PvmTaskSnapshot getCurrentSlayerTaskSnapshot()
	{
		return buildCurrentSlayerTaskSnapshot();
	}

	List<PvmTaskHistoryEntry> getTaskHistorySnapshot()
	{
		return new ArrayList<>(taskHistory);
	}

	void capturePanelSnapshot(PvmToolsStatsPeriod period, Consumer<PvmToolsPanelSnapshot> callback)
	{
		clientThread.invokeLater(() ->
		{
			if (!started)
			{
				callback.accept(null);
				return;
			}
			callback.accept(new PvmToolsPanelSnapshot(
				period,
				getStatsSnapshot(period),
				getCurrentSlayerTaskSnapshot(),
				getTaskHistorySnapshot(),
				getCannonEstimateText(),
				excludedCombatLootItems));
		});
	}

	void clearTaskHistory()
	{
		long generation = accountPersistenceGeneration;
		clientThread.invokeLater(() ->
		{
			if (started && generation == accountPersistenceGeneration && !accountPersistence().needsReload())
			{
				taskHistory.clear();
				persistSlayerTaskHistory();
				refreshStatsPanel(true);
			}
		});
	}

	boolean isAdvancedPanelMode()
	{
		return config.panelMode() == ToolkitPanelMode.ADVANCED;
	}

	String getCannonEstimateText()
	{
		if (!cannonPlaced)
		{
			return NO_CANNON_TEXT;
		}

		if (cannonballsLeft <= 0)
		{
			return "Empty";
		}

		double ballsPerSecond = getCannonballsPerSecond(System.currentTimeMillis());
		if (ballsPerSecond <= 0d)
		{
			return "Measuring...";
		}

		return formatDurationShort(Math.round(cannonballsLeft / ballsPerSecond));
	}

	boolean isPotionTimersQuickEnabled()
	{
		return config.showPotionTimers();
	}

	void setPotionTimersQuickEnabled(boolean enabled)
	{
		setBooleanConfig("showPotionTimers", enabled);
		// The config handler applies timer changes on the client thread.
	}

	boolean isScreenWarningsQuickEnabled()
	{
		return config.flashScreenWarning();
	}

	void setScreenWarningsQuickEnabled(boolean enabled)
	{
		setBooleanConfig("flashScreenWarning", enabled);
	}

	boolean isDropAlertQuickEnabled()
	{
		return config.valuableDropFlash() || config.valuableDropSound();
	}

	void setDropAlertQuickEnabled(boolean enabled)
	{
		setBooleanConfig("valuableDropFlash", enabled);
		setBooleanConfig("valuableDropSound", enabled);
	}

	boolean isCannonWarningsQuickEnabled()
	{
		return config.warnCannonEmpty() || config.warnCannonRepair();
	}

	void setCannonWarningsQuickEnabled(boolean enabled)
	{
		setBooleanConfig("warnCannonEmpty", enabled);
		setBooleanConfig("warnCannonRepair", enabled);
	}

	boolean isSuperiorAlertsQuickEnabled()
	{
		return config.flashSuperiorSpawns() || config.superiorExamineHints();
	}

	void setSuperiorAlertsQuickEnabled(boolean enabled)
	{
		setBooleanConfig("flashSuperiorSpawns", enabled);
		setBooleanConfig("superiorExamineHints", enabled);
	}

	boolean isSlayerTrackingQuickEnabled()
	{
		return config.slayerTrackingEnabled();
	}

	void setSlayerTrackingQuickEnabled(boolean enabled)
	{
		setBooleanConfig("slayerTrackingEnabled", enabled);
		refreshStatsPanel(true);
	}

	boolean isInventorySpacesQuickEnabled()
	{
		return config.showInventorySpaces();
	}

	void setInventorySpacesQuickEnabled(boolean enabled)
	{
		setBooleanConfig("showInventorySpaces", enabled);
		clientThread.invokeLater(() ->
		{
			if (!started)
			{
				return;
			}
			if (enabled)
			{
				syncInventoryInfoBox();
			}
			else
			{
				removeInventoryInfoBox();
			}
		});
	}

	boolean isChatTrackersQuickEnabled()
	{
		return !chatTabOverridesSuppressed && config.chatTabOverridesEnabled();
	}

	void setChatTrackersQuickEnabled(boolean enabled)
	{
		setBooleanConfig("chatTabOverridesEnabled", enabled);
		updateChatTabTrackersLater();
	}

	String getDropAlertThresholdText()
	{
		return QuantityFormatter.quantityToStackSize(Math.max(0, config.valuableDropThreshold())).toLowerCase(Locale.ENGLISH) + " gp";
	}

	private void setBooleanConfig(String key, boolean enabled)
	{
		if ("chatTabOverridesEnabled".equals(key))
		{
			chatTabOverridesSuppressed = !enabled;
			setSharedChatTabSuppression(chatTabOverridesSuppressed);
		}
		configManager.setConfiguration(PvmToolsConfig.GROUP, key, enabled);
		refreshStatsPanel();
		syncAllTimersLater();
	}

	private void setSharedChatTabSuppression(boolean suppressed)
	{
		configManager.setConfiguration(
			TOOLKIT_UI_COORDINATION_GROUP,
			TOOLKIT_UI_PVM_CHAT_TABS_DISABLED_KEY,
			suppressed);
	}

	private boolean isOtherPluginChatTabsSuppressed()
	{
		// The flag stays behind when Skilling Toolkit is stopped or uninstalled.
		return Boolean.parseBoolean(configManager.getConfiguration(
				TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_SKILLING_CHAT_TABS_DISABLED_KEY))
			&& isToolkitPluginEnabled(SKILLING_PLUGIN_CLASS_NAME);
	}

	private PvmToolsStats getStats(PvmToolsStatsPeriod period)
	{
		String currentPeriodId = getCurrentStatsPeriodId(period);
		PvmToolsStats stats = statsByPeriod.get(period);
		if (stats == null || !currentPeriodId.equals(stats.getPeriodId()))
		{
			stats = PvmToolsStats.deserialize(getSavedStatsValue(period), currentPeriodId);
			statsByPeriod.put(period, stats);
			persistStatsValue(period);
		}

		return stats;
	}

	private String getCurrentStatsPeriodId(PvmToolsStatsPeriod period)
	{
		return period.getCurrentPeriodId(LocalDate.now());
	}

	private String getSavedStatsValue(PvmToolsStatsPeriod period)
	{
		switch (period)
		{
			case DAY:
				return readAccountValue(SAVED_STATS_DAY_KEY);
			case WEEK:
				return readAccountValue(SAVED_STATS_WEEK_KEY);
			case MONTH:
				return readAccountValue(SAVED_STATS_MONTH_KEY);
			case YEAR:
				return readAccountValue(SAVED_STATS_YEAR_KEY);
			case ALL_TIME:
			default:
				return readAccountValue(SAVED_STATS_ALL_TIME_KEY);
		}
	}

	private void addLootStats(int itemId, long quantity, long value, String sourceName)
	{
		addLootStats(itemId, quantity, value, sourceName, !isSlayerTaskWrappingUp());
	}

	private void addLootStats(int itemId, long quantity, long value, String sourceName, boolean mayCountForTask)
	{
		if (config.slayerTrackingEnabled() && mayCountForTask
			&& isCurrentTaskTarget(sourceName != null ? sourceName : activeCombatLootSourceName))
		{
			resumeCurrentSlayerTaskTimer();
			currentSlayerTaskLootValue += Math.max(0L, value);
		}
		for (PvmToolsStatsPeriod period : PvmToolsStatsPeriod.values())
		{
			getStats(period).addLoot(itemId, quantity, value);
			persistStatsValue(period);
		}
		markCurrentSlayerTaskStateDirty();
	}

	private void addCombatLootStats(String sourceName, int combatLevel, List<PvmDropStat> drops, boolean countKill)
	{
		long timestamp = System.currentTimeMillis();
		for (PvmToolsStatsPeriod period : PvmToolsStatsPeriod.values())
		{
			getStats(period).addCombatLoot(sourceName, combatLevel, drops, timestamp, countKill);
			persistStatsValue(period);
		}
		refreshStatsPanel();
	}

	// Overlays ask every frame, and parsing the Ground Items lists that often is wasted work.
	GroundItemVisibilityFilter getGroundItemVisibilityFilter()
	{
		int tick = client.getTickCount();
		if (groundItemVisibilityFilter == null || groundItemVisibilityFilterTick != tick)
		{
			groundItemVisibilityFilter = GroundItemVisibilityFilter.load(configManager, itemManager);
			groundItemVisibilityFilterTick = tick;
		}
		return groundItemVisibilityFilter;
	}

	private boolean isCombatSourceActive()
	{
		return !activeCombatLootSourceName.isBlank()
			&& activeCombatLootSourceTick >= 0
			&& client.getTickCount() - activeCombatLootSourceTick <= ACTIVE_COMBAT_SOURCE_TICK_WINDOW;
	}

	private boolean isFightingCurrentTaskTarget()
	{
		return !isSlayerTaskWrappingUp() && isCombatSourceActive() && isCurrentTaskTarget(activeCombatLootSourceName);
	}

	private boolean hasCurrentTaskTargetInScene()
	{
		if (slayerPluginService == null || currentSlayerTaskName.isBlank() || isSlayerTaskWrappingUp())
		{
			return false;
		}

		for (NPC npc : slayerPluginService.getTargets())
		{
			if (npc != null && isCurrentTaskTarget(npc.getName()))
			{
				return true;
			}
		}
		return false;
	}

	private boolean isCurrentTaskTarget(String npcName)
	{
		return isSlayerTaskTarget(npcName, currentSlayerTaskName, currentSlayerTaskTargetNames);
	}

	static boolean isSlayerTaskTarget(String npcName, String taskName, Set<String> targetNames)
	{
		if (npcName == null || npcName.isBlank() || taskName == null || taskName.isBlank())
		{
			return false;
		}

		String name = npcName.trim().toLowerCase(Locale.ENGLISH);
		String task = taskName.trim().toLowerCase(Locale.ENGLISH);
		if (targetNames.contains(name) || SlayerTaskBosses.countsFor(task, name))
		{
			return true;
		}

		// Covers monsters named after the task, also when RuneLite cannot list the targets.
		// Boss tasks are saved with an article, such as "The Giant Mole". The task has to
		// match whole words, or "Ents" would claim a Tormented Demon and "Rats" a Pirate.
		// The name is tried as saved too, since "Cerberus" is not a plural.
		String plain = task.replaceFirst("^the ", "");
		return containsWords(name, plain) || containsWords(name, plain.replaceAll("s$", ""));
	}

	private static boolean containsWords(String text, String words)
	{
		if (words.isEmpty())
		{
			return false;
		}
		for (int index = text.indexOf(words); index >= 0; index = text.indexOf(words, index + 1))
		{
			int end = index + words.length();
			boolean startsWord = index == 0 || !Character.isLetter(text.charAt(index - 1));
			boolean endsWord = end == text.length() || !Character.isLetter(text.charAt(end));
			if (startsWord && endsWord)
			{
				return true;
			}
		}
		return false;
	}

	private void syncSlayerTaskTargetNames()
	{
		if (slayerPluginService == null || currentSlayerTaskName.isBlank())
		{
			return;
		}

		// RuneLite knows which monsters count for a task and lists those in the scene, apart
		// from bosses that only become attackable later; SlayerTaskBosses covers those.
		for (NPC npc : slayerPluginService.getTargets())
		{
			if (npc.getName() != null)
			{
				currentSlayerTaskTargetNames.add(Text.removeTags(npc.getName()).trim().toLowerCase(Locale.ENGLISH));
			}
		}
	}

	private void addSupplyCostStats(long value, long count, SupplyCostType type)
	{
		boolean countedOnTask = config.slayerTrackingEnabled() && (isFightingCurrentTaskTarget()
			|| (type == SupplyCostType.POTION && hasCurrentTaskTargetInScene()));
		if (countedOnTask)
		{
			resumeCurrentSlayerTaskTimer();
			addCurrentTaskSupplyCost(value, count, type);
		}
		// Inside a raid the supplies belong to the raid, whose loot comes from one chest at
		// the end, not to whichever boss is being fought when a dose is drunk.
		String raidName = currentRaidName();
		if (raidName == null && isCombatSourceActive())
		{
			// The Barrows brothers are paid for by the chest, like a raid's bosses.
			raidName = PvmRaidLoot.activityForMonster(activeCombatLootSourceName);
		}
		boolean attributeToCombatSource = raidName != null || isCombatSourceActive();
		if (type == SupplyCostType.POTION && (!countedOnTask || !attributeToCombatSource)
			&& !isInventoryTransferInterfaceOpen())
		{
			// A potion drunk just before the first hit belongs to the fight that follows.
			int tick = client.getTickCount();
			prefightPotions.removeIf(potion -> !isPrefightPotionFresh(tick - potion.tick));
			prefightPotions.add(new PrefightPotion(tick, value, count, !countedOnTask, !attributeToCombatSource));
		}
		String costSourceName = raidName != null ? raidName : activeCombatLootSourceName;
		int costSourceLevel = raidName != null ? 0 : activeCombatLootSourceLevel;
		for (PvmToolsStatsPeriod period : PvmToolsStatsPeriod.values())
		{
			getStats(period).addSupplyCost(value, count, type);
			if (attributeToCombatSource)
			{
				getStats(period).addCombatSupplyCost(costSourceName, costSourceLevel, Math.max(0L, value));
			}
			persistStatsValue(period);
		}
		markCurrentSlayerTaskStateDirty();
	}

	private void addCombatXpStats(Skill skill, long xp)
	{
		lastCombatXpTick = client.getTickCount();
		if (config.slayerTrackingEnabled() && isFightingCurrentTaskTarget())
		{
			resumeCurrentSlayerTaskTimer();
			currentSlayerTaskCombatXp += Math.max(0L, xp);
		}
		for (PvmToolsStatsPeriod period : PvmToolsStatsPeriod.values())
		{
			getStats(period).addCombatXp(skill, xp);
			persistStatsValue(period);
		}
		markCurrentSlayerTaskStateDirty();
		refreshStatsPanel();
	}

	private void addSlayerXpStats(long xp)
	{
		if (config.slayerTrackingEnabled())
		{
			resumeCurrentSlayerTaskTimer();
			currentSlayerTaskSlayerXp += Math.max(0L, xp);
		}
		for (PvmToolsStatsPeriod period : PvmToolsStatsPeriod.values())
		{
			getStats(period).addSlayerXp(xp);
			persistStatsValue(period);
		}
		markCurrentSlayerTaskStateDirty();
		refreshStatsPanel();
	}

	private void recordDeathFee(long amount)
	{
		if (amount <= 0L || !accountPersistence().hasProfile()
			|| (!flushingDeathFeePayments && (!started || accountPersistence().needsReload())))
		{
			return;
		}
		deathFeesValue = amount > Long.MAX_VALUE - deathFeesValue ? Long.MAX_VALUE : deathFeesValue + amount;
		for (PvmToolsStatsPeriod period : PvmToolsStatsPeriod.values())
		{
			getStats(period).addDeathFee(amount);
			persistStatsValue(period);
		}
		checkpointStatsPersistence(System.currentTimeMillis(), true);
		updateChatTabTrackersLater();
		refreshStatsPanel(true);
	}

	private void flushDeathFeePayments()
	{
		flushingDeathFeePayments = true;
		try
		{
			// Pending confirmed payments still belong to the captured old account,
			// even if RuneLite has already selected the next save profile.
			deathFeeTracker.flushConfirmed();
		}
		finally
		{
			flushingDeathFeePayments = false;
		}
	}

	private long getChatNetProfit()
	{
		long beforeDeathFees = npcLootValue - supplyCostValue;
		return beforeDeathFees < Long.MIN_VALUE + deathFeesValue ? Long.MIN_VALUE : beforeDeathFees - deathFeesValue;
	}

	private void addCurrentTaskSupplyCost(long value, long count, SupplyCostType type)
	{
		currentSlayerTaskSupplyCostValue += Math.max(0L, value);
		long safeCount = Math.max(0L, count);
		switch (type)
		{
			case POTION:
				currentSlayerTaskPotionDoseCount += safeCount;
				break;
			case FOOD:
				currentSlayerTaskFoodCount += safeCount;
				break;
			case CANNONBALL:
				currentSlayerTaskCannonballCount += safeCount;
				break;
			case RUNE:
				currentSlayerTaskRuneCount += safeCount;
				break;
			case AMMO:
				currentSlayerTaskAmmoCount += safeCount;
				break;
			case ZULRAH_SCALE:
				currentSlayerTaskZulrahScaleCount += safeCount;
				break;
		}
		markCurrentSlayerTaskStateDirty();
	}

	private void syncSlayerTaskFromRuneLite()
	{
		if (!isLoggedIn() || !accountPersistence().hasProfile() || isClickToPlayScreenVisible())
		{
			return;
		}

		String taskName = normalizeTaskText(configManager.getRSProfileConfiguration("slayer", "taskName"));
		String taskLocation = normalizeTaskText(configManager.getRSProfileConfiguration("slayer", "taskLocation"));
		int amount = Math.max(0, parseIntConfig(configManager.getRSProfileConfiguration("slayer", "amount")));
		int sourceInitialAmount = Math.max(0, parseIntConfig(configManager.getRSProfileConfiguration("slayer", "initialAmount")));
		int initialAmount = Math.max(amount, sourceInitialAmount);

		if (taskName.isBlank() || amount <= 0)
		{
			confirmSlayerTaskCompletion();
			return;
		}

		pendingSlayerTaskCompletionTicks = 0;
		slayerTaskCompletedTick = -1;
		if (currentSlayerTaskName.isBlank())
		{
			startSlayerTask(taskName, taskLocation, amount, initialAmount);
			return;
		}

		boolean taskNameChanged = !taskName.equalsIgnoreCase(currentSlayerTaskName);
		boolean knownLocationChanged = !taskLocation.isBlank()
			&& !currentSlayerTaskLocation.isBlank()
			&& !taskLocation.equalsIgnoreCase(currentSlayerTaskLocation);
		boolean sameTaskCounterReset = !taskNameChanged
			&& !knownLocationChanged
			&& currentSlayerTaskAmount > 0
			&& amount > currentSlayerTaskAmount
			&& sourceInitialAmount > 0
			&& sourceInitialAmount != currentSlayerTaskInitialAmount;
		boolean taskChanged = taskNameChanged || knownLocationChanged || sameTaskCounterReset;

		if (taskChanged)
		{
			finishCurrentSlayerTask(isCompletedSlayerTask());
			startSlayerTask(taskName, taskLocation, amount, initialAmount);
			return;
		}

		int previousAmount = currentSlayerTaskAmount;
		int previousInitialAmount = currentSlayerTaskInitialAmount;
		String previousLocation = currentSlayerTaskLocation;
		slayerTaskObservedActive = true;
		currentSlayerTaskAmount = amount;
		if (sourceInitialAmount > 0)
		{
			currentSlayerTaskInitialAmount = Math.max(currentSlayerTaskInitialAmount, sourceInitialAmount);
		}
		if (currentSlayerTaskLocation.isBlank() && !taskLocation.isBlank())
		{
			currentSlayerTaskLocation = taskLocation;
		}
		if (amount < previousAmount)
		{
			resumeCurrentSlayerTaskTimer();
		}
		if (currentSlayerTaskAmount != previousAmount
			|| currentSlayerTaskInitialAmount != previousInitialAmount
			|| !currentSlayerTaskLocation.equals(previousLocation))
		{
			markCurrentSlayerTaskStateDirty();
			persistCurrentSlayerTaskState();
			refreshStatsPanel();
		}
	}

	private void confirmSlayerTaskCompletion()
	{
		if (currentSlayerTaskName.isBlank() || !slayerTaskObservedActive)
		{
			return;
		}

		pendingSlayerTaskCompletionTicks++;
		if (pendingSlayerTaskCompletionTicks < SLAYER_TASK_COMPLETION_CONFIRM_TICKS)
		{
			return;
		}

		boolean completed = isCompletedSlayerTask();
		currentSlayerTaskAmount = 0;
		int tickCount = client.getTickCount();
		if (slayerTaskCompletedTick < 0)
		{
			slayerTaskCompletedTick = tickCount - pendingSlayerTaskCompletionTicks;
			refreshStatsPanel();
		}

		// RuneLite reports the task as done the moment the last monster dies, before its
		// loot is picked up. The task stays open until that loot is gone from the ground.
		if (completed && shouldWaitForLastTaskLoot(tickCount - slayerTaskCompletedTick, hasUnlootedTaskDrops()))
		{
			return;
		}
		finishCurrentSlayerTask(completed);
	}

	static boolean shouldWaitForLastTaskLoot(int ticksSinceCompletion, boolean unlootedTaskDrops)
	{
		if (ticksSinceCompletion < SLAYER_TASK_LAST_DROP_TICKS)
		{
			// The last drop appears a few ticks after the kill is counted.
			return true;
		}
		return unlootedTaskDrops && ticksSinceCompletion < SLAYER_TASK_LAST_LOOT_TICKS;
	}

	private boolean isSlayerTaskWrappingUp()
	{
		return slayerTaskCompletedTick >= 0;
	}

	// While a finished task waits for its last loot, only kills from before it ended count.
	private boolean countsForSlayerTask(NpcDeathDropSource source)
	{
		if (!isSlayerTaskWrappingUp())
		{
			return true;
		}
		return source != null && isKillBeforeTaskEnd(source.getTick(), slayerTaskCompletedTick);
	}

	static boolean isKillBeforeTaskEnd(int deathTick, int taskCompletedTick)
	{
		return deathTick <= taskCompletedTick + 2;
	}

	private boolean hasUnlootedTaskDrops()
	{
		for (Map.Entry<GroundItemKey, NpcDeathDropSource> entry : npcDropSources.entrySet())
		{
			NpcDeathDropSource source = entry.getValue();
			if (source != null
				&& npcDropQuantities.getOrDefault(entry.getKey(), 0) > 0
				&& countsForSlayerTask(source)
				&& isCurrentTaskTarget(source.getName()))
			{
				return true;
			}
		}
		return false;
	}

	private void startSlayerTask(String taskName, String taskLocation, int amount, int initialAmount)
	{
		currentSlayerTaskName = taskName;
		currentSlayerTaskLocation = taskLocation;
		currentSlayerTaskTargetNames.clear();
		slayerTaskCompletionMessageSeen = false;
		currentSlayerTaskAmount = Math.max(0, amount);
		currentSlayerTaskInitialAmount = Math.max(currentSlayerTaskAmount, initialAmount);
		currentSlayerTaskStartMillis = System.currentTimeMillis();
		currentSlayerTaskElapsedMillis = 0L;
		currentSlayerTaskActiveSinceMillis = 0L;
		currentSlayerTaskLastActivityMillis = 0L;
		currentSlayerTaskLootValue = 0L;
		currentSlayerTaskSupplyCostValue = 0L;
		currentSlayerTaskCombatXp = 0L;
		currentSlayerTaskSlayerXp = 0L;
		currentSlayerTaskPotionDoseCount = 0L;
		currentSlayerTaskFoodCount = 0L;
		currentSlayerTaskCannonballCount = 0L;
		currentSlayerTaskRuneCount = 0L;
		currentSlayerTaskAmmoCount = 0L;
		currentSlayerTaskZulrahScaleCount = 0L;
		slayerTaskObservedActive = true;
		pendingSlayerTaskCompletionTicks = 0;
		slayerTaskCompletedTick = -1;
		persistCurrentSlayerTaskState();
		refreshStatsPanel();
	}

	private boolean isCompletedSlayerTask()
	{
		// Several kills on the last tick can jump the counter straight to 0.
		return currentSlayerTaskAmount <= 1 || slayerTaskCompletionMessageSeen;
	}

	static boolean isSlayerTaskCompletionMessage(String message)
	{
		String text = message.trim().toLowerCase(Locale.ENGLISH);
		return text.startsWith("you have completed your task")
			|| (text.startsWith("you've completed") && text.contains("slayer master"));
	}

	private void finishCurrentSlayerTask(boolean addToHistory)
	{
		pauseCurrentSlayerTaskTimer();
		PvmTaskSnapshot snapshot = buildCurrentSlayerTaskSnapshot();
		if (addToHistory
			&& snapshot.isActive()
			&& (snapshot.getKilled() > 0 || snapshot.getLootValue() > 0 || snapshot.getSupplyCostValue() > 0 || snapshot.getCombatXp() > 0 || snapshot.getSlayerXp() > 0))
		{
			addTaskHistoryEntry(snapshot, System.currentTimeMillis());
			persistSlayerTaskHistory();
		}

		clearCurrentSlayerTaskState();
		persistCurrentSlayerTaskState();
		refreshStatsPanel();
	}

	private void clearCurrentSlayerTaskState()
	{
		currentSlayerTaskName = "";
		currentSlayerTaskLocation = "";
		currentSlayerTaskTargetNames.clear();
		slayerTaskCompletionMessageSeen = false;
		currentSlayerTaskAmount = 0;
		currentSlayerTaskInitialAmount = 0;
		currentSlayerTaskStartMillis = 0L;
		currentSlayerTaskElapsedMillis = 0L;
		currentSlayerTaskActiveSinceMillis = 0L;
		currentSlayerTaskLastActivityMillis = 0L;
		currentSlayerTaskLootValue = 0L;
		currentSlayerTaskSupplyCostValue = 0L;
		currentSlayerTaskCombatXp = 0L;
		currentSlayerTaskSlayerXp = 0L;
		currentSlayerTaskPotionDoseCount = 0L;
		currentSlayerTaskFoodCount = 0L;
		currentSlayerTaskCannonballCount = 0L;
		currentSlayerTaskRuneCount = 0L;
		currentSlayerTaskAmmoCount = 0L;
		currentSlayerTaskZulrahScaleCount = 0L;
		slayerTaskObservedActive = false;
		pendingSlayerTaskCompletionTicks = 0;
		slayerTaskCompletedTick = -1;
	}

	private PvmTaskSnapshot buildCurrentSlayerTaskSnapshot()
	{
		if (currentSlayerTaskName.isBlank())
		{
			return PvmTaskSnapshot.EMPTY;
		}

		return new PvmTaskSnapshot(
			currentSlayerTaskName,
			currentSlayerTaskLocation,
			currentSlayerTaskAmount,
			currentSlayerTaskInitialAmount,
			currentSlayerTaskStartMillis,
			getCurrentSlayerTaskElapsedMillis(),
			currentSlayerTaskLootValue,
			currentSlayerTaskSupplyCostValue,
			currentSlayerTaskCombatXp,
			currentSlayerTaskSlayerXp,
			currentSlayerTaskPotionDoseCount,
			currentSlayerTaskFoodCount,
			currentSlayerTaskCannonballCount,
			currentSlayerTaskRuneCount,
			currentSlayerTaskAmmoCount,
			currentSlayerTaskZulrahScaleCount);
	}

	private void resumeCurrentSlayerTaskTimer()
	{
		if (!config.slayerTrackingEnabled()
			|| currentSlayerTaskName.isBlank()
			|| currentSlayerTaskInitialAmount <= currentSlayerTaskAmount)
		{
			return;
		}

		long now = System.currentTimeMillis();
		if (currentSlayerTaskActiveSinceMillis <= 0L)
		{
			currentSlayerTaskActiveSinceMillis = now;
		}
		currentSlayerTaskLastActivityMillis = now;
		markCurrentSlayerTaskStateDirty();
	}

	private void pauseCurrentSlayerTaskTimer()
	{
		if (currentSlayerTaskActiveSinceMillis <= 0L)
		{
			return;
		}

		long segmentEndMillis = getCurrentSlayerTaskSegmentEndMillis(System.currentTimeMillis());
		currentSlayerTaskElapsedMillis += Math.max(0L, segmentEndMillis - currentSlayerTaskActiveSinceMillis);
		currentSlayerTaskActiveSinceMillis = 0L;
		currentSlayerTaskLastActivityMillis = 0L;
		markCurrentSlayerTaskStateDirty();
	}

	private void pauseInactiveCurrentSlayerTaskTimer()
	{
		if (currentSlayerTaskActiveSinceMillis <= 0L || currentSlayerTaskLastActivityMillis <= 0L)
		{
			return;
		}

		long now = System.currentTimeMillis();
		if (now - currentSlayerTaskLastActivityMillis < SLAYER_TASK_INACTIVITY_TIMEOUT_MILLIS)
		{
			return;
		}

		pauseCurrentSlayerTaskTimer();
		persistCurrentSlayerTaskState();
	}

	private long getCurrentSlayerTaskElapsedMillis()
	{
		long elapsedMillis = currentSlayerTaskElapsedMillis;
		if (currentSlayerTaskActiveSinceMillis > 0L)
		{
			elapsedMillis += Math.max(0L,
				getCurrentSlayerTaskSegmentEndMillis(System.currentTimeMillis()) - currentSlayerTaskActiveSinceMillis);
		}
		return elapsedMillis;
	}

	private long getCurrentSlayerTaskSegmentEndMillis(long now)
	{
		return calculateSlayerTaskSegmentEndMillis(
			currentSlayerTaskActiveSinceMillis,
			currentSlayerTaskLastActivityMillis,
			now,
			SLAYER_TASK_INACTIVITY_TIMEOUT_MILLIS);
	}

	static long calculateSlayerTaskSegmentEndMillis(
		long activeSinceMillis,
		long lastActivityMillis,
		long nowMillis,
		long inactivityTimeoutMillis)
	{
		long safeNow = Math.max(activeSinceMillis, nowMillis);
		if (activeSinceMillis <= 0L || lastActivityMillis <= 0L || inactivityTimeoutMillis <= 0L)
		{
			return safeNow;
		}

		long inactivityDeadline = lastActivityMillis > Long.MAX_VALUE - inactivityTimeoutMillis
			? Long.MAX_VALUE
			: lastActivityMillis + inactivityTimeoutMillis;
		return Math.max(activeSinceMillis, Math.min(safeNow, inactivityDeadline));
	}

	private void loadCurrentSlayerTaskState()
	{
		clearCurrentSlayerTaskState();
		String savedState = readAccountValue(SAVED_CURRENT_SLAYER_TASK_KEY);
		slayerTaskPersistenceCheckpoint.reset(savedState, System.currentTimeMillis());
		if (savedState == null || savedState.isBlank())
		{
			return;
		}

		String[] parts = savedState.split(TASK_STATE_SEPARATOR, -1);
		if (parts.length < 13)
		{
			return;
		}

		currentSlayerTaskName = normalizeTaskText(parts[0]);
		currentSlayerTaskLocation = normalizeTaskText(parts[1]);
		currentSlayerTaskAmount = Math.max(0, parseIntConfig(parts[2]));
		currentSlayerTaskInitialAmount = Math.max(currentSlayerTaskAmount, parseIntConfig(parts[3]));
		currentSlayerTaskStartMillis = parseLongConfig(parts[4]);
		currentSlayerTaskElapsedMillis = Math.max(0L, parseLongConfig(parts[5]));
		currentSlayerTaskActiveSinceMillis = 0L;
		currentSlayerTaskLastActivityMillis = 0L;
		currentSlayerTaskLootValue = Math.max(0L, parseLongConfig(parts[6]));
		currentSlayerTaskSupplyCostValue = Math.max(0L, parseLongConfig(parts[7]));
		currentSlayerTaskCombatXp = Math.max(0L, parseLongConfig(parts[8]));
		currentSlayerTaskSlayerXp = Math.max(0L, parseLongConfig(parts[9]));
		currentSlayerTaskPotionDoseCount = Math.max(0L, parseLongConfig(parts[10]));
		currentSlayerTaskFoodCount = Math.max(0L, parseLongConfig(parts[11]));
		currentSlayerTaskCannonballCount = Math.max(0L, parseLongConfig(parts[12]));
		currentSlayerTaskRuneCount = parts.length > 13 ? Math.max(0L, parseLongConfig(parts[13])) : 0L;
		currentSlayerTaskAmmoCount = parts.length > 14 ? Math.max(0L, parseLongConfig(parts[14])) : 0L;
		currentSlayerTaskZulrahScaleCount = parts.length > 15 ? Math.max(0L, parseLongConfig(parts[15])) : 0L;
	}

	private void persistCurrentSlayerTaskState()
	{
		long nowMillis = System.currentTimeMillis();
		String state = serializeCurrentSlayerTaskState();
		if (slayerTaskPersistenceCheckpoint.valueChanged(state))
		{
			writeAccountValue(SAVED_CURRENT_SLAYER_TASK_KEY, state);
		}
		slayerTaskPersistenceCheckpoint.persisted(state, nowMillis);
	}

	private String serializeCurrentSlayerTaskState()
	{
		if (currentSlayerTaskName.isBlank())
		{
			return "";
		}

		return sanitizeTaskStateText(currentSlayerTaskName)
				+ TASK_STATE_SEPARATOR + sanitizeTaskStateText(currentSlayerTaskLocation)
				+ TASK_STATE_SEPARATOR + currentSlayerTaskAmount
				+ TASK_STATE_SEPARATOR + currentSlayerTaskInitialAmount
				+ TASK_STATE_SEPARATOR + currentSlayerTaskStartMillis
				+ TASK_STATE_SEPARATOR + getCurrentSlayerTaskElapsedMillis()
				+ TASK_STATE_SEPARATOR + currentSlayerTaskLootValue
				+ TASK_STATE_SEPARATOR + currentSlayerTaskSupplyCostValue
				+ TASK_STATE_SEPARATOR + currentSlayerTaskCombatXp
				+ TASK_STATE_SEPARATOR + currentSlayerTaskSlayerXp
				+ TASK_STATE_SEPARATOR + currentSlayerTaskPotionDoseCount
				+ TASK_STATE_SEPARATOR + currentSlayerTaskFoodCount
				+ TASK_STATE_SEPARATOR + currentSlayerTaskCannonballCount
				+ TASK_STATE_SEPARATOR + currentSlayerTaskRuneCount
				+ TASK_STATE_SEPARATOR + currentSlayerTaskAmmoCount
				+ TASK_STATE_SEPARATOR + currentSlayerTaskZulrahScaleCount;
	}

	private void markCurrentSlayerTaskStateDirty()
	{
		slayerTaskPersistenceCheckpoint.markDirty();
	}

	private void checkpointCurrentSlayerTaskState(long nowMillis)
	{
		if (slayerTaskPersistenceCheckpoint.isCheckpointDue(
			nowMillis, SLAYER_TASK_CHECKPOINT_INTERVAL_MILLIS))
		{
			persistCurrentSlayerTaskState();
		}
	}

	private void loadSlayerTaskHistory()
	{
		taskHistory.clear();
		String savedHistory = readAccountValue(SAVED_SLAYER_TASK_HISTORY_KEY);
		if (savedHistory == null || savedHistory.isBlank())
		{
			return;
		}

		boolean mergedInterruptedTasks = false;
		for (String serializedEntry : savedHistory.split(TASK_HISTORY_ENTRY_SEPARATOR_PATTERN, -1))
		{
			PvmTaskHistoryEntry entry = PvmTaskHistoryEntry.deserialize(serializedEntry);
			if (entry != null)
			{
				PvmTaskHistoryEntry previous = taskHistory.peekLast();
				if (previous != null && previous.canMergeInterruptedTask(entry))
				{
					taskHistory.removeLast();
					taskHistory.addLast(previous.merge(entry));
					mergedInterruptedTasks = true;
				}
				else
				{
					taskHistory.addLast(entry);
				}
			}
		}

		if (mergedInterruptedTasks)
		{
			persistSlayerTaskHistory();
		}
	}

	private void addTaskHistoryEntry(PvmTaskSnapshot snapshot, long finishedMillis)
	{
		PvmTaskHistoryEntry entry = new PvmTaskHistoryEntry(snapshot, finishedMillis);
		PvmTaskHistoryEntry previous = taskHistory.peekFirst();
		if (previous != null && previous.canMergeInterruptedTask(entry))
		{
			taskHistory.removeFirst();
			taskHistory.addFirst(previous.merge(entry));
			return;
		}

		taskHistory.addFirst(entry);
	}

	private void persistSlayerTaskHistory()
	{
		StringBuilder serializedHistory = new StringBuilder();
		for (PvmTaskHistoryEntry entry : taskHistory)
		{
			if (serializedHistory.length() > 0)
			{
				serializedHistory.append(TASK_HISTORY_ENTRY_SEPARATOR);
			}
			serializedHistory.append(entry.serialize());
		}

		writeAccountValue(SAVED_SLAYER_TASK_HISTORY_KEY, serializedHistory.toString());
	}

	private String sanitizeTaskStateText(String value)
	{
		return value == null ? "" : value.replace(TASK_STATE_SEPARATOR, " ").trim();
	}

	private String normalizeTaskText(String value)
	{
		return value == null ? "" : value.trim();
	}

	private void persistStatsValue(PvmToolsStatsPeriod period)
	{
		statsPersistenceCheckpoint.markDirty(period);
		persistStatsValueIfDue(period, System.currentTimeMillis(), false);
	}

	private void checkpointStatsPersistence(long nowMillis, boolean force)
	{
		for (PvmToolsStatsPeriod period : PvmToolsStatsPeriod.values())
		{
			persistStatsValueIfDue(period, nowMillis, force);
		}
	}

	private void persistStatsValueIfDue(PvmToolsStatsPeriod period, long nowMillis, boolean force)
	{
		if (!statsPersistenceCheckpoint.isDue(
			period,
			nowMillis,
			STATS_PERSISTENCE_CHECKPOINT_INTERVAL_MILLIS,
			force))
		{
			return;
		}

		PvmToolsStats stats = statsByPeriod.get(period);
		if (stats == null)
		{
			return;
		}

		String key;
		switch (period)
		{
			case DAY:
				key = SAVED_STATS_DAY_KEY;
				break;
			case WEEK:
				key = SAVED_STATS_WEEK_KEY;
				break;
			case MONTH:
				key = SAVED_STATS_MONTH_KEY;
				break;
			case YEAR:
				key = SAVED_STATS_YEAR_KEY;
				break;
			case ALL_TIME:
			default:
				key = SAVED_STATS_ALL_TIME_KEY;
				break;
		}

		writeAccountValue(key, stats.serialize());
		statsPersistenceCheckpoint.persisted(period, nowMillis);
	}

	private void refreshStatsPanel()
	{
		refreshStatsPanel(false);
	}

	private void refreshStatsPanel(boolean force)
	{
		if (!client.isClientThread())
		{
			clientThread.invokeLater(() -> refreshStatsPanel(force));
			return;
		}
		statsPanelRefreshCheckpoint.request();
		drainStatsPanelRefresh(System.currentTimeMillis(), force);
	}

	private void drainStatsPanelRefresh(long nowMillis, boolean force)
	{
		// A closed panel keeps its pending refresh and catches up on the next tick it shows.
		if (statsPanel != null && statsPanel.isShowing() && statsPanelRefreshCheckpoint.takeIfDue(
			nowMillis, STATS_PANEL_REFRESH_INTERVAL_MILLIS, force))
		{
			statsPanel.refresh();
		}
	}

	private void loadLootTrackerValue()
	{
		npcLootValue = isForeverTrackerMode()
			? parseLongConfig(readAccountValue(SAVED_LOOT_TRACKER_KEY))
			: 0L;
	}

	private void loadSupplyCostTrackerValue()
	{
		supplyCostValue = isForeverTrackerMode()
			? parseLongConfig(readAccountValue(SAVED_SUPPLY_COST_TRACKER_KEY))
			: 0L;
		potionSupplyCostValue = 0L;
		foodSupplyCostValue = 0L;
		cannonballSupplyCostValue = 0L;
		runeSupplyCostValue = 0L;
		ammoSupplyCostValue = 0L;
		zulrahScaleSupplyCostValue = 0L;
		potionSupplyDoseCount = 0L;
		foodSupplyCount = 0L;
		cannonballSupplyCount = 0L;
		runeSupplyCount = 0L;
		ammoSupplyCount = 0L;
		zulrahScaleSupplyCount = 0L;
		if (!isForeverTrackerMode())
		{
			return;
		}

		String savedBreakdown = readAccountValue(SAVED_SUPPLY_COST_BREAKDOWN_KEY);
		if (savedBreakdown == null || savedBreakdown.isBlank())
		{
			return;
		}

		for (String savedValue : savedBreakdown.split(";"))
		{
			String[] parts = savedValue.split("=", 2);
			if (parts.length != 2)
			{
				continue;
			}

			long value = Math.max(0L, parseLongConfig(parts[1]));
			switch (parts[0])
			{
				case "potionValue":
					potionSupplyCostValue = value;
					break;
				case "foodValue":
					foodSupplyCostValue = value;
					break;
				case "cannonballValue":
					cannonballSupplyCostValue = value;
					break;
				case "runeValue":
					runeSupplyCostValue = value;
					break;
				case "ammoValue":
					ammoSupplyCostValue = value;
					break;
				case "zulrahScaleValue":
					zulrahScaleSupplyCostValue = value;
					break;
				case "potionDoses":
					potionSupplyDoseCount = value;
					break;
				case "foodCount":
					foodSupplyCount = value;
					break;
				case "cannonballCount":
					cannonballSupplyCount = value;
					break;
				case "runeCount":
					runeSupplyCount = value;
					break;
				case "ammoCount":
					ammoSupplyCount = value;
					break;
				case "zulrahScaleCount":
					zulrahScaleSupplyCount = value;
					break;
			}
		}
	}

	private void loadCombatXpTrackerValues()
	{
		combatXpGainedBySkill.clear();
		lastSkillExperience.clear();
		for (Skill skill : COMBAT_TRACKER_SKILLS)
		{
			combatXpGainedBySkill.put(skill, 0L);
		}

		if (!isForeverTrackerMode())
		{
			return;
		}

		String savedValues = readAccountValue(SAVED_COMBAT_XP_TRACKER_KEY);
		if (savedValues == null || savedValues.isBlank())
		{
			return;
		}

		for (String savedValue : savedValues.split(";"))
		{
			String[] parts = savedValue.split("=", 2);
			if (parts.length != 2)
			{
				continue;
			}

			try
			{
				Skill skill = Skill.valueOf(parts[0]);
				if (isCombatTrackerSkill(skill))
				{
					combatXpGainedBySkill.put(skill, Math.max(0L, parseLongConfig(parts[1])));
				}
			}
			catch (IllegalArgumentException ignored)
			{
				// Ignore stale config values from older versions or manual edits.
			}
		}
	}

	private void loadSlayerXpTrackerValue()
	{
		lastSkillExperience.remove(Skill.SLAYER);
		slayerXpGained = isForeverTrackerMode()
			? parseLongConfig(readAccountValue(SAVED_SLAYER_XP_TRACKER_KEY))
			: 0L;
	}

	boolean isForeverTrackerMode()
	{
		return config.trackerMode() == TrackerPersistenceMode.FOREVER;
	}

	private boolean isChatTabTrackerConfigKey(String key)
	{
		return "chatTabOverridesEnabled".equals(key)
			|| "clanChatTabDisplay".equals(key)
			|| "channelChatTabDisplay".equals(key)
			|| "privateChatTabDisplay".equals(key)
			|| "publicChatTabDisplay".equals(key)
			|| "gameChatTabDisplay".equals(key)
			|| "tradeChatTabDisplay".equals(key);
	}

	String getItemDisplayName(int itemId)
	{
		String cachedName = itemDisplayNames.get(itemId);
		if (cachedName != null)
		{
			return cachedName;
		}

		if (itemId <= 0)
		{
			return "Unknown item";
		}

		queueItemDisplayNameLoad(itemId);

		return ITEM_NAME_LOADING_TEXT;
	}

	boolean isCombatLootItemExcluded(String sourceName, int itemId)
	{
		return excludedCombatLootItems.contains(combatLootExclusionKey(sourceName, itemId));
	}

	// Which side-panel sections the user has folded away. Kept per RuneLite profile.
	boolean isPanelCardCollapsed(String key)
	{
		return collapsedPanelCards().contains(key);
	}

	void setPanelCardCollapsed(String key, boolean collapsed)
	{
		Set<String> cards = collapsedPanelCards();
		if (collapsed ? cards.add(key) : cards.remove(key))
		{
			configManager.setConfiguration(PvmToolsConfig.GROUP, COLLAPSED_PANEL_CARDS_KEY, String.join(",", cards));
		}
	}

	private synchronized Set<String> collapsedPanelCards()
	{
		if (collapsedPanelCards == null)
		{
			collapsedPanelCards = parseCollapsedPanelCards(
				configManager.getConfiguration(PvmToolsConfig.GROUP, COLLAPSED_PANEL_CARDS_KEY));
		}
		return collapsedPanelCards;
	}

	static Set<String> parseCollapsedPanelCards(String saved)
	{
		Set<String> cards = java.util.concurrent.ConcurrentHashMap.newKeySet();
		if (saved != null)
		{
			for (String key : saved.split(","))
			{
				if (!key.isBlank())
				{
					cards.add(key.trim());
				}
			}
		}
		return cards;
	}

	void toggleCombatLootItemExcluded(String sourceName, int itemId)
	{
		long generation = accountPersistenceGeneration;
		clientThread.invokeLater(() ->
		{
			if (started && generation == accountPersistenceGeneration && !accountPersistence().needsReload())
			{
				toggleCombatLootItemExcludedOnClientThread(sourceName, itemId);
			}
		});
	}

	private void toggleCombatLootItemExcludedOnClientThread(String sourceName, int itemId)
	{
		String key = combatLootExclusionKey(sourceName, itemId);
		if (!excludedCombatLootItems.remove(key))
		{
			excludedCombatLootItems.add(key);
		}
		writeAccountValue(COMBAT_LOOT_EXCLUSIONS_KEY, String.join(",", excludedCombatLootItems));
		refreshStatsPanel(true);
	}

	private void loadCombatLootExclusions()
	{
		excludedCombatLootItems.clear();
		String saved = readAccountValue(COMBAT_LOOT_EXCLUSIONS_KEY);
		if (saved == null || saved.isBlank())
		{
			return;
		}
		for (String key : saved.split(","))
		{
			if (!key.isBlank())
			{
				excludedCombatLootItems.add(key.trim());
			}
		}
	}

	static String combatLootExclusionKey(String sourceName, int itemId)
	{
		String normalizedName = sourceName == null ? "" : sourceName.trim().toLowerCase(Locale.ENGLISH);
		String encodedName = Base64.getUrlEncoder().withoutPadding()
			.encodeToString(normalizedName.getBytes(StandardCharsets.UTF_8));
		return encodedName + '~' + itemId;
	}

	void addItemImageTo(JLabel label, int itemId, int quantity)
	{
		if (label == null || itemId <= 0)
		{
			return;
		}
		itemManager.getImage(itemId, Math.max(1, quantity), quantity > 1).addTo(label);
	}

	private void queueItemDisplayNameLoad(int itemId)
	{
		if (itemId <= 0 || itemDisplayNames.containsKey(itemId)
			|| !pendingItemDisplayNames.add(itemId))
		{
			return;
		}

		AtomicInteger attemptsRemaining = new AtomicInteger(ITEM_NAME_LOAD_ATTEMPTS);
		clientThread.invokeLater(() ->
		{
			if (!started)
			{
				pendingItemDisplayNames.remove(itemId);
				return true;
			}

			// Item definitions may not be ready during login transitions. Wait for the
			// game, then retry briefly instead of leaving an internal item ID in the UI.
			if (!isLoggedIn())
			{
				return false;
			}

			String name = loadItemDisplayName(itemId);
			if (name != null)
			{
				itemDisplayNames.put(itemId, name);
				pendingItemDisplayNames.remove(itemId);
				refreshStatsPanel();
				return true;
			}

			if (attemptsRemaining.decrementAndGet() <= 0)
			{
				pendingItemDisplayNames.remove(itemId);
				return true;
			}

			return false;
		});
	}

	private void syncTrackerSkillBaselines()
	{
		if (!isLoggedIn() || xpTrackerInitializationTicks > 0)
		{
			return;
		}

		for (Skill skill : COMBAT_TRACKER_SKILLS)
		{
			syncTrackerSkillBaseline(skill);
		}

		syncTrackerSkillBaseline(Skill.SLAYER);
	}

	private void beginXpTrackerInitialization()
	{
		xpTrackerInitializationTicks = 2;
		lastSkillExperience.clear();
	}

	private void advanceXpTrackerInitialization()
	{
		if (!isLoggedIn() || client.getLocalPlayer() == null || !areSkillLevelsAvailable())
		{
			return;
		}
		if (--xpTrackerInitializationTicks > 0)
		{
			return;
		}
		lastSkillExperience.clear();
		syncTrackerSkillBaselines();
		if (supplyUsageTracker != null)
		{
			supplyUsageTracker.rebaseMagicXpBaseline();
		}
	}

	private boolean areSkillLevelsAvailable()
	{
		for (Skill skill : COMBAT_TRACKER_SKILLS)
		{
			if (client.getRealSkillLevel(skill) <= 0)
			{
				return false;
			}
		}
		return client.getRealSkillLevel(Skill.SLAYER) > 0;
	}

	private void syncTrackerSkillBaseline(Skill skill)
	{
		if (lastSkillExperience.containsKey(skill))
		{
			return;
		}

		int xp = client.getSkillExperience(skill);
		if (xp < 0)
		{
			return;
		}

		lastSkillExperience.put(skill, xp);
	}

	private void updateTrackedSkillXp(Skill skill, int currentXp)
	{
		if (!trackerValuesLoaded)
		{
			loadTrackerValues();
		}

		if (!isCombatTrackerSkill(skill) && skill != Skill.SLAYER)
		{
			return;
		}

		Integer previousXp = lastSkillExperience.get(skill);
		if (previousXp == null)
		{
			lastSkillExperience.put(skill, currentXp);
			return;
		}

		long gainedXp = (long) currentXp - previousXp;
		if (gainedXp <= 0)
		{
			// A delayed packet can be older than the current client XP. Do not move
			// the baseline backwards for that stale event; a real lower snapshot
			// (account/profile change) must be rebased so the next gain is counted.
			int clientXp = client.getSkillExperience(skill);
			if (currentXp >= clientXp)
			{
				lastSkillExperience.put(skill, currentXp);
			}
			return;
		}
		lastSkillExperience.put(skill, currentXp);

		markCombatActivity();
		if (isCombatTrackerSkill(skill))
		{
			addCombatXpStats(skill, gainedXp);
			combatXpGainedBySkill.merge(skill, gainedXp, Long::sum);
			if (isForeverTrackerMode())
			{
				persistCombatXpTrackerValues();
			}
		}

		if (skill == Skill.SLAYER)
		{
			addSlayerXpStats(gainedXp);
			slayerXpGained += gainedXp;
			if (isForeverTrackerMode())
			{
				persistSlayerXpTrackerValue();
			}
		}
	}

	private boolean isCombatTrackerSkill(Skill skill)
	{
		for (Skill combatSkill : COMBAT_TRACKER_SKILLS)
		{
			if (combatSkill == skill)
			{
				return true;
			}
		}

		return false;
	}

	private long getCombatXpGained()
	{
		long total = 0L;
		for (long skillXp : combatXpGainedBySkill.values())
		{
			total += skillXp;
		}
		return total;
	}

	private Skill getTopXpSkill()
	{
		Skill topSkill = null;
		long topXp = 0L;
		for (Skill skill : COMBAT_TRACKER_SKILLS)
		{
			long skillXp = combatXpGainedBySkill.getOrDefault(skill, 0L);
			if (skillXp > topXp)
			{
				topXp = skillXp;
				topSkill = skill;
			}
		}

		if (slayerXpGained > topXp)
		{
			topSkill = Skill.SLAYER;
		}

		return topSkill;
	}

	private long getTopXpSkillValue()
	{
		Skill topSkill = getTopXpSkill();
		if (topSkill == null)
		{
			return 0L;
		}

		return topSkill == Skill.SLAYER ? slayerXpGained : combatXpGainedBySkill.getOrDefault(topSkill, 0L);
	}

	private String getTopXpSkillText()
	{
		Skill topSkill = getTopXpSkill();
		if (topSkill == null)
		{
			return "";
		}

		switch (topSkill)
		{
			case ATTACK:
				return "Atk";
			case STRENGTH:
				return "Str";
			case DEFENCE:
				return "Def";
			case RANGED:
				return "Range";
			case MAGIC:
				return "Mage";
			case HITPOINTS:
				return "HP";
			case SLAYER:
				return "Slayer";
			default:
				String name = topSkill.getName();
				return name == null || name.isBlank() ? topSkill.name() : name;
		}
	}

	private void trackGroundItemTake(MenuOptionClicked event)
	{
		if (!isGroundItemTakeAction(event)
			|| event.getMenuOption() == null
			|| !"take".equalsIgnoreCase(Text.removeTags(event.getMenuOption())))
		{
			return;
		}

		int itemId = event.getItemId() > 0 ? event.getItemId() : event.getId();
		if (itemId <= 0)
		{
			return;
		}

		WorldPoint worldPoint = WorldPoint.fromScene(client, event.getParam0(), event.getParam1(), client.getPlane());
		GroundItemKey key = new GroundItemKey(itemId, worldPoint);
		int trackedQuantity = npcDropQuantities.getOrDefault(key, 0);
		Tile tile = getSceneTile(event.getParam0(), event.getParam1());
		int groundQuantity = getGroundItemQuantity(tile, itemId);
		if (groundQuantity <= 0 && tile != null)
		{
			groundQuantity = getGroundItemQuantity(tile.getBridge(), itemId);
		}

		// The player's own dropped items on the tile are not part of any kill's loot.
		groundQuantity = Math.max(0, groundQuantity - ownDroppedQuantities.getOrDefault(key, 0));

		NpcDeathDropSource existingSource = npcDropSources.get(key);
		// Clicking Take again on the same pile must not claim another kill's share of the
		// server-reported loot.
		boolean alreadyClicked = findPendingGroundItemPickup(key) != null;
		NpcDeathDropSource serverSource = alreadyClicked ? null : claimPendingNpcLootSource(
			itemId,
			Math.max(1, trackedQuantity > 0 ? trackedQuantity : groundQuantity),
			worldPoint,
			existingSource == null ? null : existingSource.getName());
		if (trackedQuantity <= 0 && serverSource != null && groundQuantity > 0)
		{
			trackedQuantity = groundQuantity;
			npcDropQuantities.put(key, groundQuantity);
			npcDropExpiryTicks.merge(key, dropExpiryTick(client.getTickCount(), 0), Math::max);
			npcDropSources.put(key, serverSource);
			triggerValuableDropAlert(key, itemId, groundQuantity, getLootItemValue(itemId, groundQuantity));
		}
		else if (serverSource != null && existingSource == null)
		{
			npcDropSources.put(key, serverSource);
		}

		if (trackedQuantity > 0)
		{
			// One click is enough to know the pile is wanted; older clicks on it carry the
			// quantity it had then, which a later, bigger pile would be cut down to.
			pendingGroundItemPickups.removeIf(pending ->
				pending.getKey().equals(key) && pending.getRemovedQuantity() <= 0);
			pendingGroundItemPickups.add(new PendingGroundItemPickup(key, client.getTickCount(), trackedQuantity));
		}
	}

	private void trackSupplyConsumption(MenuOptionClicked event)
	{
		if (event.getItemId() <= 0)
		{
			return;
		}

		String option = event.getMenuOption();
		if (option == null)
		{
			return;
		}

		String cleanOption = Text.removeTags(option).toLowerCase(Locale.ENGLISH);
		int itemId = event.getItemId();
		if ("drink".equals(cleanOption))
		{
			recordConsumableAttempt(itemId, SupplyCostType.POTION);
			return;
		}

		if ("eat".equals(cleanOption))
		{
			recordConsumableAttempt(itemId, SupplyCostType.FOOD);
			return;
		}

		if (isTeleportItemConsumption(itemId, cleanOption))
		{
			recordConsumableAttempt(itemId, SupplyCostType.RUNE);
		}
	}

	private boolean isTeleportItemConsumption(int itemId, String option)
	{
		if (itemId <= 0 || option == null || !"break".equals(option.trim()))
		{
			return false;
		}

		try
		{
			String itemName = itemManager.getItemComposition(itemId).getName();
			return isTeleportItemConsumption(itemId, itemName, option);
		}
		catch (RuntimeException ignored)
		{
			return false;
		}
	}

	static boolean isTeleportItemConsumption(int itemId, String itemName, String option)
	{
		if (itemId <= 0 || itemName == null || option == null
			|| !"break".equals(Text.removeTags(option).trim().toLowerCase(Locale.ENGLISH)))
		{
			return false;
		}

		String normalizedName = itemName.toLowerCase(Locale.ENGLISH);
		return normalizedName.contains("teleport") && !normalizedName.contains("teleport crystal");
	}

	static boolean isZulAndraTeleportConsumption(int itemId, String option)
	{
		return itemId == ItemID.ZULANDRA_TELEPORT
			&& isTeleportItemConsumption(itemId, "Zul-Andra teleport", option);
	}

	private void recordConsumableAttempt(int itemId, SupplyCostType type)
	{
		ItemContainer inventory = client.getItemContainer(InventoryID.INVENTORY);
		consumableUsageTracker.recordAttempt(
			itemId,
			getInventoryItemQuantity(inventory, itemId),
			client.getTickCount(),
			type);
	}

	private void confirmConsumableUsage(ItemContainer inventory)
	{
		consumableUsageTracker.confirmInventoryChange(
			client.getTickCount(),
			itemId -> getInventoryItemQuantity(inventory, itemId),
			this::recordConfirmedConsumableUsage);
	}

	private void recordConfirmedConsumableUsage(int itemId, int quantity, SupplyCostType type)
	{
		long value = type == SupplyCostType.POTION
			? getPotionDoseValue(itemId) * quantity
			: getSupplyItemValue(itemId, quantity);
		addSupplyCost(value, type, quantity);
	}

	private int getInventoryItemQuantity(ItemContainer inventory, int itemId)
	{
		if (inventory == null || itemId <= 0)
		{
			return 0;
		}

		int quantity = 0;
		for (Item item : inventory.getItems())
		{
			if (item != null && item.getId() == itemId)
			{
				quantity += Math.max(0, item.getQuantity());
			}
		}
		return quantity;
	}

	private void trackCannonballSupplyCost(int oldCannonballsLeft, int newCannonballsLeft)
	{
		if (!cannonPlaced || !isCannonCurrentlyPlaced()
			|| isCannonPickupSuppressed() && newCannonballsLeft == 0
			|| oldCannonballsLeft <= 0
			|| newCannonballsLeft < 0
			|| newCannonballsLeft >= oldCannonballsLeft)
		{
			return;
		}

		int spentCannonballs = oldCannonballsLeft - newCannonballsLeft;
		recordCannonballUsage(spentCannonballs);
		addSupplyCost(getSupplyItemValue(loadedCannonballItemId, spentCannonballs), SupplyCostType.CANNONBALL, spentCannonballs);
	}

	private void recordCannonballUsage(int spentCannonballs)
	{
		if (spentCannonballs <= 0)
		{
			return;
		}

		long now = System.currentTimeMillis();
		cannonballUsageSamples.addLast(new CannonballUsageSample(now, spentCannonballs));
		cleanupCannonballUsageSamples(now);
		refreshStatsPanel();
	}

	private void cleanupCannonballUsageSamples(long now)
	{
		while (!cannonballUsageSamples.isEmpty() && now - cannonballUsageSamples.peekFirst().getTimeMillis() > CANNON_ESTIMATE_WINDOW_MILLIS)
		{
			cannonballUsageSamples.removeFirst();
		}
	}

	private double getCannonballsPerSecond(long now)
	{
		cleanupCannonballUsageSamples(now);
		if (cannonballUsageSamples.size() < 2)
		{
			return 0d;
		}

		long first = cannonballUsageSamples.peekFirst().getTimeMillis();
		long elapsedMillis = Math.max(0L, now - first);
		if (elapsedMillis < MIN_CANNON_ESTIMATE_WINDOW_MILLIS)
		{
			return 0d;
		}

		long spent = 0L;
		for (CannonballUsageSample sample : cannonballUsageSamples)
		{
			spent += sample.getCount();
		}

		return spent <= 0 ? 0d : spent / (elapsedMillis / 1000d);
	}

	private void addSupplyCost(long value, SupplyCostType type, long count)
	{
		if (accountPersistence().needsReload() || !accountPersistence().hasProfile())
		{
			return;
		}
		if (value <= 0 && count <= 0)
		{
			return;
		}

		markPvmActivity();
		supplyCostValue += Math.max(0L, value);
		addSupplyCostStats(value, count, type);
		switch (type)
		{
			case POTION:
				potionSupplyCostValue += Math.max(0L, value);
				potionSupplyDoseCount += Math.max(0L, count);
				break;
			case FOOD:
				foodSupplyCostValue += Math.max(0L, value);
				foodSupplyCount += Math.max(0L, count);
				break;
			case CANNONBALL:
				cannonballSupplyCostValue += Math.max(0L, value);
				cannonballSupplyCount += Math.max(0L, count);
				break;
			case RUNE:
				runeSupplyCostValue += Math.max(0L, value);
				runeSupplyCount += Math.max(0L, count);
				break;
			case AMMO:
				ammoSupplyCostValue += Math.max(0L, value);
				ammoSupplyCount += Math.max(0L, count);
				break;
			case ZULRAH_SCALE:
				zulrahScaleSupplyCostValue += Math.max(0L, value);
				zulrahScaleSupplyCount += Math.max(0L, count);
				break;
		}

		if (isForeverTrackerMode())
		{
			persistSupplyCostTrackerValue();
		}

		refreshStatsPanel();
	}

	private void recordTrackedSupplyUsage(int itemId, int quantity, SupplyCostType type)
	{
		if (quantity <= 0)
		{
			return;
		}
		// Trident charges include coins. They add to the cost, not the rune count.
		long count = type == SupplyCostType.RUNE && itemId == ItemID.COINS_995 ? 0L : quantity;
		addSupplyCost(getSupplyItemValue(itemId, quantity), type, count);
	}

	private boolean isGroundItemTakeAction(MenuOptionClicked event)
	{
		switch (event.getMenuAction())
		{
			case GROUND_ITEM_FIRST_OPTION:
			case GROUND_ITEM_SECOND_OPTION:
			case GROUND_ITEM_THIRD_OPTION:
			case GROUND_ITEM_FOURTH_OPTION:
			case GROUND_ITEM_FIFTH_OPTION:
				return true;
			default:
				return false;
		}
	}

	private void prioritizeVisibleLootUnderNpcs()
	{
		if (!started || !isLoggedIn() || !config.lootClickThrough() || isDangerousPvpArea() || client.isMenuOpen())
		{
			return;
		}

		MenuEntry[] entries = client.getMenuEntries();
		if (entries == null || entries.length < 2)
		{
			return;
		}

		// Never change the order of a menu that offers an action on another player.
		for (MenuEntry entry : entries)
		{
			if (entry != null && entry.getPlayer() != null)
			{
				return;
			}
		}

		GroundItemVisibilityFilter visibilityFilter = getGroundItemVisibilityFilter();
		int takeIndex = findVisibleGroundItemTakeEntry(entries, visibilityFilter);
		if (takeIndex < 0 || !hasNpcEntryAbove(entries, takeIndex))
		{
			return;
		}

		MenuEntry takeEntry = entries[takeIndex];
		takeEntry.setForceLeftClick(true);
		if (takeIndex < entries.length - 1)
		{
			System.arraycopy(entries, takeIndex + 1, entries, takeIndex, entries.length - takeIndex - 1);
			entries[entries.length - 1] = takeEntry;
		}
		client.setMenuEntries(entries);
	}

	private int findVisibleGroundItemTakeEntry(MenuEntry[] entries, GroundItemVisibilityFilter visibilityFilter)
	{
		for (int i = entries.length - 1; i >= 0; i--)
		{
			MenuEntry entry = entries[i];
			if (isGroundItemTakeEntry(entry) && isVisibleGroundItemEntry(entry, visibilityFilter))
			{
				return i;
			}
		}

		return -1;
	}

	private boolean hasNpcEntryAbove(MenuEntry[] entries, int entryIndex)
	{
		for (int i = entryIndex + 1; i < entries.length; i++)
		{
			if (isNpcMenuEntry(entries[i]))
			{
				return true;
			}
		}

		return false;
	}

	private boolean isNpcMenuEntry(MenuEntry entry)
	{
		if (entry == null)
		{
			return false;
		}

		if (entry.getNpc() != null)
		{
			return true;
		}

		switch (entry.getType())
		{
			case NPC_FIRST_OPTION:
			case NPC_SECOND_OPTION:
			case NPC_THIRD_OPTION:
			case NPC_FOURTH_OPTION:
			case NPC_FIFTH_OPTION:
			case EXAMINE_NPC:
				return true;
			default:
				return false;
		}
	}

	private boolean isGroundItemTakeEntry(MenuEntry entry)
	{
		if (entry == null || entry.getOption() == null || !"take".equalsIgnoreCase(Text.removeTags(entry.getOption())))
		{
			return false;
		}

		switch (entry.getType())
		{
			case GROUND_ITEM_FIRST_OPTION:
			case GROUND_ITEM_SECOND_OPTION:
			case GROUND_ITEM_THIRD_OPTION:
			case GROUND_ITEM_FOURTH_OPTION:
			case GROUND_ITEM_FIFTH_OPTION:
				return true;
			default:
				return false;
		}
	}

	private boolean isVisibleGroundItemEntry(MenuEntry entry, GroundItemVisibilityFilter visibilityFilter)
	{
		int itemId = entry.getItemId() > 0 ? entry.getItemId() : entry.getIdentifier();
		if (itemId <= 0)
		{
			return false;
		}

		Tile tile = getSceneTile(entry.getParam0(), entry.getParam1());
		return tileHasVisibleGroundItem(tile, itemId, visibilityFilter)
			|| tile != null && tileHasVisibleGroundItem(tile.getBridge(), itemId, visibilityFilter);
	}

	private Tile getSceneTile(int sceneX, int sceneY)
	{
		Scene scene = client.getScene();
		if (scene == null || scene.getTiles() == null)
		{
			return null;
		}

		Tile[][][] tiles = scene.getTiles();
		int plane = client.getPlane();
		if (plane < 0 || plane >= tiles.length || tiles[plane] == null
			|| sceneX < 0 || sceneX >= tiles[plane].length || tiles[plane][sceneX] == null
			|| sceneY < 0 || sceneY >= tiles[plane][sceneX].length)
		{
			return null;
		}

		return tiles[plane][sceneX][sceneY];
	}

	private boolean tileHasVisibleGroundItem(Tile tile, int itemId, GroundItemVisibilityFilter visibilityFilter)
	{
		if (tile == null || tile.getGroundItems() == null)
		{
			return false;
		}

		for (TileItem item : tile.getGroundItems())
		{
			if (item.getId() == itemId && visibilityFilter.isVisible(item))
			{
				return true;
			}
		}

		return false;
	}

	private int getGroundItemQuantity(Tile tile, int itemId)
	{
		if (tile == null || tile.getGroundItems() == null)
		{
			return 0;
		}

		int quantity = 0;
		for (TileItem item : tile.getGroundItems())
		{
			if (item.getId() == itemId)
			{
				quantity += Math.max(0, item.getQuantity());
			}
		}
		return quantity;
	}

	// The player's own Drop click, followed at once by that item appearing at their feet,
	// is the player's item coming back out of the inventory and never loot.
	private boolean noteOwnDroppedItem(Tile tile, int itemId, int quantity)
	{
		Integer dropClickTick = ownDropClickTicks.get(itemId);
		int tick = client.getTickCount();
		if (dropClickTick == null || quantity <= 0
			|| !isOwnDrop(tick - dropClickTick, localPlayerDistanceTo(tile.getWorldLocation())))
		{
			return false;
		}

		GroundItemKey key = new GroundItemKey(itemId, tile.getWorldLocation());
		ownDroppedQuantities.merge(key, quantity, Integer::sum);
		ownDroppedTicks.put(key, tick);
		return true;
	}

	static boolean isOwnDrop(int ticksSinceDropClick, int distanceToItem)
	{
		return ticksSinceDropClick >= 0 && ticksSinceDropClick <= OWN_DROP_SPAWN_TICKS
			&& distanceToItem >= 0 && distanceToItem <= OWN_DROP_DISTANCE;
	}

	private void trackOwnItemDrop(MenuOptionClicked event)
	{
		if (event.isItemOp() && event.getItemId() > 0 && event.getMenuOption() != null
			&& "drop".equalsIgnoreCase(Text.removeTags(event.getMenuOption())))
		{
			ownDropClickTicks.put(event.getItemId(), client.getTickCount());
		}
	}

	// Loot the server reports for a kill is either on the ground or goes straight to the
	// inventory. An item that appeared next to the player this tick is the ground kind.
	private void noteGroundSpawnNearPlayer(Tile tile, int itemId, int quantity)
	{
		if (quantity <= 0 || localPlayerDistanceTo(tile.getWorldLocation()) > NPC_DROP_DISTANCE)
		{
			return;
		}

		int tick = client.getTickCount();
		int[] spawn = recentGroundSpawns.get(itemId);
		if (spawn == null || spawn[0] != tick)
		{
			recentGroundSpawns.put(itemId, new int[]{tick, quantity});
		}
		else
		{
			spawn[1] += quantity;
		}
	}

	private void addNpcDropQuantity(Tile tile, TileItem item, int quantity)
	{
		if (quantity <= 0)
		{
			return;
		}

		int itemId = item.getId();
		markPvmActivity();
		cacheItemDisplayName(itemId);
		GroundItemKey key = new GroundItemKey(itemId, tile.getWorldLocation());
		npcDropQuantities.merge(key, quantity, Integer::sum);
		npcDropExpiryTicks.merge(key, dropExpiryTick(client.getTickCount(), item.getDespawnTime()), Math::max);
		NpcDeathDropSource source = findRecentNpcDeath(tile.getWorldLocation());
		if (source != null)
		{
			npcDropSources.putIfAbsent(key, source);
			source.markGround(itemId, quantity);
			markPendingGroundLoot(source, itemId, quantity);
		}
		triggerValuableDropAlert(key, itemId, quantity, getLootItemValue(itemId, quantity));
	}

	private void countPickedUpNpcDrop(Tile tile, TileItem item, int removedQuantity)
	{
		if (removedQuantity <= 0)
		{
			return;
		}

		GroundItemKey key = new GroundItemKey(item.getId(), tile.getWorldLocation());
		Integer trackedQuantity = npcDropQuantities.get(key);
		if (trackedQuantity == null || trackedQuantity <= 0)
		{
			forgetOwnDroppedItem(key, removedQuantity);
			return;
		}

		int countedQuantity = Math.min(removedQuantity, trackedQuantity);
		PendingGroundItemPickup pendingPickup = findPendingGroundItemPickup(key);
		if (pendingPickup == null || !isLocalPlayerNear(tile.getWorldLocation()))
		{
			decrementNpcDropQuantity(key, countedQuantity);
			if (trackedQuantity <= countedQuantity)
			{
				clearValuableDropAlert(key);
			}
			return;
		}

		pendingPickup.markRemoved(
			countedQuantity,
			localPlayerDistanceTo(tile.getWorldLocation()),
			wasTakenFromGround(client.getTickCount(), item.getDespawnTime(), item.getOwnership() == TileItem.OWNERSHIP_OTHER));
		confirmPendingGroundPickup(pendingPickup);
	}

	private void confirmPendingGroundPickup(PendingGroundItemPickup pendingPickup)
	{
		if (pendingPickup == null || pendingPickup.getRemovedQuantity() <= 0)
		{
			return;
		}

		GroundItemKey key = pendingPickup.getKey();
		Integer trackedQuantity = npcDropQuantities.get(key);
		if (trackedQuantity == null || trackedQuantity <= 0)
		{
			pendingGroundItemPickups.remove(pendingPickup);
			return;
		}

		int quantity = Math.min(pendingPickup.getRemovedQuantity(), trackedQuantity);
		int confirmed = consumeInventoryGainEvidence(key.itemId, quantity);
		if (confirmed <= 0)
		{
			return;
		}

		recordConfirmedGroundPickup(pendingPickup, trackedQuantity, confirmed);
	}

	// A rune pouch, gem bag, looting bag and similar containers take the item before it
	// reaches the inventory, so there is never an inventory gain to wait for. The game
	// tick comes after every packet of the tick: a clicked item that left the ground with
	// time still on its despawn timer, with the player in reach and no inventory gain
	// claiming it, went into a container. Each removal is judged once, on that tick.
	private void confirmPickupsWithoutInventoryGain()
	{
		for (PendingGroundItemPickup pendingPickup : new ArrayList<>(pendingGroundItemPickups))
		{
			if (pendingPickup.getRemovedQuantity() <= 0)
			{
				continue;
			}

			GroundItemKey key = pendingPickup.getKey();
			Integer trackedQuantity = npcDropQuantities.get(key);
			if (trackedQuantity == null || trackedQuantity <= 0)
			{
				pendingGroundItemPickups.remove(pendingPickup);
				continue;
			}

			int quantity = Math.min(pendingPickup.getRemovedQuantity(), trackedQuantity);
			// The item can leave the ground before the client has moved the player for the
			// tick, so the closer of the two positions is the one that counts.
			int distance = Math.min(pendingPickup.getRemovedDistance(), localPlayerDistanceTo(key.worldPoint));
			if (pendingPickup.takeContainerCheck() && isPickupReach(distance))
			{
				recordConfirmedGroundPickup(pendingPickup, trackedQuantity, quantity);
				continue;
			}

			// Gone, and not into the player's hands: its timer ran out, or someone else took
			// it. Left armed, it would claim the next gain of the same item from another pile.
			decrementNpcDropQuantity(key, quantity);
			if (trackedQuantity <= quantity)
			{
				clearValuableDropAlert(key);
			}
			pendingGroundItemPickups.remove(pendingPickup);
		}
	}

	private void forgetOwnDroppedItem(GroundItemKey key, int removedQuantity)
	{
		Integer ownQuantity = ownDroppedQuantities.get(key);
		if (ownQuantity == null)
		{
			return;
		}
		if (ownQuantity > removedQuantity)
		{
			ownDroppedQuantities.put(key, ownQuantity - removedQuantity);
		}
		else
		{
			ownDroppedQuantities.remove(key);
			ownDroppedTicks.remove(key);
		}
	}

	// A drop nobody picked up is forgotten when its own timer runs out. Without a timer
	// it gets the longest time a drop can lie.
	static int dropExpiryTick(int tick, int despawnTick)
	{
		return despawnTick > tick ? despawnTick : tick + UNTIMED_DROP_LIFETIME_TICKS;
	}

	// Teleporting away sends no despawn for what was left behind, so without this an old
	// drop would wait for ever and turn a later item on its tile into loot.
	private void expireUnlootedDrops(int tickCount)
	{
		npcDropExpiryTicks.entrySet().removeIf(entry ->
		{
			if (tickCount <= entry.getValue() + DESPAWN_TIMER_TOLERANCE_TICKS)
			{
				return false;
			}
			GroundItemKey key = entry.getKey();
			npcDropQuantities.remove(key);
			npcDropSources.remove(key);
			clearValuableDropAlert(key);
			return true;
		});
		ownDroppedTicks.entrySet().removeIf(entry ->
		{
			if (tickCount - entry.getValue() <= UNTIMED_DROP_LIFETIME_TICKS)
			{
				return false;
			}
			ownDroppedQuantities.remove(entry.getKey());
			return true;
		});
		ownDropClickTicks.values().removeIf(clickTick -> tickCount - clickTick > OWN_DROP_SPAWN_TICKS);
		recentGroundSpawns.values().removeIf(spawn -> tickCount - spawn[0] > OWN_DROP_SPAWN_TICKS);
	}

	// The item's own timer tells a pickup from a despawn: an item that leaves the ground
	// with time left was taken. An unknown timer (0) does not rule a pickup out.
	static boolean wasTakenFromGround(int removedTick, int despawnTick, boolean ownedByOtherPlayer)
	{
		if (ownedByOtherPlayer)
		{
			return false;
		}
		return despawnTick <= 0 || removedTick < despawnTick - DESPAWN_TIMER_TOLERANCE_TICKS;
	}

	static boolean isPickupReach(int distanceToItem)
	{
		return distanceToItem >= 0 && distanceToItem <= PICKUP_REACH_TILES;
	}

	private void recordConfirmedGroundPickup(PendingGroundItemPickup pendingPickup, int trackedQuantity, int confirmed)
	{
		GroundItemKey key = pendingPickup.getKey();
		long value = getLootItemValue(key.itemId, confirmed);
		boolean removedDrop = trackedQuantity <= confirmed;
		recordPickedUpNpcLoot(key.itemId, confirmed, value, npcDropSources.get(key));
		pendingPickup.consumeRemoved(confirmed);
		decrementNpcDropQuantity(key, confirmed);
		if (pendingPickup.getRemovedQuantity() <= 0)
		{
			pendingGroundItemPickups.remove(pendingPickup);
		}
		if (removedDrop)
		{
			clearValuableDropAlert(key);
		}
	}

	private void recordPickedUpNpcLoot(int itemId, int quantity, long value, NpcDeathDropSource source)
	{
		if (accountPersistence().needsReload() || !accountPersistence().hasProfile())
		{
			return;
		}
		if (quantity <= 0 || value < 0L)
		{
			return;
		}

		cacheItemDisplayName(itemId);
		markPvmActivity();
		npcLootValue += value;
		addLootStats(itemId, quantity, value, source == null ? null : source.getName(), countsForSlayerTask(source));
		if (source != null)
		{
			boolean countKill = source.markLootRecorded();
			addCombatLootStats(
				source.getName(),
				source.getCombatLevel(),
				List.of(new PvmDropStat(itemId, quantity, value, 1L)),
				countKill);
		}
		if (isForeverTrackerMode())
		{
			persistLootTrackerValue();
		}
		refreshStatsPanel();
	}

	private void initializeInventoryItemCounts()
	{
		ItemContainer inventory = client.getItemContainer(InventoryID.INVENTORY);
		if (inventory == null)
		{
			inventoryItemCounts.clear();
			inventoryItemCountsInitialized = false;
			return;
		}

		inventoryItemCounts.clear();
		inventoryItemCounts.putAll(getInventoryItemCounts(inventory));
		inventoryItemCountsInitialized = true;
	}

	private void trackDirectNpcCurrencyLoot(ItemContainer inventory)
	{
		if (inventory == null)
		{
			return;
		}

		Map<Integer, Integer> currentCounts = getInventoryItemCounts(inventory);
		if (!inventoryItemCountsInitialized)
		{
			// The first inventory after login is the baseline, not a gain of every held stack.
			inventoryItemCounts.clear();
			inventoryItemCounts.putAll(currentCounts);
			inventoryItemCountsInitialized = true;
			return;
		}

		Set<Integer> itemIds = new HashSet<>(inventoryItemCounts.keySet());
		itemIds.addAll(currentCounts.keySet());
		for (int itemId : itemIds)
		{
			int oldQuantity = inventoryItemCounts.getOrDefault(itemId, 0);
			int newQuantity = currentCounts.getOrDefault(itemId, 0);
			int gained = newQuantity - oldQuantity;
			if (gained > 0)
			{
				pendingDirectCurrencyGains.add(new PendingDirectCurrencyGain(
					itemId,
					gained,
					client.getTickCount()));
			}
			else if (gained < 0 && isMulticannonAmmo(itemId))
			{
				noteCannonballsLeftInventory(itemId);
			}
		}

		inventoryItemCounts.clear();
		inventoryItemCounts.putAll(currentCounts);
		reconcilePendingGroundPickups();
		reconcilePendingDirectCurrencyLoot();
	}

	static int confirmedDirectCurrencyLootGain(
		int inventoryGain,
		int serverLootQuantity,
		boolean pendingGroundPickup)
	{
		if (pendingGroundPickup || inventoryGain <= 0 || serverLootQuantity <= 0)
		{
			return 0;
		}
		return Math.min(inventoryGain, serverLootQuantity);
	}

	private void reconcilePendingDirectCurrencyLoot()
	{
		int tickCount = client.getTickCount();
		for (int gainIndex = pendingDirectCurrencyGains.size() - 1; gainIndex >= 0; gainIndex--)
		{
			PendingDirectCurrencyGain gain = pendingDirectCurrencyGains.get(gainIndex);
			if (tickCount - gain.getTick() > DIRECT_CURRENCY_LOOT_TICK_WINDOW)
			{
				pendingDirectCurrencyGains.remove(gainIndex);
				continue;
			}
			if (hasPendingGroundItemPickup(gain.getItemId()))
			{
				continue;
			}

			for (int sourceIndex = pendingNpcLootSources.size() - 1; sourceIndex >= 0; sourceIndex--)
			{
				PendingNpcLootSource pending = pendingNpcLootSources.get(sourceIndex);
				if (Math.abs(pending.getTick() - gain.getTick()) > DIRECT_CURRENCY_LOOT_TICK_WINDOW)
				{
					continue;
				}

				int confirmedQuantity = confirmedDirectCurrencyLootGain(
					gain.getQuantity(),
					pending.availableQuantity(gain.getItemId()),
					false);
				if (confirmedQuantity <= 0)
				{
					continue;
				}

				pending.claim(gain.getItemId(), confirmedQuantity);
				recordPickedUpNpcLoot(
					gain.getItemId(),
					confirmedQuantity,
					getLootItemValue(gain.getItemId(), confirmedQuantity),
					pending.getSource());
				gain.claim(confirmedQuantity);
				if (pending.isEmpty())
				{
					pendingNpcLootSources.remove(sourceIndex);
				}
				if (gain.getQuantity() == 0)
				{
					break;
				}
			}
			if (gain.getQuantity() == 0)
			{
				pendingDirectCurrencyGains.remove(gainIndex);
			}
		}
	}

	private Map<Integer, Integer> getInventoryItemCounts(ItemContainer inventory)
	{
		Map<Integer, Integer> counts = new HashMap<>();
		if (inventory == null || inventory.getItems() == null)
		{
			return counts;
		}
		for (Item item : inventory.getItems())
		{
			if (item != null && item.getId() > 0 && item.getQuantity() > 0)
			{
				counts.merge(item.getId(), item.getQuantity(), Integer::sum);
			}
		}
		return counts;
	}

	private boolean hasPendingGroundItemPickup(int itemId)
	{
		int tickCount = client.getTickCount();
		for (PendingGroundItemPickup pendingPickup : pendingGroundItemPickups)
		{
			if (tickCount - pendingPickup.getTick() <= PENDING_PICKUP_TICK_WINDOW
				&& pendingPickup.getKey().itemId == itemId)
			{
				return true;
			}
		}
		return false;
	}

	private PendingGroundItemPickup findPendingGroundItemPickup(GroundItemKey key)
	{
		int tickCount = client.getTickCount();
		for (PendingGroundItemPickup pendingPickup : pendingGroundItemPickups)
		{
			if (tickCount - pendingPickup.getTick() <= PENDING_PICKUP_TICK_WINDOW
				&& pendingPickup.getKey().equals(key))
			{
				return pendingPickup;
			}
		}
		return null;
	}

	private int consumeInventoryGainEvidence(int itemId, int quantity)
	{
		int remaining = Math.max(0, quantity);
		for (PendingDirectCurrencyGain gain : pendingDirectCurrencyGains)
		{
			if (remaining <= 0 || gain.getItemId() != itemId)
			{
				continue;
			}
			int claimed = Math.min(remaining, gain.getQuantity());
			gain.claim(claimed);
			remaining -= claimed;
		}
		pendingDirectCurrencyGains.removeIf(gain -> gain.getQuantity() <= 0);
		return Math.max(0, quantity) - remaining;
	}

	private void reconcilePendingGroundPickups()
	{
		for (PendingGroundItemPickup pendingPickup : new ArrayList<>(pendingGroundItemPickups))
		{
			if (pendingPickup.getRemovedQuantity() > 0)
			{
				confirmPendingGroundPickup(pendingPickup);
			}
		}
	}

	private NpcDeathDropSource claimPendingNpcLootSource(
		int itemId,
		int quantity,
		WorldPoint groundPoint,
		String preferredSourceName)
	{
		int tickCount = client.getTickCount();
		for (int i = pendingNpcLootSources.size() - 1; i >= 0; i--)
		{
			PendingNpcLootSource pending = pendingNpcLootSources.get(i);
			if (tickCount - pending.getTick() > PENDING_SERVER_LOOT_TICK_WINDOW)
			{
				pendingNpcLootSources.remove(i);
				continue;
			}
			if (!pending.matches(itemId, groundPoint, preferredSourceName))
			{
				continue;
			}

			NpcDeathDropSource source = pending.getSource();
			pending.claimGround(itemId, quantity);
			if (pending.isEmpty())
			{
				pendingNpcLootSources.remove(i);
			}
			return source;
		}
		return null;
	}

	private void triggerValuableDropAlert(GroundItemKey key, int itemId, int quantity, long value)
	{
		long threshold = Math.max(0L, config.valuableDropThreshold());
		if (value < threshold || (!config.valuableDropFlash() && !config.valuableDropSound()))
		{
			return;
		}

		if (config.valuableDropFlash())
		{
			valuableDropAlertKeys.add(key);
			valuableDropFlashSequenceStartMillis = System.currentTimeMillis();
		}

		if (config.valuableDropSound())
		{
			playValuableDropPing(itemId, quantity, value);
		}

	}

	private void clearValuableDropAlert(GroundItemKey key)
	{
		if (!valuableDropAlertKeys.remove(key))
		{
			return;
		}

		if (valuableDropAlertKeys.isEmpty())
		{
			valuableDropFlashSequenceStartMillis = -1L;
		}
	}

	private void cacheItemDisplayName(int itemId)
	{
		if (itemId <= 0 || itemDisplayNames.containsKey(itemId))
		{
			return;
		}

		String name = loadItemDisplayName(itemId);
		if (name != null)
		{
			itemDisplayNames.put(itemId, name);
			return;
		}

		queueItemDisplayNameLoad(itemId);
	}

	private void cacheTrackedItemDisplayNames()
	{
		for (PvmToolsStats stats : statsByPeriod.values())
		{
			for (PvmDropStat drop : stats.getTrackedDrops())
			{
				cacheDropItemDisplayName(drop);
			}
			for (PvmLootSourceStat source : stats.getCombatLootSources())
			{
				for (PvmDropStat drop : source.getDrops())
				{
					cacheDropItemDisplayName(drop);
				}
			}
		}
	}

	private void cacheDropItemDisplayName(PvmDropStat drop)
	{
		if (drop != null)
		{
			cacheItemDisplayName(drop.getItemId());
		}
	}

	private String loadItemDisplayName(int itemId)
	{
		if (itemId <= 0 || !isLoggedIn())
		{
			return null;
		}

		try
		{
			String name = itemManager.getItemComposition(itemId).getName();
			return name == null || name.isBlank() ? "Unknown item" : name;
		}
		catch (RuntimeException ignored)
		{
			// Item definitions can be unavailable briefly while the game cache is changing state.
			return null;
		}
	}

	private void playValuableDropPing(int itemId, int quantity, long value)
	{
		String itemName = itemDisplayNames.get(itemId);
		if (itemName == null)
		{
			itemName = loadItemDisplayName(itemId);
		}
		String message = "Valuable drop: " + QuantityFormatter.quantityToStackSize(value) + " gp";
		if (itemName != null && !itemName.isBlank())
		{
			message += " (" + quantity + " x " + itemName + ")";
		}

		notifier.notify(VALUABLE_DROP_SOUND_NOTIFICATION, message);
	}

	private void decrementNpcDropQuantity(GroundItemKey key, int quantity)
	{
		Integer trackedQuantity = npcDropQuantities.get(key);
		if (trackedQuantity == null)
		{
			return;
		}

		if (trackedQuantity > quantity)
		{
			npcDropQuantities.put(key, trackedQuantity - quantity);
		}
		else
		{
			npcDropQuantities.remove(key);
			npcDropSources.remove(key);
			npcDropExpiryTicks.remove(key);
		}
	}

	private boolean isNearRecentNpcDeath(WorldPoint worldPoint)
	{
		return findRecentNpcDeath(worldPoint) != null;
	}

	private NpcDeathDropSource findRecentNpcDeath(WorldPoint worldPoint)
	{
		if (worldPoint == null)
		{
			return null;
		}

		int tickCount = client.getTickCount();
		NpcDeathDropSource closest = null;
		int closestDistance = Integer.MAX_VALUE;
		for (NpcDeathDropSource npcDeath : recentNpcDeaths)
		{
			if (!npcDeath.deathObserved && !npcDeath.serverLootObserved || npcDeath.getWorldPoint() == null)
			{
				continue;
			}
			int distance = npcDeath.getWorldPoint().distanceTo2D(worldPoint);
			if (tickCount - npcDeath.getTick() <= NPC_DROP_TICK_WINDOW
				&& npcDeath.getWorldPoint().getPlane() == worldPoint.getPlane()
				&& distance <= NPC_DROP_DISTANCE
				&& (closest == null || distance < closestDistance
					|| distance == closestDistance && npcDeath.getTick() > closest.getTick()))
			{
				closest = npcDeath;
				closestDistance = distance;
			}
		}
		return closest;
	}

	private boolean isLocalPlayerNear(WorldPoint worldPoint)
	{
		return localPlayerDistanceTo(worldPoint) <= 3;
	}

	private int localPlayerDistanceTo(WorldPoint worldPoint)
	{
		Player localPlayer = client.getLocalPlayer();
		if (localPlayer == null || localPlayer.getWorldLocation().getPlane() != worldPoint.getPlane())
		{
			return Integer.MAX_VALUE;
		}
		return localPlayer.getWorldLocation().distanceTo2D(worldPoint);
	}

	private boolean isDangerousPvpArea()
	{
		if (!isLoggedIn())
		{
			return false;
		}

		if (WorldType.isPvpWorld(client.getWorldType()))
		{
			return true;
		}

		return client.getVarbitValue(VarbitID.INSIDE_WILDERNESS) > 0
			|| client.getVarbitValue(VarbitID.PVP_AREA_CLIENT) > 0
			|| client.getVarbitValue(VarbitID.PVP_ADJACENT_AREA_CLIENT) > 0
			|| client.getVarbitValue(VarbitID.THIS_IS_A_PVP_OR_BH_WORLD) > 0;
	}

	private void cleanupNpcDropTracking()
	{
		int tickCount = client.getTickCount();
		recentNpcDeaths.removeIf(npcDeath -> tickCount - npcDeath.getTick() > NPC_DROP_TICK_WINDOW);
		confirmPickupsWithoutInventoryGain();
		expireUnlootedDrops(tickCount);
		pendingGroundItemPickups.removeIf(pendingPickup -> tickCount - pendingPickup.getTick() > PENDING_PICKUP_TICK_WINDOW);
		pendingNpcLootSources.removeIf(pending -> tickCount - pending.getTick() > PENDING_SERVER_LOOT_TICK_WINDOW);
		pendingDirectCurrencyGains.removeIf(gain -> tickCount - gain.getTick() > DIRECT_CURRENCY_LOOT_TICK_WINDOW);
	}

	private void markPendingGroundLoot(NpcDeathDropSource source, int itemId, int quantity)
	{
		if (source == null || itemId <= 0 || quantity <= 0)
		{
			return;
		}

		for (PendingNpcLootSource pending : pendingNpcLootSources)
		{
			if (pending.getSource() == source)
			{
				pending.markGround(itemId, quantity);
				return;
			}
		}
	}

	private void clearNpcDropTracking()
	{
		recentNpcDeaths.clear();
		pendingGroundItemPickups.clear();
		pendingNpcLootSources.clear();
		pendingDirectCurrencyGains.clear();
		npcDropQuantities.clear();
		npcDropSources.clear();
		npcDropExpiryTicks.clear();
		ownDroppedQuantities.clear();
		ownDroppedTicks.clear();
		ownDropClickTicks.clear();
		recentGroundSpawns.clear();
		valuableDropAlertKeys.clear();
		valuableDropFlashSequenceStartMillis = -1L;
		inventoryItemCounts.clear();
		inventoryItemCountsInitialized = false;
		activeCombatLootSourceName = "";
		activeCombatLootSourceLevel = 0;
		activeCombatLootSourceTick = -1;
	}

	private long getLootItemValue(int itemId, int quantity)
	{
		return getItemValue(itemId, quantity, false);
	}

	private long getSupplyItemValue(int itemId, int quantity)
	{
		if (quantity <= 0 || isSupplyItemIgnored(itemId))
		{
			return 0L;
		}
		return getItemValue(itemId, quantity, true);
	}

	private void reloadIgnoredSupplyItems()
	{
		ignoredSupplyItems = PvmSupplyIgnoreList.fromConfig(config.ignoredSupplyItems());
	}

	private boolean isSupplyItemIgnored(int itemId)
	{
		if (itemId <= 0 || ignoredSupplyItems.isEmpty())
		{
			return false;
		}

		try
		{
			return ignoredSupplyItems.matches(itemManager.getItemComposition(itemId).getName());
		}
		catch (RuntimeException ignored)
		{
			return false;
		}
	}

	private long getItemValue(int itemId, int quantity, boolean supplyCost)
	{
		if (itemId == ItemID.COINS_995)
		{
			return Math.max(0L, quantity);
		}

		if (itemId == ItemID.PLATINUM_TOKEN)
		{
			return Math.max(0L, (long) quantity) * 1_000L;
		}

		int currentTick = client.getTickCount();
		if (currentTick != itemValueCacheTick)
		{
			lootItemUnitValueCache.clear();
			supplyItemUnitValueCache.clear();
			itemValueCacheTick = currentTick;
		}

		Map<Integer, Long> unitValueCache = supplyCost ? supplyItemUnitValueCache : lootItemUnitValueCache;
		Long cachedUnitValue = unitValueCache.get(itemId);
		if (cachedUnitValue != null)
		{
			return cachedUnitValue * quantity;
		}

		long price;
		try
		{
			int mappedItemId = ItemVariationMapping.map(itemId);
			price = supplyCost
				? getConfiguredSupplyPrice(mappedItemId)
				: getConfiguredLootPrice(mappedItemId);
			if (price <= 0 && (supplyCost || config.priceSource() != ToolkitPriceSource.HIGH_ALCH))
			{
				price = itemManager.getItemComposition(itemId).getPrice();
			}
		}
		catch (RuntimeException ignored)
		{
			return 0L;
		}

		long unitValue = Math.max(0L, price);
		unitValueCache.put(itemId, unitValue);
		return unitValue * quantity;
	}

	private long getConfiguredLootPrice(int itemId)
	{
		switch (config.priceSource())
		{
			case HIGH_ALCH:
				return getHighAlchPrice(itemId);
			case RUNELITE:
				return itemManager.getItemPrice(itemId);
			case GE_GUIDE:
			default:
				return itemManager.getItemPriceWithSource(itemId, false);
		}
	}

	private long getConfiguredSupplyPrice(int itemId)
	{
		return config.supplyPriceSource() == ToolkitMarketPriceSource.RUNELITE
			? itemManager.getItemPrice(itemId)
			: itemManager.getItemPriceWithSource(itemId, false);
	}

	private int getHighAlchPrice(int itemId)
	{
		int canonicalItemId = itemManager.canonicalize(itemId);
		ItemComposition composition = itemManager.getItemComposition(canonicalItemId);
		if (composition.getNote() != -1)
		{
			composition = itemManager.getItemComposition(composition.getLinkedNoteId());
		}
		return Math.max(0, composition.getHaPrice());
	}

	// Each dose count of a potion is its own item with its own price. The usual lookup
	// swaps an item for the first of its family, which for many potions is the three-dose
	// one, and a quarter of that undercharges every dose.
	private long getExactSupplyItemValue(int itemId)
	{
		if (isSupplyItemIgnored(itemId))
		{
			return 0L;
		}

		try
		{
			long price = getConfiguredSupplyPrice(itemId);
			if (price <= 0L)
			{
				price = itemManager.getItemComposition(itemId).getPrice();
			}
			return Math.max(0L, price);
		}
		catch (RuntimeException ignored)
		{
			return 0L;
		}
	}

	private long getPotionDoseValue(int itemId)
	{
		int fullPotionId = getFourDosePotionId(itemId);
		if (fullPotionId > 0)
		{
			return getPerDoseValue(getExactSupplyItemValue(fullPotionId), 4);
		}

		long itemValue = getExactSupplyItemValue(itemId);
		String itemName = itemManager.getItemComposition(itemId).getName();
		return getPerDoseValue(itemValue, getDoseCountFromItemName(itemName));
	}

	static long getPerDoseValue(long itemValue, int doses)
	{
		if (itemValue <= 0L)
		{
			return 0L;
		}
		return Math.max(1L, itemValue / Math.max(1, doses));
	}

	static int getDoseCountFromItemName(String itemName)
	{
		if (itemName == null || itemName.length() < 3 || itemName.charAt(itemName.length() - 1) != ')')
		{
			return 1;
		}

		int openBracket = itemName.lastIndexOf('(');
		if (openBracket < 0 || openBracket + 2 != itemName.length() - 1)
		{
			return 1;
		}

		char dose = itemName.charAt(openBracket + 1);
		return dose >= '1' && dose <= '4' ? dose - '0' : 1;
	}

	static int getFourDosePotionId(int itemId)
	{
		switch (itemId)
		{
			case ItemID.STRENGTH_POTION4:
			case ItemID.STRENGTH_POTION3:
			case ItemID.STRENGTH_POTION2:
			case ItemID.STRENGTH_POTION1:
				return ItemID.STRENGTH_POTION4;
			case ItemID.ATTACK_POTION4:
			case ItemID.ATTACK_POTION3:
			case ItemID.ATTACK_POTION2:
			case ItemID.ATTACK_POTION1:
				return ItemID.ATTACK_POTION4;
			case ItemID.RESTORE_POTION4:
			case ItemID.RESTORE_POTION3:
			case ItemID.RESTORE_POTION2:
			case ItemID.RESTORE_POTION1:
				return ItemID.RESTORE_POTION4;
			case ItemID.DEFENCE_POTION4:
			case ItemID.DEFENCE_POTION3:
			case ItemID.DEFENCE_POTION2:
			case ItemID.DEFENCE_POTION1:
				return ItemID.DEFENCE_POTION4;
			case ItemID.SUPER_ATTACK4:
			case ItemID.SUPER_ATTACK3:
			case ItemID.SUPER_ATTACK2:
			case ItemID.SUPER_ATTACK1:
				return ItemID.SUPER_ATTACK4;
			case ItemID.SUPER_STRENGTH4:
			case ItemID.SUPER_STRENGTH3:
			case ItemID.SUPER_STRENGTH2:
			case ItemID.SUPER_STRENGTH1:
				return ItemID.SUPER_STRENGTH4;
			case ItemID.SUPER_DEFENCE4:
			case ItemID.SUPER_DEFENCE3:
			case ItemID.SUPER_DEFENCE2:
			case ItemID.SUPER_DEFENCE1:
				return ItemID.SUPER_DEFENCE4;
			case ItemID.ANTIPOISON4:
			case ItemID.ANTIPOISON3:
			case ItemID.ANTIPOISON2:
			case ItemID.ANTIPOISON1:
				return ItemID.ANTIPOISON4;
			case ItemID.SUPERANTIPOISON4:
			case ItemID.SUPERANTIPOISON3:
			case ItemID.SUPERANTIPOISON2:
			case ItemID.SUPERANTIPOISON1:
				return ItemID.SUPERANTIPOISON4;
			case ItemID.ZAMORAK_BREW4:
			case ItemID.ZAMORAK_BREW3:
			case ItemID.ZAMORAK_BREW2:
			case ItemID.ZAMORAK_BREW1:
				return ItemID.ZAMORAK_BREW4;
			case ItemID.ENERGY_POTION4:
			case ItemID.ENERGY_POTION3:
			case ItemID.ENERGY_POTION2:
			case ItemID.ENERGY_POTION1:
				return ItemID.ENERGY_POTION4;
			case ItemID.SUPER_ENERGY4:
			case ItemID.SUPER_ENERGY3:
			case ItemID.SUPER_ENERGY2:
			case ItemID.SUPER_ENERGY1:
				return ItemID.SUPER_ENERGY4;
			case ItemID.SUPER_ENERGY4_20548:
			case ItemID.SUPER_ENERGY3_20549:
			case ItemID.SUPER_ENERGY2_20550:
			case ItemID.SUPER_ENERGY1_20551:
				return ItemID.SUPER_ENERGY4_20548;
			case ItemID.AGILITY_POTION4:
			case ItemID.AGILITY_POTION3:
			case ItemID.AGILITY_POTION2:
			case ItemID.AGILITY_POTION1:
				return ItemID.AGILITY_POTION4;
			case ItemID.GUTHIX_REST4:
			case ItemID.GUTHIX_REST3:
			case ItemID.GUTHIX_REST2:
			case ItemID.GUTHIX_REST1:
				return ItemID.GUTHIX_REST4;
			case ItemID.RELICYMS_BALM4:
			case ItemID.RELICYMS_BALM3:
			case ItemID.RELICYMS_BALM2:
			case ItemID.RELICYMS_BALM1:
				return ItemID.RELICYMS_BALM4;
			case ItemID.ANTIDOTE4:
			case ItemID.ANTIDOTE3:
			case ItemID.ANTIDOTE2:
			case ItemID.ANTIDOTE1:
				return ItemID.ANTIDOTE4;
			case ItemID.ANTIDOTE4_5952:
			case ItemID.ANTIDOTE3_5954:
			case ItemID.ANTIDOTE2_5956:
			case ItemID.ANTIDOTE1_5958:
				return ItemID.ANTIDOTE4_5952;
			case ItemID.COMBAT_POTION4:
			case ItemID.COMBAT_POTION3:
			case ItemID.COMBAT_POTION2:
			case ItemID.COMBAT_POTION1:
				return ItemID.COMBAT_POTION4;
			case ItemID.COMBAT_POTION4_26150:
			case ItemID.COMBAT_POTION3_26151:
			case ItemID.COMBAT_POTION2_26152:
			case ItemID.COMBAT_POTION1_26153:
				return ItemID.COMBAT_POTION4_26150;
			case ItemID.SANFEW_SERUM4:
			case ItemID.SANFEW_SERUM3:
			case ItemID.SANFEW_SERUM2:
			case ItemID.SANFEW_SERUM1:
				return ItemID.SANFEW_SERUM4;
			case ItemID.SANFEW_SERUM4_23559:
			case ItemID.SANFEW_SERUM3_23561:
			case ItemID.SANFEW_SERUM2_23563:
			case ItemID.SANFEW_SERUM1_23565:
				return ItemID.SANFEW_SERUM4_23559;
			case ItemID.DIVINE_SUPER_ATTACK_POTION4:
			case ItemID.DIVINE_SUPER_ATTACK_POTION3:
			case ItemID.DIVINE_SUPER_ATTACK_POTION2:
			case ItemID.DIVINE_SUPER_ATTACK_POTION1:
				return ItemID.DIVINE_SUPER_ATTACK_POTION4;
			case ItemID.DIVINE_SUPER_STRENGTH_POTION4:
			case ItemID.DIVINE_SUPER_STRENGTH_POTION3:
			case ItemID.DIVINE_SUPER_STRENGTH_POTION2:
			case ItemID.DIVINE_SUPER_STRENGTH_POTION1:
				return ItemID.DIVINE_SUPER_STRENGTH_POTION4;
			case ItemID.DIVINE_SUPER_DEFENCE_POTION4:
			case ItemID.DIVINE_SUPER_DEFENCE_POTION3:
			case ItemID.DIVINE_SUPER_DEFENCE_POTION2:
			case ItemID.DIVINE_SUPER_DEFENCE_POTION1:
				return ItemID.DIVINE_SUPER_DEFENCE_POTION4;
			case ItemID.BLIGHTED_SUPER_RESTORE4:
			case ItemID.BLIGHTED_SUPER_RESTORE3:
			case ItemID.BLIGHTED_SUPER_RESTORE2:
			case ItemID.BLIGHTED_SUPER_RESTORE1:
				return ItemID.BLIGHTED_SUPER_RESTORE4;
			case ItemID.ANCIENT_BREW4:
			case ItemID.ANCIENT_BREW3:
			case ItemID.ANCIENT_BREW2:
			case ItemID.ANCIENT_BREW1:
				return ItemID.ANCIENT_BREW4;
			case ItemID.MENAPHITE_REMEDY4:
			case ItemID.MENAPHITE_REMEDY3:
			case ItemID.MENAPHITE_REMEDY2:
			case ItemID.MENAPHITE_REMEDY1:
				return ItemID.MENAPHITE_REMEDY4;
			case ItemID.FORGOTTEN_BREW4:
			case ItemID.FORGOTTEN_BREW3:
			case ItemID.FORGOTTEN_BREW2:
			case ItemID.FORGOTTEN_BREW1:
				return ItemID.FORGOTTEN_BREW4;
			case ItemID.MOONLIGHT_POTION4:
			case ItemID.MOONLIGHT_POTION3:
			case ItemID.MOONLIGHT_POTION2:
			case ItemID.MOONLIGHT_POTION1:
				return ItemID.MOONLIGHT_POTION4;
			case ItemID.FISHING_POTION4:
			case ItemID.FISHING_POTION3:
			case ItemID.FISHING_POTION2:
			case ItemID.FISHING_POTION1:
				return ItemID.FISHING_POTION4;
			case ItemID.HUNTER_POTION4:
			case ItemID.HUNTER_POTION3:
			case ItemID.HUNTER_POTION2:
			case ItemID.HUNTER_POTION1:
				return ItemID.HUNTER_POTION4;
			case ItemID.SUPER_FISHING_POTION4:
			case ItemID.SUPER_FISHING_POTION3:
			case ItemID.SUPER_FISHING_POTION2:
			case ItemID.SUPER_FISHING_POTION1:
				return ItemID.SUPER_FISHING_POTION4;
			case ItemID.SUPER_HUNTER_POTION4:
			case ItemID.SUPER_HUNTER_POTION3:
			case ItemID.SUPER_HUNTER_POTION2:
			case ItemID.SUPER_HUNTER_POTION1:
				return ItemID.SUPER_HUNTER_POTION4;
			case ItemID.PRAYER_REGENERATION_POTION4:
			case ItemID.PRAYER_REGENERATION_POTION3:
			case ItemID.PRAYER_REGENERATION_POTION2:
			case ItemID.PRAYER_REGENERATION_POTION1:
				return ItemID.PRAYER_REGENERATION_POTION4;
			case ItemID.GOADING_POTION4:
			case ItemID.GOADING_POTION3:
			case ItemID.GOADING_POTION2:
			case ItemID.GOADING_POTION1:
				return ItemID.GOADING_POTION4;
			case ItemID.PRAYER_POTION4:
			case ItemID.PRAYER_POTION3:
			case ItemID.PRAYER_POTION2:
			case ItemID.PRAYER_POTION1:
				return ItemID.PRAYER_POTION4;
			case ItemID.PRAYER_POTION4_20393:
			case ItemID.PRAYER_POTION3_20394:
			case ItemID.PRAYER_POTION2_20395:
			case ItemID.PRAYER_POTION1_20396:
				return ItemID.PRAYER_POTION4_20393;
			case ItemID.SUPER_RESTORE4:
			case ItemID.SUPER_RESTORE3:
			case ItemID.SUPER_RESTORE2:
			case ItemID.SUPER_RESTORE1:
				return ItemID.SUPER_RESTORE4;
			case ItemID.SUPER_RESTORE4_23567:
			case ItemID.SUPER_RESTORE3_23569:
			case ItemID.SUPER_RESTORE2_23571:
			case ItemID.SUPER_RESTORE1_23573:
				return ItemID.SUPER_RESTORE4_23567;
			case ItemID.SARADOMIN_BREW4:
			case ItemID.SARADOMIN_BREW3:
			case ItemID.SARADOMIN_BREW2:
			case ItemID.SARADOMIN_BREW1:
				return ItemID.SARADOMIN_BREW4;
			case ItemID.SARADOMIN_BREW4_23575:
			case ItemID.SARADOMIN_BREW3_23577:
			case ItemID.SARADOMIN_BREW2_23579:
			case ItemID.SARADOMIN_BREW1_23581:
				return ItemID.SARADOMIN_BREW4_23575;
			case ItemID.SUPER_COMBAT_POTION4:
			case ItemID.SUPER_COMBAT_POTION3:
			case ItemID.SUPER_COMBAT_POTION2:
			case ItemID.SUPER_COMBAT_POTION1:
				return ItemID.SUPER_COMBAT_POTION4;
			case ItemID.SUPER_COMBAT_POTION4_23543:
			case ItemID.SUPER_COMBAT_POTION3_23545:
			case ItemID.SUPER_COMBAT_POTION2_23547:
			case ItemID.SUPER_COMBAT_POTION1_23549:
				return ItemID.SUPER_COMBAT_POTION4_23543;
			case ItemID.RANGING_POTION4:
			case ItemID.RANGING_POTION3:
			case ItemID.RANGING_POTION2:
			case ItemID.RANGING_POTION1:
				return ItemID.RANGING_POTION4;
			case ItemID.RANGING_POTION4_23551:
			case ItemID.RANGING_POTION3_23553:
			case ItemID.RANGING_POTION2_23555:
			case ItemID.RANGING_POTION1_23557:
				return ItemID.RANGING_POTION4_23551;
			case ItemID.MAGIC_POTION4:
			case ItemID.MAGIC_POTION3:
			case ItemID.MAGIC_POTION2:
			case ItemID.MAGIC_POTION1:
				return ItemID.MAGIC_POTION4;
			case ItemID.DIVINE_SUPER_COMBAT_POTION4:
			case ItemID.DIVINE_SUPER_COMBAT_POTION3:
			case ItemID.DIVINE_SUPER_COMBAT_POTION2:
			case ItemID.DIVINE_SUPER_COMBAT_POTION1:
				return ItemID.DIVINE_SUPER_COMBAT_POTION4;
			case ItemID.DIVINE_RANGING_POTION4:
			case ItemID.DIVINE_RANGING_POTION3:
			case ItemID.DIVINE_RANGING_POTION2:
			case ItemID.DIVINE_RANGING_POTION1:
				return ItemID.DIVINE_RANGING_POTION4;
			case ItemID.DIVINE_MAGIC_POTION4:
			case ItemID.DIVINE_MAGIC_POTION3:
			case ItemID.DIVINE_MAGIC_POTION2:
			case ItemID.DIVINE_MAGIC_POTION1:
				return ItemID.DIVINE_MAGIC_POTION4;
			case ItemID.DIVINE_BASTION_POTION4:
			case ItemID.DIVINE_BASTION_POTION3:
			case ItemID.DIVINE_BASTION_POTION2:
			case ItemID.DIVINE_BASTION_POTION1:
				return ItemID.DIVINE_BASTION_POTION4;
			case ItemID.DIVINE_BATTLEMAGE_POTION4:
			case ItemID.DIVINE_BATTLEMAGE_POTION3:
			case ItemID.DIVINE_BATTLEMAGE_POTION2:
			case ItemID.DIVINE_BATTLEMAGE_POTION1:
				return ItemID.DIVINE_BATTLEMAGE_POTION4;
			case ItemID.ANTIFIRE_POTION4:
			case ItemID.ANTIFIRE_POTION3:
			case ItemID.ANTIFIRE_POTION2:
			case ItemID.ANTIFIRE_POTION1:
				return ItemID.ANTIFIRE_POTION4;
			case ItemID.EXTENDED_ANTIFIRE4:
			case ItemID.EXTENDED_ANTIFIRE3:
			case ItemID.EXTENDED_ANTIFIRE2:
			case ItemID.EXTENDED_ANTIFIRE1:
				return ItemID.EXTENDED_ANTIFIRE4;
			case ItemID.SUPER_ANTIFIRE_POTION4:
			case ItemID.SUPER_ANTIFIRE_POTION3:
			case ItemID.SUPER_ANTIFIRE_POTION2:
			case ItemID.SUPER_ANTIFIRE_POTION1:
				return ItemID.SUPER_ANTIFIRE_POTION4;
			case ItemID.EXTENDED_SUPER_ANTIFIRE4:
			case ItemID.EXTENDED_SUPER_ANTIFIRE3:
			case ItemID.EXTENDED_SUPER_ANTIFIRE2:
			case ItemID.EXTENDED_SUPER_ANTIFIRE1:
				return ItemID.EXTENDED_SUPER_ANTIFIRE4;
			case ItemID.ANTIVENOM4:
			case ItemID.ANTIVENOM3:
			case ItemID.ANTIVENOM2:
			case ItemID.ANTIVENOM1:
				return ItemID.ANTIVENOM4;
			case ItemID.ANTIVENOM4_12913:
			case ItemID.ANTIVENOM3_12915:
			case ItemID.ANTIVENOM2_12917:
			case ItemID.ANTIVENOM1_12919:
				return ItemID.ANTIVENOM4_12913;
			case ItemID.EXTENDED_ANTIVENOM4:
			case ItemID.EXTENDED_ANTIVENOM3:
			case ItemID.EXTENDED_ANTIVENOM2:
			case ItemID.EXTENDED_ANTIVENOM1:
				return ItemID.EXTENDED_ANTIVENOM4;
			case ItemID.STAMINA_POTION4:
			case ItemID.STAMINA_POTION3:
			case ItemID.STAMINA_POTION2:
			case ItemID.STAMINA_POTION1:
				return ItemID.STAMINA_POTION4;
			case ItemID.STAMINA_POTION4_23583:
			case ItemID.STAMINA_POTION3_23585:
			case ItemID.STAMINA_POTION2_23587:
			case ItemID.STAMINA_POTION1_23589:
				return ItemID.STAMINA_POTION4_23583;
			case ItemID.EXTENDED_STAMINA_POTION4:
			case ItemID.EXTENDED_STAMINA_POTION3:
			case ItemID.EXTENDED_STAMINA_POTION2:
			case ItemID.EXTENDED_STAMINA_POTION1:
				return ItemID.EXTENDED_STAMINA_POTION4;
			case ItemID.BASTION_POTION4:
			case ItemID.BASTION_POTION3:
			case ItemID.BASTION_POTION2:
			case ItemID.BASTION_POTION1:
				return ItemID.BASTION_POTION4;
			case ItemID.BATTLEMAGE_POTION4:
			case ItemID.BATTLEMAGE_POTION3:
			case ItemID.BATTLEMAGE_POTION2:
			case ItemID.BATTLEMAGE_POTION1:
				return ItemID.BATTLEMAGE_POTION4;
			case ItemID.OVERLOAD_4:
			case ItemID.OVERLOAD_3:
			case ItemID.OVERLOAD_2:
			case ItemID.OVERLOAD_1:
				return ItemID.OVERLOAD_4;
			case ItemID.BLIGHTED_OVERLOAD_4:
			case ItemID.BLIGHTED_OVERLOAD_3:
			case ItemID.BLIGHTED_OVERLOAD_2:
			case ItemID.BLIGHTED_OVERLOAD_1:
				return ItemID.BLIGHTED_OVERLOAD_4;
			default:
				return 0;
		}
	}

	private void resetLootTracker()
	{
		npcLootValue = 0L;
		persistLootTrackerValue();
	}

	private void resetSupplyCostTracker()
	{
		supplyCostValue = 0L;
		potionSupplyCostValue = 0L;
		foodSupplyCostValue = 0L;
		cannonballSupplyCostValue = 0L;
		runeSupplyCostValue = 0L;
		ammoSupplyCostValue = 0L;
		zulrahScaleSupplyCostValue = 0L;
		potionSupplyDoseCount = 0L;
		foodSupplyCount = 0L;
		cannonballSupplyCount = 0L;
		runeSupplyCount = 0L;
		ammoSupplyCount = 0L;
		zulrahScaleSupplyCount = 0L;
		persistSupplyCostTrackerValue();
	}

	private void resetCombatXpTracker()
	{
		for (Skill skill : COMBAT_TRACKER_SKILLS)
		{
			combatXpGainedBySkill.put(skill, 0L);
			if (isLoggedIn())
			{
				lastSkillExperience.put(skill, client.getSkillExperience(skill));
			}
		}
		persistCombatXpTrackerValues();
	}

	private void resetSlayerXpTracker()
	{
		slayerXpGained = 0L;
		if (isLoggedIn())
		{
			lastSkillExperience.put(Skill.SLAYER, client.getSkillExperience(Skill.SLAYER));
		}
		persistSlayerXpTrackerValue();
	}

	void resetTrackers(boolean resetLoot, boolean resetSupplyCost, boolean resetCombatXp, boolean resetSlayerXp)
	{
		resetTrackers(resetLoot, resetSupplyCost, resetCombatXp, resetSlayerXp, false);
	}

	void resetTrackers(boolean resetLoot, boolean resetSupplyCost, boolean resetCombatXp, boolean resetSlayerXp, boolean resetDeathFees)
	{
		long generation = accountPersistenceGeneration;
		clientThread.invokeLater(() ->
		{
			if (started && generation == accountPersistenceGeneration && !accountPersistence().needsReload())
			{
				resetTrackersOnClientThread(resetLoot, resetSupplyCost, resetCombatXp, resetSlayerXp, resetDeathFees);
			}
		});
	}

	private void resetTrackersOnClientThread(boolean resetLoot, boolean resetSupplyCost, boolean resetCombatXp, boolean resetSlayerXp, boolean resetDeathFees)
	{
		if (resetLoot)
		{
			resetLootTracker();
		}

		if (resetSupplyCost)
		{
			resetSupplyCostTracker();
		}

		if (resetCombatXp)
		{
			resetCombatXpTracker();
		}

		if (resetSlayerXp)
		{
			resetSlayerXpTracker();
		}

		if (resetDeathFees)
		{
			deathFeesValue = 0L;
			deathFeeTracker.reset();
		}
		resetStatsCategories(resetLoot, resetSupplyCost, resetCombatXp, resetSlayerXp, resetDeathFees);
		checkpointStatsPersistence(System.currentTimeMillis(), true);
		resetCurrentSlayerTaskCategories(resetLoot, resetSupplyCost, resetCombatXp, resetSlayerXp);
		checkpointTrackerPersistence(System.currentTimeMillis(), true);
		updateChatTabTrackersLater();
		refreshStatsPanel(true);
	}

	private void resetStatsCategories(boolean resetLoot, boolean resetSupplyCost, boolean resetCombatXp, boolean resetSlayerXp, boolean resetDeathFees)
	{
		for (PvmToolsStatsPeriod period : PvmToolsStatsPeriod.values())
		{
			PvmToolsStats stats = getStats(period);
			if (resetLoot)
			{
				stats.resetLoot();
			}
			if (resetSupplyCost)
			{
				stats.resetSupplyCost();
			}
			if (resetCombatXp)
			{
				stats.resetCombatXp();
			}
			if (resetSlayerXp)
			{
				stats.resetSlayerXp();
			}
			if (resetDeathFees)
			{
				stats.resetDeathFees();
			}
			persistStatsValue(period);
		}
	}

	private void resetCurrentSlayerTaskCategories(boolean resetLoot, boolean resetSupplyCost, boolean resetCombatXp, boolean resetSlayerXp)
	{
		if (resetLoot)
		{
			currentSlayerTaskLootValue = 0L;
		}
		if (resetSupplyCost)
		{
			currentSlayerTaskSupplyCostValue = 0L;
			currentSlayerTaskPotionDoseCount = 0L;
			currentSlayerTaskFoodCount = 0L;
			currentSlayerTaskCannonballCount = 0L;
			currentSlayerTaskRuneCount = 0L;
			currentSlayerTaskAmmoCount = 0L;
			currentSlayerTaskZulrahScaleCount = 0L;
		}
		if (resetCombatXp)
		{
			currentSlayerTaskCombatXp = 0L;
		}
		if (resetSlayerXp)
		{
			currentSlayerTaskSlayerXp = 0L;
		}
		persistCurrentSlayerTaskState();
	}

	private void persistLootTrackerValue()
	{
		lootTrackerPersistenceDirty = true;
		checkpointTrackerPersistence(System.currentTimeMillis(), false);
	}

	private void writeLootTrackerValue()
	{
		writeAccountValue(SAVED_LOOT_TRACKER_KEY, Long.toString(npcLootValue));
	}

	private void persistSupplyCostTrackerValue()
	{
		supplyTrackerPersistenceDirty = true;
		checkpointTrackerPersistence(System.currentTimeMillis(), false);
	}

	private void writeSupplyCostTrackerValue()
	{
		writeAccountValue(SAVED_SUPPLY_COST_TRACKER_KEY, Long.toString(supplyCostValue));
		writeAccountValue(SAVED_SUPPLY_COST_BREAKDOWN_KEY,
			"potionValue=" + potionSupplyCostValue
				+ ";foodValue=" + foodSupplyCostValue
				+ ";cannonballValue=" + cannonballSupplyCostValue
				+ ";runeValue=" + runeSupplyCostValue
				+ ";ammoValue=" + ammoSupplyCostValue
				+ ";zulrahScaleValue=" + zulrahScaleSupplyCostValue
				+ ";potionDoses=" + potionSupplyDoseCount
				+ ";foodCount=" + foodSupplyCount
				+ ";cannonballCount=" + cannonballSupplyCount
				+ ";runeCount=" + runeSupplyCount
				+ ";ammoCount=" + ammoSupplyCount
				+ ";zulrahScaleCount=" + zulrahScaleSupplyCount);
	}

	private void persistCombatXpTrackerValues()
	{
		combatXpTrackerPersistenceDirty = true;
		checkpointTrackerPersistence(System.currentTimeMillis(), false);
	}

	private void writeCombatXpTrackerValues()
	{
		StringBuilder savedValues = new StringBuilder();
		for (Skill skill : COMBAT_TRACKER_SKILLS)
		{
			if (savedValues.length() > 0)
			{
				savedValues.append(';');
			}

			savedValues.append(skill.name())
				.append('=')
				.append(combatXpGainedBySkill.getOrDefault(skill, 0L));
		}

		writeAccountValue(SAVED_COMBAT_XP_TRACKER_KEY, savedValues.toString());
	}

	private void persistSlayerXpTrackerValue()
	{
		slayerXpTrackerPersistenceDirty = true;
		checkpointTrackerPersistence(System.currentTimeMillis(), false);
	}

	private void writeSlayerXpTrackerValue()
	{
		writeAccountValue(SAVED_SLAYER_XP_TRACKER_KEY, Long.toString(slayerXpGained));
	}

	private void checkpointTrackerPersistence(long nowMillis, boolean force)
	{
		if (!force
			&& nowMillis >= trackerPersistenceLastMillis
			&& nowMillis - trackerPersistenceLastMillis < TRACKER_PERSISTENCE_CHECKPOINT_INTERVAL_MILLIS)
		{
			return;
		}

		if (lootTrackerPersistenceDirty)
		{
			writeLootTrackerValue();
			lootTrackerPersistenceDirty = false;
		}
		if (supplyTrackerPersistenceDirty)
		{
			writeSupplyCostTrackerValue();
			supplyTrackerPersistenceDirty = false;
		}
		if (combatXpTrackerPersistenceDirty)
		{
			writeCombatXpTrackerValues();
			combatXpTrackerPersistenceDirty = false;
		}
		if (slayerXpTrackerPersistenceDirty)
		{
			writeSlayerXpTrackerValue();
			slayerXpTrackerPersistenceDirty = false;
		}

		trackerPersistenceLastMillis = Math.max(0L, nowMillis);
	}

	private long parseLongConfig(String value)
	{
		if (value == null || value.isBlank())
		{
			return 0L;
		}

		try
		{
			return Long.parseLong(value.trim());
		}
		catch (NumberFormatException ex)
		{
			return 0L;
		}
	}

	private int parseIntConfig(String value)
	{
		if (value == null || value.isBlank())
		{
			return 0;
		}

		try
		{
			return Integer.parseInt(value.trim());
		}
		catch (NumberFormatException ex)
		{
			return 0;
		}
	}

	private String formatDurationShort(long totalSeconds)
	{
		if (totalSeconds <= 0)
		{
			return "0m";
		}

		long hours = totalSeconds / 3600L;
		long minutes = totalSeconds % 3600L / 60L;
		if (hours > 0)
		{
			return hours + "h " + minutes + "m";
		}

		if (minutes > 0)
		{
			return minutes + "m";
		}

		return totalSeconds + "s";
	}

	private String formatShortValue(long value)
	{
		return QuantityFormatter.quantityToStackSize(value).toLowerCase(Locale.ENGLISH);
	}

	private boolean isNpcCombatInteraction(MenuOptionClicked event)
	{
		if (event.getMenuEntry() == null || event.getMenuEntry().getNpc() == null)
		{
			return false;
		}

		String option = Text.removeTags(event.getMenuOption()).toLowerCase(Locale.ENGLISH);
		return option.equals("attack") || option.startsWith("attack ") || option.contains("cast");
	}

	private void updateCombatSourceFromInteraction(Player player)
	{
		if (player != null && player.getInteracting() instanceof NPC)
		{
			setActiveCombatLootSource((NPC) player.getInteracting());
		}
	}

	private void setActiveCombatLootSource(NPC npc)
	{
		if (npc == null || npc.getName() == null || npc.getName().isBlank())
		{
			return;
		}
		activeCombatLootSourceName = Text.removeTags(npc.getName()).trim();
		activeCombatLootSourceLevel = Math.max(0, npc.getCombatLevel());
		activeCombatLootSourceTick = client.getTickCount();
		creditPrefightPotions();
	}

	private void creditPrefightPotions()
	{
		if (prefightPotions.isEmpty())
		{
			return;
		}

		int tick = client.getTickCount();
		boolean taskFight = config.slayerTrackingEnabled() && isFightingCurrentTaskTarget();
		boolean changed = false;
		for (PrefightPotion potion : prefightPotions)
		{
			if (!isPrefightPotionFresh(tick - potion.tick))
			{
				continue;
			}
			if (potion.missingOnTask && taskFight)
			{
				resumeCurrentSlayerTaskTimer();
				addCurrentTaskSupplyCost(potion.value, potion.count, SupplyCostType.POTION);
				changed = true;
			}
			if (potion.missingOnSource)
			{
				for (PvmToolsStatsPeriod period : PvmToolsStatsPeriod.values())
				{
					getStats(period).addCombatSupplyCost(
						activeCombatLootSourceName, activeCombatLootSourceLevel, Math.max(0L, potion.value));
					persistStatsValue(period);
				}
				changed = true;
			}
		}
		prefightPotions.clear();
		if (changed)
		{
			markCurrentSlayerTaskStateDirty();
			refreshStatsPanel();
		}
	}

	// Long enough to drink and walk up to the monster, short enough that a potion
	// drunk for something else is not charged to the next fight.
	static boolean isPrefightPotionFresh(int ticksSinceDrunk)
	{
		return ticksSinceDrunk >= 0 && ticksSinceDrunk <= ACTIVE_COMBAT_SOURCE_TICK_WINDOW;
	}

	private boolean isCannonPickupInteraction(MenuOptionClicked event)
	{
		String option = event.getMenuOption();
		String target = event.getMenuTarget();
		if (option == null || target == null)
		{
			return false;
		}

		String cleanOption = Text.removeTags(option).toLowerCase(Locale.ENGLISH);
		String cleanTarget = Text.removeTags(target).toLowerCase(Locale.ENGLISH);
		return (cleanOption.contains("pick-up") || cleanOption.contains("pickup"))
			&& cleanTarget.contains("cannon");
	}

	private void markPvmActivity()
	{
		resumeCurrentSlayerTaskTimer();
		long nowMillis = System.currentTimeMillis();
		if (lastToolkitActivityCheckMillis <= 0L
			|| nowMillis < lastToolkitActivityCheckMillis
			|| nowMillis - lastToolkitActivityCheckMillis >= TOOLKIT_UI_ACTIVITY_CHECK_INTERVAL_MILLIS)
		{
			lastToolkitActivityCheckMillis = nowMillis;
			claimToolkitUiForActivity(nowMillis);
		}
	}

	private void claimToolkitUiForActivity(long nowMillis)
	{
		String owner = configManager.getConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_KEY);
		String source = configManager.getConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_SOURCE_KEY);
		if (!ownsToolkitUi() && hasExplicitChatTabSelection() && !TOOLKIT_UI_SOURCE_MANUAL.equals(source))
		{
			setToolkitUiOwner(TOOLKIT_UI_OWNER_PVM, TOOLKIT_UI_SOURCE_ACTIVITY);
			return;
		}
		long leaseUntilMillis = parseLongConfig(configManager.getConfiguration(
			TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_LEASE_UNTIL_KEY));
		if (ToolkitUiLeasePolicy.shouldRenew(
			TOOLKIT_UI_OWNER_PVM,
			owner,
			source,
			leaseUntilMillis,
			nowMillis,
			TOOLKIT_UI_LEASE_RENEW_WINDOW_MILLIS))
		{
			renewToolkitUiLease(nowMillis);
			return;
		}

		if (ToolkitUiLeasePolicy.shouldClaim(
			TOOLKIT_UI_OWNER_PVM,
			owner,
			source,
			isOtherToolkitUiOwnerActive(),
			leaseUntilMillis,
			nowMillis))
		{
			setToolkitUiOwner(TOOLKIT_UI_OWNER_PVM, TOOLKIT_UI_SOURCE_ACTIVITY);
		}
	}

	// Talking to an NPC also counts as an interaction, so combat that uses up charges is
	// read from combat XP instead.
	private boolean isGainingCombatXp()
	{
		return lastCombatXpTick != Integer.MIN_VALUE
			&& client.getTickCount() - lastCombatXpTick <= COMBAT_WARNING_GRACE_TICKS;
	}

	private void markCombatActivity()
	{
		lastCombatActivityTick = client.getTickCount();
		markPvmActivity();
	}

	private boolean isCombatWarningActive()
	{
		Player player = client.getLocalPlayer();
		if (player != null && player.getInteracting() instanceof NPC)
		{
			lastCombatActivityTick = client.getTickCount();
			return true;
		}

		return lastCombatActivityTick != Integer.MIN_VALUE
			&& client.getTickCount() - lastCombatActivityTick <= COMBAT_WARNING_GRACE_TICKS;
	}

	private boolean handleToolkitTabToggle(MenuOptionClicked event)
	{
		if (!isAllChatTabClick(event))
		{
			return false;
		}

		int currentTick = client.getTickCount();
		long lastToggleTick = parseLongConfig(configManager.getConfiguration(
			TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_LAST_TOGGLE_TICK_KEY));
		if (lastToggleTick == currentTick)
		{
			return true;
		}

		configManager.setConfiguration(
			TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_LAST_TOGGLE_TICK_KEY, Integer.toString(currentTick));
		boolean pvmEnabled = isToolkitPluginEnabled(PVM_PLUGIN_CLASS_NAMES);
		boolean skillingEnabled = isToolkitPluginEnabled(SKILLING_PLUGIN_CLASS_NAME);
		String owner = configManager.getConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_KEY);
		String nextOwner;
		if (pvmEnabled && skillingEnabled)
		{
			nextOwner = TOOLKIT_UI_OWNER_PVM.equals(owner) ? TOOLKIT_UI_OWNER_SKILLING : TOOLKIT_UI_OWNER_PVM;
		}
		else
		{
			nextOwner = skillingEnabled ? TOOLKIT_UI_OWNER_SKILLING : TOOLKIT_UI_OWNER_PVM;
		}

		setToolkitUiOwner(nextOwner, TOOLKIT_UI_SOURCE_MANUAL);
		return true;
	}

	private static boolean isAllChatTabClick(MenuOptionClicked event)
	{
		Widget widget = event.getWidget();
		return event.getParam1() == ComponentID.CHATBOX_TAB_ALL
			|| (widget != null && (widget.getId() == ComponentID.CHATBOX_TAB_ALL
				|| widget.getParentId() == ComponentID.CHATBOX_TAB_ALL));
	}

	private void ensureToolkitOwnerAvailable()
	{
		String sessionId = getToolkitUiSessionId();
		String savedSessionId = configManager.getConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_SESSION_KEY);
		if (!sessionId.equals(savedSessionId))
		{
			configManager.unsetConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_LAST_TOGGLE_TICK_KEY);
			setToolkitUiOwner(TOOLKIT_UI_OWNER_PVM, TOOLKIT_UI_SOURCE_ACTIVITY);
			return;
		}

		String owner = configManager.getConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_KEY);
		if (hasExplicitChatTabSelection()
			&& !isToolkitUiManuallySelected()
			&& !TOOLKIT_UI_OWNER_PVM.equals(owner))
		{
			setToolkitUiOwner(TOOLKIT_UI_OWNER_PVM, TOOLKIT_UI_SOURCE_ACTIVITY);
			return;
		}
		if (TOOLKIT_UI_OWNER_PVM.equals(owner) && isToolkitPluginEnabled(PVM_PLUGIN_CLASS_NAMES))
		{
			return;
		}

		if (TOOLKIT_UI_OWNER_SKILLING.equals(owner) && isToolkitPluginEnabled(SKILLING_PLUGIN_CLASS_NAME))
		{
			return;
		}

		setToolkitUiOwner(TOOLKIT_UI_OWNER_PVM, TOOLKIT_UI_SOURCE_ACTIVITY);
	}

	private boolean isToolkitPluginEnabled(String... classNames)
	{
		for (Plugin plugin : pluginManager.getPlugins())
		{
			for (String className : classNames)
			{
				if (className.equals(plugin.getClass().getName()) && pluginManager.isPluginActive(plugin))
				{
					return true;
				}
			}
		}

		return false;
	}

	private void setToolkitUiOwner(String owner, String source)
	{
		long nowMillis = System.currentTimeMillis();
		configManager.setConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_SESSION_KEY, getToolkitUiSessionId());
		configManager.setConfiguration(
			TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_TICK_KEY, Integer.toString(client.getTickCount()));
		configManager.setConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_SOURCE_KEY, source);
		configManager.setConfiguration(
			TOOLKIT_UI_COORDINATION_GROUP,
			TOOLKIT_UI_OWNER_LEASE_UNTIL_KEY,
			Long.toString(ToolkitUiLeasePolicy.newLeaseUntil(nowMillis, TOOLKIT_UI_ACTIVITY_LEASE_MILLIS)));
		configManager.setConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_KEY, owner);
		clientThread.invokeLater(() ->
		{
			if (!started)
			{
				return;
			}

			syncInventoryInfoBox();
			updateChatTabTrackers();
		});
	}

	private void renewToolkitUiLease(long nowMillis)
	{
		configManager.setConfiguration(
			TOOLKIT_UI_COORDINATION_GROUP,
			TOOLKIT_UI_OWNER_LEASE_UNTIL_KEY,
			Long.toString(ToolkitUiLeasePolicy.newLeaseUntil(nowMillis, TOOLKIT_UI_ACTIVITY_LEASE_MILLIS)));
	}

	private boolean ownsToolkitUi()
	{
		return TOOLKIT_UI_OWNER_PVM.equals(configManager.getConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_KEY));
	}

	private boolean isOtherToolkitUiOwnerActive()
	{
		return TOOLKIT_UI_OWNER_SKILLING.equals(configManager.getConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_KEY))
			&& isToolkitPluginEnabled(SKILLING_PLUGIN_CLASS_NAME);
	}

	private boolean isToolkitUiReady()
	{
		if (!ownsToolkitUi())
		{
			return false;
		}

		long ownerTick = parseLongConfig(configManager.getConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_TICK_KEY));
		int currentTick = client.getTickCount();
		if (ownerTick > currentTick)
		{
			configManager.setConfiguration(TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_TICK_KEY, Integer.toString(Math.max(0, currentTick - 1)));
			return true;
		}

		return ownerTick < currentTick;
	}

	private boolean isTypeVisible(CombatPotionTimerType type)
	{
		return config.showPotionTimers();
	}

	private void removePotionTimers()
	{
		for (CombatPotionTimerType type : CombatPotionTimerType.values())
		{
			if (isPotionTimerType(type))
			{
				removeTimer(type);
			}
		}
	}

	private void removeTimers(CombatPotionTimerType... types)
	{
		for (CombatPotionTimerType type : types)
		{
			removeTimer(type);
		}
	}

	private void expireTimers(CombatPotionTimerType... types)
	{
		for (CombatPotionTimerType type : types)
		{
			expireTimer(type);
		}
	}

	private void expireTimer(CombatPotionTimerType type)
	{
		if (config.soundPotionExpired()
			&& isPotionTimerType(type)
			&& timers.containsKey(type)
			&& potionExpirySoundTriggered.add(type))
		{
			playWarningPing();
		}

		removeTimer(type);
	}

	private void removeTimer(CombatPotionTimerType type)
	{
		CombatPotionTimerInfoBox timer = timers.remove(type);
		if (timer != null && infoBoxManager != null)
		{
			infoBoxManager.removeInfoBox(timer);
		}
	}

	private void clearTimers()
	{
		if (infoBoxManager == null)
		{
			timers.clear();
			return;
		}
		for (CombatPotionTimerInfoBox timer : timers.values())
		{
			infoBoxManager.removeInfoBox(timer);
		}
		timers.clear();
	}

	private void clearPluginInfoBoxes()
	{
		infoBoxManager.removeIf(infoBox -> infoBox instanceof CombatPotionTimerInfoBox
			|| infoBox instanceof InventorySpacesInfoBox);
	}

	private void clearItemValueCaches()
	{
		lootItemUnitValueCache.clear();
		supplyItemUnitValueCache.clear();
		itemValueCacheTick = Integer.MIN_VALUE;
	}

	private void resetFamilyState()
	{
		deathFeeTracker.reset();
		clearItemValueCaches();
		consumableUsageTracker.reset();
		nextPoisonTick = -1;
		nextOverloadRefreshTick = -1;
		nextAntifireTick = -1;
		nextSuperAntifireTick = -1;
		lastAntifireTicks = -1;
		lastSuperAntifireTicks = -1;
		antiVenomPlusActive = false;
		antifireType = null;
		superAntifireType = null;
		resetPrayerCountdown();
		prayerExpirySoundTriggered = false;
		lastSkillExperience.clear();
		warningTriggered.clear();
		potionExpirySoundTriggered.clear();
		resetFlashSequence();
		valuableDropAlertKeys.clear();
		valuableDropFlashSequenceStartMillis = -1L;
		pendingSuperiorSpawn = null;
		pendingSuperiorSpawnTick = -1;
		superiorSpawnMessageTick = -1;
		closeWarningPopupInterface();
		inventoryFullWarningTriggered = false;
		hitpointsThresholdWarningTriggered = false;
		prayerThresholdWarningTriggered = false;
		hitpointsAudioWarningTriggered = false;
		prayerAudioWarningTriggered = false;
		resetCannonState();
	}

	private void removePrayerTimer()
	{
		removeTimer(CombatPotionTimerType.PRAYER);
	}

	private void resetPrayerCountdown()
	{
		prayerCountdownActive = false;
		estimatedPrayerEndTimeMillis = 0L;
		lastPrayerLevel = -1;
		lastPrayerBonus = Integer.MIN_VALUE;
		lastPrayerDrainEffect = -1;
	}

	private void removeInventoryInfoBox()
	{
		lastInventorySignature = Integer.MIN_VALUE;
		if (inventorySpacesInfoBox != null && infoBoxManager != null)
		{
			infoBoxManager.removeInfoBox(inventorySpacesInfoBox);
		}
		inventorySpacesInfoBox = null;
	}

	private int getInventorySignature(ItemContainer inventory)
	{
		int signature = 1;
		for (Item item : inventory.getItems())
		{
			signature = 31 * signature + (item == null ? -1 : item.getId());
			signature = 31 * signature + (item == null ? 0 : item.getQuantity());
		}
		return signature;
	}

	private int getOccupiedInventorySlots(ItemContainer inventory)
	{
		int occupiedSlots = 0;
		for (Item item : inventory.getItems())
		{
			if (isOccupiedInventorySlot(item))
			{
				occupiedSlots++;
			}
		}

		return occupiedSlots;
	}

	private long getInventoryValue(ItemContainer inventory)
	{
		long value = 0L;
		for (Item item : inventory.getItems())
		{
			if (!isOccupiedInventorySlot(item))
			{
				continue;
			}

			int itemId = itemManager.canonicalize(item.getId());
			long quantity = item.getQuantity();
			if (itemId == ItemID.COINS_995)
			{
				value += quantity;
				continue;
			}

			if (itemId == ItemID.PLATINUM_TOKEN)
			{
				value += quantity * 1000L;
				continue;
			}

			long price = getConfiguredLootPrice(itemId);
			if (price > 0)
			{
				value += quantity * price;
			}
		}

		return value;
	}

	private String buildInventoryTooltip(long inventoryValue)
	{
		return "Inventory value: " + QuantityFormatter.quantityToStackSize(inventoryValue) + " gp";
	}

	private boolean isOccupiedInventorySlot(Item item)
	{
		return item != null && item.getId() != -1 && item.getQuantity() > 0;
	}

	private boolean shouldDrawRenderable(Renderable renderable, boolean drawingUi)
	{
		// Runs for every renderable each frame, so the config is only read for a Death Spawn.
		if (!(renderable instanceof NPC) || !isDeathSpawn((NPC) renderable))
		{
			return true;
		}

		return !config.hideDeathSpawns();
	}

	private boolean isDeathSpawn(NPC npc)
	{
		switch (npc.getId())
		{
			case NpcID.SLAYER_NECHRYAEL_SPAWN:
			case NpcID.SUPERIOR_NECHRYAEL_MELEE_SPAWN:
			case NpcID.SUPERIOR_NECHRYAEL_RANGED_SPAWN:
			case NpcID.SUPERIOR_NECHRYAEL_MAGIC_SPAWN:
				return true;
			default:
				return false;
		}
	}

	private boolean isSuperiorSlayerMonster(NPC npc)
	{
		return npc != null && isSuperiorSlayerMonster(npc.getId());
	}

	private void tryShowConfirmedSuperiorAlert()
	{
		if (!config.flashSuperiorSpawns()
			|| pendingSuperiorSpawn == null
			|| !isSuperiorSpawnConfirmation(pendingSuperiorSpawnTick, superiorSpawnMessageTick))
		{
			return;
		}

		pendingSuperiorSpawn = null;
		pendingSuperiorSpawnTick = -1;
		superiorSpawnMessageTick = -1;
		startFlashSequence();
		showWarningPopup("Superior Slayer spawn", "Kill superior.");
	}

	static boolean isSuperiorSpawnConfirmation(int spawnTick, int messageTick)
	{
		return spawnTick >= 0
			&& messageTick >= 0
			&& Math.abs(spawnTick - messageTick) <= SUPERIOR_SPAWN_CONFIRMATION_TICKS;
	}

	private void cleanupSuperiorSpawnConfirmation()
	{
		int tick = client.getTickCount();
		if (pendingSuperiorSpawnTick >= 0
			&& tick - pendingSuperiorSpawnTick > SUPERIOR_SPAWN_CONFIRMATION_TICKS)
		{
			pendingSuperiorSpawn = null;
			pendingSuperiorSpawnTick = -1;
		}
		if (superiorSpawnMessageTick >= 0
			&& tick - superiorSpawnMessageTick > SUPERIOR_SPAWN_CONFIRMATION_TICKS)
		{
			superiorSpawnMessageTick = -1;
		}
	}

	private SuperiorSlayerHint getSuperiorSlayerHint(NPC npc)
	{
		if (npc == null)
		{
			return null;
		}
		return getSuperiorSlayerHint(npc.getId());
	}

	static boolean isSuperiorSlayerMonster(int npcId)
	{
		switch (npcId)
		{
			case NpcID.SUPERIOR_CRAWLING_HAND:
			case NpcID.SUPERIOR_CAVE_CRAWLER:
			case NpcID.SUPERIOR_CAVE_CRAWLER_ICE:
			case NpcID.SUPERIOR_BANSHEE:
			case NpcID.SUPERIOR_KOUREND_BANSHEE:
			case NpcID.SUPERIOR_ROCKSLUG:
			case NpcID.SUPERIOR_COCKATRICE:
			case NpcID.SUPERIOR_PYREFIEND:
			case NpcID.SUPERIOR_PYRELORD:
			case NpcID.SUPERIOR_BASILISK:
			case NpcID.SUPERIOR_BASILISK_KNIGHT:
			case NpcID.SUPERIOR_INFERNAL_MAGE:
			case NpcID.SUPERIOR_BLOODVELD:
			case NpcID.SUPERIOR_KOUREND_BLOODVELD:
			case NpcID.SUPERIOR_JELLY:
			case NpcID.SUPERIOR_KOUREND_JELLY:
			case NpcID.SUPERIOR_CHILLED_JELLY:
			case NpcID.SUPERIOR_CAVE_HORROR:
			case NpcID.SUPERIOR_ABBERANT_SPECTRE:
			case NpcID.SUPERIOR_KOUREND_SPECTRE:
			case NpcID.SUPERIOR_DUSTDEVIL:
			case NpcID.SUPERIOR_KURASK:
			case NpcID.SUPERIOR_SMOKE_DEVIL:
			case NpcID.SUPERIOR_GARGOYLE:
			case NpcID.SUPERIOR_DARK_BEAST:
			case NpcID.SUPERIOR_ABYSSAL_DEMON:
			case NpcID.SUPERIOR_NECHRYAEL:
			case NpcID.SUPERIOR_TUROTH:
			case NpcID.SUPERIOR_WYRM_DARK:
			case NpcID.SUPERIOR_WYRM_LIGHT:
			case NpcID.SUPERIOR_DRAKE:
			case NpcID.SUPERIOR_HYDRA:
			case NpcID.SUPERIOR_WARPED_TERRORBIRD:
			case NpcID.SUPERIOR_WARPED_TORTOISE:
			case NpcID.SUPERIOR_ARAXYTE:
			case NpcID.SUPERIOR_AQUANITE:
			case NpcID.SUPERIOR_AQUANITE_NOLURE:
			case NpcID.SUPERIOR_LAVA_STRYKEWYRM:
				return true;
			default:
				return false;
		}
	}

	// Jagex does not allow a client to say which prayer to use, so hints only cover gear and mechanics.
	// Superiors without such a hint have none.
	static SuperiorSlayerHint getSuperiorSlayerHint(int npcId)
	{
		switch (npcId)
		{
			case NpcID.SUPERIOR_CAVE_CRAWLER:
			case NpcID.SUPERIOR_CAVE_CRAWLER_ICE:
				return new SuperiorSlayerHint("Keep anti-poison ready and kill it like the normal crawler.");
			case NpcID.SUPERIOR_BANSHEE:
			case NpcID.SUPERIOR_KOUREND_BANSHEE:
				return new SuperiorSlayerHint("Keep your earmuffs or Slayer helmet on and burst it down.");
			case NpcID.SUPERIOR_ROCKSLUG:
				return new SuperiorSlayerHint("Remember salt when it is low.");
			case NpcID.SUPERIOR_COCKATRICE:
				return new SuperiorSlayerHint("Wear mirror protection and keep attacking safely.");
			case NpcID.SUPERIOR_BASILISK:
			case NpcID.SUPERIOR_BASILISK_KNIGHT:
				return new SuperiorSlayerHint("Wear mirror protection.");
			case NpcID.SUPERIOR_CAVE_HORROR:
				return new SuperiorSlayerHint("Wear witchwood icon or Slayer helmet.");
			case NpcID.SUPERIOR_ABBERANT_SPECTRE:
			case NpcID.SUPERIOR_KOUREND_SPECTRE:
				return new SuperiorSlayerHint("Wear nose protection.");
			case NpcID.SUPERIOR_DUSTDEVIL:
				return new SuperiorSlayerHint("Wear face protection.");
			case NpcID.SUPERIOR_KURASK:
			case NpcID.SUPERIOR_TUROTH:
				return new SuperiorSlayerHint("Use leaf-bladed or broad gear.");
			case NpcID.SUPERIOR_SMOKE_DEVIL:
				return new SuperiorSlayerHint("Keep face protection on while you burn it down.");
			case NpcID.SUPERIOR_GARGOYLE:
				return new SuperiorSlayerHint("Use rock hammer if the fight requires it.");
			case NpcID.SUPERIOR_DARK_BEAST:
				return new SuperiorSlayerHint("Keep HP high.");
			case NpcID.SUPERIOR_ABYSSAL_DEMON:
				return new SuperiorSlayerHint("Be ready for teleports during the fight.");
			case NpcID.SUPERIOR_NECHRYAEL:
				return new SuperiorSlayerHint("Ignore the Death Spawns while killing the superior.");
			case NpcID.SUPERIOR_DRAKE:
				return new SuperiorSlayerHint("Avoid standing in special attack damage.");
			case NpcID.SUPERIOR_HYDRA:
				return new SuperiorSlayerHint("Keep moving if specials appear.");
			case NpcID.SUPERIOR_ARAXYTE:
				return new SuperiorSlayerHint("Watch for venom or web pressure.");
			case NpcID.SUPERIOR_LAVA_STRYKEWYRM:
				return new SuperiorSlayerHint("Stay ready for Wilderness pressure.");
			default:
				return null;
		}
	}

	private boolean shouldFlashTimer(CombatPotionTimerType type)
	{
		return type == CombatPotionTimerType.PRAYER || config.flashPotionWarnings() && isCombatWarningActive();
	}

	private boolean isPotionTimerType(CombatPotionTimerType type)
	{
		return type != CombatPotionTimerType.PRAYER;
	}

	private boolean isPositive(Duration duration)
	{
		return !duration.isNegative() && !duration.isZero();
	}

	private void playWarningPing()
	{
		if (notifier != null)
		{
			notifier.notify(SOUND_ONLY_NOTIFICATION, "PvM Toolkit ping.");
		}
	}

	private boolean isToolkitUiManuallySelected()
	{
		return TOOLKIT_UI_SOURCE_MANUAL.equals(configManager.getConfiguration(
			TOOLKIT_UI_COORDINATION_GROUP, TOOLKIT_UI_OWNER_SOURCE_KEY));
	}

	private boolean hasExplicitChatTabSelection()
	{
		for (int slot = 0; slot < CHAT_TAB_TRACKER_SLOT_COMPONENTS.length; slot++)
		{
			if (isExplicitChatTabDisplay(getConfiguredChatTabDisplay(slot)))
			{
				return true;
			}
		}

		return isExplicitChatTabDisplay(config.tradeChatTabDisplay());
	}

	// Vanilla asks for the normal tab, which is no reason to claim the shared chat tabs.
	private static boolean isExplicitChatTabDisplay(ChatTabDisplay display)
	{
		return display != ChatTabDisplay.AUTOMATIC && display != ChatTabDisplay.VANILLA;
	}

	private static String getToolkitUiSessionId()
	{
		synchronized (System.getProperties())
		{
			String sessionId = System.getProperty(TOOLKIT_UI_SESSION_PROPERTY);
			if (sessionId == null || sessionId.isBlank())
			{
				sessionId = java.util.UUID.randomUUID().toString();
				System.setProperty(TOOLKIT_UI_SESSION_PROPERTY, sessionId);
			}

			return sessionId;
		}
	}

	private boolean isLoggedIn()
	{
		return client.getGameState() == GameState.LOGGED_IN;
	}

	/**
	 * Inventory changes made by a bank, storage or trade interface are transfers,
	 * not consumption. They must not become pending supply usage that a same-tick
	 * Magic XP packet can later confirm.
	 */
	private boolean isInventoryTransferInterfaceOpen()
	{
		return isVisibleWidget(client.getWidget(ComponentID.BANK_INVENTORY_ITEM_CONTAINER))
			|| isVisibleWidget(client.getWidget(ComponentID.GUIDE_PRICES_INVENTORY_ITEM_CONTAINER))
			|| isVisibleWidget(client.getWidget(ComponentID.GUIDE_PRICES_ITEM_CONTAINER))
			|| isVisibleWidget(client.getWidget(ComponentID.BANK_ITEM_CONTAINER))
			|| isVisibleWidget(client.getWidget(ComponentID.DEPOSIT_BOX_INVENTORY_ITEM_CONTAINER))
			|| isVisibleWidget(client.getWidget(ComponentID.GRAND_EXCHANGE_WINDOW_CONTAINER))
			|| isVisibleWidget(client.getWidget(ComponentID.GRAND_EXCHANGE_INVENTORY_INVENTORY_ITEM_CONTAINER))
			|| isVisibleWidget(client.getWidget(ComponentID.SHOP_INVENTORY_ITEM_CONTAINER))
			|| isVisibleWidget(client.getWidget(ComponentID.SEED_VAULT_ITEM_CONTAINER))
			|| isVisibleWidget(client.getWidget(ComponentID.SEED_VAULT_INVENTORY_ITEM_CONTAINER))
			|| isVisibleWidget(client.getWidget(ComponentID.GROUP_STORAGE_UI))
			|| isVisibleWidget(client.getWidget(ComponentID.GROUP_STORAGE_ITEM_CONTAINER))
			|| isVisibleWidget(client.getWidget(ComponentID.CHAMBERS_OF_XERIC_STORAGE_UNIT_PRIVATE_ITEM_CONTAINER))
			|| isVisibleWidget(client.getWidget(ComponentID.LOOTING_BAG_LOOTING_BAG_INVENTORY))
			// Raid storage and trading move supplies out of the inventory as well.
			|| isVisibleWidget(client.getWidget(InterfaceID.RAIDS_STORAGE_SHARED, 0))
			|| isVisibleWidget(client.getWidget(InterfaceID.RAIDS_STORAGE_SIDE, 0))
			|| isVisibleWidget(client.getWidget(InterfaceID.TOB_MIDWAY_STORES, 0))
			|| isVisibleWidget(client.getWidget(InterfaceID.TOA_MIDRAID_LOOT, 0))
			|| isVisibleWidget(client.getWidget(InterfaceID.TOA_MIDRAIDLOOT_BAG, 0))
			|| isVisibleWidget(client.getWidget(InterfaceID.TRADEMAIN, 0))
			|| isVisibleWidget(client.getWidget(InterfaceID.TRADESIDE, 0))
			|| isVisibleWidget(client.getWidget(InterfaceID.TRADECONFIRM, 0));
	}

	private boolean isDeathReclaimInterfaceOpen()
	{
		// Reclaim windows only. Death's Coffer and Items Kept on Death show
		// balances/quotes and do not establish that a payment was made.
		return isVisibleWidget(client.getWidget(InterfaceID.GRAVESTONE_GENERIC, 0))
			|| isVisibleWidget(client.getWidget(InterfaceID.GRAVESTONE_RETRIEVAL, 0))
			|| isVisibleWidget(client.getWidget(InterfaceID.DEATH_OFFICE, 0));
	}

	private boolean isVisibleWidget(Widget widget)
	{
		return widget != null && !widget.isHidden();
	}

	private boolean isResetGameState(GameState gameState)
	{
		return gameState == GameState.STARTING
			|| gameState == GameState.LOGIN_SCREEN
			|| gameState == GameState.LOGIN_SCREEN_AUTHENTICATOR
			|| gameState == GameState.LOGGING_IN
			|| gameState == GameState.HOPPING
			|| gameState == GameState.CONNECTION_LOST
			|| gameState == GameState.UNKNOWN;
	}

	private boolean isAntiVenomActive(int poisonValue)
	{
		return poisonValue < -38;
	}

	private boolean isPotionMessage(ChatMessageType type)
	{
		return type == ChatMessageType.SPAM || type == ChatMessageType.GAMEMESSAGE;
	}

	private static final class NpcDeathDropSource
	{
		private WorldPoint worldPoint;
		private final int tick;
		private final String name;
		private final int combatLevel;
		private final Map<Integer, Integer> groundItems = new HashMap<>();
		private boolean lootRecorded;
		private boolean deathObserved;
		private boolean serverLootObserved;

		private NpcDeathDropSource(WorldPoint worldPoint, int tick, String name, int combatLevel)
		{
			this.worldPoint = worldPoint;
			this.tick = tick;
			this.name = name == null ? "Unknown" : name;
			this.combatLevel = Math.max(0, combatLevel);
		}

		private WorldPoint getWorldPoint()
		{
			return worldPoint;
		}

		private int getTick()
		{
			return tick;
		}

		private String getName()
		{
			return name;
		}

		private int getCombatLevel()
		{
			return combatLevel;
		}

		private boolean markLootRecorded()
		{
			if (lootRecorded)
			{
				return false;
			}
			lootRecorded = true;
			return true;
		}

		private void markGround(int itemId, int quantity)
		{
			if (itemId > 0 && quantity > 0)
			{
				groundItems.merge(itemId, quantity, Integer::sum);
			}
		}

		private Map<Integer, Integer> getGroundItems()
		{
			return groundItems;
		}
	}

	private static final class PendingNpcLootSource
	{
		private final NpcDeathDropSource source;
		private final Map<Integer, Integer> remainingItems;
		private final Map<Integer, Integer> groundItems = new HashMap<>();
		private final int tick;

		private PendingNpcLootSource(NpcDeathDropSource source, Map<Integer, Integer> itemQuantities, int tick)
		{
			this.source = source;
			this.remainingItems = new HashMap<>(itemQuantities);
			for (Map.Entry<Integer, Integer> entry : source.getGroundItems().entrySet())
			{
				markGround(entry.getKey(), entry.getValue());
			}
			this.tick = tick;
		}

		private boolean matches(int itemId, WorldPoint groundPoint, String preferredSourceName)
		{
			if (remainingItems.getOrDefault(itemId, 0) <= 0)
			{
				return false;
			}
			if (preferredSourceName != null && !source.getName().equalsIgnoreCase(preferredSourceName))
			{
				return false;
			}

			WorldPoint origin = source.getWorldPoint();
			return origin == null || groundPoint == null
				|| origin.getPlane() == groundPoint.getPlane()
				&& origin.distanceTo2D(groundPoint) <= PENDING_SERVER_LOOT_MAX_DISTANCE;
		}

		private void claim(int itemId, int quantity)
		{
			int remaining = remainingItems.getOrDefault(itemId, 0) - Math.max(1, quantity);
			if (remaining > 0)
			{
				remainingItems.put(itemId, remaining);
			}
			else
			{
				remainingItems.remove(itemId);
			}
		}

		private void markGround(int itemId, int quantity)
		{
			int remaining = remainingItems.getOrDefault(itemId, 0);
			if (remaining <= 0)
			{
				return;
			}

			int ground = groundItems.getOrDefault(itemId, 0);
			groundItems.put(itemId, Math.min(remaining, ground + Math.max(0, quantity)));
		}

		// What can still arrive straight in the inventory: the listed loot that was not
		// seen on the ground.
		private int availableQuantity(int itemId)
		{
			return Math.max(0, remainingItems.getOrDefault(itemId, 0) - groundItems.getOrDefault(itemId, 0));
		}

		private void claimGround(int itemId, int quantity)
		{
			int ground = groundItems.getOrDefault(itemId, 0) - Math.max(1, quantity);
			if (ground > 0)
			{
				groundItems.put(itemId, ground);
			}
			else
			{
				groundItems.remove(itemId);
			}
			claim(itemId, quantity);
		}

		private boolean isEmpty()
		{
			return remainingItems.isEmpty();
		}

		private NpcDeathDropSource getSource()
		{
			return source;
		}

		private int getTick()
		{
			return tick;
		}
	}

	private static final class PrefightPotion
	{
		private final int tick;
		private final long value;
		private final long count;
		private final boolean missingOnTask;
		private final boolean missingOnSource;

		private PrefightPotion(int tick, long value, long count, boolean missingOnTask, boolean missingOnSource)
		{
			this.tick = tick;
			this.value = value;
			this.count = count;
			this.missingOnTask = missingOnTask;
			this.missingOnSource = missingOnSource;
		}
	}

	private static final class PendingDirectCurrencyGain
	{
		private final int itemId;
		private int quantity;
		private final int tick;

		private PendingDirectCurrencyGain(int itemId, int quantity, int tick)
		{
			this.itemId = itemId;
			this.quantity = quantity;
			this.tick = tick;
		}

		private int getItemId()
		{
			return itemId;
		}

		private int getQuantity()
		{
			return quantity;
		}

		private void claim(int claimedQuantity)
		{
			quantity = Math.max(0, quantity - Math.max(0, claimedQuantity));
		}

		private int getTick()
		{
			return tick;
		}
	}

	private static final class PendingGroundItemPickup
	{
		private final GroundItemKey key;
		private final int tick;
		private final int quantity;
		private int removedQuantity;
		private int removedDistance;
		private boolean containerCheckPending;

		private PendingGroundItemPickup(GroundItemKey key, int tick, int quantity)
		{
			this.key = key;
			this.tick = tick;
			this.quantity = Math.max(0, quantity);
			this.removedQuantity = 0;
		}

		private GroundItemKey getKey()
		{
			return key;
		}

		private int getTick()
		{
			return tick;
		}

		private void markRemoved(int quantity, int distanceToPlayer, boolean takenFromGround)
		{
			removedQuantity = Math.min(this.quantity, removedQuantity + Math.max(0, quantity));
			removedDistance = distanceToPlayer;
			containerCheckPending = takenFromGround;
		}

		private int getRemovedDistance()
		{
			return removedDistance;
		}

		private void cancelContainerCheck()
		{
			containerCheckPending = false;
		}

		// True once per removal that may be a container pickup.
		private boolean takeContainerCheck()
		{
			boolean pending = containerCheckPending;
			containerCheckPending = false;
			return pending;
		}

		private int getRemovedQuantity()
		{
			return removedQuantity;
		}

		private void consumeRemoved(int quantity)
		{
			removedQuantity = Math.max(0, removedQuantity - Math.max(0, quantity));
		}
	}

	private static final class CannonballUsageSample
	{
		private final long timeMillis;
		private final int count;

		private CannonballUsageSample(long timeMillis, int count)
		{
			this.timeMillis = timeMillis;
			this.count = count;
		}

		private long getTimeMillis()
		{
			return timeMillis;
		}

		private int getCount()
		{
			return count;
		}
	}

	private static final class GroundItemKey
	{
		private final int itemId;
		private final WorldPoint worldPoint;

		private GroundItemKey(int itemId, WorldPoint worldPoint)
		{
			this.itemId = itemId;
			this.worldPoint = worldPoint;
		}

		@Override
		public boolean equals(Object other)
		{
			if (this == other)
			{
				return true;
			}

			if (!(other instanceof GroundItemKey))
			{
				return false;
			}

			GroundItemKey that = (GroundItemKey) other;
			return itemId == that.itemId && Objects.equals(worldPoint, that.worldPoint);
		}

		@Override
		public int hashCode()
		{
			return Objects.hash(itemId, worldPoint);
		}
	}

	enum SupplyCostType
	{
		POTION,
		FOOD,
		CANNONBALL,
		RUNE,
		AMMO,
		ZULRAH_SCALE
	}

	private enum ChatTabTrackerType
	{
		LOOT,
		SUPPLY_COST,
		COMBAT_XP,
		SLAYER_XP,
		TOP_XP_SKILL
	}

}
