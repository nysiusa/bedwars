package ru.bedwars.arena;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import ru.bedwars.util.ItemUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class Arena {
    public static final class SavedBlock {
        public final Location location;
        public final int typeId;
        public final byte data;

        public SavedBlock(Location location, int typeId, byte data) {
            this.location = location;
            this.typeId = typeId;
            this.data = data;
        }
    }

    private final String id;
    private final String mapName;
    private final String worldName;
    private final double defaultSpawnX;
    private final double defaultSpawnY;
    private final double defaultSpawnZ;
    private final String modeName;
    private final int teamSize;
    private final int teamCount;
    private final int minPlayersToStart;

    private final List<TeamColor> teamColors = new ArrayList<>();
    private final Map<TeamColor, List<UUID>> teams = new EnumMap<>(TeamColor.class);
    private final Map<TeamColor, Location> teamSpawns = new EnumMap<>(TeamColor.class);
    private final Map<TeamColor, Location> teamBeds = new EnumMap<>(TeamColor.class);
    private final Map<TeamColor, Boolean> bedAlive = new EnumMap<>(TeamColor.class);

    private final List<Location> spawners = new ArrayList<>();
    private final Set<Location> placedBlocks = new HashSet<>();
    private final Set<Location> openedChests = new HashSet<>();
    private final List<SavedBlock> brokenBedBlocks = new ArrayList<>();

    private final Set<UUID> players = new HashSet<>();
    private final Map<UUID, String> playerNames = new java.util.HashMap<>();
    private final Set<UUID> spectators = new HashSet<>();
    private final Set<UUID> respawning = new HashSet<>();

    private final Map<UUID, Integer> matchKills = new java.util.HashMap<>();
    private final Map<UUID, Integer> matchDeaths = new java.util.HashMap<>();
    private final Map<UUID, Integer> matchBeds = new java.util.HashMap<>();
    private final Map<UUID, Integer> matchCoins = new java.util.HashMap<>();
    private final Map<UUID, ItemStack[]> savedArmor = new java.util.HashMap<>();
    private final Map<UUID, ItemStack> savedShears = new java.util.HashMap<>();

    private ArenaState state;
    private int countdownSeconds = 10;
    private int spawnerTicks = 0;
    private boolean locatorIssued = false;
    private BukkitTask task;

    public Arena(String id, String mapName, String modeName, int teamSize, int teamCount, ArenaState state) {
        this(id, mapName, mapName, 33600.5, 99.5, 33600.5, modeName, teamSize, teamCount, state, new TeamColor[0]);
    }

    public Arena(String id, String mapName, String worldName, double defaultSpawnX, double defaultSpawnY, double defaultSpawnZ,
                 String modeName, int teamSize, int teamCount, ArenaState state, TeamColor... explicitTeams) {
        this.id = id;
        this.mapName = mapName;
        this.worldName = worldName;
        this.defaultSpawnX = defaultSpawnX;
        this.defaultSpawnY = defaultSpawnY;
        this.defaultSpawnZ = defaultSpawnZ;
        this.modeName = modeName;
        this.teamSize = teamSize;
        this.teamCount = teamCount;
        this.minPlayersToStart = 2;
        this.state = state;

        if (explicitTeams != null && explicitTeams.length > 0) {
            for (TeamColor color : explicitTeams) {
                teamColors.add(color);
                teams.put(color, new ArrayList<>());
                bedAlive.put(color, true);
            }
        } else {
            TeamColor[] all = TeamColor.values();
            for (int i = 0; i < Math.min(teamCount, all.length); i++) {
                teamColors.add(all[i]);
                teams.put(all[i], new ArrayList<>());
                bedAlive.put(all[i], true);
            }
        }
    }

    public String getId() {
        return id;
    }

    public String getMapName() {
        return mapName;
    }

    public String getWorldName() {
        return worldName;
    }

    public double getDefaultSpawnX() {
        return defaultSpawnX;
    }

    public double getDefaultSpawnY() {
        return defaultSpawnY;
    }

    public double getDefaultSpawnZ() {
        return defaultSpawnZ;
    }

    /**
     * Проверяет, достаточно ли игроков и не сидят ли все в одной выбранной команде.
     */
    public boolean canStartWithCurrentTeams() {
        if (players.size() < minPlayersToStart) {
            return false;
        }
        Set<TeamColor> chosenTeams = new HashSet<>();
        int unassigned = 0;
        for (UUID uuid : players) {
            TeamColor tc = getPlayerTeam(uuid);
            if (tc == null) {
                unassigned++;
            } else {
                chosenTeams.add(tc);
            }
        }
        return chosenTeams.size() >= 2 || unassigned > 0;
    }

    public String getModeName() {
        return modeName;
    }

    public int getTeamSize() {
        return teamSize;
    }

    public int getTeamCount() {
        return teamCount;
    }

    public int getMinPlayersToStart() {
        return minPlayersToStart;
    }

    public int getMaxPlayers() {
        return teamSize * teamCount;
    }

    public int getOnlineCount() {
        return players.size();
    }

    public ArenaState getState() {
        return state;
    }

    public void setState(ArenaState state) {
        this.state = state;
    }

    public int getCountdownSeconds() {
        return countdownSeconds;
    }

    public void setCountdownSeconds(int countdownSeconds) {
        this.countdownSeconds = countdownSeconds;
    }

    public int incrementAndGetSpawnerTicks() {
        return ++spawnerTicks;
    }

    public void resetSpawnerTicks() {
        this.spawnerTicks = 0;
    }

    public boolean isLocatorIssued() {
        return locatorIssued;
    }

    public void setLocatorIssued(boolean locatorIssued) {
        this.locatorIssued = locatorIssued;
    }

    public int getAliveBedsCount() {
        int count = 0;
        for (TeamColor color : teamColors) {
            if (isBedAlive(color)) {
                count++;
            }
        }
        return count;
    }

    public BukkitTask getTask() {
        return task;
    }

    public void setTask(BukkitTask task) {
        this.task = task;
    }

    public void cancelTask() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
    }

    public List<TeamColor> getTeamColors() {
        return Collections.unmodifiableList(teamColors);
    }

    public void setTeamSpawn(TeamColor color, Location loc) {
        teamSpawns.put(color, loc);
    }

    public Location getTeamSpawn(TeamColor color) {
        return teamSpawns.get(color);
    }

    public void setTeamBed(TeamColor color, Location loc) {
        teamBeds.put(color, loc);
        bedAlive.put(color, true);
    }

    public Location getTeamBed(TeamColor color) {
        return teamBeds.get(color);
    }

    public boolean isBedAlive(TeamColor color) {
        return bedAlive.getOrDefault(color, false);
    }

    public void setBedAlive(TeamColor color, boolean alive) {
        bedAlive.put(color, alive);
    }

    public void addSpawner(Location loc) {
        spawners.add(loc);
    }

    public List<Location> getSpawners() {
        return Collections.unmodifiableList(spawners);
    }

    public Set<Location> getPlacedBlocks() {
        return placedBlocks;
    }

    public Set<Location> getOpenedChests() {
        return openedChests;
    }

    public List<SavedBlock> getBrokenBedBlocks() {
        return brokenBedBlocks;
    }

    public Set<UUID> getPlayers() {
        return Collections.unmodifiableSet(players);
    }

    public Set<UUID> getSpectators() {
        return spectators;
    }

    public Set<UUID> getRespawning() {
        return respawning;
    }

    public boolean isAlivePlayer(UUID uuid) {
        return players.contains(uuid) && !spectators.contains(uuid);
    }

    public boolean isGhost(UUID uuid) {
        return spectators.contains(uuid) || respawning.contains(uuid);
    }

    public void saveGearForRespawn(Player player) {
        UUID uuid = player.getUniqueId();
        ItemStack[] armor = player.getInventory().getArmorContents();
        ItemStack[] armorCopy = new ItemStack[armor.length];
        for (int i = 0; i < armor.length; i++) {
            if (armor[i] != null && armor[i].getType() != Material.AIR) {
                armorCopy[i] = ItemUtil.makeUnbreakable(armor[i].clone());
            }
        }
        savedArmor.put(uuid, armorCopy);

        ItemStack foundShears = null;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == Material.SHEARS) {
                foundShears = ItemUtil.makeUnbreakable(item.clone());
                foundShears.setAmount(1);
                break;
            }
        }
        if (foundShears != null) {
            savedShears.put(uuid, foundShears);
        } else {
            savedShears.remove(uuid);
        }
    }

    public void restoreGearOnRespawn(Player player) {
        UUID uuid = player.getUniqueId();
        ItemStack[] armor = savedArmor.remove(uuid);
        if (armor != null) {
            player.getInventory().setArmorContents(armor);
        }
        ItemStack shears = savedShears.remove(uuid);
        if (shears != null) {
            player.getInventory().addItem(ItemUtil.makeUnbreakable(shears));
        }
    }

    public int getAliveTeamCount(TeamColor color) {
        List<UUID> list = teams.get(color);
        if (list == null) {
            return 0;
        }
        int alive = 0;
        for (UUID uuid : list) {
            if (isAlivePlayer(uuid)) {
                alive++;
            }
        }
        return alive;
    }

    public void addMatchKill(UUID uuid) {
        matchKills.put(uuid, matchKills.getOrDefault(uuid, 0) + 1);
    }

    public void addMatchDeath(UUID uuid) {
        matchDeaths.put(uuid, matchDeaths.getOrDefault(uuid, 0) + 1);
    }

    public void addMatchBed(UUID uuid) {
        matchBeds.put(uuid, matchBeds.getOrDefault(uuid, 0) + 1);
    }

    public void addMatchCoins(UUID uuid, int delta) {
        matchCoins.put(uuid, matchCoins.getOrDefault(uuid, 0) + delta);
    }

    public int getMatchKills(UUID uuid) {
        return matchKills.getOrDefault(uuid, 0);
    }

    public int getMatchDeaths(UUID uuid) {
        return matchDeaths.getOrDefault(uuid, 0);
    }

    public int getMatchBeds(UUID uuid) {
        return matchBeds.getOrDefault(uuid, 0);
    }

    public int getMatchCoins(UUID uuid) {
        return matchCoins.getOrDefault(uuid, 0);
    }

    public List<String> getTeamPlayerNames(TeamColor color) {
        List<UUID> list = teams.get(color);
        if (list == null) {
            return Collections.emptyList();
        }
        List<String> names = new ArrayList<>(list.size());
        for (UUID uuid : list) {
            names.add(playerNames.getOrDefault(uuid, "Player"));
        }
        return names;
    }

    public int getTeamSizeCurrent(TeamColor color) {
        List<UUID> list = teams.get(color);
        return list == null ? 0 : list.size();
    }

    public boolean addPlayer(Player player) {
        if (!state.isJoinable() || players.size() >= getMaxPlayers()) {
            return false;
        }
        UUID uuid = player.getUniqueId();
        players.add(uuid);
        playerNames.put(uuid, player.getName());
        return true;
    }

    public void removePlayer(UUID uuid) {
        players.remove(uuid);
        playerNames.remove(uuid);
        spectators.remove(uuid);
        respawning.remove(uuid);
        savedArmor.remove(uuid);
        savedShears.remove(uuid);
        for (List<UUID> list : teams.values()) {
            list.remove(uuid);
        }
    }

    public boolean hasPlayer(UUID uuid) {
        return players.contains(uuid);
    }

    public boolean selectTeam(Player player, TeamColor color) {
        if (!teams.containsKey(color)) {
            return false;
        }
        List<UUID> target = teams.get(color);
        UUID uuid = player.getUniqueId();
        if (target.contains(uuid)) {
            return true;
        }
        if (target.size() >= teamSize) {
            return false;
        }
        for (List<UUID> list : teams.values()) {
            list.remove(uuid);
        }
        players.add(uuid);
        playerNames.put(uuid, player.getName());
        target.add(uuid);
        return true;
    }

    public TeamColor autoAssignTeam(Player player) {
        TeamColor existing = getPlayerTeam(player.getUniqueId());
        if (existing != null) {
            return existing;
        }
        TeamColor best = null;
        int bestCount = Integer.MAX_VALUE;
        for (TeamColor color : teamColors) {
            int count = getTeamSizeCurrent(color);
            if (count < teamSize && count < bestCount) {
                bestCount = count;
                best = color;
            }
        }
        if (best != null) {
            selectTeam(player, best);
        }
        return best;
    }

    public TeamColor getPlayerTeam(UUID uuid) {
        for (Map.Entry<TeamColor, List<UUID>> entry : teams.entrySet()) {
            if (entry.getValue().contains(uuid)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public boolean isFull() {
        return players.size() >= getMaxPlayers();
    }

    public void clearWorldPoints() {
        teamSpawns.clear();
        teamBeds.clear();
        spawners.clear();
    }

    public void resetGameState() {
        cancelTask();
        spectators.clear();
        respawning.clear();
        placedBlocks.clear();
        openedChests.clear();
        brokenBedBlocks.clear();
        clearWorldPoints();
        matchKills.clear();
        matchDeaths.clear();
        matchBeds.clear();
        matchCoins.clear();
        savedArmor.clear();
        savedShears.clear();
        spawnerTicks = 0;
        locatorIssued = false;
        countdownSeconds = 10;
        for (TeamColor color : teamColors) {
            bedAlive.put(color, true);
            List<UUID> list = teams.get(color);
            if (list != null) {
                list.clear();
            }
        }
        players.clear();
        playerNames.clear();
        state = ArenaState.WAITING;
    }
}
