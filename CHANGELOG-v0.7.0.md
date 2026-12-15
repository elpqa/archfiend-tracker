# Archfiend Tracker 0.7.0

## Added

- Active rolling session timer, profit/hour, and average profit/roll.
- Current and longest jackpot/delete streaks.
- Biggest jackpot and delete at the recorded price (from 0.7.0 onward).
- Session/lifetime HUD switch and individual HUD statistic toggles.
- Public-catalogue-based SkyBlock rarity colours in leaderboard item names.
- Optional idle auto-hide after 2 minutes without a roll.
- Separate append-only roll history with UTC timestamps, outcome, item name, quantity, and per-roll recorded estimated coins.
- In-game history view with session/lifetime and outcome filters; `/archfiend history [jackpots|deletes]`.
- Full history CSV export through `/archfiend export` or the History settings panel.
- Backup/restore safety: one backup per UTC day at startup/while running, retaining the latest five daily backups; manual `/archfiend backup`.
- Optional milestone notification settings.
- Duplicate identical-chat-message protection (150ms).
- Optional Mod Menu integration (`modmenu` 20.0.5 compile-only); works without Mod Menu installed.
- Parser smoke tests and artifact validation in GitHub Actions.

## Retained

- Minecraft 26.2, Java 25, Fabric Loader 0.19.3, Gradle 9.5.1.
- Bazaar / auction / NPC pricing, manual overrides, cached prices.
- Duplicate-compacted top jackpot/delete boards, movable/resizable HUDs.
- `lifetime.properties` counts and `hud-v6.properties` settings.
- Existing user-provided icon under `src/main/resources/icon.png` (not included in this source archive).

## Not included

- Profit graph (explicitly excluded).

## Caveats

- Per-hour and per-roll are gross current market estimates, not actual transaction profits.
- Pre-0.7.0 lifetime counts are preserved but cannot reconstruct individual historical timestamps, streaks or recorded prices.
- The standalone source archive lacks your custom icon; when uploading to GitHub, keep the existing `src/main/resources/icon.png`.
- GitHub Actions build and in-game testing required before considering this release stable.
