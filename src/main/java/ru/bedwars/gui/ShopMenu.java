package ru.bedwars.gui;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import ru.bedwars.arena.TeamColor;
import ru.bedwars.game.Messages;
import ru.bedwars.util.ItemUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ShopMenu {
    public static final String TITLE = "Магазин";
    public static final String UPGRADES_TITLE = "Улучшения";
    public static final int SIZE = 54;

    public static final String FIREBALL_NAME = "§cОгненный шар";
    public static final String BRIDGE_EGG_NAME = "§fМостостроитель";
    public static final String BLAST_GLASS_NAME = "§fВзрывозащищенное стекло";

    private static final int TAB_BLOCKS = 0;
    private static final int TAB_WEAPONS = 1;
    private static final int TAB_ARMOR = 2;
    private static final int TAB_TOOLS = 3;
    private static final int TAB_BOWS = 4;
    private static final int TAB_POTIONS = 5;
    private static final int TAB_MISC = 6;

    private static final Map<UUID, Integer> ACTIVE_TABS = new ConcurrentHashMap<>();

    private static final class ShopEntry {
        final int slot;
        final ItemStack display;
        final ItemStack reward;
        final Material currency;
        final int cost;
        final boolean autoEquipArmor;

        ShopEntry(int slot, ItemStack display, ItemStack reward, Material currency, int cost, boolean autoEquipArmor) {
            this.slot = slot;
            this.display = display;
            this.reward = reward;
            this.currency = currency;
            this.cost = cost;
            this.autoEquipArmor = autoEquipArmor;
        }
    }

    private ShopMenu() {
    }

    public static void clearTab(UUID uuid) {
        ACTIVE_TABS.remove(uuid);
    }

    public static Inventory createShop(TeamColor teamColor) {
        return createShop(null, teamColor, TAB_BLOCKS);
    }

    public static Inventory createShop(Player player, TeamColor teamColor) {
        int tab = player != null ? ACTIVE_TABS.getOrDefault(player.getUniqueId(), TAB_BLOCKS) : TAB_BLOCKS;
        return createShop(player, teamColor, tab);
    }

    public static Inventory createShop(Player player, TeamColor teamColor, int tab) {
        int safeTab = (tab >= 0 && tab <= 6) ? tab : TAB_BLOCKS;
        if (player != null) {
            ACTIVE_TABS.put(player.getUniqueId(), safeTab);
        }

        Inventory inv = Bukkit.createInventory(null, SIZE, TITLE);
        short woolData = teamColor != null ? teamColor.getWoolData() : (short) 0;

        inv.setItem(0, makeTabItem(Material.HARD_CLAY, (short) 0, "§eБлоки"));
        inv.setItem(1, makeTabItem(Material.GOLD_SWORD, (short) 0, "§eОружие"));
        inv.setItem(2, makeTabItem(Material.IRON_BOOTS, (short) 0, "§eБроня"));
        inv.setItem(3, makeTabItem(Material.STONE_PICKAXE, (short) 0, "§eИнструменты"));
        inv.setItem(4, makeTabItem(Material.BOW, (short) 0, "§eЛуки"));
        inv.setItem(5, makeTabItem(Material.POTION, (short) 0, "§eЗелья"));
        inv.setItem(6, makeTabItem(Material.TNT, (short) 0, "§eДругое"));

        for (int i = 0; i < 9; i++) {
            short paneData = (i == safeTab) ? (short) 5 : (short) 7;
            inv.setItem(9 + i, makeTabItem(Material.STAINED_GLASS_PANE, paneData, " "));
        }

        for (ShopEntry entry : buildEntries(safeTab, teamColor, woolData)) {
            inv.setItem(entry.slot, entry.display);
        }

        return inv;
    }

    public static Inventory createUpgrades() {
        Inventory inv = Bukkit.createInventory(null, 27, UPGRADES_TITLE);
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
        if (rawSlot >= 0 && rawSlot <= 6) {
            player.openInventory(createShop(player, teamColor, rawSlot));
            return;
        }
        if (rawSlot < 18 || rawSlot >= SIZE) {
            return;
        }

        int tab = ACTIVE_TABS.getOrDefault(player.getUniqueId(), TAB_BLOCKS);
        short woolData = teamColor != null ? teamColor.getWoolData() : (short) 0;
        ShopEntry matched = null;
        for (ShopEntry entry : buildEntries(tab, teamColor, woolData)) {
            if (entry.slot == rawSlot) {
                matched = entry;
                break;
            }
        }
        if (matched == null) {
            return;
        }

        if (!takeResource(player, matched.currency, matched.cost)) {
            player.sendMessage(Messages.NO_RESOURCES);
            player.playSound(player.getLocation(), Sound.VILLAGER_NO, 1.0f, 1.0f);
            return;
        }

        ItemStack given = matched.reward.clone();
        if (matched.autoEquipArmor) {
            equipArmor(player, given);
        } else {
            player.getInventory().addItem(given);
        }
        player.playSound(player.getLocation(), Sound.ORB_PICKUP, 1.0f, 1.2f);
        player.updateInventory();
    }

    private static List<ShopEntry> buildEntries(int tab, TeamColor teamColor, short woolData) {
        List<ShopEntry> list = new ArrayList<>();
        switch (tab) {
            case TAB_BLOCKS:
                list.add(entry(18, new ItemStack(Material.WOOL, 16, woolData), Material.IRON_INGOT, 4, null, null));
                list.add(entry(19, new ItemStack(Material.STAINED_CLAY, 16, woolData), Material.IRON_INGOT, 12, null, null));
                list.add(entry(20, new ItemStack(Material.ENDER_STONE, 12), Material.IRON_INGOT, 24, null, null));
                list.add(entry(21, new ItemStack(Material.STAINED_GLASS, 4, woolData), Material.IRON_INGOT, 6, BLAST_GLASS_NAME, null));
                list.add(entry(22, new ItemStack(Material.WOOD, 16), Material.GOLD_INGOT, 4, null, null));
                list.add(entry(23, new ItemStack(Material.OBSIDIAN, 4), Material.EMERALD, 4, null, null));
                list.add(entry(24, new ItemStack(Material.LADDER, 8), Material.IRON_INGOT, 4, null, null));
                break;

            case TAB_WEAPONS:
                list.add(entry(18, ItemUtil.makeUnbreakable(new ItemStack(Material.STONE_SWORD, 1)), Material.IRON_INGOT, 10, null, null));
                list.add(entry(19, ItemUtil.makeUnbreakable(new ItemStack(Material.IRON_SWORD, 1)), Material.GOLD_INGOT, 7, null, null));
                list.add(entry(20, ItemUtil.makeUnbreakable(new ItemStack(Material.DIAMOND_SWORD, 1)), Material.EMERALD, 4, null, null));
                ItemStack stick = new ItemStack(Material.STICK, 1);
                stick.addUnsafeEnchantment(Enchantment.KNOCKBACK, 1);
                list.add(entry(21, stick, Material.GOLD_INGOT, 8, null, null));
                break;

            case TAB_ARMOR:
                Color leatherColor = teamColorToBukkitColor(teamColor);
                // Leather (column 19, 28, 37, 46)
                list.add(armorEntry(19, dyeArmor(Material.LEATHER_HELMET, leatherColor), Material.IRON_INGOT, 1));
                list.add(armorEntry(28, dyeArmor(Material.LEATHER_CHESTPLATE, leatherColor), Material.IRON_INGOT, 2));
                list.add(armorEntry(37, dyeArmor(Material.LEATHER_LEGGINGS, leatherColor), Material.IRON_INGOT, 2));
                list.add(armorEntry(46, dyeArmor(Material.LEATHER_BOOTS, leatherColor), Material.IRON_INGOT, 1));
                // Chainmail (column 21, 30, 39, 48)
                list.add(armorEntry(21, ItemUtil.makeUnbreakable(new ItemStack(Material.CHAINMAIL_HELMET)), Material.IRON_INGOT, 5));
                list.add(armorEntry(30, ItemUtil.makeUnbreakable(new ItemStack(Material.CHAINMAIL_CHESTPLATE)), Material.IRON_INGOT, 10));
                list.add(armorEntry(39, ItemUtil.makeUnbreakable(new ItemStack(Material.CHAINMAIL_LEGGINGS)), Material.IRON_INGOT, 8));
                list.add(armorEntry(48, ItemUtil.makeUnbreakable(new ItemStack(Material.CHAINMAIL_BOOTS)), Material.IRON_INGOT, 5));
                // Iron (column 23, 32, 41, 50)
                list.add(armorEntry(23, ItemUtil.makeUnbreakable(new ItemStack(Material.IRON_HELMET)), Material.GOLD_INGOT, 3));
                list.add(armorEntry(32, ItemUtil.makeUnbreakable(new ItemStack(Material.IRON_CHESTPLATE)), Material.GOLD_INGOT, 6));
                list.add(armorEntry(41, ItemUtil.makeUnbreakable(new ItemStack(Material.IRON_LEGGINGS)), Material.GOLD_INGOT, 5));
                list.add(armorEntry(50, ItemUtil.makeUnbreakable(new ItemStack(Material.IRON_BOOTS)), Material.GOLD_INGOT, 3));
                // Diamond (column 25, 34, 43, 52)
                list.add(armorEntry(25, ItemUtil.makeUnbreakable(new ItemStack(Material.DIAMOND_HELMET)), Material.EMERALD, 2));
                list.add(armorEntry(34, ItemUtil.makeUnbreakable(new ItemStack(Material.DIAMOND_CHESTPLATE)), Material.EMERALD, 4));
                list.add(armorEntry(43, ItemUtil.makeUnbreakable(new ItemStack(Material.DIAMOND_LEGGINGS)), Material.EMERALD, 3));
                list.add(armorEntry(52, ItemUtil.makeUnbreakable(new ItemStack(Material.DIAMOND_BOOTS)), Material.EMERALD, 2));
                break;

            case TAB_TOOLS:
                list.add(entry(18, ItemUtil.makeUnbreakable(new ItemStack(Material.WOOD_PICKAXE)), Material.IRON_INGOT, 10, null, null));
                list.add(entry(19, ItemUtil.makeUnbreakable(new ItemStack(Material.SHEARS)), Material.IRON_INGOT, 30, null,
                        "§aЭтот предмет остаётся с вами когда вы умираете"));
                ItemStack stonePick = ItemUtil.makeUnbreakable(new ItemStack(Material.STONE_PICKAXE));
                stonePick.addEnchantment(Enchantment.DIG_SPEED, 1);
                list.add(entry(20, stonePick, Material.IRON_INGOT, 20, null, null));
                ItemStack ironPick = ItemUtil.makeUnbreakable(new ItemStack(Material.IRON_PICKAXE));
                ironPick.addEnchantment(Enchantment.DIG_SPEED, 2);
                list.add(entry(21, ironPick, Material.GOLD_INGOT, 8, null, null));
                ItemStack diaPick = ItemUtil.makeUnbreakable(new ItemStack(Material.DIAMOND_PICKAXE));
                diaPick.addEnchantment(Enchantment.DIG_SPEED, 2);
                list.add(entry(22, diaPick, Material.GOLD_INGOT, 12, null, null));
                ItemStack stoneAxe = ItemUtil.makeUnbreakable(new ItemStack(Material.STONE_AXE));
                stoneAxe.addEnchantment(Enchantment.DIG_SPEED, 2);
                list.add(entry(23, stoneAxe, Material.IRON_INGOT, 25, null, null));
                break;

            case TAB_BOWS:
                list.add(entry(18, ItemUtil.makeUnbreakable(new ItemStack(Material.BOW)), Material.GOLD_INGOT, 12, null, null));
                list.add(entry(19, new ItemStack(Material.ARROW, 6), Material.GOLD_INGOT, 2, null, null));
                ItemStack powerBow = ItemUtil.makeUnbreakable(new ItemStack(Material.BOW));
                powerBow.addEnchantment(Enchantment.ARROW_DAMAGE, 1);
                list.add(entry(20, powerBow, Material.GOLD_INGOT, 20, null, null));
                ItemStack punchBow = ItemUtil.makeUnbreakable(new ItemStack(Material.BOW));
                punchBow.addEnchantment(Enchantment.ARROW_DAMAGE, 1);
                punchBow.addEnchantment(Enchantment.ARROW_KNOCKBACK, 1);
                list.add(entry(21, punchBow, Material.EMERALD, 6, null, null));
                break;

            case TAB_POTIONS:
                list.add(entry(18, makePotion("§bЗелье скорости II", PotionEffectType.SPEED, 20 * 45, 1),
                        Material.EMERALD, 1, null, null));
                list.add(entry(19, makePotion("§aЗелье прыгучести V", PotionEffectType.JUMP, 20 * 45, 4),
                        Material.EMERALD, 1, null, null));
                list.add(entry(20, makePotion("§fЗелье невидимости", PotionEffectType.INVISIBILITY, 20 * 30, 0),
                        Material.EMERALD, 2, null, null));
                break;

            case TAB_MISC:
                list.add(entry(18, new ItemStack(Material.GOLDEN_APPLE, 1), Material.GOLD_INGOT, 3, null, null));
                list.add(entry(19, new ItemStack(Material.ENDER_PEARL, 1), Material.EMERALD, 4, null, null));
                list.add(entry(20, new ItemStack(Material.WATER_BUCKET, 1), Material.EMERALD, 2, null, null));
                list.add(entry(21, ItemUtil.makeUnbreakable(new ItemStack(Material.FISHING_ROD, 1)), Material.GOLD_INGOT, 8, null, null));
                list.add(entry(22, new ItemStack(Material.FIREBALL, 1), Material.IRON_INGOT, 40, FIREBALL_NAME, null));
                list.add(entry(23, new ItemStack(Material.TNT, 1), Material.GOLD_INGOT, 8, null, null));
                list.add(entry(24, new ItemStack(Material.EGG, 1), Material.EMERALD, 1, BRIDGE_EGG_NAME, null));
                break;

            default:
                break;
        }
        return list;
    }

    private static ShopEntry armorEntry(int slot, ItemStack armor, Material currency, int cost) {
        return new ShopEntry(
                slot,
                withPriceLore(armor, currency, cost, "§aЭтот предмет остаётся с вами когда вы умираете"),
                armor.clone(),
                currency,
                cost,
                true
        );
    }

    private static ShopEntry entry(int slot, ItemStack baseReward, Material currency, int cost, String customName, String extraLore) {
        ItemStack reward = baseReward.clone();
        if (customName != null) {
            ItemMeta rm = reward.getItemMeta();
            rm.setDisplayName(customName);
            reward.setItemMeta(rm);
        }
        ItemStack display = withPriceLore(reward, currency, cost, extraLore);
        return new ShopEntry(slot, display, reward, currency, cost, false);
    }

    private static ItemStack withPriceLore(ItemStack base, Material currency, int cost, String extraLore) {
        ItemStack item = base.clone();
        ItemMeta meta = item.getItemMeta();
        List<String> lore = new ArrayList<>();
        if (extraLore != null && !extraLore.isEmpty()) {
            lore.add(extraLore);
        }
        lore.add("");
        lore.add("§7Цена: §6" + cost + " " + formatCurrency(currency));
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private static String formatCurrency(Material mat) {
        if (mat == Material.IRON_INGOT) {
            return "Iron Ingot";
        }
        if (mat == Material.GOLD_INGOT) {
            return "Gold Ingot";
        }
        if (mat == Material.EMERALD) {
            return "Emerald";
        }
        return mat.name();
    }

    private static ItemStack makeTabItem(Material material, short data, String name) {
        ItemStack item = new ItemStack(material, 1, data);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_POTION_EFFECTS);
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack dyeArmor(Material material, Color color) {
        ItemStack item = ItemUtil.makeUnbreakable(new ItemStack(material, 1));
        LeatherArmorMeta meta = (LeatherArmorMeta) item.getItemMeta();
        meta.setColor(color);
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack makePotion(String name, PotionEffectType type, int durationTicks, int amplifier) {
        ItemStack potion = new ItemStack(Material.POTION, 1);
        PotionMeta meta = (PotionMeta) potion.getItemMeta();
        meta.setDisplayName(name);
        meta.addCustomEffect(new PotionEffect(type, durationTicks, amplifier), true);
        meta.setMainEffect(type);
        potion.setItemMeta(meta);
        return potion;
    }

    private static void equipArmor(Player player, ItemStack piece) {
        Material type = piece.getType();
        if (type.name().endsWith("_HELMET")) {
            player.getInventory().setHelmet(piece);
        } else if (type.name().endsWith("_CHESTPLATE")) {
            player.getInventory().setChestplate(piece);
        } else if (type.name().endsWith("_LEGGINGS")) {
            player.getInventory().setLeggings(piece);
        } else if (type.name().endsWith("_BOOTS")) {
            player.getInventory().setBoots(piece);
        } else {
            player.getInventory().addItem(piece);
        }
    }

    private static Color teamColorToBukkitColor(TeamColor color) {
        if (color == null) {
            return Color.WHITE;
        }
        switch (color) {
            case RED: return Color.RED;
            case GREEN: return Color.LIME;
            case BLUE: return Color.BLUE;
            case YELLOW: return Color.YELLOW;
            case AQUA: return Color.AQUA;
            case PINK: return Color.FUCHSIA;
            case GRAY: return Color.GRAY;
            case ORANGE: return Color.ORANGE;
            case BLACK: return Color.BLACK;
            case WHITE:
            default:
                return Color.WHITE;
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
        return true;
    }
}
