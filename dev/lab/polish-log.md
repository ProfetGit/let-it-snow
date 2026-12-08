# Polish log

## 2026-12-08: audit by reading the code (0.0.12). Nothing changed, nothing run in game.
Another chat was editing and testing this mod at the same time. Lab, perf and baseline steps are still to do.

### Confirmed in code
1. Winter everywhere: `Winter.cold` is true for the whole Overworld, so deserts/savannas get caps (`SnowCaps.found`, phase 2) and icicles (`Icicles.lies`) while `Winter.at` lays no ground snow there (`hasPrecipitation`).
2. Winter everywhere: exposed full non-natural tops (planks, cobble, brick roofs) stay bare: `SnowCaps.found` returns for exposed && !capped, `Winter.natural` excludes them, the server lays none in warm biomes.
3. Work in places with no snow: `SnowCaps.found` runs `drift()` raycasts before `Winter.cold` (lines 366-367); `Icicles.tick` scans 150 columns x 33 blocks every tick in any dimension.
4. `SnowCaps.PILES` / `SEEN` are never pruned on chunk unload; `SnowCaps.tick` walks all piles every second. Snowy forests make a pile per lit leaf. Cost not measured.
5. No block-light (heat) check in `SnowCaps` or `Icicles` (`WindowGlass` and `Winter` have one).
6. `Hush.apply` filters every positional sound (hostiles, jukebox, note blocks); gain 0.25, high 0.03 from `hush.far`.
7. `SnowBacks.shape` ignores shorn sheep.
8. Particles = Minimal clears footprints and breath (`Prints.tick`, `Breath.tick`); the settings text does not say.
9. Window snow and falling icicle textures are read from the jar (`getResourceAsStream`): resource packs cannot change them.
10. Own breath has no spyglass check.
11. Only target is 26.3 (`~26.3`); current versions are 26.4, 1.21.1, 1.20.1.
12. `mod.homepage` points to Modrinth. Settings labels are hardcoded English.

### 2026-12-08, 0.0.13: fixed all but the hush (item 6), at the director's word
Correction to item 4: piles were NOT kept forever. `ClientLevel.hasChunk` always returns true, so an unloaded chunk
read as air and its piles were dropped, while `SEEN` was never cleared: snow did not come back on return (beyond the
32-block icicle scan). Now: `loaded()` via `getChunkNow`, `SEEN` pruned, 1/20 of piles per tick.
`Winter.at` now covers any top the game's snow can lie on (not only natural ground), never under a roof or glass.
Not run: before/after clips, heat, shorn sheep, resource pack reload, spyglass, forest timing.

### Likely, not tested
- Sound Physics Remastered and Finishing Touches `weather/Muffle` use the same `AL_DIRECT_FILTER`; `Hush` overwrites it and lifts it to NULL.
- Distant Horizons / Voxy: Winter everywhere stops at the real render distance.
- Snow backs with Fresh Animations and cold-variant / baby models.
- Timber-style falling-block copies carry no caps.
- Two-player server (`mp join`) not run since the features landed.

### Checked, not a problem
- Winter everywhere's rain-to-snow mixin does not break riptide, fire or farmland: `Level.isRainingAt` asks the biome, not `ClientLevel.getPrecipitationAt`.

### Design questions for the director
- Water never freezes in Winter everywhere. The switch applies to every world and server.
- The page must say the snow is picture only (no shovelling, others do not see it, build-up resets on rejoin).
