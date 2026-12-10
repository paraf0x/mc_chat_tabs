package com.chattabs.ui;

import com.chattabs.ChatTabsConfig;
import com.chattabs.tab.TabManager;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class GlobalPeekOverlay {
    private static final int PADDING = PeekLayout.PADDING;
    private static final int LINE_HEIGHT = PeekLayout.LINE_HEIGHT;
    private static final int HEADER_GAP = PeekLayout.HEADER_GAP;
    private static final int HEADER_COLOR = 0xFFAAAAAA;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    // Pattern: "Rank PlayerName > message" — name is the last word before " > "
    private static final Pattern SENDER_PATTERN = Pattern.compile("^(.+?)\\s*>\\s*(.*)$");

    private GlobalPeekOverlay() {
    }

    public static void register() {
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("chattabs", "global_peek"),
                GlobalPeekOverlay::render
        );
    }

    private static final long FADE_DURATION_MS = 10_000L;
    private static final long FADE_OUT_MS = 2_000L;

    private static void render(GuiGraphicsExtractor context, DeltaTracker tickCounter) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) {
            return;
        }

        ChatTabsConfig config = ChatTabsConfig.getInstance();
        if (!config.isGlobalPeekEnabled()) {
            return;
        }

        TabManager tabManager = TabManager.getInstance();
        if (tabManager.isAllTabActive()) {
            return;
        }

        List<Component> messages = tabManager.getGlobalPeekMessages();
        if (messages.isEmpty()) {
            return;
        }

        long elapsed = System.currentTimeMillis() - tabManager.getLastPeekMessageAt();
        if (elapsed > FADE_DURATION_MS) {
            return;
        }

        // Calculate opacity for fade-out in the last FADE_OUT_MS
        float opacity = 1.0f;
        if (elapsed > FADE_DURATION_MS - FADE_OUT_MS) {
            opacity = 1.0f - (float) (elapsed - (FADE_DURATION_MS - FADE_OUT_MS)) / FADE_OUT_MS;
        }
        int alpha = (int) (opacity * 0x88);
        if (alpha <= 4) return;
        int textAlpha = (int) (opacity * 255);
        if (textAlpha <= 4) return;

        int screenW = context.guiWidth();
        int screenH = context.guiHeight();
        int chatWidth = ChatLayoutMath.getChatWidth(client);
        if (config.migrateLegacyPeek(screenW, screenH, chatWidth)) {
            config.save();
        }
        PeekLayout.Rect rect = resolveRect(config, chatWidth, screenW, screenH);
        List<Component> lines = buildLines(client.font, rect.w() - PADDING * 2, config.getGlobalPeekLines(), messages);
        draw(context, client.font, rect, lines, alpha, textAlpha);
    }

    /** The one rectangle both the HUD and the layout editor use. */
    public static PeekLayout.Rect resolveRect(ChatTabsConfig config, int chatWidth, int screenW, int screenH) {
        return PeekLayout.resolve(config.getPeekPlacement(), config.hasPeekWidth() ? config.getPeekWidth() : -1,
                chatWidth, config.getGlobalPeekLines(), screenW, screenH);
    }

    /** Wraps the newest messages and keeps the newest {@code maxLines} wrapped lines. */
    public static List<Component> buildLines(Font font, int textWidth, int maxLines, List<Component> messages) {
        List<Component> wrapped = new ArrayList<>();
        for (int i = messages.size() - 1; i >= 0 && wrapped.size() < maxLines; i--) {
            List<Component> lines = wrapText(font, colorizeSender(messages.get(i).getString()), textWidth);
            wrapped.addAll(0, lines);
        }
        return new ArrayList<>(PeekLayout.tail(wrapped, maxLines));
    }

    /** Draws the box with a fixed rectangle; the header takes the first row, lines fill from the top. */
    public static void draw(GuiGraphicsExtractor context, Font font, PeekLayout.Rect rect, List<Component> lines,
                            int alpha, int textAlpha) {
        context.fill(rect.x(), rect.y(), rect.x() + rect.w(), rect.y() + rect.h(), alpha << 24);

        int headerColor = (textAlpha << 24) | (HEADER_COLOR & 0x00FFFFFF);
        context.text(font, "Global", rect.x() + PADDING, rect.y() + PADDING, headerColor, true);

        int textColor = (textAlpha << 24) | (TEXT_COLOR & 0x00FFFFFF);
        int textY = rect.y() + PADDING + LINE_HEIGHT + HEADER_GAP;
        for (Component line : lines) {
            context.text(font, line, rect.x() + PADDING, textY, textColor, true);
            textY += LINE_HEIGHT;
        }
    }

    public static Component colorizeSender(String text) {
        Matcher matcher = SENDER_PATTERN.matcher(text);
        if (!matcher.find()) {
            return Component.literal(text);
        }

        String senderPart = matcher.group(1).trim();
        String messagePart = matcher.group(2).trim();

        // Extract the player name (last word in sender part, which may include rank)
        String[] parts = senderPart.split("\\s+");
        String playerName = parts[parts.length - 1];
        String rankPrefix = parts.length > 1 ? senderPart.substring(0, senderPart.lastIndexOf(playerName)).trim() + " " : "";

        MutableComponent result = Component.empty();
        if (!rankPrefix.isEmpty()) {
            result.append(Component.literal(rankPrefix).setStyle(Style.EMPTY.withColor(ChatFormatting.GRAY)));
        }
        result.append(Component.literal(playerName).setStyle(Style.EMPTY.withColor(ChatFormatting.YELLOW)));
        result.append(Component.literal(" > ").setStyle(Style.EMPTY.withColor(ChatFormatting.DARK_GRAY)));
        result.append(Component.literal(messagePart).setStyle(Style.EMPTY.withColor(ChatFormatting.WHITE)));

        return result;
    }

    public static List<Component> wrapText(Font textRenderer, Component text, int maxWidth) {
        List<Component> lines = new ArrayList<>();
        String str = text.getString();

        // If it fits in one line, just return it
        if (textRenderer.width(text) <= maxWidth) {
            lines.add(text);
            return lines;
        }

        // Simple word-wrap on the string, re-colorize each line
        String[] words = str.split("\\s+");
        StringBuilder currentLine = new StringBuilder();
        for (String word : words) {
            String test = currentLine.isEmpty() ? word : currentLine + " " + word;
            if (textRenderer.width(test) > maxWidth && !currentLine.isEmpty()) {
                lines.add(Component.literal(currentLine.toString()).setStyle(Style.EMPTY.withColor(ChatFormatting.WHITE)));
                currentLine = new StringBuilder(word);
            } else {
                if (!currentLine.isEmpty()) currentLine.append(" ");
                currentLine.append(word);
            }
        }
        if (!currentLine.isEmpty()) {
            lines.add(Component.literal(currentLine.toString()).setStyle(Style.EMPTY.withColor(ChatFormatting.WHITE)));
        }

        // Keep the first line colorized
        if (!lines.isEmpty()) {
            Matcher matcher = SENDER_PATTERN.matcher(lines.get(0).getString());
            if (matcher.find()) {
                lines.set(0, colorizeSender(lines.get(0).getString()));
            }
        }

        return lines;
    }
}
