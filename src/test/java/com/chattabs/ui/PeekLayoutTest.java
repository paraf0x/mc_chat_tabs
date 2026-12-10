package com.chattabs.ui;

import com.chattabs.ui.PeekLayout.Anchor;
import com.chattabs.ui.PeekLayout.Placement;
import com.chattabs.ui.PeekLayout.Rect;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PeekLayoutTest {
    private static final int[][] SIZES = {{320, 240}, {427, 240}, {640, 360}, {960, 540}};

    private static Rect boxNear(Anchor anchor, int w, int lines, int sw, int sh) {
        int h = PeekLayout.height(lines);
        int x = anchor.isRight() ? sw - w - 13 : 11;
        int y = anchor.isBottom() ? sh - h - 17 : 9;
        return new Rect(x, y, w, h);
    }

    @Test
    void editorBoxRoundTripsToRuntimeRectAtEverySizeAndAnchor() {
        for (int[] size : SIZES) {
            int sw = size[0], sh = size[1];
            for (Anchor anchor : Anchor.values()) {
                for (int lines : new int[] {1, 4, 7, 10}) {
                    Rect dropped = boxNear(anchor, 150, lines, sw, sh);
                    Placement saved = PeekLayout.place(dropped, sw, sh);
                    assertEquals(anchor, saved.anchor(), sw + "x" + sh);
                    Rect runtime = PeekLayout.resolve(saved, 150, 999, lines, sw, sh);
                    assertEquals(dropped, runtime, sw + "x" + sh + " " + anchor + " lines " + lines);
                }
            }
        }
    }

    @Test
    void contentCountNeverChangesTheRect() {
        Placement p = new Placement(Anchor.BOTTOM_RIGHT, 6, 30);
        Rect expected = PeekLayout.resolve(p, -1, 200, 5, 640, 360);
        for (int messages = 0; messages <= 40; messages++) {
            List<String> wrapped = new ArrayList<>();
            for (int i = 0; i < messages; i++) wrapped.add("line " + i);
            assertTrue(PeekLayout.tail(wrapped, 5).size() <= 5);
            assertEquals(expected, PeekLayout.resolve(p, -1, 200, 5, 640, 360));
        }
    }

    @Test
    void tailKeepsTheNewestLinesInOrder() {
        List<Integer> all = List.of(1, 2, 3, 4, 5, 6);
        assertEquals(List.of(4, 5, 6), PeekLayout.tail(all, 3));
        assertEquals(List.of(1, 2), PeekLayout.tail(List.of(1, 2), 3));
    }

    @Test
    void anchoredEdgeStaysPutWhenTheWindowChanges() {
        Placement bottomRight = new Placement(Anchor.BOTTOM_RIGHT, 8, 20);
        Rect small = PeekLayout.resolve(bottomRight, 120, 0, 4, 320, 240);
        Rect large = PeekLayout.resolve(bottomRight, 120, 0, 4, 960, 540);
        assertEquals(320 - small.x() - small.w(), 960 - large.x() - large.w());
        assertEquals(240 - small.y() - small.h(), 540 - large.y() - large.h());
    }

    @Test
    void widthFollowsChatUntilTheUserSetsOne() {
        Placement p = PeekLayout.DEFAULT;
        assertEquals(180, PeekLayout.resolve(p, -1, 180, 4, 640, 360).w());
        assertEquals(220, PeekLayout.resolve(p, -1, 220, 4, 640, 360).w());
        assertEquals(100, PeekLayout.resolve(p, 100, 220, 4, 640, 360).w());
    }

    @Test
    void runtimeClampsLikeTheEditor() {
        Rect r = PeekLayout.resolve(new Placement(Anchor.TOP_LEFT, 900, 900), 400, 0, 10, 320, 240);
        assertEquals(320, r.w());
        assertTrue(r.x() >= 0 && r.x() + r.w() <= 320);
        assertTrue(r.y() >= 0 && r.y() + r.h() <= 240);
    }

    @Test
    void defaultPlacementMatchesTheOldAutoSpot() {
        Rect r = PeekLayout.resolve(PeekLayout.DEFAULT, -1, 160, 4, 640, 360);
        assertEquals(4, r.x());
        assertEquals(360 - 54, r.y() + r.h());
    }

    @Test
    void migrationKeepsTheBoxWhereItWasAtTheCurrentSize() {
        for (int[] size : SIZES) {
            int sw = size[0], sh = size[1];
            int x = 37, y = sh - 120, w = 170, lines = 4;
            Placement p = PeekLayout.migrateLegacy(x, y, w, 999, lines, sw, sh);
            Rect r = PeekLayout.resolve(p, w, 999, lines, sw, sh);
            assertEquals(x, r.x());
            assertEquals(y, r.y());
            assertEquals(w, r.w());
        }
    }

    @Test
    void linesForHeightInvertsHeight() {
        for (int lines = 1; lines <= 10; lines++) {
            assertEquals(lines, PeekLayout.linesForHeight(PeekLayout.height(lines)));
        }
        assertEquals(1, PeekLayout.linesForHeight(0));
        assertEquals(10, PeekLayout.linesForHeight(5000));
    }
}
