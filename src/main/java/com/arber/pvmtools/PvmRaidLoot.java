package com.arber.pvmtools;

import java.util.Set;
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
	private static final long SAME_CHEST_MILLIS = 5 * 60_000L;
	private static final int THEATRE_TREASURE_ROOM_REGION = 12867;
	private static final int VER_SINHAZA_REGION = 14642;
	// Nexus, the four puzzle rooms, their four bosses, both Warden rooms and the burial tomb.
	private static final Set<Integer> TOMBS_REGIONS = Set.of(
		14160, 15698, 15700, 14162, 14164, 15186, 15188, 14674, 14676, 15184, 15696, 14672);

	private PvmRaidLoot()
	{
	}

	static boolean isRewardInterface(int groupId)
	{
		return groupId == InterfaceID.RAIDS_REWARDS
			|| groupId == InterfaceID.TOB_CHESTS
			|| groupId == InterfaceID.TOA_CHESTS;
	}

	// regionId is the player's region with an instance mapped back to its template.
	static String raidForRewardInterface(int groupId, int regionId)
	{
		switch (groupId)
		{
			case InterfaceID.RAIDS_REWARDS:
				return CHAMBERS_OF_XERIC;
			case InterfaceID.TOB_CHESTS:
				// RuneLite's loot tracker accepts this interface only in the treasure room and
				// at the Ver Sinhaza chest that keeps unclaimed loot.
				return regionId == THEATRE_TREASURE_ROOM_REGION || regionId == VER_SINHAZA_REGION
					? THEATRE_OF_BLOOD
					: null;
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

	// The Theatre's party status reads 2 inside the raid and 3 when dead and watching. The
	// Tombs' status has no documented values, so its rooms are recognised by region too.
	static String raidInProgress(int chambersInDungeon, int theatrePartyStatus, int tombsPartyStatus, int regionId)
	{
		if (chambersInDungeon > 0)
		{
			return CHAMBERS_OF_XERIC;
		}
		if (theatrePartyStatus >= 2)
		{
			return THEATRE_OF_BLOOD;
		}
		if (tombsPartyStatus >= 2 || TOMBS_REGIONS.contains(regionId))
		{
			return TOMBS_OF_AMASCUT;
		}
		return null;
	}

	static boolean isRaid(String sourceName)
	{
		return displayName(sourceName) != null;
	}

	static String displayName(String sourceName)
	{
		if (sourceName == null)
		{
			return null;
		}
		String name = sourceName.trim();
		if (CHAMBERS_OF_XERIC.equalsIgnoreCase(name))
		{
			return CHAMBERS_OF_XERIC;
		}
		if (THEATRE_OF_BLOOD.equalsIgnoreCase(name))
		{
			return THEATRE_OF_BLOOD;
		}
		if (TOMBS_OF_AMASCUT.equalsIgnoreCase(name))
		{
			return TOMBS_OF_AMASCUT;
		}
		return null;
	}

	// Logging back in next to the chest opens the same chest again. No raid can be
	// finished within a few minutes of looting the previous one.
	static boolean isSameChest(String raidName, String lastRaidName, long nowMillis, long lastChestMillis)
	{
		return raidName != null
			&& raidName.equals(lastRaidName)
			&& nowMillis - lastChestMillis >= 0L
			&& nowMillis - lastChestMillis < SAME_CHEST_MILLIS;
	}
}
