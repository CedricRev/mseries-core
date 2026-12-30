package me.cedricrev.mseries.core.teleport;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

class PortalVisitsTest {

    @Test
    void netherAndEndNeedTheirAdvancement() {
        assertEquals(Optional.of(NamespacedKey.minecraft("story/enter_the_nether")),
                PortalVisits.advancement(World.Environment.NETHER));
        assertEquals(Optional.of(NamespacedKey.minecraft("story/enter_the_end")),
                PortalVisits.advancement(World.Environment.THE_END));
    }

    @Test
    void otherEnvironmentsNeedNothing() {
        assertEquals(Optional.empty(), PortalVisits.advancement(World.Environment.NORMAL));
        assertEquals(Optional.empty(), PortalVisits.advancement(World.Environment.CUSTOM));
    }
}
