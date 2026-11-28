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
		assertFalse(PvmToolsPlugin.isPickupReach(Integer.MAX_VALUE));
	}

	@Test
	public void itemThatLeavesTheGroundWithTimeLeftWasTaken()
	{
		assertTrue(PvmToolsPlugin.wasTakenFromGround(1000, 1300, false));
		assertTrue(PvmToolsPlugin.wasTakenFromGround(1000, 1003, false));
	}

	@Test
	public void itemThatRunsOutItsDespawnTimerWasNotTaken()
	{
		assertFalse(PvmToolsPlugin.wasTakenFromGround(1000, 1000, false));
		assertFalse(PvmToolsPlugin.wasTakenFromGround(1000, 1002, false));
		assertFalse(PvmToolsPlugin.wasTakenFromGround(1001, 1000, false));
	}

	@Test
	public void unknownDespawnTimerDoesNotRuleOutAPickup()
	{
		assertTrue(PvmToolsPlugin.wasTakenFromGround(1000, 0, false));
		assertTrue(PvmToolsPlugin.wasTakenFromGround(1000, -1, false));
	}

	@Test
	public void anotherPlayersItemIsNeverCountedWithoutAnInventoryGain()
	{
		assertFalse(PvmToolsPlugin.wasTakenFromGround(1000, 1300, true));
		assertFalse(PvmToolsPlugin.wasTakenFromGround(1000, 0, true));
	}
}
