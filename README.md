<p align="center">
  <a href="https://youtu.be/-pE2xlQMuw4"><img src="docs/media/showcase-banner.png" alt="Block Ledger journal over a Minecraft jungle. Click to watch the trailer." width="100%"></a>
</p>

<h1 align="center">Block Ledger</h1>

<p align="center"><strong>Every block tells a story.</strong></p>

<p align="center">
  <a href="https://github.com/SanjayG-xls/Block-Ledger/releases/download/v1.1.0/blockledger-1.1.0%2Bmc26.4.1.jar"><img src="docs/media/download-sign.svg" width="900" alt="Download Block Ledger v1.1.0 for Minecraft 26.4.1 Fabric"></a>
</p>

<p align="center">
  <a href="https://youtu.be/-pE2xlQMuw4"><img src="https://img.shields.io/badge/Watch-Trailer-DC2626?style=for-the-badge&logo=youtube" alt="Watch the official trailer"></a>
</p>
<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-26.4.1-477A43" alt="Minecraft 26.4.1">
  <img src="https://img.shields.io/badge/Loader-Fabric-DBCFB0" alt="Fabric">
  <img src="https://img.shields.io/badge/Java-25-4682B4" alt="Java 25">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-CC0--1.0-lightgrey" alt="CC0 1.0 license"></a>
</p>

Block Ledger turns Minecraft's vanilla statistics into a field journal for your survival world. Open it with **K** to see what you mined, which mobs got the better of you, and how this session compares with the rest of your playthrough. It runs on the client and works in singleplayer and on servers that provide vanilla statistics.

## Inside the journal

- **Browse the catalogs.** Search blocks, items, and mobs. Filter your blocks by mined or unmined, save favorites, and compare world and session counts.
- **Set a goal.** Complete milestones, daily challenges, and secrets. Pin a mission to your HUD, earn titles, and work through collections.
- **Find the oddities.** See what your stats say about the way you play, from barefoot ice time to the blocks you keep mining.
- **Explore Deep Freeze.** Try the new theme, look up Frostbite in the mob catalog, and tackle 25 Deep Freeze missions.

| Blocks catalog | Mob portraits |
| --- | --- |
| ![Block catalog in the Deep Freeze theme](docs/media/blocks.png) | ![Minecraft mob portraits with kill and death counts](docs/media/mobs.png) |

<details>
<summary>See an in-game mission unlock</summary>

![The Cold Shoulder mission toast after defeating a Frostbite](docs/media/mission.png)

</details>

[Watch the official showcase on YouTube](https://youtu.be/-pE2xlQMuw4) ? [Release notes and downloads](https://github.com/SanjayG-xls/Block-Ledger/releases/tag/v1.1.0) ? [Changelog](CHANGELOG.md)

## Install

1. Use a Minecraft Java Edition **26.4.1** profile with a Java 25 runtime.
2. Install **Fabric Loader 0.20.1** and **Fabric API 0.170.0+26.4.1** for that profile.
3. Download the [release JAR](https://github.com/SanjayG-xls/Block-Ledger/releases/download/v1.1.0/blockledger-1.1.0%2Bmc26.4.1.jar). Copy it and the Fabric API JAR into the profile's `mods` directory. For the standard Windows launcher this is typically `%APPDATA%\.minecraft\mods`.
4. Start the Fabric profile, join a world, and press **K**. The server can run vanilla Minecraft. With optional Mod Menu 22.0.0-rc.2, choose **Configure** on the Block Ledger listing to open its settings.

[Fabric installer](https://fabricmc.net/use/installer/) · [Fabric API releases](https://modrinth.com/mod/fabric-api/versions)

## Build and debug on Windows

Install a JDK 25, such as Temurin. Open PowerShell in the project root. If Java 25 is already on your PATH and JAVA_HOME points to it, start at the version checks.

```powershell
$env:JAVA_HOME = 'C:\Path\To\jdk-25'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
java -version
javac -version
.\gradlew.bat --version
.\gradlew.bat test build
.\gradlew.bat vscode
.\gradlew.bat runClient
```

The existing Fabric project targets Minecraft **26.4.1**, Fabric Loader **0.20.1**, Fabric API **0.170.0+26.4.1**, stable Loom **1.19.7**, and the Gradle **9.8.2** wrapper. The wrapper downloads dependencies on the first run. `genSources` makes the verified game sources available to the IDE.

Install the recommended Java extensions, import the Gradle project, select JDK 25 and choose **Minecraft Client** under **Run and Debug**. Run `vscode` again after relocating the project because Loom writes the absolute path to the development launch configuration. The Gradle `runClient` task runs a separate game in `run`.

The release JAR is **`build/libs/blockledger-1.1.0+mc26.4.1.jar`**. The sources JAR is for development.

[Minecraft 26.4.1 release notes](https://www.minecraft.net/en-us/article/minecraft-java-edition-26-4-1) · [Fabric 26.4 development changes](https://fabricmc.net/2026/12/08/264.html)

## Journal

- **Overview** shows The Receipt, with recorded play, mining totals and ore counts, top block, worn-out items, distance, deaths, a pinned objective, and a punchline when eligible.
- **Blocks** starts with All. Use Mined, Not mined, or the minimum mined threshold to narrow the registry. More includes categories, favorites and grid or list layout. Details show both scopes and up to 30 days of recorded snapshots.
- **Items** starts with the full item catalog and offers five independent vanilla counters. **Mobs** shows kills and deaths together with native entity portraits. Its Other combat filter includes recorded encounters outside the living mob gallery. **General** groups registered custom counters and gives common stats their own icons.
- Search by localized name or registry ID. Use the filter menus to sort and combine criteria. Select a row for exact values or enable Minecraft’s advanced item tooltips for raw counter diagnostics. Scroll with the thumb, wheel, arrow keys, Page Up or Page Down. Use Tab and Enter for native focus and activation, and Escape to go back.
- **Collections** has biome discoveries, craftable set progress, mining and ore collections, mob and disc collections, and mission completion. The collection detail lists remaining objectives.
- **Oddities** contains 32 comparisons. Open a card to inspect the source counters.
- **Missions** contains 12 milestones, a pool of 12 daily missions, 6 session goals and 6 original secrets, plus 25 Deep Freeze missions, five of them secret. Three daily missions are drawn per profile and local calendar day. Select a mission to see each objective, pin it to the HUD, or equip an earned title. Locked secrets display their hint.
- **Settings** controls toasts, sound, the refresh interval, the HUD corner four profile slots, and the Deepslate and Copper, Deep Freeze and Darkstone themes. Use separate slots for worlds that share a network address.

Icons use the vanilla GUI item renderer and follow the active resource pack. Blocks with item forms use their block-item models. Itemless blocks use a distinct block silhouette. Mob portraits use cached, unspawned native render states where supported. The collection includes technical entries and modded IDs, with a category for showing or hiding them.

## Statistics and storage

The mod sends the vanilla statistics request and reads the merged client counter state after Minecraft applies the reply. The packet listener mixin supplies the post-merge callback, and a read-only accessor supplies the complete counter map. Fabric has no dedicated event for this vanilla packet or a map snapshot API in the game counter.

World totals are the server's saved totals for your player. Session changes begin at the first usable reply and survive respawns and dimension switches. Daily progress starts at the day's first usable reply. Missing replies leave the last confirmed values in place and timeouts back off. A confirmed empty reply establishes a zero baseline. A world without a confirmed reply displays unknown counts. Vanilla packets have no request identifier or completeness marker, so server behavior can delay or limit tracking. Counts represent vanilla events. Ore counts measure mined blocks, item uses include attempts, and chest opens count interactions.

Ice Caves visits, distance and time, ice-surface movement, barefoot ice time and surviving Freezing are recorded locally after a confirmed stats sync. Return to Sender uses the server-supplied What Goes Around Comes Around advancement. Freezing potion and arrow variants use their real components and show the shared vanilla item count. Cold Sulfur Cubes share the Sulfur Cube entity counter.

Profile JSON lives under `config/blockledger`. Profile filenames hash the player UUID, save path or server identity, and slot. Moving a save to a new path creates a new profile. Slot selection starts at slot 1 on reconnect. Profile data stays local. Backup files hold the previous valid write, and each profile retains at most one sample per day within the last 30 calendar days. History gaps stay visible. The mod never writes vanilla stats or gameplay rewards.

## Verification

```powershell
.\gradlew.bat test build vscode
.\gradlew.bat runClientGameTest '--args=--graphicsBackend OpenGL'
.\gradlew.bat runClientGameTest -PwithModMenu '--args=--graphicsBackend OpenGL'
```

JUnit covers baseline and repeated updates, counter resets, partial merged states, catalog structure, multi-objective missions, distinct daily progress, rollover, profile isolation, timeout and delayed reply handling, and backup recovery. The client game test uses an isolated disposable world to check the real stats packet, runtime mission validation, journal navigation, and the pinned HUD.

Manual acceptance checklist

- Compare a few values in every family with vanilla Statistics. Mine a known number of blocks and compare both scopes after refreshing.
- Connect to a vanilla multiplayer server, then reconnect, change dimension and respawn. Try a server that suppresses statistics.
- Sleep in a straw bed and inspect the General counter and secret progression. Look up an itemless block under All or Technical / modded.
- Switch resource packs and languages. Try long names, large GUI scale, keyboard and narration, and F1 HUD visibility.
- Let a daily draw roll over, switch profile slots, and verify that the same completion period files only one stamp.

## Development credit

AI generated and implemented much of Block Ledger under the supervision of **Wildrektt (Sanjay)**. I came up with the ideas, shaped the journal and gameplay flow, intervened when the implementation went off track, and helped find and fix bugs.
