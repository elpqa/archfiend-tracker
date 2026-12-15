ARCHFIEND TRACKER 0.7.0 — SOURCE CODE
Minecraft 26.2 / Fabric Loader 0.19.3 / Java 25 / Gradle 9.5.1

UPDATED FEATURES (all except the profit graph):
- Existing session/lifetime counters, Bazaar/AH/NPC lookup, compact duplicate leaderboard and movable HUD retained.
- Active rolling timer (stops after 2 minutes without a roll), approximate profit/hour and profit/roll.
- Current and record win/delete streaks; best and worst rolls recorded since 0.7.0.
- Individual per-statistic visibility toggles and session/lifetime HUD switch.
- Catalogue-based item rarity colours and optional hide-when-idle.
- Roll history recorded with UTC timestamps, outcome, item, stack count and original recorded coin value.
- Session/lifetime and jackpot/delete history filters; CSV export for all recorded events.
- Optional milestones, duplicate-message suppression and daily rolling backups (5 most recent days).
- Optional Mod Menu configuration integration (requires Mod Menu installed for Configure button).

SETTINGS: /archfiend
COMMANDS: /archfiend session | lifetime | reset | toggle | leaderboard | price "Item Name" COINS
          /archfiend history | history jackpots | history deletes | export | backup
          /archfiend status | refresh | unpriced | items | position X Y

NEW FILES:
 config/archfiend-tracker/history-v7.jsonl  — historical events from v0.7.0 onward
 config/archfiend-tracker/exports/           — exported history in CSV form
 config/archfiend-tracker/backups/           — daily statistics/settings backups
 Existing lifetime.properties, prices.properties, hud-v6.properties and market-v6.json are reused.

IMPORTANT: Your original custom icon.png was not included in the files uploaded here.
KEEP your current src/main/resources/icon.png on GitHub. The new fabric.mod.json references it.
If creating a new repository from this ZIP alone, add your existing icon.png there first.
Do not upload the outer version folder; upload the contents to the repository root.

VALUE NOTES:
- Gross coins and per-hour estimates are based on CURRENT market prices, not realized profit.
- Previously recorded (pre-0.7.0) lifetime counts are preserved; exact old event timestamps,
  streaks and transaction-time prices cannot be reconstructed.
- A new history entry stores the market estimate at the moment it was detected; unpriced is marked empty in CSV.
- Profit/hour needs 30 seconds of measured active rolling before showing an estimate.
- History uses UTC and CSV is written to the local Minecraft configuration folder.
- Item rarity colours are based on the public Hypixel items catalogue and might be missing for uncatalogued items.
- Mod Menu is OPTIONAL; /archfiend works without it.

BUILD / TEST:
Your GitHub Actions job performs the Java 25 Fabric compile and checks the final JAR.
Not fully compilation- or in-game-tested in this environment. Keep the working 0.6.4 JAR.
