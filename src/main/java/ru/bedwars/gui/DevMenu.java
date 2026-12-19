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
import ru.bedwars.arena.TeamColor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class DevMenu {
    public static final String MAIN_TITLE = "Dev: Главное меню";
    public static final String ARENAS_TITLE = "Dev: Арены";
    public static final String TEAMS_TITLE = "Dev: Команды и цвета";
    public static final String WORLDS_TITLE = "Dev: Миры";
    public static final String SPAWNERS_TITLE = "Dev: Спавнеры и NPC";
    public static final String WAIT_SPAWN_TITLE = "Dev: Точка ожидания";
    public static final String COMMANDS_TITLE = "Dev: Команды";

    private DevMenu() {
    }

    public static boolean isDevMenuTitle(String title) {
        return MAIN_TITLE.equals(title)
                || ARENAS_TITLE.equals(title)
                || TEAMS_TITLE.equals(title)
                || WORLDS_TITLE.equals(title)
                || SPAWNERS_TITLE.equals(title)
                || WAIT_SPAWN_TITLE.equals(title)
                || COMMANDS_TITLE.equals(title);
    }

    public static Inventory createMain(Arena activeArena, TeamColor activeColor) {
        Inventory inv = Bukkit.createInventory(null, 27, MAIN_TITLE);
        String arenaLabel = activeArena != null ? ("§e" + activeArena.getId() + " §7(" + activeArena.getWorldName() + ")") : "§cНе выбрана";
        String colorLabel = activeColor != null ? activeColor.getColoredName() : "§7Нет";

        inv.setItem(10, makeItem(Material.MAP, 1, (short) 0, "§e§lАрены", Arrays.asList(
                "§7Текущая: " + arenaLabel,
                "",
                "§7Нажмите, чтобы выбрать, открыть",
                "§7или удалить арену."
        )));

        inv.setItem(11, makeItem(Material.WOOL, 1, activeColor != null ? activeColor.getWoolData() : (short) 0,
                "§a§lКоманды и цвета", Arrays.asList(
                        "§7Активная кисть: " + colorLabel,
                        "§7Арена: " + arenaLabel,
                        "",
                        "§7Выбирайте цвет шерсти, добавляйте",
                        "§7или удаляйте команды арены."
                )));

        inv.setItem(12, makeItem(Material.GRASS, 1, (short) 0, "§b§lМиры", Arrays.asList(
                "§7Список всех миров и шаблонов.",
                "§7Нажмите, чтобы телепортироваться."
        )));

        inv.setItem(14, makeItem(Material.DIAMOND, 1, (short) 0, "§d§lСпавнеры и NPC", Arrays.asList(
                "§7Арена: " + arenaLabel,
                "",
                "§7Добавление и очистка спавнеров",
                "§7(база/алмазы/изумруды), NPC и ожидания."
        )));

        inv.setItem(15, makeItem(Material.ANVIL, 1, (short) 0, "§6§lСохранить шаблон", Arrays.asList(
                "§7Сохраняет текущий мир в",
                "§ftemplates/<world> §7для отката."
        )));

        inv.setItem(16, makeItem(Material.BOOK_AND_QUILL, 1, (short) 0, "§f§lКоманды по категориям", Arrays.asList(
                "§7Удобная шпаргалка по всем",
                "§7командам игроков и админа."
        )));

        return inv;
    }

    public static Inventory createArenas(ArenaManager arenaManager, String activeArenaId) {
        Inventory inv = Bukkit.createInventory(null, 54, ARENAS_TITLE);
        int slot = 0;
        for (Arena arena : arenaManager.getArenas()) {
            if (slot >= 45) {
                break;
            }
            boolean isActive = arena.getId().equalsIgnoreCase(activeArenaId);
            ItemStack item = new ItemStack(Material.FIREWORK_CHARGE, 1);
            FireworkEffectMeta meta = (FireworkEffectMeta) item.getItemMeta();
            Color color = isActive ? Color.fromRGB(0x55FF55) : Color.fromRGB(0x55FFFF);
            meta.setEffect(FireworkEffect.builder().withColor(color).build());
            meta.addItemFlags(ItemFlag.HIDE_POTION_EFFECTS);
            meta.setDisplayName((isActive ? "§a★ " : "§e") + arena.getId());

            List<String> lore = new ArrayList<>();
            lore.add("§7Мир: §f" + arena.getWorldName());
            lore.add("§7Режим: §f" + arena.getModeName());
            lore.add("§7Команд: §f" + arena.getTeamCount());
            lore.add("§7Спавнеры: §f" + arena.getBaseSpawnerCoords().size()
                    + " §7/ §b" + arena.getDiamondSpawnerCoords().size()
                    + " §7/ §a" + arena.getEmeraldSpawnerCoords().size());
            lore.add("§7Шаблон: " + (arenaManager.hasTemplate(arena.getWorldName()) ? "§aЕсть" : "§cНет"));
            lore.add("");
            lore.add("§eЛКМ §7— выбрать и телепортироваться");
            lore.add("§cShift+ПКМ §7— удалить арену");
            meta.setLore(lore);
            item.setItemMeta(meta);
            inv.setItem(slot++, item);
        }
        inv.setItem(49, makeBackItem());
        return inv;
    }

    public static Inventory createTeams(Arena activeArena, TeamColor activeColor) {
        Inventory inv = Bukkit.createInventory(null, 27, TEAMS_TITLE);
        TeamColor[] all = TeamColor.values();
        for (int i = 0; i < all.length && i < 18; i++) {
            TeamColor color = all[i];
            boolean inArena = activeArena != null && activeArena.getTeamColors().contains(color);
            boolean isSelected = color == activeColor;
            List<String> lore = new ArrayList<>();

            if (activeArena != null) {
                lore.add(inArena ? "§aВ арене" : "§7Не добавлена");
                if (inArena) {
                    boolean hasSpawn = activeArena.getTeamSpawnCoords(color) != null;
                    boolean hasBed = activeArena.getTeamBedCoords(color) != null;
                    lore.add("§7Спавн: " + (hasSpawn ? "§aOK" : "§cНЕТ"));
                    lore.add("§7Кровать: " + (hasBed ? "§aOK" : "§cНЕТ"));
                }
            }
            if (isSelected) {
                lore.add("§e★ Выбранный цвет");
            }
            lore.add("");
            lore.add("§eЛКМ §7— выбрать цвет" + (activeArena != null && !inArena ? " (и добавить)" : ""));
            if (inArena) {
                lore.add("§cПКМ §7— убрать из арены");
            }

            String title = (isSelected ? "§e★ " : "") + color.getColoredName();
            inv.setItem(i, makeItem(Material.WOOL, 1, color.getWoolData(), title, lore));
        }
        inv.setItem(22, makeBackItem());
        return inv;
    }

    public static Inventory createWorlds(ArenaManager arenaManager) {
        Inventory inv = Bukkit.createInventory(null, 54, WORLDS_TITLE);
        int slot = 0;
        for (String worldName : arenaManager.listAvailableWorlds()) {
            if (slot >= 45) {
                break;
            }
            boolean loaded = Bukkit.getWorld(worldName) != null;
            boolean hasTemplate = arenaManager.hasTemplate(worldName);
            Arena linked = arenaManager.getArenaByWorld(worldName);

            Material mat = loaded ? Material.GRASS : (hasTemplate ? Material.ENDER_PEARL : Material.DIRT);
            List<String> lore = new ArrayList<>();
            lore.add("§7Статус: " + (loaded ? "§aЗагружен" : "§7На диске"));
            lore.add("§7Шаблон: " + (hasTemplate ? "§bЕсть" : "§cНет"));
            if (linked != null) {
                lore.add("§7Арена: §d" + linked.getId());
            }
            lore.add("");
            lore.add("§eНажмите, чтобы телепортироваться");

            inv.setItem(slot++, makeItem(mat, 1, (short) 0, "§f" + worldName, lore));
        }
        inv.setItem(49, makeBackItem());
        return inv;
    }

    public static Inventory createSpawners(Arena activeArena) {
        Inventory inv = Bukkit.createInventory(null, 27, SPAWNERS_TITLE);
        int baseCount = activeArena != null ? activeArena.getBaseSpawnerCoords().size() : 0;
        int diaCount = activeArena != null ? activeArena.getDiamondSpawnerCoords().size() : 0;
        int emCount = activeArena != null ? activeArena.getEmeraldSpawnerCoords().size() : 0;
        int shopCount = activeArena != null ? activeArena.getShopNpcCoords().size() : 0;
        int upgCount = activeArena != null ? activeArena.getUpgradeNpcCoords().size() : 0;

        inv.setItem(10, makeItem(Material.IRON_INGOT, 1, (short) 0, "§f§lСпавнер базы (Железо/Золото)", Arrays.asList(
                "§7Установлено: §f" + baseCount,
                "",
                "§eЛКМ §7— добавить под собой",
                "§cПКМ §7— очистить все"
        )));

        inv.setItem(11, makeItem(Material.DIAMOND, 1, (short) 0, "§b§lСпавнер алмазов", Arrays.asList(
                "§7Установлено: §b" + diaCount,
                "",
                "§eЛКМ §7— добавить под собой",
                "§cПКМ §7— очистить все"
        )));

        inv.setItem(12, makeItem(Material.EMERALD, 1, (short) 0, "§a§lСпавнер изумрудов", Arrays.asList(
                "§7Установлено: §a" + emCount,
                "",
                "§eЛКМ §7— добавить под собой",
                "§cПКМ §7— очистить все"
        )));

        inv.setItem(14, makeItem(Material.GOLD_INGOT, 1, (short) 0, "§e§lNPC Магазин", Arrays.asList(
                "§7Установлено: §e" + shopCount,
                "",
                "§eНажмите, чтобы поставить и сохранить"
        )));

        inv.setItem(15, makeItem(Material.BOOK, 1, (short) 0, "§b§lNPC Улучшения", Arrays.asList(
                "§7Установлено: §b" + upgCount,
                "",
                "§eНажмите, чтобы поставить и сохранить"
        )));

        inv.setItem(16, makeItem(Material.COMPASS, 1, (short) 0, "§d§lТочка ожидания", Arrays.asList(
                "§7Нажмите, чтобы выбрать направление",
                "§7взгляда (прямо, север, юг, восток, запад)",
                "§7и сохранить текущую позицию."
        )));

        inv.setItem(22, makeBackItem());
        return inv;
    }

    public static Inventory createWaitSpawn(Arena activeArena) {
        Inventory inv = Bukkit.createInventory(null, 27, WAIT_SPAWN_TITLE);
        String current = activeArena != null
                ? String.format(java.util.Locale.US, "§f%.1f, %.1f, %.1f §7(yaw=%.0f)",
                        activeArena.getDefaultSpawnX(), activeArena.getDefaultSpawnY(),
                        activeArena.getDefaultSpawnZ(), activeArena.getDefaultSpawnYaw())
                : "§cНе выбрана";

        inv.setItem(11, makeItem(Material.COMPASS, 1, (short) 0, "§a§lПрямо (как смотрю)", Arrays.asList(
                "§7Текущая: " + current,
                "",
                "§7Сохранит ваши точные",
                "§7координаты, yaw и pitch."
        )));
        inv.setItem(12, makeItem(Material.PAPER, 1, (short) 0, "§b§lСевер §7(-Z)", Arrays.asList(
                "§7Поворот взгляда: §fyaw=180, pitch=0"
        )));
        inv.setItem(13, makeItem(Material.PAPER, 1, (short) 0, "§e§lЮг §7(+Z)", Arrays.asList(
                "§7Поворот взгляда: §fyaw=0, pitch=0"
        )));
        inv.setItem(14, makeItem(Material.PAPER, 1, (short) 0, "§d§lВосток §7(+X)", Arrays.asList(
                "§7Поворот взгляда: §fyaw=-90, pitch=0"
        )));
        inv.setItem(15, makeItem(Material.PAPER, 1, (short) 0, "§6§lЗапад §7(-X)", Arrays.asList(
                "§7Поворот взгляда: §fyaw=90, pitch=0"
        )));
        inv.setItem(22, makeBackItem());
        return inv;
    }

    public static Inventory createCommands() {
        Inventory inv = Bukkit.createInventory(null, 27, COMMANDS_TITLE);

        inv.setItem(10, makeItem(Material.COMPASS, 1, (short) 0, "§a§lКоманды игроков", Arrays.asList(
                "§f/bw join <арена> <команда>",
                "§7  войти в выбранную команду",
                "§f/bw rjoin <арена>",
                "§7  войти в случайную команду",
                "§f/bw spectate <арена>",
                "§7  наблюдать за ареной",
                "§f/bw pspectate <ник|uuid>",
                "§7  наблюдать за игроком",
                "§f/bw gui [режим]",
                "§7  открыть меню выбора арен",
                "§f/bw fastjoin [режим]",
                "§7  быстрый заход на арену",
                "§f/bw leave §7| §f/spawn"
        )));

        inv.setItem(12, makeItem(Material.BED, 1, (short) 0, "§c§lАрены и команды", Arrays.asList(
                "§f/bw dev [id] §7— вкл/выкл Dev-режим",
                "§f/bw create <id> <мир> <size> <цвета...>",
                "§f/bw edit <id> §7— редактировать арену",
                "§f/bw delete <id> §7— удалить арену",
                "§f/bw info [id] §7— чеклист арены",
                "§f/bw setwait §7— точка ожидания",
                "§f/bw setspawn <цвет> §7— спавн команды",
                "§f/bw setbed <цвет> §7— кровать команды"
        )));

        inv.setItem(14, makeItem(Material.DIAMOND, 1, (short) 0, "§b§lСпавнеры и NPC", Arrays.asList(
                "§f/bw addspawner <base|diamond|emerald>",
                "§7  добавить спавнер под собой",
                "§f/bw clearspawners <type|all>",
                "§7  удалить спавнеры по типу",
                "§f/bw addnpc <shop|upgrade>",
                "§7  поставить и сохранить NPC"
        )));

        inv.setItem(16, makeItem(Material.GRASS, 1, (short) 0, "§6§lМиры и конфиг", Arrays.asList(
                "§f/bw worlds §7— список миров",
                "§f/bw tp <мир> §7— телепорт в мир",
                "§f/bw savetemplate [мир] §7— шаблон",
                "§f/bw setlobby §7— спавн лобби",
                "§f/bw reload §7— перезагрузить YAML",
                "§f/bw toprefresh §7— обновить топы",
                "§f/bw cleanstands §7— чистка стендов"
        )));

        inv.setItem(22, makeBackItem());
        return inv;
    }

    private static ItemStack makeBackItem() {
        return makeItem(Material.ARROW, 1, (short) 0, "§e← Назад", null);
    }

    public static ItemStack makeItem(Material material, int amount, short data, String name, List<String> lore) {
        ItemStack item = new ItemStack(material, amount, data);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore != null) {
                meta.setLore(lore);
            }
            item.setItemMeta(meta);
        }
        return item;
    }
}
