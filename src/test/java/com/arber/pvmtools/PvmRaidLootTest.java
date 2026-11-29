package com.arber.pvmtools;

import java.util.List;
import net.runelite.api.InventoryID;
import net.runelite.api.gameval.InterfaceID;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PvmRaidLootTest
{
	@Test
	public void rewardInterfacesMapToTheirRaidAndChest()
	{
		assertEquals("Chambers of Xeric", PvmRaidLoot.raidForRewardInterface(InterfaceID.RAIDS_REWARDS, 12889));
		assertEquals("Theatre of Blood", PvmRaidLoot.raidForRewardInterface(InterfaceID.TOB_CHESTS, 12867));
		assertEquals("Tombs of Amascut", PvmRaidLoot.raidForRewardInterface(InterfaceID.TOA_CHESTS, 14672));
		assertEquals(InventoryID.CHAMBERS_OF_XERIC_CHEST, PvmRaidLoot.rewardChest("Chambers of Xeric"));
		assertEquals(InventoryID.THEATRE_OF_BLOOD_CHEST, PvmRaidLoot.rewardChest("Theatre of Blood"));
		assertEquals(InventoryID.TOA_REWARD_CHEST, PvmRaidLoot.rewardChest("Tombs of Amascut"));
	}

	@Test
	public void otherInterfacesAreNotRaidRewards()
	{
		assertNull(PvmRaidLoot.raidForRewardInterface(InterfaceID.BANKMAIN, 12867));
		// The Theatre chest interface counts only in the treasure room and at Ver Sinhaza.
		assertNull(PvmRaidLoot.raidForRewardInterface(InterfaceID.TOB_CHESTS, 12850));
		assertEquals("Theatre of Blood", PvmRaidLoot.raidForRewardInterface(InterfaceID.TOB_CHESTS, 14642));
		assertNull(PvmRaidLoot.rewardChest("Zulrah"));
		assertFalse(PvmRaidLoot.isRaid("Zulrah"));
		assertFalse(PvmRaidLoot.isRaid(null));
	}

	@Test
	public void suppliesBelongToTheRaidOnlyWhileInsideIt()
	{
		assertNull(PvmRaidLoot.raidInProgress(0, 0, 0, 12850));
		assertNull(PvmRaidLoot.raidInProgress(0, 1, 1, 13454));
		assertEquals("Chambers of Xeric", PvmRaidLoot.raidInProgress(1, 0, 0, 12889));
		assertEquals("Theatre of Blood", PvmRaidLoot.raidInProgress(0, 2, 0, 12613));
		assertEquals("Theatre of Blood", PvmRaidLoot.raidInProgress(0, 3, 0, 12613));
		assertEquals("Tombs of Amascut", PvmRaidLoot.raidInProgress(0, 0, 2, 13454));
		// The Tombs are recognised by their rooms even if the status varbit reads otherwise.
		assertEquals("Tombs of Amascut", PvmRaidLoot.raidInProgress(0, 0, 0, 15700));
		assertEquals("Tombs of Amascut", PvmRaidLoot.raidInProgress(0, 0, 1, 14160));
	}

	@Test
	public void raidSuppliesWaitForTheChestAndThenShowOnTheRaid()
	{
		PvmToolsStats stats = new PvmToolsStats("all");
		stats.addCombatSupplyCost("Theatre of Blood", 0, 250_000L);
		assertTrue(stats.getCombatLootSources().isEmpty());

		stats.addCombatLoot("Theatre of Blood", 0, List.of(new PvmDropStat(4151, 1, 1_400_000L, 1L)), 1_000L);

		PvmLootSourceStat raid = stats.getCombatLootSources().get(0);
		assertEquals(1L, raid.getKills());
		assertEquals(250_000L, raid.getSupplyCostValue());
		assertEquals(1_400_000L, raid.getTotalValue());
	}

	@Test
	public void raidWithSuppliesButNoChestIsStillShown()
	{
		PvmToolsStats stats = new PvmToolsStats("all");
		stats.addCombatSupplyCost("Tombs of Amascut", 0, 180_000L);
		stats.addCombatSupplyCost("Greater demon", 92, 5_000L);

		List<PvmLootSourceStat> waiting = stats.getSourcesAwaitingLoot(true);
		assertEquals(1, waiting.size());
		assertEquals("Tombs of Amascut", waiting.get(0).getName());
		assertEquals(180_000L, waiting.get(0).getSupplyCostValue());
		assertEquals(0L, waiting.get(0).getKills());

		// The cost survives a save and moves onto the raid with its first chest.
		PvmToolsStats reloaded = PvmToolsStats.deserialize(stats.serialize(), "all");
		assertEquals(1, reloaded.getSourcesAwaitingLoot(true).size());
		reloaded.addCombatLoot("Tombs of Amascut", 0, List.of(new PvmDropStat(4151, 1, 1_400_000L, 1L)), 1_000L);
		assertTrue(reloaded.getSourcesAwaitingLoot(true).isEmpty());
		assertEquals(180_000L, reloaded.getCombatLootSources().get(0).getSupplyCostValue());
	}

	@Test
	public void sameChestOpenedAgainAfterLoggingBackInCountsOnce()
	{
		long opened = 1_000_000L;
		assertTrue(PvmRaidLoot.isSameChest("Theatre of Blood", "Theatre of Blood", opened + 60_000L, opened));
		assertFalse(PvmRaidLoot.isSameChest("Theatre of Blood", "Theatre of Blood", opened + 15 * 60_000L, opened));
		assertFalse(PvmRaidLoot.isSameChest("Tombs of Amascut", "Theatre of Blood", opened + 60_000L, opened));
		assertFalse(PvmRaidLoot.isSameChest("Theatre of Blood", "", opened, 0L));
	}


	@Test
	public void uniqueRewardsAreCountedOncePerChestTheyCameFrom()
	{
		assertTrue(PvmRaidLoot.isUniqueReward(20997));
		assertTrue(PvmRaidLoot.isUniqueReward(22486));
		assertTrue(PvmRaidLoot.isUniqueReward(27277));
		assertFalse(PvmRaidLoot.isUniqueReward(4151));

		List<PvmDropStat> drops = List.of(
			new PvmDropStat(20997, 1, 1_600_000_000L, 1L),
			new PvmDropStat(21034, 3, 90_000_000L, 3L),
			new PvmDropStat(565, 9_000, 3_000_000L, 40L));
		assertEquals(4L, PvmRaidLoot.countUniqueRewards(drops));
	}
	@Test
	public void lootLogTabsSplitRaidsFromMonsters()
	{
		List<PvmLootSourceStat> sources = List.of(
			new PvmLootSourceStat("Zulrah", 725, 3, 1L, 0L, List.of()),
			new PvmLootSourceStat("Theatre of Blood", 0, 1, 2L, 0L, List.of()),
			new PvmLootSourceStat("Cerberus", 318, 5, 3L, 0L, List.of()));

		List<PvmLootSourceStat> raids = PvmToolsStatsPanel.lootSourcesForTab(sources, true);
		List<PvmLootSourceStat> monsters = PvmToolsStatsPanel.lootSourcesForTab(sources, false);

		assertEquals(1, raids.size());
		assertTrue(PvmRaidLoot.isRaid(raids.get(0).getName()));
		assertEquals(2, monsters.size());
		assertEquals("Zulrah", monsters.get(0).getName());
	}
}
