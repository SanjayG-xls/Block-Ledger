# Build Block Ledger for Minecraft Java Edition 26.3

Implement a working, client-only Fabric mod in this workspace. The mod ID is `blockledger`, the package is `dev.sanjay.blockledger`, and the display name is **Block Ledger**. I want to open a field journal during play, explore every available statistic, see what I actually did this session, laugh at a few absurd comparisons and pick a mission for the next ten minutes. Write and test the code. Continue through the milestones in order and leave a buildable project.

## 1. Start with an exact 26.3 build

Inspect the folder, README, Git status, existing Gradle files, Java and any project instructions. Keep unrelated changes. If this folder only contains the design and VS Code recommendations, scaffold the project here from the official [Fabric example mod, branch 26.3](https://github.com/FabricMC/fabric-example-mod/tree/26.3) or [Fabric template](https://fabricmc.net/develop/template/). Merge the necessary files into this root. Preserve project instructions, design files and extension recommendations. Avoid nested projects and copying a template's Git metadata.

Use JDK 25, Java, Fabric Loader, Fabric API and the matching Loom plugin and Gradle wrapper. Target the **26.3 release exactly** in the build and mod metadata. Reference versions from the 26.3 example include Loader 0.20.1 and Fabric API 0.169.0+26.3. Verify all versions against the branch and dependency metadata. Pin working versions, record them, and prefer a compatible stable Loom release. Keep the wrapper JAR and both platform scripts. Use the unobfuscated names from 26.3. Check every hook, registry and rendering signature in the resolved sources. Avoid legacy Yarn examples. Use a client entrypoint and client environment metadata.

Build the skeleton, then prove that a real mined-block count appears in a minimal screen before adding the rest. Start with Fabric events and vanilla APIs. Use a narrowly targeted client mixin only when an event cannot supply a necessary hook, and document why.

## 2. Build a trustworthy statistics layer

Follow the vanilla Statistics screen's request and response flow for the local player in singleplayer and multiplayer. Require no server installation, custom server packets, commands, permissions or chat parsing. On join, wait for a valid player and connection, request stats once and establish the session baseline on the first successful response. Start from the client's complete vanilla stats state, including values already received. Later responses can contain changes only. Read the merged state after vanilla applies updates. Never add the same absolute count twice or erase a missing key from a partial update.

Refresh on opening a stale journal, on manual refresh, and at a conservative configurable interval like 60 seconds while the journal or pinned mission is visible. Allow one outstanding request, apply cooldown and backoff on timeout, and ignore stale callbacks after disconnect. Show last sync time, pending and unavailable states. Never display missing server data as a real zero. Clearly state when data may lag. Do not poll every tick.

Build a searchable catalog from runtime registries plus received statistics. Cover every standard family, including entries that lack an icon or a hand-written category.

| Family | Coverage |
| --- | --- |
| `mined` | Per block, total mined, distinct types, top blocks and ore subtotals. Keep variants separate, with optional grouped totals. |
| `crafted`, `used`, `broken`, `picked_up`, `dropped` | Per item, five independently sortable columns or a compact column selector. |
| `killed`, `killed_by` | Per entity type, in both directions. Keep total deaths separate. |
| `custom` | Every registered general statistic, including time, movement, damage, jumps, interactions, sleep, breeding, trading and fishing. Include a searchable Other group for uncategorized entries. |

Display the values Minecraft actually records. A mined ore block does not reveal its drop count. Item use is not proof of successful block placement. A count of chest openings says nothing about unique chests. Show correct vanilla formatters, raw values and IDs in tooltips. Include available modded entries generically where safe. Use 64-bit sums and distinguish an unknown value from a genuine zero. Include an optional zero-count catalog for known entries after sync. Skip air and explain that some catalog entries cannot be earned in survival. Avoid a misleading percentage for mining every registered block.

Keep **World / Server** totals separate from **This Session** changes. Use a profile key based on player UUID and a stable save identity or normalized server identity, hashed locally. Keep the same profile across dimension changes and respawns. Allow separate manual profiles for networks whose worlds share an address. Never persist a raw server address. Detect counter decreases per key and rebase that key without a negative or artificial increment. Reset the session only on a real disconnect. Never edit game statistics or world files.

## 3. Make the journal feel good to use

Bind **K** by default through the Controls menu. Keep vanilla Statistics accessible. Open a custom client Screen with a dark spruce frame, warm parchment, ink text, restrained emerald highlights, square slots and a copper bookmark for the active section. Use the game font, pixel-aligned edges and a dimmed world behind it. Avoid a web dashboard, external UI toolkit or replacement inventory. Respect GUI scale, reduced motion and narration. Use a top row for scope, search and refresh. Put the sections on a left rail that collapses to icons at small widths.

- **Overview** opens to a page titled **The Receipt**. Show play time, blocks mined, top block, tools worn out, distance and one earned punchline. Include a pinned mission with progress and a link to its source stat. Show a helpful first-play state when no counters have moved.
- **Blocks** opens as a scrollable grid of real block icons, names and counts. Offer a compact list, search by localized name or namespace ID, count/name sorting, favorites, show zeros, and ore, stone, wood and other filters using tags where possible. Selecting a block opens its exact counts for both scopes and a trend from locally recorded snapshots. Label trend history “Since tracking began”. Never reconstruct past dates from one total.
- **Items**, **Mobs** and **General** share search, filters, stable sorting, responsive details and favorites. Show the raw source for each total. Handle long translations and numbers.
- **Oddities** shows the comparisons below. **Missions** has Daily, Session, Milestones and Secrets. Offer a single optional, movable or corner-selectable pinned objective on the HUD, hidden when the HUD is hidden. Include notification, sound and auto-refresh settings.

For block and item images, render real runtime item stacks via the **26.3 GUI item renderer**, using each block's item form when available. Resolve icons through the active resource manager so vanilla models, tints, 3D shapes and the player's resource packs work automatically. For itemless blocks use a safe block preview if supported, otherwise a labeled neutral fallback. For mobs prefer a corresponding spawn egg or a labeled fallback. Respect pack and language reloads. Never scrape websites, fetch artwork at runtime, copy or bundle Minecraft textures, or supply a separate required resource pack. Draw original journal decoration using primitives or original art.

Support mouse wheel, keyboard focus, visible focus indicators, tooltips and Escape to back out. Keep search and scroll state when returning from details. At small widths stack the detail pane or open a second page. Render visible rows only. Recompute sorted lists on data, filter or language changes. Keep registry traversal, disk I/O and stat requests out of frame rendering.

## 4. Give the numbers a personality

Implement these 12 cards with translated names, source counters, exact formulas and scope-aware text. Hide empty punchlines until relevant. Use real item icons. Keep the tone dry, short and friendly.

| Card | Metric and copy direction |
| --- | --- |
| The Stone Industry Thanks You | Stone plus deepslate mined when both diamond ore counts are zero. “1,024 blocks. Still on the stone payroll.” Use the actual number. |
| Pickaxe Graveyard | Sum broken pickaxes using the item tag. List the most frequently broken model. |
| Chest Amnesia | Chest opens per hour of recorded play. “Maybe it's in the next one.” |
| Pocket Staircase | Accumulated fall distance in metres divided by 3, rounded down. Label as an equivalent number of three-metre floors. |
| Unpaid Intern | Villager conversations and trades side by side. “The interview process continues.” |
| Emergency Workbenches | Crafting tables crafted beyond the first in this scope, clamped to zero. |
| Spacebar Mileage | Jump count. “The floor has been very patient.” |
| Shulker Shipping Co. | Full 1,728-block box equivalents of stone mined. Describe the conversion as 27 stacks of 64. |
| Local Branch Manager | Logs mined using the logs tag. Show the leading wood type. |
| One Night Only | Straw bed sleeps. “Check-out is mandatory.” |
| Complimentary Bread | Bread crafted converted to full stacks and remainder. |
| Most Wanted | Entity type with the highest killed-by count. Break ties by registry ID. |

Match the game's recorded units. Guard zero denominators and show a dash for unavailable rates. Only show comparisons as playful equivalents. Choose the Receipt line deterministically from eligible cards so it stays stable between frames.

## 5. Add 36 missions with local cosmetic rewards

Use `design/missions.json` if present. The catalog at the end also makes this prompt usable alone. Bundle one authoritative, versioned JSON catalog under mod resources. Keep desktop design files out of the runtime path. Use translation keys for displayed text, with English fallbacks. Validate IDs, icons, stat families, targets and entries against the 26.3 registries. Resolve renamed IDs from actual sources. Report bad entries individually and keep valid missions available. Do not evaluate arbitrary scripts.

Each mission has a stable ID, scope, title, icon, description, reward title, optional secret hint and an `allOf` array. Each rule has a namespaced stat family, a list of namespaced entries or the wildcard "*", an operation and a positive integer target. Use `sum` for counts and `distinct` for the number of positive entries. Apply the chosen scope to **each individual counter before aggregating**, so mining another stone today counts as a type mined today. Distances in the catalog use centimetres. Show individual objectives, cap progress at target and require every rule. A single excess counter must never compensate for a missing objective.

- World milestones and secrets use saved vanilla totals. On first import grant past achievements quietly with one summary. Show only the hint and a neutral icon for locked secrets. Reveal the title, requirement, icon and reward on completion.
- Draw three different daily missions from the 12 daily entries using a reproducible shuffle keyed by profile and local calendar date. Persist the selection, baselines and completion keys across reconnects. Start after the first good sync that day, handle midnight while connected and avoid crediting earlier play. Display the reset time. Session goals use the current connection baseline.
- Award a local title and a small journal stamp exactly once per completion period. Let players equip a title in the journal. No gameplay XP, commands, inventory changes or server-visible rewards. Use one subtle toast per new completion and batch simultaneous unlocks. Save the last confirmed progress on disconnect. A closed screen with auto-refresh disabled can catch up at the next successful sync.

Use versioned, atomic, local persistence with a recoverable backup, bounded history and safe defaults after malformed files. Keep snapshots for at most 30 days, once per day per profile, and label gaps honestly. No telemetry or external services.

## 6. Define done and verify it

Keep Minecraft adapters thin. Separate immutable snapshots, deltas, mission evaluation, formatting, persistence and GUI code. Unit-test pure logic with JUnit and fixtures that never enter live UI. Use a controllable clock. Include these acceptance checks.

1. Opening an existing save with 800 stone, then mining 12, shows 812 world and 12 session. Repeating the same update still shows 12. A partial response about dirt keeps stone intact. A reset to 2 adds nothing, then a change to 5 adds exactly 3.
2. Mining one of each diamond ore completes Double Vision. Mining 100 of only one variant does not. Starting a day with 500 stone alone grants the world milestone First Shift but contributes zero towards the daily Take Five. Daily and session counters begin at zero, while qualifying world milestones import correctly.
3. Verify all 36 mission definitions, unique IDs, secret masking, distinct rules, partial objectives, daily rollover, reconnects, switching worlds, a delayed response, no response, a malformed save and a second player on the same server. Test a server that sends no usable data.
4. Compare representative counters in each family with vanilla Statistics in a development world. Test a vanilla multiplayer connection when available. Check the straw bed stat, an itemless block, long names, a resource pack swap, large GUI scale, keyboard navigation and HUD visibility. Confirm there are no repeated network requests per frame.
5. Run the wrapper's test and build tasks. Generate VS Code launch targets via the `vscode` task if available. Launch `runClient` when a graphical session is available. Inspect the built JAR for mod metadata, translations, mission data and absence of bundled game artwork. Fix failures, rerun checks and report what actually passed. Explicitly list any GUI or multiplayer checks that could not run.

Deliver the complete source, wrapper, JSON catalog, tests, English localization, a README with Windows PowerShell setup, run, build and installation steps, and the exact path to the distributable JAR. Include the verified dependency versions, known sync limits and manual test checklist. Do not claim a launch, test or screenshot you did not perform.

## Mission catalog

If the JSON file is absent, recreate its 36 definitions from this list, assigning stable IDs and appropriate Minecraft item icons. Scope applies to each row. Each title in the last column is a local cosmetic reward.

### Milestones

| Mission | Objective | Title |
| --- | --- | --- |
| First Shift | Mine 64 blocks. | Apprentice |
| Sample Case | Mine 25 different block types. | Field Geologist |
| Double Vision | Mine both kinds of diamond ore at least once. | Rock Hound |
| A Stack of Stacks | Mine 4,096 stone and deepslate blocks in total. | Tunnel Engineer |
| Library Card | Craft 15 bookshelves and 1 enchanting table. | Archivist |
| Full Menu | Craft bread, cookies, a pumpkin pie and a cake. | Pastry Chef |
| Lost and Found | Pick up 100 different item types. | Collector |
| Regular Customer | Make 50 trades with villagers. | Local Celebrity |
| Surface Tension | Travel 10 km by boat. | River Pilot |
| Neighbourhood Watch | Defeat 10 zombies, 10 skeletons and 5 creepers. | Night Guard |
| Down to Business | Mine 16 ancient debris. | Debris Inspector |
| Postcards from the End | Defeat an ender dragon and mine 64 end stone. | End Correspondent |

### Daily pool

| Mission | Objective | Title |
| --- | --- | --- |
| Spare Change | Mine 12 coal ore blocks of either kind. | Lamp Lighter |
| Breadwinner | Craft 8 loaves of bread. | Baker |
| Just Running Errands | Sprint 500 m. | Courier |
| Gone Fishing | Catch 3 fish. | Reel Expert |
| Bulk Order | Craft 64 torches. | Light Distributor |
| Take Five | Mine 5 different block types. | Groundskeeper |
| Maybe It Restocked | Open chests 12 times. | Inventory Auditor |
| Bunny Hop | Jump 80 times. | Frequent Flyer |
| Night Shift | Defeat 4 zombies and 2 skeletons. | Graveyard Clerk |
| Farm Call | Breed animals 3 times. | Matchmaker |
| Small Talk | Talk to villagers 5 times and complete 1 trade. | Town Crier |
| Beach Day | Mine 32 sand and swim 100 m. | Sand Sculptor |

### Session challenges

| Mission | Objective | Title |
| --- | --- | --- |
| Cave Commute | Mine 256 blocks and craft 32 torches this session. | Shift Supervisor |
| Ore Sampler | Mine at least one coal, iron and copper ore block this session. Both stone variants count. | Prospector |
| Mini Triathlon | Walk 250 m, sprint 250 m and swim 50 m this session. | Trailblazer |
| Odd Jobs | Craft 10 different item types this session. | Jack of All Trades |
| House Call | Defeat 5 different entity types this session. | Pest Control |
| Glassworks | Mine 32 sand and craft 16 glass panes this session. | Glazier |

### Secret milestones

| Mission | Objective | Title |
| --- | --- | --- |
| No Fixed Address | Sleep in a straw bed 3 times. Hint — Try a bed that forgets where you live. | Happy Camper |
| Warranty Void | Wear out a wooden pickaxe, a stone pickaxe and an iron pickaxe. Hint — Use the old tools until the end. | Warranty Inspector |
| Complaint Desk | Talk to villagers 100 times. Hint — The villagers know your voice. | Professional Haggler |
| Unscheduled Donation | Drop a diamond. Hint — Keep your drop key away from valuables. | Accidental Philanthropist |
| Where Did I Put It? | Open chests 1,000 times. Hint — Surely it was in this one. | Chief Rummager |
| I Had One at Home | Craft 20 crafting tables. Hint — One workbench should have been enough. | Serial Carpenter |
