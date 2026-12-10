package com.chattabs;

import com.chattabs.config.ServerProfile;
import com.chattabs.ui.PeekLayout;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class ChatTabsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("chattabs.json");

    private static ChatTabsConfig instance;

    private int idleSwitchSeconds = -1;
    private boolean globalPeekEnabled = true;
    public static final int DEFAULT_PEEK_LINES = 4;
    private int globalPeekLines = DEFAULT_PEEK_LINES;
    private int peekX = -1;      // legacy absolute position (before 1.7.3); migrated to the anchor form on first use
    private int peekY = -1;      // legacy
    private PeekLayout.Anchor peekAnchor;  // null = default spot
    private int peekOffsetX;     // distance from the anchored left/right screen edge
    private int peekOffsetY;     // distance from the anchored top/bottom screen edge
    private int peekWidth = -1;  // -1 = follow the vanilla chat width
    private int chatOffsetX = 0;
    private int chatOffsetY = 0;
    private ChatMode chatMode = ChatMode.FILTERED;
    private List<ServerProfile> profiles = new ArrayList<>();

    public static ChatTabsConfig getInstance() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    public int getIdleSwitchSeconds() {
        return idleSwitchSeconds;
    }

    public boolean isIdleSwitchDisabled() {
        return idleSwitchSeconds <= 0;
    }

    public void setIdleSwitchSeconds(int idleSwitchSeconds) {
        this.idleSwitchSeconds = idleSwitchSeconds <= 0 ? -1 : idleSwitchSeconds;
    }

    public String getIdleSwitchLabel() {
        return isIdleSwitchDisabled() ? "never" : idleSwitchSeconds + "s";
    }

    public boolean isGlobalPeekEnabled() {
        return globalPeekEnabled;
    }

    public void setGlobalPeekEnabled(boolean globalPeekEnabled) {
        this.globalPeekEnabled = globalPeekEnabled;
    }

    public int getGlobalPeekLines() {
        return PeekLayout.clampLines(globalPeekLines);
    }

    public void setGlobalPeekLines(int globalPeekLines) {
        this.globalPeekLines = PeekLayout.clampLines(globalPeekLines);
    }

    public int getPeekWidth() {
        return peekWidth;
    }

    public boolean hasPeekWidth() {
        return peekWidth > 0;
    }

    public void setPeekWidth(int width) {
        this.peekWidth = Math.max(PeekLayout.MIN_WIDTH, width);
    }

    public void clearPeekWidth() {
        this.peekWidth = -1;
    }

    public boolean hasPeekPlacement() {
        return peekAnchor != null;
    }

    public PeekLayout.Placement getPeekPlacement() {
        return peekAnchor == null ? PeekLayout.DEFAULT
                : new PeekLayout.Placement(peekAnchor, Math.max(0, peekOffsetX), Math.max(0, peekOffsetY));
    }

    public void setPeekPlacement(PeekLayout.Placement placement) {
        this.peekAnchor = placement.anchor();
        this.peekOffsetX = placement.offsetX();
        this.peekOffsetY = placement.offsetY();
        this.peekX = -1;
        this.peekY = -1;
    }

    /** Back to the default spot, vanilla chat width and no legacy position. Line count is kept. */
    public void resetPeekPosition() {
        this.peekX = -1;
        this.peekY = -1;
        this.peekAnchor = null;
        this.peekOffsetX = 0;
        this.peekOffsetY = 0;
        this.peekWidth = -1;
    }

    /**
     * Converts a pre-1.7.3 absolute position into the anchor form at the given GUI size, so the box
     * does not jump. A saved width equal to the current chat width goes back to following it.
     *
     * @return true when the config changed and should be saved
     */
    public boolean migrateLegacyPeek(int screenW, int screenH, int chatWidth) {
        if (peekAnchor != null || peekX < 0 || peekY < 0) {
            return false;
        }
        setPeekPlacement(PeekLayout.migrateLegacy(peekX, peekY, peekWidth, chatWidth,
                getGlobalPeekLines(), screenW, screenH));
        if (peekWidth == chatWidth) {
            peekWidth = -1;
        }
        return true;
    }

    public int getChatOffsetX() {
        return chatOffsetX;
    }

    public int getChatOffsetY() {
        return chatOffsetY;
    }

    public boolean hasChatOffset() {
        return chatOffsetX != 0 || chatOffsetY != 0;
    }

    public void setChatOffset(int x, int y) {
        this.chatOffsetX = x;
        this.chatOffsetY = y;
    }

    public void resetChatOffset() {
        this.chatOffsetX = 0;
        this.chatOffsetY = 0;
    }

    public ChatMode getChatMode() {
        return chatMode == null ? ChatMode.FILTERED : chatMode;
    }

    public boolean isSingleWindowMode() {
        return getChatMode() == ChatMode.SINGLE_WINDOW;
    }

    public void setChatMode(ChatMode chatMode) {
        this.chatMode = chatMode == null ? ChatMode.FILTERED : chatMode;
    }

    public List<ServerProfile> getProfiles() {
        if (profiles == null) {
            profiles = new ArrayList<>();
        }
        return profiles;
    }

    public ServerProfile profileForAddress(String address) {
        for (ServerProfile profile : getProfiles()) {
            if (profile != null && profile.matchesAddress(address)) {
                return profile;
            }
        }
        for (ServerProfile profile : getProfiles()) {
            if (profile != null && profile.isDefaultProfile()) {
                return profile;
            }
        }
        return ServerProfile.builtInDefault();
    }

    public static void reload() {
        instance = load();
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
                GSON.toJson(this, writer);
            }
        } catch (IOException exception) {
            ChatTabsMod.LOGGER.error("Failed to save Chat Tabs config", exception);
        }
    }

    private static ChatTabsConfig load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                ChatTabsConfig loaded = GSON.fromJson(reader, ChatTabsConfig.class);
                if (loaded != null) {
                    if (loaded.normalize()) {
                        loaded.save();
                    }
                    return loaded;
                }
            } catch (IOException exception) {
                ChatTabsMod.LOGGER.error("Failed to load Chat Tabs config", exception);
            }
        }

        ChatTabsConfig config = new ChatTabsConfig();
        config.normalize();
        config.save();
        return config;
    }

    /** Brings the config into a valid state; returns true when something changed. */
    public boolean normalize() {
        boolean changed = false;
        int clampedLines = PeekLayout.clampLines(globalPeekLines);
        if (clampedLines != globalPeekLines) {
            globalPeekLines = clampedLines;
            changed = true;
        }
        if (peekWidth != -1 && peekWidth < PeekLayout.MIN_WIDTH) {
            peekWidth = PeekLayout.MIN_WIDTH;
            changed = true;
        }
        if (chatMode == null) {
            chatMode = ChatMode.FILTERED;
            changed = true;
        }
        if (profiles == null) {
            profiles = new ArrayList<>();
        }
        boolean hasDefault = profiles.stream()
                .anyMatch(p -> p != null && p.isDefaultProfile());
        if (!hasDefault) {
            profiles.add(ServerProfile.builtInDefault());
            changed = true;
        }
        return changed;
    }

    public enum ChatMode {
        FILTERED("filtered"),
        SINGLE_WINDOW("single-window");

        private final String commandName;

        ChatMode(String commandName) {
            this.commandName = commandName;
        }

        public String getCommandName() {
            return commandName;
        }
    }
}
