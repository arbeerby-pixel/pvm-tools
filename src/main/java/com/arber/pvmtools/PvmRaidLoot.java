package com.arber.pvmtools;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.runelite.api.InventoryID;
import net.runelite.api.ItemID;
import net.runelite.api.gameval.InterfaceID;

/**
 * Rewards that come from a chest instead of a monster drop: the three raids, Barrows,
 * the Lunar Chest of the Moons of Peril and the Fortis Colosseum. They are read from the
 * reward chest when its interface opens, the way RuneLite's own loot tracker does it,
 * and kept under the activity's name.
 */
final class PvmRaidLoot
{
	static final String CHAMBERS_OF_XERIC = "Chambers of Xeric";
	static final String THEATRE_OF_BLOOD = "Theatre of Blood";
	static final String TOMBS_OF_AMASCUT = "Tombs of Amascut";
	static final String BARROWS = "Barrows";
	static final String LUNAR_CHEST = "Lunar Chest";
	static final String FORTIS_COLOSSEUM = "Fortis Colosseum";

	private static final List<String> RAIDS = List.of(CHAMBERS_OF_XERIC, THEATRE_OF_BLOOD, TOMBS_OF_AMASCUT);
	private static final List<String> CHESTS = List.of(
		CHAMBERS_OF_XERIC, THEATRE_OF_BLOOD, TOMBS_OF_AMASCUT, BARROWS, LUNAR_CHEST, FORTIS_COLOSSEUM);

	private static final long SAME_CHEST_MILLIS = 5 * 60_000L;
	private static final int THEATRE_TREASURE_ROOM_REGION = 12867;
	private static final int VER_SINHAZA_REGION = 14642;
	// Nexus, the four puzzle rooms, their four bosses, both Warden rooms and the burial
	// chamber. RuneLite's Discord plugin lists the same regions for the Tombs.
	private static final Set<Integer> TOMBS_REGIONS = Set.of(
		14160, 15698, 15700, 14162, 14164, 15186, 15188, 14674, 14676, 15184, 15696, 14672);

	// The Barrows brothers drop nothing themselves: what is spent on them is paid back by
	// the chest, so it is charged there.
	private static final Map<String, String> ACTIVITY_BY_MONSTER = Map.of(
		"ahrim the blighted", BARROWS,
		"dharok the wretched", BARROWS,
		"guthan the infested", BARROWS,
		"karil the tainted", BARROWS,
		"torag the corrupted", BARROWS,
		"verac the defiled", BARROWS);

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
			|| groupId == InterfaceID.TOA_CHESTS
			|| groupId == InterfaceID.BARROWS_REWARD
			|| groupId == InterfaceID.PMOON_REWARD
			|| groupId == InterfaceID.COLOSSEUM_REWARD_CHEST_2;
	}

	// regionId is the player's region with an instance mapped back to its template.
	static String chestForRewardInterface(int groupId, int regionId)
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
			case InterfaceID.BARROWS_REWARD:
				return BARROWS;
			case InterfaceID.PMOON_REWARD:
				return LUNAR_CHEST;
			case InterfaceID.COLOSSEUM_REWARD_CHEST_2:
				return FORTIS_COLOSSEUM;
			default:
				return null;
		}
	}

	static InventoryID rewardChest(String chestName)
	{
		if (chestName == null)
		{
			return null;
		}
		switch (chestName)
		{
			case CHAMBERS_OF_XERIC:
				return InventoryID.CHAMBERS_OF_XERIC_CHEST;
			case THEATRE_OF_BLOOD:
				return InventoryID.THEATRE_OF_BLOOD_CHEST;
			case TOMBS_OF_AMASCUT:
				return InventoryID.TOA_REWARD_CHEST;
			case BARROWS:
				return InventoryID.BARROWS_REWARD;
			case LUNAR_CHEST:
				return InventoryID.LUNAR_CHEST;
			case FORTIS_COLOSSEUM:
				return InventoryID.FORTIS_COLOSSEUM_REWARD_CHEST;
			default:
				return null;
		}
	}

	// A raid or Colosseum chest can be opened again before leaving and must count once.
	// A Barrows or Lunar chest opens its interface once per run, and a fast Barrows run
	// is shorter than any pause that could tell two chests apart, so those always count.
	static boolean isOncePerVisit(String chestName)
	{
		return isRaid(chestName) || FORTIS_COLOSSEUM.equals(chestName);
	}

	// The Theatre's party status reads 2 inside the raid and 3 when dead and watching. The
	// Tombs' status has no documented values, so the Tombs are recognised by their rooms.
	static String raidInProgress(int chambersInDungeon, int theatrePartyStatus, int regionId)
	{
		if (chambersInDungeon > 0)
		{
			return CHAMBERS_OF_XERIC;
		}
		if (theatrePartyStatus >= 2)
		{
			return THEATRE_OF_BLOOD;
		}
		if (TOMBS_REGIONS.contains(regionId))
		{
			return TOMBS_OF_AMASCUT;
		}
		return null;
	}

	// The chest activity a monster belongs to, or null when its supplies are its own.
	static String activityForMonster(String npcName)
	{
		return npcName == null ? null : ACTIVITY_BY_MONSTER.get(npcName.trim().toLowerCase(Locale.ENGLISH));
	}

	// What the number kept with a chest means: the best result so far in that raid.
	static String scoreLabel(String chestName)
	{
		if (TOMBS_OF_AMASCUT.equals(chestName))
		{
			return "Highest raid level";
		}
		if (CHAMBERS_OF_XERIC.equals(chestName))
		{
			return "Best personal points";
		}
		return null;
	}

	static boolean isUniqueReward(int itemId)
	{
		return UNIQUE_REWARDS.contains(itemId);
	}

	// How many times a unique reward was in a chest.
	static long countUniqueRewards(List<PvmDropStat> drops)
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
		String name = displayName(sourceName);
		return name != null && RAIDS.contains(name);
	}

	static boolean isChest(String sourceName)
	{
		return displayName(sourceName) != null;
	}

	// The name as it is shown, whatever the case it was saved in; null for a monster.
	static String displayName(String sourceName)
	{
		if (sourceName == null)
		{
			return null;
		}
		String name = sourceName.trim();
		for (String chest : CHESTS)
		{
			if (chest.equalsIgnoreCase(name))
			{
				return chest;
			}
		}
		return null;
	}

	// Logging back in next to the chest opens the same chest again. No raid can be
	// finished within a few minutes of looting the previous one.
	static boolean isSameChest(String chestName, String lastChestName, long nowMillis, long lastChestMillis)
	{
		return chestName != null
			&& chestName.equals(lastChestName)
			&& nowMillis - lastChestMillis >= 0L
			&& nowMillis - lastChestMillis < SAME_CHEST_MILLIS;
	}
}
