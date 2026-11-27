package com.arber.pvmtools;

import java.util.Set;
import net.runelite.api.ItemID;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PvmOpenContainerLootTest
{
	@Test
	public void openLootingBagCollectsAnyDrop()
	{
		Set<Integer> inventory = Set.of(ItemID.LOOTING_BAG_22586);
		assertTrue(PvmToolsPlugin.canOpenContainerCollect(inventory, "Dragon bones"));
		assertTrue(PvmToolsPlugin.canOpenContainerCollect(inventory, "Grimy ranarr weed"));
	}

	@Test
	public void closedContainersCollectNothing()
	{
		Set<Integer> inventory = Set.of(ItemID.LOOTING_BAG, ItemID.HERB_SACK, ItemID.GEM_BAG_12020, ItemID.SEED_BOX);
		assertFalse(PvmToolsPlugin.canOpenContainerCollect(inventory, "Dragon bones"));
		assertFalse(PvmToolsPlugin.canOpenContainerCollect(inventory, "Grimy ranarr weed"));
		assertFalse(PvmToolsPlugin.canOpenContainerCollect(inventory, "Uncut diamond"));
		assertFalse(PvmToolsPlugin.canOpenContainerCollect(inventory, "Ranarr seed"));
	}

	@Test
	public void openSacksCollectOnlyTheirOwnItems()
	{
		Set<Integer> inventory = Set.of(ItemID.OPEN_HERB_SACK, ItemID.OPEN_GEM_BAG, ItemID.OPEN_SEED_BOX);
		assertTrue(PvmToolsPlugin.canOpenContainerCollect(inventory, "Grimy ranarr weed"));
		assertTrue(PvmToolsPlugin.canOpenContainerCollect(inventory, "Uncut diamond"));
		assertTrue(PvmToolsPlugin.canOpenContainerCollect(inventory, "Ranarr seed"));
		assertFalse(PvmToolsPlugin.canOpenContainerCollect(inventory, "Dragon bones"));
		assertFalse(PvmToolsPlugin.canOpenContainerCollect(inventory, "Ranarr weed"));
		assertFalse(PvmToolsPlugin.canOpenContainerCollect(inventory, null));
		assertTrue(PvmToolsPlugin.canOpenContainerCollect(Set.of(ItemID.OPEN_SILKLINED_HERB_SACK), "Grimy torstol"));
	}
}
