package ru.bedwars.dev;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import ru.bedwars.arena.Arena;
import ru.bedwars.arena.ArenaManager;
import ru.bedwars.arena.ArenaState;
import ru.bedwars.arena.TeamColor;
import ru.bedwars.config.ConfigManager;
import ru.bedwars.game.GameManager;
import ru.bedwars.gui.DevMenu;
import ru.bedwars.listener.LobbyListener;
import ru.bedwars.npc.NpcManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class DevModeManager implements Listener {
    private static final String TOOL_MENU = "§e§lМеню разработчика";
    private static final String TOOL_COLOR_PREFIX = "§a§lЦвет команды: ";
    private static final String TOOL_BED_PREFIX = "§c§lКровать (";
    private static final String TOOL_SPAWN_PREFIX = "§b§lСпавн (";
    private static final String TOOL_BASE = "§f§l+ Спавнер базы";
    private static final String TOOL_DIAMOND = "§b§l+ Спавнер алмазов";
    private static final String TOOL_EMERALD = "§a§l+ Спавнер изумрудов";
    private static final String TOOL_NPC = "§6§l+ NPC (ПКМ Магазин / Shift+ПКМ Улучш.)";
    private static final String TOOL_EXIT = "§c§lВыйти из Dev-режима";

    private final ConfigManager configManager;
    private final ArenaManager arenaManager;
    private final NpcManager npcManager;

    // "" = общий режим разработчика, иначе ID редактируемой арены
    private final Map<UUID, String> devEditors = new ConcurrentHashMap<>();
    private final Map<UUID, TeamColor> selectedColors = new ConcurrentHashMap<>();

    public DevModeManager(ConfigManager configManager, ArenaManager arenaManager, NpcManager npcManager) {
        this.configManager = configManager;
        this.arenaManager = arenaManager;
        this.npcManager = npcManager;
    }

    public boolean isInDevMode(UUID uuid) {
        return devEditors.containsKey(uuid);
    }

    public String getEditedArenaId(UUID uuid) {
        String id = devEditors.get(uuid);
        return (id == null || id.isEmpty()) ? null : id;
    }

    public TeamColor getSelectedColor(UUID uuid) {
        TeamColor cached = selectedColors.get(uuid);
        if (cached != null) {
            return cached;
        }
        String arenaId = getEditedArenaId(uuid);
        Arena arena = arenaId != null ? arenaManager.getArena(arenaId) : null;
        if (arena != null && !arena.getTeamColors().isEmpty()) {
            TeamColor first = arena.getTeamColors().get(0);
            selectedColors.put(uuid, first);
            return first;
        }
        return TeamColor.GREEN;
    }

    public void remove(UUID uuid) {
        devEditors.remove(uuid);
        selectedColors.remove(uuid);
    }

    public void enterDevMode(Player player, String arenaId) {
        UUID uuid = player.getUniqueId();
        devEditors.put(uuid, arenaId != null ? arenaId : "");
        if (arenaId != null && !arenaId.isEmpty()) {
            Arena arena = arenaManager.getArena(arenaId);
            if (arena != null && !arena.getTeamColors().isEmpty()) {
                selectedColors.put(uuid, arena.getTeamColors().get(0));
            }
        }
        player.setGameMode(GameMode.CREATIVE);
        player.setAllowFlight(true);
        player.setFlying(true);
        giveDevHotbar(player);
    }

    public void exitDevMode(Player player) {
        remove(player.getUniqueId());
        player.setGameMode(GameMode.SURVIVAL);
        player.setFlying(false);
        player.setAllowFlight(false);
        player.getInventory().clear();
        Location lobby = configManager.getLobbySpawnLocation();
        if (lobby != null && player.getWorld().equals(lobby.getWorld())) {
            LobbyListener.giveLobbyItems(player);
        }
    }

    public void giveDevHotbar(Player player) {
        TeamColor color = getSelectedColor(player.getUniqueId());
        player.getInventory().setItem(0, DevMenu.makeItem(Material.BOOK, 1, (short) 0, TOOL_MENU,
                Arrays.asList("§7ПКМ — открыть меню разработчика")));
        player.getInventory().setItem(1, DevMenu.makeItem(Material.WOOL, 1, color.getWoolData(),
                TOOL_COLOR_PREFIX + color.getColoredName(),
                Arrays.asList("§7ПКМ — выбрать цвет и команды")));
        player.getInventory().setItem(2, DevMenu.makeItem(Material.BED, 1, (short) 0,
                TOOL_BED_PREFIX + color.getColoredName() + "§c§l)",
                Arrays.asList("§7ПКМ — отметить кровать выбранного цвета")));
        player.getInventory().setItem(3, DevMenu.makeItem(Material.COMPASS, 1, (short) 0,
                TOOL_SPAWN_PREFIX + color.getColoredName() + "§b§l)",
                Arrays.asList("§7ПКМ — спавн команды", "§7Shift+ПКМ — точка ожидания")));
        player.getInventory().setItem(4, DevMenu.makeItem(Material.IRON_INGOT, 1, (short) 0, TOOL_BASE,
                Arrays.asList("§7ПКМ — добавить спавнер базы")));
        player.getInventory().setItem(5, DevMenu.makeItem(Material.DIAMOND, 1, (short) 0, TOOL_DIAMOND,
                Arrays.asList("§7ПКМ — добавить спавнер алмазов")));
        player.getInventory().setItem(6, DevMenu.makeItem(Material.EMERALD, 1, (short) 0, TOOL_EMERALD,
                Arrays.asList("§7ПКМ — добавить спавнер изумрудов")));
        player.getInventory().setItem(7, DevMenu.makeItem(Material.GOLD_INGOT, 1, (short) 0, TOOL_NPC,
                Arrays.asList("§7ПКМ — Магазин", "§7Shift+ПКМ — Улучшения")));
        player.getInventory().setItem(8, DevMenu.makeItem(Material.REDSTONE, 1, (short) 0, TOOL_EXIT,
                Arrays.asList("§7ПКМ — выйти из режима разработчика")));
        player.updateInventory();
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        if (!isInDevMode(player.getUniqueId())) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null || !item.hasItemMeta() || !item.getItemMeta().hasDisplayName()) {
            return;
        }
        String name = item.getItemMeta().getDisplayName();
        if (TOOL_MENU.equals(name)) {
            event.setCancelled(true);
            openMainMenu(player);
        } else if (name.startsWith(TOOL_COLOR_PREFIX)) {
            event.setCancelled(true);
            openTeamsMenu(player);
        } else if (name.startsWith(TOOL_BED_PREFIX)) {
            event.setCancelled(true);
            Arena arena = requireEditedArena(player);
            if (arena != null) {
                setTeamBed(player, arena, getSelectedColor(player.getUniqueId()));
            }
        } else if (name.startsWith(TOOL_SPAWN_PREFIX)) {
            event.setCancelled(true);
            Arena arena = requireEditedArena(player);
            if (arena != null) {
                if (player.isSneaking()) {
                    player.openInventory(DevMenu.createWaitSpawn(arena));
                } else {
                    setTeamSpawn(player, arena, getSelectedColor(player.getUniqueId()));
                }
            }
        } else if (TOOL_BASE.equals(name)) {
            event.setCancelled(true);
            Arena arena = requireEditedArena(player);
            if (arena != null) {
                addSpawner(player, arena, "base");
            }
        } else if (TOOL_DIAMOND.equals(name)) {
            event.setCancelled(true);
            Arena arena = requireEditedArena(player);
            if (arena != null) {
                addSpawner(player, arena, "diamond");
            }
        } else if (TOOL_EMERALD.equals(name)) {
            event.setCancelled(true);
            Arena arena = requireEditedArena(player);
            if (arena != null) {
                addSpawner(player, arena, "emerald");
            }
        } else if (TOOL_NPC.equals(name)) {
            event.setCancelled(true);
            Arena arena = requireEditedArena(player);
            if (arena != null) {
                addNpc(player, arena, player.isSneaking() ? "upgrade" : "shop");
            }
        } else if (TOOL_EXIT.equals(name)) {
            event.setCancelled(true);
            exitDevMode(player);
            player.sendMessage("§eРежим разработчика выключен.");
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        String title = event.getView().getTitle();
        if (!DevMenu.isDevMenuTitle(title)) {
            return;
        }
        event.setCancelled(true);
        Player player = (Player) event.getWhoClicked();
        if (!configManager.isAdmin(player)) {
            player.closeInventory();
            return;
        }
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) {
            return;
        }

        int slot = event.getRawSlot();
        if (DevMenu.MAIN_TITLE.equals(title)) {
            handleMainMenuClick(player, slot);
        } else if (DevMenu.ARENAS_TITLE.equals(title)) {
            handleArenasMenuClick(player, slot, clicked, event.getClick());
        } else if (DevMenu.TEAMS_TITLE.equals(title)) {
            handleTeamsMenuClick(player, slot, event.getClick());
        } else if (DevMenu.WORLDS_TITLE.equals(title)) {
            handleWorldsMenuClick(player, slot, clicked);
        } else if (DevMenu.SPAWNERS_TITLE.equals(title)) {
            handleSpawnersMenuClick(player, slot, event.getClick());
        } else if (DevMenu.WAIT_SPAWN_TITLE.equals(title)) {
            handleWaitSpawnMenuClick(player, slot);
        } else if (DevMenu.COMMANDS_TITLE.equals(title)) {
            if (slot == 22) {
                openMainMenu(player);
            }
        }
    }

    private void handleMainMenuClick(Player player, int slot) {
        String id = getEditedArenaId(player.getUniqueId());
        Arena active = id != null ? arenaManager.getArena(id) : null;
        if (slot == 10) {
            player.openInventory(DevMenu.createArenas(arenaManager, id));
        } else if (slot == 11) {
            openTeamsMenu(player);
        } else if (slot == 12) {
            player.openInventory(DevMenu.createWorlds(arenaManager));
        } else if (slot == 14) {
            player.openInventory(DevMenu.createSpawners(active));
        } else if (slot == 15) {
            String worldName = player.getWorld().getName();
            boolean ok = arenaManager.saveWorldAsTemplate(worldName);
            player.sendMessage(ok
                    ? "§aМир §f" + worldName + " §aсохранён как шаблон!"
                    : "§cНе удалось сохранить шаблон мира §f" + worldName + "§c.");
            player.closeInventory();
        } else if (slot == 16) {
            player.openInventory(DevMenu.createCommands());
        }
    }

    private void handleArenasMenuClick(Player player, int slot, ItemStack clicked, ClickType click) {
        if (slot == 49) {
            openMainMenu(player);
            return;
        }
        if (clicked.getType() != Material.FIREWORK_CHARGE || !clicked.hasItemMeta() || !clicked.getItemMeta().hasDisplayName()) {
            return;
        }
        String rawName = ChatColor.stripColor(clicked.getItemMeta().getDisplayName()).replace("★ ", "").trim();
        Arena arena = arenaManager.getArena(rawName);
        if (arena == null) {
            return;
        }
        if (click == ClickType.SHIFT_RIGHT) {
            arenaManager.removeArena(arena.getId());
            player.sendMessage("§eАрена §f" + arena.getId() + " §eудалена.");
            if (arena.getId().equalsIgnoreCase(getEditedArenaId(player.getUniqueId()))) {
                devEditors.put(player.getUniqueId(), "");
            }
            player.openInventory(DevMenu.createArenas(arenaManager, getEditedArenaId(player.getUniqueId())));
            return;
        }
        enterDevMode(player, arena.getId());
        teleportToArenaEditWorld(player, arena);
        player.closeInventory();
        printArenaInfo(player, arena);
    }

    private void handleTeamsMenuClick(Player player, int slot, ClickType click) {
        if (slot == 22) {
            openMainMenu(player);
            return;
        }
        TeamColor[] all = TeamColor.values();
        if (slot < 0 || slot >= all.length) {
            return;
        }
        TeamColor color = all[slot];
        String id = getEditedArenaId(player.getUniqueId());
        Arena arena = id != null ? arenaManager.getArena(id) : null;

        if (click.isRightClick() && arena != null) {
            if (arena.getTeamColors().size() <= 2) {
                player.sendMessage("§cНа арене должно оставаться минимум 2 команды.");
                return;
            }
            if (arena.removeTeamColor(color)) {
                arenaManager.saveArenas();
                player.sendMessage("§eКоманда " + color.getColoredName() + " §eубрана из арены §f" + arena.getId() + "§e.");
                if (getSelectedColor(player.getUniqueId()) == color && !arena.getTeamColors().isEmpty()) {
                    selectedColors.put(player.getUniqueId(), arena.getTeamColors().get(0));
                }
                giveDevHotbar(player);
                openTeamsMenu(player);
            }
            return;
        }

        if (arena != null && !arena.getTeamColors().contains(color)) {
            arena.addTeamColor(color);
            arenaManager.saveArenas();
            player.sendMessage("§aКоманда " + color.getColoredName() + " §aдобавлена в арену §e" + arena.getId() + "§a!");
        }
        selectedColors.put(player.getUniqueId(), color);
        giveDevHotbar(player);
        player.sendMessage("§aВыбран цвет: " + color.getColoredName());
        openTeamsMenu(player);
    }

    private void handleWorldsMenuClick(Player player, int slot, ItemStack clicked) {
        if (slot == 49) {
            openMainMenu(player);
            return;
        }
        if (!clicked.hasItemMeta() || !clicked.getItemMeta().hasDisplayName()) {
            return;
        }
        String worldName = ChatColor.stripColor(clicked.getItemMeta().getDisplayName()).trim();
        teleportAdminToWorld(player, worldName);
        player.closeInventory();
    }

    private void handleSpawnersMenuClick(Player player, int slot, ClickType click) {
        if (slot == 22) {
            openMainMenu(player);
            return;
        }
        Arena arena = requireEditedArena(player);
        if (arena == null) {
            player.closeInventory();
            return;
        }
        if (slot == 10) {
            if (click.isRightClick()) {
                int removed = arena.clearSpawners("base");
                arenaManager.saveArenas();
                player.sendMessage("§eУдалено базовых спавнеров: §f" + removed);
            } else {
                addSpawner(player, arena, "base");
            }
            player.openInventory(DevMenu.createSpawners(arena));
        } else if (slot == 11) {
            if (click.isRightClick()) {
                int removed = arena.clearSpawners("diamond");
                arenaManager.saveArenas();
                player.sendMessage("§eУдалено спавнеров алмазов: §f" + removed);
            } else {
                addSpawner(player, arena, "diamond");
            }
            player.openInventory(DevMenu.createSpawners(arena));
        } else if (slot == 12) {
            if (click.isRightClick()) {
                int removed = arena.clearSpawners("emerald");
                arenaManager.saveArenas();
                player.sendMessage("§eУдалено спавнеров изумрудов: §f" + removed);
            } else {
                addSpawner(player, arena, "emerald");
            }
            player.openInventory(DevMenu.createSpawners(arena));
        } else if (slot == 14) {
            addNpc(player, arena, "shop");
            player.openInventory(DevMenu.createSpawners(arena));
        } else if (slot == 15) {
            addNpc(player, arena, "upgrade");
            player.openInventory(DevMenu.createSpawners(arena));
        } else if (slot == 16) {
            player.openInventory(DevMenu.createWaitSpawn(arena));
        }
    }

    private void handleWaitSpawnMenuClick(Player player, int slot) {
        Arena arena = requireEditedArena(player);
        if (arena == null) {
            player.closeInventory();
            return;
        }
        if (slot == 22) {
            player.openInventory(DevMenu.createSpawners(arena));
            return;
        }
        Location l = player.getLocation();
        if (slot == 11) {
            setWaitingSpawn(player, arena, l.getYaw(), l.getPitch());
        } else if (slot == 12) {
            setWaitingSpawn(player, arena, 180.0f, 0.0f);
        } else if (slot == 13) {
            setWaitingSpawn(player, arena, 0.0f, 0.0f);
        } else if (slot == 14) {
            setWaitingSpawn(player, arena, -90.0f, 0.0f);
        } else if (slot == 15) {
            setWaitingSpawn(player, arena, 90.0f, 0.0f);
        } else {
            return;
        }
        player.closeInventory();
    }

    private void openMainMenu(Player player) {
        String id = getEditedArenaId(player.getUniqueId());
        Arena active = id != null ? arenaManager.getArena(id) : null;
        player.openInventory(DevMenu.createMain(active, getSelectedColor(player.getUniqueId())));
    }

    private void openTeamsMenu(Player player) {
        String id = getEditedArenaId(player.getUniqueId());
        Arena active = id != null ? arenaManager.getArena(id) : null;
        player.openInventory(DevMenu.createTeams(active, getSelectedColor(player.getUniqueId())));
    }

    public boolean handleAdminCommand(Player player, String[] args) {
        if (args.length == 0) {
            return false;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (!isAdminSubcommand(sub)) {
            return false;
        }
        if (!configManager.isAdmin(player)) {
            player.sendMessage("§cУ вас нет прав для этой команды.");
            return true;
        }

        switch (sub) {
            case "dev":
                handleDev(player, args);
                return true;
            case "worlds":
                handleWorlds(player);
                return true;
            case "tp":
                handleTp(player, args);
                return true;
            case "create":
                handleCreate(player, args);
                return true;
            case "delete":
                handleDelete(player, args);
                return true;
            case "edit":
                handleEdit(player, args);
                return true;
            case "setwait": {
                Arena waitArena = requireEditedArena(player);
                if (waitArena != null) {
                    Location l = player.getLocation();
                    float yaw = l.getYaw();
                    float pitch = l.getPitch();
                    if (args.length >= 2) {
                        Float dirYaw = parseDirectionYaw(args[1]);
                        if (dirYaw == null) {
                            player.sendMessage("§cНаправление: §fпрямо | север | юг | восток | запад");
                            return true;
                        }
                        if (!Float.isNaN(dirYaw)) {
                            yaw = dirYaw;
                            pitch = 0.0f;
                        }
                    }
                    setWaitingSpawn(player, waitArena, yaw, pitch);
                }
                return true;
            }
            case "setspawn":
                handleSetSpawn(player, args);
                return true;
            case "setbed":
                handleSetBed(player, args);
                return true;
            case "addspawner":
                handleAddSpawner(player, args);
                return true;
            case "clearspawners":
                handleClearSpawners(player, args);
                return true;
            case "addnpc":
                handleAddNpc(player, args);
                return true;
            case "setlobby":
                handleSetLobby(player);
                return true;
            case "savetemplate":
                handleSaveTemplate(player, args);
                return true;
            case "info":
                handleInfo(player, args);
                return true;
            case "reload":
                handleReload(player);
                return true;
            default:
                return false;
        }
    }

    private boolean isAdminSubcommand(String sub) {
        switch (sub) {
            case "dev":
            case "worlds":
            case "tp":
            case "create":
            case "delete":
            case "edit":
            case "setwait":
            case "setspawn":
            case "setbed":
            case "addspawner":
            case "clearspawners":
            case "addnpc":
            case "setlobby":
            case "savetemplate":
            case "info":
            case "reload":
                return true;
            default:
                return false;
        }
    }

    private void handleDev(Player player, String[] args) {
        if (args.length >= 2) {
            Arena arena = arenaManager.getArena(args[1]);
            if (arena == null) {
                player.sendMessage("§cАрена §f" + args[1] + " §cне найдена.");
                return;
            }
            enterDevMode(player, arena.getId());
            player.sendMessage("§aРежим разработчика включён. Активная арена: §e" + arena.getId());
            printArenaInfo(player, arena);
            return;
        }
        if (isInDevMode(player.getUniqueId())) {
            exitDevMode(player);
            player.sendMessage("§eРежим разработчика выключен.");
        } else {
            enterDevMode(player, "");
            player.sendMessage("§aРежим разработчика включён! Откройте §eкнигу §aв слоте 1 для меню.");
        }
    }

    private void handleWorlds(Player player) {
        List<String> worlds = arenaManager.listAvailableWorlds();
        player.sendMessage("§eДоступные миры §7(" + worlds.size() + "):");
        for (String name : worlds) {
            boolean loaded = Bukkit.getWorld(name) != null;
            boolean hasTpl = arenaManager.hasTemplate(name);
            Arena linked = arenaManager.getArenaByWorld(name);
            StringBuilder tags = new StringBuilder();
            tags.append(loaded ? " §a[загружен]" : " §7[на диске]");
            if (hasTpl) {
                tags.append(" §b[шаблон]");
            }
            if (linked != null) {
                tags.append(" §d[").append(linked.getId()).append("]");
            }
            player.sendMessage("§7- §f" + name + tags);
        }
    }

    private void handleTp(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§cИспользование: /bw tp <world>");
            return;
        }
        teleportAdminToWorld(player, args[1]);
    }

    private void teleportAdminToWorld(Player player, String worldName) {
        World world = arenaManager.loadOrGetWorldForAdmin(worldName);
        if (world == null) {
            player.sendMessage("§cМир §f" + worldName + " §cне найден (нет папки с level.dat и шаблона).");
            return;
        }
        Location target;
        Arena arena = arenaManager.getArenaByWorld(worldName);
        if (worldName.equalsIgnoreCase(configManager.getLobbyWorld()) && configManager.getLobbySpawnLocation() != null) {
            target = configManager.getLobbySpawnLocation();
        } else if (arena != null) {
            target = new Location(world, arena.getDefaultSpawnX(), arena.getDefaultSpawnY(), arena.getDefaultSpawnZ(),
                    arena.getDefaultSpawnYaw(), arena.getDefaultSpawnPitch());
        } else {
            target = world.getSpawnLocation().clone().add(0.5, 1.0, 0.5);
            if (target.getY() < 10.0) {
                target.setY(80.0);
            }
        }
        GameManager.safeTeleport(player, target);
        player.setAllowFlight(true);
        player.setFlying(true);
        player.sendMessage("§aТелепорт в мир §f" + world.getName() + "§a.");
    }

    private void teleportToArenaEditWorld(Player player, Arena arena) {
        World world = arenaManager.loadOrGetWorldForAdmin(arena.getWorldName());
        if (world != null) {
            Location target = new Location(world, arena.getDefaultSpawnX(), arena.getDefaultSpawnY(), arena.getDefaultSpawnZ(),
                    arena.getDefaultSpawnYaw(), arena.getDefaultSpawnPitch());
            GameManager.safeTeleport(player, target);
            player.setAllowFlight(true);
            player.setFlying(true);
        } else {
            player.sendMessage("§eВнимание: мир §f" + arena.getWorldName() + " §eещё не найден на диске.");
        }
    }

    private void handleCreate(Player player, String[] args) {
        if (args.length < 6) {
            player.sendMessage("§cИспользование: /bw create <id> <world> <teamSize> <team1> <team2> [team3...]");
            return;
        }
        String id = args[1];
        if (arenaManager.getArena(id) != null) {
            player.sendMessage("§cАрена §f" + id + " §cуже существует.");
            return;
        }
        String worldName = args[2];
        int teamSize;
        try {
            teamSize = Math.max(1, Integer.parseInt(args[3]));
        } catch (NumberFormatException e) {
            player.sendMessage("§cРазмер команды должен быть числом.");
            return;
        }

        List<TeamColor> teams = new ArrayList<>();
        for (int i = 4; i < args.length; i++) {
            TeamColor tc = TeamColor.parse(args[i]);
            if (tc == null) {
                player.sendMessage("§cНеизвестный цвет команды: §f" + args[i]);
                return;
            }
            if (!teams.contains(tc)) {
                teams.add(tc);
            }
        }
        if (teams.size() < 2) {
            player.sendMessage("§cНужно указать минимум 2 разные команды.");
            return;
        }

        Location l = player.getLocation();
        double wx = l.getWorld().getName().equalsIgnoreCase(worldName) ? l.getX() : 0.5;
        double wy = l.getWorld().getName().equalsIgnoreCase(worldName) ? l.getY() : 100.0;
        double wz = l.getWorld().getName().equalsIgnoreCase(worldName) ? l.getZ() : 0.5;
        String mode = "Team (" + teamSize + "x" + teams.size() + ")";

        Arena arena = new Arena(
                id, worldName, worldName, wx, wy, wz, mode,
                teamSize, teams.size(), configManager.getDefaultMinPlayers(),
                ArenaState.WAITING, teams.toArray(new TeamColor[0])
        );
        arenaManager.addArena(arena);
        arenaManager.saveArenas();
        enterDevMode(player, arena.getId());
        player.sendMessage("§aАрена §e" + id + " §aсоздана и сохранена в arenas.yml!");
        printArenaInfo(player, arena);
    }

    private void handleDelete(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§cИспользование: /bw delete <id>");
            return;
        }
        Arena removed = arenaManager.removeArena(args[1]);
        if (removed == null) {
            player.sendMessage("§cАрена §f" + args[1] + " §cне найдена.");
            return;
        }
        for (Map.Entry<UUID, String> entry : devEditors.entrySet()) {
            if (removed.getId().equalsIgnoreCase(entry.getValue())) {
                devEditors.put(entry.getKey(), "");
            }
        }
        player.sendMessage("§eАрена §f" + removed.getId() + " §eудалена из arenas.yml.");
    }

    private void handleEdit(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§cИспользование: /bw edit <id>");
            return;
        }
        Arena arena = arenaManager.getArena(args[1]);
        if (arena == null) {
            player.sendMessage("§cАрена §f" + args[1] + " §cне найдена.");
            return;
        }
        enterDevMode(player, arena.getId());
        teleportToArenaEditWorld(player, arena);
        player.sendMessage("§aВы редактируете арену §e" + arena.getId() + "§a.");
        printArenaInfo(player, arena);
    }

    private void setWaitingSpawn(Player player, Arena arena, float yaw, float pitch) {
        Location l = player.getLocation();
        arena.setWaitingSpawn(l.getX(), l.getY(), l.getZ(), yaw, pitch);
        arenaManager.saveArenas();
        player.sendMessage("§aТочка ожидания арены §e" + arena.getId() + " §aобновлена: §f"
                + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ()
                + " §7| Взгляд: §e" + getCardinalName(yaw)
                + String.format(Locale.US, " §7(yaw=%.1f, pitch=%.1f)", yaw, pitch));
    }

    private static Float parseDirectionYaw(String raw) {
        String key = raw.trim().toLowerCase(Locale.ROOT);
        switch (key) {
            case "прямо":
            case "look":
            case "forward":
                return Float.NaN;
            case "север":
            case "north":
            case "n":
                return 180.0f;
            case "юг":
            case "south":
            case "s":
                return 0.0f;
            case "восток":
            case "east":
            case "e":
                return -90.0f;
            case "запад":
            case "west":
            case "w":
                return 90.0f;
            default:
                return null;
        }
    }

    private static String getCardinalName(float yaw) {
        float norm = yaw % 360.0f;
        if (norm < 0) {
            norm += 360.0f;
        }
        if (norm >= 315.0f || norm < 45.0f) {
            return "Юг";
        } else if (norm < 135.0f) {
            return "Запад";
        } else if (norm < 225.0f) {
            return "Север";
        } else {
            return "Восток";
        }
    }

    private void handleSetSpawn(Player player, String[] args) {
        Arena arena = requireEditedArena(player);
        if (arena == null) {
            return;
        }
        if (args.length < 2) {
            player.sendMessage("§cИспользование: /bw setspawn <color>");
            return;
        }
        TeamColor color = TeamColor.parse(args[1]);
        if (color == null) {
            player.sendMessage("§cНеизвестный цвет: §f" + args[1]);
            return;
        }
        setTeamSpawn(player, arena, color);
    }

    private void setTeamSpawn(Player player, Arena arena, TeamColor color) {
        if (!arena.getTeamColors().contains(color)) {
            arena.addTeamColor(color);
        }
        Arena.Coords coords = Arena.Coords.fromLocation(player.getLocation());
        arena.setTeamSpawnCoords(color, coords);
        arena.bindWorld(player.getWorld());
        arenaManager.saveArenas();
        player.sendMessage("§aСпавн команды " + color.getColoredName() + " §aсохранён: §f"
                + player.getLocation().getBlockX() + " " + player.getLocation().getBlockY() + " " + player.getLocation().getBlockZ());
    }

    private void handleSetBed(Player player, String[] args) {
        Arena arena = requireEditedArena(player);
        if (arena == null) {
            return;
        }
        if (args.length < 2) {
            player.sendMessage("§cИспользование: /bw setbed <color>");
            return;
        }
        TeamColor color = TeamColor.parse(args[1]);
        if (color == null) {
            player.sendMessage("§cНеизвестный цвет: §f" + args[1]);
            return;
        }
        setTeamBed(player, arena, color);
    }

    private void setTeamBed(Player player, Arena arena, TeamColor color) {
        Block bedBlock = findTargetBed(player);
        if (bedBlock == null) {
            player.sendMessage("§cНаведите прицел на кровать (до 6 блоков) или встаньте на неё.");
            return;
        }
        if (!arena.getTeamColors().contains(color)) {
            arena.addTeamColor(color);
        }
        arena.setTeamBedCoords(color, Arena.Coords.fromBlock(bedBlock.getLocation()));
        arena.bindWorld(bedBlock.getWorld());
        arenaManager.saveArenas();
        player.sendMessage("§aКровать команды " + color.getColoredName() + " §aсохранена: §f"
                + bedBlock.getX() + " " + bedBlock.getY() + " " + bedBlock.getZ());
    }

    private void handleAddSpawner(Player player, String[] args) {
        Arena arena = requireEditedArena(player);
        if (arena == null) {
            return;
        }
        if (args.length < 2) {
            player.sendMessage("§cИспользование: /bw addspawner <base|diamond|emerald>");
            return;
        }
        addSpawner(player, arena, args[1].toLowerCase(Locale.ROOT));
    }

    private void addSpawner(Player player, Arena arena, String type) {
        Block block = player.getLocation().getBlock();
        if (block.getType() == Material.AIR) {
            block = block.getRelative(0, -1, 0);
        }
        Arena.Coords coords = Arena.Coords.fromBlock(block.getLocation());

        switch (type) {
            case "base":
            case "iron":
                arena.addBaseSpawnerCoords(coords);
                player.sendMessage("§aДобавлен §fбазовый спавнер (железо/золото)§a: §e" + block.getX() + " " + block.getY() + " " + block.getZ());
                break;
            case "diamond":
                arena.addDiamondSpawnerCoords(coords);
                player.sendMessage("§aДобавлен §bспавнер алмазов§a: §e" + block.getX() + " " + block.getY() + " " + block.getZ());
                break;
            case "emerald":
                arena.addEmeraldSpawnerCoords(coords);
                player.sendMessage("§aДобавлен §2спавнер изумрудов§a: §e" + block.getX() + " " + block.getY() + " " + block.getZ());
                break;
            default:
                player.sendMessage("§cУкажите тип: §fbase§c, §fdiamond §cили §femerald§c.");
                return;
        }
        arena.bindWorld(player.getWorld());
        arenaManager.saveArenas();
    }

    private void handleClearSpawners(Player player, String[] args) {
        Arena arena = requireEditedArena(player);
        if (arena == null) {
            return;
        }
        if (args.length < 2) {
            player.sendMessage("§cИспользование: /bw clearspawners <base|diamond|emerald|all>");
            return;
        }
        int removed = arena.clearSpawners(args[1]);
        arenaManager.saveArenas();
        player.sendMessage("§eУдалено спавнеров (" + args[1] + "): §f" + removed);
    }

    private void handleAddNpc(Player player, String[] args) {
        Arena arena = requireEditedArena(player);
        if (arena == null) {
            return;
        }
        if (args.length < 2) {
            player.sendMessage("§cИспользование: /bw addnpc <shop|upgrade>");
            return;
        }
        addNpc(player, arena, args[1].toLowerCase(Locale.ROOT));
    }

    private void addNpc(Player player, Arena arena, String type) {
        Location loc = player.getLocation();
        Arena.Coords coords = Arena.Coords.fromLocation(loc);

        if (type.equals("shop")) {
            arena.addShopNpcCoords(coords);
            npcManager.spawnShopNpc(loc);
            arenaManager.saveArenas();
            player.sendMessage("§aNPC §eМагазин §aпоставлен и сохранён в arenas.yml.");
        } else if (type.equals("upgrade")) {
            arena.addUpgradeNpcCoords(coords);
            npcManager.spawnUpgradeNpc(loc);
            arenaManager.saveArenas();
            player.sendMessage("§aNPC §bУлучшения §aпоставлен и сохранён в arenas.yml.");
        } else {
            player.sendMessage("§cУкажите тип: §fshop §cили §fupgrade§c.");
        }
    }

    private void handleSetLobby(Player player) {
        Location loc = player.getLocation();
        configManager.setLobbySpawn(loc);
        loc.getWorld().setSpawnLocation(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
        player.sendMessage("§aСпавн лобби сохранён в config.yml: §f" + loc.getWorld().getName()
                + " " + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ());
    }

    private void handleSaveTemplate(Player player, String[] args) {
        String worldName = args.length >= 2 ? args[1] : player.getWorld().getName();
        boolean ok = arenaManager.saveWorldAsTemplate(worldName);
        if (ok) {
            player.sendMessage("§aМир §f" + worldName + " §aсохранён как шаблон в §etemplates/" + worldName + "§a!");
        } else {
            player.sendMessage("§cНе удалось сохранить шаблон мира §f" + worldName + "§c.");
        }
    }

    private void handleInfo(Player player, String[] args) {
        Arena arena = args.length >= 2 ? arenaManager.getArena(args[1]) : requireEditedArena(player);
        if (arena == null) {
            if (args.length >= 2) {
                player.sendMessage("§cАрена §f" + args[1] + " §cне найдена.");
            }
            return;
        }
        printArenaInfo(player, arena);
    }

    private void handleReload(Player player) {
        configManager.loadConfig();
        arenaManager.reloadArenas();
        player.sendMessage("§aКонфиги §econfig.yml §aи §earenas.yml §aперезагружены! Арен: §f" + arenaManager.getArenas().size());
    }

    private Arena requireEditedArena(Player player) {
        String id = getEditedArenaId(player.getUniqueId());
        if (id == null) {
            player.sendMessage("§cСначала выберите арену в §eкниге §c(или §f/bw edit <id>§c).");
            return null;
        }
        Arena arena = arenaManager.getArena(id);
        if (arena == null) {
            player.sendMessage("§cАрена §f" + id + " §cбольше не существует.");
            return null;
        }
        return arena;
    }

    private void printArenaInfo(Player player, Arena arena) {
        player.sendMessage("§8§m----------------------------------------");
        player.sendMessage("§eАрена: §f" + arena.getId() + " §7| Мир: §f" + arena.getWorldName() + " §7| Режим: §f" + arena.getModeName());
        player.sendMessage("§7Ожидание: §f" + String.format(Locale.US, "%.1f, %.1f, %.1f",
                arena.getDefaultSpawnX(), arena.getDefaultSpawnY(), arena.getDefaultSpawnZ())
                + " §7(§e" + getCardinalName(arena.getDefaultSpawnYaw()) + "§7, yaw="
                + String.format(Locale.US, "%.0f", arena.getDefaultSpawnYaw()) + ")"
                + " §7| Шаблон: " + (arenaManager.hasTemplate(arena.getWorldName()) ? "§aЕсть" : "§cНет"));
        for (TeamColor color : arena.getTeamColors()) {
            boolean hasSpawn = arena.getTeamSpawnCoords(color) != null;
            boolean hasBed = arena.getTeamBedCoords(color) != null;
            player.sendMessage("§7- " + color.getColoredName()
                    + " §7| спавн: " + (hasSpawn ? "§aOK" : "§cНЕТ")
                    + " §7| кровать: " + (hasBed ? "§aOK" : "§cНЕТ"));
        }
        player.sendMessage("§7Спавнеры: §fbase=" + arena.getBaseSpawnerCoords().size()
                + " §b diamond=" + arena.getDiamondSpawnerCoords().size()
                + " §a emerald=" + arena.getEmeraldSpawnerCoords().size());
        player.sendMessage("§7NPC: §eshop=" + arena.getShopNpcCoords().size()
                + " §b upgrade=" + arena.getUpgradeNpcCoords().size());
        player.sendMessage("§8§m----------------------------------------");
    }

    private Block findTargetBed(Player player) {
        Block target = player.getTargetBlock((Set<Material>) null, 6);
        if (target != null && target.getType() == Material.BED_BLOCK) {
            return target;
        }
        Block feet = player.getLocation().getBlock();
        if (feet.getType() == Material.BED_BLOCK) {
            return feet;
        }
        Block below = feet.getRelative(0, -1, 0);
        if (below.getType() == Material.BED_BLOCK) {
            return below;
        }
        return null;
    }
}
