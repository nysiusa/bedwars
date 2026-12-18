package ru.bedwars.game;

import org.bukkit.entity.Player;
import ru.bedwars.arena.TeamColor;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

public final class Messages {
    public static final String PREFIX = "§6§lBEDWARS §8| §f";

    public static final String[] START_BANNER = {
            "",
            "                                   §e§lBEDWARS",
            "   §fВам необходимо уничтожить команды противников раньше,",
            "  §fчем они вас! Пока у команды есть кровать - команда возрождается.",
            "             §fСломайте её у противника и защитите свою!",
            ""
    };

    private static final String[] VOID_SOLO = {
            "Игрок %v отправился полетать по бездне, вот только фейрверки для элитр он забыл",
            "Игрок %v решил поисследовать как глубока бездна",
            "Игрок %v выпал из мира"
    };

    private static final String[] VOID_KILL = {
            "Игрок %v решил поисследовать как глубока бездна, и в этом ему помог игрок %k",
            "Игрок %k скинул игрока %v прямо в бездна",
            "Игрок %k выбросил игрока %v куда подальше"
    };

    private static final String[] PVP_KILL = {
            "Игрок %v не смог оправиться от повреждений нанесённых игроком %k",
            "Игрок %k нарезал игрока %v на ломтики",
            "Игрок %v истёк кровью из-за тысячи надрезов сделанных игроком %k",
            "Игрок %v умер от резкого увеличения дырок в организме из-за игрока %k",
            "Игрок %k выбил волю к жизни из игрока %v",
            "Игрок %k отрезал игроку %v голову",
            "Игрок %k избил до смерти игрока %v"
    };

    private static final String[] FALL_KILL = {
            "Игрок %k скинул игрока %v с большой высоты",
            "Игрок %v разбился насмерть спрыгнув со слишком большой высоты когда убегал от игрока %k"
    };

    public static final String NO_RESOURCES = "§cУ вас недостаточно ресурсов для покупки этого предмета";
    public static final String CANNOT_INTERACT = "§cВы не можете взаимодействовать с этим блоком!";
    public static final String LOCATOR_GIVEN = "§eДля упрощения поиска оставшихся игроков вам был выдан локатор в инвентарь";
    public static final String LOCATOR_ITEM_NAME = "§aЛокатор";
    public static final String COUNTDOWN_CANCELLED_LEFT = PREFIX + "Отсчёт до начала игры отменён, кто-то покинул арену...";
    public static final String LEFT_ARENA = PREFIX + "Вы покинули арену";

    private Messages() {
    }

    public static String joinedArenaSelf(String arenaId) {
        return PREFIX + "Вы зашли на арену " + arenaId;
    }

    public static String playerJoinedWaiting(String playerName, int online, int max) {
        return PREFIX + playerName + " присоединился к игре (" + online + "/" + max + ")";
    }

    public static String playerLeftWaiting(String playerName, int online, int max) {
        return PREFIX + playerName + " покинул игру (" + online + "/" + max + ")";
    }

    public static String playerLeftGame(String playerName) {
        return PREFIX + playerName + " покинул игру";
    }

    public static String bedBroken(TeamColor ownerTeam, String breakerName) {
        return "§fКровать команды " + ownerTeam.getColoredName() + " §fуничтожена игроком §f" + breakerName;
    }

    public static String voidDeath(String victim, String killer) {
        if (killer != null) {
            return formatDeath(pick(VOID_KILL), victim, killer);
        }
        return formatDeath(pick(VOID_SOLO), victim, null);
    }

    public static String fallDeath(String victim, String killer) {
        if (killer != null) {
            return formatDeath(pick(FALL_KILL), victim, killer);
        }
        return "§fИгрок " + victim + " разбился насмерть";
    }

    public static String pvpDeath(String victim, String killer) {
        if (killer != null) {
            return formatDeath(pick(PVP_KILL), victim, killer);
        }
        return "§fИгрок " + victim + " погиб";
    }

    public static void sendEndSummary(Player p, int matchKills, int totalKills,
                                      int matchBeds, int totalBeds,
                                      int matchDeaths, int totalCoins, int coinsDelta,
                                      int totalGames, int totalWins) {
        String kdStr;
        if (matchDeaths == 0) {
            kdStr = String.valueOf(matchKills);
        } else if (matchKills % matchDeaths == 0) {
            kdStr = String.format(Locale.US, "%.1f", (double) matchKills / matchDeaths);
        } else {
            kdStr = String.format(Locale.US, "%.2f", (double) matchKills / matchDeaths);
        }

        String deltaStr = (coinsDelta >= 0 ? "+" + coinsDelta : String.valueOf(coinsDelta));
        int winRate = totalGames <= 0 ? 0 : (totalWins * 100 / totalGames);

        p.sendMessage("");
        p.sendMessage("§eИндивидуальная статистика за игру:");
        p.sendMessage("§7› §fКоличество убитых игроков за игру: §a" + matchKills + " §7(" + totalKills + ")");
        p.sendMessage("§7› §fКоличество сломанных кроватей за игру: §a" + matchBeds + " §7(" + totalBeds + ")");
        p.sendMessage("§7› §fСоотношение убийств и смертей: §a" + kdStr);
        p.sendMessage("§7› §fТекущий баланс: §e" + totalCoins + " §7(" + deltaStr + " за игру)");
        p.sendMessage("§7› §fВсего вы cыграли §a" + totalGames + " §fигр и победили §a" + totalWins + " §fраз (Процент побед: §a" + winRate + "%§f)");
        p.sendMessage("");
    }

    private static String pick(String[] options) {
        return options[ThreadLocalRandom.current().nextInt(options.length)];
    }

    private static String formatDeath(String template, String victim, String killer) {
        String msg = template.replace("%v", victim);
        if (killer != null) {
            msg = msg.replace("%k", killer);
        }
        return "§f" + msg;
    }
}
