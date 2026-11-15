---
relevance: Read before implementing or reviewing any part of the Divine Dailies Paper plugin; the feature-by-feature port spec from the WoW addon (commands, data model, resets, reminders, Bedrock-safe GUIs, verse data, versions).
tags: [spec, porting, paper, geyser, floodgate, divine-dailies]
status: APPROVED v4 + v5 UI amendment (Ric, 2026-11-15) — implemented; v5 awaits Emery's review
author: Orion
date: 2026-11-09
---
# Divine Dailies → Paper: Porting Spec (v4, approved by Ric 2026-11-09)

## Changes in v5 (Ric, 2026-11-15, after in-game testing)

Chest menus made players hover over each item to read it ("clunky"). Every screen now opens in the best form each platform can show, with all text visible. **Amends standing decision 3** (Java Dialog API "ruled out unless there's a fallback"): the chest menus remain as that fallback.

| Screen | Java | Bedrock (Floodgate) | Fallback |
|---|---|---|---|
| Checklist | Dialog: one checkbox per habit, title + description. **Tabs** (Ric): opens on DAILIES, a WEEKLIES › button switches (both lists together were too tall); switching keeps changes | SimpleForm: one button per habit (description on a 2nd line); a tap toggles at once; same tabs | chest (§6.1) |
| Settings | Dialog: toggles, reset times as text boxes ("4:00 am"), weekday dropdown | CustomForm, Submit to save | chest (§6.3) |
| Reminders | Dialog: per-reminder on / interval dropdown / two toggles; close-wording dropdown; sound; TEST REMINDER button | CustomForm (TEST REMINDER is a "show after saving" toggle) | chest (§6.4) |
| Reminder pop-up | Dialog: a row of CLOSE / SNOOZE 10 MIN / DONE FOR TODAY per reminder, plus CLOSE WINDOW | SimpleForm (unchanged) | chest (§6.5) |

Rules:
- **Closing keeps changes** (Ric). Java Dialogs apply on every button and on Esc (the dialog's exit action). Bedrock CustomForms send nothing on X, so settings/reminders on Bedrock save only on Submit; the label says so. That's a Bedrock limit.
- **Only what the player changed is applied**, compared with what the screen showed when opened, so a staff edit made meanwhile isn't undone. A checklist change for a list that reset while the window was open is dropped (with a chat line).
- **Reminder pop-up, Emery B1:** Esc / CLOSE WINDOW is the player's own close and applies the Esc choice. The client sends nothing when the dialog is pushed aside, so nothing changes; the reminder tick also treats "another screen open" or death as a non-player close. Every re-send gets a new generation number, and answers from older copies are ignored. Due reminders wait while any other Divine Dailies window is open (assumed open for at most 10 min without an answer).
- **Reset times typed in a box** use the same parser as `/dailies reset-time`. Unreadable text leaves the time unchanged and says why.
- Config `ui.java-screens: dialog | chest` (default dialog) puts Java players back on chests, e.g. for clients older than 1.21.6 (Paper can't report a client's version).
- Dialog input keys must be letters, digits and `_` (Minecraft rejects others and the window doesn't open). Covered by a test.
- Not changeable from a plugin: dialogs are drawn borderless by the client, and the client adds a ⚠ (server-sent screen) icon to the title.

Tested in game on Java 26.3 (Ric, 2026-11-15): all four screens, closing with Esc, verse-book SCRIPTURE completing the list, weekly and daily announcements, natural 10-minute reminders. Bedrock forms are still untested (live-server check).

## Changes in v4 (Ric's decisions, 2026-11-09)

| Q | Decision | Where |
|---|---|---|
| Q2 | **Pop-up only.** No chat-delivery option (Ric: people might miss a reminder in chat). | §6.5 |
| Q3 | Deferral rules as proposed, **and skip AFK players** (own idle detection, no AFK-plugin dependency). | §5 |
| Q4 | **Auto-open the checklist on join**, default on, with a **per-player toggle** in Settings (the addon's `openOnLogin`). | §4.5, §6.3 |
| Q5 | **Addon wording, broadcast to everyone**: "[XP Church] I finished all my Divine Dailies!", sent as a line spoken by the player so the first person reads right. | §4.4 |
| Q6 | **Platform-specific close wording:** "When hitting ESC…" on Java, "When pressing X…" on Bedrock. | §6.4, §6.5 |
| Q7 | **12-hour** (AM/PM) kept. | §4.2 |
| Q8 | **`/dailies` only**, with no `/divine` or `/xpc` aliases. | §3 |
| Q9 | **`/dailies reload`** plus **staff tools** (§3.1): mods can view and fix individual entries, admins can reset whole lists or settings and reload. | §3, §3.1 |
| Q1 | **Plugin timezone `America/Los_Angeles`**: the default reset is midnight Pacific, all year, whatever the host clock says (it's UTC: the console showed 04:56 at 8:56 PM Pacific). Only Divine Dailies uses this zone; the server and other plugins aren't affected. Times shown to players carry a "PT" label, because players and staff are in several timezones. Amends standing decision 2. | §3, §4.1, §4.2 |


## Changes in v3 (Emery's review, verdict: changes requested)

| Change | Where | Why |
|---|---|---|
| **Esc action only on a close the player makes** (`InventoryCloseEvent.Reason.PLAYER`; user-dismissed forms only). Other closes change nothing, and rows are updated in place, never closed and reopened. Test for each close reason. | §5 | **Blocking (B1).** Disconnect/death/teleport/OPEN_NEW closes would otherwise tick habits and broadcast with no click. The addon had the same bug with Alt+Z. |
| Weekly key uses `Math.floorMod`; test every reset day × weekday. | §4.1 | C1: Java `%` keeps the sign, Lua's doesn't. |
| `announced` marked only when actually sent (toggle on, mode ≠ off); manual reset doesn't clear it. | §4.4 | C2: addon parity, Core.lua:222-227, 253-258. |
| The reminder prompt is deferred while **any** other inventory is open, including Divine Dailies' own menus. | §5 | C3: replacing a menu is intrusive and fires OPEN_NEW. |
| Credit line uses single `\|`; converter un-escapes exact `\|\|` only. | §6.2, §8 | C4: `\|\|` is a WoW escape. |
| Verse view handles the open day moving backward. | §6.2 | N1. |
| `reset-time` prints the full schedule after every successful set. | §3 | N2. |
| Reminder sound marked as new (not parity), and can be turned off. | §6.5 | N3. |
| No actions before the async load completes; never write defaults over an unloaded file. | §7 | N4. |
| Preview isolation stated in both directions. | §5 | Emery's parity note. |
| 45-minute interval confirmed intended. | §5 | Emery: the README omission is a doc bug on the addon side. |
| Vanished players are neither broadcast nor marked announced. | §4.4 | Justice's plugin list shows a Vanish plugin; a broadcast would reveal the player. |
| `/xpc` clash: "probably free, verify with `/help`". | Open questions | Justice's follow-up (logs can't prove it). |

## Changes in v2

| Change | Why |
|---|---|
| Target is now **Paper 26.3 / Java 25** (was an assumed 1.21.x / Java 21). | Justice, from the server's 2026-10-22 logs. |
| **No CommandAPI or packetevents**; commands use Paper's native Brigadier API. | Both fail to enable on this server since the 26.3 upgrade (Justice). |
| **Single server confirmed**: per-UUID flat files are final, and data is global across the Multiverse worlds. Old Q9 closed. | Justice: one Paper server with no proxy; Multiverse worlds include `lobby`. |
| Bedrock identity: data keyed by UUID only; the broadcast uses the display name. | Floodgate gives Bedrock players prefixed names and Floodgate UUIDs. |
| **Timezone recommendation:** ship an explicit `timezone: America/Los_Angeles`. Q1 is now a decision for Ric, not a fact to find. | The host clock is ~90% UTC (Justice), and Ric is US Pacific. Using the server clock literally puts the "midnight" reset at 4–5 PM Pacific. This would amend standing decision 2. |
| Open questions split into **decisions for Ric** and **facts still pending**. Old Q11 (Paper version) closed. | Haalee's v2 instructions. |
| ~~Pending: Emery's parity review.~~ Received; see v3. | |

Behavior source: `C:\Users\ric\Projects\XP Church WoW Addon\DivineDailies\` (v1.0.0; Core.lua, Reminders.lua, Verse.lua, Settings.lua, UI.lua, Links.lua, Verses.lua, tools/build-verses.js). Standing decisions: [[project-brief]]. **No code until Ric approves this spec after Emery's review.**

Goal: behavioral parity with the addon where Minecraft allows it, with every screen usable by Bedrock players through Geyser. Where the platforms differ, this spec states what changes and why.

---

## 1. Targets and dependencies

| Item | Choice | Notes |
|---|---|---|
| Server | **Paper 26.3** (build 211, MC 26.3, per Justice from 2026-10-22 logs) | Gradle `paper-api` `26.3.build.+`. No NMS, no Folia. A single Paper server (no proxy), with several Multiverse worlds including `lobby`. Divine Dailies data is **global, not per-world**. |
| Java | **25** (server runs Temurin 25.0.3) | Gradle toolchain 25. |
| Known-broken on this server | CommandAPI, packetevents (fail to enable since the 26.3 upgrade) | **Do not depend on either.** Use Paper's native Brigadier API. |
| Geyser/Floodgate | Geyser-Spigot 2.12.0-b1269 (may have been updated since), Floodgate 2.2.5 b141 | Bedrock players get Floodgate-prefixed names and Floodgate UUIDs. Key data by UUID only; broadcasts use the player's display name. |
| Plugin format | Classic `plugin.yml` + Paper API | Commands registered with Paper's Brigadier lifecycle API (`LifecycleEvents.COMMANDS`) for tab completion. |
| Hard deps | none | |
| Soft dep | **Floodgate** (`softdepend: [floodgate]`) | Detects Bedrock players and shows Cumulus forms. Without it, everyone gets chest menus, which Geyser already translates. |
| Not used | Java Dialog API (1.21.6+) | Java-only. Per decision 3 it's ruled out unless there's a fallback, and the fallbacks below are good enough that there's no reason to add it. |
| Build/test | Gradle (Kotlin DSL), `run-paper` for local servers, JUnit 5; MockBukkit for command/GUI tests | Manual test matrix on a local Paper + Geyser + Floodgate server (§10). |
| GUI library | none (own `InventoryHolder` menus) | Five small menus don't justify a dependency like InventoryFramework/triumph-gui. Downside: about 150 lines of click-routing code that we maintain ourselves. |

## 2. Feature map

| Addon feature | Paper equivalent | Parity notes |
|---|---|---|
| Daily list (7 habits), weekly list (7 habits): ids, titles and descriptions exactly as in `Core.lua` | Same ids/titles/descriptions, defined in Java constants | Ids are storage keys; keep them identical (`prayer, scripture, hydrate, healthy, movement, hygiene, sleep`; `community, service, serve, faith, outside, planning, sabbath`). |
| Checklist window | **Checklist chest menu** (§6.1) | |
| Settings window, GENERAL tab | **Settings menu** (§6.3) | Drops lock/scale/position (no movable windows in MC). |
| Settings window, REMINDERS tab | **Reminders menu** (§6.4) | |
| Verse window (prev/next/today, Mark SCRIPTURE) | Java: **written book**; Bedrock: **Floodgate form**; fallback: chat + chest nav (§6.2) | |
| Reminder pop-up (rows, CLOSE/SNOOZE/DONE FOR TODAY, Esc action) | **Reminder menu** (chest) / Bedrock form (§5, §6.5) | Closing the menu without answering counts as Escape. |
| Guild post on completing a list | **Server broadcast** (configurable, §4.4) | Message rewritten to name the player. |
| Copy-link popup (xpchurch.com, bible.com) | Java: clickable `OPEN_URL` chat component; Bedrock: plain URL text in chat/form | Bedrock chat has no click events. |
| Open on login | Join behavior (§4.5) | Auto-opens the checklist, default on, with a per-player toggle (Ric, Q4). |
| Account-wide SavedVariables | Per-UUID storage (§3) | One record per player (UUID). The account-wide → per-character distinction disappears. |
| Escape closes most-recent window | Native MC: one open inventory at a time; Esc closes it | Nothing to port. |
| Login message "Loaded. Type /dailies…" | Optional one-line join hint (config, default on) | |

## 3. Commands

Root `/dailies` only, with **no aliases** (Ric, Q8). Matching is case-insensitive, as in the addon. Player-only, except `reload`.

| Command | Behavior (addon parity) |
|---|---|
| `/dailies` \| `show` \| `open` | Open checklist menu. |
| `/dailies hide` \| `close` | Close any open Divine Dailies menu. |
| `/dailies verse` | Open today's verse (book / form). |
| `/dailies settings` \| `options` | Open settings menu. |
| `/dailies reminders` | Open reminders menu. |
| `/dailies reset daily` | Clear daily checks, set dayKey = current; **also** clear each reminder's `doneDay` and restart timers. Chat: "Daily checklist cleared." |
| `/dailies reset weekly` | Clear weekly checks, set weekKey = current. Chat: "Weekly checklist cleared." |
| `/dailies reset-time` | Print "Dailies reset at {t}. Weeklies reset {Day} at {t}." plus the plugin zone, e.g. "(Pacific time)", instead of the addon's "Local time." |
| `/dailies reset-time daily <time>` | Parse time (§4.2); `setReset(daily)`; then print the full schedule line (addon prints it after every successful set). |
| `/dailies reset-time weekly <day> [time]` | Parse day (full or ≥3-letter prefix) and optional time; `setReset(weekly)`; then print the full schedule line. |
| `/dailies help` | List commands (addon wording). |
| `/dailies reload` (new, `divinedailies.admin`) | Reload config and the verse file. Approved by Ric (Q9). |
| `/dailies admin …` (new, staff) | Staff tools, see §3.1. |

Error strings are kept verbatim from Core.lua ("Couldn't read that time. Try …", "Unknown command. Type /dailies help for commands."). Chat prefix: green `Divine Dailies:` (Adventure component).

Tab completion: subcommands; `daily|weekly` after `reset`/`reset-time`; weekday names; sample times (`12:00am`, `4:00am`, `11:59pm`).

Permissions: `divinedailies.use` (default true), `divinedailies.mod` (default op), `divinedailies.admin` (default op, includes `.mod`). Server ops have both automatically. To give mods `.mod` without op, grant it through LuckPerms (e.g. `/lp group <mods> permission set divinedailies.mod true`).

### 3.1 Staff tools (new; Ric, Q9)

Ric wants admins and mods to be able to fix players' problems. All of these take a player name (online or offline; tab-completes online names; Floodgate-prefixed Bedrock names work) and resolve it to a UUID. For an offline player we load their file async and edit it under the same rules as §7 (no actions before load completes; never write defaults over a file that failed to load). An unknown player gives "No Divine Dailies data for <name>." Commands also work from the console.

| Command | Permission | Behavior |
|---|---|---|
| `/dailies admin view <player>` | mod | Print the player's daily and weekly checks with keys, reset times, reminder settings and `announced` markers. Read-only. |
| `/dailies admin check <player> <habit>` / `uncheck <player> <habit>` | mod | Set one habit (tab-completes the 14 ids). Fixes "I clicked and it didn't save." |
| `/dailies admin reminders <player> off` | mod | Turn off both of a player's reminders (for "it keeps popping up and I can't make it stop"). |
| `/dailies admin reset <player> daily\|weekly` | admin | Same as the player's own `/dailies reset`. |
| `/dailies admin reset-settings <player>` | admin | Restore the player's settings and reminders to defaults; keep their checks. |
| `/dailies reload` | admin | As above. |

**Group mapping on XP Church (LuckPerms; confirmed by Ric via Justice, 2026-11-09):**

| LuckPerms group | Inherits | Divine Dailies grant |
|---|---|---|
| default | (none) | none needed (`divinedailies.use` defaults to true) |
| moderator | default | `divinedailies.mod` |
| council | default | `divinedailies.admin` |
| technician | council | `divinedailies.admin`, inherited through council (its member is also opped) |
| kid, teen, architect, shopkeeper | default | nothing beyond `.use` |

```
/lp group moderator permission set divinedailies.mod true
/lp group council permission set divinedailies.admin true
```

Moderator and council are separate branches, so council doesn't inherit `.mod` through LuckPerms. **`divinedailies.admin` must declare `divinedailies.mod` as a plugin.yml child** (required, not optional), or council can't run the mod commands. Test: a council-only player (non-op) can run `/dailies admin view`.
**Resolved (Ric, 2026-11-09):** `permission info` on default, council and moderator shows no global `*` and no negated `divinedailies` node. The only wildcards are scoped (`mv.bypass.gamemode.*`, `multiverse.portal.access.*`) and don't touch ours. **Both grants are live** (council has `.admin`, moderator has `.mod`).

Rules:
- **Staff actions never broadcast** and never set `announced`. Announcements still come only from a player's own action (Emery: essential). If a staff check completes a list, the player gets no announcement for that period unless they toggle a box themselves.
- An online target's open Divine Dailies menu refreshes, and the player sees "A staff member updated your Divine Dailies." (configurable, can be turned off).
- Every staff action is logged to the console: who, target, what, old → new value.

## 4. Core logic

### 4.1 Periods and reset (plugin timezone)

All time math uses `java.time` in a single `ZoneId` from config `timezone`, **shipped as `America/Los_Angeles`** (Ric, Q1, amending decision 2). The host clock is confirmed UTC, and staff and players are spread across timezones, so the reset follows Pacific midnight, including the DST shifts (00:00 PT is 08:00 UTC in winter and 07:00 UTC in summer). Only the plugin uses this zone. An invalid `timezone` value logs a warning and falls back to `America/Los_Angeles`, not to the host clock.

Reset **times stay per-player** (the addon lets each player choose), but they're entered and shown in Pacific time. Defaults: daily 00:00; weekly Saturday 23:59.

Port these functions one-to-one into a pure `PeriodClock` class (no Bukkit types, unit-tested):

- `periodKey(daysBack)` → `LocalDate.now(zone).minusDays(daysBack)`, ISO `yyyy-MM-dd`. `LocalDate` arithmetic replaces the addon's normalize-to-noon trick, since date math in `java.time` doesn't depend on DST.
- `currentDayKey(s)` = `periodKey(minuteOfDay < s.dailyResetMinutes ? 1 : 0)`.
- `currentWeekKey(s)`: `daysBack = Math.floorMod(weekday − s.weeklyResetDay, 7)`. **Not `%`:** Lua's `%` is always non-negative, but Java's keeps the sign, so `(1 − 7) % 7 == −6` would give a wrong key on any weekday before the reset day. Unit-test every reset day × every weekday. If daysBack is 0 and `minuteOfDay < weeklyResetMinutes`, daysBack = 7. Weekday stored **Sunday=1 … Saturday=7** (addon convention, so data and docs match); map from `DayOfWeek` with `dow.getValue() % 7 + 1`.
- `isNewPeriod(saved, current, periodDays)`: true if saved is missing/unparseable, or `days = DAYS.between(saved, current)` is `> 0` or `< −periodDays`. This keeps both the DST fall-back guard (periods only move forward) and the "clock was wrong, start over" rule.
- `ensurePeriods(player)`: if new day → clear `daily`, set `dayKey`; if new week → clear `weekly`, set `weekKey`. Runs on join, before any command/menu action, and in the 1-second tick (§5) for online players. That tick also handles a window left open across the reset: open menus refresh when a key changes.
- `setReset(group, minutes, weekday?)`: update the setting, recompute the key, **re-date the open period instead of clearing it**, and carry `announced[group]` over if it equalled the old key (no second broadcast). Then refresh any open menu.

DST edge: a daily reset inside the spring-forward gap (e.g. 2:30 AM) still fires, because the comparison is on wall-clock minute-of-day after the gap. Covered by a unit test.

### 4.2 Parsing / formatting

- `parseTime`: accepts `h:mm am|pm`, `h am|pm`, `H:mm` (24h), with optional whitespace before the suffix. Hours 1–12 with suffix, 0–23 without; minutes ≤ 59. Port the patterns exactly.
- `parseWeekday`: ≥3 chars, prefix of a full day name.
- `formatTime(min)` → `"h:mm AM"`. 12-hour as in the addon (Ric confirmed, Q7). Player-facing times (reset times, reminder confirmations like "next reminder at 9:52 PM PT") add a " PT" suffix (config `timeLabel`), so players in other timezones aren't confused.
- Settings menu steps reset times in 15-minute increments with the addon's snapping (off-grid → neighboring quarter hour, wrapping midnight).

### 4.3 Habit toggling

`setHabit(player, group, id, checked)` is the single mutation path, used by menu clicks, the verse "Mark SCRIPTURE" control and reminder DONE FOR TODAY. Checking can trigger the announcement (§4.4); every open DD menu for that player refreshes.

### 4.4 Completion announcement (replaces guild post)

- Fires only when a **player action** completes the list (7/7), never as catch-up on join. Same as the addon.
- At most once per period per player: `announced.daily == dayKey` / `announced.weekly == weekKey`.
- Per-player toggles `announceDaily` / `announceWeekly` (default on).
- **When `announced` is marked** (addon parity, Core.lua:222-227): only when a broadcast is actually sent. If the player's toggle is off, or `announce.mode: off`, **don't mark**. Turning the toggle or mode on later and re-checking a box still announces once, as in the addon.
- `/dailies reset daily|weekly` does **not** clear `announced`. Re-completing a list in the same period after a manual reset doesn't announce twice.
- Server config `announce.mode`: `broadcast` (default) | `off` | `permission` (only players with `divinedailies.announce.receive` see it). The addon's "IsInGuild" check has no equivalent.
- **Vanished players:** the server runs a Vanish plugin (Justice's plugin list). A broadcast naming a vanished player would reveal them, so skip the broadcast **and don't mark announced** when the player has the conventional `vanished` metadata set to true. They then announce once they're visible and re-check a box, which is consistent with C2. *Verify that this Vanish plugin (0.1, possibly custom) sets that metadata.*
- **Text: the addon's wording, sent to everyone (Ric, Q5):** `"[XP Church] I finished all my Divine Dailies!"` / `"…Divine Weeklies!"`. To keep the first person correct, it goes out as a line spoken by the player: `<display name>: [XP Church] I finished all my Divine Dailies!` (format configurable, MiniMessage). It's sent through `Server.broadcast`, **not** by making the player chat, so chat filters, signed-chat reporting and Discord relays don't treat it as the player's own message. Default scope: all online players.
- The addon only marks announced if the send succeeded. A Paper broadcast can't fail, so "sent" means mode ≠ off and the player's toggle is on (`permission` mode counts as sent even if no one with the permission is online).

### 4.5 Join behavior

`openOnLogin` (per-player, **default true** as in the addon; Ric, Q4): on join, after a delay (config `joinOpenDelayTicks`, default 40 = 2 s, because Geyser clients need time before an inventory can open), open the checklist menu. Players turn it on or off with the "Open on join" toggle in Settings (§6.3). The open goes through `canShowNow`'s screen and danger checks (§5): if another screen is open or the player is falling or in lava, skip the auto-open for that join. Don't queue it. When `openOnLogin` is off, send the one-line join hint instead.

## 5. Reminder scheduler

Reminders: `hydrate` ("HYDRATE", "Time to hydrate!", default 30 min, keep reminding = true) and `movement` ("MOVE YOUR BODY", "Time to move your body!", default 60 min, keep reminding = false). Both off by default. Keys equal the daily habit ids.

Per-reminder settings (persisted): `enabled`, `minutes` ∈ {10, 15, 20, 30, 45, 60, 90, 120}, `repeating`, `checkOnDone` (default true), `doneDay`. Per-player `reminderEscape` ∈ {CLOSE (default), SNOOZE, DONE_FOR_TODAY}. The addon stores these as `"done" | "snooze" | "today"`, and `"done"` means CLOSE. Java uses clear enum names.

Runtime only (not persisted): `nextDue` (epoch ms), `shownRows`, `previewing`, `lastCombatAt`.

> 45 min is intended (Emery confirmed; the README omission is a doc bug on the addon side, which Emery is raising with Ric).

**Timing semantics (parity):** timers count time online. Every **join** restarts all timers (`nextDue = now + interval`). A plugin reload preserves in-memory timers if possible; otherwise it restarts them, which is acceptable. Toggling enabled or changing the interval restarts that timer.

**Tick:** one global sync task every 20 ticks iterates online players (2 reminders × N players; trivial cost). For each enabled reminder with `nextDue ≤ now` that isn't already shown:
- If **quiet today** (`doneDay == dayKey`, or `!repeating && daily[key]`) → restart the timer (check again after a full interval) and skip.
- Otherwise it's due. If `canShowNow(player)`, add it to the reminder UI. If not, leave it due; it shows on the first tick where the player can see it.

**`canShowNow` (MC version of "not in combat/boss/cinematic"):** all of the following must hold:
- No damage taken **or dealt** in the last `reminders.combatCooldownSeconds` (config, default 10). Tracked from `EntityDamageEvent` (victim is a player) and `EntityDamageByEntityEvent` (damager or projectile shooter is a player), at MONITOR priority, ignoring cancelled events.
- Player isn't dead, isn't falling (`fallDistance > 0` and not on ground), isn't gliding and isn't in lava. Popping an inventory open in those states can get someone killed.
- Player has **no inventory open other than the reminder prompt itself**. That includes Divine Dailies' own checklist, settings and reminders menus, plus any chest or crafting screen, and no Floodgate form may be pending. If the prompt is already open, new due reminders join it as rows (Reminders.lua `isShown`). Replacing a menu would also fire an OPEN_NEW close, which must not count as Esc (B1 below). *Optional later enhancement:* show a due reminder as a row inside the open checklist menu.
- **Player isn't AFK** (Ric, Q3). Our own idle detection: the player counts as AFK if they haven't moved, turned their head, chatted, run a command or clicked in `reminders.afkSeconds` (config, default 300). Any of those actions clears it. Due reminders wait and show on the first tick after the player is active again. This avoids depending on an AFK plugin we don't know is installed. Note that timers keep counting while the player is AFK (the addon counts time online), so an AFK player comes back to at most one prompt, not a pile of them.

**Answers** (per row; chat confirmation lines verbatim from the addon, times formatted in the plugin timezone with the PT label):
- **CLOSE** → restart full interval. "HYDRATE: next reminder at 9:52 PM."
- **SNOOZE 10 MIN** → `nextDue = now + 10 min`. "HYDRATE: snoozed until 9:47 PM."
- **DONE FOR TODAY** → restart; `doneDay = dayKey`; if `checkOnDone` and not already checked → `setHabit` (can announce). "HYDRATE: done for today, and checked off." / "…done for today. Reminders resume after your daily reset."
- **Closed by the player without answering** (Esc / X / form dismissed by the player) = the player's `reminderEscape` action applied to every remaining row, with the addon's "closed, " message prefix.
- **Only a close the player makes may run the Esc action** (Emery B1, blocking). The addon had this bug: Alt+Z/cutscene hides answered the pop-up, so DONE FOR TODAY + check-off ticked habits and posted to guild with no click. In Paper:
  - Apply the Esc action only when `InventoryCloseEvent.getReason() == Reason.PLAYER`. For every other reason (DISCONNECT, DEATH, TELEPORT, OPEN_NEW, PLUGIN, UNLOADED, CANT_USE, UNKNOWN), **change nothing**: rows stay due and are re-shown on the next eligible tick. *Verify the enum against the Paper 26.3 API at implementation time.* Without this, a player who quits with Esc = DONE FOR TODAY would tick HYDRATE and broadcast as they log off.
  - Floodgate forms: only a dismissal by the player counts (Cumulus closed-result handler). A form ending because of disconnect, or because another form was sent, changes nothing. *Verify Cumulus's response types (valid / closed / invalid) and whether disconnect fires a closed result.*
  - Adding a row while the prompt is open **updates the same `Inventory`'s contents in place**. Never close and reopen it, or that close would itself trigger the Esc action. On Bedrock forms (which can't update live), new rows are queued and shown after the current response.
  - Unit/MockBukkit test for each close reason.
- **TEST REMINDER** (reminders menu) shows both rows in preview mode. Answers change nothing, and closing prints "Test reminder closed. No timers were changed." It never merges with real reminders, in either direction: TEST does nothing if a real prompt is open, and the tick shows no real reminders while a preview is open (they wait until it closes; Reminders.lua:243).

## 6. GUI plan (Java + Bedrock)

Principle: **chest menus are the universal baseline**, because Geyser translates them for Bedrock. Floodgate forms are an *enhancement* for Bedrock where text-heavy content reads badly in a chest (verse, reminder prompt). Every screen works with Floodgate absent.

Bedrock-safe menu rules:
- Single left-click (Bedrock tap) is the only action. No shift-click, right-click, drag or number-key semantics.
- Max 6 rows (54 slots). All meaning is in the item **name**. Lore is supplementary, because it's less visible on Bedrock touch.
- Cancel all clicks/drags in DD inventories (`InventoryClickEvent`, `InventoryDragEvent`). Identify menus by a custom `InventoryHolder`, not by title.
- Status is shown through item type: checked = lime concrete/`LIME_DYE`, unchecked = gray. Names also carry "✔"/"○", so meaning doesn't rely on color alone. **Verify the glyphs render on Bedrock**, or fall back to `[X]`/`[ ]`.

### 6.1 Checklist menu (6 rows)
- Row 1: title item "DIVINE DAILIES — CHANGE YOUR HABITS, CHANGE YOUR LIFE." and counters "Dailies 3/7 · Weeklies 1/7".
- Row 2 (slots 10–16): 7 daily habits; row 4 (slots 28–34): 7 weekly habits. Name = title, lore = description. Click toggles via `setHabit`.
- Row 6: VERSE OF THE DAY · SETTINGS · REMINDERS · xpchurch.com (sends link, §2) · CLOSE.
- Refreshes in place on any change and at period rollover.

### 6.2 Verse of the day
- **Java:** `Player.openBook()` with a generated book: page 1 = date header ("TODAY | Monday, November 9"), reference, KJV text (paged as needed), credit line "Verse of the Day: YouVersion | Text: King James Version |" (single bars, which is what WoW players saw; the `||` in Verses.lua is a WoW escape) with **www.bible.com** as an `OPEN_URL` link. The last page holds clickable `RUN_COMMAND` controls: `< PREVIOUS`, `TODAY`, `NEXT >`, and on today's verse only `[✔/○] Mark SCRIPTURE done for today`. These run hidden subcommands (`/dailies verse prev|next|today|scripture`) that reopen the book.
- **Bedrock (Floodgate):** `SimpleForm`, title = date, content = reference + text + credit line + plain `www.bible.com`; buttons: Mark SCRIPTURE (today only), PREVIOUS, NEXT, TODAY, CLOSE. Re-show after each nav. (Whether Geyser renders `openBook` well is unverified, so we don't rely on it for Bedrock.)
- **No Floodgate:** a Bedrock player is indistinguishable, so they get the book. If manual testing shows Geyser doesn't render `openBook`, the fallback is verse text in chat plus a small 1-row chest nav menu. **Decision depends on the Geyser test (§10).**
- Navigation rules (parity): back to Jan 1 of the open day's year, never past today. `daysBack` is per-viewer runtime state. If the open day changes while viewing, a "today" viewer moves to the new day and a past-day viewer keeps the same date. That covers both directions: a reset passing moves `daysBack` +1, and changing the reset time to later in the day moves the open day **backward**, so `daysBack` goes −1, never below 0 (Verse.lua OnUpdate).

### 6.3 Settings menu
Toggles shown as `[ON]/[OFF]` items: Open on join, Announce dailies, Announce weeklies. Daily reset: `−15m` · value · `+15m`. Weekly reset: `< day` · value · `day >` · `−15m` · value · `+15m`. Buttons: REMINDERS, BACK, DONE. Footer lore: "Exact minutes: /dailies reset-time". Each click calls `setReset`.

### 6.4 Reminders menu
Per reminder (two blocks): On/Off; `<` interval `>` (labels "30 minutes", "1 hour 30 minutes"); Keep reminding after it's checked off; DONE FOR TODAY also checks it off. All settings below On are shown greyed (gray item + "(off)") while disabled. Then: "When hitting ESC the popup will:" cycle (CLOSE → SNOOZE 10 MIN → DONE FOR TODAY). TEST REMINDER. BACK. Note item: "Reminders wait until you haven't taken or dealt damage for a few seconds."

**Wording depends on the platform (Ric, Q6):** Java players see "When hitting ESC the popup will:"; Bedrock players (detected by Floodgate) see "When pressing X the popup will:". Without Floodgate everyone sees the Java wording.

### 6.5 Reminder prompt
- **Java / no Floodgate:** 3-row chest titled "DIVINE DAILIES REMINDER". Each shown reminder gets a row: message item, CLOSE, SNOOZE 10 MIN, DONE FOR TODAY. A sound (`BLOCK_NOTE_BLOCK_CHIME`, configurable, can be turned off) plays on open. **New, not parity:** the addon's pop-up is silent. Closing the inventory applies the Esc action to the remaining rows.
- **Bedrock (Floodgate):** `SimpleForm`, content = all due messages; buttons `HYDRATE: CLOSE`, `HYDRATE: SNOOZE 10 MIN`, `HYDRATE: DONE FOR TODAY`, and the same for MOVE. After an answer, re-show with the remaining rows. Dismissal = Esc action.
- **Delivery is pop-up only (Ric, Q2)**, because people might miss a reminder in chat. There's no chat-delivery option in v1.

## 7. Data model and storage

One file per player: `plugins/DivineDailies/players/<uuid>.yml`. Loaded asynchronously on `AsyncPlayerPreLoginEvent`, cached in a `ConcurrentHashMap<UUID, PlayerData>`, saved asynchronously (debounced to about 2 s after a change), plus on quit and on plugin disable (sync). Unknown/invalid values are repaired to defaults on load (port of `ensureDatabase`'s validation).

**Load ordering (Emery N4):** `ensurePeriods`, join timer restarts, menus, commands and reminder ticks for a player run only after that player's load has completed. If they act before the data arrives (slow disk, or a load that's still pending at `PlayerJoinEvent`), defer: commands reply "Still loading your dailies, try again in a moment" and the tick skips them. **Never create a default record that could later overwrite the real file.** A record is written to disk only after a successful load (or a confirmed missing file, which means a new player).

Trade-off: flat files are boring, need no dependencies and are easy for admins to inspect. They don't share data across servers, which doesn't matter here: Justice confirmed **one Paper server, no proxy**. The `PlayerStore` interface stays in place so a switch to SQLite/MySQL later is cheap.

```yaml
schema: 1
settings:
  openOnLogin: true
  announceDaily: true
  announceWeekly: true
  reminderEscape: CLOSE        # CLOSE | SNOOZE | DONE_FOR_TODAY
  dailyResetMinutes: 0         # 0..1439, plugin timezone (Pacific)
  weeklyResetDay: 7            # 1=Sunday .. 7=Saturday
  weeklyResetMinutes: 1439
dayKey: "2026-11-09"
weekKey: "2026-11-07"
daily:   { prayer: true, scripture: true }   # only checked ids stored
weekly:  { service: true }
announced: { daily: "2026-11-09", weekly: null }
reminders:
  hydrate:  { enabled: false, minutes: 30, repeating: true,  checkOnDone: true, doneDay: null }
  movement: { enabled: false, minutes: 60, repeating: false, checkOnDone: true, doneDay: null }
```

Dropped from the addon DB: `locked`, `scale`, `position` (WoW window state); `nextDue` (runtime only, since a join restarts timers anyway). No migration from WoW data: there's no link between WoW accounts and MC UUIDs.

Server `config.yml`: `timezone`, command aliases, `announce.mode` + messages, `openMenuOnJoin`, `joinHint`, `reminders.combatCooldownSeconds`, `reminders.sound`, links (`https://xpchurch.com`, `https://www.bible.com`).

## 8. Verse data

- **Runtime never calls YouVersion.** Verse data ships as `verses.json` inside the jar: `{"source": "...", "link": "https://www.bible.com", "days": {"1": ["Isaiah 43:18-19", "Remember ye not…"], …, "366": […]}}`, keyed by day of year exactly as in `Verses.lua` (day 366 only reached in leap years).
- An admin can drop an override `plugins/DivineDailies/verses.json` (loaded in preference to the bundled copy, re-read on `/dailies reload`). This handles the yearly refresh without a rebuild.
- **Generation:** a build-time script in this repo, `tools/build-verses` (Node, same approach as the addon's `build-verses.js`), with two modes:
  1. `--from-addon <path to Verses.lua>`: converts the addon's already-generated, YouVersion-approved data. Needs no key. **Recommended default**, and it keeps both products on the same calendar. The converter must un-escape WoW's `||` → `|` in the source line and in every text, replacing **only exact `||` sequences** and touching nothing else. (No current KJV text contains one; a converter test pins this.)
  2. `--youversion`: calls `GET https://api.youversion.com/v1/verse-of-the-days` with `X-YVP-App-Key` from **`YVP_APP_KEY` env only**, and KJV text from bible-api.com (rate-limited, cached in a git-ignored `tools/.cache/`).
- **Secret hygiene:** the key is read from env, never written to files, logs or the jar. `.gitignore` covers `.env`, `tools/.cache/`. The server never needs the key.
- Day selection follows the player's **open day** (`dayKey`, which respects their reset time), so with a 4:00 AM reset, 2:00 AM still shows yesterday's verse. `dayOfYear` comes from `LocalDate.parse(dayKey).getDayOfYear()`.
- Missing day → "No verse has been added for this day yet." (verbatim).
- Licensing: KJV is public domain; the calendar is used with YouVersion's permission (decision 1); the www.bible.com credit is required in every verse view.

## 9. Code layout (proposed)

```
dev.xpchurch.divinedailies
  DivineDailiesPlugin        bootstrap, config, wiring
  model/   Habit, Habits, ReminderDef, PlayerData, EscapeAction
  time/    PeriodClock, TimeParse          (pure, unit-tested)
  store/   PlayerStore (iface), YamlPlayerStore
  service/ ChecklistService (setHabit, ensurePeriods, setReset, announce)
           ReminderService (tick, canShowNow, answers), CombatTracker (listener)
           VerseService (load json, verseFor(dayKey, back))
  ui/      Menu base + MenuListener, ChecklistMenu, SettingsMenu, RemindersMenu,
           ReminderPromptMenu, VerseBook, bedrock/ (Floodgate forms, loaded only if present)
  command/ DailiesCommand (Brigadier)
```
Floodgate classes are isolated behind an interface and loaded only when `floodgate` is enabled, so there's no `NoClassDefFoundError` without it.

## 10. Test plan

- **Unit:** `PeriodClock` (port the isNewPeriod cases; DST spring-forward and fall-back days; weekly wraparound; setReset re-dating and announced carry-over); `TimeParse` (all accepted/rejected forms); quiet-today logic; Esc-action mapping.
- **MockBukkit:** commands and tab completion; menu click → state; announce once per period; reminder answers and chat lines.
- **Manual matrix** (local Paper + Geyser + Floodgate; Java client + Bedrock client): each menu; verse book on Java; **verse `openBook` on Bedrock without Floodgate forms** (decides the §6.2 fallback); reminder deferral while taking/dealing damage, falling and with a chest open; reminder arriving while the prompt is open; ✔/○ glyph rendering on Bedrock; join timing for the Bedrock inventory open.

## 11. Out of scope for v1

Leaderboards/streaks/rewards, Discord relay, per-player timezones, cross-server sync (single server confirmed), localization (addon is enUS only), PlaceholderAPI.

---

## Open questions

Resolved by Justice's server facts: network topology (single server, flat files) and Paper/Java version (26.3 / 25). Partly answered: `/xpc` probably doesn't clash (Justice found no plugin likely to claim it), but logs can't prove it. Not answerable from the facts on hand: whether Geyser has been updated past b1269.

### Decisions for Ric

All answered (Q1–Q9, see the v4 change log). The spec is ready for Ric's approval.

### Facts still pending (no decision needed)

- `/xpc`, `/divine`, `/dailies` clash: **probably free**. Justice checked all the 2026-10-22 logs: there are no mentions, and none of the 30-odd installed plugins is one expected to claim these names (Vanish 0.1 and DayCounter are unknowns). Logs don't list registered commands, though. To confirm, Ric runs `/help xpc`, `/help divine`, `/help dailies` in the console ("No help for" = free) and checks `commands.yml` in the server root for admin-defined aliases.
- Geyser build: has it been updated past b1269 (the Bedrock 26.60 update due ~2026-10-27)? Ric or Justice. This only affects the Bedrock test matrix, not the design.
- ~~Host timezone~~: confirmed UTC (Ric's console, 2026-11-09). No longer matters, since the plugin has its own zone.
- ~~Permissions~~: done. LuckPerms mapping confirmed, the scan was clean and the grants are live (§3.1).

## Review status

Emery reviewed v1 against addon main `2592ad6` (v1.0.0): **changes requested**. All items are addressed in v3 (see the change log). Emery confirmed parity, with no change needed, for setReset re-dating, isNewPeriod (including DST fall-back and the clock-fix rule), quiet-today, Esc semantics, preview, "login restarts timers", reset daily, the parse/format/snapping rules, and verse day selection. Emery did not review Bedrock/Geyser rendering, Paper API details or MockBukkit feasibility; those are covered by the manual test matrix (§10).

Emery's view of what's essential vs. negotiable on Minecraft (Ric decides):
- **Essential:** same habits and ids; forward-only periods with the clock-fix rule; setReset re-dating and announce carry-over; at most one announcement per period, only from a player action; reminders off by default with quiet-today, the three answers and Esc applied only on a real player close; deferral while fighting; KJV with the YouVersion + www.bible.com credit.
- **Negotiable:** per-player reset times on the server clock; open-on-join; broadcast wording and scope; deferral heuristics and AFK; the sound; `/dailies reload`; 12h vs 24h; chest vs. chat reminder delivery.
