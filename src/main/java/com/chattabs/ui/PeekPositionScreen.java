package com.chattabs.ui;

import com.chattabs.ChatTabsConfig;
import com.chattabs.tab.TabManager;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Layout editor. The Global Peek box and the chat box are drawn from the same math the HUD uses
 * ({@link PeekLayout}, {@link ChatBoxLayout}), so closing the editor leaves the game exactly as shown.
 */
public class PeekPositionScreen extends Screen {
    private static final int GRAB = 5;          // grab band around an edge, in GUI px
    private static final int CORNER = 9;

    private static final int DIM = 0x66000000;
    private static final int PEEK_BG = 0x88000000;
    private static final int PEEK_COLOR = 0xFFFFD84A;
    private static final int PEEK_HOT = 0xFFFFF0A0;
    private static final int CHAT_COLOR = 0xFF4DA6FF;
    private static final int CHAT_HOT = 0xFFA6D2FF;
    private static final int LABEL = 0xFFE6E6E6;
    private static final int HINT = 0xFFB0B0B0;

    private static final String[] PEEK_SAMPLES = {
            "Alex > Anyone up for a raid at the old fortress?",
            "Sam > Trading 32 iron for diamonds at spawn",
            "Kai > Server restarts in 5 minutes, save your builds",
            "Jo > Found a village near the desert temple",
            "Mia > Selling stacks of oak logs, 3 each",
            "Lee > Who owns the farm by the lake?",
            "Ren > Meet at the market in two minutes",
            "Ada > New shop open, everything half price",
            "Tom > Looking for a team for the arena",
            "Eve > Welcome everyone, have fun",
    };
    private static final String[] CHAT_SAMPLES = {
            "[L] Nearby > Anyone seen my dog?", "[L] Jo > Heading to spawn", "<You> hello",
            "[G] Sam > Trade at the market", "[L] Kai > On my way", "[G] Mia > Nice build",
            "[L] Lee > Thanks", "[G] Ren > See you later", "[L] Ada > Be right back", "[G] Tom > gg",
    };

    private enum Drag { NONE, PEEK_MOVE, PEEK_WIDTH, PEEK_LINES, PEEK_BOTH, CHAT_MOVE }

    // Peek box (height follows the line count)
    private int peekX, peekY, peekW, peekLines;
    private boolean peekMoved, peekResized;
    // Chat box, drawn as the open (focused) extent; the closed extent shares its bottom edge
    private int chatX, chatTop, chatW, chatHFocused, chatHUnfocused;
    private boolean chatMoved;

    private Drag drag = Drag.NONE;
    private int dragDx, dragDy;
    private boolean saved;

    public PeekPositionScreen() {
        super(Component.literal("Layout Editor"));
    }

    /** The peek box as currently drawn (also read by the gametest). */
    public PeekLayout.Rect peekRect() {
        return new PeekLayout.Rect(peekX, peekY, peekW, peekH());
    }

    /** Top-left of the open chat box, width and open height. */
    public PeekLayout.Rect chatRect() {
        return new PeekLayout.Rect(chatX, chatTop, chatW, chatHFocused);
    }

    private int peekH() {
        return PeekLayout.height(peekLines);
    }

    @Override
    protected void init() {
        ChatTabsConfig config = ChatTabsConfig.getInstance();
        int defaultChatW = ChatLayoutMath.getChatWidth(minecraft);
        if (config.migrateLegacyPeek(width, height, defaultChatW)) {
            config.save();
        }

        peekLines = config.getGlobalPeekLines();
        PeekLayout.Rect r = GlobalPeekOverlay.resolveRect(config, defaultChatW, width, height);
        peekX = r.x();
        peekY = r.y();
        peekW = r.w();
        peekMoved = false;
        peekResized = false;

        chatW = defaultChatW;
        chatHFocused = ChatLayoutMath.getChatHeight(minecraft);
        chatHUnfocused = Math.min(ChatLayoutMath.getChatHeightUnfocused(minecraft), chatHFocused);
        ChatBoxLayout.Offset o = ChatBoxLayout.clamp(config.getChatOffsetX(), config.getChatOffsetY(),
                chatW, chatHFocused, width, height);
        chatX = ChatBoxLayout.left(o.x());
        chatTop = ChatBoxLayout.bottom(height, o.y()) - chatHFocused;
        chatMoved = false;
    }

    // ---------------------------------------------------------------- render

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        g.fill(0, 0, width, height, DIM);

        Drag hover = drag != Drag.NONE ? drag : hit(mouseX, mouseY);
        boolean chatHot = hover == Drag.CHAT_MOVE;
        boolean peekHot = hover != Drag.NONE && hover != Drag.CHAT_MOVE;

        drawChat(g, chatHot);
        drawPeek(g, hover, peekHot);

        String hint = "Drag a box to move it  |  Drag the yellow edges to resize  |  R reset  |  Esc save";
        g.text(font, hint, (width - font.width(hint)) / 2, 8, HINT, true);
    }

    private void drawChat(GuiGraphicsExtractor g, boolean hot) {
        int color = hot ? CHAT_HOT : CHAT_COLOR;
        int bottom = chatTop + chatHFocused;
        int closedTop = bottom - chatHUnfocused;

        // Open extent: faint, with the text that only shows while the chat is open.
        g.fill(chatX, chatTop, chatX + chatW, closedTop, 0x33000000 | (CHAT_COLOR & 0xFFFFFF));
        border(g, chatX, chatTop, chatW, chatHFocused, color & 0x88FFFFFF | 0x88000000, 1);
        // Closed extent: what stays on the HUD, bottom aligned like vanilla.
        g.fill(chatX, closedTop, chatX + chatW, bottom, 0x66000000);
        border(g, chatX, closedTop, chatW, chatHUnfocused, color, 1);

        int y = bottom - 9;
        for (int i = CHAT_SAMPLES.length - 1; i >= 0 && y >= chatTop; i--) {
            boolean closedLine = y >= closedTop;
            g.text(font, CHAT_SAMPLES[i], chatX + 2, y, closedLine ? 0xFFEFEFEF : 0x99CCCCCC, true);
            y -= 9;
        }

        ChatBoxLayout.Offset o = ChatBoxLayout.fromBox(chatX, chatTop, chatHFocused, height);
        String label = "Chat  |  offset " + o.x() + ", " + o.y() + "  |  open " + chatHFocused + " px, closed " + chatHUnfocused + " px";
        labelAt(g, label, chatX, chatTop, bottom, true, color);
    }

    private void drawPeek(GuiGraphicsExtractor g, Drag hover, boolean hot) {
        int color = hot ? PEEK_HOT : PEEK_COLOR;
        PeekLayout.Rect rect = new PeekLayout.Rect(peekX, peekY, peekW, peekH());

        List<Component> messages = TabManager.getInstance().getGlobalPeekMessages();
        if (messages == null || messages.isEmpty()) {
            messages = new ArrayList<>();
            for (String s : PEEK_SAMPLES) {
                messages.add(Component.literal(s));
            }
        }
        List<Component> lines = GlobalPeekOverlay.buildLines(font, peekW - PeekLayout.PADDING * 2, peekLines, messages);
        GlobalPeekOverlay.draw(g, font, rect, lines, 0x88, 255);
        border(g, peekX, peekY, peekW, peekH(), color, 1);

        // Handles: faint at rest, bright when the pointer is on them.
        handle(g, peekX + peekW - 2, peekY + peekH() / 2 - 8, 4, 16, hover == Drag.PEEK_WIDTH);
        handle(g, peekX + peekW / 2 - 8, peekY + peekH() - 2, 16, 4, hover == Drag.PEEK_LINES);
        handle(g, peekX + peekW - CORNER + 1, peekY + peekH() - CORNER + 1, CORNER, CORNER, hover == Drag.PEEK_BOTH);

        PeekLayout.Placement p = PeekLayout.place(rect, width, height);
        String label = "Global Peek  |  " + peekLines + (peekLines == 1 ? " line" : " lines") + "  |  " + peekW + " px wide"
                + (peekResized || ChatTabsConfig.getInstance().hasPeekWidth() ? "" : " (follows chat)")
                + "  |  " + p.anchor().name().toLowerCase().replace('_', ' ');
        labelAt(g, label, peekX, peekY, peekY + peekH(), false, color);
    }

    private void handle(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hot) {
        g.fill(x, y, x + w, y + h, hot ? 0xFFFFFFFF : 0xCCFFD84A);
    }

    private void border(GuiGraphicsExtractor g, int x, int y, int w, int h, int color, int t) {
        g.fill(x - t, y - t, x + w + t, y, color);
        g.fill(x - t, y + h, x + w + t, y + h + t, color);
        g.fill(x - t, y, x, y + h, color);
        g.fill(x + w, y, x + w + t, y + h, color);
    }

    /** Readout above the box, or below it when the box is too close to the hint line or to the bottom edge. */
    private void labelAt(GuiGraphicsExtractor g, String text, int x, int boxTop, int boxBottom, boolean preferBelow, int color) {
        int tw = font.width(text);
        int lx = Math.max(2, Math.min(x, width - tw - 2));
        boolean fitsAbove = boxTop >= 30;
        boolean fitsBelow = boxBottom + 14 <= height;
        boolean below = (preferBelow && fitsBelow) || !fitsAbove;
        if (below && !fitsBelow) {
            below = false;
        }
        int ly = below ? boxBottom + 4 : Math.max(boxTop - 12, 19);
        g.fill(lx - 2, ly - 2, lx + tw + 2, ly + 10, 0xB0000000);
        g.text(font, text, lx, ly, color, true);
    }

    // ----------------------------------------------------------------- input

    private Drag hit(double mx, double my) {
        int ph = peekH();
        boolean inX = mx >= peekX - GRAB && mx <= peekX + peekW + GRAB;
        boolean inY = my >= peekY - GRAB && my <= peekY + ph + GRAB;
        if (inX && inY) {
            boolean nearRight = mx >= peekX + peekW - GRAB;
            boolean nearBottom = my >= peekY + ph - GRAB;
            if (mx >= peekX + peekW - CORNER && my >= peekY + ph - CORNER) return Drag.PEEK_BOTH;
            if (nearRight && my >= peekY && my <= peekY + ph) return Drag.PEEK_WIDTH;
            if (nearBottom && mx >= peekX && mx <= peekX + peekW) return Drag.PEEK_LINES;
            if (mx >= peekX && mx <= peekX + peekW && my >= peekY && my <= peekY + ph) return Drag.PEEK_MOVE;
        }
        if (mx >= chatX && mx <= chatX + chatW && my >= chatTop && my <= chatTop + chatHFocused) {
            return Drag.CHAT_MOVE;
        }
        return Drag.NONE;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        if (click.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(click, doubled);
        Drag target = hit(click.x(), click.y());
        if (target == Drag.NONE) return super.mouseClicked(click, doubled);
        drag = target;
        if (target == Drag.PEEK_MOVE) {
            dragDx = (int) click.x() - peekX;
            dragDy = (int) click.y() - peekY;
        } else if (target == Drag.PEEK_WIDTH || target == Drag.PEEK_LINES || target == Drag.PEEK_BOTH) {
            // Resize relative to where the edge was grabbed, so the box does not jump under the pointer.
            dragDx = (int) click.x() - (peekX + peekW);
            dragDy = (int) click.y() - (peekY + peekH());
        } else if (target == Drag.CHAT_MOVE) {
            dragDx = (int) click.x() - chatX;
            dragDy = (int) click.y() - chatTop;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
        if (click.button() != InputConstants.MOUSE_BUTTON_LEFT || drag == Drag.NONE) {
            return super.mouseDragged(click, deltaX, deltaY);
        }
        int mx = (int) click.x();
        int my = (int) click.y();
        switch (drag) {
            case PEEK_MOVE -> {
                peekX = mx - dragDx;
                peekY = my - dragDy;
                peekMoved = true;
            }
            case PEEK_WIDTH -> resizeWidth(mx);
            case PEEK_LINES -> resizeLines(my);
            case PEEK_BOTH -> {
                resizeWidth(mx);
                resizeLines(my);
            }
            case CHAT_MOVE -> {
                chatX = mx - dragDx;
                chatTop = my - dragDy;
                chatMoved = true;
            }
            default -> { }
        }
        clampPeek();
        clampChat();
        return true;
    }

    private void resizeWidth(int mx) {
        peekW = mx - dragDx - peekX;
        peekResized = true;
    }

    private void resizeLines(int my) {
        peekLines = PeekLayout.linesForHeight(my - dragDy - peekY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        if (click.button() == InputConstants.MOUSE_BUTTON_LEFT && drag != Drag.NONE) {
            drag = Drag.NONE;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (input.key() == InputConstants.KEY_R) {
            reset();
            return true;
        }
        return super.keyPressed(input);
    }

    /** Back to defaults, saved right away. The editor stays open showing the defaults. */
    private void reset() {
        ChatTabsConfig config = ChatTabsConfig.getInstance();
        config.resetPeekPosition();
        config.resetChatOffset();
        config.setGlobalPeekLines(ChatTabsConfig.DEFAULT_PEEK_LINES);
        config.save();
        drag = Drag.NONE;
        init();
    }

    @Override
    public void onClose() {
        if (!saved) {
            saved = true;
            commit();
        }
        super.onClose();
    }

    private void commit() {
        ChatTabsConfig config = ChatTabsConfig.getInstance();
        config.setGlobalPeekLines(peekLines);
        if (peekMoved || peekResized) {
            clampPeek();
            config.setPeekPlacement(PeekLayout.place(new PeekLayout.Rect(peekX, peekY, peekW, peekH()), width, height));
        }
        if (peekResized) {
            config.setPeekWidth(peekW);
        }
        if (chatMoved) {
            clampChat();
            ChatBoxLayout.Offset o = ChatBoxLayout.fromBox(chatX, chatTop, chatHFocused, height);
            config.setChatOffset(o.x(), o.y());
        }
        config.save();
    }

    private void clampPeek() {
        peekW = PeekLayout.clampWidth(peekW, width);
        peekX = Math.max(0, Math.min(peekX, width - peekW));
        peekY = Math.max(0, Math.min(peekY, height - peekH()));
        if (peekH() > height) {
            peekLines = PeekLayout.linesForHeight(height);
        }
    }

    private void clampChat() {
        ChatBoxLayout.Offset o = ChatBoxLayout.fromBox(chatX, chatTop, chatHFocused, height);
        ChatBoxLayout.Offset c = ChatBoxLayout.clamp(o.x(), o.y(), chatW, chatHFocused, width, height);
        chatX = ChatBoxLayout.left(c.x());
        chatTop = ChatBoxLayout.bottom(height, c.y()) - chatHFocused;
    }
}
