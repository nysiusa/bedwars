package ru.bedwars.gui;

import org.bukkit.Bukkit;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.bedwars.kit.KitType;
import ru.bedwars.stats.PlayerStats;

import java.util.ArrayList;
import java.util.List;

public final class KitMenu {
    public static final String TITLE = "Способности";
    public static final int SIZE = 9;

    private KitMenu() {
    }

    public static Inventory create(PlayerStats stats) {
        Inventory inv = Bukkit.createInventory(null, SIZE, TITLE);
        for (KitType kit : KitType.values()) {
            inv.setItem(kit.getSlot(), createKitItem(kit, stats));
        }
        return inv;
    }

    private static ItemStack createKitItem(KitType kit, PlayerStats stats) {
        boolean owned = stats != null && stats.hasKit(kit.name());
        boolean selected = stats != null && kit.name().equalsIgnoreCase(stats.getSelectedKit());

        ItemStack item = new ItemStack(kit.getIcon(), 1);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName((selected ? "§e★ " : "§6") + kit.getDisplayName());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_POTION_EFFECTS);

        List<String> lore = new ArrayList<>();
        lore.add("");
        lore.addAll(kit.getDescription());
        lore.add("");
        if (selected) {
            lore.add("§e★ Выбрано");
            meta.addEnchant(Enchantment.DURABILITY, 1, true);
        } else if (owned) {
            lore.add("§aКуплено");
            lore.add("§eНажмите, чтобы выбрать");
        } else {
            lore.add("§7Цена способности: §a" + kit.getPrice() + " §7монет");
        }

        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }
}
