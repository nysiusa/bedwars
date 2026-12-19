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
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import ru.bedwars.arena.Arena;
import ru.bedwars.arena.ArenaManager;
import ru.bedwars.arena.ArenaState;
import ru.bedwars.arena.TeamColor;
import ru.bedwars.config.ConfigManager;
import ru.bedwars.kit.KitType;
import ru.bedwars.listener.LobbyListener;
import ru.bedwars.listener.MenuListener;
import ru.bedwars.npc.NpcManager;
import ru.bedwars.scoreboard.ScoreboardManager;
import ru.bedwars.stats.PlayerStats;
import ru.bedwars.stats.StatsManager;
import ru.bedwars.util.ItemUtil;
import ru.bedwars.util.TitleUtil;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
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
    private final ConfigManager configManager;
    private final NpcManager npcManager;

    public GameManager(Plugin plugin, ArenaManager arenaManager, StatsManager statsManager,
                       ScoreboardManager scoreboardManager, ConfigManager configManager, NpcManager npcManager) {
        this.plugin = plugin;
        this.arenaManager = arenaManager;
        this.statsManager = statsManager;
        this.scoreboardManager = scoreboardManager;
        this.configManager = configManager;
        this.npcManager = npcManager;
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

        int initialCountdown = configManager.getCountdownSeconds();
        arena.setState(ArenaState.STARTING);
        arena.setCountdownSeconds(initialCountdown);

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
                    arena.setCountdownSeconds(configManager.getCountdownSeconds());
                    for (UUID uuid : arena.getPlayers()) {
                        Player p = Bukkit.getPlayer(uuid);
                        if (p != null) {
                            p.setLevel(0);
                            p.setExp(0.0f);
                        }
                    }
                    String reason = arena.getOnlineCount() < arena.getMinPlayersToStart()
                            ? Messages.COUNTDOWN_CANCELLED_LEFT
                            : Messages.PREFIX + "§cВсе игроки находятся в одной команде! Отсчёт остановлен.";
                    broadcast(arena, reason);
                    cancel();
                    return;
                }

                int sec = arena.getCountdownSeconds();
                int total = Math.max(1, configManager.getCountdownSeconds());
                for (UUID uuid : arena.getPlayers()) {
                    Player p = Bukkit.getPlayer(uuid);
                    if (p != null) {
                        p.setLevel(sec);
                        p.setExp(Math.max(0.0f, Math.min(1.0f, (float) sec / total)));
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
        arena.setLocatorIssued(false);
        arenaManager.ensureArenaPointsLoaded(arena, world);
        npcManager.spawnArenaNpcs(arena, world);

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

            exitGhostMode(player);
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
            applyKitOnStart(player, team);
            TitleUtil.sendTitle(player, "§c§lСТАРТ", "§fЗащитите свои кровати!", 5, 40, 10);
            player.playSound(spawn, Sound.ENDERDRAGON_GROWL, 0.7f, 1.0f);
        }

        updateArenaScoreboards(arena);
        for (String line : Messages.START_BANNER) {
            broadcast(arena, line);
        }

        arena.cancelTask();
        arena.setTask(new BukkitRunnable() {
            @Override
            public void run() {
                if (arena.getState() != ArenaState.INGAME) {
                    cancel();
                    return;
                }
                tickSpawners(arena);
                if (arena.isLocatorIssued()) {
                    updateLocators(arena);
                }
            }
        }.runTaskTimer(plugin, 20L, 20L));
    }

    private void tickSpawners(Arena arena) {
        int tick = arena.incrementAndGetSpawnerTicks();
        int ironInterval = configManager.getBaseIronIntervalSec();
        int goldEvery = configManager.getBaseGoldEveryIronTicks();
        int baseMaxItems = configManager.getBaseMaxGroundItems();

        if (tick % ironInterval == 0) {
            int ironCycle = tick / ironInterval;
            boolean dropGold = (ironCycle % goldEvery == 0);
            tickBaseSpawners(arena, dropGold, baseMaxItems);
        }

        int diamondInterval = configManager.getDiamondIntervalSec();
        if (tick % diamondInterval == 0) {
            tickResourceSpawners(arena.getDiamondSpawners(), Material.DIAMOND, configManager.getDiamondMaxGroundItems());
        }

        int emeraldInterval = configManager.getEmeraldIntervalSec();
        if (tick % emeraldInterval == 0) {
            tickResourceSpawners(arena.getEmeraldSpawners(), Material.EMERALD, configManager.getEmeraldMaxGroundItems());
        }
    }

    private void tickBaseSpawners(Arena arena, boolean dropGold, int maxGroundItems) {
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
                if (nearbyItems < maxGroundItems) {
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

    private void tickResourceSpawners(List<Location> spawners, Material material, int maxGroundItems) {
        for (Location spawner : spawners) {
            World world = spawner.getWorld();
            if (world == null) {
                continue;
            }
            double cx = spawner.getBlockX() + 0.5;
            double cy = spawner.getBlockY() + 1.0;
            double cz = spawner.getBlockZ() + 0.5;
            Location dropLoc = new Location(world, cx, cy, cz);
            world.getChunkAt(dropLoc).load();

            int nearbyItems = 0;
            for (Entity ent : world.getNearbyEntities(dropLoc, 1.8, 1.8, 1.8)) {
                if (ent instanceof Item && ((Item) ent).getItemStack().getType() == material) {
                    nearbyItems += ((Item) ent).getItemStack().getAmount();
                }
            }
            if (nearbyItems < maxGroundItems) {
                Item item = world.dropItem(dropLoc, new ItemStack(material, 1));
                item.setVelocity(new Vector(0, 0.1, 0));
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

        int bedReward = applyRichBonus(breaker.getUniqueId(), configManager.getCoinsBedBreak());
        arena.setBedAlive(ownerTeam, false);
        arena.addMatchBed(breaker.getUniqueId());
        arena.addMatchCoins(breaker.getUniqueId(), bedReward);

        PlayerStats breakerStats = statsManager.get(breaker.getUniqueId());
        breakerStats.incrementBedsBroken();
        breakerStats.addCoins(bedReward);
        statsManager.markDirty(breaker.getUniqueId());

        breaker.sendMessage("§6+" + bedReward + " монет §7за разрушение кровати!");
        broadcast(arena, Messages.bedBroken(ownerTeam, breaker.getName()));

        for (UUID uuid : arena.getPlayers()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) {
                p.playSound(p.getLocation(), Sound.WITHER_DEATH, 0.8f, 1.0f);
            }
        }
        checkAndIssueLocators(arena);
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

        TeamColor team = arena.getPlayerTeam(uuid);
        boolean canRespawn = team != null && arena.isBedAlive(team);
        boolean risenTriggered = false;

        if (!canRespawn && team != null && !arena.hasUsedRisenRespawn(uuid) && getSelectedKit(uuid) == KitType.RISEN) {
            if (java.util.concurrent.ThreadLocalRandom.current().nextInt(100) < 20) {
                arena.markUsedRisenRespawn(uuid);
                canRespawn = true;
                risenTriggered = true;
            }
        }

        if (canRespawn) {
            arena.saveGearForRespawn(player);
        }

        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        player.setHealth(player.getMaxHealth());
        player.setFoodLevel(20);
        player.setFireTicks(0);

        arena.addMatchDeath(uuid);
        statsManager.get(uuid).incrementDeaths();
        statsManager.markDirty(uuid);

        if (killerUuid != null && !killerUuid.equals(uuid) && arena.hasPlayer(killerUuid)) {
            int baseReward = canRespawn ? configManager.getCoinsKill() : configManager.getCoinsFinalKill();
            int reward = applyRichBonus(killerUuid, baseReward);
            arena.addMatchKill(killerUuid);
            arena.addMatchCoins(killerUuid, reward);
            PlayerStats kStats = statsManager.get(killerUuid);
            kStats.incrementKills();
            kStats.addCoins(reward);
            statsManager.markDirty(killerUuid);

            Player killer = Bukkit.getPlayer(killerUuid);
            if (killer != null) {
                killer.sendMessage("§6+" + reward + " монет §7за " + (canRespawn ? "убийство!" : "финальное убийство!"));
                if (getSelectedKit(killerUuid) == KitType.REGENERATOR && killer.isOnline() && arena.isAlivePlayer(killerUuid)) {
                    killer.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 20 * 120, 0, false, true), true);
                    killer.sendMessage("§aРегенератор: §fРегенерация I на 120 сек.!");
                }
            }
        }

        if (risenTriggered) {
            player.sendMessage("§dВосставший из ада: §aВам выпал шанс на ещё одно возрождение!");
        }

        if (canRespawn) {
            arena.getRespawning().add(uuid);
            enterGhostMode(player, arena, team, false);
            broadcast(arena, message);
            updateArenaScoreboards(arena);

            new BukkitRunnable() {
                int left = configManager.getRespawnSeconds();

                @Override
                public void run() {
                    if (arena.getState() != ArenaState.INGAME || !arena.hasPlayer(uuid) || !player.isOnline()) {
                        arena.getRespawning().remove(uuid);
                        cancel();
                        return;
                    }
                    if (left <= 0) {
                        arena.getRespawning().remove(uuid);
                        exitGhostMode(player);
                        Location spawn = arena.getTeamSpawn(team);
                        if (spawn != null) {
                            safeTeleport(player, spawn);
                        }
                        player.setGameMode(GameMode.SURVIVAL);
                        player.setHealth(player.getMaxHealth());
                        player.setFoodLevel(20);
                        player.setSaturation(20.0f);
                        player.setLevel(0);
                        player.setExp(0.0f);
                        arena.restoreGearOnRespawn(player);
                        if (getSelectedKit(uuid) == KitType.WARRIOR) {
                            player.getInventory().addItem(ItemUtil.makeUnbreakable(new ItemStack(Material.STONE_SWORD, 1)));
                        }
                        TitleUtil.sendTitle(player, "§a§lВЫ ВОЗРОДИЛИСЬ!", "", 0, 20, 10);
                        player.playSound(player.getLocation(), Sound.LEVEL_UP, 0.7f, 1.3f);
                        if (arena.isLocatorIssued()) {
                            giveLocatorCompass(player);
                        }
                        cancel();
                        return;
                    }
                    player.setLevel(left);
                    TitleUtil.sendTitle(player, "§c§lВЫ ПОГИБЛИ!", "§eВозрождение через §c" + left + " §eсек.", 0, 25, 5);
                    left--;
                }
            }.runTaskTimer(plugin, 0L, 20L);
        } else {
            arena.getSpectators().add(uuid);
            enterGhostMode(player, arena, team, true);
            broadcast(arena, message);
            TitleUtil.sendTitle(player, "§c§lВЫ ВЫБЫЛИ!", "§7Ваша кровать была разрушена", 5, 60, 15);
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
            broadcast(arena, Messages.PREFIX + "Команда " + winner.getColoredName() + " §fпобедила в игре!");
        } else {
            broadcast(arena, Messages.PREFIX + "Игра завершена!");
        }

        for (UUID uuid : arena.getPlayers()) {
            TeamColor team = arena.getPlayerTeam(uuid);
            PlayerStats stats = statsManager.get(uuid);
            if (winner != null && team == winner) {
                int winCoins = applyRichBonus(uuid, configManager.getCoinsWin());
                stats.incrementWins();
                stats.addCoins(winCoins);
                arena.addMatchCoins(uuid, winCoins);
                statsManager.markDirty(uuid);
            } else if (winner != null) {
                int lossCoins = configManager.getCoinsLoss();
                stats.addCoins(lossCoins);
                arena.addMatchCoins(uuid, lossCoins);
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
        }.runTaskLater(plugin, configManager.getEndLobbyDelaySeconds() * 20L);
    }

    private void sendEndSummary(Player p, Arena arena, PlayerStats totalStats) {
        UUID uuid = p.getUniqueId();
        Messages.sendEndSummary(
                p,
                arena.getMatchKills(uuid),
                totalStats.getKills(),
                arena.getMatchBeds(uuid),
                totalStats.getBedsBroken(),
                arena.getMatchDeaths(uuid),
                totalStats.getCoins(),
                arena.getMatchCoins(uuid),
                totalStats.getGames(),
                totalStats.getWins()
        );
    }

    private void checkAndIssueLocators(Arena arena) {
        if (arena.isLocatorIssued() || arena.getState() != ArenaState.INGAME) {
            return;
        }
        if (arena.getAliveBedsCount() > 1) {
            return;
        }
        arena.setLocatorIssued(true);
        for (UUID uuid : arena.getPlayers()) {
            if (!arena.isAlivePlayer(uuid)) {
                continue;
            }
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline()) {
                giveLocatorCompass(p);
                p.sendMessage(Messages.LOCATOR_GIVEN);
            }
        }
        updateLocators(arena);
    }

    public static void giveLocatorCompass(Player player) {
        ItemStack compass = new ItemStack(Material.COMPASS);
        ItemMeta meta = compass.getItemMeta();
        meta.setDisplayName(Messages.LOCATOR_ITEM_NAME);
        compass.setItemMeta(meta);
        player.getInventory().addItem(compass);
    }

    private void updateLocators(Arena arena) {
        for (UUID uuid : arena.getPlayers()) {
            if (!arena.isAlivePlayer(uuid)) {
                continue;
            }
            Player p = Bukkit.getPlayer(uuid);
            if (p == null || !p.isOnline()) {
                continue;
            }
            TeamColor myTeam = arena.getPlayerTeam(uuid);
            Player nearest = null;
            double bestDistSq = Double.MAX_VALUE;
            for (UUID otherUuid : arena.getPlayers()) {
                if (otherUuid.equals(uuid) || !arena.isAlivePlayer(otherUuid)) {
                    continue;
                }
                if (myTeam != null && myTeam == arena.getPlayerTeam(otherUuid)) {
                    continue;
                }
                Player other = Bukkit.getPlayer(otherUuid);
                if (other == null || !other.isOnline() || !p.getWorld().equals(other.getWorld())) {
                    continue;
                }
                double distSq = p.getLocation().distanceSquared(other.getLocation());
                if (distSq < bestDistSq) {
                    bestDistSq = distSq;
                    nearest = other;
                }
            }
            if (nearest != null) {
                p.setCompassTarget(nearest.getLocation());
            }
        }
    }

    @SuppressWarnings("deprecation")
    public void cleanupAndResetArena(Arena arena) {
        Location lobbySpawn = ArenaManager.getLobbySpawnLocation();
        List<Player> returned = new ArrayList<>();
        for (UUID uuid : new ArrayList<>(arena.getPlayers())) {
            arenaManager.clearPlayerArena(uuid);
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline()) {
                exitGhostMode(p);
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
                p.sendMessage(Messages.LEFT_ARENA);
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

    private void enterGhostMode(Player player, Arena arena, TeamColor team, boolean permanentSpectator) {
        UUID uuid = player.getUniqueId();
        player.setGameMode(GameMode.SURVIVAL);
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        player.setHealth(player.getMaxHealth());
        player.setFoodLevel(20);
        player.setSaturation(20.0f);
        player.setFireTicks(0);

        player.spigot().setCollidesWithEntities(false);
        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, Integer.MAX_VALUE, 0, false, false), true);
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(player)) {
                other.hidePlayer(player);
            }
        }

        Location loc = player.getLocation();
        if (loc.getY() < 40.0) {
            Location spawn = team != null ? arena.getTeamSpawn(team) : null;
            if (spawn != null) {
                safeTeleport(player, spawn.clone().add(0.0, 8.0, 0.0));
            } else {
                World world = Bukkit.getWorld(arena.getWorldName());
                if (world != null) {
                    safeTeleport(player, new Location(world, arena.getDefaultSpawnX(), arena.getDefaultSpawnY(), arena.getDefaultSpawnZ()));
                }
            }
        } else {
            Location lifted = loc.clone().add(0.0, 0.5, 0.0);
            if (lifted.getBlock().getType() == Material.AIR) {
                safeTeleport(player, lifted);
            }
        }

        player.setAllowFlight(true);
        player.setFlying(true);

        if (permanentSpectator) {
            ItemStack leaveBed = new ItemStack(Material.BED);
            ItemMeta bedMeta = leaveBed.getItemMeta();
            bedMeta.setDisplayName(MenuListener.LEAVE_BED_NAME);
            leaveBed.setItemMeta(bedMeta);
            player.getInventory().setItem(8, leaveBed);
        }

        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && arena.isGhost(uuid)) {
                    player.setAllowFlight(true);
                    player.setFlying(true);
                }
            }, 1L);
        }
    }

    public static void exitGhostMode(Player player) {
        if (player == null) {
            return;
        }
        player.removePotionEffect(PotionEffectType.INVISIBILITY);
        player.spigot().setCollidesWithEntities(true);
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(player)) {
                other.showPlayer(player);
            }
        }
        if (player.getGameMode() != GameMode.CREATIVE) {
            player.setFlying(false);
            player.setAllowFlight(false);
        }
        TitleUtil.clearTitle(player);
    }

    public boolean joinArenaWithTeam(Player player, Arena arena, TeamColor chosen) {
        if (arena == null || !arena.getState().isJoinable() || arena.isFull()) {
            player.sendMessage("§cАрена сейчас недоступна или заполнена.");
            return false;
        }
        if (chosen == null || !arena.getTeamColors().contains(chosen)) {
            player.sendMessage("§cТакой команды нет на арене §f" + arena.getId() + "§c.");
            return false;
        }
        if (arena.getTeamSizeCurrent(chosen) >= arena.getTeamSize()) {
            player.sendMessage("§cКоманда " + chosen.getColoredName() + " §cуже заполнена!");
            return false;
        }
        if (!arenaManager.joinArena(player, arena)) {
            player.sendMessage("§cНе удалось подключиться к арене §f" + arena.getId() + "§c.");
            return false;
        }
        arena.selectTeam(player, chosen);
        player.closeInventory();
        player.sendMessage(Messages.joinedArenaSelf(arena.getId()));
        broadcast(arena, Messages.playerJoinedWaiting(player.getName(), arena.getOnlineCount(), arena.getMaxPlayers()));
        LobbyListener.giveArenaWaitingItems(player);
        updateArenaScoreboards(arena);
        checkStartCountdown(arena);
        return true;
    }

    public boolean joinSpectator(Player player, Arena arena, Location targetLoc) {
        if (arena == null || arena.getState() != ArenaState.INGAME) {
            player.sendMessage("§cНаблюдение доступно только во время активной игры.");
            return false;
        }
        if (!arenaManager.joinAsSpectator(player, arena, targetLoc)) {
            player.sendMessage("§cНе удалось подключиться в качестве наблюдателя.");
            return false;
        }
        enterGhostMode(player, arena, null, true);
        if (targetLoc != null) {
            safeTeleport(player, targetLoc);
        }
        player.setAllowFlight(true);
        player.setFlying(true);
        updateScoreboard(player);
        player.sendMessage(Messages.PREFIX + "Вы вошли на арену " + arena.getId() + " как наблюдатель.");
        return true;
    }

    private KitType getSelectedKit(UUID uuid) {
        PlayerStats stats = statsManager.get(uuid);
        if (stats == null) {
            return null;
        }
        return KitType.parse(stats.getSelectedKit());
    }

    private int applyRichBonus(UUID uuid, int amount) {
        if (amount > 0 && getSelectedKit(uuid) == KitType.RICH) {
            return amount * 2;
        }
        return amount;
    }

    private void applyKitOnStart(Player player, TeamColor team) {
        KitType kit = getSelectedKit(player.getUniqueId());
        if (kit == null) {
            return;
        }
        switch (kit) {
            case WARRIOR:
                player.getInventory().addItem(ItemUtil.makeUnbreakable(new ItemStack(Material.STONE_SWORD, 1)));
                break;
            case TELEPORTER: {
                ItemStack tp = new ItemStack(Material.NETHER_STAR, 3);
                ItemMeta meta = tp.getItemMeta();
                meta.setDisplayName(KitType.TELEPORT_ITEM_NAME);
                meta.setLore(java.util.Arrays.asList("§7ПКМ — телепорт на свою базу"));
                tp.setItemMeta(meta);
                player.getInventory().addItem(tp);
                break;
            }
            case BUILDER: {
                short woolData = team != null ? team.getWoolData() : (short) 0;
                player.getInventory().addItem(new ItemStack(Material.WOOL, 64, woolData));
                break;
            }
            case RUNNER:
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 60 * 5, 0, false, true), true);
                break;
            case MEDIC: {
                ItemStack heal = new ItemStack(Material.POTION, 2);
                ItemMeta meta = heal.getItemMeta();
                meta.setDisplayName(KitType.HEAL_ITEM_NAME);
                meta.setLore(java.util.Arrays.asList("§7ПКМ — исцелить всю команду"));
                heal.setItemMeta(meta);
                player.getInventory().addItem(heal);
                break;
            }
            case SMUGGLER:
                player.getInventory().addItem(new ItemStack(Material.IRON_INGOT, 32));
                player.getInventory().addItem(new ItemStack(Material.GOLD_INGOT, 4));
                break;
            default:
                break;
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
