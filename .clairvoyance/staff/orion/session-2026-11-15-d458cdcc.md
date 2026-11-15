---
type: personal
created: 2026-11-15T18:03:01.858Z
staffId: "staff-1794276069820-ugekhqb"
relevance: "Re-read when working on the Divine Dailies Minecraft plugin: the live-server rollout, the Bedrock check, the checklist layout (dailies/weeklies split), or anything involving Emery's close rule."
tags:
  - "minecraft-plugin"
  - "divine-dailies"
  - "ui"
  - "deployment"
  - "bedrock"
---

# Divine Dailies plugin v1.1.0: Java windows finished, checklist too tall, tabs proposed

> Author: Orion

**Project:** Divine Dailies Minecraft plugin (`C:\Users\ric\Projects\Divine Dailies Minecraft`). In this session the Java UI moved from chests to native windows.

**Fixes and changes:**
- **Reminders window bug:** item names like `hydrate.enabled` broke the window, because server-sent windows only allow letters, numbers and underscores. Renamed them to underscores and added a test that checks every item name.
- **Reminder pop-up converted to a window** so the UI is consistent. Emery's rule still holds: only a close the player makes (Esc or the CLOSE WINDOW button) applies the Esc choice. Death, disconnect, or another screen opening changes nothing. The plugin tracks which window it last opened. The tests use a fake window, and the key safety checks were broken on purpose to prove the tests catch them. 49 tests pass.
- Chest versions remain as a fallback (`ui.java-screens: chest`).
- The user confirmed that 10-minute reminders work when they fire naturally on Java.

**Released:** version bumped to **1.1.0**. Commits `48b4db2` (windows, plus the spec's "Changes in v5" section and the README checklist) and `18d0fa3` (version bump) are pushed to GitHub. Emery got an FYI note in their inbox. No approval is needed. The user is uploading `build\libs\DivineDailies-1.1.0.jar` to the `plugins` folder in Pelican before the 12:00 PM scheduled reboot. After the reboot, check the console for v1.1.0, 366 verses, and the Floodgate line, then run the Bedrock form test. Heads-up: open-on-join is on, so every player will see the checklist.

**Current state:** the local test server was restarted for announcement screenshots (daytime and clear weather frozen, Peaceful, user is op). Shut it down when the user says they're done.

**Open design question:** the user noticed the checklist window is too tall. Windows can't put checkboxes in two columns. The user proposed a start menu (Dailies / Weeklies). Orion recommended **tabs**: open straight to Dailies with a WEEKLIES › button, a header showing both counts, switching tabs saves, and the same change on Bedrock. Waiting for the user to choose between tabs and the start menu.
