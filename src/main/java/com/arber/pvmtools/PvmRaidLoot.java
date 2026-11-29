package com.arber.pvmtools;

import net.runelite.api.InventoryID;
import net.runelite.api.gameval.InterfaceID;

/**
 * Raid rewards come from a chest, not from a monster drop, so they are read from the
 * reward chest when its interface opens and kept under the raid's own name.
 */
final class PvmRaidLoot
{
	static final String CHAMBERS_OF_XERIC = "Chambers of Xeric";
	static final String THEATRE_OF_BLOOD = "Theatre of Blood";
	static final String TOMBS_OF_AMASCUT = "Tombs of Amascut";

	private PvmRaidLoot()
	{
	}

	static String raidForRewardInterface(int groupId)
	{
		switch (groupId)
		{
			case InterfaceID.RAIDS_REWARDS:
				return CHAMBERS_OF_XERIC;
			case InterfaceID.TOB_CHESTS:
				return THEATRE_OF_BLOOD;
			case InterfaceID.TOA_CHESTS:
				return TOMBS_OF_AMASCUT;
			default:
				return null;
		}
	}

	static InventoryID rewardChest(String raidName)
	{
		if (CHAMBERS_OF_XERIC.equals(raidName))
		{
			return InventoryID.CHAMBERS_OF_XERIC_CHEST;
		}
		if (THEATRE_OF_BLOOD.equals(raidName))
		{
			return InventoryID.THEATRE_OF_BLOOD_CHEST;
		}
		if (TOMBS_OF_AMASCUT.equals(raidName))
		{
			return InventoryID.TOA_REWARD_CHEST;
		}
		return null;
	}

	// The party status varbits read 2 inside the raid and 3 when dead and watching.
	static String raidInProgress(int chambersInDungeon, int theatrePartyStatus, int tombsPartyStatus)
	{
		if (chambersInDungeon > 0)
		{
			return CHAMBERS_OF_XERIC;
		}
		if (theatrePartyStatus >= 2)
		{
			return THEATRE_OF_BLOOD;
		}
		if (tombsPartyStatus >= 2)
		{
			return TOMBS_OF_AMASCUT;
		}
		return null;
	}

	static boolean isRaid(String sourceName)
	{
		return CHAMBERS_OF_XERIC.equalsIgnoreCase(sourceName)
			|| THEATRE_OF_BLOOD.equalsIgnoreCase(sourceName)
			|| TOMBS_OF_AMASCUT.equalsIgnoreCase(sourceName);
	}
}
