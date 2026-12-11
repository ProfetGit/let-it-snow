# Let it snow!

Snow that settles on everything: caps, drifts, icicles, frosted windows, snowy animals, footprints and cold breath. Client-only. Id `let_it_snow`, package `io.github.profetgit.letitsnow`, Minecraft 26.3, Fabric (Stonecutter, one target `26.3-fabric`). Started 2026-12-08. Tracker: `STATUS.md`.

## Layout
- `src/main/java/io/github/profetgit/letitsnow/`: `LetItSnow` (tick, level change), `client/` (entry, `SnowSettings` on the Profet screen), `Config` + `Tune` (live config), `snow/` (`SnowCaps`, `SnowFill`, `Icicles`, `IcicleFall`, `SnowBacks`, `SillSnow`, `WindowGlass`), `winter/`, `prints/`, `breath/`, `wind/Wind` (drifts the breath), `fx/`, `compat/IrisCompat`, `pop/ShaderPack`, `RenderPass`, `Clock`.
- Mixins: `SnowFillMixin` + `compat/SodiumSnowMixin` (what the mesher draws; change both), `SnowReadyMixin` + `compat/SodiumSnowReadyMixin`, `ClientLevelMixin`, `LevelRendererMixin`, `LivingShakeMixin`, `MinecraftMixin`. Sodium stubs in `src/main/java/net/caffeinemc/**` are never shipped.
- Copied from Finishing Touches on 2026-12-08.
- `selftest/`: ModTest driver, inert unless `-Dlet_it_snow.selftest=<out>`: `SelfTest` (runner, results.json, frames), `Script` (steps), `Scenarios` (scenes `smoke`, `icicles` incl. caps on ledges and leaves, `snowbacks`), `TestCompat` (the version-specific calls, so a port touches one file), `ModTestHook` (copy of `tools/ModTest/java/ModTestHook.java` from `tools/ModTest/sync_hook.py`; don't edit).
- `dev/modtest.json`: test tiers, scene vars, addons (`fa`), multiplayer cases (`"mp"`); `dev/playtest/`: player-view scripts for the ModTest playtest driver and their reports (`playtest` skill).

## Knobs
| What the player sees / would ask to change | Where |
| --- | --- |
| Anything on/off | `config/let_it_snow.json` `enabled`, `snowFill`, `icicles`, `snowBacks`, `glassFrost`, `aurora`, `nightSky`, `footprints`, `breath`, `ownBreath`; extra or excluded breathers `breathersExtra`, `breathersOff` (re-read within 2 s) |
| Snow caps: build-up time, how far it drifts under eaves | `tune` `snow.phase`, `snow.drift` (`Tune.java`), live; `snow/SnowCaps` |
| Icicle growth | `tune` `ice.phase`; `snow/Icicles` |
| Snow on animal backs: fill time | `tune` `backs.fill`; `snow/SnowBacks` |
| Sky: aurora nights and cold limit, Milky Way, stars, halo | `tune` `aurora.*`, `nightsky.*`; `sky/Aurora`, `sky/NightSky` |
| Snowy hush: how near stays clear, how muffled | `tune` `hush.near`, `hush.far`, `hush.gain`, `hush.high`; on/off `hush`; `sound/Hush` |
| Footprints | `tune` `prints.*`; `prints/Prints` |
| Cold breath | `tune` `breath.*`, `wind.rain`, `wind.thunder`; `breath/` |
| Window snow frame and sill | on/off only; `snow/WindowGlass`, `snow/SillSnow` |

## Commands (run from the workspace root)
- Tweak: `python3 tools/ModTest/mt.py LetItSnow dev [--scene X]` (bumps patch, builds 26.3, installs; in hot mode syncs and swaps instead).
- Check: `python3 tools/ModTest/mt.py LetItSnow quick` (scene `smoke`, mixin audit), `... full`, `... release`.
- Build: `./gradlew :26.3-fabric:build` in the mod folder, jar at `versions/26.3-fabric/build/libs/let_it_snow-<ver>+26.3-fabric.jar`.
- Play: `python3 tools/Studio/studio.py play LetItSnow`.
- Playtest: `python3 tools/ModTest/mt.py LetItSnow playtest dev/playtest/<scene>.txt [--addon fa]`; multiplayer: `python3 tools/ModTest/mt.py LetItSnow mp` once `dev/modtest.json` has an `"mp"` case.

## Testing lanes
Policy: `.Codex/rules/mod-change-lanes.md` (tweak, fix/feature, release). Add scenes in `selftest/Scenarios.java` and select them with `--var scene=<name>`.

## Easy to break
- The self-test is inert without `-Dlet_it_snow.selftest`; ModTest sets it, a normal launch never runs it.
- `selftest/ModTestHook.java` is a copy: change `tools/ModTest/java/ModTestHook.java` and run `sync_hook.py`.
- Mixins, `fabric.mod.json` and new registry entries need a game restart; hot swap covers the rest.
- Port-ready from day one: rendering that differs between Minecraft versions goes through one adapter class (like Snappy Blocks' `RenderPass`), effects never name render states or `SubmitNodeCollector` directly (`.Codex/rules/mod-engineering.md` § Ports).

## Decisions
Dated decisions and their reasons live in `DECISIONS.md` (newest first), not here. Grep it before changing an area or reopening a choice. Topics: scaffold.
