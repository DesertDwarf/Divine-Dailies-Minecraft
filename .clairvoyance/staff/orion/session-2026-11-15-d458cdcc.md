---
type: personal
created: 2026-11-15T18:03:01.858Z
staffId: "staff-1794276069820-ugekhqb"
relevance: "Re-read when continuing work on the Divine Dailies Minecraft (Paper) plugin, its in-game testing, the checklist UI redesign, or deploying it to the XP Church server."
tags:
  - "minecraft"
  - "paper-plugin"
  - "divine-dailies"
  - "ui"
  - "testing"
---

# Divine Dailies Minecraft plugin: git setup, local testing, and proposed Dialog/Form checklist UI

> Author: Orion

**What was worked on**

The Divine Dailies Paper plugin is built. It ships 366 verses, uses Floodgate forms for Bedrock players, and has chest menus. The user asked for a repo named "Divine Dailies Minecraft" (they confirmed this was the repo name, not the commit author). It was created as the **private** GitHub repo `DesertDwarf/Divine-Dailies-Minecraft`. The hyphens are needed because GitHub names can't contain spaces. The first commit is `85243ed` on `main`, with 61 files. A `.gitattributes` keeps Unix line endings for `gradlew`. Build output, the local test server and the Clairvoyance app-state files are excluded. A secret scan before pushing found nothing.

**Testing**

The user chose Option 1: a private local test server on their PC, which they join from Java 26.3 at `localhost`. Bedrock testing will be a short check on the live server afterwards, where Geyser is already set up. So far the log shows no errors, including when the user was killed by a slime. Marking SCRIPTURE from the verse book worked and saved. Day and week resets were correct. The user is now op, and the server is set to Peaceful (`/difficulty easy` is needed for the test that reminders wait during combat). The remaining checklist is in `README.md`: how ✔/○ render on Bedrock (there's a config fallback to `[X]`/`[ ]`), confirm prompts on Java book clicks, open-on-join for Bedrock, reminders waiting while fighting, falling or AFK, and whether the Vanish plugin marks vanished players in the standard way.

**Key decision pending**

The user finds the chest checklist clunky because every item has to be hovered to read it. The proposal: Java Dialog screens (supported on Paper 26.3 build 211) and Floodgate toggle forms for Bedrock, showing all habits with their descriptions at once. The chest menu stays as the fallback, which satisfies standing decision 3. Changes would apply on **SAVE** instead of instantly. The first pass would cover the checklist only; settings and reminders stay as chests.

**Open next steps**
- Get the user's OK on the spec change (Dialog/Form checklist).
- Get their answer on what happens when the window is closed without SAVE. The suggestion is to keep the changes.
- Have Emery review save-on-close against the rule that only a player's own action announces.
- Finish the local Java tests, then install on the live server through Pelican and check Bedrock there.
- Stop the local test server when testing is done.

**Update (later 2026-11-15):** Resolved. Ric approved the Dialog/Form UI for all four screens (checklist, settings, reminders, reminder pop-up); closing keeps changes. Implemented, tested in game on Java, 49 tests. See spec "Changes in v5" and [[2026-11-09-porting-spec]] for current status.
