# Divine Dailies for Minecraft (Paper)

XP Church's Divine Dailies WoW addon, ported to a Paper plugin: the daily and weekly checklists, verse of the day, HYDRATE / MOVE YOUR BODY reminders, and completion announcements. Java and Bedrock (Geyser/Floodgate) players can both use it. The approved spec is `.clairvoyance/Docs/porting-spec.md`.

## Build

Needs Java 25. The Gradle wrapper downloads everything else.

```
./gradlew build          # jar: build/libs/DivineDailies-1.0.0.jar, runs all tests
./gradlew runServer      # local Paper 26.3 test server in ./run
node --test tools/build-verses.test.mjs
```

Verse data (`src/main/resources/verses.json`) is generated from the addon's approved calendar:

```
node tools/build-verses.mjs --from-addon "<addon folder>/Verses.lua"
```

## Install on the server (Pelican)

1. Stop the server.
2. Upload `DivineDailies-1.0.0.jar` to `plugins/`.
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

## Manual test checklist (needs real Java and Bedrock clients)

Automated tests cover reset timing (DST included), parsing, storage, announcements, verse paging, and the rule that only a close the player makes counts as Esc. These need a person in game:

- [ ] Each menu, on Java and on Bedrock: tapping works, items can't be taken out.
- [ ] ✔/○ marks show up on Bedrock. If they show as boxes, set `ui.checked-mark: "[X]"` and `ui.unchecked-mark: "[ ]"`.
- [ ] Verse book on Java: the PREVIOUS / TODAY / NEXT / Mark SCRIPTURE lines are clickable (newer clients may ask to confirm a command from a book).
- [ ] Verse and reminder forms on Bedrock (Floodgate).
- [ ] Checklist auto-opens on join for a Bedrock player (adjust `join.open-delay-ticks` if it doesn't).
- [ ] A reminder waits while you're taking or dealing damage, falling, in lava, AFK, or have a chest open, then shows.
- [ ] A reminder that comes due while the pop-up is open joins it as a new row.
- [ ] Completing all 7 dailies announces once. A vanished player doesn't announce. (Confirm the Vanish plugin sets `vanished` metadata.)
- [ ] Staff tools on an offline player.
