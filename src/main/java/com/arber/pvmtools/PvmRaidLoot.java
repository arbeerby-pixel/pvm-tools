package com.arber.pvmtools;

import java.util.Set;
import net.runelite.api.InventoryID;
import net.runelite.api.ItemID;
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

	// The rare rewards a raid is run for, pets and ornament kits included.
	private static final Set<Integer> UNIQUE_REWARDS = Set.of(
		ItemID.DEXTEROUS_PRAYER_SCROLL, ItemID.ARCANE_PRAYER_SCROLL, ItemID.TWISTED_BUCKLER,
		ItemID.DRAGON_HUNTER_CROSSBOW, ItemID.DINHS_BULWARK, ItemID.ANCESTRAL_HAT,
		ItemID.ANCESTRAL_ROBE_TOP, ItemID.ANCESTRAL_ROBE_BOTTOM, ItemID.DRAGON_CLAWS,
		ItemID.ELDER_MAUL, ItemID.KODAI_INSIGNIA, ItemID.TWISTED_BOW, ItemID.OLMLET,
		ItemID.TWISTED_ANCESTRAL_COLOUR_KIT, ItemID.METAMORPHIC_DUST,
		ItemID.AVERNIC_DEFENDER_HILT, ItemID.GHRAZI_RAPIER, ItemID.SANGUINESTI_STAFF_UNCHARGED,
		ItemID.JUSTICIAR_FACEGUARD, ItemID.JUSTICIAR_CHESTGUARD, ItemID.JUSTICIAR_LEGGUARDS,
		ItemID.SCYTHE_OF_VITUR_UNCHARGED, ItemID.LIL_ZIK, ItemID.SANGUINE_DUST,
		ItemID.HOLY_ORNAMENT_KIT, ItemID.SANGUINE_ORNAMENT_KIT,
		ItemID.OSMUMTENS_FANG, ItemID.LIGHTBEARER, ItemID.ELIDINIS_WARD, ItemID.MASORI_MASK,
		ItemID.MASORI_BODY, ItemID.MASORI_CHAPS, ItemID.TUMEKENS_SHADOW_UNCHARGED,
		ItemID.TUMEKENS_GUARDIAN);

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

	static boolean isUniqueReward(int itemId)
	{
		return UNIQUE_REWARDS.contains(itemId);
	}

	// How many times a unique reward was in a chest.
	static long countUniqueRewards(java.util.List<PvmDropStat> drops)
	{
		long uniques = 0L;
		for (PvmDropStat drop : drops)
		{
			if (isUniqueReward(drop.getItemId()))
			{
				uniques += drop.getPickupCount();
			}
		}
		return uniques;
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
