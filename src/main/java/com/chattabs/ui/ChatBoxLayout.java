package com.chattabs.ui;

/**
 * Pure math for the chat offset. Vanilla anchors the chat at the bottom-left: the newest line sits
 * at {@code screenH - 40}, and the box grows upward (taller while the chat is open, shorter when closed).
 * The offset moves that anchor, so the bottom edge is the same in both states.
 */
public final class ChatBoxLayout {
    public static final int BASE_X = 4;
    public static final int BOTTOM_MARGIN = 40;

    private ChatBoxLayout() {
    }

    public record Offset(int x, int y) {
    }

    public static int left(int offsetX) {
        return BASE_X + offsetX;
    }

    public static int bottom(int screenH, int offsetY) {
        return screenH - BOTTOM_MARGIN + offsetY;
    }

    /** Keeps the open (tallest) chat box on screen. The vanilla spot (offset 0, 0) is always allowed. Used by the editor and the renderer. */
    public static Offset clamp(int offsetX, int offsetY, int chatW, int chatHFocused, int screenW, int screenH) {
        int minX = -BASE_X;
        int maxX = Math.max(0, screenW - chatW - BASE_X);
        int h = Math.min(chatHFocused, screenH);
        int minY = Math.min(0, h + BOTTOM_MARGIN - screenH);
        int maxY = BOTTOM_MARGIN;
        return new Offset(Math.max(minX, Math.min(offsetX, maxX)), Math.max(minY, Math.min(offsetY, maxY)));
    }

    /** Offset that puts the open chat box's top-left corner at (boxX, boxTop). */
    public static Offset fromBox(int boxX, int boxTop, int chatHFocused, int screenH) {
        return new Offset(boxX - BASE_X, boxTop + chatHFocused - (screenH - BOTTOM_MARGIN));
    }
}
