package com.arber.pvmtools;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.ToolTipManager;
import net.runelite.api.ItemID;
import net.runelite.api.Skill;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.LinkBrowser;
import net.runelite.client.util.QuantityFormatter;

class PvmToolsStatsPanel extends PluginPanel
{
	private static final String DISCORD_URL = "https://discord.gg/utYem4XhQS";
	private static final Color PROFIT_COLOR = new Color(70, 255, 100);
	private static final Color COST_COLOR = new Color(255, 90, 90);
	private static final Color XP_COLOR = new Color(255, 220, 80);
	private static final Color PB_COLOR = new Color(255, 196, 48);
	private static final Color PB_BACKGROUND = new Color(62, 49, 18);
	private static final Color MUTED_TEXT = new Color(190, 185, 170);
	private static final Color ON_COLOR = new Color(100, 255, 130);
	private static final Color OFF_COLOR = new Color(255, 110, 110);
	private static final Color CARD_BACKGROUND = new Color(34, 34, 34);
	private static final Color TOGGLE_ON_BACKGROUND = new Color(36, 58, 36);
	private static final Color TOGGLE_HOVER_BACKGROUND = new Color(54, 67, 54);
	private static final Color TOGGLE_OFF_HOVER_BACKGROUND = new Color(45, 45, 45);
	private static final int TOOLTIP_INITIAL_DELAY_MILLIS = 120;
	private static final int TOOLTIP_RESHOW_DELAY_MILLIS = 40;
	private static final int TASK_LOG_PAGE_SIZE = 20;
	private static final int LOOT_LOG_PAGE_SIZE = 10;
	// Width of one text line inside a card at the side panel's fixed 225 px.
	private static final int CARD_TEXT_WIDTH = 184;
	private static final int MIN_ITEM_NAME_LENGTH = 6;
	private static final String SUPPLY_USED_SUFFIX = "Used";
	private static final int COLLAPSE_TOGGLE_WIDTH = 28;
	private static final String COPY_LINK_TEXT = "Copy summary";
	private static final String SUMMARY_SIGNATURE = " (PvM Toolkit)";
	private static final DateTimeFormatter TASK_DATE_FORMATTER = DateTimeFormatter
		.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH)
		.withZone(ZoneId.systemDefault());

	private final PvmToolsPlugin plugin;
	private final JPanel contentContainer = new JPanel(new BorderLayout());
	private final JPanel mainContent = verticalContentPanel();
	private final JPanel taskLogContent = verticalContentPanel();
	private final JPanel lootLogContent = verticalContentPanel();
	private final Map<PvmToolsStatsPeriod, JButton> periodButtons = new EnumMap<>(PvmToolsStatsPeriod.class);
	private final Map<String, JLabel> valueLabels = new java.util.HashMap<>();
	private final Map<TrackerResetTarget, JCheckBox> resetCheckboxes = new EnumMap<>(TrackerResetTarget.class);
	private final List<QuickToggle> quickToggles = new ArrayList<>();
	private final List<JPanel> advancedOnlyPanels = new ArrayList<>();
	private final List<JPanel> simpleOnlyPanels = new ArrayList<>();
	private final AtomicBoolean refreshScheduled = new AtomicBoolean();
	private final AtomicBoolean refreshRequested = new AtomicBoolean();
	private JPanel taskHistoryCard;
	private JLabel chatTabScopeLabel;
	private JPanel chatTabScopeRow;
	private JLabel dropThresholdLabel;
	private JPanel taskTiles;
	private JPanel taskEfficiencyStrip;
	private JPanel taskCopyLink;
	private JPanel deathFeesStrip;
	private JPanel statusCard;
	private Component statusCardGap;
	private JLabel resetStatusLabel;
	private JPanel historicalSupplyRow;
	private JLabel topSkillNameLabel;
	private volatile PvmToolsStatsPeriod selectedPeriod = PvmToolsStatsPeriod.DAY;
	private PvmToolsPanelSnapshot panelSnapshot = PvmToolsPanelSnapshot.empty(PvmToolsStatsPeriod.DAY);
	private boolean taskLogVisible;
	private boolean lootLogVisible;
	private int visibleTrackedLootCount = LOOT_LOG_PAGE_SIZE;
	private boolean raidLootTabSelected;
	private List<Object> renderedLootLogSignature;
	private boolean renderedLootLogHasLoadingNames;
	private int renderedTaskHistorySize = -1;
	private long renderedNewestTaskFinishedMillis = -1L;
	private int renderedTaskHistoryVisibleCount = -1;
	private int visibleTaskHistoryCount = TASK_LOG_PAGE_SIZE;

	PvmToolsStatsPanel(PvmToolsPlugin plugin)
	{
		this.plugin = plugin;
		ToolTipManager.sharedInstance().setInitialDelay(TOOLTIP_INITIAL_DELAY_MILLIS);
		ToolTipManager.sharedInstance().setReshowDelay(TOOLTIP_RESHOW_DELAY_MILLIS);
		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

		contentContainer.setBackground(ColorScheme.DARK_GRAY_COLOR);
		contentContainer.add(mainContent, BorderLayout.CENTER);
		add(contentContainer, BorderLayout.NORTH);

		JLabel title = new JLabel("PvM Toolkit", SwingConstants.CENTER);
		title.setForeground(Color.WHITE);
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setAlignmentX(CENTER_ALIGNMENT);
		mainContent.add(title);
		mainContent.add(Box.createVerticalStrut(8));

		addCurrentTask(mainContent);
		mainContent.add(Box.createVerticalStrut(8));
		addTaskHistory(mainContent);
		mainContent.add(Box.createVerticalStrut(8));
		addPeriodButtons(mainContent);
		mainContent.add(Box.createVerticalStrut(8));
		addStatsCards(mainContent);
		mainContent.add(Box.createVerticalStrut(10));
		addQuickControls(mainContent);
		mainContent.add(Box.createVerticalStrut(10));
		addResetControls(mainContent);

		refresh();
	}

	boolean isMainViewVisible()
	{
		return !taskLogVisible && !lootLogVisible;
	}

	void refresh()
	{
		refreshRequested.set(true);
		if (!refreshScheduled.compareAndSet(false, true))
		{
			return;
		}

		refreshRequested.set(false);
		plugin.capturePanelSnapshot(selectedPeriod, snapshot -> SwingUtilities.invokeLater(() ->
		{
			try
			{
				if (snapshot == null)
				{
					return;
				}
				if (snapshot.getPeriod() != selectedPeriod)
				{
					refreshRequested.set(true);
					return;
				}
				panelSnapshot = snapshot;
				if (taskLogVisible)
				{
					refreshTaskLog(false);
					return;
				}
				if (lootLogVisible)
				{
					refreshLootLog(false);
					return;
				}

				boolean advanced = plugin.isAdvancedPanelMode();
				for (JPanel panel : advancedOnlyPanels)
				{
					panel.setVisible(advanced);
				}
				for (JPanel panel : simpleOnlyPanels)
				{
					panel.setVisible(!advanced);
				}

				refreshPeriodButtons();
				refreshCurrentTask();
				refreshPeriodStats();
				refreshTaskHistory();
				refreshQuickControls();
				revalidate();
				repaint();
			}
			finally
			{
				refreshScheduled.set(false);
				if (refreshRequested.get())
				{
					refresh();
				}
			}
		}));
	}

	private void addCurrentTask(JPanel content)
	{
		JPanel taskCard = statsCard("Current Slayer Task", "task");
		taskCard.setToolTipText("Task-only totals since this task was first recorded; selected-period totals include earlier activity and death fees.");
		addHeroMetric(taskCard, "taskName", "Task", XP_COLOR);

		taskTiles = tileGrid();
		addStatTile(taskTiles, "taskProgress", "Progress", MUTED_TEXT);
		addStatTile(taskTiles, "taskTime", "Time", MUTED_TEXT);
		addStatTile(taskTiles, "taskProfit", "Profit", PROFIT_COLOR);
		addStatTile(taskTiles, "taskXp", "XP", XP_COLOR);
		addStatTile(taskTiles, "taskProfitRate", "Profit / hour", PROFIT_COLOR);
		addStatTile(taskTiles, "taskXpRate", "XP / hour", XP_COLOR);
		taskCard.add(taskTiles);
		taskEfficiencyStrip = addInfoStrip(taskCard, "taskEfficiency", "Efficiency", MUTED_TEXT);
		taskCopyLink = addCopyLink(taskCard, () -> taskSummaryText(panelSnapshot.getCurrentTask()));
		content.add(taskCard);
	}

	private void addPeriodButtons(JPanel content)
	{
		JPanel periodPanel = new JPanel(new GridLayout(0, 2, 4, 4));
		periodPanel.setBackground(ColorScheme.DARK_GRAY_COLOR);
		periodPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
		for (PvmToolsStatsPeriod period : PvmToolsStatsPeriod.values())
		{
			JButton button = new JButton(period.getDisplayName());
			button.setFocusable(false);
			button.setToolTipText("Show " + period.getDisplayName() + " totals in the cards below.");
			button.addActionListener(e ->
			{
				selectedPeriod = period;
				refresh();
			});
			periodButtons.put(period, button);
			periodPanel.add(button);
		}
		content.add(periodPanel);
	}

	private void addStatsCards(JPanel content)
	{
		JPanel summaryCard = statsCard("Selected Period", "period");
		summaryCard.setToolTipText("Panel totals use the selected period.");
		addHeroMetric(summaryCard, "periodProfit", "Net profit", PROFIT_COLOR);

		JPanel overviewTiles = tileGrid();
		addStatTile(overviewTiles, "periodLoot", "Loot", PROFIT_COLOR);
		addStatTile(overviewTiles, "periodSupply", "Supply cost", COST_COLOR);
		addStatTile(overviewTiles, "periodTotalXp", "PvM XP", XP_COLOR);
		addTopSkillTile(overviewTiles);
		summaryCard.add(overviewTiles);
		deathFeesStrip = addInfoStrip(summaryCard, "periodDeathFees", "Death fees", COST_COLOR);
		simpleOnlyPanels.add(addInfoStrip(summaryCard, "periodSupplyMix", "Items used", MUTED_TEXT));
		simpleOnlyPanels.add(addInfoStrip(summaryCard, "periodAmmoMix", "Ammo & runes used", MUTED_TEXT));
		chatTabScopeLabel = new JLabel();
		chatTabScopeLabel.setForeground(MUTED_TEXT);
		chatTabScopeLabel.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
		chatTabScopeRow = centeredRow(chatTabScopeLabel, summaryCard.getBackground());
		summaryCard.add(chatTabScopeRow);
		addCopyLink(summaryCard, this::periodSummaryText);
		content.add(summaryCard);

		JPanel dropHighlightsCard = statsCard("Drop Highlights", "drops");
		addInfoStrip(dropHighlightsCard, "dropMostCommon", "Most often picked", PROFIT_COLOR);
		addInfoStrip(dropHighlightsCard, "dropMostValuable", "Top item by value", PROFIT_COLOR);
		addInfoStrip(dropHighlightsCard, "dropBestPickup", "Best single pickup", PROFIT_COLOR);
		addInfoStrip(dropHighlightsCard, "dropUnique", "Item types", MUTED_TEXT);
		JButton openLootButton = actionButton("Open Combat Loot Log", ColorScheme.DARKER_GRAY_COLOR, Color.WHITE);
		openLootButton.setToolTipText("See combat drops grouped by monster, with item icons and kill totals.");
		openLootButton.addActionListener(e -> showLootLog(false));
		JButton openRaidButton = actionButton("Open Raid & Chest Log", ColorScheme.DARKER_GRAY_COLOR, Color.WHITE);
		openRaidButton.setToolTipText("See reward chests from raids, Barrows, the Moons of Peril and the Fortis Colosseum, with supplies and profit per chest.");
		openRaidButton.addActionListener(e -> showLootLog(true));
		dropHighlightsCard.add(Box.createVerticalStrut(5));
		dropHighlightsCard.add(wideButtonRow(openLootButton));
		dropHighlightsCard.add(wideButtonRow(openRaidButton));
		content.add(Box.createVerticalStrut(8));
		content.add(dropHighlightsCard);

		JPanel supplyDetailsCard = statsCard("Supply Details", "supplies");
		addSupplyRow(supplyDetailsCard, "detailPotions", "Potions");
		addSupplyRow(supplyDetailsCard, "detailFood", "Food");
		addSupplyRow(supplyDetailsCard, "detailCannonballs", "Cannonballs");
		addSupplyRow(supplyDetailsCard, "detailRunes", "Runes & tablets");
		addSupplyRow(supplyDetailsCard, "detailAmmo", "Ammo");
		addSupplyRow(supplyDetailsCard, "detailZulrahScales", "Zulrah scales");
		historicalSupplyRow = addRow(supplyDetailsCard, "detailHistoricalSupplies", "Older supplies", COST_COLOR);
		historicalSupplyRow.setToolTipText("Saved supply costs recovered from the chat tracker; category details were not recorded.");
		historicalSupplyRow.setVisible(false);
		content.add(Box.createVerticalStrut(8));
		content.add(supplyDetailsCard);
		advancedOnlyPanels.add(supplyDetailsCard);

		JPanel xpDetailsCard = statsCard("XP Details", "xp");
		addRow(xpDetailsCard, "detailCombatXp", "Combat XP", XP_COLOR);
		addRow(xpDetailsCard, "detailSlayerXp", "Slayer XP", XP_COLOR);
		for (Skill skill : PvmToolsPlugin.COMBAT_TRACKER_SKILLS)
		{
			addRow(xpDetailsCard, skill.name(), formatSkillName(skill), MUTED_TEXT);
		}
		content.add(Box.createVerticalStrut(8));
		content.add(xpDetailsCard);
		advancedOnlyPanels.add(xpDetailsCard);

		statusCard = statsCard("Live Status", "live");
		addRow(statusCard, "cannonEstimate", "Cannon ammo", MUTED_TEXT);
		statusCardGap = Box.createVerticalStrut(8);
		content.add(statusCardGap);
		content.add(statusCard);
	}

	private void addTaskHistory(JPanel content)
	{
		taskHistoryCard = statsCard("Slayer Log", "slayerLog");
		content.add(taskHistoryCard);
	}

	private void refreshPeriodButtons()
	{
		for (Map.Entry<PvmToolsStatsPeriod, JButton> entry : periodButtons.entrySet())
		{
			boolean selected = entry.getKey() == selectedPeriod;
			entry.getValue().setBackground(selected ? ColorScheme.BRAND_ORANGE : ColorScheme.DARKER_GRAY_COLOR);
			entry.getValue().setForeground(selected ? Color.BLACK : Color.WHITE);
		}
	}

	private void refreshCurrentTask()
	{
		PvmTaskSnapshot task = panelSnapshot.getCurrentTask();
		taskTiles.setVisible(task.isActive());
		taskEfficiencyStrip.setVisible(task.isActive());
		taskCopyLink.setVisible(task.isActive());
		if (!task.isActive())
		{
			setValue("taskName", "No active task");
			return;
		}

		setValue("taskName", shorten(task.getName(), 16));
			setValue("taskProgress", formatTaskProgressCompact(task));
			setValue("taskTime", formatDurationCompact(task.getElapsedMillis()));
			setValue("taskProfit", formatSignedGpShort(task.getNetProfit()));
			setValueColor("taskProfit", task.getNetProfit() >= 0 ? PROFIT_COLOR : COST_COLOR);
			valueLabels.get("taskProfit").setToolTipText("Loot minus supplies from your Slayer task monsters only. Other kills count in Selected Period, not here.");
			setValue("taskXp", formatCompactCount(task.getCombatXp() + task.getSlayerXp()));
			long profitPerHour = perHour(task.getNetProfit(), task.getElapsedMillis());
			setValue("taskProfitRate", formatRate(task.getNetProfit(), task.getElapsedMillis(), true));
			setValueColor("taskProfitRate", profitPerHour >= 0 ? PROFIT_COLOR : COST_COLOR);
			setValue("taskXpRate", formatRate(task.getCombatXp() + task.getSlayerXp(), task.getElapsedMillis(), false));
			setValue("taskEfficiency", formatTaskEfficiency(task));
	}

	private void refreshPeriodStats()
	{
		PvmToolsStats stats = panelSnapshot.getStats();
		setValue("periodProfit", formatSignedGp(stats.getNetProfit()));
		setValueColor("periodProfit", stats.getNetProfit() >= 0 ? PROFIT_COLOR : COST_COLOR);
		setValue("periodLoot", formatGp(stats.getLootValue()));
		setValue("periodSupply", formatGp(stats.getSupplyCostValue()));
		long paidReclaims = stats.getDeathFeeCount();
		deathFeesStrip.setVisible(paidReclaims > 0L || stats.getDeathFeesValue() > 0L);
		String reclaimLabel = paidReclaims == 1L ? "paid reclaim" : "paid reclaims";
		setValue("periodDeathFees", formatGp(stats.getDeathFeesValue()) + " | " + formatCompactCount(paidReclaims) + " " + reclaimLabel);
		valueLabels.get("periodDeathFees").setToolTipText(String.format(Locale.ENGLISH,
			"%,d gp in death fees from %,d %s; included in net profit", stats.getDeathFeesValue(), paidReclaims, reclaimLabel));
		setValue("periodTotalXp", formatXp(stats.getCombatXp() + stats.getSlayerXp()));
		refreshTopPeriodSkill(stats);
		long potions = (stats.getPotionDoseCount() + 3L) / 4L;
		setValue("periodSupplyMix", "Pots " + formatCount(potions) + " | Food " + formatCount(stats.getFoodCount()) + " | Balls " + formatCount(stats.getCannonballCount()));
		setValue("periodAmmoMix", formatAmmoMix(stats));
		setValue("dropMostCommon", formatMostPicked("dropMostCommon", stats.getMostCommonDrop()));
		setValue("dropMostValuable", formatDropHighlight("dropMostValuable", stats.getMostValuableDrop()));
		setValue("dropBestPickup", formatDropHighlight("dropBestPickup", stats.getBestPickup()));
		setValue("dropUnique", formatCount(stats.getUniqueDropCount()) + " item types");
		setSupplyDetail("detailPotions", stats.getPotionSupplyCostValue(), potions, "potions");
		setSupplyDetail("detailFood", stats.getFoodSupplyCostValue(), stats.getFoodCount(), "eaten");
		setSupplyDetail("detailCannonballs", stats.getCannonballSupplyCostValue(), stats.getCannonballCount(), "fired");
		setSupplyDetail("detailRunes", stats.getRuneSupplyCostValue(), stats.getRuneCount(), "used");
		setSupplyDetail("detailAmmo", stats.getAmmoSupplyCostValue(), stats.getAmmoCount(), "used");
		setSupplyDetail("detailZulrahScales", stats.getZulrahScaleSupplyCostValue(), stats.getZulrahScaleCount(), "used");
		long historicalSupplyCost = stats.getOtherHistoricalSupplyCostValue();
		historicalSupplyRow.setVisible(historicalSupplyCost > 0L);
		setValue("detailHistoricalSupplies", formatGp(historicalSupplyCost));
		setValue("detailCombatXp", formatXp(stats.getCombatXp()));
		setValue("detailSlayerXp", formatXp(stats.getSlayerXp()));
		for (Skill skill : PvmToolsPlugin.COMBAT_TRACKER_SKILLS)
		{
			setValue(skill.name(), formatXp(stats.getCombatXp(skill)));
		}

		setValue("cannonEstimate", panelSnapshot.getCannonEstimate());
		boolean cannonPlaced = !PvmToolsPlugin.NO_CANNON_TEXT.equals(panelSnapshot.getCannonEstimate());
		statusCard.setVisible(cannonPlaced);
		statusCardGap.setVisible(cannonPlaced);
		chatTabScopeLabel.setText(plugin.isForeverTrackerMode() ? "Chat tabs show All-time totals" : "Chat tabs show this session");
		chatTabScopeRow.setVisible(plugin.isChatTrackersQuickEnabled());
	}

	private void refreshTaskHistory()
	{
		taskHistoryCard.removeAll();

		List<PvmTaskHistoryEntry> history = panelSnapshot.getTaskHistory();
		if (history.isEmpty())
		{
			addPlainLine(taskHistoryCard, "No finished tasks yet", MUTED_TEXT);
		}
		else
		{
			long totalProfit = history.stream().mapToLong(entry -> entry.getTask().getNetProfit()).sum();
			addPlainLine(
				taskHistoryCard,
				history.size() + (history.size() == 1 ? " task" : " tasks") + " | " + formatSignedGp(totalProfit),
				totalProfit >= 0 ? PROFIT_COLOR : COST_COLOR);
		}

		JButton openButton = actionButton("Open Slayer Log", ColorScheme.BRAND_ORANGE, Color.BLACK);
		openButton.setToolTipText("View every recorded Slayer task and its full breakdown.");
		openButton.addActionListener(e -> showTaskLog());
		taskHistoryCard.add(buttonRow(openButton));
	}

	private void showTaskLog()
	{
		lootLogVisible = false;
		taskLogVisible = true;
		renderedTaskHistorySize = -1;
		renderedNewestTaskFinishedMillis = -1L;
		renderedTaskHistoryVisibleCount = -1;
		visibleTaskHistoryCount = TASK_LOG_PAGE_SIZE;
		refreshTaskLog(true);
		showContent(taskLogContent);
		refresh();
	}

	private void showMainPanel()
	{
		taskLogVisible = false;
		lootLogVisible = false;
		showContent(mainContent);
		refresh();
	}

	private void showLootLog(boolean raids)
	{
		raidLootTabSelected = raids;
		taskLogVisible = false;
		lootLogVisible = true;
		visibleTrackedLootCount = LOOT_LOG_PAGE_SIZE;
		refreshLootLog(true);
		showContent(lootLogContent);
		refresh();
	}

	private void refreshLootLog(boolean force)
	{
		PvmToolsStats stats = panelSnapshot.getStats();
		List<PvmLootSourceStat> sources = lootSourcesForTab(stats.getCombatLootSources(), raidLootTabSelected);
		// Supplies are spent before any loot: a failed raid never gets a chest, and some
		// monsters are never looted. Their cost still belongs in the log.
		sources.addAll(stats.getSourcesAwaitingLoot(raidLootTabSelected));
		long totalKills = 0L;
		long allDrops = 0L;
		long countedLoot = 0L;
		long supplyCost = 0L;
		for (PvmLootSourceStat source : sources)
		{
			totalKills += source.getKills();
			allDrops += source.getTotalValue();
			countedLoot += panelSnapshot.getCountedLootValue(source);
			supplyCost += source.getSupplyCostValue();
		}

		// The open log is refreshed with every stats change; rebuild its cards only when it would look different.
		List<Object> signature = List.of(
			panelSnapshot.getPeriod(),
			raidLootTabSelected,
			visibleTrackedLootCount,
			sources.size(),
			allDrops,
			totalKills,
			countedLoot,
			supplyCost,
			countExcludedDrops(sources));
		if (!force && !renderedLootLogHasLoadingNames && signature.equals(renderedLootLogSignature))
		{
			return;
		}
		renderedLootLogSignature = signature;
		renderedLootLogHasLoadingNames = false;
		lootLogContent.removeAll();

		JLabel title = new JLabel((raidLootTabSelected ? "Chest Loot - " : "Combat Loot - ") + panelSnapshot.getPeriod().getDisplayName(), SwingConstants.CENTER);
		title.setForeground(Color.WHITE);
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setAlignmentX(CENTER_ALIGNMENT);
		lootLogContent.add(title);
		lootLogContent.add(Box.createVerticalStrut(8));

		JButton backButton = actionButton("Back to Stats", ColorScheme.DARKER_GRAY_COLOR, Color.WHITE);
		backButton.addActionListener(e -> showMainPanel());
		lootLogContent.add(buttonRow(backButton));
		lootLogContent.add(lootLogTabRow());
		lootLogContent.add(Box.createVerticalStrut(4));
		String excludeScope = raidLootTabSelected ? "this chest's" : "this monster's";
		JLabel excludeHint = new JLabel("<html><center>Click an item to leave it out of " + excludeScope + " counted profit. Panel totals and chat tabs are not affected.</center></html>", SwingConstants.CENTER);
		excludeHint.setForeground(MUTED_TEXT);
		excludeHint.setAlignmentX(CENTER_ALIGNMENT);
		lootLogContent.add(excludeHint);
		lootLogContent.add(Box.createVerticalStrut(8));

		JPanel summary = statsCard(raidLootTabSelected ? "Raid & Chest Summary" : "Combat Loot Summary");
		addStaticRow(summary, raidLootTabSelected ? "All rewards" : "All drops", formatGp(allDrops), MUTED_TEXT);
		addStaticRow(summary, "Counted loot", formatGp(countedLoot), PROFIT_COLOR);
		addStaticRow(summary, "Supply cost", formatGp(supplyCost), COST_COLOR);
		long totalProfit = countedLoot - supplyCost;
		addStaticRow(summary, "Counted profit", formatSignedGp(totalProfit), totalProfit >= 0L ? PROFIT_COLOR : COST_COLOR);
		if (raidLootTabSelected)
		{
			addStaticRow(summary, "Chests opened", formatCount(totalKills), MUTED_TEXT);
			if (totalKills > 0L)
			{
				long perRaid = totalProfit / totalKills;
				addStaticRow(summary, "Profit per chest", formatSignedGp(perRaid), perRaid >= 0L ? PROFIT_COLOR : COST_COLOR);
				long uniques = 0L;
				for (PvmLootSourceStat source : sources)
				{
					uniques += PvmRaidLoot.countUniqueRewards(source.getDrops());
				}
				addStaticRow(summary, "Unique rewards", formatCount(uniques), PB_COLOR);
			}
		}
		else
		{
			addStaticRow(summary, "Monsters", formatCount(sources.size()), MUTED_TEXT);
			addStaticRow(summary, "Kills", formatCount(totalKills), MUTED_TEXT);
		}
		lootLogContent.add(summary);
		lootLogContent.add(Box.createVerticalStrut(8));

		if (sources.isEmpty() && raidLootTabSelected)
		{
			JPanel emptyCard = statsCard("No Chest Loot Yet");
			addWrappedLine(emptyCard, "Open your reward chest and it is recorded here.", MUTED_TEXT);
			addWrappedLine(emptyCard, "Chambers of Xeric, Theatre of Blood, Tombs of Amascut, Barrows, Moons of Peril and Fortis Colosseum.", MUTED_TEXT);
			addWrappedLine(emptyCard, "Supplies used inside a raid are charged to that raid.", MUTED_TEXT);
			lootLogContent.add(emptyCard);
		}
		else if (sources.isEmpty())
		{
			JPanel emptyCard = statsCard("No Combat Loot Yet");
			addWrappedLine(emptyCard, "Pick up a monster's drop to start its loot record.", MUTED_TEXT);
			addWrappedLine(emptyCard, "Supplies used on a monster show here as well.", MUTED_TEXT);
			lootLogContent.add(emptyCard);
		}
		else
		{
			int displayedSources = Math.min(sources.size(), visibleTrackedLootCount);
			for (PvmLootSourceStat source : sources.subList(0, displayedSources))
			{
				lootLogContent.add(combatLootSourceCard(source));
				lootLogContent.add(Box.createVerticalStrut(6));
			}

			if (displayedSources < sources.size())
			{
				int remaining = sources.size() - displayedSources;
				JButton showMoreButton = actionButton(
					"Show More (" + remaining + " left)",
					ColorScheme.DARKER_GRAY_COLOR,
					Color.WHITE);
				showMoreButton.addActionListener(e ->
				{
					visibleTrackedLootCount += LOOT_LOG_PAGE_SIZE;
					refreshLootLog(true);
				});
				lootLogContent.add(buttonRow(showMoreButton));
			}
		}

		lootLogContent.revalidate();
		lootLogContent.repaint();
	}

	static List<PvmLootSourceStat> lootSourcesForTab(List<PvmLootSourceStat> sources, boolean raids)
	{
		List<PvmLootSourceStat> shown = new ArrayList<>();
		for (PvmLootSourceStat source : sources)
		{
			if (PvmRaidLoot.isChest(source.getName()) == raids)
			{
				shown.add(source);
			}
		}
		return shown;
	}

	private JPanel lootLogTabRow()
	{
		JPanel row = new JPanel(new GridLayout(1, 2, 4, 0));
		row.setBackground(ColorScheme.DARK_GRAY_COLOR);
		row.setBorder(BorderFactory.createEmptyBorder(4, 8, 2, 8));
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
		row.add(lootLogTabButton("Monsters", false));
		row.add(lootLogTabButton("Chests", true));
		return row;
	}

	private JButton lootLogTabButton(String text, boolean raids)
	{
		boolean selected = raidLootTabSelected == raids;
		JButton button = actionButton(
			text,
			selected ? ColorScheme.BRAND_ORANGE : ColorScheme.DARKER_GRAY_COLOR,
			selected ? Color.BLACK : Color.WHITE);
		button.addActionListener(e ->
		{
			if (raidLootTabSelected != raids)
			{
				raidLootTabSelected = raids;
				visibleTrackedLootCount = LOOT_LOG_PAGE_SIZE;
				refreshLootLog(true);
			}
		});
		return button;
	}

	// Leaving out an item that is worth nothing changes no total, but its cell still has to redraw.
	private int countExcludedDrops(List<PvmLootSourceStat> sources)
	{
		int excluded = 0;
		for (PvmLootSourceStat source : sources)
		{
			for (PvmDropStat drop : source.getDrops())
			{
				if (panelSnapshot.isLootExcluded(source.getName(), drop.getItemId()))
				{
					excluded++;
				}
			}
		}
		return excluded;
	}

	private JPanel combatLootSourceCard(PvmLootSourceStat source)
	{
		String title = source.getKills() > 0L
			? source.getName() + " x " + formatCount(source.getKills())
			: source.getName();
		JPanel card = statsCard(shorten(title, 27));
		boolean raid = PvmRaidLoot.isRaid(source.getName());
		boolean chest = PvmRaidLoot.isChest(source.getName());
		// For a chest the stored level is a raid score, shown on its own row below.
		String level = !chest && source.getCombatLevel() > 0 ? "Level " + source.getCombatLevel() + " | " : "";
		boolean awaitingLoot = source.getDrops().isEmpty();
		String itemLine = level + formatCount(source.getDrops().size()) + " item types";
		if (awaitingLoot)
		{
			itemLine = chest ? "No chest looted yet" : "No loot picked up yet";
		}
		addPlainLine(card, itemLine, MUTED_TEXT);
		long countedValue = panelSnapshot.getCountedLootValue(source);
		long profit = countedValue - source.getSupplyCostValue();
		if (!awaitingLoot)
		{
			addStaticRow(card, "Total", formatGp(source.getTotalValue()), MUTED_TEXT);
			addStaticRow(card, "Counted", formatGp(countedValue), PROFIT_COLOR);
		}
		addStaticRow(card, "Cost", formatGp(source.getSupplyCostValue()), COST_COLOR);
		addStaticRow(card, "Counted profit", formatSignedGp(profit), profit >= 0L ? PROFIT_COLOR : COST_COLOR);
		if (chest && source.getKills() > 0L)
		{
			long perChest = profit / source.getKills();
			addStaticRow(card, raid ? "Per raid" : "Per chest", formatSignedGp(perChest), perChest >= 0L ? PROFIT_COLOR : COST_COLOR);
		}
		if (raid && source.getKills() > 0L)
		{
			addStaticRow(card, "Unique rewards", formatCount(PvmRaidLoot.countUniqueRewards(source.getDrops())), PB_COLOR);
			String scoreLabel = PvmRaidLoot.scoreLabel(PvmRaidLoot.displayName(source.getName()));
			if (scoreLabel != null && source.getCombatLevel() > 0)
			{
				addStaticRow(card, scoreLabel, formatCount(source.getCombatLevel()), MUTED_TEXT);
			}
		}
		if (source.getLastLootMillis() > 0L)
		{
			addPlainLine(card, "Last: " + TASK_DATE_FORMATTER.format(Instant.ofEpochMilli(source.getLastLootMillis())), MUTED_TEXT);
		}

		JPanel itemGrid = new JPanel(new GridLayout(0, 4, 3, 3));
		itemGrid.setBackground(CARD_BACKGROUND);
		itemGrid.setBorder(BorderFactory.createEmptyBorder(5, 0, 2, 0));
		for (PvmDropStat drop : source.getDrops())
		{
			itemGrid.add(combatLootItemCell(source, drop));
		}
		card.add(itemGrid);
		addCopyLink(card, () -> sourceSummaryText(source));
		return card;
	}

	private JPanel combatLootItemCell(PvmLootSourceStat source, PvmDropStat drop)
	{
		boolean excluded = panelSnapshot.isLootExcluded(source.getName(), drop.getItemId());
		JPanel cell = new JPanel(new BorderLayout());
		cell.setBackground(excluded ? new Color(55, 35, 35) : ColorScheme.DARKER_GRAY_COLOR);
		cell.setPreferredSize(new Dimension(58, 52));
		boolean unique = PvmRaidLoot.isRaid(source.getName()) && PvmRaidLoot.isUniqueReward(drop.getItemId());
		Color borderColor = unique ? PB_COLOR : ColorScheme.DARK_GRAY_COLOR;
		cell.setBorder(BorderFactory.createLineBorder(excluded ? COST_COLOR.darker() : borderColor));

		JLabel icon = new JLabel("", SwingConstants.CENTER);
		String itemName = plugin.getItemDisplayName(drop.getItemId());
		// The name arrives later without changing any total, so the next refresh must not be skipped.
		renderedLootLogHasLoadingNames |= PvmToolsPlugin.ITEM_NAME_LOADING_TEXT.equals(itemName);
		icon.setToolTipText("<html>" + itemName + (unique ? "<br><b>Unique reward</b>" : "") + "<br>Quantity: " + formatCount(drop.getQuantity())
			+ "<br>Value: " + formatGp(drop.getValue())
			+ "<br><b>Click to " + (excluded ? "include" : "exclude") + " for " + source.getName() + "</b></html>");
		icon.setEnabled(!excluded);
		plugin.addItemImageTo(icon, drop.getItemId(), (int) Math.min(Integer.MAX_VALUE, drop.getQuantity()));
		MouseAdapter toggleListener = new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent event)
			{
				plugin.toggleCombatLootItemExcluded(source.getName(), drop.getItemId());
			}
		};
		icon.addMouseListener(toggleListener);
		cell.addMouseListener(toggleListener);
		cell.add(icon, BorderLayout.CENTER);
		return cell;
	}

	private void showContent(JPanel content)
	{
		contentContainer.removeAll();
		contentContainer.add(content, BorderLayout.CENTER);
		contentContainer.revalidate();
		contentContainer.repaint();
	}

	private void refreshTaskLog(boolean force)
	{
		List<PvmTaskHistoryEntry> history = panelSnapshot.getTaskHistory();
		long newestFinishedMillis = history.isEmpty() ? 0L : history.get(0).getFinishedMillis();
		if (!force
			&& history.size() == renderedTaskHistorySize
			&& newestFinishedMillis == renderedNewestTaskFinishedMillis
			&& visibleTaskHistoryCount == renderedTaskHistoryVisibleCount)
		{
			return;
		}

		renderedTaskHistorySize = history.size();
		renderedNewestTaskFinishedMillis = newestFinishedMillis;
		renderedTaskHistoryVisibleCount = visibleTaskHistoryCount;
		taskLogContent.removeAll();

		JLabel title = new JLabel("Slayer Task Log", SwingConstants.CENTER);
		title.setForeground(Color.WHITE);
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setAlignmentX(CENTER_ALIGNMENT);
		taskLogContent.add(title);
		taskLogContent.add(Box.createVerticalStrut(8));

		JButton backButton = actionButton("Back to Stats", ColorScheme.DARKER_GRAY_COLOR, Color.WHITE);
		backButton.addActionListener(e -> showMainPanel());
		taskLogContent.add(buttonRow(backButton));
		taskLogContent.add(Box.createVerticalStrut(8));

		addTaskLogSummary(history);
		taskLogContent.add(Box.createVerticalStrut(8));
		if (history.isEmpty())
		{
			JPanel emptyCard = statsCard("Task History");
			addPlainLine(emptyCard, "Finished tasks will appear here.", MUTED_TEXT);
			taskLogContent.add(emptyCard);
		}
		else
		{
			int displayedTasks = Math.min(history.size(), visibleTaskHistoryCount);
			Map<String, PvmTaskPersonalBest> personalBests = PvmTaskPersonalBest.index(history);
			for (PvmTaskHistoryEntry entry : history.subList(0, displayedTasks))
			{
				taskLogContent.add(taskLogCard(
					entry,
					personalBests.get(taskRecordKey(entry.getTask().getName()))));
				taskLogContent.add(Box.createVerticalStrut(8));
			}

			if (displayedTasks < history.size())
			{
				int remainingTasks = history.size() - displayedTasks;
				JButton showMoreButton = actionButton(
					"Show More (" + remainingTasks + " left)",
					ColorScheme.DARKER_GRAY_COLOR,
					Color.WHITE);
				showMoreButton.addActionListener(e ->
				{
					visibleTaskHistoryCount += TASK_LOG_PAGE_SIZE;
					refreshTaskLog(true);
				});
				taskLogContent.add(buttonRow(showMoreButton));
				taskLogContent.add(Box.createVerticalStrut(6));
			}
		}

		JButton clearButton = actionButton("Clear Slayer Log", new Color(105, 42, 42), Color.WHITE);
		clearButton.setEnabled(!history.isEmpty());
		clearButton.setToolTipText("Permanently delete all saved Slayer task history.");
		clearButton.addActionListener(e -> confirmClearTaskHistory());
		taskLogContent.add(buttonRow(clearButton));
		taskLogContent.revalidate();
		taskLogContent.repaint();
	}

	private void addTaskLogSummary(List<PvmTaskHistoryEntry> history)
	{
		long totalTime = 0L;
		long totalLoot = 0L;
		long totalCost = 0L;
		long totalCombatXp = 0L;
		long totalSlayerXp = 0L;
		for (PvmTaskHistoryEntry entry : history)
		{
			PvmTaskSnapshot task = entry.getTask();
			totalTime += task.getElapsedMillis();
			totalLoot += task.getLootValue();
			totalCost += task.getSupplyCostValue();
			totalCombatXp += task.getCombatXp();
			totalSlayerXp += task.getSlayerXp();
		}

		long totalProfit = totalLoot - totalCost;
		JPanel summary = statsCard("History Summary");
		addStaticRow(summary, "Tasks", formatCount(history.size()), MUTED_TEXT);
		addStaticRow(summary, "Time", formatDuration(totalTime), MUTED_TEXT);
		addStaticRow(summary, "Loot", formatGp(totalLoot), PROFIT_COLOR);
		addStaticRow(summary, "Supplies", formatGp(totalCost), COST_COLOR);
		addStaticRow(summary, "Profit", formatSignedGp(totalProfit), totalProfit >= 0 ? PROFIT_COLOR : COST_COLOR);
		addStaticRow(summary, "Profit / hour", formatRate(totalProfit, totalTime, true), totalProfit >= 0 ? PROFIT_COLOR : COST_COLOR);
		addStaticRow(summary, "Combat XP", formatXp(totalCombatXp), XP_COLOR);
		addStaticRow(summary, "Slayer XP", formatXp(totalSlayerXp), XP_COLOR);
		addStaticRow(
			summary,
			"Monsters tracked",
			formatCount(PvmTaskPersonalBest.index(history).size()),
			PB_COLOR);
		taskLogContent.add(summary);
	}

	private JPanel taskLogCard(PvmTaskHistoryEntry entry, PvmTaskPersonalBest personalBest)
	{
		PvmTaskSnapshot task = entry.getTask();
		JPanel card = statsCard(task.getName());
		addPersonalBestBanner(card, entry, personalBest);
		String finished = entry.getFinishedMillis() > 0L
			? TASK_DATE_FORMATTER.format(Instant.ofEpochMilli(entry.getFinishedMillis()))
			: "Unknown date";
		// One line with both is cut off at the narrowest sidebar width.
		if (!task.getLocation().isBlank())
		{
			addPlainLine(card, task.getLocation(), MUTED_TEXT);
		}
		addPlainLine(card, finished, MUTED_TEXT);

		JPanel metrics = tileGrid();
		addStaticTile(metrics, formatTaskProgressCompact(task), "Kills", MUTED_TEXT);
		addStaticTile(metrics, formatDurationCompact(task.getElapsedMillis()), "Time", MUTED_TEXT);
		addStaticTile(metrics, formatCompactCount(task.getLootValue()), "Loot", PROFIT_COLOR);
		addStaticTile(metrics, formatCompactCount(task.getSupplyCostValue()), "Supplies", COST_COLOR);
		addStaticTile(metrics, formatSignedGpShort(task.getNetProfit()), "Profit", task.getNetProfit() >= 0 ? PROFIT_COLOR : COST_COLOR);
		addStaticTile(metrics, formatCompactCount(task.getCombatXp() + task.getSlayerXp()), "Total XP", XP_COLOR);
		card.add(metrics);

		addStaticRow(card, "Combat XP", formatCompactCount(task.getCombatXp()), XP_COLOR);
		addStaticRow(card, "Slayer XP", formatCompactCount(task.getSlayerXp()), XP_COLOR);
		addStaticRow(card, "Profit / hour", formatRate(task.getNetProfit(), task.getElapsedMillis(), true), task.getNetProfit() >= 0 ? PROFIT_COLOR : COST_COLOR);
		addStaticRow(card, "XP / hour", formatRate(task.getCombatXp() + task.getSlayerXp(), task.getElapsedMillis(), false), XP_COLOR);
		addPersonalBestComparison(card, personalBest);
		long potions = (task.getPotionDoseCount() + 3L) / 4L;
		addPlainLine(
			card,
			"Potions " + formatCount(potions) + " | Food " + formatCount(task.getFoodCount()) + " | Balls " + formatCount(task.getCannonballCount()),
			MUTED_TEXT);
		addPlainLine(
			card,
			"Runes " + formatCount(task.getRuneCount()) + " | Ammo " + formatCount(task.getAmmoCount()) + " | Scales " + formatCount(task.getZulrahScaleCount()),
			MUTED_TEXT);
		addCopyLink(card, () -> taskSummaryText(task));
		return card;
	}

	private void addPersonalBestBanner(
		JPanel card,
		PvmTaskHistoryEntry entry,
		PvmTaskPersonalBest personalBest)
	{
		if (personalBest == null)
		{
			return;
		}

		String text;
		if (personalBest.isFirstRecord(entry))
		{
			text = "FIRST RECORD";
		}
		else
		{
			EnumSet<PvmTaskPersonalBest.Metric> newRecords = personalBest.getNewRecords(entry);
			if (!newRecords.isEmpty())
			{
				text = formatRecordBadge("NEW PB", newRecords);
			}
			else
			{
				EnumSet<PvmTaskPersonalBest.Metric> currentRecords =
					personalBest.getCurrentRecords(entry);
				if (currentRecords.isEmpty())
				{
					return;
				}
				text = formatRecordBadge("PB", currentRecords);
			}
		}

		JLabel label = new JLabel(text, SwingConstants.CENTER);
		label.setForeground(PB_COLOR);
		label.setFont(FontManager.getRunescapeBoldFont());
		label.setBorder(BorderFactory.createEmptyBorder(5, 4, 5, 4));
		card.add(centeredRow(label, PB_BACKGROUND));
		card.add(Box.createVerticalStrut(3));
	}

	private void addPersonalBestComparison(JPanel card, PvmTaskPersonalBest personalBest)
	{
		if (personalBest == null || personalBest.getTaskCount() <= 1)
		{
			return;
		}

		JPanel comparison = new JPanel();
		comparison.setLayout(new BoxLayout(comparison, BoxLayout.Y_AXIS));
		comparison.setBackground(new Color(29, 29, 29));
		comparison.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(new Color(78, 62, 24)),
			BorderFactory.createEmptyBorder(4, 4, 5, 4)));
		comparison.setMaximumSize(new Dimension(Integer.MAX_VALUE, 108));

		JLabel title = new JLabel("Personal Bests", SwingConstants.CENTER);
		title.setForeground(PB_COLOR);
		title.setFont(FontManager.getRunescapeSmallFont());
		title.setAlignmentX(CENTER_ALIGNMENT);
		comparison.add(title);
		comparison.add(Box.createVerticalStrut(3));

		JPanel table = new JPanel(new GridLayout(0, 3, 3, 2));
		table.setBackground(comparison.getBackground());
		addPersonalBestCell(table, "", MUTED_TEXT);
		addPersonalBestCell(table, "PB", PB_COLOR);
		addPersonalBestCell(table, "Average", MUTED_TEXT);
		addPersonalBestCell(table, "Time", MUTED_TEXT);
		addPersonalBestCell(
			table,
			personalBest.getFastestMillis() > 0L
				? formatDurationCompact(personalBest.getFastestMillis())
				: "-",
			PB_COLOR);
		addPersonalBestCell(
			table,
			formatDurationCompact(personalBest.getAverageElapsedMillis()),
			MUTED_TEXT);
		addPersonalBestCell(table, "Profit", MUTED_TEXT);
		addPersonalBestCell(table, formatSignedGpShort(personalBest.getBestProfit()), PB_COLOR);
		addPersonalBestCell(table, formatSignedGpShort(personalBest.getAverageProfit()), MUTED_TEXT);
		addPersonalBestCell(table, "XP", MUTED_TEXT);
		addPersonalBestCell(table, formatCompactCount(personalBest.getMostXp()), PB_COLOR);
		addPersonalBestCell(table, formatCompactCount(personalBest.getAverageXp()), MUTED_TEXT);
		comparison.add(table);

		card.add(Box.createVerticalStrut(5));
		card.add(comparison);
	}

	private void addPersonalBestCell(JPanel parent, String text, Color color)
	{
		JLabel label = new JLabel(text, SwingConstants.CENTER);
		label.setForeground(color);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setOpaque(true);
		label.setBackground(new Color(24, 24, 24));
		label.setBorder(BorderFactory.createEmptyBorder(2, 1, 2, 1));
		parent.add(label);
	}

	private void confirmClearTaskHistory()
	{
		int result = JOptionPane.showConfirmDialog(
			this,
			"Permanently clear every saved Slayer task?",
			"Clear Slayer Log",
			JOptionPane.YES_NO_OPTION,
			JOptionPane.WARNING_MESSAGE);
		if (result == JOptionPane.YES_OPTION)
		{
			plugin.clearTaskHistory();
			renderedTaskHistorySize = -1;
			renderedTaskHistoryVisibleCount = -1;
			visibleTaskHistoryCount = TASK_LOG_PAGE_SIZE;
			refresh();
		}
	}

	private void addQuickControls(JPanel content)
	{
		// The rows below are added to the group, so the whole section folds away as one.
		CollapsibleCard group = new CollapsibleCard("Quick controls", "quickControls", false);
		content.add(group);
		content = group;

		JPanel settingsRow = new JPanel(new BorderLayout());
		settingsRow.setBackground(ColorScheme.DARK_GRAY_COLOR);
		settingsRow.setBorder(BorderFactory.createEmptyBorder(0, 16, 7, 16));
		settingsRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
		JButton settingsButton = new JButton("How to open settings");
		settingsButton.setFocusable(false);
		settingsButton.setBackground(ColorScheme.BRAND_ORANGE);
		settingsButton.setForeground(Color.BLACK);
		settingsButton.setToolTipText("<html><b>How to open settings</b><br>Shows where PvM Toolkit's full settings are.</html>");
		settingsButton.addActionListener(e -> JOptionPane.showMessageDialog(
			this,
			"Open RuneLite's Configuration (wrench icon), search for PvM Toolkit and click its cog icon.",
			"PvM Toolkit Settings",
			JOptionPane.INFORMATION_MESSAGE));
		settingsRow.add(settingsButton, BorderLayout.CENTER);
		content.add(settingsRow);

		JPanel discordRow = new JPanel(new BorderLayout());
		discordRow.setBackground(ColorScheme.DARK_GRAY_COLOR);
		discordRow.setBorder(BorderFactory.createEmptyBorder(0, 16, 9, 16));
		discordRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
		JButton discordButton = new JButton("Join Discord");
		discordButton.setFocusable(false);
		discordButton.setBackground(new Color(88, 101, 242));
		discordButton.setForeground(Color.WHITE);
		discordButton.setToolTipText("<html><b>Join Discord</b><br>Open Arber Plugins Discord for suggestions,<br>support, bug reports, and plugin updates.</html>");
		discordButton.addActionListener(e -> LinkBrowser.browse(DISCORD_URL));
		discordRow.add(discordButton, BorderLayout.CENTER);
		content.add(discordRow);

		JPanel toggles = new JPanel(new GridLayout(0, 2, 4, 4));
		toggles.setBackground(ColorScheme.DARK_GRAY_COLOR);
		toggles.setMaximumSize(new Dimension(Integer.MAX_VALUE, 128));
		addQuickToggle(toggles, "Potion timers", "<html><b>Potion timers</b><br>Turns prayer and all supported potion timer infoboxes on/off.</html>", plugin::isPotionTimersQuickEnabled, plugin::setPotionTimersQuickEnabled);
		addQuickToggle(toggles, "Screen warning", "<html><b>Screen warning</b><br>Turns the red warning border on/off<br>for enabled warning types.</html>", plugin::isScreenWarningsQuickEnabled, plugin::setScreenWarningsQuickEnabled);
		addQuickToggle(toggles, "Drop alert", "<html><b>Drop alert</b><br>Turns green flash and sound on/off<br>for NPC drops over your threshold.</html>", plugin::isDropAlertQuickEnabled, plugin::setDropAlertQuickEnabled);
		addQuickToggle(toggles, "Cannon", "<html><b>Cannon</b><br>Turns cannon empty and repair screen warnings on/off.</html>", plugin::isCannonWarningsQuickEnabled, plugin::setCannonWarningsQuickEnabled);
		addQuickToggle(toggles, "Superior", "<html><b>Superior</b><br>Turns superior Slayer spawn flashes<br>and short examine tips on/off.</html>", plugin::isSuperiorAlertsQuickEnabled, plugin::setSuperiorAlertsQuickEnabled);
		addQuickToggle(toggles, "Slayer task", "<html><b>Slayer task</b><br>Pauses loot, supply, XP, and time tracking<br>for the current Slayer task without clearing it.</html>", plugin::isSlayerTrackingQuickEnabled, plugin::setSlayerTrackingQuickEnabled);
		addQuickToggle(toggles, "Inv. spaces", "<html><b>Inventory spaces</b><br>Shows free inventory spaces in an infobox.<br>Hover it to see the inventory value.</html>", plugin::isInventorySpacesQuickEnabled, plugin::setInventorySpacesQuickEnabled);
		addQuickToggle(toggles, "Chat tabs", "<html><b>Chat tabs</b><br>Turns all custom chat tab displays, including the clock, on/off.<br>Your tab choices and recorded statistics are kept.<br>Choose each tab's display in the Chat tabs settings.</html>", plugin::isChatTrackersQuickEnabled, plugin::setChatTrackersQuickEnabled);
		content.add(toggles);

		dropThresholdLabel = new JLabel("", SwingConstants.CENTER);
		dropThresholdLabel.setForeground(MUTED_TEXT);
		dropThresholdLabel.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
		content.add(centeredRow(dropThresholdLabel));
	}

	private void addResetControls(JPanel content)
	{
		CollapsibleCard group = new CollapsibleCard("Reset stats", "resetStats", false);
		content.add(group);
		content = group;

		JPanel resetCard = new JPanel(new GridLayout(3, 2, 4, 4));
		resetCard.setBackground(ColorScheme.DARK_GRAY_COLOR);
		resetCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 86));
		addResetCheckbox(resetCard, TrackerResetTarget.LOOT);
		addResetCheckbox(resetCard, TrackerResetTarget.SUPPLY_COST);
		addResetCheckbox(resetCard, TrackerResetTarget.COMBAT_XP);
		addResetCheckbox(resetCard, TrackerResetTarget.SLAYER_XP);
		addResetCheckbox(resetCard, TrackerResetTarget.DEATH_FEES);
		content.add(resetCard);

		JPanel resetButtonRow = new JPanel(new BorderLayout());
		resetButtonRow.setBackground(ColorScheme.DARK_GRAY_COLOR);
		resetButtonRow.setBorder(BorderFactory.createEmptyBorder(7, 40, 2, 40));
		resetButtonRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
		JButton resetButton = new JButton("Reset selected");
		resetButton.setFocusable(false);
		resetButton.setBackground(ColorScheme.BRAND_ORANGE);
		resetButton.setForeground(Color.BLACK);
		resetButton.setToolTipText("<html><b>Reset selected</b><br>Erases the ticked stats for every period (Day to All-time),<br>the current task and the chat tabs.<br>Slayer Log entries are not changed.</html>");
		resetButton.addActionListener(e -> resetSelectedTrackers());
		resetButtonRow.add(resetButton, BorderLayout.CENTER);
		content.add(resetButtonRow);

		resetStatusLabel = new JLabel("Tick what to erase, then reset", SwingConstants.CENTER);
		resetStatusLabel.setForeground(MUTED_TEXT);
		content.add(centeredRow(resetStatusLabel));
	}

	private void addResetCheckbox(JPanel parent, TrackerResetTarget target)
	{
		JCheckBox checkbox = new JCheckBox(target.toString());
		checkbox.setFocusable(false);
		checkbox.setOpaque(true);
		checkbox.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		checkbox.setForeground(ColorScheme.TEXT_COLOR);
		checkbox.setToolTipText("Select " + target + " for the next reset.");
		resetCheckboxes.put(target, checkbox);
		parent.add(checkbox);
	}

	private void resetSelectedTrackers()
	{
		boolean resetLoot = isResetSelected(TrackerResetTarget.LOOT);
		boolean resetSupplyCost = isResetSelected(TrackerResetTarget.SUPPLY_COST);
		boolean resetCombatXp = isResetSelected(TrackerResetTarget.COMBAT_XP);
		boolean resetSlayerXp = isResetSelected(TrackerResetTarget.SLAYER_XP);
		boolean resetDeathFees = isResetSelected(TrackerResetTarget.DEATH_FEES);

		if (!resetLoot && !resetSupplyCost && !resetCombatXp && !resetSlayerXp && !resetDeathFees)
		{
			resetStatusLabel.setText("Tick at least one box");
			return;
		}

		String selectedTrackers = resetCheckboxes.entrySet().stream()
			.filter(entry -> entry.getValue().isSelected())
			.map(entry -> entry.getKey().toString())
			.collect(java.util.stream.Collectors.joining(", "));
		String lootLogNote = resetLoot || resetSupplyCost ? "\nLoot and Supply cost also clear the Combat Loot Log." : "";
		int result = JOptionPane.showConfirmDialog(
			this,
			"Erase " + selectedTrackers + " for ALL periods (Day, Week, Month, Year, All-time),\n"
				+ "the current Slayer task and the chat tabs? This cannot be undone.\n"
				+ "Slayer Log entries are not changed." + lootLogNote,
			"Reset Stats",
			JOptionPane.YES_NO_OPTION,
			JOptionPane.WARNING_MESSAGE);
		if (result != JOptionPane.YES_OPTION)
		{
			resetStatusLabel.setText("Reset cancelled");
			return;
		}

		plugin.resetTrackers(resetLoot, resetSupplyCost, resetCombatXp, resetSlayerXp, resetDeathFees);
		for (JCheckBox checkbox : resetCheckboxes.values())
		{
			checkbox.setSelected(false);
		}

		resetStatusLabel.setText("Reset done: " + selectedTrackers);
		refresh();
	}

	private boolean isResetSelected(TrackerResetTarget target)
	{
		JCheckBox checkbox = resetCheckboxes.get(target);
		return checkbox != null && checkbox.isSelected();
	}

	private void addQuickToggle(JPanel parent, String label, String tooltip, BooleanSupplier isEnabled, Consumer<Boolean> setEnabled)
	{
		JButton button = new JButton();
		button.setFocusable(false);
		button.setToolTipText(tooltip);
		QuickToggle toggle = new QuickToggle(label, isEnabled, setEnabled, button);
		button.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseEntered(MouseEvent event)
			{
				button.setBackground(toggle.isEnabled.getAsBoolean() ? TOGGLE_HOVER_BACKGROUND : TOGGLE_OFF_HOVER_BACKGROUND);
			}

			@Override
			public void mouseExited(MouseEvent event)
			{
				refreshQuickControls();
			}
		});
		button.addActionListener(e ->
		{
			toggle.setEnabled.accept(!toggle.isEnabled.getAsBoolean());
			refresh();
		});
		quickToggles.add(toggle);
		parent.add(button);
	}

	private void refreshQuickControls()
	{
		for (QuickToggle toggle : quickToggles)
		{
			boolean enabled = toggle.isEnabled.getAsBoolean();
			toggle.button.setText("<html><center>" + toggle.label + "<br>" + (enabled ? "On" : "Off") + "</center></html>");
			toggle.button.setForeground(enabled ? ON_COLOR : OFF_COLOR);
			toggle.button.setBackground(enabled ? TOGGLE_ON_BACKGROUND : ColorScheme.DARKER_GRAY_COLOR);
		}

		if (dropThresholdLabel != null)
		{
			dropThresholdLabel.setText("Drop alert from " + plugin.getDropAlertThresholdText());
		}
	}

	private static JPanel verticalContentPanel()
	{
		JPanel panel = new JPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		panel.setBackground(ColorScheme.DARK_GRAY_COLOR);
		return panel;
	}

	private JButton actionButton(String text, Color background, Color foreground)
	{
		JButton button = new JButton(text);
		button.setFocusable(false);
		button.setBackground(background);
		button.setForeground(foreground);
		return button;
	}

	// For labels too long for the narrow row at the side panel's fixed width.
	private JPanel wideButtonRow(JButton button)
	{
		JPanel row = buttonRow(button);
		row.setBorder(BorderFactory.createEmptyBorder(4, 4, 2, 4));
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
		return row;
	}

	private JPanel buttonRow(JButton button)
	{
		JPanel row = new JPanel(new BorderLayout());
		row.setBackground(ColorScheme.DARK_GRAY_COLOR);
		row.setBorder(BorderFactory.createEmptyBorder(7, 28, 2, 28));
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 39));
		row.add(button, BorderLayout.CENTER);
		return row;
	}

	private JPanel statsCard(String title, String collapseKey)
	{
		return new CollapsibleCard(title, collapseKey, true);
	}

	// A card that folds down to its title when the title is clicked, and stays that way
	// between sessions. Rows are added to the card as before: they land in the body,
	// which is the part that is hidden.
	private final class CollapsibleCard extends JPanel
	{
		private final JPanel body = new JPanel();
		private final JLabel toggle = new JLabel("", SwingConstants.RIGHT);
		private final String collapseKey;
		private final boolean ready;

		private CollapsibleCard(String title, String collapseKey, boolean framed)
		{
			this.collapseKey = collapseKey;
			Color background = framed ? CARD_BACKGROUND : ColorScheme.DARK_GRAY_COLOR;
			setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
			setBackground(background);
			if (framed)
			{
				setBorder(BorderFactory.createCompoundBorder(
					BorderFactory.createLineBorder(ColorScheme.DARKER_GRAY_COLOR),
					BorderFactory.createEmptyBorder(6, 7, 7, 7)));
			}
			setAlignmentX(CENTER_ALIGNMENT);
			setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

			JLabel titleLabel = new JLabel(title, SwingConstants.CENTER);
			titleLabel.setForeground(ColorScheme.BRAND_ORANGE);
			titleLabel.setFont(FontManager.getRunescapeBoldFont());
			toggle.setForeground(MUTED_TEXT);
			toggle.setFont(FontManager.getRunescapeSmallFont());
			toggle.setPreferredSize(new Dimension(COLLAPSE_TOGGLE_WIDTH, 14));

			JPanel header = new JPanel(new BorderLayout());
			header.setBackground(background);
			header.setBorder(BorderFactory.createEmptyBorder(7, 0, 3, 0));
			header.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
			header.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			header.setToolTipText("Click to hide or show this section");
			// An empty strip of the same width keeps the title centred.
			header.add(Box.createHorizontalStrut(COLLAPSE_TOGGLE_WIDTH), BorderLayout.WEST);
			header.add(titleLabel, BorderLayout.CENTER);
			header.add(toggle, BorderLayout.EAST);
			header.addMouseListener(new MouseAdapter()
			{
				@Override
				public void mousePressed(MouseEvent event)
				{
					setCollapsed(body.isVisible());
				}
			});

			body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
			body.setBackground(background);
			body.setAlignmentX(CENTER_ALIGNMENT);
			header.setAlignmentX(CENTER_ALIGNMENT);
			add(header);
			add(body);
			ready = true;
			showCollapsed(plugin.isPanelCardCollapsed(collapseKey));
		}

		@Override
		protected void addImpl(Component component, Object constraints, int index)
		{
			if (ready)
			{
				body.add(component, constraints, index);
			}
			else
			{
				super.addImpl(component, constraints, index);
			}
		}

		@Override
		public void removeAll()
		{
			if (ready)
			{
				body.removeAll();
			}
			else
			{
				super.removeAll();
			}
		}

		private void setCollapsed(boolean collapsed)
		{
			showCollapsed(collapsed);
			plugin.setPanelCardCollapsed(collapseKey, collapsed);
			revalidate();
			repaint();
		}

		private void showCollapsed(boolean collapsed)
		{
			body.setVisible(!collapsed);
			toggle.setText(collapsed ? "show" : "hide");
		}
	}

	private JPanel statsCard(String title)
	{
		JPanel card = new JPanel();
		card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
		card.setBackground(CARD_BACKGROUND);
		card.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.DARKER_GRAY_COLOR),
			BorderFactory.createEmptyBorder(6, 7, 7, 7)
		));
		card.setAlignmentX(CENTER_ALIGNMENT);
		card.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
		card.add(section(title, CARD_BACKGROUND));
		return card;
	}

	private JPanel section(String text)
	{
		return section(text, ColorScheme.DARK_GRAY_COLOR);
	}

	private JPanel section(String text, Color background)
	{
		JLabel label = new JLabel(text);
		label.setHorizontalAlignment(SwingConstants.CENTER);
		label.setForeground(ColorScheme.BRAND_ORANGE);
		label.setFont(FontManager.getRunescapeBoldFont());
		label.setBorder(BorderFactory.createEmptyBorder(7, 0, 3, 0));
		return centeredRow(label, background);
	}

	private JPanel centeredRow(JLabel label)
	{
		return centeredRow(label, ColorScheme.DARK_GRAY_COLOR);
	}

	private JPanel centeredRow(JLabel label, Color background)
	{
		JPanel row = new JPanel(new BorderLayout());
		row.setBackground(background);
		row.setAlignmentX(CENTER_ALIGNMENT);
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, label.getPreferredSize().height + 8));
		row.add(label, BorderLayout.CENTER);
		return row;
	}

	private void addHeroMetric(JPanel parent, String key, String labelText, Color valueColor)
	{
		JPanel hero = new JPanel();
		hero.setLayout(new BoxLayout(hero, BoxLayout.Y_AXIS));
		hero.setBackground(new Color(28, 28, 28));
		hero.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.DARKER_GRAY_COLOR),
			BorderFactory.createEmptyBorder(6, 4, 6, 4)
		));
		hero.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));

		JLabel label = new JLabel(labelText, SwingConstants.CENTER);
		label.setForeground(MUTED_TEXT);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setAlignmentX(CENTER_ALIGNMENT);
		stretchLabelHorizontally(label);

		JLabel value = new JLabel("0", SwingConstants.CENTER);
		value.setForeground(valueColor);
		value.setFont(FontManager.getRunescapeBoldFont());
		value.setAlignmentX(CENTER_ALIGNMENT);
		stretchLabelHorizontally(value);
		valueLabels.put(key, value);

		hero.add(label);
		hero.add(value);
		parent.add(hero);
		parent.add(Box.createVerticalStrut(5));
	}

	private JPanel tileGrid()
	{
		JPanel grid = new JPanel(new GridLayout(0, 2, 4, 4));
		grid.setBackground(CARD_BACKGROUND);
		grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
		return grid;
	}

	private void addTopSkillTile(JPanel parent)
	{
		JPanel tile = addStatTile(parent, "periodTopSkill", "Top skill", XP_COLOR);
		topSkillNameLabel = new JLabel("None", SwingConstants.CENTER);
		topSkillNameLabel.setForeground(MUTED_TEXT);
		topSkillNameLabel.setFont(FontManager.getRunescapeFont().deriveFont(13f));
		topSkillNameLabel.setAlignmentX(CENTER_ALIGNMENT);
		stretchLabelHorizontally(topSkillNameLabel);
		tile.add(topSkillNameLabel, 1);
	}

	private JPanel addStatTile(JPanel parent, String key, String labelText, Color valueColor)
	{
		JPanel tile = new JPanel();
		tile.setLayout(new BoxLayout(tile, BoxLayout.Y_AXIS));
		tile.setBackground(new Color(27, 27, 27));
		tile.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.DARKER_GRAY_COLOR),
			BorderFactory.createEmptyBorder(4, 3, 4, 3)
		));

		JLabel value = new JLabel("0", SwingConstants.CENTER);
		value.setForeground(valueColor);
		value.setFont("periodTopSkill".equals(key)
			? FontManager.getRunescapeBoldFont().deriveFont(15f)
			: FontManager.getDefaultBoldFont());
		value.setAlignmentX(CENTER_ALIGNMENT);
		stretchLabelHorizontally(value);
		valueLabels.put(key, value);

		JLabel label = new JLabel(labelText, SwingConstants.CENTER);
		label.setForeground(MUTED_TEXT);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setAlignmentX(CENTER_ALIGNMENT);
		stretchLabelHorizontally(label);

		tile.add(value);
		tile.add(label);
		parent.add(tile);
		return tile;
	}

	private void addStaticTile(JPanel parent, String valueText, String labelText, Color valueColor)
	{
		JPanel tile = new JPanel();
		tile.setLayout(new BoxLayout(tile, BoxLayout.Y_AXIS));
		tile.setBackground(new Color(27, 27, 27));
		tile.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.DARKER_GRAY_COLOR),
			BorderFactory.createEmptyBorder(4, 3, 4, 3)
		));

		JLabel value = new JLabel(valueText, SwingConstants.CENTER);
		value.setForeground(valueColor);
		value.setFont(FontManager.getDefaultBoldFont());
		value.setAlignmentX(CENTER_ALIGNMENT);
		stretchLabelHorizontally(value);

		JLabel label = new JLabel(labelText, SwingConstants.CENTER);
		label.setForeground(MUTED_TEXT);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setAlignmentX(CENTER_ALIGNMENT);
		stretchLabelHorizontally(label);

		tile.add(value);
		tile.add(label);
		parent.add(tile);
	}

	private JPanel addInfoStrip(JPanel parent, String key, String labelText, Color valueColor)
	{
		JPanel strip = new JPanel();
		strip.setLayout(new BoxLayout(strip, BoxLayout.Y_AXIS));
		strip.setBackground(parent.getBackground());
		strip.setBorder(BorderFactory.createEmptyBorder(5, 0, 0, 0));
		strip.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

		JLabel label = new JLabel(labelText, SwingConstants.CENTER);
		label.setForeground(MUTED_TEXT);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setAlignmentX(CENTER_ALIGNMENT);
		stretchLabelHorizontally(label);

		JLabel value = new JLabel("0", SwingConstants.CENTER);
		value.setForeground(valueColor);
		value.setFont(FontManager.getRunescapeSmallFont());
		value.setAlignmentX(CENTER_ALIGNMENT);
		stretchLabelHorizontally(value);
		valueLabels.put(key, value);

		strip.add(label);
		strip.add(value);
		parent.add(strip);
		return strip;
	}

	// A supply has a cost and a count. Side by side they are wider than the panel, so the
	// count goes on a small line under the cost.
	private void addSupplyRow(JPanel parent, String key, String labelText)
	{
		JPanel row = new JPanel(new BorderLayout(8, 0));
		row.setBackground(parent.getBackground());
		row.setBorder(BorderFactory.createEmptyBorder(2, 0, 3, 0));
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

		JLabel label = new JLabel(labelText, SwingConstants.LEFT);
		label.setForeground(ColorScheme.TEXT_COLOR);

		JPanel values = new JPanel();
		values.setLayout(new BoxLayout(values, BoxLayout.Y_AXIS));
		values.setBackground(parent.getBackground());
		JLabel cost = new JLabel("0", SwingConstants.RIGHT);
		cost.setForeground(COST_COLOR);
		cost.setFont(FontManager.getDefaultBoldFont());
		cost.setAlignmentX(RIGHT_ALIGNMENT);
		JLabel used = new JLabel("0", SwingConstants.RIGHT);
		used.setForeground(MUTED_TEXT);
		used.setFont(FontManager.getRunescapeSmallFont());
		used.setAlignmentX(RIGHT_ALIGNMENT);
		values.add(cost);
		values.add(used);
		valueLabels.put(key, cost);
		valueLabels.put(key + SUPPLY_USED_SUFFIX, used);

		row.add(label, BorderLayout.CENTER);
		row.add(values, BorderLayout.EAST);
		parent.add(row);
	}

	private JPanel addRow(JPanel parent, String key, String labelText, Color valueColor)
	{
		JPanel row = new JPanel(new BorderLayout(8, 0));
		row.setBackground(parent.getBackground());
		row.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));

		JLabel label = new JLabel(labelText, SwingConstants.LEFT);
		label.setForeground(ColorScheme.TEXT_COLOR);
		JLabel value = new JLabel("0", SwingConstants.RIGHT);
		value.setForeground(valueColor);
		value.setFont(FontManager.getDefaultBoldFont());
		valueLabels.put(key, value);

		// In the centre the label takes what is left and is cut short; at the edge it would
		// keep its full width and run into the value.
		row.add(label, BorderLayout.CENTER);
		row.add(value, BorderLayout.EAST);
		parent.add(row);
		return row;
	}

	private void addStaticRow(JPanel parent, String labelText, String valueText, Color valueColor)
	{
		JPanel row = new JPanel(new BorderLayout(8, 0));
		row.setBackground(parent.getBackground());
		row.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));

		JLabel label = new JLabel(labelText, SwingConstants.LEFT);
		label.setForeground(ColorScheme.TEXT_COLOR);
		JLabel value = new JLabel(valueText, SwingConstants.RIGHT);
		value.setForeground(valueColor);
		value.setFont(FontManager.getDefaultBoldFont());

		// In the centre the label takes what is left and is cut short; at the edge it would
		// keep its full width and run into the value.
		row.add(label, BorderLayout.CENTER);
		row.add(value, BorderLayout.EAST);
		parent.add(row);
	}

	// A small text link that copies a one-line summary, ready to paste into Discord.
	private JPanel addCopyLink(JPanel parent, Supplier<String> summary)
	{
		JLabel link = new JLabel(COPY_LINK_TEXT, SwingConstants.CENTER);
		link.setForeground(MUTED_TEXT);
		link.setFont(FontManager.getRunescapeSmallFont());
		link.setBorder(BorderFactory.createEmptyBorder(4, 0, 1, 0));
		link.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		link.setToolTipText("Copy these numbers as one line of text, for Discord or a clan chat.");
		link.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent event)
			{
				String result;
				try
				{
					Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(summary.get()), null);
					result = "Copied";
				}
				catch (RuntimeException e)
				{
					// The clipboard can be busy or missing; the panel must not break over it.
					result = "Could not copy";
				}
				link.setText(result);
				Timer restore = new Timer(1500, done -> link.setText(COPY_LINK_TEXT));
				restore.setRepeats(false);
				restore.start();
			}
		});
		JPanel row = centeredRow(link, parent.getBackground());
		parent.add(row);
		return row;
	}

	String taskSummaryText(PvmTaskSnapshot task)
	{
		return "**" + task.getName() + "** Slayer task: "
			+ formatTaskProgressCompact(task) + " kills in " + formatDurationCompact(task.getElapsedMillis())
			+ " | Loot " + formatGp(task.getLootValue())
			+ " | Supplies " + formatGp(task.getSupplyCostValue())
			+ " | Profit " + formatSignedGp(task.getNetProfit())
			+ " (" + formatRate(task.getNetProfit(), task.getElapsedMillis(), true) + " per hour)"
			+ " | XP " + formatCompactCount(task.getCombatXp() + task.getSlayerXp())
			+ SUMMARY_SIGNATURE;
	}

	private static String summaryUnit(String sourceName)
	{
		if (PvmRaidLoot.isRaid(sourceName))
		{
			return "raid";
		}
		return PvmRaidLoot.isChest(sourceName) ? "chest" : "kill";
	}

	String sourceSummaryText(PvmLootSourceStat source)
	{
		boolean raid = PvmRaidLoot.isRaid(source.getName());
		long counted = panelSnapshot.getCountedLootValue(source);
		long profit = counted - source.getSupplyCostValue();
		StringBuilder text = new StringBuilder("**" + source.getName() + "**");
		if (source.getKills() > 0L)
		{
			String unit = " " + summaryUnit(source.getName());
			text.append(" x ").append(formatCount(source.getKills())).append(unit).append(source.getKills() == 1L ? "" : "s");
		}
		text.append(": Loot ").append(formatGp(counted))
			.append(" | Supplies ").append(formatGp(source.getSupplyCostValue()))
			.append(" | Profit ").append(formatSignedGp(profit));
		if (source.getKills() > 0L)
		{
			text.append(" (").append(formatSignedGp(profit / source.getKills())).append(" per ").append(summaryUnit(source.getName())).append(")");
		}
		long uniques = raid ? PvmRaidLoot.countUniqueRewards(source.getDrops()) : 0L;
		if (uniques > 0L)
		{
			text.append(" | Unique rewards ").append(formatCount(uniques));
		}
		return text.append(SUMMARY_SIGNATURE).toString();
	}

	String periodSummaryText()
	{
		PvmToolsStats stats = panelSnapshot.getStats();
		StringBuilder text = new StringBuilder("**" + panelSnapshot.getPeriod().getDisplayName() + "**")
			.append(": Loot ").append(formatGp(stats.getLootValue()))
			.append(" | Supplies ").append(formatGp(stats.getSupplyCostValue()));
		if (stats.getDeathFeesValue() > 0L)
		{
			text.append(" | Death fees ").append(formatGp(stats.getDeathFeesValue()));
		}
		return text.append(" | Net profit ").append(formatSignedGp(stats.getNetProfit()))
			.append(" | XP ").append(formatXp(stats.getCombatXp() + stats.getSlayerXp()))
			.append(SUMMARY_SIGNATURE).toString();
	}

	// A sentence too long for one line of the side panel.
	private void addWrappedLine(JPanel parent, String text, Color color)
	{
		JLabel label = new JLabel("<html><center>" + text + "</center></html>", SwingConstants.CENTER);
		label.setForeground(color);
		label.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
		label.setAlignmentX(CENTER_ALIGNMENT);
		parent.add(label);
	}

	private void addPlainLine(JPanel parent, String text, Color color)
	{
		JLabel label = new JLabel(text);
		label.setForeground(color);
		label.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
		parent.add(centeredRow(label, parent.getBackground()));
	}

	private void setValue(String key, String value)
	{
		JLabel label = valueLabels.get(key);
		if (label != null)
		{
			label.setText(value);
			label.setToolTipText(value);
			label.revalidate();
		}
	}

	private void stretchLabelHorizontally(JLabel label)
	{
		label.setMaximumSize(new Dimension(Integer.MAX_VALUE, label.getPreferredSize().height));
	}

	private void setValueColor(String key, Color color)
	{
		JLabel label = valueLabels.get(key);
		if (label != null)
		{
			label.setForeground(color);
		}
	}

	private String formatTaskProgressCompact(PvmTaskSnapshot task)
	{
		if (task.getInitialAmount() > 0)
		{
			return task.getKilled() + "/" + task.getInitialAmount();
		}

		return task.getAmount() + " left";
	}

	private String formatTaskEfficiency(PvmTaskSnapshot task)
	{
		int kills = task.getKilled();
		if (kills <= 0)
		{
			return "No kills yet";
		}

		long profitPerKill = task.getNetProfit() / kills;
		long breakEven = task.getSupplyCostValue() - task.getLootValue();
		String breakEvenText = breakEven > 0 ? formatCompactCount(breakEven) + " to break even" : "profitable";
		return formatSignedGpShort(profitPerKill) + "/kill | " + breakEvenText;
	}

	// The bold badge has room for about two records in the long form.
	private String formatRecordBadge(String prefix, EnumSet<PvmTaskPersonalBest.Metric> metrics)
	{
		String names = formatRecordMetrics(metrics);
		return firstThatFits(
			getFontMetrics(FontManager.getRunescapeBoldFont()),
			CARD_TEXT_WIDTH - 8,
			prefix + "  |  " + names,
			prefix + ": " + names.replace(" / ", ", "),
			prefix + ": " + names.replace(" / ", "/"),
			prefix + " x" + metrics.size());
	}

	private String formatRecordMetrics(EnumSet<PvmTaskPersonalBest.Metric> metrics)
	{
		StringBuilder text = new StringBuilder();
		for (PvmTaskPersonalBest.Metric metric : metrics)
		{
			if (text.length() > 0)
			{
				text.append(" / ");
			}
			text.append(metric.name());
		}
		return text.toString();
	}

	private String taskRecordKey(String taskName)
	{
		return taskName == null ? "" : taskName.trim().toLowerCase(Locale.ENGLISH);
	}

	private String shorten(String text, int maxLength)
	{
		if (text == null || text.length() <= maxLength)
		{
			return text == null ? "" : text;
		}

		return text.substring(0, Math.max(0, maxLength - 1)) + ".";
	}

	private void refreshTopPeriodSkill(PvmToolsStats stats)
	{
		Skill topSkill = null;
		long topXp = 0L;
		for (Skill skill : PvmToolsPlugin.COMBAT_TRACKER_SKILLS)
		{
			long xp = stats.getCombatXp(skill);
			if (xp > topXp)
			{
				topXp = xp;
				topSkill = skill;
			}
		}

		if (stats.getSlayerXp() > topXp)
		{
			topXp = stats.getSlayerXp();
			topSkill = Skill.SLAYER;
		}

		if (topSkill == null || topXp <= 0L)
		{
			setValue("periodTopSkill", "-");
			topSkillNameLabel.setText("None");
			topSkillNameLabel.setToolTipText("No XP recorded in the selected period");
			return;
		}

		String skillName = formatSkillName(topSkill);
		String tooltip = skillName + ": " + String.format(Locale.ENGLISH, "%,d", topXp) + " xp";
		setValue("periodTopSkill", formatCompactCount(topXp) + " xp");
		valueLabels.get("periodTopSkill").setToolTipText(tooltip);
		topSkillNameLabel.setText(skillName);
		topSkillNameLabel.setToolTipText(tooltip);
	}

	private String formatSkillName(Skill skill)
	{
		String name = skill.getName();
		if (name == null || name.isBlank())
		{
			name = skill.name().toLowerCase(Locale.ENGLISH);
			return Character.toUpperCase(name.charAt(0)) + name.substring(1);
		}

		return name;
	}

	private String formatDuration(long millis)
	{
		long seconds = Math.max(0L, Duration.ofMillis(millis).getSeconds());
		long hours = seconds / 3600L;
		long minutes = seconds % 3600L / 60L;
		if (hours > 0)
		{
			return hours + "h " + minutes + "m";
		}

		if (minutes > 0)
		{
			return minutes + "m";
		}

		return seconds + "s";
	}

	private String formatDurationCompact(long millis)
	{
		long seconds = Math.max(0L, Duration.ofMillis(millis).getSeconds());
		long hours = seconds / 3600L;
		long minutes = seconds % 3600L / 60L;
		if (hours > 0L)
		{
			return hours + "h" + minutes + "m";
		}
		if (minutes > 0L)
		{
			return minutes + "m";
		}
		return seconds + "s";
	}

	private String formatGp(long value)
	{
		return QuantityFormatter.quantityToStackSize(value) + " gp";
	}

	private String formatGpShort(long value)
	{
		return QuantityFormatter.quantityToStackSize(value);
	}

	private String formatSignedGp(long value)
	{
		String prefix = value > 0 ? "+" : value < 0 ? "-" : "";
		return prefix + QuantityFormatter.quantityToStackSize(Math.abs(value)) + " gp";
	}

	// A rate over less than a minute swings too wildly to mean anything.
	static long perHour(long amount, long elapsedMillis)
	{
		if (elapsedMillis < 60_000L)
		{
			return 0L;
		}
		return Math.round(amount * (3_600_000d / elapsedMillis));
	}

	private String formatRate(long amount, long elapsedMillis, boolean signed)
	{
		if (elapsedMillis < 60_000L)
		{
			return "-";
		}
		long rate = perHour(amount, elapsedMillis);
		return signed ? formatSignedGpShort(rate) : formatCompactCount(rate);
	}

	private String formatSignedGpShort(long value)
	{
		String prefix = value > 0 ? "+" : value < 0 ? "-" : "";
		return prefix + QuantityFormatter.quantityToStackSize(Math.abs(value));
	}

	// Zulrah scales are left out when none were used, and shortened when the line is full.
	private String formatAmmoMix(PvmToolsStats stats)
	{
		String runesAndAmmo = "Runes " + formatCount(stats.getRuneCount()) + " | Ammo " + formatCount(stats.getAmmoCount());
		if (stats.getZulrahScaleCount() <= 0L)
		{
			return runesAndAmmo;
		}

		String scales = formatCount(stats.getZulrahScaleCount());
		JLabel label = valueLabels.get("periodAmmoMix");
		if (label == null)
		{
			return runesAndAmmo + " | Scales " + scales;
		}
		return firstThatFits(
			label.getFontMetrics(label.getFont()),
			CARD_TEXT_WIDTH,
			runesAndAmmo + " | Scales " + scales,
			runesAndAmmo + " | Sc. " + scales,
			"R " + formatCount(stats.getRuneCount()) + " | A " + formatCount(stats.getAmmoCount()) + " | Sc. " + scales);
	}

	private void setSupplyDetail(String key, long value, long count, String unit)
	{
		setValue(key, formatGpShort(value) + " gp");
		setValue(key + SUPPLY_USED_SUFFIX, formatCompactCount(count) + " " + unit);
	}

	// The first text that fits the width is used; the last is the fallback.
	static String firstThatFits(FontMetrics metrics, int width, String... candidates)
	{
		for (String candidate : candidates)
		{
			if (metrics.stringWidth(candidate) <= width)
			{
				return candidate;
			}
		}
		return candidates[candidates.length - 1];
	}

	// Keeps as much of the item name as the line has room for, instead of a fixed length.
	private String fitItemLine(String key, String itemName, String rest)
	{
		JLabel label = valueLabels.get(key);
		if (label == null)
		{
			return shorten(itemName, MIN_ITEM_NAME_LENGTH) + rest;
		}

		FontMetrics metrics = label.getFontMetrics(label.getFont());
		for (int length = itemName.length(); length > MIN_ITEM_NAME_LENGTH; length--)
		{
			String text = shorten(itemName, length) + rest;
			if (metrics.stringWidth(text) <= CARD_TEXT_WIDTH)
			{
				return text;
			}
		}
		return shorten(itemName, MIN_ITEM_NAME_LENGTH) + rest;
	}

	private String formatDropHighlight(String key, PvmDropStat drop)
	{
		if (drop == null)
		{
			return "-";
		}
		if (drop.getItemId() == ItemID.COINS_995)
		{
			return formatCoinDrop(drop);
		}

		return fitItemLine(
			key,
			plugin.getItemDisplayName(drop.getItemId()),
			" | " + formatCount(drop.getQuantity()) + "x | " + formatGpShort(drop.getValue()) + " gp");
	}

	private String formatMostPicked(String key, PvmDropStat drop)
	{
		if (drop == null)
		{
			return "-";
		}
		if (drop.getItemId() == ItemID.COINS_995)
		{
			return formatCoinDrop(drop);
		}

		String pickupLabel = drop.getPickupCount() == 1L ? "drop" : "drops";
		return fitItemLine(
			key,
			plugin.getItemDisplayName(drop.getItemId()),
			" | " + formatCount(drop.getPickupCount()) + " " + pickupLabel + " | " + formatGpShort(drop.getValue()) + " gp");
	}

	private String formatCoinDrop(PvmDropStat drop)
	{
		String pickupLabel = drop.getPickupCount() == 1L ? "drop" : "drops";
		return "Coins | " + formatCount(drop.getPickupCount()) + " " + pickupLabel + " | " + formatGpShort(drop.getValue()) + " gp";
	}

	private String formatXp(long xp)
	{
		return QuantityFormatter.quantityToStackSize(xp) + " xp";
	}

	private String formatCount(long count)
	{
		return QuantityFormatter.quantityToStackSize(count);
	}

	private String formatCompactCount(long count)
	{
		long absolute = Math.abs(count);
		if (absolute >= 1_000_000_000L)
		{
			return formatCompactDecimal(count / 1_000_000_000d) + "B";
		}
		if (absolute >= 1_000_000L)
		{
			return formatCompactDecimal(count / 1_000_000d) + "M";
		}
		if (absolute >= 1_000L)
		{
			return formatCompactDecimal(count / 1_000d) + "K";
		}
		return Long.toString(count);
	}

	private String formatCompactDecimal(double value)
	{
		String formatted = String.format(Locale.ENGLISH, "%.1f", value);
		return formatted.endsWith(".0") ? formatted.substring(0, formatted.length() - 2) : formatted;
	}

	private static final class QuickToggle
	{
		private final String label;
		private final BooleanSupplier isEnabled;
		private final Consumer<Boolean> setEnabled;
		private final JButton button;

		private QuickToggle(String label, BooleanSupplier isEnabled, Consumer<Boolean> setEnabled, JButton button)
		{
			this.label = label;
			this.isEnabled = isEnabled;
			this.setEnabled = setEnabled;
			this.button = button;
		}
	}
}
