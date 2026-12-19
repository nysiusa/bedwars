package ru.bedwars.stats;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerStats {
    private String name;
    private int coins;
    private int wins;
    private int kills;
    private int deaths;
    private int games;
    private int bedsBroken;
    private final Set<String> ownedKits = ConcurrentHashMap.newKeySet();
    private String selectedKit = "";

    public PlayerStats() {
        this("Player", 0, 0, 0, 0, 0, 0);
    }

    public PlayerStats(String name, int coins, int wins, int kills, int deaths, int games, int bedsBroken) {
        this.name = name != null ? name : "Player";
        this.coins = coins;
        this.wins = wins;
        this.kills = kills;
        this.deaths = deaths;
        this.games = games;
        this.bedsBroken = bedsBroken;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name != null && !name.isEmpty()) {
            this.name = name;
        }
    }

    public int getCoins() {
        return coins;
    }

    public void addCoins(int amount) {
        this.coins = Math.max(0, this.coins + amount);
    }

    public int getWins() {
        return wins;
    }

    public void incrementWins() {
        this.wins++;
    }

    public int getKills() {
        return kills;
    }

    public void incrementKills() {
        this.kills++;
    }

    public int getDeaths() {
        return deaths;
    }

    public void incrementDeaths() {
        this.deaths++;
    }

    public int getGames() {
        return games;
    }

    public void incrementGames() {
        this.games++;
    }

    public int getBedsBroken() {
        return bedsBroken;
    }

    public void incrementBedsBroken() {
        this.bedsBroken++;
    }

    public boolean hasKit(String kitName) {
        return kitName != null && ownedKits.contains(kitName.toUpperCase(java.util.Locale.ROOT));
    }

    public void addOwnedKit(String kitName) {
        if (kitName != null && !kitName.isEmpty()) {
            ownedKits.add(kitName.toUpperCase(java.util.Locale.ROOT));
        }
    }

    public Set<String> getOwnedKits() {
        return Collections.unmodifiableSet(ownedKits);
    }

    public void setOwnedKitsFromCsv(String csv) {
        ownedKits.clear();
        if (csv == null || csv.trim().isEmpty()) {
            return;
        }
        for (String part : csv.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                ownedKits.add(trimmed.toUpperCase(java.util.Locale.ROOT));
            }
        }
    }

    public String getOwnedKitsCsv() {
        return String.join(",", ownedKits);
    }

    public String getSelectedKit() {
        return selectedKit != null ? selectedKit : "";
    }

    public void setSelectedKit(String selectedKit) {
        this.selectedKit = selectedKit != null ? selectedKit.toUpperCase(java.util.Locale.ROOT) : "";
    }
}
