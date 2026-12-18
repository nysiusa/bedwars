package ru.bedwars.listener;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import ru.bedwars.arena.Arena;
import ru.bedwars.arena.ArenaManager;
import ru.bedwars.arena.ArenaState;
import ru.bedwars.arena.TeamColor;
import ru.bedwars.config.ConfigManager;
import ru.bedwars.dev.DevModeManager;
import ru.bedwars.game.GameManager;
import ru.bedwars.game.Messages;
import ru.bedwars.util.ItemUtil;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class GameListener implements Listener {
    private static final long LAST_HIT_WINDOW_MS = 10_000L;
    private static final long TELEPORT_FALL_GRACE_MS = 1_200L;

    private final ArenaManager arenaManager;
    private final GameManager gameManager;
    private final ConfigManager configManager;
    private final DevModeManager devModeManager;
    private final Map<UUID, Long> lastTeleportMs = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> lastDamager = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastDamagerMs = new ConcurrentHashMap<>();

    public GameListener(ArenaManager arenaManager, GameManager gameManager,
                        ConfigManager configManager, DevModeManager devModeManager) {
        this.arenaManager = arenaManager;
        this.gameManager = gameManager;
        this.configManager = configManager;
        this.devModeManager = devModeManager;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (devModeManager.isInDevMode(player.getUniqueId())) {
            return;
        }
        Arena arena = arenaManager.getPlayerArena(player.getUniqueId());

        if (arena == null) {
            if (player.getGameMode() != GameMode.CREATIVE) {
                event.setCancelled(true);
            }
            return;
        }

        if (arena.getState() != ArenaState.INGAME) {
            event.setCancelled(true);
            return;
        }

        if (!arena.isAlivePlayer(player.getUniqueId()) || arena.isGhost(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }

        Block block = event.getBlock();
        if (block.getType() == Material.BED_BLOCK) {
            event.setCancelled(true);
            gameManager.handleBedBreak(player, block, arena);
            return;
        }

        Location blockLoc = block.getLocation();
        if (!arena.getPlacedBlocks().remove(blockLoc)) {
            event.setCancelled(true);
            player.sendMessage("§cВы можете ломать только блоки, поставленные игроками!");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onLeavesDecay(LeavesDecayEvent event) {
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBurn(BlockBurnEvent event) {
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockFade(BlockFadeEvent event) {
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (devModeManager.isInDevMode(player.getUniqueId())) {
            return;
        }
        Arena arena = arenaManager.getPlayerArena(player.getUniqueId());

        if (arena == null) {
            if (player.getGameMode() != GameMode.CREATIVE) {
                event.setCancelled(true);
            }
            return;
        }

        if (arena.getState() != ArenaState.INGAME || !arena.isAlivePlayer(player.getUniqueId()) || arena.isGhost(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }

        Location loc = event.getBlockPlaced().getLocation();
        for (Location spawner : arena.getSpawners()) {
            if (isNear(loc, spawner, 2.0)) {
                event.setCancelled(true);
                player.sendMessage("§cНельзя застраивать спавнер ресурсов!");
                return;
            }
        }
        for (TeamColor color : arena.getTeamColors()) {
            Location spawn = arena.getTeamSpawn(color);
            if (spawn != null && isNear(loc, spawn, 2.0)) {
                event.setCancelled(true);
                player.sendMessage("§cНельзя застраивать точку возрождения!");
                return;
            }
        }

        arena.getPlacedBlocks().add(loc);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        for (Arena arena : arenaManager.getArenas()) {
            if (arena.getState() != ArenaState.INGAME) {
                continue;
            }
            if (!arena.getWorldName().equalsIgnoreCase(event.getLocation().getWorld().getName())) {
                continue;
            }
            Iterator<Block> it = event.blockList().iterator();
            while (it.hasNext()) {
                Block b = it.next();
                if (!arena.getPlacedBlocks().remove(b.getLocation())) {
                    it.remove();
                }
            }
            return;
        }
        event.blockList().clear();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFarmlandTrample(PlayerInteractEvent event) {
        if (event.getAction() == Action.PHYSICAL
                && event.getClickedBlock() != null
                && event.getClickedBlock().getType() == Material.SOIL) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityFarmlandTrample(EntityInteractEvent event) {
        if (event.getBlock() != null && event.getBlock().getType() == Material.SOIL) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onChestInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        Material type = event.getClickedBlock().getType();
        Player player = event.getPlayer();
        if (devModeManager.isInDevMode(player.getUniqueId())) {
            return;
        }
        Arena arena = arenaManager.getPlayerArena(player.getUniqueId());

        boolean isContainer = type == Material.CHEST || type == Material.TRAPPED_CHEST || type == Material.ENDER_CHEST;
        boolean isBlockedInteract = type == Material.FURNACE || type == Material.BURNING_FURNACE
                || type == Material.WORKBENCH || type == Material.ANVIL
                || type == Material.ENCHANTMENT_TABLE || type == Material.DISPENSER
                || type == Material.DROPPER || type == Material.HOPPER
                || type == Material.BREWING_STAND || type == Material.TRAP_DOOR
                || type == Material.IRON_TRAPDOOR || type == Material.FENCE_GATE;

        if (!isContainer && !isBlockedInteract) {
            return;
        }

        if (arena == null || arena.getState() != ArenaState.INGAME || !arena.isAlivePlayer(player.getUniqueId()) || arena.isGhost(player.getUniqueId())) {
            event.setCancelled(true);
            if (arena != null && arena.getState() == ArenaState.INGAME && !arena.isGhost(player.getUniqueId())) {
                player.sendMessage(Messages.CANNOT_INTERACT);
            }
            return;
        }

        if (isBlockedInteract) {
            event.setCancelled(true);
            player.sendMessage(Messages.CANNOT_INTERACT);
            return;
        }

        if (type == Material.CHEST || type == Material.TRAPPED_CHEST) {
            arena.getOpenedChests().add(event.getClickedBlock().getLocation());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFoodChange(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        Player player = (Player) event.getEntity();
        Arena arena = arenaManager.getPlayerArena(player.getUniqueId());
        if (arena == null || arena.getState() != ArenaState.INGAME || arena.isGhost(player.getUniqueId())) {
            event.setCancelled(true);
            player.setFoodLevel(20);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (devModeManager.isInDevMode(player.getUniqueId())) {
            return;
        }
        Arena arena = arenaManager.getPlayerArena(player.getUniqueId());
        if (arena == null || arena.getState() != ArenaState.INGAME || arena.isGhost(player.getUniqueId())) {
            if (player.getGameMode() != GameMode.CREATIVE) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickupItem(PlayerPickupItemEvent event) {
        Player player = event.getPlayer();
        if (devModeManager.isInDevMode(player.getUniqueId())) {
            return;
        }
        Arena arena = arenaManager.getPlayerArena(player.getUniqueId());
        if (arena == null || arena.getState() != ArenaState.INGAME || arena.isGhost(player.getUniqueId())) {
            if (player.getGameMode() != GameMode.CREATIVE) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {
        event.setCancelled(true);
        ItemUtil.makeUnbreakable(event.getItem());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleportResetFall(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        player.setFallDistance(0.0f);
        lastTeleportMs.put(player.getUniqueId(), System.currentTimeMillis());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        Player victim = (Player) event.getEntity();
        Arena arena = arenaManager.getPlayerArena(victim.getUniqueId());

        if (arena == null || arena.getState() != ArenaState.INGAME) {
            event.setCancelled(true);
            return;
        }

        if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            Long tpTime = lastTeleportMs.get(victim.getUniqueId());
            if (tpTime != null && (System.currentTimeMillis() - tpTime) < TELEPORT_FALL_GRACE_MS) {
                victim.setFallDistance(0.0f);
                event.setCancelled(true);
                return;
            }
        }

        if (!arena.isAlivePlayer(victim.getUniqueId()) || arena.isGhost(victim.getUniqueId())) {
            event.setCancelled(true);
            return;
        }

        if (event instanceof EntityDamageByEntityEvent) {
            EntityDamageByEntityEvent byEntity = (EntityDamageByEntityEvent) event;
            if (byEntity.getDamager() instanceof Player) {
                Player damager = (Player) byEntity.getDamager();
                if (arena.isGhost(damager.getUniqueId())) {
                    event.setCancelled(true);
                    return;
                }
                TeamColor victimTeam = arena.getPlayerTeam(victim.getUniqueId());
                TeamColor damagerTeam = arena.getPlayerTeam(damager.getUniqueId());
                if (victimTeam != null && victimTeam == damagerTeam) {
                    event.setCancelled(true);
                    return;
                }
                lastDamager.put(victim.getUniqueId(), damager.getUniqueId());
                lastDamagerMs.put(victim.getUniqueId(), System.currentTimeMillis());
            }
        }

        if (victim.getHealth() - event.getFinalDamage() <= 0.0) {
            event.setCancelled(true);
            UUID killerUuid = getRecentKiller(victim.getUniqueId());
            Player killer = killerUuid != null ? org.bukkit.Bukkit.getPlayer(killerUuid) : null;
            String killerName = killer != null ? killer.getName() : null;
            String msg;
            if (event.getCause() == EntityDamageEvent.DamageCause.VOID) {
                msg = Messages.voidDeath(victim.getName(), killerName);
            } else if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
                msg = Messages.fallDeath(victim.getName(), killerName);
            } else {
                msg = Messages.pvpDeath(victim.getName(), killerName);
            }
            clearLastDamager(victim.getUniqueId());
            gameManager.handlePlayerDeath(victim, arena, killerUuid, msg);
        }
    }

    @EventHandler
    public void onMoveVoidCheck(PlayerMoveEvent event) {
        if (event.getTo() == null) {
            return;
        }
        Player player = event.getPlayer();
        Arena arena = arenaManager.getPlayerArena(player.getUniqueId());
        if (arena == null) {
            if (!devModeManager.isInDevMode(player.getUniqueId())
                    && event.getTo().getY() < configManager.getLobbyVoidY()) {
                Location lobbySpawn = configManager.getLobbySpawnLocation();
                if (lobbySpawn != null && player.getWorld().equals(lobbySpawn.getWorld())) {
                    GameManager.safeTeleport(player, lobbySpawn);
                }
            }
            return;
        }
        if (arena.getState() != ArenaState.INGAME) {
            return;
        }
        if (arena.isGhost(player.getUniqueId())) {
            if (event.getTo() != null && event.getTo().getY() < 10.0) {
                Location safe = new Location(player.getWorld(), arena.getDefaultSpawnX(), arena.getDefaultSpawnY(), arena.getDefaultSpawnZ());
                GameManager.safeTeleport(player, safe);
                player.setAllowFlight(true);
                player.setFlying(true);
            }
            return;
        }
        if (event.getTo() != null && event.getTo().getY() < configManager.getVoidY()) {
            UUID killerUuid = getRecentKiller(player.getUniqueId());
            Player killer = killerUuid != null ? org.bukkit.Bukkit.getPlayer(killerUuid) : null;
            String msg = Messages.voidDeath(player.getName(), killer != null ? killer.getName() : null);
            clearLastDamager(player.getUniqueId());
            gameManager.handlePlayerDeath(player, arena, killerUuid, msg);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        devModeManager.remove(uuid);
        lastTeleportMs.remove(uuid);
        clearLastDamager(uuid);
        Arena arena = arenaManager.getPlayerArena(uuid);
        if (arena != null) {
            boolean wasWaiting = arena.getState().isJoinable();
            boolean wasInGame = (arena.getState() == ArenaState.INGAME);
            arenaManager.leaveArena(player);
            if (wasInGame) {
                gameManager.broadcast(arena, Messages.playerLeftGame(player.getName()));
                gameManager.checkWin(arena);
            } else if (wasWaiting) {
                gameManager.broadcast(arena, Messages.playerLeftWaiting(player.getName(), arena.getOnlineCount(), arena.getMaxPlayers()));
                gameManager.updateArenaScoreboards(arena);
            }
        } else {
            player.getInventory().clear();
            player.getInventory().setArmorContents(null);
            player.getEnderChest().clear();
        }
    }

    private UUID getRecentKiller(UUID victimUuid) {
        Long time = lastDamagerMs.get(victimUuid);
        if (time == null || (System.currentTimeMillis() - time) > LAST_HIT_WINDOW_MS) {
            return null;
        }
        return lastDamager.get(victimUuid);
    }

    private void clearLastDamager(UUID victimUuid) {
        lastDamager.remove(victimUuid);
        lastDamagerMs.remove(victimUuid);
    }

    private static boolean isNear(Location a, Location b, double radius) {
        return a.getWorld() != null && a.getWorld().equals(b.getWorld())
                && Math.abs(a.getBlockX() - b.getBlockX()) <= radius
                && Math.abs(a.getBlockY() - b.getBlockY()) <= radius
                && Math.abs(a.getBlockZ() - b.getBlockZ()) <= radius;
    }
}
