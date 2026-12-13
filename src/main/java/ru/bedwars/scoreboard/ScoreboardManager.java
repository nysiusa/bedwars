package ru.bedwars.scoreboard;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import ru.bedwars.arena.Arena;
import ru.bedwars.arena.ArenaManager;
import ru.bedwars.arena.ArenaState;
import ru.bedwars.arena.TeamColor;
import ru.bedwars.stats.PlayerStats;
import ru.bedwars.stats.StatsManager;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ScoreboardManager {
    private final ArenaManager arenaManager;
    private final StatsManager statsManager;

    public ScoreboardManager(ArenaManager arenaManager, StatsManager statsManager) {
        this.arenaManager = arenaManager;
        this.statsManager = statsManager;
    }

    public void updateAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            update(player);
        }
    }

    public void update(Player player) {
        Arena arena = arenaManager.getPlayerArena(player.getUniqueId());
        if (arena != null && (arena.getState() == ArenaState.INGAME || arena.getState() == ArenaState.ENDING)) {
            applyGameBoard(player, arena);
            updateTabName(player, arena.getPlayerTeam(player.getUniqueId()));
        } else {
            applyLobbyBoard(player, arena);
            TeamColor team = arena != null ? arena.getPlayerTeam(player.getUniqueId()) : null;
            updateTabName(player, team);
        }
    }

    private void updateTabName(Player player, TeamColor team) {
        String tabName = team != null ? (team.getChatColor() + player.getName()) : player.getName();
        if (tabName.length() > 16) {
            tabName = tabName.substring(0, 16);
        }
        player.setPlayerListName(tabName);
    }

    private void applyLobbyBoard(Player player, Arena arena) {
        PlayerStats stats = statsManager.get(player.getUniqueId());
        List<String> lines = new ArrayList<>();
        lines.add("§1");
        lines.add("§fБаланс: §e" + stats.getCoins());
        lines.add("§fПобед: §6" + stats.getWins());
        lines.add("§fУбийств: §c" + stats.getKills());
        lines.add("§fИгр: §a" + stats.getGames());
        lines.add("§fСлом. кроватей: §4" + stats.getBedsBroken());
        Scoreboard board = buildBoard("§a§lBEDWARS", lines);
        if (arena != null) {
            applyTeamNametags(board, arena);
        }
        player.setScoreboard(board);
    }

    private void applyGameBoard(Player player, Arena arena) {
        TeamColor myTeam = arena.getPlayerTeam(player.getUniqueId());
        List<String> lines = new ArrayList<>();
        lines.add("§1");

        for (TeamColor color : arena.getTeamColors()) {
            boolean bedAlive = arena.isBedAlive(color);
            String square = bedAlive ? (color.getChatColor() + "■") : "§7□";
            int alive = arena.getAliveTeamCount(color);
            String you = (color == myTeam) ? " §7(Вы)" : "";
            lines.add(square + " " + color.getColoredName() + " §f" + alive + you);
        }

        lines.add("§2");
        lines.add("§fКроватей: §e" + arena.getMatchBeds(player.getUniqueId()));
        lines.add("§fУбийств: §a" + arena.getMatchKills(player.getUniqueId()));
        Scoreboard board = buildBoard("§a§lBEDWARS", lines);
        applyTeamNametags(board, arena);
        player.setScoreboard(board);
    }

    private void applyTeamNametags(Scoreboard board, Arena arena) {
        for (TeamColor color : arena.getTeamColors()) {
            Team sbTeam = board.getTeam(color.name());
            if (sbTeam == null) {
                sbTeam = board.registerNewTeam(color.name());
            }
            sbTeam.setPrefix(color.getChatColor().toString());
        }
        for (UUID uuid : arena.getPlayers()) {
            Player member = Bukkit.getPlayer(uuid);
            if (member == null) {
                continue;
            }
            TeamColor tc = arena.getPlayerTeam(uuid);
            if (tc != null) {
                Team sbTeam = board.getTeam(tc.name());
                if (sbTeam != null && !sbTeam.hasEntry(member.getName())) {
                    sbTeam.addEntry(member.getName());
                }
            }
        }
    }

    private Scoreboard buildBoard(String title, List<String> lines) {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective obj = board.registerNewObjective("bw", "dummy");
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        obj.setDisplayName(title);

        int score = lines.size();
        for (String raw : lines) {
            String entry = raw.length() > 40 ? raw.substring(0, 40) : raw;
            obj.getScore(entry).setScore(score--);
        }
        return board;
    }
}
