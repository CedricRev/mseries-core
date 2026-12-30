package me.cedricrev.mseries.core.teleport;

import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.advancement.Advancement;
import org.bukkit.entity.Player;

public final class PortalVisits {

    private PortalVisits() {
    }

    public static Optional<NamespacedKey> advancement(World.Environment environment) {
        if (environment == World.Environment.NETHER) {
            return Optional.of(NamespacedKey.minecraft("story/enter_the_nether"));
        }
        if (environment == World.Environment.THE_END) {
            return Optional.of(NamespacedKey.minecraft("story/enter_the_end"));
        }
        return Optional.empty();
    }

    public static boolean visited(Player player, World.Environment environment) {
        Optional<NamespacedKey> key = advancement(environment);
        if (key.isEmpty()) {
            return true;
        }
        Advancement advancement = Bukkit.getAdvancement(key.get());
        return advancement == null || player.getAdvancementProgress(advancement).isDone();
    }
}
