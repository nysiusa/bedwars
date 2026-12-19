package ru.bedwars.npc;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import ru.bedwars.arena.Arena;
import ru.bedwars.arena.ArenaManager;
import ru.bedwars.arena.TeamColor;
import ru.bedwars.gui.ShopMenu;

public class NpcManager implements Listener {
    public static final String SHOP_NAME = "§eМагазин";
    public static final String UPGRADE_NAME = "§bУлучшения";

    private final ArenaManager arenaManager;

    public NpcManager(ArenaManager arenaManager) {
        this.arenaManager = arenaManager;
    }

    public Villager spawnShopNpc(Location loc) {
        return spawnNpc(loc, Villager.Profession.BLACKSMITH, SHOP_NAME);
    }

    public Villager spawnUpgradeNpc(Location loc) {
        return spawnNpc(loc, Villager.Profession.LIBRARIAN, UPGRADE_NAME);
    }

    public void spawnArenaNpcs(Arena arena, World world) {
        if (arena == null || world == null) {
            return;
        }
        for (Arena.Coords c : arena.getShopNpcCoords()) {
            Location loc = c.toLocation(world);
            if (!hasVillagerNearby(world, loc)) {
                spawnShopNpc(loc);
            }
        }
        for (Arena.Coords c : arena.getUpgradeNpcCoords()) {
            Location loc = c.toLocation(world);
            if (!hasVillagerNearby(world, loc)) {
                spawnUpgradeNpc(loc);
            }
        }
    }

    private boolean hasVillagerNearby(World world, Location loc) {
        world.getChunkAt(loc).load();
        for (Entity ent : world.getNearbyEntities(loc, 1.5, 1.5, 1.5)) {
            if (ent instanceof Villager) {
                return true;
            }
        }
        return false;
    }

    private Villager spawnNpc(Location loc, Villager.Profession profession, String name) {
        Villager villager = (Villager) loc.getWorld().spawnEntity(loc, EntityType.VILLAGER);
        villager.setProfession(profession);
        villager.setAdult();
        villager.setAgeLock(true);
        villager.setCanPickupItems(false);
        villager.setCustomName(name);
        villager.setCustomNameVisible(true);
        villager.addPotionEffect(new PotionEffect(PotionEffectType.SLOW, Integer.MAX_VALUE, 127, false, false));
        villager.setRemoveWhenFarAway(false);
        return villager;
    }

    @EventHandler
    public void onNpcDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Villager) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onNpcInteract(PlayerInteractEntityEvent event) {
        Entity entity = event.getRightClicked();
        if (!(entity instanceof Villager)) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        Arena arena = arenaManager.getPlayerArena(player.getUniqueId());
        if (arena != null && arena.isGhost(player.getUniqueId())) {
            return;
        }
        Villager villager = (Villager) entity;

        String rawName = villager.getCustomName() != null ? ChatColor.stripColor(villager.getCustomName()) : "";
        boolean isUpgrade = rawName.equalsIgnoreCase("Улучшения")
                || villager.getProfession() == Villager.Profession.LIBRARIAN;

        if (isUpgrade) {
            player.openInventory(ShopMenu.createUpgrades());
            return;
        }

        TeamColor color = arena != null ? arena.getPlayerTeam(player.getUniqueId()) : null;
        player.openInventory(ShopMenu.createShop(player, color));
    }
}
