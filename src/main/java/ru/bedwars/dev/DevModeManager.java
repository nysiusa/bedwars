package ru.bedwars.dev;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import ru.bedwars.arena.Arena;
import ru.bedwars.arena.ArenaManager;
import ru.bedwars.arena.ArenaState;
import ru.bedwars.arena.TeamColor;
import ru.bedwars.config.ConfigManager;
import ru.bedwars.game.GameManager;
import ru.bedwars.listener.LobbyListener;
import ru.bedwars.npc.NpcManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class DevModeManager {
    private final ConfigManager configManager;
    private final ArenaManager arenaManager;
    private final NpcManager npcManager;

    // "" = общий режим разработчика, иначе ID редактируемой арены
    private final Map<UUID, String> devEditors = new ConcurrentHashMap<>();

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

    public void remove(UUID uuid) {
        devEditors.remove(uuid);
    }

    public void enterDevMode(Player player, String arenaId) {
        devEditors.put(player.getUniqueId(), arenaId != null ? arenaId : "");
        player.setGameMode(GameMode.CREATIVE);
        player.setAllowFlight(true);
        player.setFlying(true);
    }

    public void exitDevMode(Player player) {
        devEditors.remove(player.getUniqueId());
        player.setGameMode(GameMode.SURVIVAL);
        player.setFlying(false);
        player.setAllowFlight(false);
        Location lobby = configManager.getLobbySpawnLocation();
        if (lobby != null && player.getWorld().equals(lobby.getWorld())) {
            LobbyListener.giveLobbyItems(player);
        }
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
            case "setwait":
                handleSetWait(player);
                return true;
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
            player.sendMessage("§aРежим разработчика включён (CREATIVE, защита блоков снята).");
            player.sendMessage("§7Подсказка: §f/bw edit <id>§7, §f/bw create <id> <world> <teamSize> <teams...>§7, §f/bw worlds§7, §f/bw tp <world>");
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
        String worldName = args[1];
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
            target = new Location(world, arena.getDefaultSpawnX(), arena.getDefaultSpawnY(), arena.getDefaultSpawnZ());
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
            TeamColor tc = parseTeam(args[i]);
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
        player.sendMessage("§aАрена §e" + id + " §aсоздана и сохранена в arenas.yml! Вы в режиме редактирования.");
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
        World world = arenaManager.loadOrGetWorldForAdmin(arena.getWorldName());
        if (world != null) {
            Location target = new Location(world, arena.getDefaultSpawnX(), arena.getDefaultSpawnY(), arena.getDefaultSpawnZ());
            GameManager.safeTeleport(player, target);
            player.setAllowFlight(true);
            player.setFlying(true);
        } else {
            player.sendMessage("§eВнимание: мир §f" + arena.getWorldName() + " §eещё не найден на диске.");
        }
        player.sendMessage("§aВы редактируете арену §e" + arena.getId() + "§a.");
        printArenaInfo(player, arena);
    }

    private void handleSetWait(Player player) {
        Arena arena = requireEditedArena(player);
        if (arena == null) {
            return;
        }
        Location l = player.getLocation();
        arena.setWaitingSpawn(l.getX(), l.getY(), l.getZ());
        arenaManager.saveArenas();
        player.sendMessage("§aТочка ожидания арены §e" + arena.getId() + " §aобновлена: §f"
                + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ());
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
        TeamColor color = parseTeam(args[1]);
        if (color == null || !arena.getTeamColors().contains(color)) {
            player.sendMessage("§cКоманда §f" + args[1] + " §cне принадлежит арене §e" + arena.getId() + "§c.");
            return;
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
        TeamColor color = parseTeam(args[1]);
        if (color == null || !arena.getTeamColors().contains(color)) {
            player.sendMessage("§cКоманда §f" + args[1] + " §cне принадлежит арене §e" + arena.getId() + "§c.");
            return;
        }
        Block bedBlock = findTargetBed(player);
        if (bedBlock == null) {
            player.sendMessage("§cНаведите прицел на кровать (до 6 блоков) или встаньте на неё.");
            return;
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
        String type = args[1].toLowerCase(Locale.ROOT);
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
        String type = args[1].toLowerCase(Locale.ROOT);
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
            player.sendMessage("§cСначала выберите арену командой §f/bw edit <id> §cили создайте новую §f/bw create ...");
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

    private static TeamColor parseTeam(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return TeamColor.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
