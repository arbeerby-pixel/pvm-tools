package com.arber.pvmtools;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PvmSupplyFixesTest
{
	@Test
	public void serpentineHelmUsesScalesWhenCombatStartsAndEveryNinetyTicksAfter()
	{
		assertTrue(PvmSupplyUsageTracker.isSerpentineScaleUseDue(true, true, 90));
		assertFalse(PvmSupplyUsageTracker.isSerpentineScaleUseDue(true, true, 89));
		assertTrue(PvmSupplyUsageTracker.isSerpentineScaleUseDue(true, true, 400));
	}

	@Test
	public void serpentineHelmUsesNothingOutOfCombatOrWhenNotWorn()
	{
		assertFalse(PvmSupplyUsageTracker.isSerpentineScaleUseDue(true, false, 90));
		assertFalse(PvmSupplyUsageTracker.isSerpentineScaleUseDue(false, true, 90));
	}

	@Test
	public void potionDrunkShortlyBeforeTheFirstHitBelongsToThatFight()
	{
		assertTrue(PvmToolsPlugin.isPrefightPotionFresh(0));
		assertTrue(PvmToolsPlugin.isPrefightPotionFresh(200));
		assertFalse(PvmToolsPlugin.isPrefightPotionFresh(201));
		assertFalse(PvmToolsPlugin.isPrefightPotionFresh(-1));
	}
}
