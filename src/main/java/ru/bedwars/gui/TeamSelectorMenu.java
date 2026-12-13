package ru.bedwars.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.bedwars.arena.Arena;
import ru.bedwars.arena.TeamColor;

import java.util.ArrayList;
import java.util.List;

public final class TeamSelectorMenu {
    public static final String TITLE = "Выбор команды";
    public static final int SIZE = 18;

    private TeamSelectorMenu() {
    }

    public static Inventory create(Arena arena) {
        Inventory inv = Bukkit.createInventory(null, SIZE, TITLE);
        if (arena == null) {
            return inv;
        }

        int slot = 0;
        for (TeamColor color : arena.getTeamColors()) {
            if (slot >= SIZE) {
                break;
            }
            inv.setItem(slot++, createTeamItem(arena, color));
        }
        return inv;
    }

    private static ItemStack createTeamItem(Arena arena, TeamColor color) {
        int current = arena.getTeamSizeCurrent(color);
        int amount = Math.max(1, current);
        ItemStack item = new ItemStack(Material.WOOL, amount, color.getWoolData());
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(color.getColoredName());

        List<String> lore = new ArrayList<>();
        lore.add("§7Онлайн: §a" + current + "/" + arena.getTeamSize());

        List<String> names = arena.getTeamPlayerNames(color);
        if (!names.isEmpty()) {
            lore.add("");
            for (String name : names) {
                lore.add(color.getChatColor() + name);
            }
        }

        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }
}
