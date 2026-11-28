package com.arber.pvmtools;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PvmBarrageLootSourceTest
{
	@Test
	public void deathSpawnsNeverClaimLoot()
	{
		assertFalse(PvmToolsPlugin.canClaimGroundLoot("Death spawn", true, true, true));
	}

	@Test
	public void targetedMonsterClaimsLoot()
	{
		assertTrue(PvmToolsPlugin.canClaimGroundLoot("Greater Nechryael", true, false, false));
	}

	@Test
	public void barragedMonsterOfTheSameKindClaimsLootWithoutBeingTargeted()
	{
		assertTrue(PvmToolsPlugin.canClaimGroundLoot("Greater Nechryael", false, true, true));
	}

	@Test
	public void unrelatedMinionsAndOtherPlayersKillsDoNotClaimLoot()
	{
		assertFalse(PvmToolsPlugin.canClaimGroundLoot("Snakeling", false, true, false));
		assertFalse(PvmToolsPlugin.canClaimGroundLoot("Greater Nechryael", false, false, true));
	}
}
