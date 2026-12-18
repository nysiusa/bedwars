package ru.bedwars.gui;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkEffectMeta;
import org.bukkit.inventory.meta.ItemMeta;
import ru.bedwars.arena.Arena;
import ru.bedwars.arena.ArenaManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class ArenaSelectorMenu {
    public static final String TITLE = "Выбор арены";
    public static final int SIZE = 54;
    public static final int QUICK_JOIN_SLOT = 49;
    private static final int MAX_WAITING_SLOTS = 36;
    private static final int INGAME_START_SLOT = 36;
    private static final int INGAME_END_SLOT = 45;

    private ArenaSelectorMenu() {
    }

    public static Inventory create(ArenaManager arenaManager) {
        return create(arenaManager, null);
    }

    public static Inventory create(ArenaManager arenaManager, String modeFilter) {
        Inventory inv = Bukkit.createInventory(null, SIZE, TITLE);
        String filter = modeFilter != null ? modeFilter.trim().toLowerCase(java.util.Locale.ROOT) : "";

        int waitingSlot = 0;
        int otherSlot = INGAME_START_SLOT;

        for (Arena arena : arenaManager.getSortedArenasForMenu()) {
            if (!filter.isEmpty() && !arena.matchesMode(filter)) {
                continue;
            }
            if (arena.getState().isJoinable()) {
                if (waitingSlot < MAX_WAITING_SLOTS) {
                    inv.setItem(waitingSlot++, createArenaItem(arena));
                }
            } else {
                if (otherSlot < INGAME_END_SLOT) {
                    inv.setItem(otherSlot++, createArenaItem(arena));
                }
            }
        }

        inv.setItem(QUICK_JOIN_SLOT, createQuickJoinItem());
        return inv;
    }

    private static ItemStack createArenaItem(Arena arena) {
        boolean joinable = arena.getState().isJoinable();
        ItemStack item = new ItemStack(Material.FIREWORK_CHARGE, 1);
        FireworkEffectMeta meta = (FireworkEffectMeta) item.getItemMeta();

        Color color = joinable ? Color.fromRGB(0x55FF55) : Color.fromRGB(0x3A3A3A);
        meta.setEffect(FireworkEffect.builder().withColor(color).build());
        meta.addItemFlags(ItemFlag.HIDE_POTION_EFFECTS);
        meta.setDisplayName((joinable ? "§d" : "§7") + arena.getId());

        List<String> lore = new ArrayList<>();
        lore.add("§7Карта: §f" + arena.getMapName());
        lore.add("§7Режим: §f" + arena.getModeName());
        lore.add("§7Онлайн: §f" + arena.getOnlineCount() + "§7/§f" + arena.getMaxPlayers());
        lore.add("§7Статус: " + arena.getState().getDisplayName());
        if (joinable) {
            lore.add("");
            lore.add("§d▸ §fНажмите, чтобы начать игру");
        }
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack createQuickJoinItem() {
        ItemStack item = new ItemStack(Material.STAINED_GLASS, 1, (short) 5);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§bБыстрый заход");
        meta.setLore(Arrays.asList(
                "",
                "§7Нажмите для быстрого входа в игру.",
                "§7Предметы выше помогут вам выбрать",
                "§7подходящую для игры карту и режим."
        ));
        item.setItemMeta(meta);
        return item;
    }
}
