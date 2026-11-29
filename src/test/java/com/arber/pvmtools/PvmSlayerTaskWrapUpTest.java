package com.arber.pvmtools;

import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PvmSlayerTaskWrapUpTest
{
	@Test
	public void finishedTaskWaitsForItsLastDropToAppear()
	{
		assertTrue(PvmToolsPlugin.shouldWaitForLastTaskLoot(0, false));
		assertTrue(PvmToolsPlugin.shouldWaitForLastTaskLoot(11, false));
		assertFalse(PvmToolsPlugin.shouldWaitForLastTaskLoot(12, false));
	}

	@Test
	public void finishedTaskStaysOpenWhileItsLootIsOnTheGroundButNotForever()
	{
		assertTrue(PvmToolsPlugin.shouldWaitForLastTaskLoot(50, true));
		assertTrue(PvmToolsPlugin.shouldWaitForLastTaskLoot(199, true));
		assertFalse(PvmToolsPlugin.shouldWaitForLastTaskLoot(200, true));
	}

	@Test
	public void onlyKillsFromBeforeTheTaskEndedCountWhileItWaits()
	{
		assertTrue(PvmToolsPlugin.isKillBeforeTaskEnd(990, 1000));
		assertTrue(PvmToolsPlugin.isKillBeforeTaskEnd(1002, 1000));
		assertFalse(PvmToolsPlugin.isKillBeforeTaskEnd(1003, 1000));
	}

	@Test
	public void ratesNeedAtLeastAMinuteAndScaleToTheHour()
	{
		assertEquals(0L, PvmToolsStatsPanel.perHour(500_000L, 59_000L));
		assertEquals(1_000_000L, PvmToolsStatsPanel.perHour(500_000L, 1_800_000L));
		assertEquals(-600_000L, PvmToolsStatsPanel.perHour(-100_000L, 600_000L));
	}

	@Test
	public void monsterWithSuppliesButNoLootIsListedUnderItsOwnName()
	{
		PvmToolsStats stats = new PvmToolsStats("all");
		stats.addCombatSupplyCost("Abyssal Sire", 350, 90_000L);
		stats.addCombatSupplyCost("Theatre of Blood", 0, 40_000L);

		List<PvmLootSourceStat> monsters = stats.getSourcesAwaitingLoot(false);
		assertEquals(1, monsters.size());
		assertEquals("Abyssal Sire", monsters.get(0).getName());
		assertEquals(90_000L, monsters.get(0).getSupplyCostValue());
		assertEquals(1, stats.getSourcesAwaitingLoot(true).size());

		// The name keeps its spelling over a save, and the entry goes once loot arrives.
		PvmToolsStats reloaded = PvmToolsStats.deserialize(stats.serialize(), "all");
		assertEquals("Abyssal Sire", reloaded.getSourcesAwaitingLoot(false).get(0).getName());
		reloaded.addCombatLoot("Abyssal Sire", 350, List.of(new PvmDropStat(4151, 1, 1_400_000L, 1L)), 1_000L);
		assertTrue(reloaded.getSourcesAwaitingLoot(false).isEmpty());
		assertEquals(90_000L, reloaded.getCombatLootSources().get(0).getSupplyCostValue());
	}
}
