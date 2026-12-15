package me.cedricrev.mseries.core.bedrock;

import java.util.Locale;

public enum BedrockInputMode {
    KEYBOARD_MOUSE("keyboard-mouse"),
    TOUCH("touch"),
    CONTROLLER("controller"),
    VR("vr"),
    UNKNOWN("unknown");

    private final String key;

    BedrockInputMode(String key) {
        this.key = key;
    }

    public String key() {
        return this.key;
    }

    public static BedrockInputMode fromName(String raw) {
        if (raw == null || raw.isBlank()) {
            return UNKNOWN;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (normalized.contains("TOUCH")) {
            return TOUCH;
        }
        if (normalized.contains("CONTROLLER")) {
            return CONTROLLER;
        }
        if (normalized.contains("KEYBOARD") || normalized.contains("MOUSE")) {
            return KEYBOARD_MOUSE;
        }
        if (normalized.contains("VR")) {
            return VR;
        }
        return UNKNOWN;
    }
}
