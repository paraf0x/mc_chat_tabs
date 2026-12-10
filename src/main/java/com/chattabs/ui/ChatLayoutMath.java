package com.chattabs.ui;

import com.chattabs.ChatTabsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;

/** Reads the vanilla chat size from the options. The placement math lives in {@link ChatBoxLayout} and {@link PeekLayout}. */
public final class ChatLayoutMath {
    private ChatLayoutMath() {
    }

    public static int getChatWidth(Minecraft client) {
        double scale = Math.max(client.options.chatScale().get(), 0.1);
        return (int) (ChatComponent.getWidth(client.options.chatWidth().get()) * scale);
    }

    /** Height of the open chat (chat screen showing). */
    public static int getChatHeight(Minecraft client) {
        double scale = Math.max(client.options.chatScale().get(), 0.1);
        return (int) (ChatComponent.getHeight(client.options.chatHeightFocused().get()) * scale);
    }

    /** Height of the closed chat (HUD only, fewer lines). */
    public static int getChatHeightUnfocused(Minecraft client) {
        double scale = Math.max(client.options.chatScale().get(), 0.1);
        return (int) (ChatComponent.getHeight(client.options.chatHeightUnfocused().get()) * scale);
    }

    /** The saved chat offset, clamped so the open chat stays on screen. Zero when the user never moved it. */
    public static ChatBoxLayout.Offset currentChatOffset(int screenW, int screenH) {
        ChatTabsConfig config = ChatTabsConfig.getInstance();
        if (!config.hasChatOffset()) {
            return new ChatBoxLayout.Offset(0, 0);
        }
        Minecraft client = Minecraft.getInstance();
        return ChatBoxLayout.clamp(config.getChatOffsetX(), config.getChatOffsetY(),
                getChatWidth(client), getChatHeight(client), screenW, screenH);
    }
}
