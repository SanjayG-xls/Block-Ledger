# Codex task — repair Block Ledger and redesign its inventory screens

Work directly in my **existing Minecraft Java Edition 26.3 Fabric client mod**. Find the current Gradle root and inspect the code, language files, mixins, tests, saved settings format and Git status. Keep the working mod ID, target version, JDK 25 toolchain, user changes, keybind, profiles, statistics history, favorites, missions, titles, HUD and settings. Patch the implementation in place. Do not generate another project, reset saves or replace working functionality with a mockup. This brief supersedes previous parchment, hidden-zero and spawn-egg design instructions.

Open the companion files relative to this brief if present. Inspect all five images under `before/`. Use `references/Blocks.png` and `references/Mobs.png` for the new layout. Use `references/Mob-heads.webp` for portrait angles and silhouettes. These are **visual references only**. Build working native controls in Java. Never draw a screenshot behind invisible buttons, cut icons out of these pictures or ship the references, test numbers or development files in the mod. The requirements here also stand alone.

## 1. Trace the empty pages before changing the UI

The current screenshots show General with movement values, while Blocks, Items and Mobs show “No matching entries”, “Zeros off” and a synced timestamp. This could be a valid fresh world, an overrestrictive filter, a catalog built from sparse stats, a bad stat key, or a sync issue. Reproduce it. Compare an untouched Survival save and a save with known positive values against vanilla Statistics for the same player and world. Preserve legitimate zeros.

1. Follow the real 26.3 vanilla request, response, client-side merge, snapshot, catalog, filter and rendering flow. Inspect resolved game sources before using method names. Log development-only counts per family at each stage, plus the active scope, query and filters. Inspect an actual block ID end to end. Avoid logging personal details or spamming per frame.
2. Build catalogs from current registries independently of the player's counters. Join statistics onto catalog entries by **stat family plus namespaced target ID**. Use the block as the mined target, the item for item families and the entity type for combat. Never use item IDs, localized names, item models, positive values or an existing sparse stat object as a condition for block inclusion. Keep the catalog reusable across scopes.
3. Read the complete merged vanilla counter state after a successful response. Changed-only responses contain absolute values for the included keys. Preserve previous values for omitted keys and avoid double-counting. On a valid initial baseline, absent tracked counters default to zero. Before that, display the catalog with a dash and “Syncing…” or “Stats unavailable” plus Retry. If data is stale, retain last confirmed values with a timestamp. Never classify unknowns as unmined or show a successful sync just because a request was sent.
4. World or Server shows lifetime numbers supplied for this player. Session starts at the first confirmed baseline on joining. Applying the same update twice must be harmless. Rebase decreased counters without negative increments. Keep the session over respawns and dimension changes. Ignore late replies from a previous connection. Refresh after a valid response without reopening the screen. Keep cooldowns and one pending request.
5. Remove the fake paper item and the tooltip that repeats its error message. A real no-match state belongs in a full-width centered panel, with a short reason and **Clear filters**. If a player has mined nothing and selects Mined, show “No blocks mined yet” and **Show all blocks**. If filters leave an empty last page, reset or clamp scroll before drawing.

## 2. Make Blocks a complete collection

Default to **All**. Show every registered Minecraft block, one card per unique block ID. Include both normal and deepslate ores, colored variants, logs, plants and blocks without a corresponding inventory item. Different block states such as stair facing or waterlogging must not duplicate a block. Make technical, air-like, unobtainable and modded entries discoverable using a clearly named filter. Allow hiding them without removing their data. Label known non-trackable entries separately and exclude them from completion calculations. Avoid suggesting every registered ID is mineable in Survival.

Each card contains a real in-game icon on the left, localized name on top and a second line like **100 mined**, **3 mined** or **0 mined**. The number is the actual count for the active scope, never a hardcoded starting value or a cap. Keep unmined icons visible. Use muted text for zero and green for positive. Use a dash and a reason for unknown or unsupported counts. Keep itemless entries visible using a safe block-model preview or a distinct block silhouette.

Replace “All” plus “Zeros off” with a single visible, mutually exclusive filter.

| Control | Exact behavior |
| --- | --- |
| All | Every catalog entry in the chosen group, including zero counts. This is the first-run default. |
| Mined | Only known counts greater than zero in the active scope. |
| Not mined | Only known, trackable entries with count equal to zero in that scope. |
| More → Minimum mined | Optional threshold, including a 100+ preset. Selecting a positive minimum selects Mined. Choosing All or Not mined clears the minimum. |

Add **Settings → Blocks → Default filter** with All, Mined and Not mined. Migrate old settings once. A legacy `zeros=false` must not silently hide untouched entries on first use of the new UI. Respect any explicit new preference. Give each tab independent search and filter state. Keep scope changes predictable and show which scope is selected.

Support localized name and ID search, most mined, least mined, A–Z and Z–A, categories, favorites and grid/list view. Use real menus with visible selections. Combine criteria consistently, apply numeric sorting and use registry ID as the final tie-breaker. Keep search, favorites, category and sorting when opening and closing a detail view. Place secondary controls in More if needed.

Footer totals are computed **before** search and status filtering for the selected scope. Show total blocks mined and distinct block types mined, optionally adding “Showing N of M” for the current result set. Never confuse 100 stone with 100 types. Use 64-bit sums. Clicking a card opens details with larger icon, full name, exact ID, World count, Session count and favorite toggle. Count mined blocks, not ore drops or inventory contents.

## 3. Replace mob eggs with portraits

Build a **Mobs** gallery of living mob types, including types with zero activity. Exclude projectiles, vehicles and display entities. Keep legitimate misc combat records accessible separately. Each card shows one recognizable portrait, localized name, sword + green kills and skull + coral deaths caused by that mob. Read `minecraft:killed` and `minecraft:killed_by` independently. A single toggle must never hide the second number. Provide filters All mobs, Killed, Never killed and Killed me, with Most kills, Most deaths and Name sorting.

- Use the illustrated three-quarter pixel heads from the reference as the visual target. A consistent camera approximately 28° to the side and 15° above shows front, top and one side. Fit the portrait into a transparent 24–32 GUI-unit square at normal scale. Include a crisp dark outline, one-pixel grounded shadow, readable eyes and distinct ears, horns, snouts or tentacles. A fox needs its ears, a cow needs a muzzle, and a skeleton must look different from a ghast. Use the whole silhouette for a bee, turtle, spider or other mob whose head alone would be misleading.
- Resolve portraits by entity ID. Prefer the active game's model and texture through a client-only preview renderer, framing a head or upper body where reliable. Use per-species framing overrides for unusual shapes. If a model cannot safely render, supply an original small pixel portrait or a recognizable species silhouette. Never substitute spawn eggs, question marks, paper or the same generic cube for every species. Use a recognizable portrait for the Mobs tab too.
- Never spawn anything in the world. Avoid creating or ticking an entity per card per frame. Cache preview resources lazily for visible entries, bound the cache, invalidate it on pack reload or world change and release owned GPU resources. Respect the 26.3 rendering lifecycle. Isolate failing modded renderers so a single missing model cannot break the page.
- Verify all twelve species in the mockup plus a villager, enderman, axolotl, a boss and a missing-model case. Keep natural species colors from the active pack. Do not download external art or redistribute vanilla art.

## 4. Fix Items, General and search

**Items** starts with the full item catalog. Keep Crafted, Used, Broken, Picked up and Dropped as independent metrics. Changing metric updates the count, verb, sort and contextual filters. Show all five values in an item detail view. A positive Used count must survive even when Crafted is zero.

**General** uses a mapping keyed by custom statistic ID instead of trying to load each statistic as an item. Use existing game icons where appropriate. Map walking to leather boots, sprinting to golden boots, crouching to a sneak pose or quiet-step glyph, jumping to a rabbit foot, falling to a feather, swimming to a water bucket, playtime to a clock, sleep to a bed, trading to an emerald and chest opens to a chest. Give unknown statistics a category icon such as a compass or a book. Keep vanilla units and translations. Put raw IDs and numbers behind advanced tooltips. Remove “No item model” and question-mark placeholders from normal play.

**Search** currently has dark text colliding with the upper edge. Use one native editable control with one text pass. Disable the duplicate hint or background layer if one exists. Draw the hint only for empty input. Center text, hint, selection and caret within the actual inner bounds using measured font height. Reserve space for the lens and clear button, keep long input horizontally scrollable and clip to the input interior. Use the same bounds for mouse hit tests. Recheck after resize. Allow typing K without closing the mod. Escape dismisses an open menu, then search focus, then the screen. No diagnostic tooltip should appear merely because a row is under the cursor.

## 5. Build the deepslate and copper interface

Replace the beige canvas and oversized stacked sidebar across the whole mod. The window should feel like a piece of inventory equipment assembled from dark stone and weathered copper. Keep the world visible in a narrow dimmed margin. Use the game font and integer GUI coordinates. Draw a stepped outline with short pixel highlights along the top and left, shadow under the lower and right edges, and small copper plates at the corners. Use an original nine-slice frame or pixel primitives so corners stay sharp at every size. Keep flat surfaces behind text. Avoid rounded web panels, blurred gradients, smooth vector icons and thick outlines around every label.

| Purpose | Color |
| --- | --- |
| Outer edge, recessed slot, panel | `#0E1116` · `#171C24` · `#252B34` |
| Stone edge, copper corner | `#586371` · `#D88A55` |
| Active tab, oxidized edge | `#236457` · `#6DCBB1` |
| Selection corners and section title | `#FFC86A` |
| Text and muted values | `#F6F1DF` · `#B5C0CA` |
| Positive counts and deaths | `#B7E878` · `#FF9382` |
| Search well | `#10151B` |

1. **Tabs.** Place eight raised inventory tabs across the upper edge in this order — Overview, Blocks, Items, Mobs, General, Oddities, Missions, Settings. Use book, grass block, pickaxe, mob portrait, compass, bread, scroll and redstone icons. The active tab has a copper edge, teal face and a small notch connecting it to the window. Provide localized hover labels, keyboard focus, narration and distinct selected and pressed shapes.
2. **Header.** Align the book, Block Ledger name, copper divider and current section on the left. Put World or Server, Session and a refresh icon on the right. Omit controls from pages where they do nothing. Hide the repeated brand first on narrow windows. Keep the section visible.
3. **Toolbar.** Search flexes. Blocks displays All, Mined, Not mined and the sort menu. Use a second compact line or a dropdown at small widths. Keep filters reachable and visible. Hide irrelevant toolbar elements on settings or overview screens.
4. **Collection.** Target four columns by three visible rows at a comfortable 16:9 scale. Size in scaled GUI units. Start with 8 units of inner padding, 3–4 units between slots, a roughly 100–112 unit preferred card width, 36–42 unit height and a 24-unit portrait. Derive actual columns from available width and measured text. Reflow to fewer columns or a compact list as needed. Reserve space for counts, wrap long names or reveal their full text on deliberate hover. Never stretch a slot over the entire screen to fit one short line. A focused card gets small gold corner marks and hover gets a lighter stone edge.
5. **Scroll and footer.** Use wheel scrolling, a draggable square thumb, arrow keys, Page Up and Page Down. Clip the grid to its viewport and restrict hover to visible bounds. Keep the header and footer fixed. Display total and distinct counts on Blocks, a sword/skull legend on Mobs and a right-aligned sync indicator with its exact time on hover. Keep tooltips inside screen bounds. Avoid overlapping the final row or turning the footer into a debug log.

Apply the shared style to Overview, Oddities, Missions and Settings without breaking their content or navigation. Keep the mission HUD usable. Cache data separately from layout. Recalculate lists when stats, scope, filters, language or registries change. Never scan all registries, read files or rebuild every mob portrait in the frame loop.

## 6. Prove the fix

Use the companion `test-cases.json` only as a unit-test fixture, or build equivalent test cases from this table. Run the project's tests and build. Exercise real game screens when possible.

| Test | Required outcome |
| --- | --- |
| Twelve test blocks, nine positive counters | Stone 100, dirt 64, deepslate 48, sand 32, oak log 24, coal ore 16, iron ore 12, gold ore 5, diamond ore 3. Emerald ore, obsidian and netherrack have no sparse entry. After confirmed sync they each display 0 mined. All shows 12, Mined 9, Not mined 3, 100+ only Stone. Footer shows 304 blocks and 9 types. |
| Search and filters | Searching “ore” in the fixture returns five entries. Combining with Not mined returns only Emerald Ore. Clearing restores the full grid. The real game catalog must be dynamic and much larger than this fixture. |
| Unknown and valid zero states | Before the first sync, the catalog is visible with unknown values. After a valid empty baseline, confirmed tracked entries show zero. A failed sync never turns an entire world into unmined blocks. |
| Update and scope | Start with 100 stone. Receive absolute 102, then dirt 65 twice. Stone stays 102 in World and 2 in Session. Total becomes 307. Reopening, resizing and switching tabs never double counts. |
| Mobs | A zombie with 84 kills and 3 deaths displays both numbers next to the right symbols. Test 0 kills with 1 death, 0 and 0, and the reverse. No eggs or question marks. |
| General | Crouched 555 cm, sprinted 1,469 cm, walked 1,885 cm and 14 jumps show their correct values and icons. Check text with the actual language and vanilla formatter. |
| UI and compatibility | Check 1280×720, 1920×1080 and a narrow window at supported GUI scales including Auto. Test long translations, long input, a texture pack reload, reconnect, profile switch, stale legacy filters and a fresh install. No clipping, duplicate hints, unexpected tooltips or cross-profile progress. |

Run the existing wrapper, for example `./gradlew test build` or `.\gradlew.bat test build` on Windows. Launch `runClient` where graphical access exists. Compare the implemented Blocks and Mobs pages with the two references, correct visible discrepancies, then capture actual in-game screenshots for Blocks All, Mined, Not mined, Mobs, Items, General and focused search. Inspect the distributable JAR to ensure the reference kit is excluded. Return a concise report of confirmed causes, files changed, passing tests, the exact JAR path and checks you could not run. If no display is available, finish all code and automated tests and provide a short manual checklist. Never present the supplied concepts as implementation evidence.
