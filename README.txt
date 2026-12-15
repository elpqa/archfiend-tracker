## Commands

All Archfiend Tracker commands use the `/archfiend` prefix.

### General Commands

| Command | Description |
|---|---|
| `/archfiend` | Opens the configuration menu. |
| `/archfiend config` | Opens the configuration menu. |
| `/archfiend toggle` | Toggles the main tracker HUD. |
| `/archfiend position <x> <y>` | Manually sets the HUD position. |

### Statistics

| Command | Description |
|---|---|
| `/archfiend session` | Switches the HUD to session statistics and displays them in chat. |
| `/archfiend lifetime` | Switches the HUD to lifetime statistics and displays them in chat. |
| `/archfiend reset` | Resets session statistics without affecting lifetime statistics or roll history. |
| `/archfiend items` | Displays all tracked session items and their roll counts. |

### Leaderboard

| Command | Description |
|---|---|
| `/archfiend leaderboard` | Toggles the jackpot and delete leaderboard. |
| `/archfiend leaderboard session` | Displays session leaderboard statistics. |
| `/archfiend leaderboard lifetime` | Displays lifetime leaderboard statistics. |
| `/archfiend leaderboard follow` | Automatically matches the leaderboard to the main HUD's statistics mode. |

### Market Pricing

| Command | Description |
|---|---|
| `/archfiend status` | Displays the current market API and pricing cache status. |
| `/archfiend refresh` | Requests an updated market price cache. |
| `/archfiend unpriced` | Lists session items that could not be automatically priced. |
| `/archfiend price <item> <coins>` | Manually overrides the price of a specific item. |

**Manual price example:**

`/archfiend price "Flawless Peridot Gemstone" 2500000`

Manual prices are saved and take priority over automatic market prices. Item names containing spaces must be enclosed in quotation marks.

### Roll History & Data Management

| Command | Description |
|---|---|
| `/archfiend history` | Displays the 10 most recent recorded rolls. |
| `/archfiend history jackpots` | Displays the 10 most recent jackpots. |
| `/archfiend history deletes` | Displays the 10 most recent deletes. |
| `/archfiend export` | Exports recorded roll history to a CSV file. |
| `/archfiend backup` | Creates a manual backup of tracker data. |

### Important Notes

- Session and lifetime statistics persist between Minecraft restarts.
- Resetting the session does not delete lifetime statistics or roll history.
- Market prices are estimates obtained from Bazaar, Auction House and NPC pricing sources.
- A `~` symbol beside net profit indicates that some items remain unpriced.
- Detailed timestamped roll history is available for rolls recorded from v0.7.0 onwards.
- Tracker data is stored locally in `config/archfiend-tracker/`.
- No Hypixel API key is required.
