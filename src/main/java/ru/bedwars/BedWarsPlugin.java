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

        getServer().getPluginManager().registerEvents(new MenuListener(arenaManager, gameManager), this);
        getServer().getPluginManager().registerEvents(new LobbyListener(arenaManager, scoreboardManager, statsManager), this);
        getServer().getPluginManager().registerEvents(new GameListener(arenaManager, gameManager, configManager, devModeManager), this);
        getServer().getPluginManager().registerEvents(new ChatListener(arenaManager), this);
        getServer().getPluginManager().registerEvents(npcManager, this);
        getServer().getPluginManager().registerEvents(hologramManager, this);
        getServer().getPluginManager().registerEvents(worldEnv, this);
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
            if (args.length == 0 || args[0].equalsIgnoreCase("menu") || args[0].equalsIgnoreCase("arenas")) {
                player.openInventory(ArenaSelectorMenu.create(arenaManager));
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
            player.sendMessage("§dBedWars §7— игрокам: §f/bw menu§7, §f/bw team§7, §f/bw leave");
            if (configManager.isAdmin(player)) {
                player.sendMessage("§eАдмин/Dev: §f/bw dev [id]§7, §f/bw worlds§7, §f/bw tp <world>§7, §f/bw create <id> <world> <size> <teams...>§7, §f/bw delete <id>§7, §f/bw edit <id>§7, §f/bw setwait§7, §f/bw setspawn <color>§7, §f/bw setbed <color>§7, §f/bw addspawner <base|diamond|emerald>§7, §f/bw clearspawners <type>§7, §f/bw addnpc <shop|upgrade>§7, §f/bw savetemplate [world]§7, §f/bw setlobby§7, §f/bw info [id]§7, §f/bw reload");
            }
            return true;
        }
        return false;
    }

    public ArenaManager getArenaManager() {
        return arenaManager;
    }
}
