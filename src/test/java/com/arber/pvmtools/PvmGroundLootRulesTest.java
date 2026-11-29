package com.arber.pvmtools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PvmGroundLootRulesTest
{
	@Test
	public void itemAppearingAtThePlayersFeetRightAfterADropClickIsTheirOwn()
	{
		assertTrue(PvmToolsPlugin.isOwnDrop(0, 0));
		assertTrue(PvmToolsPlugin.isOwnDrop(2, 2));
	}

	@Test
	public void sameItemAppearingLaterOrFurtherAwayIsNotTheDroppedOne()
	{
		assertFalse(PvmToolsPlugin.isOwnDrop(3, 0));
		assertFalse(PvmToolsPlugin.isOwnDrop(1, 3));
		assertFalse(PvmToolsPlugin.isOwnDrop(-1, 0));
		assertFalse(PvmToolsPlugin.isOwnDrop(0, Integer.MAX_VALUE));
	}

	@Test
	public void unlootedDropIsForgottenWhenItsOwnTimerRunsOut()
	{
		assertEquals(1200, PvmToolsPlugin.dropExpiryTick(1000, 1200));
	}

	@Test
	public void dropWithoutATimerGetsTheLongestTimeADropCanLie()
	{
		assertEquals(1600, PvmToolsPlugin.dropExpiryTick(1000, 0));
		assertEquals(1600, PvmToolsPlugin.dropExpiryTick(1000, 900));
	}
}
