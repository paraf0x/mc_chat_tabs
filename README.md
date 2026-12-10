# Chat Tabs

A client-side Fabric mod that adds tabbed chat to Minecraft. Automatically sorts messages into **All**, **Local**, and per-player **DM** tabs based on server chat prefixes (`[G]`, `[L]`, `/tell`).

Built for servers that use `[G]`/`[L]` channel prefixes and `/tell` for direct messages. Tested on Lunar Client (1.21.11).

![Chat tabs with unread badges](docs/screenshots/tabs.png)

| All tab | System tab | DM tab |
|---|---|---|
| ![All](docs/screenshots/all.png) | ![System](docs/screenshots/system.png) | ![DM](docs/screenshots/dm.png) |

![Settings](docs/screenshots/settings.png)

## Features

- **All / Local tabs** — filter chat by `[G]` global and `[L]` local channels
- **Default channels** — a fresh install has Global (`[G]`, no sound, no unread badge) and Local (`[L]`). Add more channels, such as a Kingdom tab, in the settings
- **Auto DM tabs** — new tabs appear automatically when you send or receive a `/tell` message, with a close button to dismiss them
- **Unread indicators** — orange badge with count on inactive tabs
- **Sound notifications** — pling sound when messages arrive in inactive tabs; louder distinct pling for name mentions
- **Mention alert** — when someone writes your player name or one of your nicknames (settings: *Mention alert*, *My names*), you get a badge and a pling even in quiet channels. Lines without their own tab badge the All tab. Whole words only; your own lines never count
- **System tab** — optional tab with server messages (joins, shop notices, command replies); they stay in All as well
- **Auto channel switching** — selecting a tab sends the appropriate `/g` or `/l` command to the server
- **Send command** — a channel can have a send command (settings: *Send command*). A line typed in that tab, unless it starts with `/`, runs as the client command `<send command> <line>` and is never sent to the server as chat. If the command's first word is not a registered client command, nothing is sent and the tab shows "Chat Tabs: <root> is not available, line not sent". Example: a mod registers the client command `/team say <text>` and prints incoming lines as `[Team] Steve > on my way`. Set tag `[Team]`, send command `team say` and leave the join command empty. Typing `on my way` in the Team tab then runs `/team say on my way`, and the `[Team]` lines land in that tab. Switching to the tab sends no join command while the join command is empty.
- **Selectable chat mode** — switch between filtered tabs and single-window send-target tabs via command
- **Idle auto-switch to All** — optional timeout to fall back from Local/DM tabs to All after inactivity
- **DM failure mirroring** — delivery errors like offline/unreachable players are mirrored into the relevant DM tab instead of only being noticeable in All
- **Chat Heads compatibility** — strips `[PlayerName head]` placeholders before parsing

## Installation

Requires [Fabric Loader](https://fabricmc.net/) and [Fabric API](https://modrinth.com/mod/fabric-api).

1. Download the latest JAR from [Releases](https://github.com/paraf0x/mc_chat_tabs/releases)
2. Drop it into your `mods/` folder
3. Launch the game

## Commands

Client-side settings command:

- `/chattabs idle` — show current idle timeout
- `/chattabs idle <seconds>` — switch active Local/DM context back to All after that many seconds of inactivity
- `/chattabs idle never` — disable idle auto-switching
- `/chattabs mode` — show current chat mode
- `/chattabs mode filtered` — classic Chat Tabs behavior (tab-based message filtering)
- `/chattabs mode single` (or `single-window`) — keep vanilla single chat window, tabs only set send target and active highlight
- `/chattabs peek` — show global peek status and line count
- `/chattabs peek on|off` — enable/disable global peek overlay
- `/chattabs peek lines <count>` — set peek lines (1-10)
- `/chattabs peek position` — open the layout editor
- `/chattabs peek reset` — reset peek position and width (line count stays)
- `/chattabs layout` — open the layout editor for chat offset and peek box
- `/chattabs layout reset` — reset chat offset, peek box and peek line count

The setting is stored in `config/chattabs.json`.

### Layout editor

`/chattabs layout` shows the Global Peek box and the chat box as the game draws them.

- Drag a box to move it. Drag the right edge, the bottom edge or the corner of the yellow box to set its width and its number of lines (1-10).
- The peek box keeps its size whatever the messages. It shows the newest lines that fit, and the edge it is anchored to never moves. The box is anchored to the nearest screen corner when you let go, so it stays in place when the GUI scale or window size changes.
- The width follows the vanilla chat width until you resize it.
- The chat box shows both extents: the open chat (faint, taller) and the closed chat (solid). Both share the bottom edge, as in vanilla.
- Links in the moved chat stay clickable where the text is drawn.
- `R` resets everything and saves at once. `Esc` saves and closes.

Configs from 1.7.2 and earlier keep their peek position; it is converted on first use.

## Building

```
./gradlew build
```

The output JAR is in `build/libs/`.

## License

[MIT](LICENSE)
