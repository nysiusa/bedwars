package ru.bedwars.hologram;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import ru.bedwars.config.ConfigManager;
import ru.bedwars.stats.PlayerStats;
import ru.bedwars.stats.StatsManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.ToIntFunction;

public class HologramManager implements Listener {
    private static final String HOLOGRAM_META = "bw_hologram";
    private static final int TOP_LIMIT = 5;
    private static final double BASE_Y_OFFSET = 1.15;
    private static final double LINE_SPACING = 0.28;

    private final Plugin plugin;
    private final StatsManager statsManager;
    private final ConfigManager configManager;
    private final Set<UUID> managedStands = new HashSet<>();

    private final List<ArmorStand> killsStands = new ArrayList<>();
    private final List<ArmorStand> winsStands = new ArrayList<>();
    private final List<ArmorStand> bedsStands = new ArrayList<>();
    private BukkitTask refreshTask;

    public HologramManager(Plugin plugin, StatsManager statsManager, ConfigManager configManager) {
        this.plugin = plugin;
        this.statsManager = statsManager;
        this.configManager = configManager;
    }

    public void init() {
        World lobby = getLobbyWorld();
        if (lobby == null) {
            return;
        }
        int[][] coords = {{0, 0}, {5, 14}, {-1, 12}, {-7, 14}, {-1, 25}};
        for (int[] c : coords) {
            lobby.getChunkAt(c[0] >> 4, c[1] >> 4).load();
        }
        cleanUnmanagedStands(lobby);
        spawnAll();
        startRefreshTask();
    }

    private void startRefreshTask() {
        stopRefreshTask();
        long intervalTicks = 20L * 60L * configManager.getLeaderboardRefreshMinutes();
        this.refreshTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            statsManager.flushDirtyAsync();
            updateTexts();
        }, intervalTicks, intervalTicks);
    }

    public void stopRefreshTask() {
        if (this.refreshTask != null) {
            this.refreshTask.cancel();
            this.refreshTask = null;
        }
    }

    public int cleanUnmanagedStands(World world) {
        if (world == null) {
            return 0;
        }
        int removed = 0;
        for (Entity entity : world.getEntities()) {
            if (entity instanceof ArmorStand && !isManaged(entity)) {
                entity.remove();
                removed++;
            }
        }
        return removed;
    }

    public void refresh() {
        if (!areStandsValid(killsStands) || !areStandsValid(winsStands) || !areStandsValid(bedsStands)) {
            spawnAll();
        } else {
            updateTexts();
        }
    }

    public void updateTexts() {
        if (!areStandsValid(killsStands) || !areStandsValid(winsStands) || !areStandsValid(bedsStands)) {
            spawnAll();
            return;
        }
        updateStandTexts(killsStands, buildLines("§c§lТОП ПО УБИЙСТВАМ", statsManager.getTopByKills(TOP_LIMIT), PlayerStats::getKills));
        updateStandTexts(winsStands, buildLines("§6§lТОП ПО ПОБЕДАМ", statsManager.getTopByWins(TOP_LIMIT), PlayerStats::getWins));
        updateStandTexts(bedsStands, buildLines("§a§lТОП ПО КРОВАТЯМ", statsManager.getTopByBeds(TOP_LIMIT), PlayerStats::getBedsBroken));
    }

    private void spawnAll() {
        clearManagedStands();
        World lobby = getLobbyWorld();
        if (lobby == null) {
            return;
        }

        spawnTopHologram(
                killsStands,
                new Location(lobby, 5.5, 180.0 + BASE_Y_OFFSET, 14.5),
                buildLines("§c§lТОП ПО УБИЙСТВАМ", statsManager.getTopByKills(TOP_LIMIT), PlayerStats::getKills)
        );
        spawnTopHologram(
                winsStands,
                new Location(lobby, -0.5, 180.0 + BASE_Y_OFFSET, 12.5),
                buildLines("§6§lТОП ПО ПОБЕДАМ", statsManager.getTopByWins(TOP_LIMIT), PlayerStats::getWins)
        );
        spawnTopHologram(
                bedsStands,
                new Location(lobby, -6.5, 180.0 + BASE_Y_OFFSET, 14.5),
                buildLines("§a§lТОП ПО КРОВАТЯМ", statsManager.getTopByBeds(TOP_LIMIT), PlayerStats::getBedsBroken)
        );
    }

    private List<String> buildLines(String title, List<PlayerStats> entries, ToIntFunction<PlayerStats> metric) {
        List<String> lines = new ArrayList<>(TOP_LIMIT + 1);
        lines.add(title);
        for (int i = 0; i < TOP_LIMIT; i++) {
            int rank = i + 1;
            if (i < entries.size()) {
                PlayerStats ps = entries.get(i);
                lines.add("§e#" + rank + " §f" + ps.getName() + " §7- §a" + metric.applyAsInt(ps));
            } else {
                lines.add("§7#" + rank + " — Пусто");
            }
        }
        return lines;
    }

    private void spawnTopHologram(List<ArmorStand> targetList, Location baseLoc, List<String> lines) {
        World world = baseLoc.getWorld();
        if (world != null) {
            world.getChunkAt(baseLoc).load();
        }
        double topY = baseLoc.getY() + (lines.size() - 1) * LINE_SPACING;
        for (int i = 0; i < lines.size(); i++) {
            Location lineLoc = new Location(world, baseLoc.getX(), topY - i * LINE_SPACING, baseLoc.getZ());
            targetList.add(spawnLine(lineLoc, lines.get(i)));
        }
    }

    private ArmorStand spawnLine(Location loc, String text) {
        ArmorStand stand = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
        stand.setVisible(false);
        stand.setGravity(false);
        stand.setSmall(true);
        stand.setBasePlate(false);
        stand.setArms(false);
        stand.setMarker(true);
        stand.setRemoveWhenFarAway(false);
        stand.setCustomName(text);
        stand.setCustomNameVisible(true);
        stand.setMetadata(HOLOGRAM_META, new FixedMetadataValue(plugin, true));
        managedStands.add(stand.getUniqueId());
        return stand;
    }

    private void updateStandTexts(List<ArmorStand> stands, List<String> lines) {
        int count = Math.min(stands.size(), lines.size());
        for (int i = 0; i < count; i++) {
            ArmorStand stand = stands.get(i);
            String next = lines.get(i);
            if (!next.equals(stand.getCustomName())) {
                stand.setCustomName(next);
            }
        }
    }

    private boolean areStandsValid(List<ArmorStand> stands) {
        if (stands.size() != TOP_LIMIT + 1) {
            return false;
        }
        for (ArmorStand stand : stands) {
            if (stand == null || stand.isDead() || !stand.isValid()) {
                return false;
            }
        }
        return true;
    }

    public void clearManagedStands() {
        World lobby = getLobbyWorld();
        if (lobby != null) {
            for (Entity entity : lobby.getEntities()) {
                if (entity instanceof ArmorStand && isManaged(entity)) {
                    entity.remove();
                }
            }
        }
        killsStands.clear();
        winsStands.clear();
        bedsStands.clear();
        managedStands.clear();
    }

    private boolean isManaged(Entity entity) {
        return managedStands.contains(entity.getUniqueId()) || entity.hasMetadata(HOLOGRAM_META);
    }

    private World getLobbyWorld() {
        return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        World lobby = getLobbyWorld();
        if (lobby == null || !lobby.equals(event.getWorld())) {
            return;
        }
        Chunk chunk = event.getChunk();
        for (Entity entity : chunk.getEntities()) {
            if (entity instanceof ArmorStand && !isManaged(entity)) {
                entity.remove();
            }
        }
    }

    @EventHandler
    public void onStandManipulate(PlayerArmorStandManipulateEvent event) {
        if (isManaged(event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onStandDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof ArmorStand && isManaged(event.getEntity())) {
            event.setCancelled(true);
        }
    }
}
