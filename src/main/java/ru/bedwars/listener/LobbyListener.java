package ru.bedwars.listener;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.bedwars.arena.ArenaManager;
import ru.bedwars.game.GameManager;
import ru.bedwars.scoreboard.ScoreboardManager;

public class LobbyListener implements Listener {
    private final ArenaManager arenaManager;
    private final ScoreboardManager scoreboardManager;

    public LobbyListener(ArenaManager arenaManager, ScoreboardManager scoreboardManager) {
        this.arenaManager = arenaManager;
        this.scoreboardManager = scoreboardManager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Location lobbySpawn = ArenaManager.getLobbySpawnLocation();
        if (lobbySpawn != null) {
            GameManager.safeTeleport(player, lobbySpawn);
        }
        giveLobbyItems(player);
        scoreboardManager.update(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        arenaManager.leaveArena(event.getPlayer());
    }

    public static void giveLobbyItems(Player player) {
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        player.getEnderChest().clear();
        ItemStack compass = new ItemStack(Material.COMPASS);
        ItemMeta meta = compass.getItemMeta();
        meta.setDisplayName(MenuListener.COMPASS_NAME);
        compass.setItemMeta(meta);
        player.getInventory().setItem(1, compass);
    }

    public static void giveArenaWaitingItems(Player player) {
        player.getInventory().clear();
        ItemStack wool = new ItemStack(Material.WOOL);
        ItemMeta woolMeta = wool.getItemMeta();
        woolMeta.setDisplayName(MenuListener.TEAM_ITEM_NAME);
        wool.setItemMeta(woolMeta);
        player.getInventory().setItem(0, wool);

        ItemStack leaveBed = new ItemStack(Material.BED);
        ItemMeta bedMeta = leaveBed.getItemMeta();
        bedMeta.setDisplayName(MenuListener.LEAVE_BED_NAME);
        leaveBed.setItemMeta(bedMeta);
        player.getInventory().setItem(8, leaveBed);
    }
}
