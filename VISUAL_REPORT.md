# Visual & Runtime Check Report — Iteration 2

**Commit checked:** `890b825` (`main`)  
**Date:** 2026-12-18  
**Artifact:** `dist/fiskheroes-2.4.0-1.20.1-core-all.jar` (`9,794,857` bytes) copied to `\\vmware-host\Shared Folders\Workstation Files\fiskheroes-2.4.0-1.20.1-core-all.jar` without local rebuild.  
**Autotest run:** `.\gradlew.bat runClient "-Dfiskheroes.autotest=true" --no-daemon --console=plain` -> `BUILD SUCCESSFUL` (1m 26s), 10 screenshots generated in `run/screenshots/`.

---

## 1. What Works / Fixed Visually (Verified in `run/screenshots/`)
- **P0.1 (Rhino in `runClient`):** Fixed — client + autotest world (`fiskheroes_autotest_30948`) ran cleanly with 0 `MissingTextureException` and 0 crashes.
- **P0.2 (`autotest_01_iron_man_closed_front.png`, `autotest_02_iron_man_open_front.png`):** **Iron Man closed mask is FIXED!** Renders cleanly on the head instead of floating crookedly in front of the face. Open mask shows the player face cleanly.
- **P0.4 (`autotest_04_iron_man_sentry_view.png`):** **Sentry Mode is FIXED!** Renders full Iron Man armor instead of the default Alex skin.
- **P0.3 (`autotest_05_mk50_nanites_front.png`, `autotest_06_mk50_cannon_front.png`):** MK50 nanite suit + 3D Crab Cannon on the right arm render in-world.
- **P0.6 (`autotest_08_mysterio_cape_back.png`):** **Mysterio cape is FIXED!** Wide 16px double-sided cape with glowing cyan accents renders cleanly from behind.

---

## 2. Bugs & Regressions Found (Must Fix in Iteration 3)

### Bug 1 (CRITICAL — Log Spam / Broken Hero Tick): `HeroDataManagerProxy.incrementData` missing 4-arg overload
- **Log (`run/logs/latest.log`):**
  - `org.mozilla.javascript.EvaluatorException: Can't find method com.fiskmods.heroes.common.data.HeroDataManagerProxy.incrementData(com.fiskmods.heroes.common.data.HeroEntityProxy,string,number,number). (fiskheroes:iron_man.js#39)`
  - `org.mozilla.javascript.EvaluatorException: Can't find method com.fiskmods.heroes.common.data.HeroDataManagerProxy.incrementData(com.fiskmods.heroes.common.data.HeroEntityProxy,string,number,number). (fiskheroes:iron_man_mk85.js#42)`
- **Impact:** Spams `[Server thread/ERROR] Error in hero tickHandler` every server tick while wearing `iron_man` or `iron_man_mk85`, breaking JS tick-driven timers/nanites.
- **Fix needed:** Add/fix the 4-argument `incrementData(HeroEntityProxy, String, double, double)` (or `Number`) overload in `HeroDataManagerProxy` and verify all 67 hero JS scripts don't throw `EvaluatorException` in `tickHandler`.

### Bug 2 (CRITICAL VISUAL — `autotest_07_mk85_nanites_front.png` & `autotest_09_mysterio_beam_front.png`): Beam rendering fills the entire screen
- **Observed:** When MK85 fires `Repulsor Beams` (`autotest_07`) or Mysterio fires `Energy Projection` (`autotest_09`), a giant white core + orange/green outer glow fills almost the entire viewport!
- **Likely cause:** Beam width/radius/scale or camera-relative `PoseStack` transform in `HeroEffectsRenderer` / beam renderer is orders of magnitude too large (or using blocks/pixels incorrectly, or missing `PoseStack` translation away from camera).

### Bug 3 (`autotest_10_mysterio_spellmenu_hud.png`): Mysterio Spell Menu HUD not visible
- **Observed:** In `autotest_10_mysterio_spellmenu_hud.png`, no Spell Menu wheel/HUD (`drones` / `duplication` / `blindness`) is visible on screen — it looks identical to `autotest_08_mysterio_cape_back.png`.
- **Fix needed:** Check `ClientSpellMenuHandler` / `HeroHudOverlay` rendering and `ClientAutotestHarness` trigger for `autotest_10`.

### Bug 4 (`autotest_03_iron_man_repulsor_back.png`): Repulsor projectile not visible & right arm looks clipped
- **Observed:** In `autotest_03_iron_man_repulsor_back.png`, no golden repulsor bolt is visible in the shot, and the player's right arm appears missing/clipped from behind during the repulsor pose.
- **Fix needed:** Check `EnergyProjectileEntity` / `EnergyProjectileRenderer` visibility + `iron_man` repulsor arm pose, and adjust `autotest_03` camera angle (side/front-quarter view) so the projectile is clearly visible.

---

## 3. Next Steps for Remote (`Iteration 3`)
1. Fix Bugs 1–4 above (`HeroDataManagerProxy.incrementData`, giant beam scale/transform, Mysterio Spell Menu HUD, and repulsor visibility/arm pose).
2. Keep `dist/fiskheroes-2.4.0-1.20.1-core-all.jar` updated in `dist/`.
3. Once `P0.2–P0.6` look clean in `autotest_01..10`, expand `ClientAutotestHarness` to test Priority 2/3 suit groups sequentially.
