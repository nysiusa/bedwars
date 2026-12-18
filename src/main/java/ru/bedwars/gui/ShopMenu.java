package ru.bedwars.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.bedwars.arena.TeamColor;
import ru.bedwars.game.Messages;
import ru.bedwars.util.ItemUtil;

import java.util.Arrays;

public final class ShopMenu {
    public static final String TITLE = "Магазин";
    public static final String UPGRADES_TITLE = "Улучшения";
    public static final int SIZE = 27;
    public static final int WOOL_SLOT = 11;
    public static final int SWORD_SLOT = 15;

    private ShopMenu() {
    }

    public static Inventory createShop(TeamColor teamColor) {
        Inventory inv = Bukkit.createInventory(null, SIZE, TITLE);
        short woolData = teamColor != null ? teamColor.getWoolData() : 0;

        ItemStack wool = new ItemStack(Material.WOOL, 8, woolData);
        ItemMeta woolMeta = wool.getItemMeta();
        woolMeta.setDisplayName("§fШерсть §7(x8)");
        woolMeta.setLore(Arrays.asList(
                "§7Цена: §f4 Железа",
                "",
                "§eНажмите, чтобы купить!"
        ));
        wool.setItemMeta(woolMeta);
        inv.setItem(WOOL_SLOT, wool);

        ItemStack sword = ItemUtil.makeUnbreakable(new ItemStack(Material.STONE_SWORD, 1));
        ItemMeta swordMeta = sword.getItemMeta();
        swordMeta.setDisplayName("§fКаменный меч");
        swordMeta.setLore(Arrays.asList(
                "§7Цена: §62 Золота",
                "",
                "§eНажмите, чтобы купить!"
        ));
        sword.setItemMeta(swordMeta);
        inv.setItem(SWORD_SLOT, sword);

        return inv;
    }

    public static Inventory createUpgrades() {
        Inventory inv = Bukkit.createInventory(null, SIZE, UPGRADES_TITLE);
        ItemStack soon = new ItemStack(Material.ANVIL, 1);
        ItemMeta meta = soon.getItemMeta();
        meta.setDisplayName("§bУлучшения команды");
        meta.setLore(Arrays.asList(
                "§7Раздел улучшений в разработке.",
                "§7Скоро добавим прокачку!"
        ));
        soon.setItemMeta(meta);
        inv.setItem(13, soon);
        return inv;
    }

    public static void handleShopClick(Player player, int rawSlot, TeamColor teamColor) {
        if (rawSlot == WOOL_SLOT) {
            if (!takeResource(player, Material.IRON_INGOT, 4)) {
                player.sendMessage(Messages.NO_RESOURCES);
                player.playSound(player.getLocation(), Sound.VILLAGER_NO, 1.0f, 1.0f);
                return;
            }
            short woolData = teamColor != null ? teamColor.getWoolData() : 0;
            player.getInventory().addItem(new ItemStack(Material.WOOL, 8, woolData));
            player.playSound(player.getLocation(), Sound.ORB_PICKUP, 1.0f, 1.2f);
            return;
        }

        if (rawSlot == SWORD_SLOT) {
            if (!takeResource(player, Material.GOLD_INGOT, 2)) {
                player.sendMessage(Messages.NO_RESOURCES);
                player.playSound(player.getLocation(), Sound.VILLAGER_NO, 1.0f, 1.0f);
                return;
            }
            player.getInventory().addItem(ItemUtil.makeUnbreakable(new ItemStack(Material.STONE_SWORD, 1)));
            player.playSound(player.getLocation(), Sound.ORB_PICKUP, 1.0f, 1.2f);
        }
    }

    private static boolean takeResource(Player player, Material material, int amount) {
        int total = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == material) {
                total += item.getAmount();
            }
        }
        if (total < amount) {
            return false;
        }

        int remaining = amount;
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length && remaining > 0; i++) {
            ItemStack item = contents[i];
            if (item == null || item.getType() != material) {
                continue;
            }
            int take = Math.min(remaining, item.getAmount());
            if (item.getAmount() - take <= 0) {
                contents[i] = null;
            } else {
                item.setAmount(item.getAmount() - take);
            }
            remaining -= take;
        }
        player.getInventory().setContents(contents);
        player.updateInventory();
        return true;
    }
}
