package ru.bedwars.arena;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ArenaManager {
    private final Map<String, Arena> arenas = new LinkedHashMap<>();
    private final Map<UUID, Arena> playerArenas = new java.util.HashMap<>();

    public ArenaManager() {
        registerDemoArenas();
    }

    private void registerDemoArenas() {
        // Реальная загруженная карта Farmland + демо-арены для отображения списка.
        addArena(new Arena("BW-1", "Farmland", "Farmland", 33600.5, 99.5, 33600.5, "Team (4x4)", 4, 2,
                ArenaState.WAITING, TeamColor.GREEN, TeamColor.BLUE));
        addArena(new Arena("BW-2", "Lighthouse", "Solo (1x8)", 1, 8, ArenaState.WAITING));
        addArena(new Arena("BW-3", "Speedway", "Doubles (2x8)", 2, 8, ArenaState.WAITING));
        addArena(new Arena("BW-4", "Orchestra", "Team (4x4)", 4, 4, ArenaState.WAITING));
        addArena(new Arena("BW-5", "Pernicious", "Solo (1x8)", 1, 8, ArenaState.WAITING));
        addArena(new Arena("BW-6", "Solace", "Doubles (2x8)", 2, 8, ArenaState.WAITING));
        addArena(new Arena("BW-7", "Chained", "Team (3x4)", 3, 4, ArenaState.WAITING));
        addArena(new Arena("BW-8", "Swashbuckle", "Team (3x4)", 3, 4, ArenaState.WAITING));
        addArena(new Arena("BW-9", "Aquarium", "Team (4x4)", 4, 4, ArenaState.INGAME));
        addArena(new Arena("BW-10", "Dreamgrove", "Team (4x4)", 4, 4, ArenaState.INGAME));
        addArena(new Arena("BW-11", "Invasion", "Team (4x4)", 4, 4, ArenaState.INGAME));
    }

    public void addArena(Arena arena) {
        arenas.put(arena.getId(), arena);
    }

    public Arena getArena(String id) {
        return arenas.get(id);
    }

    public Collection<Arena> getArenas() {
        return Collections.unmodifiableCollection(arenas.values());
    }

    public List<Arena> getSortedArenasForMenu() {
        List<Arena> waiting = new ArrayList<>();
        List<Arena> other = new ArrayList<>();
        for (Arena arena : arenas.values()) {
            if (arena.getState().isJoinable()) {
                waiting.add(arena);
            } else {
                other.add(arena);
            }
        }
        waiting.addAll(other);
        return waiting;
    }

    public Arena findQuickJoinArena() {
        Arena best = null;
        for (Arena arena : arenas.values()) {
            if (!arena.getState().isJoinable() || arena.isFull()) {
                continue;
            }
            if (best == null || arena.getOnlineCount() > best.getOnlineCount()) {
                best = arena;
            }
        }
        return best;
    }

    public Arena getPlayerArena(UUID uuid) {
        return playerArenas.get(uuid);
    }

    public void clearPlayerArena(UUID uuid) {
        playerArenas.remove(uuid);
    }

    public boolean joinArena(Player player, Arena arena) {
        if (arena == null || !arena.getState().isJoinable() || arena.isFull()) {
            return false;
        }
        leaveArena(player);
        if (!arena.addPlayer(player)) {
            return false;
        }
        playerArenas.put(player.getUniqueId(), arena);
        teleportToArenaWorld(player, arena);
        return true;
    }

    public static Location getLobbySpawnLocation() {
        World lobby = Bukkit.getWorlds().get(0);
        if (lobby == null) {
            return null;
        }
        return new Location(lobby, -0.5, 179.0, 25.5);
    }

    public void leaveArena(Player player) {
        UUID uuid = player.getUniqueId();
        Arena current = playerArenas.remove(uuid);
        if (current != null) {
            current.removePlayer(uuid);
            player.getInventory().clear();
            player.getInventory().setArmorContents(null);
            player.getEnderChest().clear();
            player.setLevel(0);
            player.setExp(0.0f);
            player.setPlayerListName(player.getName());
            Location lobbySpawn = getLobbySpawnLocation();
            if (lobbySpawn != null && !player.getWorld().equals(lobbySpawn.getWorld())) {
                player.setFallDistance(0.0f);
                player.teleport(lobbySpawn);
                player.setFallDistance(0.0f);
            }
            if (player.getGameMode() != GameMode.CREATIVE) {
                player.setAllowFlight(false);
                player.setFlying(false);
            }
        }
    }

    public void ensureArenaPointsLoaded(Arena arena, World world) {
        if (!"Farmland".equalsIgnoreCase(arena.getWorldName()) || world == null) {
            return;
        }
        if (!arena.getSpawners().isEmpty()) {
            return;
        }
        // Координаты Farmland от пользователя:
        arena.setTeamBed(TeamColor.GREEN, new Location(world, 33559, 60, 33604));
        arena.setTeamSpawn(TeamColor.GREEN, new Location(world, 33561.5, 60.0, 33598.5));

        arena.setTeamBed(TeamColor.BLUE, new Location(world, 33641, 60, 33596));
        arena.setTeamSpawn(TeamColor.BLUE, new Location(world, 33640.5, 60.0, 33599.5));

        arena.addSpawner(new Location(world, 33640, 59, 33602));
    }

    public World getOrLoadArenaWorld(Arena arena) {
        String worldName = arena.getWorldName();
        World world = Bukkit.getWorld(worldName);
        if (world != null) {
            return world;
        }
        File worldFolder = new File(Bukkit.getWorldContainer(), worldName);
        if (!worldFolder.exists() || !new File(worldFolder, "level.dat").exists()) {
            return null;
        }
        WorldCreator creator = new WorldCreator(worldName);
        creator.generator(new VoidChunkGenerator());
        creator.generateStructures(false);
        world = Bukkit.createWorld(creator);
        if (world != null) {
            world.setAutoSave(false);
            world.setGameRuleValue("doMobSpawning", "false");
            world.setGameRuleValue("doDaylightCycle", "false");
            world.setTime(6000L);
        }
        return world;
    }

    private void teleportToArenaWorld(Player player, Arena arena) {
        World world = getOrLoadArenaWorld(arena);
        if (world == null) {
            player.sendMessage("§eМир §f" + arena.getWorldName() + " §eещё не добавлен на сервер (демо-арена).");
            return;
        }
        Location target = new Location(world, arena.getDefaultSpawnX(), arena.getDefaultSpawnY(), arena.getDefaultSpawnZ());
        player.setFallDistance(0.0f);
        player.teleport(target);
        player.setFallDistance(0.0f);
        player.setAllowFlight(true);
        player.setFlying(true);
        player.sendMessage("§7Режим осмотра карты: полёт включён. Используй §f/bw pos §7для просмотра координат.");
    }
}
