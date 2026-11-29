package com.arber.pvmtools;

import java.util.Collections;
import java.util.Set;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PvmSlayerTaskAttributionTest
{
	@Test
	public void taskNameMatchesItsOwnMonsterOnly()
	{
		Set<String> noTargets = Collections.emptySet();
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Greater demon", "Greater Demons", noTargets));
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget("Zulrah", "Greater Demons", noTargets));
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget("Black demon", "Greater Demons", noTargets));
	}

	@Test
	public void runeliteTargetsCoverMonstersNotNamedAfterTheTask()
	{
		Set<String> targets = Set.of("cerberus", "skeleton hellhound");
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Cerberus", "Hellhounds", targets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Skeleton Hellhound", "Hellhounds", targets));
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget("Vorkath", "Hellhounds", targets));
	}

	@Test
	public void slayerBossesCountForTheirTaskWithoutRuneliteListingThem()
	{
		Set<String> noTargets = Collections.emptySet();
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Cerberus", "Hellhounds", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Kraken", "Cave kraken", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Enormous Tentacle", "Cave kraken", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Vorkath", "Blue dragons", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Abyssal Sire", "Abyssal demons", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Dusk", "Gargoyles", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("K'ril Tsutsaroth", "Greater demons", noTargets));
	}

	@Test
	public void bothRoyalTitansCountForEitherGiantTask()
	{
		Set<String> runeliteTargets = Set.of("branda the fire queen");
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Branda the Fire Queen", "Fire giants", runeliteTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Eldric the Ice King", "Fire giants", runeliteTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Branda the Fire Queen", "Ice giants", Collections.emptySet()));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Eldric the Ice King", "Ice giants", Collections.emptySet()));
	}

	@Test
	public void slayerBossesDoNotCountForOtherTasks()
	{
		Set<String> noTargets = Collections.emptySet();
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget("Cerberus", "Cave kraken", noTargets));
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget("Kraken", "Hellhounds", noTargets));
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget("Vorkath", "Black dragons", noTargets));
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget("Eldric the Ice King", "Hill giants", noTargets));
	}

	@Test
	public void bossTasksMatchTheBossDespiteTheArticleInTheTaskName()
	{
		Set<String> noTargets = Collections.emptySet();
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Giant Mole", "The Giant Mole", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Abyssal Sire", "The Abyssal Sire", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Phantom Muspah", "The Phantom Muspah", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Kraken", "The Cave Kraken Boss", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Dusk", "The Grotesque Guardians", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Dagannoth Rex", "Dagannoth Kings", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Cerberus", "Cerberus", noTargets));
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget("Giant rat", "The Giant Mole", noTargets));
	}

	@Test
	public void taskNameMatchesWholeWordsOnly()
	{
		Set<String> noTargets = Collections.emptySet();
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget("Tormented Demon", "Ents", noTargets));
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget("Pirate", "Rats", noTargets));
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget("Hobgoblin", "Goblins", noTargets));
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget("Lizardman shaman", "Lizards", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Ent", "Ents", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Giant rat", "Rats", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Kalphite Queen", "Kalphites", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("TzHaar-Ket", "Tzhaar", noTargets));
		assertTrue(PvmToolsPlugin.isSlayerTaskTarget("Thermonuclear smoke devil", "Smoke devils", noTargets));
	}

	@Test
	public void missingSourceOrTaskCountsForNothing()
	{
		Set<String> targets = Set.of("greater demon");
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget(null, "Greater Demons", targets));
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget("", "Greater Demons", targets));
		assertFalse(PvmToolsPlugin.isSlayerTaskTarget("Greater demon", "", targets));
	}

	@Test
	public void completionMessagesAreRecognised()
	{
		assertTrue(PvmToolsPlugin.isSlayerTaskCompletionMessage(
			"You have completed your task! You killed 195 Greater demons. You gained 16,380 xp."));
		assertTrue(PvmToolsPlugin.isSlayerTaskCompletionMessage(
			"You've completed 120 tasks and received 15 points, giving you a total of 300; return to a Slayer master."));
		assertFalse(PvmToolsPlugin.isSlayerTaskCompletionMessage("You're assigned to kill Greater demons; only 11 more to go."));
		assertFalse(PvmToolsPlugin.isSlayerTaskCompletionMessage("You've completed the Dragon Slayer quest."));
	}
}
