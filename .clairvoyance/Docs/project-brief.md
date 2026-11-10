---
relevance: Read before any planning, spec, or code for the Divine Dailies Minecraft (Paper) port; holds Ric's standing decisions.
tags: [project-brief, decisions, paper, port]
---
# Divine Dailies Minecraft — Project Brief

Port of the **Divine Dailies** World of Warcraft addon (Lua) to a **Paper** server plugin (Java).

- **Source of truth for behavior:** `C:\Users\ric\Projects\XP Church WoW Addon\DivineDailies\` (start with its `README.md`). About 2,000 lines of Lua; `Verses.lua` is generated data.
- **Target server:** XP Church MC (Paper, with **Geyser**, so Bedrock players join too).

## Standing decisions (Ric, 2026-11-09)

1. **YouVersion verse calendar:** YouVersion has OK'd using it in the Minecraft plugin as well. Verse text stays KJV (public domain). The app key stays in the `YVP_APP_KEY` env var and must never be committed.
2. **Reset times use one plugin-wide timezone, `America/Los_Angeles`** (midnight Pacific), not the host clock (UTC) and not per-player local time. *Amended by Ric 2026-11-09; was "the server's own clock".*
3. **Bedrock compatibility is required.** Every UI must work through Geyser. Prefer chest-menu GUIs or Geyser-supported forms; do not depend on Java-only Dialog screens without a fallback.
4. **Emery (WoW addon lead) is a reviewer** for this port. The Lua and Java codebases stay separate; this project does not modify the addon.

## WoW → Paper mapping (starting point)

| Addon | Plugin |
|---|---|
| `/dailies` commands | Paper commands + tab completion |
| Checklist / settings windows | Chest-menu GUIs (Bedrock-safe) |
| Verse window | Written book or paged GUI |
| Account-wide SavedVariables | Per-player storage keyed by UUID |
| Guild post | Server broadcast (or configurable channel) |
| Reminders deferred in combat | Per-player scheduled tasks, deferred while recently damaged |
| Copy-link popup | Clickable chat links (check Bedrock behavior) |

## Status

- Lead: **Orion** (Engineer), hired 2026-11-09.
- First assignment (2026-11-09): read-only porting spec, reviewed by Emery. No code until Ric approves the reviewed spec.
