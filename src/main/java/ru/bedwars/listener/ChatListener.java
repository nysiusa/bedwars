package ru.bedwars.listener;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import ru.bedwars.arena.Arena;
import ru.bedwars.arena.ArenaManager;
import ru.bedwars.arena.ArenaState;
import ru.bedwars.arena.TeamColor;

import java.util.Iterator;
import java.util.UUID;

public class ChatListener implements Listener {
    private final ArenaManager arenaManager;

    public ChatListener(ArenaManager arenaManager) {
        this.arenaManager = arenaManager;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        Player sender = event.getPlayer();
        Arena arena = arenaManager.getPlayerArena(sender.getUniqueId());

        if (arena == null) {
            // Лобби-чат: видят только игроки, которые тоже в лобби
            filterRecipientsToLobby(event);
            event.setFormat("§7[Лобби] §f%1$s§7: §f%2$s");
            return;
        }

        ArenaState state = arena.getState();
        TeamColor team = arena.getPlayerTeam(sender.getUniqueId());

        if (state == ArenaState.WAITING || state == ArenaState.STARTING) {
            filterRecipientsToArena(event, arena);
            String color = team != null ? team.getChatColor().toString() : "§7";
            event.setFormat(color + "%1$s§7: §f%2$s");
            return;
        }

        // Внутри игры (INGAME / ENDING)
        if (arena.getSpectators().contains(sender.getUniqueId())) {
            filterRecipientsToSpectators(event, arena);
            event.setFormat("§7[Наблюдатель] %1$s§7: §7%2$s");
            return;
        }

        String msg = event.getMessage();
        if (msg.startsWith("!")) {
            String trimmed = msg.substring(1).trim();
            if (trimmed.isEmpty()) {
                event.setCancelled(true);
                return;
            }
            event.setMessage(trimmed);
            filterRecipientsToArena(event, arena);
            String teamTag = team != null ? ("§7[" + team.getColoredName() + "§7] " + team.getChatColor()) : "§f";
            event.setFormat("§6Всем §8| " + teamTag + "%1$s§7: §f%2$s");
        } else {
            filterRecipientsToTeam(event, arena, team);
            String teamTag = team != null ? ("§7[" + team.getColoredName() + "§7] " + team.getChatColor()) : "§7";
            event.setFormat(teamTag + "%1$s§7: §f%2$s");
        }
    }

    private void filterRecipientsToLobby(AsyncPlayerChatEvent event) {
        Iterator<Player> it = event.getRecipients().iterator();
        while (it.hasNext()) {
            Player p = it.next();
            if (arenaManager.getPlayerArena(p.getUniqueId()) != null) {
                it.remove();
            }
        }
    }

    private void filterRecipientsToArena(AsyncPlayerChatEvent event, Arena arena) {
        Iterator<Player> it = event.getRecipients().iterator();
        while (it.hasNext()) {
            Player p = it.next();
            if (!arena.hasPlayer(p.getUniqueId())) {
                it.remove();
            }
        }
    }

    private void filterRecipientsToTeam(AsyncPlayerChatEvent event, Arena arena, TeamColor team) {
        Iterator<Player> it = event.getRecipients().iterator();
        while (it.hasNext()) {
            Player p = it.next();
            UUID uuid = p.getUniqueId();
            if (!arena.hasPlayer(uuid) || arena.getPlayerTeam(uuid) != team) {
                it.remove();
            }
        }
    }

    private void filterRecipientsToSpectators(AsyncPlayerChatEvent event, Arena arena) {
        Iterator<Player> it = event.getRecipients().iterator();
        while (it.hasNext()) {
            Player p = it.next();
            UUID uuid = p.getUniqueId();
            if (!arena.hasPlayer(uuid) || !arena.getSpectators().contains(uuid)) {
                it.remove();
            }
        }
    }
}
