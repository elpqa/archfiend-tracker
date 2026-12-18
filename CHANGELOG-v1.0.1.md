# Archfiend Tracker 1.0.1 — Enchanted book tracking

- Broadened jackpot/delete chat parsing: optional article, formatting codes,
  extra spaces, sentence punctuation or no punctuation, and display-only
  chat-compaction counters after punctuation.
- Counts each received game-message event independently of item pricing.
  Removed the 150 ms identical-text filter because real rolls can arrive
  in the same batch. A displayed "(2)" still represents one incoming event.
- Resolves Roman, Arabic and Unicode Roman enchantment levels to the exact
  numeric Bazaar product ID. Handles common Enchanted Book wrappers, ultimate
  enchantments and known differing internal names (Duplex, Dragon Tracer,
  Prismatic). The lookup is catalogue-driven, not a fixed level whitelist.
- Corrected stack-suffix parsing so names ending in x followed by a level
  (for example Duplex 5) do not get interpreted as a quantity.
- Price sources use the resolved market key. Unknown items are still counted,
  with their coin value pending rather than invented.
- Added regression coverage for book rolls, formatting, compaction,
  quantities, generic new enchantments and historical-price recovery.

No HUD layout, saved-data format, existing commands, or SkyBlock-only
detection changes. Generic "Enchanted Book" rolls are counted even if the
chat provides no enchantment/level to determine their value.

Local validation: 842 assertions on the parser and price-key lookup, 10
SkyBlock-context checks, and standalone analytics checks with unused
Minecraft/Fabric/Gson dependency stubs. A full Fabric 26.2 Gradle build
and a real Experimentation Table test still need to run.
