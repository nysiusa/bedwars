package ru.bedwars.stats;

public class PlayerStats {
    private int coins;
    private int wins;
    private int kills;
    private int deaths;
    private int games;
    private int bedsBroken;

    public PlayerStats() {
    }

    public PlayerStats(int coins, int wins, int kills, int deaths, int games, int bedsBroken) {
        this.coins = coins;
        this.wins = wins;
        this.kills = kills;
        this.deaths = deaths;
        this.games = games;
        this.bedsBroken = bedsBroken;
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
}
