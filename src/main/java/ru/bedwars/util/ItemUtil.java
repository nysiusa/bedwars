package ru.bedwars.util;

import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class ItemUtil {
    private ItemUtil() {
    }

    public static boolean isDamageable(Material material) {
        return material != null && material.getMaxDurability() > 0;
    }

    /**
     * Проставляет NBT-тег Unbreakable=1b на предмет.
     * С этим тегом ни клиент, ни сервер 1.8.8 не выполняют расчёт износа и не шлют события поломки.
     */
    public static ItemStack makeUnbreakable(ItemStack item) {
        if (item == null || !isDamageable(item.getType())) {
            return item;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta != null && !meta.spigot().isUnbreakable()) {
            meta.spigot().setUnbreakable(true);
            meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
            item.setItemMeta(meta);
        }
        if (item.getDurability() != 0) {
            item.setDurability((short) 0);
        }
        return item;
    }
}
