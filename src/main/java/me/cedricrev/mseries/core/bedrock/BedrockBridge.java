package me.cedricrev.mseries.core.bedrock;

import java.util.UUID;
import org.bukkit.Bukkit;
import org.geysermc.cumulus.form.Form;
import org.geysermc.floodgate.api.FloodgateApi;
import org.geysermc.floodgate.api.player.FloodgatePlayer;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.connection.GeyserConnection;

public final class BedrockBridge {

    private final boolean geyserPresent;
    private final boolean floodgatePresent;

    public BedrockBridge() {
        this(isPluginLoaded("Geyser-Spigot"), isPluginLoaded("floodgate"));
    }

    BedrockBridge(boolean geyserPresent, boolean floodgatePresent) {
        this.geyserPresent = geyserPresent;
        this.floodgatePresent = floodgatePresent;
    }

    public static BedrockBridge create() {
        return new BedrockBridge();
    }

    public boolean isAvailable() {
        return this.geyserPresent || this.floodgatePresent;
    }

    public boolean isBedrock(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        if (this.floodgatePresent && FloodgateAdapter.isBedrock(playerId)) {
            return true;
        }
        return this.geyserPresent && GeyserAdapter.isBedrock(playerId);
    }

    public BedrockClient client(UUID playerId) {
        if (playerId == null) {
            return BedrockClient.JAVA;
        }
        if (this.geyserPresent) {
            BedrockClient fromGeyser = GeyserAdapter.client(playerId);
            if (fromGeyser != null) {
                return fromGeyser;
            }
        }
        if (this.floodgatePresent) {
            BedrockClient fromFloodgate = FloodgateAdapter.client(playerId);
            if (fromFloodgate != null) {
                return fromFloodgate;
            }
        }
        return BedrockClient.JAVA;
    }

    public boolean hasFormOpen(UUID playerId) {
        if (playerId == null || !this.geyserPresent) {
            return false;
        }
        return GeyserAdapter.hasFormOpen(playerId);
    }

    public void closeForm(UUID playerId) {
        if (playerId != null && this.geyserPresent) {
            GeyserAdapter.closeForm(playerId);
        }
    }

    public boolean sendForm(UUID playerId, Form form) {
        if (playerId == null || form == null) {
            return false;
        }
        if (this.floodgatePresent && FloodgateAdapter.isBedrock(playerId)) {
            return FloodgateAdapter.sendForm(playerId, form);
        }
        if (this.geyserPresent && GeyserAdapter.isBedrock(playerId)) {
            return GeyserAdapter.sendForm(playerId, form);
        }
        return false;
    }

    private static boolean isPluginLoaded(String name) {
        return Bukkit.getServer() != null && Bukkit.getPluginManager().isPluginEnabled(name);
    }

    private static final class GeyserAdapter {

        private static GeyserConnection connection(UUID playerId) {
            try {
                GeyserApi api = GeyserApi.api();
                return api == null ? null : api.connectionByUuid(playerId);
            } catch (RuntimeException | LinkageError e) {
                return null;
            }
        }

        private static boolean isBedrock(UUID playerId) {
            return connection(playerId) != null;
        }

        private static BedrockClient client(UUID playerId) {
            GeyserConnection conn = connection(playerId);
            if (conn == null) {
                return null;
            }
            BedrockInputMode mode = conn.inputMode() == null
                    ? BedrockInputMode.UNKNOWN
                    : BedrockInputMode.fromName(conn.inputMode().name());
            String os = conn.platform() == null ? "UNKNOWN" : conn.platform().name();
            return new BedrockClient(true, mode, os);
        }

        private static boolean hasFormOpen(UUID playerId) {
            GeyserConnection conn = connection(playerId);
            return conn != null && conn.hasFormOpen();
        }

        private static void closeForm(UUID playerId) {
            GeyserConnection conn = connection(playerId);
            if (conn != null && conn.hasFormOpen()) {
                conn.closeForm();
            }
        }

        private static boolean sendForm(UUID playerId, Form form) {
            GeyserConnection conn = connection(playerId);
            return conn != null && conn.sendForm(form);
        }
    }

    private static final class FloodgateAdapter {

        private static FloodgatePlayer player(UUID playerId) {
            try {
                FloodgateApi api = FloodgateApi.getInstance();
                return api == null ? null : api.getPlayer(playerId);
            } catch (RuntimeException | LinkageError e) {
                return null;
            }
        }

        private static boolean isBedrock(UUID playerId) {
            try {
                FloodgateApi api = FloodgateApi.getInstance();
                return api != null && api.isFloodgatePlayer(playerId);
            } catch (RuntimeException | LinkageError e) {
                return false;
            }
        }

        private static BedrockClient client(UUID playerId) {
            FloodgatePlayer fp = player(playerId);
            if (fp == null) {
                return null;
            }
            BedrockInputMode mode = fp.getInputMode() == null
                    ? BedrockInputMode.UNKNOWN
                    : BedrockInputMode.fromName(fp.getInputMode().name());
            String os = fp.getDeviceOs() == null ? "UNKNOWN" : fp.getDeviceOs().name();
            return new BedrockClient(true, mode, os);
        }

        private static boolean sendForm(UUID playerId, Form form) {
            try {
                FloodgateApi api = FloodgateApi.getInstance();
                return api != null && api.sendForm(playerId, form);
            } catch (RuntimeException | LinkageError e) {
                return false;
            }
        }
    }
}
