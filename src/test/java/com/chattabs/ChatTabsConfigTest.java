package com.chattabs;

import com.chattabs.config.ChannelDefinition;
import com.chattabs.config.ServerProfile;
import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChatTabsConfigTest {

    private static final Gson GSON = new Gson();

    @Test
    void legacyConfigWithoutProfilesGetsDefaultProfile() {
        ChatTabsConfig config = GSON.fromJson("{\"idleSwitchSeconds\": 30}", ChatTabsConfig.class);
        boolean changed = config.normalize();

        assertTrue(changed);
        assertEquals(30, config.getIdleSwitchSeconds());
        assertEquals(1, config.getProfiles().size());
        assertEquals("global", config.getProfiles().get(0).validChannels().get(0).getId());
    }

    @Test
    void normalizeIsIdempotentOnMigratedConfig() {
        ChatTabsConfig config = GSON.fromJson("{}", ChatTabsConfig.class);
        config.normalize();
        assertFalse(config.normalize());
    }

    @Test
    void profileForAddressPrefersExactMatchThenDefault() {
        ChatTabsConfig config = GSON.fromJson("{}", ChatTabsConfig.class);
        config.normalize();
        config.getProfiles().add(new ServerProfile("srv", "play.example.net", ">",
                java.util.List.of(new ChannelDefinition("trade", "Trade", "[T]", "", true, false))));

        assertEquals("srv", config.profileForAddress("PLAY.EXAMPLE.NET").getName());
        assertEquals("default", config.profileForAddress("other.server").getName());
        assertEquals("default", config.profileForAddress(null).getName());
    }

    @Test
    void legacyAbsolutePeekIsMigratedWithoutAJump() {
        ChatTabsConfig config = GSON.fromJson(
                "{\"peekX\": 40, \"peekY\": 150, \"peekWidth\": 170, \"globalPeekLines\": 4}", ChatTabsConfig.class);
        assertTrue(config.migrateLegacyPeek(640, 360, 200));
        com.chattabs.ui.PeekLayout.Rect r = com.chattabs.ui.PeekLayout.resolve(
                config.getPeekPlacement(), config.hasPeekWidth() ? config.getPeekWidth() : -1, 200, 4, 640, 360);
        assertEquals(40, r.x());
        assertEquals(150, r.y());
        assertEquals(170, r.w());
        assertFalse(config.migrateLegacyPeek(640, 360, 200), "second run changes nothing");
    }

    @Test
    void legacyWidthEqualToChatWidthGoesBackToFollowing() {
        ChatTabsConfig config = GSON.fromJson("{\"peekX\": 4, \"peekY\": 10, \"peekWidth\": 200}", ChatTabsConfig.class);
        config.migrateLegacyPeek(640, 360, 200);
        assertFalse(config.hasPeekWidth());
    }

    @Test
    void resetPeekPositionRestoresDefaultAndKeepsLines() {
        ChatTabsConfig config = GSON.fromJson("{\"peekX\": 40, \"peekY\": 150, \"peekWidth\": 170, \"globalPeekLines\": 7}", ChatTabsConfig.class);
        config.migrateLegacyPeek(640, 360, 200);
        config.resetPeekPosition();
        assertFalse(config.hasPeekPlacement());
        assertFalse(config.hasPeekWidth());
        assertEquals(com.chattabs.ui.PeekLayout.DEFAULT, config.getPeekPlacement());
        assertEquals(7, config.getGlobalPeekLines());
        assertFalse(config.migrateLegacyPeek(640, 360, 200), "legacy x/y must not come back");
    }

    @Test
    void savedPlacementSurvivesAJsonRoundTrip() {
        ChatTabsConfig config = GSON.fromJson("{}", ChatTabsConfig.class);
        config.setPeekPlacement(new com.chattabs.ui.PeekLayout.Placement(com.chattabs.ui.PeekLayout.Anchor.TOP_RIGHT, 9, 21));
        ChatTabsConfig back = GSON.fromJson(GSON.toJson(config), ChatTabsConfig.class);
        assertEquals(config.getPeekPlacement(), back.getPeekPlacement());
    }
}
