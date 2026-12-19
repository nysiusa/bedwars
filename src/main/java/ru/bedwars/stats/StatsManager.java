package ru.bedwars.stats;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.ToIntFunction;

public class StatsManager {
    public static final int COINS_KILL = 15;
    public static final int COINS_FINAL_KILL = 25;
    public static final int COINS_BED_BREAK = 30;
    public static final int COINS_WIN = 100;
    public static final int COINS_LOSS = -10;
    private static final long AUTO_SAVE_INTERVAL_TICKS = 20L * 60L;

    private final Plugin plugin;
    private final File dbFile;
    private final Map<UUID, PlayerStats> statsMap = new ConcurrentHashMap<>();
    private final Set<UUID> dirtyPlayers = ConcurrentHashMap.newKeySet();
    private final Object dbLock = new Object();
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final Thread shutdownHook;
    private Connection connection;
    private BukkitTask autoSaveTask;

    public StatsManager(Plugin plugin) {
        this.plugin = plugin;
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        this.dbFile = new File(plugin.getDataFolder(), "bedwars.db");
        initDatabase();
        migrateLegacyYamlIfPresent();
        loadAll();

        this.shutdownHook = new Thread(this::close, "BedWars-Stats-ShutdownHook");
        Runtime.getRuntime().addShutdownHook(this.shutdownHook);
    }

    public void startAutoSaveTask() {
        stopAutoSaveTask();
        this.autoSaveTask = Bukkit.getScheduler().runTaskTimer(plugin, this::flushDirtyAsync,
                AUTO_SAVE_INTERVAL_TICKS, AUTO_SAVE_INTERVAL_TICKS);
    }

    public void stopAutoSaveTask() {
        if (this.autoSaveTask != null) {
            this.autoSaveTask.cancel();
            this.autoSaveTask = null;
        }
    }

    private void initDatabase() {
        try {
            Class.forName("org.sqlite.JDBC");
            this.connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA journal_mode=WAL");
                st.execute("PRAGMA synchronous=NORMAL");
                st.execute("PRAGMA busy_timeout=5000");
                st.executeUpdate(
                        "CREATE TABLE IF NOT EXISTS player_stats (" +
                                "uuid TEXT PRIMARY KEY," +
                                "name TEXT NOT NULL," +
                                "coins INTEGER NOT NULL DEFAULT 0," +
                                "wins INTEGER NOT NULL DEFAULT 0," +
                                "kills INTEGER NOT NULL DEFAULT 0," +
                                "deaths INTEGER NOT NULL DEFAULT 0," +
                                "games INTEGER NOT NULL DEFAULT 0," +
                                "beds_broken INTEGER NOT NULL DEFAULT 0" +
                                ")"
                );
                st.executeUpdate(
                        "CREATE TABLE IF NOT EXISTS player_kits (" +
                                "uuid TEXT PRIMARY KEY," +
                                "selected_kit TEXT NOT NULL DEFAULT ''," +
                                "owned_kits TEXT NOT NULL DEFAULT ''" +
                                ")"
                );
            }
        } catch (Exception e) {
            plugin.getLogger().severe("Failed to initialize SQLite database: " + e.getMessage());
        }
    }

    private void migrateLegacyYamlIfPresent() {
        File legacyYaml = new File(plugin.getDataFolder(), "stats.yml");
        if (!legacyYaml.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(legacyYaml);
        ConfigurationSection players = cfg.getConfigurationSection("players");
        if (players != null) {
            for (String key : players.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    ConfigurationSection sec = players.getConfigurationSection(key);
                    if (sec != null) {
                        statsMap.put(uuid, new PlayerStats(
                                sec.getString("name", "Player"),
                                sec.getInt("coins", 0),
                                sec.getInt("wins", 0),
                                sec.getInt("kills", 0),
                                sec.getInt("deaths", 0),
                                sec.getInt("games", 0),
                                sec.getInt("bedsBroken", 0)
                        ));
                        dirtyPlayers.add(uuid);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
            flushDirtySync();
        }
        legacyYaml.renameTo(new File(plugin.getDataFolder(), "stats.yml.migrated"));
    }

    private void loadAll() {
        if (connection == null) {
            return;
        }
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT uuid, name, coins, wins, kills, deaths, games, beds_broken FROM player_stats")) {
            while (rs.next()) {
                try {
                    UUID uuid = UUID.fromString(rs.getString("uuid"));
                    statsMap.put(uuid, new PlayerStats(
                            rs.getString("name"),
                            rs.getInt("coins"),
                            rs.getInt("wins"),
                            rs.getInt("kills"),
                            rs.getInt("deaths"),
                            rs.getInt("games"),
                            rs.getInt("beds_broken")
                    ));
                } catch (IllegalArgumentException ignored) {
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("Failed to load stats from SQLite: " + e.getMessage());
        }
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT uuid, selected_kit, owned_kits FROM player_kits")) {
            while (rs.next()) {
                try {
                    UUID uuid = UUID.fromString(rs.getString("uuid"));
                    PlayerStats stats = statsMap.get(uuid);
                    if (stats != null) {
                        stats.setSelectedKit(rs.getString("selected_kit"));
                        stats.setOwnedKitsFromCsv(rs.getString("owned_kits"));
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("Failed to load kits from SQLite: " + e.getMessage());
        }
    }

    public PlayerStats get(UUID uuid) {
        return statsMap.computeIfAbsent(uuid, k -> {
            dirtyPlayers.add(k);
            return new PlayerStats();
        });
    }

    public void markDirty(UUID uuid) {
        dirtyPlayers.add(uuid);
    }

    public void updateName(UUID uuid, String name) {
        boolean isNew = !statsMap.containsKey(uuid);
        PlayerStats stats = get(uuid);
        if (isNew || !name.equals(stats.getName())) {
            stats.setName(name);
            dirtyPlayers.add(uuid);
        }
    }

    public void flushPlayerIfDirtyAsync(UUID uuid) {
        if (!dirtyPlayers.remove(uuid)) {
            return;
        }
        PlayerStats s = statsMap.get(uuid);
        if (s == null) {
            return;
        }
        Map<UUID, PlayerStats> single = Collections.singletonMap(uuid, copyOf(s));
        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> writeSnapshot(single));
        } else {
            writeSnapshot(single);
        }
    }

    public void flushDirtyAsync() {
        Map<UUID, PlayerStats> snapshot = takeDirtySnapshot();
        if (snapshot.isEmpty()) {
            return;
        }
        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> writeSnapshot(snapshot));
        } else {
            writeSnapshot(snapshot);
        }
    }

    public void flushDirtySync() {
        Map<UUID, PlayerStats> snapshot = takeDirtySnapshot();
        if (!snapshot.isEmpty()) {
            writeSnapshot(snapshot);
        }
    }

    private Map<UUID, PlayerStats> takeDirtySnapshot() {
        Map<UUID, PlayerStats> snapshot = new HashMap<>();
        if (dirtyPlayers.isEmpty()) {
            return snapshot;
        }
        List<UUID> keys = new ArrayList<>(dirtyPlayers);
        dirtyPlayers.removeAll(keys);
        for (UUID uuid : keys) {
            PlayerStats s = statsMap.get(uuid);
            if (s != null) {
                snapshot.put(uuid, copyOf(s));
            }
        }
        return snapshot;
    }

    private static PlayerStats copyOf(PlayerStats s) {
        PlayerStats copy = new PlayerStats(
                s.getName(), s.getCoins(), s.getWins(), s.getKills(),
                s.getDeaths(), s.getGames(), s.getBedsBroken()
        );
        copy.setSelectedKit(s.getSelectedKit());
        copy.setOwnedKitsFromCsv(s.getOwnedKitsCsv());
        return copy;
    }

    private void writeSnapshot(Map<UUID, PlayerStats> snapshot) {
        synchronized (dbLock) {
            if (connection == null || snapshot.isEmpty()) {
                return;
            }
            String statsSql = "INSERT OR REPLACE INTO player_stats (uuid, name, coins, wins, kills, deaths, games, beds_broken) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
            String kitsSql = "INSERT OR REPLACE INTO player_kits (uuid, selected_kit, owned_kits) VALUES (?, ?, ?)";
            try {
                connection.setAutoCommit(false);
                try (PreparedStatement ps = connection.prepareStatement(statsSql);
                     PreparedStatement ks = connection.prepareStatement(kitsSql)) {
                    for (Map.Entry<UUID, PlayerStats> entry : snapshot.entrySet()) {
                        PlayerStats s = entry.getValue();
                        String uuidStr = entry.getKey().toString();
                        ps.setString(1, uuidStr);
                        ps.setString(2, s.getName());
                        ps.setInt(3, s.getCoins());
                        ps.setInt(4, s.getWins());
                        ps.setInt(5, s.getKills());
                        ps.setInt(6, s.getDeaths());
                        ps.setInt(7, s.getGames());
                        ps.setInt(8, s.getBedsBroken());
                        ps.addBatch();

                        ks.setString(1, uuidStr);
                        ks.setString(2, s.getSelectedKit());
                        ks.setString(3, s.getOwnedKitsCsv());
                        ks.addBatch();
                    }
                    ps.executeBatch();
                    ks.executeBatch();
                }
                connection.commit();
            } catch (SQLException e) {
                plugin.getLogger().warning("Failed to save SQLite stats: " + e.getMessage());
                dirtyPlayers.addAll(snapshot.keySet());
            } finally {
                try {
                    connection.setAutoCommit(true);
                } catch (SQLException ignored) {
                }
            }
        }
    }

    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        stopAutoSaveTask();
        flushDirtySync();
        synchronized (dbLock) {
            if (connection != null) {
                try {
                    connection.close();
                } catch (SQLException ignored) {
                }
                connection = null;
            }
        }
        try {
            if (Thread.currentThread() != shutdownHook) {
                Runtime.getRuntime().removeShutdownHook(shutdownHook);
            }
        } catch (IllegalStateException ignored) {
        }
    }

    public List<PlayerStats> getTopByKills(int limit) {
        return getTopBy(PlayerStats::getKills, limit);
    }

    public List<PlayerStats> getTopByWins(int limit) {
        return getTopBy(PlayerStats::getWins, limit);
    }

    public List<PlayerStats> getTopByBeds(int limit) {
        return getTopBy(PlayerStats::getBedsBroken, limit);
    }

    private List<PlayerStats> getTopBy(ToIntFunction<PlayerStats> metric, int limit) {
        List<PlayerStats> list = new ArrayList<>(statsMap.values());
        list.sort(Comparator.comparingInt(metric).reversed().thenComparing(PlayerStats::getName));
        if (list.size() > limit) {
            return new ArrayList<>(list.subList(0, limit));
        }
        return list;
    }
}
