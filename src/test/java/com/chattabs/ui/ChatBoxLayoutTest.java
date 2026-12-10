package com.chattabs.ui;

import com.chattabs.ui.ChatBoxLayout.Offset;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChatBoxLayoutTest {
    private static final int[][] SIZES = {{320, 240}, {427, 240}, {640, 360}, {960, 540}};

    @Test
    void editorBoxRoundTripsToTheRuntimeOffset() {
        for (int[] size : SIZES) {
            int sw = size[0], sh = size[1];
            int chatW = 160, hFocused = 90;
            Offset saved = ChatBoxLayout.fromBox(30, 50, hFocused, sh);
            assertEquals(saved, ChatBoxLayout.clamp(saved.x(), saved.y(), chatW, hFocused, sw, sh));
            assertEquals(30, ChatBoxLayout.left(saved.x()));
            assertEquals(50 + hFocused, ChatBoxLayout.bottom(sh, saved.y()));
        }
    }

    @Test
    void closedAndOpenChatShareTheBottomEdge() {
        int sh = 360;
        int bottom = ChatBoxLayout.bottom(sh, -12);
        assertEquals(sh - 40 - 12, bottom);
    }

    @Test
    void clampKeepsTheOpenBoxOnScreen() {
        Offset far = ChatBoxLayout.clamp(5000, -5000, 160, 90, 320, 240);
        assertEquals(320 - 160, ChatBoxLayout.left(far.x()));
        assertEquals(0, ChatBoxLayout.bottom(240, far.y()) - 90);
        Offset low = ChatBoxLayout.clamp(-5000, 5000, 160, 90, 320, 240);
        assertEquals(0, ChatBoxLayout.left(low.x()));
        assertEquals(240, ChatBoxLayout.bottom(240, low.y()));
    }

    @Test
    void defaultOffsetIsUntouchedByTheClamp() {
        for (int[] size : SIZES) {
            assertEquals(new Offset(0, 0), ChatBoxLayout.clamp(0, 0, 320, 180, size[0], size[1]));
        }
    }
}
