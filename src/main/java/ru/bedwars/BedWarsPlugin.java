package ru.bedwars;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import ru.bedwars.arena.Arena;
import ru.bedwars.arena.ArenaManager;
import ru.bedwars.arena.ArenaState;
import ru.bedwars.arena.TeamColor;
import ru.bedwars.config.ConfigManager;
import ru.bedwars.dev.DevModeManager;
import ru.bedwars.game.GameManager;
import ru.bedwars.game.Messages;
import ru.bedwars.gui.ArenaSelectorMenu;
import ru.bedwars.gui.TeamSelectorMenu;
import ru.bedwars.hologram.HologramManager;
import ru.bedwars.listener.ChatListener;
import ru.bedwars.listener.GameListener;
import ru.bedwars.listener.LobbyListener;
import ru.bedwars.listener.MenuListener;
import ru.bedwars.listener.WorldEnvironmentListener;
import ru.bedwars.npc.NpcManager;
import ru.bedwars.scoreboard.ScoreboardManager;
import ru.bedwars.security.ExploitGuardListener;
import ru.bedwars.stats.StatsManager;

public class BedWarsPlugin extends JavaPlugin {
    private ConfigManager configManager;
    private ArenaManager arenaManager;
    private StatsManager statsManager;
    private ScoreboardManager scoreboardManager;
    private HologramManager hologramManager;
    private GameManager gameManager;
    private NpcManager npcManager;
    private DevModeManager devModeManager;

    @Override
    public void onEnable() {
        this.configManager = new ConfigManager(this);
        this.arenaManager = new ArenaManager(configManager);
        this.arenaManager.restoreAllArenaTemplatesOnStartup(getLogger());
        this.statsManager = new StatsManager(this);
        this.statsManager.startAutoSaveTask();
        this.scoreboardManager = new ScoreboardManager(arenaManager, statsManager);
        this.hologramManager = new HologramManager(this, statsManager, configManager);
        this.npcManager = new NpcManager(arenaManager);
        this.gameManager = new GameManager(this, arenaManager, statsManager, scoreboardManager, configManager, npcManager);
        this.devModeManager = new DevModeManager(configManager, arenaManager, npcManager);

        WorldEnvironmentListener worldEnv = new WorldEnvironmentListener();
        Location lobbySpawn = configManager.getLobbySpawnLocation();
        if (lobbySpawn != null && lobbySpawn.getWorld() != null) {
            lobbySpawn.getWorld().setSpawnLocation(lobbySpawn.getBlockX(), lobbySpawn.getBlockY(), lobbySpawn.getBlockZ());
        }
        worldEnv.applyToAllLoadedWorlds();

        getServer().getPluginManager().registerEvents(new MenuListener(arenaManager, gameManager, statsManager), this);
        getServer().getPluginManager().registerEvents(new LobbyListener(arenaManager, scoreboardManager, statsManager), this);
        getServer().getPluginManager().registerEvents(new GameListener(this, arenaManager, gameManager, configManager, devModeManager), this);
        getServer().getPluginManager().registerEvents(new ChatListener(arenaManager), this);
        getServer().getPluginManager().registerEvents(npcManager, this);
        getServer().getPluginManager().registerEvents(hologramManager, this);
        getServer().getPluginManager().registerEvents(worldEnv, this);
        getServer().getPluginManager().registerEvents(devModeManager, this);
        getServer().getPluginManager().registerEvents(new ExploitGuardListener(), this);

        hologramManager.init();
        scoreboardManager.updateAll();
        getLogger().info("BedWars plugin enabled! Loaded " + arenaManager.getArenas().size() + " arenas.");
    }

    @Override
    public void onDisable() {
        for (Arena arena : arenaManager.getArenas()) {
            if (arena.getState() == ArenaState.INGAME || arena.getState() == ArenaState.ENDING) {
                gameManager.cleanupAndResetArena(arena);
            } else {
                arena.cancelTask();
            }
        }
        if (arenaManager != null) {
            arenaManager.unloadArenaWorldsWithoutSaving();
        }
        if (hologramManager != null) {
            hologramManager.stopRefreshTask();
            hologramManager.clearManagedStands();
        }
        if (statsManager != null) {
            statsManager.close();
        }
        getLogger().info("BedWars plugin disabled.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Только для игроков.");
            return true;
        }
        Player player = (Player) sender;
        String name = command.getName().toLowerCase();

        if (name.equals("spawn")) {
            if (arenaManager.getPlayerArena(player.getUniqueId()) == null) {
                Location lobbySpawn = configManager.getLobbySpawnLocation();
                if (lobbySpawn != null) {
                    GameManager.safeTeleport(player, lobbySpawn);
                }
            }
            return true;
        }

        if (name.equals("arenas")) {
            player.openInventory(ArenaSelectorMenu.create(arenaManager));
            return true;
        }

        if (name.equals("teams")) {
            Arena arena = arenaManager.getPlayerArena(player.getUniqueId());
            if (arena == null) {
                player.sendMessage("§cВы сейчас не находитесь на арене. Используйте /arenas.");
                return true;
            }
            player.openInventory(TeamSelectorMenu.create(arena));
            return true;
        }

        if (name.equals("bw")) {
            if (args.length > 0 && devModeManager.handleAdminCommand(player, args)) {
                return true;
            }
            if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
                sendCleanHelp(player);
                return true;
            }
            if (args[0].equalsIgnoreCase("menu") || args[0].equalsIgnoreCase("arenas")) {
                player.openInventory(ArenaSelectorMenu.create(arenaManager));
                return true;
            }
            if (args[0].equalsIgnoreCase("gui")) {
                String mode = args.length >= 2 ? args[1] : null;
                player.openInventory(ArenaSelectorMenu.create(arenaManager, mode));
                return true;
            }
            if (args[0].equalsIgnoreCase("fastjoin")) {
                String mode = args.length >= 2 ? args[1] : null;
                Arena best = arenaManager.findQuickJoinArena(mode);
                if (best == null) {
                    player.sendMessage("§cСейчас нет доступных арен для быстрого входа.");
                    return true;
                }
                TeamColor team = best.pickRandomAvailableTeam();
                gameManager.joinArenaWithTeam(player, best, team);
                return true;
            }
            if (args[0].equalsIgnoreCase("join")) {
                if (args.length < 3) {
                    player.sendMessage("§cИспользование: /bw join {имя арены} {имя команды}");
                    return true;
                }
                Arena target = arenaManager.getArena(args[1]);
                if (target == null) {
                    player.sendMessage("§cАрена §f" + args[1] + " §cне найдена.");
                    return true;
                }
                TeamColor color = TeamColor.parse(args[2]);
                if (color == null) {
                    player.sendMessage("§cКоманда §f" + args[2] + " §cне найдена.");
                    return true;
                }
                gameManager.joinArenaWithTeam(player, target, color);
                return true;
            }
            if (args[0].equalsIgnoreCase("rjoin")) {
                if (args.length < 2) {
                    player.sendMessage("§cИспользование: /bw rjoin {имя арены}");
                    return true;
                }
                Arena target = arenaManager.getArena(args[1]);
                if (target == null) {
                    player.sendMessage("§cАрена §f" + args[1] + " §cне найдена.");
                    return true;
                }
                TeamColor randomTeam = target.pickRandomAvailableTeam();
                gameManager.joinArenaWithTeam(player, target, randomTeam);
                return true;
            }
            if (args[0].equalsIgnoreCase("spectate")) {
                if (args.length < 2) {
                    player.sendMessage("§cИспользование: /bw spectate {имя арены}");
                    return true;
                }
                Arena target = arenaManager.getArena(args[1]);
                if (target == null) {
                    player.sendMessage("§cАрена §f" + args[1] + " §cне найдена.");
                    return true;
                }
                gameManager.joinSpectator(player, target, null);
                return true;
            }
            if (args[0].equalsIgnoreCase("pspectate")) {
                if (args.length < 2) {
                    player.sendMessage("§cИспользование: /bw pspectate {name or uuid of online player}");
                    return true;
                }
                Player targetPlayer = findOnlinePlayer(args[1]);
                if (targetPlayer == null) {
                    player.sendMessage("§cИгрок §f" + args[1] + " §cне найден в сети.");
                    return true;
                }
                Arena targetArena = arenaManager.getPlayerArena(targetPlayer.getUniqueId());
                if (targetArena == null || targetArena.getState() != ArenaState.INGAME) {
                    player.sendMessage("§cЭтот игрок сейчас не находится в активной игре.");
                    return true;
                }
                gameManager.joinSpectator(player, targetArena, targetPlayer.getLocation());
                return true;
            }
            if (args[0].equalsIgnoreCase("team") || args[0].equalsIgnoreCase("teams")) {
                Arena arena = arenaManager.getPlayerArena(player.getUniqueId());
                if (arena == null) {
                    player.sendMessage("§cСначала выберите арену через /arenas.");
                    return true;
                }
                player.openInventory(TeamSelectorMenu.create(arena));
                return true;
            }
            if (args[0].equalsIgnoreCase("leave")) {
                Arena arena = arenaManager.getPlayerArena(player.getUniqueId());
                boolean wasWaiting = arena != null && arena.getState().isJoinable();
                boolean wasInGame = arena != null && arena.getState() == ArenaState.INGAME;
                arenaManager.leaveArena(player);
                LobbyListener.giveLobbyItems(player);
                scoreboardManager.update(player);
                player.sendMessage(Messages.LEFT_ARENA);
                if (wasWaiting) {
                    gameManager.broadcast(arena, Messages.playerLeftWaiting(player.getName(), arena.getOnlineCount(), arena.getMaxPlayers()));
                    gameManager.updateArenaScoreboards(arena);
                } else if (wasInGame) {
                    gameManager.broadcast(arena, Messages.playerLeftGame(player.getName()));
                    gameManager.checkWin(arena);
                }
                return true;
            }
            if (args[0].equalsIgnoreCase("pos")) {
                Location l = player.getLocation();
                player.sendMessage(String.format(
                        "§d[Pos] §7Мир: §f%s §7| X: §a%d §7Y: §a%d §7Z: §a%d §7(%.2f, %.2f, %.2f | yaw=%.1f pitch=%.1f)",
                        l.getWorld().getName(),
                        l.getBlockX(), l.getBlockY(), l.getBlockZ(),
                        l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()
                ));
                return true;
            }
            if (args[0].equalsIgnoreCase("start")) {
                Arena arena = arenaManager.getPlayerArena(player.getUniqueId());
                if (arena == null) {
                    player.sendMessage("§cВы не на арене.");
                    return true;
                }
                gameManager.startGame(arena);
                return true;
            }
            if (args[0].equalsIgnoreCase("npc") && args.length >= 2) {
                if (args[1].equalsIgnoreCase("shop")) {
                    npcManager.spawnShopNpc(player.getLocation());
                    player.sendMessage("§aЖитель §eМагазин §aпоставлен на ваших координатах.");
                    return true;
                }
                if (args[1].equalsIgnoreCase("upgrade")) {
                    npcManager.spawnUpgradeNpc(player.getLocation());
                    player.sendMessage("§aЖитель §bУлучшения §aпоставлен на ваших координатах.");
                    return true;
                }
            }
            if (args[0].equalsIgnoreCase("cleanstands")) {
                int removed = hologramManager.cleanUnmanagedStands(player.getWorld());
                hologramManager.refresh();
                player.sendMessage("§aУдалено старых стендов: §e" + removed);
                return true;
            }
            if (args[0].equalsIgnoreCase("toprefresh")) {
                statsManager.flushDirtyAsync();
                hologramManager.updateTexts();
                player.sendMessage("§aГолограммы топов обновлены.");
                return true;
            }
            sendCleanHelp(player);
            return true;
        }
        return false;
    }

    private void sendCleanHelp(Player player) {
        player.sendMessage("§e/bw join {имя арены} {имя команды} §7- зайти на арену в определённую команду");
        player.sendMessage("§e/bw rjoin {имя арены} §7- зайти на арену в случайную команду");
        player.sendMessage("§e/bw spectate {имя арены} §7- зайти на арену в качестве наблюдателя");
        player.sendMessage("§e/bw pspectate {name or uuid of online player} §7- зайти на арену для наблюдения за игроком");
        player.sendMessage("§e/bw gui {режим} §7- открывает gui для выбора арены");
        player.sendMessage("§e/bw fastjoin {режим} §7- зайти на самую заполненную доступную арену");
        if (configManager.isAdmin(player)) {
            player.sendMessage("§dАдмин: §f/bw dev §7— открыть меню и инструменты разработчика");
        }
    }

    private Player findOnlinePlayer(String query) {
        Player byName = Bukkit.getPlayerExact(query);
        if (byName != null) {
            return byName;
        }
        try {
            java.util.UUID uuid = java.util.UUID.fromString(query);
            return Bukkit.getPlayer(uuid);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public ArenaManager getArenaManager() {
        return arenaManager;
    }
}
