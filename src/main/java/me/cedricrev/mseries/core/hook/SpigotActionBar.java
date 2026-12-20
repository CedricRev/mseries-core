package me.cedricrev.mseries.core.hook;

import java.util.logging.Level;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.chat.ComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class SpigotActionBar {

    private static final Object LOCK = new Object();
    private static volatile boolean disabled;

    private SpigotActionBar() {
    }

    public static boolean send(Player player, String json) {
        if (disabled || player == null || json == null) {
            return false;
        }
        try {
            BaseComponent[] components = ComponentSerializer.parse(json);
            player.spigot().sendMessage(ChatMessageType.ACTION_BAR, components);
            return true;
        } catch (LinkageError | RuntimeException e) {
            disable(e);
            return false;
        }
    }

    private static void disable(Throwable cause) {
        synchronized (LOCK) {
            if (disabled) {
                return;
            }
            disabled = true;
        }
        Bukkit.getLogger().log(Level.WARNING, "[mseries-core] Could not send Bedrock action bars the Spigot way, "
                + "so the normal way is used instead: " + cause, cause);
    }
}
