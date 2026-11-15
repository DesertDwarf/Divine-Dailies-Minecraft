# Divine Dailies for Minecraft (Paper)

XP Church's Divine Dailies WoW addon, ported to a Paper plugin: the daily and weekly checklists, verse of the day, HYDRATE / MOVE YOUR BODY reminders, and completion announcements. Java and Bedrock (Geyser/Floodgate) players can both use it. The approved spec is `.clairvoyance/Docs/porting-spec.md`.

## Build

Needs Java 25. The Gradle wrapper downloads everything else.

```
./gradlew build          # jar: build/libs/DivineDailies-1.1.1.jar, runs all tests
./gradlew runServer      # local Paper 26.3 test server in ./run
node --test tools/build-verses.test.mjs
```

Verse data (`src/main/resources/verses.json`) is generated from the addon's approved calendar:

```
node tools/build-verses.mjs --from-addon "<addon folder>/Verses.lua"
```

## Install on the server (Pelican)

1. Stop the server.
2. Upload `DivineDailies-1.1.1.jar` to `plugins/`.
3. Start the server. The console should show `Loaded 366 verses` and `Floodgate forms for Bedrock players`.
4. Permissions are already set up in LuckPerms (moderator → `divinedailies.mod`, council → `divinedailies.admin`).

Settings are in `plugins/DivineDailies/config.yml` (`/dailies reload` applies them). Player progress is saved in `plugins/DivineDailies/players/<uuid>.yml`. To replace the verses without a rebuild, put a `verses.json` in `plugins/DivineDailies/` and run `/dailies reload`.

## Commands

| Command | Who |
|---|---|
| `/dailies`, `show`, `hide`, `verse`, `settings`, `reminders`, `help` | everyone |
| `/dailies reset daily\|weekly`, `reset-time [daily <time> \| weekly <day> [time]]` | everyone |
| `/dailies admin view\|check\|uncheck\|reminders <player> ...` | mods, admins |
| `/dailies admin reset <player> daily\|weekly`, `admin reset-settings <player>`, `/dailies reload` | admins |

## Screens

Java players get windows (Minecraft dialogs) with every label visible; Bedrock players get native forms through Floodgate. Chest menus are the fallback: set `ui.java-screens: chest` if a player's Java client is too old for dialogs (needs 1.21.6+). Closing a Java window keeps your changes. On Bedrock, the settings and reminders forms save only when you press Submit.

## Manual test checklist

Automated tests (49) cover reset timing (DST included), parsing, storage, announcements, verse paging, screen input names, and the rule that only a close the player makes counts as Esc (chest and dialog pop-ups).

Tested on Java 26.3, 2026-11-15:
- [x] Checklist, settings and reminders windows; closing with Esc keeps changes
- [x] Verse book controls, including Mark SCRIPTURE completing the list
- [x] Daily and weekly announcements, once each
- [x] Real 10-minute reminders and the reminder window

Still to test (needs Bedrock, on the live server):
- [ ] Checklist, verse, settings and reminders forms, and the reminder pop-up
- [ ] Checklist opens on join for a Bedrock player (adjust `join.open-delay-ticks` if not)
- [ ] A vanished player doesn't announce (confirm the Vanish plugin sets `vanished` metadata)
- [ ] Staff tools on an offline player
