# Archfiend Tracker 1.0.0

Client-side Fabric mod for Hypixel SkyBlock on Minecraft 26.2. Tracks Archfiend jackpots and deletes, estimated gross coin values, history and statistics. **Release candidate source:** requires a successful GitHub Actions build and in-game testing before public release. No profit graph or automated gameplay.

## Installation

Minecraft 26.2, Java 25, Fabric Loader 0.19.3 or newer and matching Fabric API. Mod Menu is optional. Download the built JAR from the repository's Actions artifacts (or a tested release) and place it in `mods`. Remove any older Archfiend Tracker JAR. Keep your `config/archfiend-tracker/` directory. This source archive intentionally does not replace the repository's custom `src/main/resources/icon.png`.

## Features

- Session/lifetime statistics and independently selectable leaderboards; sessions survive restarts.
- Compact duplicate roll counts, original item rarity colours, independent movable/resizable statistics, leaderboard and recent-roll panels.
- ROI, break-even rate, average gain/loss, value risked, active timer, rolls/hour, profit/hour, profit/roll, streaks, best/worst single roll, peak and drawdown.
- Searchable item statistics, sortable by profit, loss, rolls, win rate or rarity; click a row for full details.
- Named sessions and automatic session archives when resetting; click an archived row to see its saved summary.
- Live market estimates or recorded estimates, current price source and cache age, manual pricing and pending-price recovery.
- Category search, per-panel text shadows, custom outcome/title colours, optional idle hiding, jackpot sounds and high-value notifications.
- Per-profile storage (explicit local profile selection), backups, restoration, history export, optional GitHub release checks.

## Commands

| Command | Purpose |
|---|---|
| `/aft`, `/aft config`, `/archfiend`, `/archfiend config` | Open settings |
| `/aft help` | List available command groups |
| `/aft search <query>` | Open settings with a category filter; change categories to search them |
| `/archfiend session`, `/archfiend lifetime` | Switch statistics mode and print totals |
| `/archfiend reset` | Archive and reset session; preserve lifetime and history |
| `/archfiend toggle` | Toggle main HUD |
| `/archfiend position <x> <y>` | Set main HUD coordinates |
| `/archfiend items` | List tracked session item stacks and counts |
| `/archfiend leaderboard` | Toggle leaderboard |
| `/archfiend leaderboard session`, `/archfiend leaderboard lifetime`, `/archfiend leaderboard follow` | Select leaderboard period |
| `/archfiend leaderboard reset lifetime confirm` | Clear lifetime rankings only |
| `/archfiend status`, `/archfiend refresh` | Market status and refresh |
| `/archfiend unpriced` | List unresolved live session items |
| `/archfiend price "Item Name" <coins>` | Set per-unit manual price (not stack total) |
| `/archfiend history`, `/archfiend history jackpots`, `/archfiend history deletes` | Last ten matching recorded rolls |
| `/archfiend export` | Export original timestamped roll history CSV |
| `/archfiend backup` | Create a separate dated backup |
| `/aft backups` | List backup folders for active profile |
| `/aft restore <backup> confirm` | Replace active profile's data with backup; first save a safety copy |
| `/aft profile <name>` | Select/create named local profile; use `default` to return to existing data |
| `/aft profiles` | List local profiles and active selection |
| `/aft name <name>` | Name current session before archiving |
| `/aft color <win\|loss\|session\|life> <RRGGBB>` | Custom outcome or title colour, e.g. `/aft color session 55FFFF` |
| `/aft updates` | Request a GitHub release check; inspect status in Advanced |

## Data and valuation

The existing data remains in `config/archfiend-tracker/` under the **default** local profile. Other named profiles use `profiles/<name>/`. Profile selection is manual: select the right profile before rolling; automatic SkyBlock profile discovery is not implemented. Each profile has its own settings, history, overrides, archives and statistics. The market cache is shared. Names use letters, numbers, `_` and `-` only (max 48 characters).

Live mode retains the previous valuation behaviour. Recorded mode uses the value recorded when a roll occurred, using history from v0.7.0 onward and new persisted aggregates. Older counts without timestamped prices remain unpriced in recorded mode. If a recorded roll lacked a price, the first later available estimate is applied once to its aggregate totals; the raw history/CSV remains unchanged as an audit record. Recovered estimates are not claimed to be original execution prices. If a lifetime leaderboard had been reset before v1.0, recorded rankings may have incomplete pre-upgrade coverage; live rankings retain the original count baseline. The `~` prefix indicates incomplete valuations. Price source labels are current sources, not historical provenance. All values are gross market estimates, not realized sales or fees.

ROI = net / total priced value risked. Break-even rate = average priced delete / (average priced delete + average priced jackpot). Both describe the observed data, not future outcomes. Peak/drawdown track the recorded-price path since v1.0.0 installation or session reset, excluding unresolved prices; they are not reconstructed from older history. Timer and hourly metrics refer to the active session even when lifetime totals are displayed, and pause after two idle minutes. Archive summaries freeze the valuation used at reset.

## Privacy and backups

No API key required. Network calls retrieve public Hypixel item/Bazaar prices and third-party lowest-BIN estimates; optional update checks query the public GitHub releases API. Roll data stays local. Five daily backup folders are retained; manual and pre-restore backups are separate. To import a compatible backup, copy its folder into the selected profile's `backups/` directory, then list and restore it with the commands above. Restoration replaces data rather than merging it. Do not delete the config folder.

## Development / release checklist

Java 25, Gradle 9.5.1 and the included GitHub Actions workflow. The workflow compiles the mod, runs parser and analytics regression checks, and verifies JAR metadata/classes. Test the in-game GUI, real prices, session/lifetime persistence, named profiles, archive/reset, backup restore, sounds and optional Mod Menu on a separate copy of your config before publishing. This package is not a compiled JAR and has not been published to GitHub Releases or Modrinth.
