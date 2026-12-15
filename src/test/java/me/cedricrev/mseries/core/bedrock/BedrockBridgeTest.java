package me.cedricrev.mseries.core.bedrock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.UUID;
import org.junit.jupiter.api.Test;

final class BedrockBridgeTest {

    @Test
    void parseInputModes() {
        assertEquals(BedrockInputMode.TOUCH, BedrockInputMode.fromName("TOUCH"));
        assertEquals(BedrockInputMode.CONTROLLER, BedrockInputMode.fromName("CONTROLLER"));
        assertEquals(BedrockInputMode.KEYBOARD_MOUSE, BedrockInputMode.fromName("KEYBOARD_MOUSE"));
        assertEquals(BedrockInputMode.VR, BedrockInputMode.fromName("VR"));
        assertEquals(BedrockInputMode.UNKNOWN, BedrockInputMode.fromName(""));
    }

    @Test
    void fallbackWithoutGeyser() {
        BedrockBridge bridge = new BedrockBridge(false, false);
        UUID player = UUID.randomUUID();
        assertFalse(bridge.isAvailable());
        assertFalse(bridge.isBedrock(player));
        assertFalse(bridge.hasFormOpen(player));
        assertEquals(BedrockClient.JAVA, bridge.client(player));
        bridge.closeForm(player);
    }
}
