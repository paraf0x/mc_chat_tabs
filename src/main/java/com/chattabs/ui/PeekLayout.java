package com.chattabs.ui;

import java.util.List;

/**
 * Pure layout math for the Global Peek box. The editor and the HUD overlay both resolve
 * their rectangle through {@link #resolve}, so what the editor shows is what the game draws.
 *
 * A placement is an anchor corner plus the distance from the two anchored screen edges.
 * Anchoring to an edge keeps the box in place when the GUI scale or window size changes.
 * Height depends on the configured line count only, never on how many messages exist.
 */
public final class PeekLayout {
    public static final int PADDING = 4;
    public static final int LINE_HEIGHT = 9;
    public static final int HEADER_GAP = 2;
    public static final int MIN_WIDTH = 60;
    public static final int MIN_LINES = 1;
    public static final int MAX_LINES = 10;

    /** Default spot: bottom-left, 4 px from the left and 54 px above the bottom (just over the chat). */
    public static final Placement DEFAULT = new Placement(Anchor.BOTTOM_LEFT, 4, 54);

    private PeekLayout() {
    }

    public enum Anchor {
        TOP_LEFT(false, false),
        TOP_RIGHT(true, false),
        BOTTOM_LEFT(false, true),
        BOTTOM_RIGHT(true, true);

        private final boolean right;
        private final boolean bottom;

        Anchor(boolean right, boolean bottom) {
            this.right = right;
            this.bottom = bottom;
        }

        public boolean isRight() {
            return right;
        }

        public boolean isBottom() {
            return bottom;
        }

        public static Anchor of(boolean right, boolean bottom) {
            if (bottom) {
                return right ? BOTTOM_RIGHT : BOTTOM_LEFT;
            }
            return right ? TOP_RIGHT : TOP_LEFT;
        }
    }

    public record Rect(int x, int y, int w, int h) {
    }

    public record Placement(Anchor anchor, int offsetX, int offsetY) {
    }

    public static int height(int lines) {
        return PADDING * 2 + HEADER_GAP + LINE_HEIGHT * (clampLines(lines) + 1);
    }

    public static int clampLines(int lines) {
        return Math.max(MIN_LINES, Math.min(MAX_LINES, lines));
    }

    public static int clampWidth(int width, int screenW) {
        return Math.max(Math.min(MIN_WIDTH, screenW), Math.min(width, screenW));
    }

    /**
     * Resolves the on-screen rectangle.
     *
     * @param widthSetting saved width, or a value &lt;= 0 to follow {@code defaultWidth} (the vanilla chat width)
     */
    public static Rect resolve(Placement placement, int widthSetting, int defaultWidth, int lines,
                               int screenW, int screenH) {
        int w = clampWidth(widthSetting > 0 ? widthSetting : defaultWidth, screenW);
        int h = Math.min(height(lines), screenH);
        int x = placement.anchor().isRight() ? screenW - w - placement.offsetX() : placement.offsetX();
        int y = placement.anchor().isBottom() ? screenH - h - placement.offsetY() : placement.offsetY();
        x = Math.max(0, Math.min(x, screenW - w));
        y = Math.max(0, Math.min(y, screenH - h));
        return new Rect(x, y, w, h);
    }

    /** Turns a box the user dropped into a placement: the nearest corner plus the offsets from its edges. */
    public static Placement place(Rect r, int screenW, int screenH) {
        boolean right = r.x() + r.w() / 2 > screenW / 2;
        boolean bottom = r.y() + r.h() / 2 > screenH / 2;
        int offX = right ? screenW - (r.x() + r.w()) : r.x();
        int offY = bottom ? screenH - (r.y() + r.h()) : r.y();
        return new Placement(Anchor.of(right, bottom), Math.max(0, offX), Math.max(0, offY));
    }

    /**
     * Old configs stored an absolute top-left corner and a width. The result is the placement that
     * draws the same box at the current GUI size.
     */
    public static Placement migrateLegacy(int x, int y, int widthSetting, int defaultWidth, int lines,
                                          int screenW, int screenH) {
        int w = clampWidth(widthSetting > 0 ? widthSetting : defaultWidth, screenW);
        int h = Math.min(height(lines), screenH);
        int cx = Math.max(0, Math.min(x, screenW - w));
        int cy = Math.max(0, Math.min(y, screenH - h));
        return place(new Rect(cx, cy, w, h), screenW, screenH);
    }

    /** The newest {@code lines} entries, oldest first. The count of entries never changes the box. */
    public static <T> List<T> tail(List<T> wrapped, int lines) {
        int n = clampLines(lines);
        return wrapped.size() <= n ? wrapped : wrapped.subList(wrapped.size() - n, wrapped.size());
    }

    /** Number of text lines that fit in a box of the given height (header excluded). */
    public static int linesForHeight(int boxHeight) {
        return clampLines(Math.round((boxHeight - PADDING * 2 - HEADER_GAP) / (float) LINE_HEIGHT) - 1);
    }
}
