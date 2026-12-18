package ru.bedwars.arena;

import org.bukkit.ChatColor;

public enum TeamColor {
    RED("Красные", ChatColor.RED, (short) 14),
    GREEN("Зеленые", ChatColor.GREEN, (short) 5),
    BLUE("Синие", ChatColor.BLUE, (short) 3),
    YELLOW("Желтые", ChatColor.YELLOW, (short) 4),
    AQUA("Голубые", ChatColor.AQUA, (short) 9),
    WHITE("Белые", ChatColor.WHITE, (short) 0),
    PINK("Розовые", ChatColor.LIGHT_PURPLE, (short) 6),
    GRAY("Серые", ChatColor.GRAY, (short) 7),
    ORANGE("Оранжевые", ChatColor.GOLD, (short) 1),
    BLACK("Черные", ChatColor.DARK_GRAY, (short) 15);

    private final String displayName;
    private final ChatColor chatColor;
    private final short woolData;

    TeamColor(String displayName, ChatColor chatColor, short woolData) {
        this.displayName = displayName;
        this.chatColor = chatColor;
        this.woolData = woolData;
    }

    public String getDisplayName() {
        return displayName;
    }

    public ChatColor getChatColor() {
        return chatColor;
    }

    public String getColoredName() {
        return chatColor + displayName;
    }

    public short getWoolData() {
        return woolData;
    }

    public static TeamColor parse(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(java.util.Locale.ROOT).replace('ё', 'е');
        for (TeamColor color : values()) {
            if (color.name().toLowerCase(java.util.Locale.ROOT).equals(normalized)) {
                return color;
            }
            String ruNormalized = color.displayName.toLowerCase(java.util.Locale.ROOT).replace('ё', 'е');
            if (ruNormalized.equals(normalized)) {
                return color;
            }
        }
        return null;
    }
}
