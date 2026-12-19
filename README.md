# BedWars (1.8.8 / 1.8.9)

A lightweight, custom-built **BedWars** plugin for **PaperSpigot 1.8.8** (supporting 1.8.9 clients), featuring classic RU-style lobby & team selection GUIs, automated match lifecycle, resource spawners, villager shops, persistent stats, and built-in anti-desync exploit protection.

---

## Features

- **Lobby & Arena Selection**
  - Interactive **Arena Selector** GUI (`Выбор арены`, 54 slots) with status indicators (`FIREWORK_CHARGE`) and **Quick Join** (`Быстрый заход`).
  - Mandatory **Team Color Selection** (`Выбор команды`) before entering an arena; colored overhead nametags and Tab list names via Scoreboard Teams.
  - Lobby & waiting-room protection (no block breaking/placing, damage, hunger, or item dropping), plus leaving back to lobby via the bed item.

- **Match Lifecycle & Mechanics**
  - **10-second countdown** with XP bar progress and countdown sounds (automatically cancels if players drop below minimum or all players are in the same team).
  - **Resource Spawners:** drops 1 Iron Ingot every second and 1 Gold Ingot every 5th second; if one or more alive players stand on the spawner, resources are delivered directly to each standing player's inventory without dropping items on the ground.
  - **Beds, Death, Ghost Mode & Respawn:**
    - Protects original map blocks, team spawns, spawners, and your own bed.
    - Intercepts lethal hits and void falls (`Y < 30`) without switching to `SPECTATOR` mode: dead players enter an invisible, non-colliding flying ghost state immediately (`setFlying(true)`), with a **5-second Title countdown** while their bed is alive or permanent ghost mode once eliminated.
    - Preserves **armor and shears** across respawns; transfers victim's resources (`IRON_INGOT`, `GOLD_INGOT`, `DIAMOND`, `EMERALD`) and bought swords to the killer.
    - All tools, weapons, bows, and armor use native **`Unbreakable:1b` NBT** (`ItemUtil`) so neither client nor server wastes ticks processing item durability.
  - **Crash-Safe Arena Rollback & Environment Protection:**
    - Template-based world reset (`templates/<worldName>`) on server startup and after every match, plus `autoSave=false` and `save=false` unloads so maps stay clean even after a hard crash.
    - Prevents farmland trampling (`SOIL`), leaf decay, fire spread, rain/thunder, and hostile/ambient mob spawning (`Difficulty.PEACEFUL`).
  - **Personal Ender Chest & Arena Cleanup:**
    - Per-player Ender Chest storage during active matches.
    - Automatic cleanup of player inventories, Ender Chests, opened/loaded map chests, placed blocks, ground items, and broken beds on match end or player quit/leave.

- **Configuration & Developer/Editor Mode**
  - `plugins/BedWars/config.yml`: admins list, lobby spawn, game timings (countdown, respawn, void Y, end-game delay), spawner intervals & caps (base iron/gold, diamond, emerald), coin economy rewards, and leaderboard refresh interval.
  - `plugins/BedWars/arenas.yml`: persistent arena definitions (world, mode, team size, waiting spawn, team spawns/beds, base/diamond/emerald spawners, shop/upgrade NPC coordinates).
  - In-game **Dev/Editor mode** for admins to list/teleport between worlds, create/delete/edit arenas, mark spawns/beds/spawners/NPCs, and save worlds as clean rollback templates (`templates/<world>`).

- **Shop, Kits, Stats, Leaderboards, Scoreboards & Chat**
  - Full 7-tab **Villager Shop** (`Магазин`, 54 slots): Blocks (including blast-proof glass & obsidian), Weapons, Armor (team-colored leather, chainmail, iron, diamond — kept on death), Tools (pickaxes, axe, permanent shears), Bows, Potions (Speed II, Jump Boost V, Invisibility), and Misc (Golden Apple, Ender Pearl, Water Bucket, Fishing Rod, Fireball, auto-ignite TNT, Bridge Egg).
  - 9 purchasable **Kits / Abilities** (`Способности`, Clock item in waiting lobby), persisted in SQLite (`player_kits`).
  - Local **SQLite (WAL mode)** database (`bedwars.db`) for crash-safe player statistics & coin economy, with periodic dirty-only async flushing, shutdown hook, and end-of-match summary (`Beds Broken`, `Kills / Deaths / K/D`, `Coins`).
  - Dynamic **Lobby Leaderboards** (ArmorStand holograms for Top Kills, Top Wins, and Top Beds Broken) refreshed in-place every 15 minutes with automatic cleanup of legacy map stands.
  - Dynamic sidebar **Scoreboards** for both Lobby and In-Game (live bed status `■` / `□` and alive team counts).
  - Isolated **Chat** channels: Lobby chat, Arena waiting chat, Team chat, `!` Global Arena chat, and Spectator chat.

- **Built-in Exploit Guard**
  - `ExploitGuardListener` mitigates packet-desync / `GodMode`-style exploits by blocking non-finite/out-of-bounds coordinates, excessive move packet rates, large single-tick position jumps, and attacks while flagged for desync.

---

## Project Structure

```text
src/main/java/ru/bedwars/
├── BedWarsPlugin.java              # Plugin entrypoint & command handler
├── arena/
│   ├── Arena.java                  # Arena state, teams, beds, spawners & match stats
│   ├── ArenaManager.java           # Arena registry, world loading & join/leave flow
│   ├── ArenaState.java             # WAITING, STARTING, INGAME, ENDING
│   ├── TeamColor.java              # Team colors, chat prefixes & wool data
│   └── VoidChunkGenerator.java     # Empty chunk generator for floating islands
├── config/
│   └── ConfigManager.java          # YAML config.yml & arenas.yml persistence
├── dev/
│   └── DevModeManager.java         # Admin/Dev mode, world teleport, arena editor & templates
├── game/
│   ├── GameManager.java            # Countdown, spawner loop, locator, death/respawn & reset
│   └── Messages.java               # Chat formatting, randomized kill/void messages & end summary
├── gui/
│   ├── ArenaSelectorMenu.java      # 54-slot arena selector GUI (with mode filter)
│   ├── DevMenu.java                # Categorized Dev/Editor GUI (arenas, wool teams, worlds, spawners, commands)
│   ├── KitMenu.java                # 9-slot Abilities/Kits selector GUI
│   ├── TeamSelectorMenu.java       # 18-slot team selector GUI
│   └── ShopMenu.java               # 7-tab 54-slot villager shop & upgrades GUI
├── hologram/
│   └── HologramManager.java        # Lobby top holograms & legacy ArmorStand cleanup
├── kit/
│   └── KitType.java                # 9 BedWars kit definitions
├── listener/
│   ├── ChatListener.java           # Lobby / Team / Global (!) / Spectator chat
│   ├── GameListener.java           # Block & farmland protection, bed break, chests, void & damage
│   ├── LobbyListener.java          # Lobby spawn, items & join/quit handling
│   ├── MenuListener.java           # GUI interactions & mandatory team selection
│   └── WorldEnvironmentListener.java # Peaceful difficulty, no hostile/ambient mobs & clear weather
├── npc/
│   └── NpcManager.java             # Stationary shop & upgrade villager NPCs
├── scoreboard/
│   └── ScoreboardManager.java      # Lobby & in-game scoreboards + nametag teams
├── security/
│   └── ExploitGuardListener.java   # Anti-desync & move-packet rate protection
└── stats/
    ├── PlayerStats.java            # Per-player stats model
    └── StatsManager.java           # SQLite persistence (bedwars.db), top queries & coins
└── util/
    ├── ItemUtil.java               # Native Unbreakable:1b NBT helper
    └── TitleUtil.java              # 1.8.8 NMS Title/Subtitle packet helper
```

---

## Commands

| Command | Description |
| :--- | :--- |
| `/arenas` | Open the Arena Selector GUI |
| `/teams` | Open the Team Selector GUI (when in an arena) |
| `/spawn` | Silently teleport to the lobby spawn |
| `/bw join <arena> <team>` | Join an arena in a specific team (EN or RU name) |
| `/bw rjoin <arena>` | Join an arena in a random balanced team |
| `/bw spectate <arena>` | Join an active arena as a ghost spectator |
| `/bw pspectate <name\|uuid>` | Spectate an online player in an active game |
| `/bw gui [mode]` | Open the Arena Selector GUI (optionally filtered by mode) |
| `/bw fastjoin [mode]` | Join the fullest available arena (optionally filtered by mode) |
| `/bw menu` | Open the Arena Selector GUI |
| `/bw team` | Open the Team Selector GUI |
| `/bw leave` | Leave the current arena and return to lobby |
| `/bw pos` | Print current world and exact coordinates (`X Y Z`, `yaw/pitch`) |
| `/bw start` | Force-start the current arena |
| `/bw npc <shop\|upgrade>` | Spawn a Shop or Upgrades villager NPC at your location |
| `/bw cleanstands` | Remove legacy ArmorStands in the current world and refresh leaderboards |
| `/bw toprefresh` | Flush dirty stats to SQLite and refresh leaderboard holograms immediately |
| `/bw dev [arenaId]` | Toggle Dev/Editor mode (creative, flight, bypasses block protection) |
| `/bw worlds` | List loaded worlds, disk world folders, and clean templates |
| `/bw tp <world>` | Load and teleport to any world folder or template |
| `/bw create <id> <world> <size> <teams...>` | Create a new arena and save it to `arenas.yml` |
| `/bw delete <id>` | Delete an arena from `arenas.yml` |
| `/bw edit <id>` | Enter Dev mode for an arena and teleport to its world |
| `/bw setwait` | Set waiting spawn for the currently edited arena |
| `/bw setspawn <color>` | Set team spawn (with yaw/pitch) |
| `/bw setbed <color>` | Set team bed (aim at bed block or stand on it) |
| `/bw addspawner <base\|diamond\|emerald>` | Add a resource spawner at the block beneath you |
| `/bw clearspawners <base\|diamond\|emerald\|all>` | Clear spawners of the given type |
| `/bw addnpc <shop\|upgrade>` | Spawn and persist a Shop or Upgrades NPC |
| `/bw setlobby` | Save your location as the lobby spawn in `config.yml` |
| `/bw savetemplate [world]` | Save world to `templates/<world>` for crash-safe rollback |
| `/bw info [id]` | Print setup checklist for an arena |
| `/bw reload` | Reload `config.yml` and `arenas.yml` |

---

## Building

Requires **Java 8 (`javac`)** and PaperSpigot 1.8.8 (`patched_1.8.8.jar`):

```bash
./build.sh
```

This compiles the plugin targeting Java 8, packages `dist/BedWars.jar`, and installs it into the server's `plugins/BedWars.jar`.
