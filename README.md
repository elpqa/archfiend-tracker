# Archfiend Tracker

A client-side Fabric mod for tracking Archfiend jackpots, deletes and profit in Hypixel SkyBlock.

**Minecraft 26.2 · Fabric · v1.0.0**

## Features

- Session and lifetime statistics.
- Advanced profit and item analytics.
- Customisable HUDs and leaderboards.
- Automatic market pricing and manual overrides.
- Live and historical valuation modes.
- Roll history, session archives and CSV export.
- Profile management and automatic backups.
- SkyBlock-only detection and Mod Menu support.

## Installation

Requires Minecraft 26.2, Java 25, Fabric Loader 0.19.3+ and Fabric API.

Place the tracker JAR in your `mods` folder.

Use **`/aft`** or **`/archfiend`** to open settings.

## Commands

### General

| Command | Action |
|---|---|
| `/aft`, `/archfiend` | Open settings |
| `/aft config`, `/archfiend config` | Open settings |
| `/aft help` | Command help |
| `/aft search <query>` | Search current settings category |
| `/archfiend toggle` | Toggle HUD |
| `/archfiend position <x> <y>` | Move HUD |

### Statistics & Leaderboard

| Command | Action |
|---|---|
| `/archfiend session` | Show session statistics |
| `/archfiend lifetime` | Show lifetime statistics |
| `/archfiend reset` | Archive and reset session |
| `/archfiend items` | List tracked session items |
| `/archfiend leaderboard` | Toggle leaderboard |
| `/archfiend leaderboard session` | Session rankings |
| `/archfiend leaderboard lifetime` | Lifetime rankings |
| `/archfiend leaderboard follow` | Match HUD mode |
| `/archfiend leaderboard reset lifetime confirm` | Reset lifetime rankings only |
| `/aft name <name>` | Name current session |

### Pricing & History

| Command | Action |
|---|---|
| `/archfiend status` | Market status |
| `/archfiend refresh` | Refresh prices |
| `/archfiend unpriced` | List unpriced session items |
| `/archfiend price "Item Name" <coins>` | Set manual unit price |
| `/archfiend history` | Last 10 recorded rolls |
| `/archfiend history jackpots` | Last 10 jackpots |
| `/arch
