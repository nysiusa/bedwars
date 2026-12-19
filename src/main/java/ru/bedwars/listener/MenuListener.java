package ru.bedwars.listener;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import ru.bedwars.arena.Arena;
import ru.bedwars.arena.ArenaManager;
import ru.bedwars.arena.ArenaState;
import ru.bedwars.arena.TeamColor;
import ru.bedwars.game.GameManager;
import ru.bedwars.game.Messages;
import ru.bedwars.gui.ArenaSelectorMenu;
import ru.bedwars.gui.KitMenu;
import ru.bedwars.gui.ShopMenu;
import ru.bedwars.gui.TeamSelectorMenu;
import ru.bedwars.kit.KitType;
import ru.bedwars.stats.PlayerStats;
import ru.bedwars.stats.StatsManager;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class MenuListener implements Listener {
    public static final String COMPASS_NAME = "§aВыбор арены";
    public static final String TEAM_ITEM_NAME = "§aВыбор команды";
    public static final String KIT_ITEM_NAME = "§eСпособности";
    public static final String LEAVE_BED_NAME = "§cВыйти в лобби";

    private final ArenaManager arenaManager;
    private final GameManager gameManager;
    private final StatsManager statsManager;
    private final Map<UUID, String> pendingArenaSelection = new ConcurrentHashMap<>();

    public MenuListener(ArenaManager arenaManager, GameManager gameManager, StatsManager statsManager) {
        this.arenaManager = arenaManager;
        this.gameManager = gameManager;
        this.statsManager = statsManager;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null || !item.hasItemMeta() || !item.getItemMeta().hasDisplayName()) {
            return;
        }
        Player player = event.getPlayer();
        String name = item.getItemMeta().getDisplayName();

        if (item.getType() == Material.COMPASS && COMPASS_NAME.equals(name)) {
            event.setCancelled(true);
            player.openInventory(ArenaSelectorMenu.create(arenaManager));
        } else if (item.getType() == Material.WOOL && TEAM_ITEM_NAME.equals(name)) {
            event.setCancelled(true);
            Arena arena = arenaManager.getPlayerArena(player.getUniqueId());
            if (arena == null) {
                player.sendMessage("§cВы сейчас не находитесь на арене.");
                return;
            }
            if (arena.getState() == ArenaState.INGAME) {
                return;
            }
            player.openInventory(TeamSelectorMenu.create(arena));
        } else if (item.getType() == Material.WATCH && KIT_ITEM_NAME.equals(name)) {
            event.setCancelled(true);
            player.openInventory(KitMenu.create(statsManager.get(player.getUniqueId())));
        } else if (item.getType() == Material.BED && LEAVE_BED_NAME.equals(name)) {
            event.setCancelled(true);
            Arena arena = arenaManager.getPlayerArena(player.getUniqueId());
            boolean wasWaiting = arena != null && arena.getState().isJoinable();
            boolean wasInGame = arena != null && arena.getState() == ArenaState.INGAME;
            arenaManager.leaveArena(player);
            LobbyListener.giveLobbyItems(player);
            gameManager.updateScoreboard(player);
            player.sendMessage(Messages.LEFT_ARENA);
            if (wasWaiting) {
                gameManager.broadcast(arena, Messages.playerLeftWaiting(player.getName(), arena.getOnlineCount(), arena.getMaxPlayers()));
                gameManager.updateArenaScoreboards(arena);
            } else if (wasInGame) {
                gameManager.broadcast(arena, Messages.playerLeftGame(player.getName()));
                gameManager.checkWin(arena);
            }
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        String title = event.getView().getTitle();
        boolean isMenu = ArenaSelectorMenu.TITLE.equals(title)
                || TeamSelectorMenu.TITLE.equals(title)
                || KitMenu.TITLE.equals(title)
                || ShopMenu.TITLE.equals(title)
                || ShopMenu.UPGRADES_TITLE.equals(title);
        if (!isMenu) {
            return;
        }

        event.setCancelled(true);
        Player player = (Player) event.getWhoClicked();
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR || !clicked.hasItemMeta()) {
            return;
        }

        if (ArenaSelectorMenu.TITLE.equals(title)) {
            handleArenaMenuClick(player, event.getRawSlot(), clicked);
        } else if (TeamSelectorMenu.TITLE.equals(title)) {
            handleTeamMenuClick(player, event.getRawSlot());
        } else if (KitMenu.TITLE.equals(title)) {
            handleKitMenuClick(player, event.getRawSlot());
        } else if (ShopMenu.TITLE.equals(title)) {
            Arena arena = arenaManager.getPlayerArena(player.getUniqueId());
            TeamColor color = arena != null ? arena.getPlayerTeam(player.getUniqueId()) : null;
            ShopMenu.handleShopClick(player, event.getRawSlot(), color);
        }
    }

    private void handleKitMenuClick(Player player, int rawSlot) {
        KitType kit = KitType.bySlot(rawSlot);
        if (kit == null) {
            return;
        }
        UUID uuid = player.getUniqueId();
        PlayerStats stats = statsManager.get(uuid);
        if (stats.hasKit(kit.name())) {
            stats.setSelectedKit(kit.name());
            statsManager.markDirty(uuid);
            statsManager.flushPlayerIfDirtyAsync(uuid);
            player.sendMessage("§aВыбрана способность: §e" + kit.getDisplayName());
            player.playSound(player.getLocation(), Sound.ORB_PICKUP, 1.0f, 1.2f);
            player.openInventory(KitMenu.create(stats));
            return;
        }

        if (stats.getCoins() < kit.getPrice() && !player.isOp()) {
            player.sendMessage("§cНедостаточно монет! Нужно: §e" + kit.getPrice() + " §cмонет.");
            player.playSound(player.getLocation(), Sound.VILLAGER_NO, 1.0f, 1.0f);
            return;
        }

        if (stats.getCoins() >= kit.getPrice()) {
            stats.addCoins(-kit.getPrice());
        }
        stats.addOwnedKit(kit.name());
        stats.setSelectedKit(kit.name());
        statsManager.markDirty(uuid);
        statsManager.flushPlayerIfDirtyAsync(uuid);
        player.sendMessage("§aВы купили и выбрали способность: §e" + kit.getDisplayName() + "§a!");
        player.playSound(player.getLocation(), Sound.LEVEL_UP, 0.8f, 1.2f);
        player.openInventory(KitMenu.create(stats));
        gameManager.updateScoreboard(player);
    }

    private void handleArenaMenuClick(Player player, int rawSlot, ItemStack clicked) {
        if (rawSlot == ArenaSelectorMenu.QUICK_JOIN_SLOT) {
            Arena quick = arenaManager.findQuickJoinArena();
            if (quick == null) {
                player.sendMessage("§cСейчас нет доступных арен для быстрого входа.");
                return;
            }
            openTeamSelectionForJoin(player, quick);
            return;
        }

        if (clicked.getType() != Material.FIREWORK_CHARGE || !clicked.getItemMeta().hasDisplayName()) {
            return;
        }

        String id = ChatColor.stripColor(clicked.getItemMeta().getDisplayName());
        Arena arena = arenaManager.getArena(id);
        if (arena == null) {
            return;
        }
        if (!arena.getState().isJoinable()) {
            player.sendMessage("§cНа арене §f" + arena.getId() + " §cуже идёт игра.");
            return;
        }
        openTeamSelectionForJoin(player, arena);
    }

    private void openTeamSelectionForJoin(Player player, Arena arena) {
        if (!arena.getState().isJoinable() || arena.isFull()) {
            player.sendMessage("§cАрена §f" + arena.getId() + " §cсейчас недоступна или заполнена.");
            return;
        }
        pendingArenaSelection.put(player.getUniqueId(), arena.getId());
        player.openInventory(TeamSelectorMenu.create(arena));
    }

    private void joinWithTeam(Player player, Arena arena, TeamColor chosen) {
        if (!gameManager.joinArenaWithTeam(player, arena, chosen)) {
            player.closeInventory();
        }
    }

    private void handleTeamMenuClick(Player player, int rawSlot) {
        UUID uuid = player.getUniqueId();
        Arena currentArena = arenaManager.getPlayerArena(uuid);
        if (currentArena == null) {
            String pendingId = pendingArenaSelection.get(uuid);
            Arena targetArena = pendingId != null ? arenaManager.getArena(pendingId) : null;
            if (targetArena == null) {
                player.closeInventory();
                return;
            }
            List<TeamColor> colors = targetArena.getTeamColors();
            if (rawSlot < 0 || rawSlot >= colors.size()) {
                return;
            }
            pendingArenaSelection.remove(uuid);
            joinWithTeam(player, targetArena, colors.get(rawSlot));
            return;
        }

        if (currentArena.getState() == ArenaState.INGAME || currentArena.getState() == ArenaState.ENDING) {
            player.closeInventory();
            return;
        }

        List<TeamColor> colors = currentArena.getTeamColors();
        if (rawSlot < 0 || rawSlot >= colors.size()) {
            return;
        }
        TeamColor chosen = colors.get(rawSlot);
        if (chosen == currentArena.getPlayerTeam(uuid)) {
            player.sendMessage("§eВы уже находитесь в команде " + chosen.getColoredName() + "§e.");
            return;
        }
        if (currentArena.selectTeam(player, chosen)) {
            player.sendMessage("§aВы выбрали команду " + chosen.getColoredName() + "§a!");
            player.openInventory(TeamSelectorMenu.create(currentArena));
            gameManager.updateArenaScoreboards(currentArena);
            gameManager.checkStartCountdown(currentArena);
        } else {
            player.sendMessage("§cКоманда " + chosen.getColoredName() + " §cуже заполнена!");
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (TeamSelectorMenu.TITLE.equals(event.getView().getTitle())) {
            pendingArenaSelection.remove(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pendingArenaSelection.remove(event.getPlayer().getUniqueId());
    }
}
