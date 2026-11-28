package com.arber.pvmtools;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Bosses that count for a Slayer task without sharing its name.
 *
 * RuneLite's Slayer plugin lists a monster only if it can be attacked the moment it
 * appears. Bosses that wake up or surface later, such as Cerberus, the Kraken and
 * Vorkath, never reach that list, and of the two Royal Titans it knows one per task.
 * Task names are the ones RuneLite saves, in lower case.
 */
final class SlayerTaskBosses
{
	private static final Map<String, Set<String>> BOSSES = new HashMap<>();

	static
	{
		put("abyssal demons", "abyssal sire", "respiratory system");
		put("araxytes", "araxxor");
		put("aviansies", "kree'arra");
		put("bears", "callisto", "artio");
		put("black demons", "skotizo");
		put("blue dragons", "vorkath");
		put("cave kraken", "kraken", "enormous tentacle");
		put("cows", "brutus");
		put("fire giants", "branda the fire queen", "eldric the ice king");
		put("gargoyles", "dusk", "dawn");
		put("greater demons", "k'ril tsutsaroth", "skotizo", "tormented demon");
		put("hellhounds", "cerberus");
		put("hill giants", "obor");
		put("ice giants", "eldric the ice king", "branda the fire queen");
		put("lesser nagua", "amoxliatl");
		put("moss giants", "bryophyta");
		put("scorpions", "scorpia");
		put("skeletons", "vet'ion", "calvar'ion");
		put("spiders", "sarachnis", "venenatis", "spindel", "araxxor");
		put("tzhaar", "tztok-jad", "tzkal-zuk");
		put("zombies", "vorkath");

		// Boss tasks, where the task is the boss itself.
		put("barrows brothers", "ahrim the blighted", "dharok the wretched", "guthan the infested",
			"karil the tainted", "torag the corrupted", "verac the defiled");
		put("callisto", "artio");
		put("dagannoth kings", "dagannoth rex", "dagannoth prime", "dagannoth supreme");
		put("the abyssal sire", "respiratory system");
		put("the cave kraken boss", "kraken", "enormous tentacle");
		put("the grotesque guardians", "dusk", "dawn");
		put("venenatis", "spindel");
		put("vet'ion", "calvar'ion");
	}

	private SlayerTaskBosses()
	{
	}

	static boolean countsFor(String taskName, String npcName)
	{
		if (taskName == null || npcName == null)
		{
			return false;
		}

		Set<String> bosses = BOSSES.get(taskName.trim().toLowerCase(Locale.ENGLISH));
		return bosses != null && bosses.contains(npcName.trim().toLowerCase(Locale.ENGLISH));
	}

	private static void put(String taskName, String... bossNames)
	{
		BOSSES.put(taskName, Set.of(bossNames));
	}
}
