package ru.bedwars.arena;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import ru.bedwars.config.ConfigManager;
import ru.bedwars.game.GameManager;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

public class ArenaManager {
    private static ConfigManager staticConfigManager;

    private final ConfigManager configManager;
    private final Map<String, Arena> arenas = new LinkedHashMap<>();
    private final Map<UUID, Arena> playerArenas = new java.util.HashMap<>();

    public ArenaManager(ConfigManager configManager) {
        this.configManager = configManager;
        staticConfigManager = configManager;
        reloadArenas();
    }

    public void reloadArenas() {
        for (Arena existing : arenas.values()) {
            existing.cancelTask();
        }
        arenas.clear();
        for (Arena arena : configManager.loadArenas()) {
            arenas.put(arena.getId(), arena);
        }
    }

    public void saveArenas() {
        configManager.saveArenas(arenas.values());
    }

    public void addArena(Arena arena) {
        arenas.put(arena.getId(), arena);
    }

    public Arena removeArena(String id) {
        if (id == null) {
            return null;
        }
        Arena removed = arenas.remove(id);
        if (removed != null) {
            removed.cancelTask();
            for (UUID uuid : new ArrayList<>(removed.getPlayers())) {
                clearPlayerArena(uuid);
                Player p = Bukkit.getPlayer(uuid);
                if (p != null && p.isOnline()) {
                    GameManager.exitGhostMode(p);
                    Location lobby = getLobbySpawnLocation();
                    if (lobby != null) {
                        GameManager.safeTeleport(p, lobby);
                    }
                    ru.bedwars.listener.LobbyListener.giveLobbyItems(p);
                }
            }
            saveArenas();
        }
        return removed;
    }

    public Arena getArena(String id) {
        if (id == null) {
            return null;
        }
        Arena direct = arenas.get(id);
        if (direct != null) {
            return direct;
        }
        for (Arena arena : arenas.values()) {
            if (arena.getId().equalsIgnoreCase(id)) {
                return arena;
            }
        }
        return null;
    }

    public Arena getArenaByWorld(String worldName) {
        if (worldName == null) {
            return null;
        }
        for (Arena arena : arenas.values()) {
            if (arena.getWorldName().equalsIgnoreCase(worldName)) {
                return arena;
            }
        }
        return null;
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
        return findQuickJoinArena(null);
    }

    public Arena findQuickJoinArena(String modeFilter) {
        Arena best = null;
        for (Arena arena : arenas.values()) {
            if (!arena.getState().isJoinable() || arena.isFull()) {
                continue;
            }
            if (modeFilter != null && !modeFilter.trim().isEmpty() && !arena.matchesMode(modeFilter)) {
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

    public boolean joinAsSpectator(Player player, Arena arena, Location targetLoc) {
        if (arena == null) {
            return false;
        }
        leaveArena(player);
        World world = getOrLoadArenaWorld(arena);
        if (world == null) {
            return false;
        }
        if (!arena.addSpectatorDirect(player)) {
            return false;
        }
        playerArenas.put(player.getUniqueId(), arena);
        Location dest = targetLoc != null ? targetLoc
                : new Location(world, arena.getDefaultSpawnX(), arena.getDefaultSpawnY(), arena.getDefaultSpawnZ(),
                        arena.getDefaultSpawnYaw(), arena.getDefaultSpawnPitch());
        GameManager.safeTeleport(player, dest);
        return true;
    }

    public static Location getLobbySpawnLocation() {
        if (staticConfigManager != null) {
            return staticConfigManager.getLobbySpawnLocation();
        }
        World lobby = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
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
            GameManager.exitGhostMode(player);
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
        if (arena == null || world == null) {
            return;
        }
        boolean needsBind = arena.getSpawners().isEmpty()
                && arena.getDiamondSpawners().isEmpty()
                && arena.getEmeraldSpawners().isEmpty();
        if (!needsBind && !arena.getSpawners().isEmpty()) {
            Location first = arena.getSpawners().get(0);
            if (first != null && world.equals(first.getWorld())) {
                return;
            }
            needsBind = true;
        }
        if (needsBind) {
            arena.bindWorld(world);
        }
    }

    public List<String> listAvailableWorlds() {
        Set<String> names = new LinkedHashSet<>();
        for (World w : Bukkit.getWorlds()) {
            names.add(w.getName());
        }
        File container = Bukkit.getWorldContainer();
        addWorldDirs(container, names);
        File templatesRoot = new File(container, "templates");
        addWorldDirs(templatesRoot, names);
        List<String> sorted = new ArrayList<>(names);
        sorted.sort(String.CASE_INSENSITIVE_ORDER);
        return sorted;
    }

    private void addWorldDirs(File root, Set<String> out) {
        if (root == null || !root.isDirectory()) {
            return;
        }
        File[] children = root.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (child.isDirectory() && new File(child, "level.dat").isFile()) {
                out.add(child.getName());
            }
        }
    }

    public World loadOrGetWorldForAdmin(String worldName) {
        if (worldName == null || worldName.trim().isEmpty()) {
            return null;
        }
        World loaded = Bukkit.getWorld(worldName);
        if (loaded != null) {
            return loaded;
        }
        File worldFolder = new File(Bukkit.getWorldContainer(), worldName);
        if ((!worldFolder.exists() || !new File(worldFolder, "level.dat").isFile()) && hasTemplate(worldName)) {
            try {
                copyWorldRecursively(getTemplateFolder(worldName), worldFolder);
            } catch (IOException e) {
                Bukkit.getLogger().warning("[BedWars] Failed to copy template for admin world " + worldName + ": " + e.getMessage());
                return null;
            }
        }
        if (!worldFolder.exists() || !new File(worldFolder, "level.dat").isFile()) {
            return null;
        }
        WorldCreator creator = new WorldCreator(worldName);
        if (!worldName.equalsIgnoreCase(configManager.getLobbyWorld())) {
            creator.generator(new VoidChunkGenerator());
            creator.generateStructures(false);
        }
        World world = Bukkit.createWorld(creator);
        if (world != null) {
            configureArenaWorld(world);
        }
        return world;
    }

    public boolean saveWorldAsTemplate(String worldName) {
        if (worldName == null || worldName.trim().isEmpty()) {
            return false;
        }
        World world = Bukkit.getWorld(worldName);
        if (world != null) {
            world.save();
        }
        File sourceFolder = new File(Bukkit.getWorldContainer(), worldName);
        if (!sourceFolder.isDirectory() || !new File(sourceFolder, "level.dat").isFile()) {
            return false;
        }
        File targetFolder = getTemplateFolder(worldName);
        try {
            deleteRecursively(targetFolder);
            copyWorldRecursively(sourceFolder, targetFolder);
            return true;
        } catch (IOException e) {
            Bukkit.getLogger().warning("[BedWars] Failed to save template for " + worldName + ": " + e.getMessage());
            return false;
        }
    }

    public File getTemplateFolder(String worldName) {
        File templatesRoot = new File(Bukkit.getWorldContainer(), "templates");
        return new File(templatesRoot, worldName);
    }

    public boolean hasTemplate(String worldName) {
        File tpl = getTemplateFolder(worldName);
        return tpl.isDirectory() && new File(tpl, "level.dat").isFile();
    }

    public void restoreAllArenaTemplatesOnStartup(Logger logger) {
        Set<String> restored = new LinkedHashSet<>();
        for (Arena arena : arenas.values()) {
            String worldName = arena.getWorldName();
            String key = worldName.toLowerCase(Locale.ROOT);
            if (restored.contains(key)) {
                continue;
            }
            if (hasTemplate(worldName)) {
                restored.add(key);
                boolean ok = restoreWorldFromTemplate(arena);
                if (logger != null) {
                    if (ok) {
                        logger.info("Restored clean arena template for world: " + worldName);
                    } else {
                        logger.warning("Failed to restore template for world: " + worldName);
                    }
                }
            }
        }
    }

    public boolean restoreWorldFromTemplate(Arena arena) {
        String worldName = arena.getWorldName();
        File templateFolder = getTemplateFolder(worldName);
        if (!templateFolder.isDirectory() || !new File(templateFolder, "level.dat").isFile()) {
            return false;
        }

        World loaded = Bukkit.getWorld(worldName);
        if (loaded != null) {
            Location lobbySpawn = getLobbySpawnLocation();
            for (Player p : new ArrayList<>(loaded.getPlayers())) {
                if (lobbySpawn != null) {
                    p.setFallDistance(0.0f);
                    p.teleport(lobbySpawn);
                    p.setFallDistance(0.0f);
                }
            }
            if (!Bukkit.unloadWorld(loaded, false)) {
                return false;
            }
        }

        arena.clearWorldPoints();
        File targetFolder = new File(Bukkit.getWorldContainer(), worldName);
        try {
            deleteRecursively(targetFolder);
            copyWorldRecursively(templateFolder, targetFolder);
            return true;
        } catch (IOException e) {
            Bukkit.getLogger().warning("[BedWars] Template restore failed for " + worldName + ": " + e.getMessage());
            return false;
        }
    }

    public void unloadArenaWorldsWithoutSaving() {
        Location lobbySpawn = getLobbySpawnLocation();
        for (Arena arena : arenas.values()) {
            World world = Bukkit.getWorld(arena.getWorldName());
            if (world == null) {
                continue;
            }
            if (lobbySpawn != null && world.equals(lobbySpawn.getWorld())) {
                continue;
            }
            for (Player p : new ArrayList<>(world.getPlayers())) {
                if (lobbySpawn != null) {
                    p.setFallDistance(0.0f);
                    p.teleport(lobbySpawn);
                    p.setFallDistance(0.0f);
                }
            }
            Bukkit.unloadWorld(world, false);
        }
    }

    public World getOrLoadArenaWorld(Arena arena) {
        String worldName = arena.getWorldName();
        World world = Bukkit.getWorld(worldName);
        if (world != null) {
            return world;
        }
        File worldFolder = new File(Bukkit.getWorldContainer(), worldName);
        if ((!worldFolder.exists() || !new File(worldFolder, "level.dat").exists()) && hasTemplate(worldName)) {
            restoreWorldFromTemplate(arena);
        }
        if (!worldFolder.exists() || !new File(worldFolder, "level.dat").exists()) {
            return null;
        }
        WorldCreator creator = new WorldCreator(worldName);
        creator.generator(new VoidChunkGenerator());
        creator.generateStructures(false);
        world = Bukkit.createWorld(creator);
        if (world != null) {
            configureArenaWorld(world);
        }
        return world;
    }

    private void configureArenaWorld(World world) {
        world.setAutoSave(false);
        world.setDifficulty(Difficulty.PEACEFUL);
        world.setStorm(false);
        world.setThundering(false);
        world.setWeatherDuration(Integer.MAX_VALUE);
        world.setThunderDuration(Integer.MAX_VALUE);
        world.setGameRuleValue("doMobSpawning", "false");
        world.setGameRuleValue("doDaylightCycle", "false");
        world.setGameRuleValue("mobGriefing", "false");
        world.setGameRuleValue("doFireTick", "false");
        world.setTime(6000L);
    }

    private void teleportToArenaWorld(Player player, Arena arena) {
        World world = getOrLoadArenaWorld(arena);
        if (world == null) {
            player.sendMessage("§eМир §f" + arena.getWorldName() + " §eещё не добавлен на сервер.");
            return;
        }
        Location target = new Location(world, arena.getDefaultSpawnX(), arena.getDefaultSpawnY(), arena.getDefaultSpawnZ(),
                arena.getDefaultSpawnYaw(), arena.getDefaultSpawnPitch());
        player.setFallDistance(0.0f);
        player.teleport(target);
        player.setFallDistance(0.0f);
        player.setAllowFlight(true);
        player.setFlying(true);
    }

    private static void deleteRecursively(File file) throws IOException {
        if (file == null || !file.exists()) {
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        if (!file.delete()) {
            throw new IOException("Could not delete " + file.getAbsolutePath());
        }
    }

    private static void copyWorldRecursively(File source, File target) throws IOException {
        if (source.isDirectory()) {
            if (!target.exists() && !target.mkdirs()) {
                throw new IOException("Could not create directory " + target.getAbsolutePath());
            }
            File[] children = source.listFiles();
            if (children != null) {
                for (File child : children) {
                    String name = child.getName();
                    if ("uid.dat".equalsIgnoreCase(name) || "session.lock".equalsIgnoreCase(name)) {
                        continue;
                    }
                    copyWorldRecursively(child, new File(target, name));
                }
            }
        } else {
            Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
