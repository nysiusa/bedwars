package ru.bedwars.kit;

import org.bukkit.Material;

import java.util.Arrays;
import java.util.List;

public enum KitType {
    RICH(0, Material.GOLD_INGOT, "Богач", 10000, Arrays.asList(
            "§7Удваивает положительные награды.",
            "§7Штраф за поражение не удваивается."
    )),
    WARRIOR(1, Material.STONE_SWORD, "Воин", 15000, Arrays.asList(
            "§7Каменный меч при старте и возрождении."
    )),
    TELEPORTER(2, Material.NETHER_STAR, "Телепортёр", 25000, Arrays.asList(
            "§7Три телепорта на базу за игру."
    )),
    RISEN(3, Material.OBSIDIAN, "Восставший из ада", 15000, Arrays.asList(
            "§7Одно возможное возрождение",
            "§7без кровати после смерти.",
            "§aШанс: 20%"
    )),
    BUILDER(4, Material.WOOL, "Строитель", 15000, Arrays.asList(
            "§764 шерсти в начале игры."
    )),
    RUNNER(5, Material.LEATHER_BOOTS, "Бегун", 12000, Arrays.asList(
            "§7Скорость I на 5 минут при старте."
    )),
    MEDIC(6, Material.POTION, "Медик", 20000, Arrays.asList(
            "§7Два исцеления всей команды."
    )),
    REGENERATOR(7, Material.POTION, "Регенератор", 20000, Arrays.asList(
            "§7После убийства врага:",
            "§aРегенерация I, 120 сек."
    )),
    SMUGGLER(8, Material.ENDER_CHEST, "Контрабандист", 20000, Arrays.asList(
            "§7Ресурсы в начале игры:",
            "§a32 железа + 4 золота"
    ));

    public static final String TELEPORT_ITEM_NAME = "§bТелепорт на базу";
    public static final String HEAL_ITEM_NAME = "§dИсцеление команды";

    private final int slot;
    private final Material icon;
    private final String displayName;
    private final int price;
    private final List<String> description;

    KitType(int slot, Material icon, String displayName, int price, List<String> description) {
        this.slot = slot;
        this.icon = icon;
        this.displayName = displayName;
        this.price = price;
        this.description = description;
    }

    public int getSlot() {
        return slot;
    }

    public Material getIcon() {
        return icon;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getPrice() {
        return price;
    }

    public List<String> getDescription() {
        return description;
    }

    public static KitType bySlot(int slot) {
        for (KitType kit : values()) {
            if (kit.slot == slot) {
                return kit;
            }
        }
        return null;
    }

    public static KitType parse(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        for (KitType kit : values()) {
            if (kit.name().equalsIgnoreCase(name)) {
                return kit;
            }
        }
        return null;
    }
}
