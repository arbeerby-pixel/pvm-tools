# PvM Toolkit

[![RuneLite Plugin Hub](https://img.shields.io/badge/RuneLite-Plugin%20Hub-f39c12)](https://runelite.net/plugin-hub/show/pvm-tools)
[![Arber Plugins Discord](https://img.shields.io/badge/Discord-Arber%20Plugins-5865F2?logo=discord&logoColor=white)](https://discord.gg/utYem4XhQS)

PvM Toolkit turns combat drops and supplies into a clear answer to one question: **am I making a profit?** It combines monster-based loot tracking, Slayer history, combat timers, and practical alerts in one RuneLite side panel.

## Quick start

1. Install **PvM Toolkit** from the RuneLite Plugin Hub.
2. Open its side-panel icon to view the current task and period statistics.
3. Pick **Day**, **Week**, **Month**, **Year**, or **All-time**.
4. Open **Combat Loot Log** to compare kills, loot, supply cost, and profit by monster or boss.
5. Choose GE, RuneLite, or High Alch under **Loot value source**. Supply costs always remain market-based.

## Profit and loot

- Combat Loot Log groups confirmed pickups and supply costs by monster or boss.
- Each source shows kills, item icons, loot, cost, profit, and last activity.
- Raid rewards from Chambers of Xeric, Theatre of Blood and Tombs of Amascut are recorded when you open your reward chest. **Open Raid Loot Log** shows chests, loot, supplies and profit per raid. Supplies used inside a raid are charged to that raid, and show there even before a chest is looted.
- Click an item to exclude or include it for that monster's counted profit.
- Loot is counted only after a confirmed pickup; stacks retain their full quantity and value.
- Server-reported rewards that go directly to inventory are counted after a short grace period, while ground drops still require pickup confirmation. Pickups that go straight into a container such as a looting bag, rune pouch, gem bag or reagent pouch are counted too.
- Loot is attributed only to the NPC you are actively attacking, so nearby minions such as Zulrah's snakeling cannot claim the boss's drops.
- Automatic Coins, Tokkul, and Numulite pickups are supported.
- Loot and inventory can use OSRS GE guide, RuneLite market, or High Alch values.
- Supplies use a separate GE or RuneLite market source and are never valued by High Alch.
- Valuable-drop flash and sound reminders, Loot Glow, despawn text, and loot click-through are configurable. Set **Drop timer minimum** to 0 to show the despawn timer on every visible drop.
- Loot click-through is always disabled in the Wilderness and on PvP worlds, and never reorders a menu that contains a player.

## Slayer and combat

- Persistent Slayer history records time, kills, loot, supplies, profit, XP, and personal bests.
- Superior alerts require your own confirmed spawn. Examining a superior can add a short gear or mechanics hint; the plugin never suggests a prayer.
- Prayer and supported combat potion timers include configurable warnings and expiry sounds.
- Saturated Hearts in the inventory can be highlighted with a clear visual reminder.
- Slayer task tracking can be paused from the quick controls while the current task remains loaded.
- Hitpoints and Prayer warnings each have their own sound: Bell, Chime, Anvil or Off.
- Cannon helpers cover empty and repair warnings, notifications, pings, pickup suppression, cost tracking for steel and granite cannonballs, and live ammo estimates.
- Optional Nechryael Death Spawn hiding is included.

## Statistics and interface

- The side panel covers daily, weekly, monthly, yearly, and all-time loot, supplies, XP, and Slayer statistics.
- Supply tracking covers potions, food, cannonballs, runes, teleport tablets, arrows, bolts, darts, javelins, and Zulrah scales.
- Dynamic chat tabs show loot, supply cost, combat XP, Slayer XP, and top skill, with a Trade-tab clock. Each tab can be set to Automatic, a fixed display, or Vanilla.
- Screen warnings flash a red border around the edge of the game window, so the game stays visible.
- Inventory free-space and value, action messages, and non-blocking update notes are available.
- A configurable Saturated Heart inventory highlight appears when its boost has expired and the heart is ready again.

## Tracking principles

- Ground loot is counted only when an item associated with a recent NPC death is picked up; direct server-reported rewards are counted after their short confirmation window.
- Stackable drops use their full stack value, while pickup frequency counts one drop event rather than every item in the stack.
- Supply cost is recorded from potions, food, cannonballs, runes, Break-action teleport tablets, ranged ammunition, and Zulrah scales consumed during play.
- Sanguinesti and Holy Sanguinesti casts count two blood runes per charge spent. Refilling the staff is treated as moving runes into the staff.
- Combat and Slayer trackers record XP gained after tracking starts, never the account's existing total XP.
- Tracker values persist by default until the user resets them; chat-tab trackers appear after their first activity.
- Slayer task timing pauses outside active play, and short same-day interruptions for the same task remain one task record.
- The Current Slayer Task card counts loot, supplies and combat XP only from your task monsters, which RuneLite's Slayer plugin identifies. Slayer bosses count for their task too, such as Cerberus on hellhounds, the Kraken on cave kraken, Vorkath on blue dragons and both Royal Titans on fire or ice giants. Other kills still count in the period totals.
- Screen warnings stop as soon as their cause is resolved; prayer remains eligible outside combat and cannon pickup suppresses false reload warnings.
- PvM Toolkit does not modify another plugin's saved settings or globally rewrite Ground Items configuration.

## Support

Suggestions and bug reports are welcome on Discord: https://discord.gg/utYem4XhQS
