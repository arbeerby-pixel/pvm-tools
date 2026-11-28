package com.arber.pvmtools;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PvmOpenContainerLootTest
{
	@Test
	public void itemTakenFromThePlayersTileOrNextToItCountsWithoutAnInventoryGain()
	{
		assertTrue(PvmToolsPlugin.isPickupReach(0));
		assertTrue(PvmToolsPlugin.isPickupReach(1));
	}

	@Test
	public void itemThatVanishesFurtherAwayNeedsAnInventoryGain()
	{
		assertFalse(PvmToolsPlugin.isPickupReach(2));
		assertFalse(PvmToolsPlugin.isPickupReach(-1));
	}
}
