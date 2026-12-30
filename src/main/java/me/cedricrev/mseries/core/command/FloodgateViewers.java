package me.cedricrev.mseries.core.command;

import java.util.UUID;
import org.geysermc.floodgate.api.FloodgateApi;

final class FloodgateViewers {

    private FloodgateViewers() {
    }

    static boolean isBedrock(UUID player) {
        return FloodgateApi.getInstance().isFloodgatePlayer(player);
    }
}
