# Changelog

All notable changes to mseries-core are listed here, newest first.
This project follows [Semantic Versioning](https://semver.org/).

## 1.9.0

### Added
- `PortalVisits.visited(player, environment)` tells whether a player has been to the Nether or the End, using the vanilla advancements.

## 1.8.0

### Added
- `PlayerSuggestions` gives Bedrock players online player names on commands with a player argument, on Paper, Purpur and Folia. Vanished players stay hidden.

## 1.7.2

### Fixed
- Commands work on Minecraft 26.4 and 26.4.1. Core now ships a patched copy of Cloud's `cloud-bukkit` until Cloud releases its own 26.4 support.

## 1.7.1

### Fixed
- Bedrock players get action bars from `Messages.sendActionBar` the way Spigot sends them, so Bedrock shows them with the dark background box and in the same spot as other plugins' action bars. Java players are unchanged.

## 1.7.0

### Added
- `Claims.resolve(plugin, scheduler)` uses MClaims when it is installed and falls back to GriefPrevention, and `Claims.mclaims(...)` loads the MClaims hook directly.

### Fixed
- The MClaims hook checks trust with `canAccess` and reports the top-level claim, so claim ids match what GriefPrevention gives.

## 1.6.0

### Added
- Action bars from `Messages.sendActionBar` go through PacketEvents when it is installed, the same way AuraSkills sends them, and use the old way otherwise.
- `Messages.sendActionBarComponent(player, component)` sends an already built component the same way.
- `PacketEventsActionBar.send(player, json)` lets plugins that only use part of core send a JSON action bar through PacketEvents.
- `BedrockBridge.create()` detects Bedrock clients through Geyser or Floodgate, exposes input mode (`BedrockInputMode`) and device OS (`BedrockClient`), checks `hasFormOpen()` and `closeForm()`, and sends Cumulus forms.

## 1.5.0

### Added
- `Discord.of(plugin)`: sends embeds (`DiscordEmbed`) and plain text to Discord through MBridge when it is installed and connected, and through DiscordSRV otherwise.
  - Channels: empty or `main` is the chat channel; a Discord channel ID or a DiscordSRV channel name also work.
  - `linked(player)` checks whether a player has linked their Discord account, and `canCheckLinks()` says whether that check is possible.
  - Posts never ping anyone. `Discord.escape(text)` makes names safe for Discord markdown.

## 1.4.1

### Added
- `Claims.isTrusted(player, location)`: true when the location is outside a claim, or the player owns the claim or has any trust there (access trust or higher).

## 1.4.0

### Added
- `Teleports.create(plugin, scheduler)`: teleports a player safely on Spigot, Paper and Folia.
  - Loads the destination chunk in the background where the server can, then checks the landing spot on the destination's region thread.
  - Safe landing looks up and down from the spot (nearest first) for solid ground or water with room for feet and head, and avoids lava, fire, magma, cactus, powder snow and portals.
  - Returns a `TeleportResult`: success, unsafe destination, missing world, player offline or failed.
- `Warmups.create(plugin, scheduler)`: a countdown before an action that taking damage or moving to another block can cancel, with the reason passed back.
- `Cooldowns` and `CombatTags.create(plugin, seconds)`: per-player timers in whole seconds; combat tags start when a player hits another player, also with arrows and other projectiles.
- `NameResolver.online(typed)`: finds an online player by in-game name or Bedrock gamertag; spaces and underscores count as the same, a Floodgate prefix is optional, and a unique start of a name is enough.
- `PackForm`: a Bedrock button form that can carry title and button markers for a resource pack layout, and falls back to a plain form without them.

## 1.3.0

### Added
- `NameResolver.displayName(player)` and `displayName(uuid, fallback)`: the Bedrock gamertag for Bedrock players, the in-game name for Java players, also for offline players already in `known_players`.
- `Menus.text(player, messages, key, args...)`: uses the `bedrock-forms.<key>` message for players who see a Bedrock form, and the normal key otherwise.

## 1.2.0

### Added
- `Menu.form(title)` with `Field.text`, `Field.number`, `Field.choice` and `Field.toggle`: one form description, shown as a Bedrock custom form, a Java dialog with inputs (1.21.6+) or chat questions on older Java clients.
  - Answers are checked against each field (length, number range, known option) before the `submit` action runs, and come back typed through `FormResponse`.
  - A wrong answer shows the form again with the owner's `invalid` message and the player's other answers kept.
- `Economy.vault(plugin)`: checks balances, charges and pays players through the VaultUnlocked API when it is installed, and through the legacy Vault API otherwise.
  - `withdraw` and `deposit` return the economy plugin's real result as an `EconomyResult` (success, skipped for zero amounts, or failed with the reason).
  - Amounts are `BigDecimal`; `format` and `currency` use the economy plugin's own formatting and names.
- `Claims.griefPrevention(plugin, scheduler)`: the GriefPrevention claim at a location, with its id, owner and admin flag.
  - `canBuild` checks build trust for an online player or for a UUID alone, so features keep working while their owner is offline.
  - `onChange` reports deleted claims (with their subclaims) and transferred claims one tick after the change.

## 1.1.1

### Fixed
- `ConfigFile.load(plugin, name, openSections...)`: sections that owners fill with their own entries (vote sites, shop items, reward tiers) no longer get the jar's example entries added back on every start. A missing open section is still added with its defaults.

## 1.1.0

### Added
- `ConfigFile`: loads a YAML file from the plugin folder, saving the default from the jar on first start.
  - Adds settings that are missing from the owner's file, with their comments, and keeps the owner's values.
  - Raises `config-version` to the jar's version and logs what was added.
  - A file with broken YAML fails with a `ConfigException` that names the file; on reload the old values stay.
- `Messages`: loads `messages.yml` and sends text with one `prefix`.
  - MiniMessage on every platform, plus `&` color codes and `&#rrggbb` hex colors.
  - Chat, action bar, title and broadcast; an empty message is not sent.
  - `Arg.of` placeholders escape player-supplied text so it cannot inject formatting.
- `Storage`: SQLite by default, or MySQL/MariaDB, picked by `storage.type` in the plugin's config.
  - Async `query` and `transaction` on a connection pool; the main thread never waits on the database.
  - Numbered migrations from `db/migration/<sqlite|mysql>/V1__init.sql` in the plugin jar, each in its own transaction, with `${prefix}` for table names. A database written by a newer plugin version is refused.
  - `migrate(from, to)` copies every table between SQLite and MySQL into an empty database and never deletes the source.
  - `warnIfSwitched` logs a warning when the database in use is empty but the other one still has data.
  - Uses the SQLite and MySQL drivers that ship with the server; only HikariCP is bundled.
- `Hooks`: loads soft-dependency hooks only when the other plugin is enabled, and turns the feature off with one warning if the hook fails.
- `Text`: MiniMessage parsing and legacy or plain output for item names and inventory titles.
- Menus: one `Menu` description, shown by `Menus` in the best style for each player.
  - Bedrock players get a Cumulus form through Floodgate, Java players on 1.21.6 or newer get a dialog, and everyone else gets a chest menu.
  - Button menus and yes/no confirm menus. Chest menus support fixed slots, chest-only buttons, pages and refreshing.
  - Floodgate is optional; without it Bedrock players see the Java menu.
- `NameResolver`: finds a player from a typed name, for example a vote.
  - Remembers every player who joins in a `known_players` table in the plugin's database.
  - On servers with an empty Floodgate `username-prefix`, also accepts the Bedrock gamertag, with or without spaces, and a loose match that counts only when one player fits.
  - With a prefix set, only the exact in-game name matches.
- `Text.bedrock` turns text into the section-sign format that Bedrock forms show.
- `Scheduler`: one API for running tasks on every platform.
  - Folia: global region, region, entity and async schedulers.
  - Spigot and Paper: the Bukkit scheduler.
  - Entity tasks stop once the entity is removed or the player logs out, matching Folia on every platform.
- `Task`: a handle to cancel a scheduled task or check whether it is cancelled.

## 1.0.0

First release: platform detection and the command layer.

### Added
- `Platform` and `ServerCore`: detect Spigot, Paper, Purpur or Folia once at startup, without loading Paper classes on Spigot.
- `CommandService`: one call creates the right Incendo Cloud v2 manager for the server.
  - Paper, Purpur and Folia with Paper's command API: `PaperCommandManager` with native Brigadier.
  - Older Paper: `LegacyPaperCommandManager` with Brigadier where Cloud supports it.
  - Spigot: `LegacyPaperCommandManager` with Cloud's standard Bukkit registration.
- Annotation-based commands through `cloud-annotations`, with `CommandActor` as the sender type on every platform.
