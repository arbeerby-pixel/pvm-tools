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
		assertEquals("Chambers of Xeric", PvmRaidLoot.raidForRewardInterface(InterfaceID.RAIDS_REWARDS));
		assertEquals("Theatre of Blood", PvmRaidLoot.raidForRewardInterface(InterfaceID.TOB_CHESTS));
		assertEquals("Tombs of Amascut", PvmRaidLoot.raidForRewardInterface(InterfaceID.TOA_CHESTS));
		assertEquals(InventoryID.CHAMBERS_OF_XERIC_CHEST, PvmRaidLoot.rewardChest("Chambers of Xeric"));
		assertEquals(InventoryID.THEATRE_OF_BLOOD_CHEST, PvmRaidLoot.rewardChest("Theatre of Blood"));
		assertEquals(InventoryID.TOA_REWARD_CHEST, PvmRaidLoot.rewardChest("Tombs of Amascut"));
	}

	@Test
	public void otherInterfacesAreNotRaidRewards()
	{
		assertNull(PvmRaidLoot.raidForRewardInterface(InterfaceID.BANKMAIN));
		assertNull(PvmRaidLoot.rewardChest("Zulrah"));
		assertFalse(PvmRaidLoot.isRaid("Zulrah"));
		assertFalse(PvmRaidLoot.isRaid(null));
	}

	@Test
	public void suppliesBelongToTheRaidOnlyWhileInsideIt()
	{
		assertNull(PvmRaidLoot.raidInProgress(0, 0, 0));
		assertNull(PvmRaidLoot.raidInProgress(0, 1, 1));
		assertEquals("Chambers of Xeric", PvmRaidLoot.raidInProgress(1, 0, 0));
		assertEquals("Theatre of Blood", PvmRaidLoot.raidInProgress(0, 2, 0));
		assertEquals("Theatre of Blood", PvmRaidLoot.raidInProgress(0, 3, 0));
		assertEquals("Tombs of Amascut", PvmRaidLoot.raidInProgress(0, 0, 2));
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
