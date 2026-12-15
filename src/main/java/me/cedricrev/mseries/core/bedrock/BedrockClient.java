package me.cedricrev.mseries.core.bedrock;

public record BedrockClient(boolean bedrock, BedrockInputMode inputMode, String deviceOs) {

    public static final BedrockClient JAVA = new BedrockClient(false, BedrockInputMode.KEYBOARD_MOUSE, "JAVA");

    public boolean isTouch() {
        return this.inputMode == BedrockInputMode.TOUCH;
    }

    public boolean isController() {
        return this.inputMode == BedrockInputMode.CONTROLLER;
    }
}
