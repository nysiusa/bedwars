package ru.bedwars.arena;

public enum ArenaState {
    WAITING("§aОжидание..."),
    STARTING("§eЗапуск..."),
    INGAME("§cИдёт игра"),
    ENDING("§7Завершение...");

    private final String displayName;

    ArenaState(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isJoinable() {
        return this == WAITING || this == STARTING;
    }
}
