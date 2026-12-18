# Visual & Runtime Check Report — Iteration 1

**Commit checked:** `e557598` (`main`)  
**Date:** 2026-12-18

## 1. Build & Unit Tests (`.\gradlew.bat test build --no-daemon --console=plain`)
- **Status:** `BUILD SUCCESSFUL` (1m 23s)
- **Unit tests:** Passed (`MixinConfigTest`, `CombatModifiersTest`, `MovementModifiersTest`, `PriorityFixesTest`).
- **Artifact:** `build/libs/fiskheroes-2.4.0-1.20.1-core-all.jar` (`9,759,540` bytes) copied to `\\vmware-host\Shared Folders\Workstation Files\fiskheroes-2.4.0-1.20.1-core-all.jar`.

## 2. Client Launch (`.\gradlew.bat runClient --no-daemon --console=plain`) & `run/logs/latest.log`
- **P0.1 (Rhino in `runClient`):** **VERIFIED FIXED.** `FiskHeroesMod` no longer crashes with `NoClassDefFoundError: org/mozilla/javascript/Scriptable`.
- **Log inspection (`run/logs/latest.log`):** **0 errors, 0 `MissingTextureException`, 0 crashes.**
  - `[FiskHeroes] Loaded 67 heroes, 97 powers, 67 augments, 102 fabricator nodes (0 errors)`
  - `[FiskHeroes] Wired 102 fabricator nodes and 67 suit fabricator recipes`
  - `[BookAPI] Loaded 2 root books, 13 chapters (15 JSON files, 0 errors)`
  - `[FiskTag] Loaded 2 configs, 11 weapons (0 errors)`
  - `[FiskHeroes] RenderPack loaded: 114 hero renderers, 16 external modules, 94 animations, 13 .tbl models (0 errors)`
  - `[FiskHeroes] Registered core shaders: force_field, vibration`
  - `Sound engine started` and texture atlases built cleanly.

## 3. In-Game Visual Verification (`P0.2–P0.6`)
- **Status:** **Not yet visually verified in-world automatically.**
- `runClient` reached the Minecraft Main Menu cleanly, but `run/saves/` has no world and the `-Dfiskheroes.autotest=true` screenshot harness (listed in `PORTING_PLAN.md` Priority 2) is not implemented yet.
- As a result, `P0.2` (Iron Man closed mask), `P0.3` (MK50/MK85), `P0.4` (Sentry Mode armor), `P0.5` (Repulsor golden bolt), and `P0.6` (Mysterio abilities + cape) could not be visually inspected in `run/screenshots/` during this automated pass.

## 4. Recommendations for Next Remote Iteration (`Iteration 2`)
1. **Implement `-Dfiskheroes.autotest=true` client harness (`PORTING_PLAN.md` Priority 2):**
   - Auto-create/join a flat singleplayer test world when `-Dfiskheroes.autotest=true` is passed to `runClient`.
   - Sequentially equip/test target suits (`iron_man`, `iron_man_mk50`, `iron_man_mk85`, `mysterio`, plus `SentryEntity`), switch to 3rd-person camera, trigger mask/abilities/cape, save PNGs to `run/screenshots/`, and exit cleanly with code `0`.
   - That will allow the local tester to inspect every suit/ability directly via `run/screenshots/` without manual clicking.
2. **Continue `PORTING_PLAN.md` Priority 1** (remaining `StubModifier`s in `ModifierRegistry`).
