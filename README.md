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

- **Shop, Stats, Leaderboards, Scoreboards & Chat**
  - Invulnerable villager NPCs for **Shop** (`Магазин`) and **Upgrades** (`Улучшения`).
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
├── game/
│   ├── GameManager.java            # Countdown, spawner loop, locator, death/respawn & reset
│   └── Messages.java               # Chat formatting, randomized kill/void messages & end summary
├── gui/
│   ├── ArenaSelectorMenu.java      # 54-slot arena selector GUI
│   ├── TeamSelectorMenu.java       # 18-slot team selector GUI
│   └── ShopMenu.java               # Villager shop & upgrades GUI
├── hologram/
│   └── HologramManager.java        # Lobby top holograms & legacy ArmorStand cleanup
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
| `/bw menu` | Open the Arena Selector GUI |
| `/bw team` | Open the Team Selector GUI |
| `/bw leave` | Leave the current arena and return to lobby |
| `/bw pos` | Print current world and exact coordinates (`X Y Z`, `yaw/pitch`) |
| `/bw start` | Force-start the current arena |
| `/bw npc <shop\|upgrade>` | Spawn a Shop or Upgrades villager NPC at your location |
| `/bw cleanstands` | Remove legacy ArmorStands in the current world and refresh leaderboards |
| `/bw toprefresh` | Flush dirty stats to SQLite and refresh leaderboard holograms immediately |

---

## Building

Requires **Java 8 (`javac`)** and PaperSpigot 1.8.8 (`patched_1.8.8.jar`):

```bash
./build.sh
```

This compiles the plugin targeting Java 8, packages `dist/BedWars.jar`, and installs it into the server's `plugins/BedWars.jar`.
