package ru.bedwars.game;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import ru.bedwars.arena.Arena;
import ru.bedwars.arena.ArenaManager;
import ru.bedwars.arena.ArenaState;
import ru.bedwars.arena.TeamColor;
import ru.bedwars.listener.LobbyListener;
import ru.bedwars.scoreboard.ScoreboardManager;
import ru.bedwars.stats.PlayerStats;
import ru.bedwars.stats.StatsManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public class GameManager {
    private static final BlockFace[] HORIZONTAL_FACES = {
            BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST
    };

    private final Plugin plugin;
    private final ArenaManager arenaManager;
    private final StatsManager statsManager;
    private final ScoreboardManager scoreboardManager;

    public GameManager(Plugin plugin, ArenaManager arenaManager, StatsManager statsManager,
                       ScoreboardManager scoreboardManager) {
        this.plugin = plugin;
        this.arenaManager = arenaManager;
        this.statsManager = statsManager;
        this.scoreboardManager = scoreboardManager;
    }

    public void checkStartCountdown(Arena arena) {
        if (arena.getState() != ArenaState.WAITING) {
            return;
        }
        if (!arena.canStartWithCurrentTeams()) {
            if (arena.getOnlineCount() >= arena.getMinPlayersToStart()) {
                broadcast(arena, "§cВсе игроки в одной команде! Выберите разные команды для старта.");
            }
            return;
        }

        arena.setState(ArenaState.STARTING);
        arena.setCountdownSeconds(10);
        broadcast(arena, "§eНабрано достаточно игроков! Игра начнётся через §a10 §eсекунд.");

        arena.cancelTask();
        arena.setTask(new BukkitRunnable() {
            @Override
            public void run() {
                if (arena.getState() != ArenaState.STARTING) {
                    cancel();
                    return;
                }
                if (!arena.canStartWithCurrentTeams()) {
                    arena.setState(ArenaState.WAITING);
                    arena.setCountdownSeconds(10);
                    for (UUID uuid : arena.getPlayers()) {
                        Player p = Bukkit.getPlayer(uuid);
                        if (p != null) {
                            p.setLevel(0);
                            p.setExp(0.0f);
                        }
                    }
                    String reason = arena.getOnlineCount() < arena.getMinPlayersToStart()
                            ? "§cНедостаточно игроков для старта. Отсчёт отменён."
                            : "§cВсе игроки находятся в одной команде! Отсчёт остановлен.";
                    broadcast(arena, reason);
                    cancel();
                    return;
                }

                int sec = arena.getCountdownSeconds();
                for (UUID uuid : arena.getPlayers()) {
                    Player p = Bukkit.getPlayer(uuid);
                    if (p != null) {
                        p.setLevel(sec);
                        p.setExp(Math.max(0.0f, Math.min(1.0f, sec / 10.0f)));
                        if (sec > 0) {
                            p.playSound(p.getLocation(), Sound.NOTE_PLING, 1.0f, sec <= 3 ? 1.5f : 1.0f);
                        }
                    }
                }

                if (sec == 10 || (sec <= 5 && sec >= 1)) {
                    broadcast(arena, "§eИгра начнётся через §c" + sec + " §eсек.");
                }

                if (sec <= 0) {
                    cancel();
                    startGame(arena);
                    return;
                }

                arena.setCountdownSeconds(sec - 1);
            }
        }.runTaskTimer(plugin, 0L, 20L));
    }

    public void startGame(Arena arena) {
        World world = arenaManager.getOrLoadArenaWorld(arena);
        if (world == null) {
            broadcast(arena, "§cОшибка: мир арены не найден!");
            arena.resetGameState();
            return;
        }

        arena.setState(ArenaState.INGAME);
        arena.resetSpawnerTicks();
        arenaManager.ensureArenaPointsLoaded(arena, world);

        for (UUID uuid : new ArrayList<>(arena.getPlayers())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null) {
                arena.removePlayer(uuid);
                continue;
            }
            statsManager.get(uuid).incrementGames();
            statsManager.markDirty(uuid);

            TeamColor team = arena.autoAssignTeam(player);
            Location spawn = team != null ? arena.getTeamSpawn(team) : null;
            if (spawn == null) {
                spawn = new Location(world, arena.getDefaultSpawnX() + 0.5, 65.0, arena.getDefaultSpawnZ() + 0.5);
            }

            player.getInventory().clear();
            player.getInventory().setArmorContents(null);
            player.getEnderChest().clear();
            player.setLevel(0);
            player.setExp(0.0f);
            player.setHealth(player.getMaxHealth());
            player.setFoodLevel(20);
            player.setSaturation(20.0f);
            player.setFireTicks(0);
            player.setGameMode(GameMode.SURVIVAL);
            player.setAllowFlight(false);
            player.setFlying(false);
            safeTeleport(player, spawn);
            player.playSound(spawn, Sound.ENDERDRAGON_GROWL, 0.7f, 1.0f);

            if (team != null) {
                player.sendMessage("§aИгра началась! Вы играете за команду " + team.getColoredName() + "§a.");
            } else {
                player.sendMessage("§aИгра началась!");
            }
        }

        updateArenaScoreboards(arena);
        broadcast(arena, "§eЗащищайте свою кровать и уничтожьте кровати врагов!");

        arena.cancelTask();
        arena.setTask(new BukkitRunnable() {
            @Override
            public void run() {
                if (arena.getState() != ArenaState.INGAME) {
                    cancel();
                    return;
                }
                tickSpawners(arena);
            }
        }.runTaskTimer(plugin, 20L, 20L));
    }

    private void tickSpawners(Arena arena) {
        int tick = arena.incrementAndGetSpawnerTicks();
        boolean dropGold = (tick % 5 == 0);

        for (Location spawner : arena.getSpawners()) {
            World world = spawner.getWorld();
            if (world == null) {
                continue;
            }
            double cx = spawner.getBlockX() + 0.5;
            double cy = spawner.getBlockY();
            double cz = spawner.getBlockZ() + 0.5;

            List<Player> standing = new ArrayList<>();
            for (UUID uuid : arena.getPlayers()) {
                if (!arena.isAlivePlayer(uuid) || arena.getRespawning().contains(uuid)) {
                    continue;
                }
                Player p = Bukkit.getPlayer(uuid);
                if (p == null || !world.equals(p.getWorld())) {
                    continue;
                }
                Location pl = p.getLocation();
                if (Math.abs(pl.getX() - cx) <= 1.35
                        && Math.abs(pl.getZ() - cz) <= 1.35
                        && Math.abs(pl.getY() - cy) <= 1.6) {
                    standing.add(p);
                }
            }

            if (!standing.isEmpty()) {
                for (Player p : standing) {
                    p.getInventory().addItem(new ItemStack(Material.IRON_INGOT, 1));
                    if (dropGold) {
                        p.getInventory().addItem(new ItemStack(Material.GOLD_INGOT, 1));
                    }
                }
            } else {
                Location dropLoc = new Location(world, cx, cy + 1.0, cz);
                int nearbyItems = 0;
                for (Entity ent : world.getNearbyEntities(dropLoc, 1.5, 1.5, 1.5)) {
                    if (ent instanceof Item) {
                        nearbyItems += ((Item) ent).getItemStack().getAmount();
                    }
                }
                if (nearbyItems < 48) {
                    Item iron = world.dropItem(dropLoc, new ItemStack(Material.IRON_INGOT, 1));
                    iron.setVelocity(new Vector(0, 0.08, 0));
                    if (dropGold) {
                        Item gold = world.dropItem(dropLoc, new ItemStack(Material.GOLD_INGOT, 1));
                        gold.setVelocity(new Vector(0, 0.08, 0));
                    }
                }
            }
        }
    }

    public boolean handleBedBreak(Player breaker, Block block, Arena arena) {
        if (block.getType() != Material.BED_BLOCK) {
            return false;
        }
        TeamColor ownerTeam = findBedTeam(arena, block);
        if (ownerTeam == null) {
            return false;
        }

        TeamColor breakerTeam = arena.getPlayerTeam(breaker.getUniqueId());
        if (ownerTeam == breakerTeam) {
            breaker.sendMessage("§cВы не можете сломать свою кровать!");
            return true;
        }

        if (!arena.isBedAlive(ownerTeam)) {
            return true;
        }

        Block otherHalf = findOtherBedHalf(block);
        saveAndClearBedBlock(arena, block);
        if (otherHalf != null) {
            saveAndClearBedBlock(arena, otherHalf);
        }

        arena.setBedAlive(ownerTeam, false);
        arena.addMatchBed(breaker.getUniqueId());
        arena.addMatchCoins(breaker.getUniqueId(), StatsManager.COINS_BED_BREAK);

        PlayerStats breakerStats = statsManager.get(breaker.getUniqueId());
        breakerStats.incrementBedsBroken();
        breakerStats.addCoins(StatsManager.COINS_BED_BREAK);
        statsManager.markDirty(breaker.getUniqueId());

        breaker.sendMessage("§6+" + StatsManager.COINS_BED_BREAK + " монет §7за разрушение кровати!");
        broadcast(arena, "§cКровать команды " + ownerTeam.getColoredName() + " §cбыла сломана игроком §f" + breaker.getName() + "§c!");

        for (UUID uuid : arena.getPlayers()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) {
                p.playSound(p.getLocation(), Sound.WITHER_DEATH, 0.8f, 1.0f);
            }
        }
        updateArenaScoreboards(arena);
        return true;
    }

    @SuppressWarnings("deprecation")
    private void saveAndClearBedBlock(Arena arena, Block block) {
        arena.getBrokenBedBlocks().add(new Arena.SavedBlock(
                block.getLocation().clone(),
                block.getTypeId(),
                block.getData()
        ));
        block.setType(Material.AIR, false);
    }

    private TeamColor findBedTeam(Arena arena, Block brokenBlock) {
        Block otherHalf = findOtherBedHalf(brokenBlock);
        for (TeamColor color : arena.getTeamColors()) {
            Location bedLoc = arena.getTeamBed(color);
            if (bedLoc == null) {
                continue;
            }
            if (sameBlock(bedLoc, brokenBlock.getLocation())
                    || (otherHalf != null && sameBlock(bedLoc, otherHalf.getLocation()))) {
                return color;
            }
        }
        return null;
    }

    private Block findOtherBedHalf(Block bedBlock) {
        for (BlockFace face : HORIZONTAL_FACES) {
            Block rel = bedBlock.getRelative(face);
            if (rel.getType() == Material.BED_BLOCK) {
                return rel;
            }
        }
        return null;
    }

    public void handlePlayerDeath(Player player, Arena arena, UUID killerUuid, String message) {
        if (arena.getState() != ArenaState.INGAME) {
            return;
        }
        UUID uuid = player.getUniqueId();
        if (arena.getSpectators().contains(uuid) || arena.getRespawning().contains(uuid)) {
            return;
        }

        if (killerUuid != null && !killerUuid.equals(uuid) && arena.hasPlayer(killerUuid)) {
            Player killer = Bukkit.getPlayer(killerUuid);
            if (killer != null && killer.isOnline() && arena.isAlivePlayer(killerUuid)) {
                transferLootToKiller(player, killer);
            }
        }

        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        player.setHealth(player.getMaxHealth());
        player.setFoodLevel(20);
        player.setFireTicks(0);

        arena.addMatchDeath(uuid);
        statsManager.get(uuid).incrementDeaths();
        statsManager.markDirty(uuid);

        TeamColor team = arena.getPlayerTeam(uuid);
        boolean canRespawn = team != null && arena.isBedAlive(team);

        if (killerUuid != null && !killerUuid.equals(uuid) && arena.hasPlayer(killerUuid)) {
            int reward = canRespawn ? StatsManager.COINS_KILL : StatsManager.COINS_FINAL_KILL;
            arena.addMatchKill(killerUuid);
            arena.addMatchCoins(killerUuid, reward);
            PlayerStats kStats = statsManager.get(killerUuid);
            kStats.incrementKills();
            kStats.addCoins(reward);
            statsManager.markDirty(killerUuid);

            Player killer = Bukkit.getPlayer(killerUuid);
            if (killer != null) {
                killer.sendMessage("§6+" + reward + " монет §7за " + (canRespawn ? "убийство!" : "финальное убийство!"));
            }
        }

        if (canRespawn) {
            arena.getRespawning().add(uuid);
            player.setGameMode(GameMode.SPECTATOR);
            Location up = player.getLocation();
            if (up.getY() < 40) {
                Location spawn = arena.getTeamSpawn(team);
                if (spawn != null) {
                    safeTeleport(player, spawn.clone().add(0, 8, 0));
                }
            }
            broadcast(arena, message);
            updateArenaScoreboards(arena);

            new BukkitRunnable() {
                int left = 5;

                @Override
                public void run() {
                    if (arena.getState() != ArenaState.INGAME || !arena.hasPlayer(uuid) || !player.isOnline()) {
                        arena.getRespawning().remove(uuid);
                        cancel();
                        return;
                    }
                    if (left <= 0) {
                        arena.getRespawning().remove(uuid);
                        Location spawn = arena.getTeamSpawn(team);
                        if (spawn != null) {
                            safeTeleport(player, spawn);
                        }
                        player.setGameMode(GameMode.SURVIVAL);
                        player.setHealth(player.getMaxHealth());
                        player.setFoodLevel(20);
                        player.setLevel(0);
                        player.setExp(0.0f);
                        player.sendMessage("§aВы возродились!");
                        player.playSound(player.getLocation(), Sound.LEVEL_UP, 0.7f, 1.3f);
                        cancel();
                        return;
                    }
                    player.setLevel(left);
                    player.sendMessage("§eВы возродитесь через §c" + left + " §eсек.");
                    left--;
                }
            }.runTaskTimer(plugin, 0L, 20L);
        } else {
            arena.getSpectators().add(uuid);
            player.setGameMode(GameMode.SPECTATOR);
            Location spawn = team != null ? arena.getTeamSpawn(team) : null;
            if (spawn != null && player.getLocation().getY() < 40) {
                safeTeleport(player, spawn.clone().add(0, 8, 0));
            }
            broadcast(arena, message + " §c§lФИНАЛЬНОЕ УБИЙСТВО!");
            player.sendMessage("§cВаша кровать разрушена, вы выбыли из игры!");
            updateArenaScoreboards(arena);
            checkWin(arena);
        }
    }

    public void checkWin(Arena arena) {
        if (arena.getState() != ArenaState.INGAME) {
            return;
        }
        Set<TeamColor> aliveTeams = new HashSet<>();
        for (UUID uuid : arena.getPlayers()) {
            if (!arena.isAlivePlayer(uuid)) {
                continue;
            }
            TeamColor team = arena.getPlayerTeam(uuid);
            if (team != null) {
                aliveTeams.add(team);
            }
        }

        if (aliveTeams.size() <= 1) {
            TeamColor winner = aliveTeams.isEmpty() ? null : aliveTeams.iterator().next();
            endGame(arena, winner);
        }
    }

    public void endGame(Arena arena, TeamColor winner) {
        arena.setState(ArenaState.ENDING);
        arena.cancelTask();

        if (winner != null) {
            broadcast(arena, "§6§lПОБЕДА! §eКоманда " + winner.getColoredName() + " §eпобедила в игре!");
        } else {
            broadcast(arena, "§eИгра завершена!");
        }

        for (UUID uuid : arena.getPlayers()) {
            TeamColor team = arena.getPlayerTeam(uuid);
            PlayerStats stats = statsManager.get(uuid);
            if (winner != null && team == winner) {
                stats.incrementWins();
                stats.addCoins(StatsManager.COINS_WIN);
                arena.addMatchCoins(uuid, StatsManager.COINS_WIN);
                statsManager.markDirty(uuid);
            } else if (winner != null) {
                stats.addCoins(StatsManager.COINS_LOSS);
                arena.addMatchCoins(uuid, StatsManager.COINS_LOSS);
                statsManager.markDirty(uuid);
            }

            Player p = Bukkit.getPlayer(uuid);
            if (p != null) {
                p.playSound(p.getLocation(), Sound.LEVEL_UP, 1.0f, 1.0f);
                sendEndSummary(p, arena, stats);
            }
        }
        statsManager.flushDirtyAsync();

        new BukkitRunnable() {
            @Override
            public void run() {
                cleanupAndResetArena(arena);
            }
        }.runTaskLater(plugin, 100L);
    }

    private void sendEndSummary(Player p, Arena arena, PlayerStats totalStats) {
        UUID uuid = p.getUniqueId();
        int kills = arena.getMatchKills(uuid);
        int deaths = arena.getMatchDeaths(uuid);
        int beds = arena.getMatchBeds(uuid);
        int coinsDelta = arena.getMatchCoins(uuid);
        double kd = deaths == 0 ? kills : ((double) kills / deaths);
        String kdStr = String.format(Locale.US, "%.2f", kd);
        String coinsStr = (coinsDelta >= 0 ? "§a+" + coinsDelta : "§c" + coinsDelta);

        p.sendMessage("§8§m----------------------------------------");
        p.sendMessage("§a§lИтоги игры §7(" + arena.getMapName() + ")");
        p.sendMessage("§7Сломано кроватей: §e" + beds);
        p.sendMessage("§7Убийств: §a" + kills + " §7| Смертей: §c" + deaths + " §7| K/D: §f" + kdStr);
        p.sendMessage("§7Монеты за игру: " + coinsStr + " §7(Баланс: §e" + totalStats.getCoins() + "§7)");
        p.sendMessage("§8§m----------------------------------------");
    }

    @SuppressWarnings("deprecation")
    public void cleanupAndResetArena(Arena arena) {
        Location lobbySpawn = ArenaManager.getLobbySpawnLocation();
        List<Player> returned = new ArrayList<>();
        for (UUID uuid : new ArrayList<>(arena.getPlayers())) {
            arenaManager.clearPlayerArena(uuid);
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline()) {
                p.getInventory().clear();
                p.getInventory().setArmorContents(null);
                p.getEnderChest().clear();
                p.setGameMode(GameMode.SURVIVAL);
                p.setAllowFlight(false);
                p.setFlying(false);
                p.setLevel(0);
                p.setExp(0.0f);
                p.setHealth(p.getMaxHealth());
                p.setFoodLevel(20);
                if (lobbySpawn != null) {
                    safeTeleport(p, lobbySpawn);
                }
                LobbyListener.giveLobbyItems(p);
                returned.add(p);
            }
        }

        boolean restoredFromTemplate = arenaManager.hasTemplate(arena.getWorldName())
                && arenaManager.restoreWorldFromTemplate(arena);

        if (!restoredFromTemplate) {
            World world = Bukkit.getWorld(arena.getWorldName());
            if (world != null) {
                for (Location loc : arena.getOpenedChests()) {
                    org.bukkit.block.BlockState state = loc.getBlock().getState();
                    if (state instanceof org.bukkit.block.Chest) {
                        ((org.bukkit.block.Chest) state).getBlockInventory().clear();
                    }
                }
                for (org.bukkit.Chunk chunk : world.getLoadedChunks()) {
                    for (org.bukkit.block.BlockState te : chunk.getTileEntities()) {
                        if (te instanceof org.bukkit.block.Chest) {
                            ((org.bukkit.block.Chest) te).getBlockInventory().clear();
                        }
                    }
                }
                for (Location loc : arena.getPlacedBlocks()) {
                    loc.getBlock().setType(Material.AIR, false);
                }
                for (Arena.SavedBlock saved : arena.getBrokenBedBlocks()) {
                    Block b = saved.location.getBlock();
                    b.setTypeIdAndData(saved.typeId, saved.data, false);
                }
                for (Entity ent : world.getEntities()) {
                    if (ent instanceof Item) {
                        ent.remove();
                    }
                }
            }
        }

        arena.resetGameState();
        for (Player p : returned) {
            scoreboardManager.update(p);
        }
    }

    public void updateScoreboard(Player player) {
        scoreboardManager.update(player);
    }

    public void updateArenaScoreboards(Arena arena) {
        for (UUID uuid : arena.getPlayers()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) {
                scoreboardManager.update(p);
            }
        }
    }

    private void transferLootToKiller(Player victim, Player killer) {
        int iron = 0;
        int gold = 0;
        int diamond = 0;
        int emerald = 0;
        int swords = 0;

        for (ItemStack item : victim.getInventory().getContents()) {
            if (item == null || item.getType() == Material.AIR) {
                continue;
            }
            Material type = item.getType();
            if (type == Material.IRON_INGOT) {
                iron += item.getAmount();
                killer.getInventory().addItem(item.clone());
            } else if (type == Material.GOLD_INGOT) {
                gold += item.getAmount();
                killer.getInventory().addItem(item.clone());
            } else if (type == Material.DIAMOND) {
                diamond += item.getAmount();
                killer.getInventory().addItem(item.clone());
            } else if (type == Material.EMERALD) {
                emerald += item.getAmount();
                killer.getInventory().addItem(item.clone());
            } else if (type == Material.STONE_SWORD || type == Material.IRON_SWORD || type == Material.DIAMOND_SWORD) {
                swords += item.getAmount();
                killer.getInventory().addItem(item.clone());
            }
        }

        List<String> parts = new ArrayList<>();
        if (iron > 0) parts.add("§f" + iron + " Железа");
        if (gold > 0) parts.add("§6" + gold + " Золота");
        if (diamond > 0) parts.add("§b" + diamond + " Алмазов");
        if (emerald > 0) parts.add("§a" + emerald + " Изумрудов");
        if (swords > 0) parts.add("§eМеч x" + swords);
        if (!parts.isEmpty()) {
            killer.sendMessage("§7Ресурсы игрока §f" + victim.getName() + "§7: " + String.join("§7, ", parts));
        }
    }

    public static void safeTeleport(Player player, Location loc) {
        player.setFallDistance(0.0f);
        player.teleport(loc);
        player.setFallDistance(0.0f);
    }

    public void broadcast(Arena arena, String msg) {
        for (UUID uuid : arena.getPlayers()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) {
                p.sendMessage(msg);
            }
        }
    }

    private static boolean sameBlock(Location a, Location b) {
        return a.getWorld() != null && a.getWorld().equals(b.getWorld())
                && a.getBlockX() == b.getBlockX()
                && a.getBlockY() == b.getBlockY()
                && a.getBlockZ() == b.getBlockZ();
    }
}
