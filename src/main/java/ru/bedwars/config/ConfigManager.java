package ru.bedwars.config;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import ru.bedwars.arena.Arena;
import ru.bedwars.arena.ArenaState;
import ru.bedwars.arena.TeamColor;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ConfigManager {
    private final Plugin plugin;
    private final File configFile;
    private final File arenasFile;

    private YamlConfiguration config;
    private YamlConfiguration arenasConfig;

    private final Set<String> admins = new HashSet<>();

    private String lobbyWorld = "BWLobby";
    private double lobbyX = -0.5;
    private double lobbyY = 179.0;
    private double lobbyZ = 25.5;
    private float lobbyYaw = 0.0f;
    private float lobbyPitch = 0.0f;
    private double lobbyVoidY = 40.0;

    private int defaultMinPlayers = 2;
    private int countdownSeconds = 10;
    private int respawnSeconds = 5;
    private int endLobbyDelaySeconds = 10;
    private double voidY = 30.0;

    private int baseIronIntervalSec = 1;
    private int baseGoldEveryIronTicks = 5;
    private int baseMaxGroundItems = 48;
    private int diamondIntervalSec = 30;
    private int diamondMaxGroundItems = 4;
    private int emeraldIntervalSec = 60;
    private int emeraldMaxGroundItems = 2;

    private int coinsKill = 15;
    private int coinsFinalKill = 25;
    private int coinsBedBreak = 30;
    private int coinsWin = 100;
    private int coinsLoss = -10;

    private int leaderboardRefreshMinutes = 15;

    public ConfigManager(Plugin plugin) {
        this.plugin = plugin;
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        this.configFile = new File(plugin.getDataFolder(), "config.yml");
        this.arenasFile = new File(plugin.getDataFolder(), "arenas.yml");
        loadConfig();
    }

    public void loadConfig() {
        if (!configFile.exists()) {
            createDefaultConfig();
        }
        this.config = YamlConfiguration.loadConfiguration(configFile);

        admins.clear();
        for (String name : config.getStringList("admins")) {
            if (name != null && !name.trim().isEmpty()) {
                admins.add(name.trim().toLowerCase(Locale.ROOT));
            }
        }

        lobbyWorld = config.getString("lobby.world", "BWLobby");
        lobbyX = config.getDouble("lobby.spawn.x", -0.5);
        lobbyY = config.getDouble("lobby.spawn.y", 179.0);
        lobbyZ = config.getDouble("lobby.spawn.z", 25.5);
        lobbyYaw = (float) config.getDouble("lobby.spawn.yaw", 0.0);
        lobbyPitch = (float) config.getDouble("lobby.spawn.pitch", 0.0);
        lobbyVoidY = config.getDouble("lobby.void-y", 40.0);

        defaultMinPlayers = Math.max(2, config.getInt("game.min-players", 2));
        countdownSeconds = Math.max(3, config.getInt("game.countdown-seconds", 10));
        respawnSeconds = Math.max(1, config.getInt("game.respawn-seconds", 5));
        endLobbyDelaySeconds = Math.max(3, config.getInt("game.end-lobby-delay-seconds", 10));
        voidY = config.getDouble("game.void-y", 30.0);

        baseIronIntervalSec = Math.max(1, config.getInt("spawners.base.iron-interval-seconds", 1));
        baseGoldEveryIronTicks = Math.max(1, config.getInt("spawners.base.gold-every-iron-ticks", 5));
        baseMaxGroundItems = Math.max(8, config.getInt("spawners.base.max-ground-items", 48));
        diamondIntervalSec = Math.max(1, config.getInt("spawners.diamond.interval-seconds", 30));
        diamondMaxGroundItems = Math.max(1, config.getInt("spawners.diamond.max-ground-items", 4));
        emeraldIntervalSec = Math.max(1, config.getInt("spawners.emerald.interval-seconds", 60));
        emeraldMaxGroundItems = Math.max(1, config.getInt("spawners.emerald.max-ground-items", 2));

        coinsKill = config.getInt("economy.kill", 15);
        coinsFinalKill = config.getInt("economy.final-kill", 25);
        coinsBedBreak = config.getInt("economy.bed-break", 30);
        coinsWin = config.getInt("economy.win", 100);
        coinsLoss = config.getInt("economy.loss", -10);

        leaderboardRefreshMinutes = Math.max(1, config.getInt("leaderboards.refresh-minutes", 15));
    }

    private void createDefaultConfig() {
        YamlConfiguration def = new YamlConfiguration();
        def.set("admins", Arrays.asList("CheatBreaker", "whoami"));

        def.set("lobby.world", "BWLobby");
        def.set("lobby.spawn.x", -0.5);
        def.set("lobby.spawn.y", 179.0);
        def.set("lobby.spawn.z", 25.5);
        def.set("lobby.spawn.yaw", 0.0);
        def.set("lobby.spawn.pitch", 0.0);
        def.set("lobby.void-y", 40.0);

        def.set("game.min-players", 2);
        def.set("game.countdown-seconds", 10);
        def.set("game.respawn-seconds", 5);
        def.set("game.end-lobby-delay-seconds", 10);
        def.set("game.void-y", 30.0);

        def.set("spawners.base.iron-interval-seconds", 1);
        def.set("spawners.base.gold-every-iron-ticks", 5);
        def.set("spawners.base.max-ground-items", 48);
        def.set("spawners.diamond.interval-seconds", 30);
        def.set("spawners.diamond.max-ground-items", 4);
        def.set("spawners.emerald.interval-seconds", 60);
        def.set("spawners.emerald.max-ground-items", 2);

        def.set("economy.kill", 15);
        def.set("economy.final-kill", 25);
        def.set("economy.bed-break", 30);
        def.set("economy.win", 100);
        def.set("economy.loss", -10);

        def.set("leaderboards.refresh-minutes", 15);

        try {
            def.save(configFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save default config.yml: " + e.getMessage());
        }
    }

    public boolean isAdmin(CommandSender sender) {
        if (sender == null) {
            return false;
        }
        if (!(sender instanceof Player) || sender.isOp()) {
            return true;
        }
        return admins.contains(sender.getName().toLowerCase(Locale.ROOT));
    }

    public Location getLobbySpawnLocation() {
        World world = Bukkit.getWorld(lobbyWorld);
        if (world == null && !Bukkit.getWorlds().isEmpty()) {
            world = Bukkit.getWorlds().get(0);
        }
        if (world == null) {
            return null;
        }
        return new Location(world, lobbyX, lobbyY, lobbyZ, lobbyYaw, lobbyPitch);
    }

    public void setLobbySpawn(Location loc) {
        if (loc == null || loc.getWorld() == null) {
            return;
        }
        this.lobbyWorld = loc.getWorld().getName();
        this.lobbyX = loc.getX();
        this.lobbyY = loc.getY();
        this.lobbyZ = loc.getZ();
        this.lobbyYaw = loc.getYaw();
        this.lobbyPitch = loc.getPitch();

        config.set("lobby.world", lobbyWorld);
        config.set("lobby.spawn.x", lobbyX);
        config.set("lobby.spawn.y", lobbyY);
        config.set("lobby.spawn.z", lobbyZ);
        config.set("lobby.spawn.yaw", (double) lobbyYaw);
        config.set("lobby.spawn.pitch", (double) lobbyPitch);
        try {
            config.save(configFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save config.yml: " + e.getMessage());
        }
    }

    public List<Arena> loadArenas() {
        List<Arena> loaded = new ArrayList<>();
        if (!arenasFile.exists()) {
            createDefaultArenasFile();
        }
        this.arenasConfig = YamlConfiguration.loadConfiguration(arenasFile);
        ConfigurationSection root = arenasConfig.getConfigurationSection("arenas");
        if (root == null) {
            return loaded;
        }

        for (String id : root.getKeys(false)) {
            ConfigurationSection sec = root.getConfigurationSection(id);
            if (sec == null) {
                continue;
            }
            String mapName = sec.getString("map", id);
            String worldName = sec.getString("world", mapName);
            int teamSize = Math.max(1, sec.getInt("team-size", 4));
            int minPlayers = Math.max(2, sec.getInt("min-players", defaultMinPlayers));
            double wx = sec.getDouble("waiting-spawn.x", 0.5);
            double wy = sec.getDouble("waiting-spawn.y", 100.0);
            double wz = sec.getDouble("waiting-spawn.z", 0.5);
            float wyaw = (float) sec.getDouble("waiting-spawn.yaw", 0.0);
            float wpitch = (float) sec.getDouble("waiting-spawn.pitch", 0.0);

            List<TeamColor> teamColors = new ArrayList<>();
            ConfigurationSection teamsSec = sec.getConfigurationSection("teams");
            if (teamsSec != null) {
                for (String teamKey : teamsSec.getKeys(false)) {
                    try {
                        teamColors.add(TeamColor.valueOf(teamKey.toUpperCase(Locale.ROOT)));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
            if (teamColors.isEmpty()) {
                teamColors.add(TeamColor.GREEN);
                teamColors.add(TeamColor.BLUE);
            }

            String defaultMode = "Team (" + teamSize + "x" + teamColors.size() + ")";
            String modeName = sec.getString("mode", defaultMode);

            Arena arena = new Arena(
                    id, mapName, worldName, wx, wy, wz, modeName,
                    teamSize, teamColors.size(), minPlayers, ArenaState.WAITING,
                    teamColors.toArray(new TeamColor[0])
            );
            arena.setWaitingSpawn(wx, wy, wz, wyaw, wpitch);

            if (teamsSec != null) {
                for (TeamColor color : teamColors) {
                    ConfigurationSection tSec = teamsSec.getConfigurationSection(color.name());
                    if (tSec == null) {
                        continue;
                    }
                    if (tSec.isConfigurationSection("spawn")) {
                        arena.setTeamSpawnCoords(color, readCoords(tSec.getConfigurationSection("spawn")));
                    }
                    if (tSec.isConfigurationSection("bed")) {
                        arena.setTeamBedCoords(color, readCoords(tSec.getConfigurationSection("bed")));
                    }
                }
            }

            for (Arena.Coords c : readCoordsList(sec, "spawners.base")) {
                arena.addBaseSpawnerCoords(c);
            }
            for (Arena.Coords c : readCoordsList(sec, "spawners.diamond")) {
                arena.addDiamondSpawnerCoords(c);
            }
            for (Arena.Coords c : readCoordsList(sec, "spawners.emerald")) {
                arena.addEmeraldSpawnerCoords(c);
            }
            for (Arena.Coords c : readCoordsList(sec, "npcs.shop")) {
                arena.addShopNpcCoords(c);
            }
            for (Arena.Coords c : readCoordsList(sec, "npcs.upgrade")) {
                arena.addUpgradeNpcCoords(c);
            }

            loaded.add(arena);
        }
        return loaded;
    }

    public void saveArenas(Collection<Arena> arenas) {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Arena arena : arenas) {
            String base = "arenas." + arena.getId();
            cfg.set(base + ".map", arena.getMapName());
            cfg.set(base + ".world", arena.getWorldName());
            cfg.set(base + ".mode", arena.getModeName());
            cfg.set(base + ".team-size", arena.getTeamSize());
            cfg.set(base + ".min-players", arena.getMinPlayersToStart());
            cfg.set(base + ".waiting-spawn.x", arena.getDefaultSpawnX());
            cfg.set(base + ".waiting-spawn.y", arena.getDefaultSpawnY());
            cfg.set(base + ".waiting-spawn.z", arena.getDefaultSpawnZ());
            cfg.set(base + ".waiting-spawn.yaw", (double) arena.getDefaultSpawnYaw());
            cfg.set(base + ".waiting-spawn.pitch", (double) arena.getDefaultSpawnPitch());

            for (TeamColor color : arena.getTeamColors()) {
                String tBase = base + ".teams." + color.name();
                cfg.createSection(tBase);
                Arena.Coords spawn = arena.getTeamSpawnCoords(color);
                if (spawn != null) {
                    writeCoords(cfg, tBase + ".spawn", spawn, true);
                }
                Arena.Coords bed = arena.getTeamBedCoords(color);
                if (bed != null) {
                    writeCoords(cfg, tBase + ".bed", bed, false);
                }
            }

            writeCoordsList(cfg, base + ".spawners.base", arena.getBaseSpawnerCoords(), false);
            writeCoordsList(cfg, base + ".spawners.diamond", arena.getDiamondSpawnerCoords(), false);
            writeCoordsList(cfg, base + ".spawners.emerald", arena.getEmeraldSpawnerCoords(), false);
            writeCoordsList(cfg, base + ".npcs.shop", arena.getShopNpcCoords(), true);
            writeCoordsList(cfg, base + ".npcs.upgrade", arena.getUpgradeNpcCoords(), true);
        }
        this.arenasConfig = cfg;
        try {
            cfg.save(arenasFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save arenas.yml: " + e.getMessage());
        }
    }

    private void createDefaultArenasFile() {
        Arena farmland = new Arena(
                "BW-1", "Farmland", "Farmland",
                33600.5, 99.5, 33600.5,
                "Team (4x2)", 4, 2, defaultMinPlayers,
                ArenaState.WAITING, TeamColor.GREEN, TeamColor.BLUE
        );
        farmland.setTeamBedCoords(TeamColor.GREEN, new Arena.Coords(33559, 60, 33604, 0, 0));
        farmland.setTeamSpawnCoords(TeamColor.GREEN, new Arena.Coords(33561.5, 60.0, 33598.5, 0, 0));
        farmland.setTeamBedCoords(TeamColor.BLUE, new Arena.Coords(33641, 60, 33596, 0, 0));
        farmland.setTeamSpawnCoords(TeamColor.BLUE, new Arena.Coords(33640.5, 60.0, 33599.5, 0, 0));
        farmland.addBaseSpawnerCoords(new Arena.Coords(33640, 59, 33602, 0, 0));
        saveArenas(Arrays.asList(farmland));
    }

    private static Arena.Coords readCoords(ConfigurationSection sec) {
        return new Arena.Coords(
                sec.getDouble("x", 0.0),
                sec.getDouble("y", 64.0),
                sec.getDouble("z", 0.0),
                (float) sec.getDouble("yaw", 0.0),
                (float) sec.getDouble("pitch", 0.0)
        );
    }

    private static List<Arena.Coords> readCoordsList(ConfigurationSection sec, String path) {
        List<Arena.Coords> list = new ArrayList<>();
        for (String raw : sec.getStringList(path)) {
            Arena.Coords parsed = Arena.Coords.parse(raw);
            if (parsed != null) {
                list.add(parsed);
            }
        }
        return list;
    }

    private static void writeCoords(YamlConfiguration cfg, String path, Arena.Coords c, boolean withRotation) {
        cfg.set(path + ".x", c.x);
        cfg.set(path + ".y", c.y);
        cfg.set(path + ".z", c.z);
        if (withRotation) {
            cfg.set(path + ".yaw", (double) c.yaw);
            cfg.set(path + ".pitch", (double) c.pitch);
        }
    }

    private static void writeCoordsList(YamlConfiguration cfg, String path, List<Arena.Coords> coords, boolean withRotation) {
        List<String> serialized = new ArrayList<>(coords.size());
        for (Arena.Coords c : coords) {
            serialized.add(c.serialize(withRotation));
        }
        cfg.set(path, serialized);
    }

    public String getLobbyWorld() { return lobbyWorld; }
    public double getLobbyVoidY() { return lobbyVoidY; }
    public int getDefaultMinPlayers() { return defaultMinPlayers; }
    public int getCountdownSeconds() { return countdownSeconds; }
    public int getRespawnSeconds() { return respawnSeconds; }
    public int getEndLobbyDelaySeconds() { return endLobbyDelaySeconds; }
    public double getVoidY() { return voidY; }
    public int getBaseIronIntervalSec() { return baseIronIntervalSec; }
    public int getBaseGoldEveryIronTicks() { return baseGoldEveryIronTicks; }
    public int getBaseMaxGroundItems() { return baseMaxGroundItems; }
    public int getDiamondIntervalSec() { return diamondIntervalSec; }
    public int getDiamondMaxGroundItems() { return diamondMaxGroundItems; }
    public int getEmeraldIntervalSec() { return emeraldIntervalSec; }
    public int getEmeraldMaxGroundItems() { return emeraldMaxGroundItems; }
    public int getCoinsKill() { return coinsKill; }
    public int getCoinsFinalKill() { return coinsFinalKill; }
    public int getCoinsBedBreak() { return coinsBedBreak; }
    public int getCoinsWin() { return coinsWin; }
    public int getCoinsLoss() { return coinsLoss; }
    public int getLeaderboardRefreshMinutes() { return leaderboardRefreshMinutes; }
}
