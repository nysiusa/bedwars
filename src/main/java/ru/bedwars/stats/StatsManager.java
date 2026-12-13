package ru.bedwars.stats;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class StatsManager {
    public static final int COINS_KILL = 15;
    public static final int COINS_FINAL_KILL = 25;
    public static final int COINS_BED_BREAK = 30;
    public static final int COINS_WIN = 100;
    public static final int COINS_LOSS = -10;

    private final Plugin plugin;
    private final File file;
    private final Map<UUID, PlayerStats> statsMap = new ConcurrentHashMap<>();

    public StatsManager(Plugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "stats.yml");
        load();
    }

    public PlayerStats get(UUID uuid) {
        return statsMap.computeIfAbsent(uuid, k -> new PlayerStats());
    }

    public void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection players = cfg.getConfigurationSection("players");
        if (players == null) {
            return;
        }
        for (String key : players.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                ConfigurationSection sec = players.getConfigurationSection(key);
                if (sec != null) {
                    statsMap.put(uuid, new PlayerStats(
                            sec.getInt("coins", 0),
                            sec.getInt("wins", 0),
                            sec.getInt("kills", 0),
                            sec.getInt("deaths", 0),
                            sec.getInt("games", 0),
                            sec.getInt("bedsBroken", 0)
                    ));
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public void save() {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, PlayerStats> entry : statsMap.entrySet()) {
            String base = "players." + entry.getKey().toString();
            PlayerStats s = entry.getValue();
            cfg.set(base + ".coins", s.getCoins());
            cfg.set(base + ".wins", s.getWins());
            cfg.set(base + ".kills", s.getKills());
            cfg.set(base + ".deaths", s.getDeaths());
            cfg.set(base + ".games", s.getGames());
            cfg.set(base + ".bedsBroken", s.getBedsBroken());
        }
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save stats.yml: " + e.getMessage());
        }
    }
}
