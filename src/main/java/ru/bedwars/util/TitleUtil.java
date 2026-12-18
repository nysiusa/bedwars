package ru.bedwars.util;

import net.md_5.bungee.api.chat.TextComponent;
import net.minecraft.server.v1_8_R3.PacketPlayOutTitle;
import net.minecraft.server.v1_8_R3.PlayerConnection;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;

public final class TitleUtil {
    private TitleUtil() {
    }

    public static void sendTitle(Player player, String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        if (player == null || !player.isOnline()) {
            return;
        }
        PlayerConnection conn = ((CraftPlayer) player).getHandle().playerConnection;
        conn.sendPacket(new PacketPlayOutTitle(fadeIn, stay, fadeOut));
        if (title != null) {
            conn.sendPacket(new PacketPlayOutTitle(
                    PacketPlayOutTitle.EnumTitleAction.TITLE,
                    TextComponent.fromLegacyText(title),
                    fadeIn, stay, fadeOut
            ));
        }
        if (subtitle != null) {
            conn.sendPacket(new PacketPlayOutTitle(
                    PacketPlayOutTitle.EnumTitleAction.SUBTITLE,
                    TextComponent.fromLegacyText(subtitle),
                    fadeIn, stay, fadeOut
            ));
        }
    }

    public static void clearTitle(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        PlayerConnection conn = ((CraftPlayer) player).getHandle().playerConnection;
        conn.sendPacket(new PacketPlayOutTitle(PacketPlayOutTitle.EnumTitleAction.RESET, (net.minecraft.server.v1_8_R3.IChatBaseComponent) null));
    }
}
