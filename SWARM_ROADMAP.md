# Fisk's Superheroes — 1.20.1 Forge Port & `/swarm` Roadmap

## Phase 1: Working Core (Completed)
- **Target:** Minecraft 1.20.1, Forge 47.4.0, Java 17 toolchain (`org.mozilla:rhino:1.7.15` bundled via Jar-in-Jar).
- **Real HeroPack Engine (`com.fiskmods.heroes.pack`):**
  - Parses and runs all **67 hero `.js` scripts**, **7 external JS modules**, **97 power `.json` files**, **67 augment `.json` files**, and **102 fabricator nodes** extracted from `FiskHeroes-1.7.10-2.4.0.jar`.
  - Supports external unzipped HeroPacks in `<gameDir>/fiskheroes/heropacks/`.
- **Core Runtime:**
  - `IHeroData` capability + NBT persistence + S2C/C2S Forge `SimpleChannel` sync (`com.fiskmods.heroes.common.data`, `common.network`).
  - `SuperheroArmorItem` + `Fisk's Superheroes` creative tab (`com.fiskmods.heroes.common.item`).
  - Core modifiers (`com.fiskmods.heroes.common.hero.modifier`): Flight (`controlled_flight`, `flight`, `hover`, `propelled_flight`), Gliding, Super Speed, Regeneration / Healing Factor, Damage & Fire/Projectile Immunity/Resistance, Water Breathing, Invisibility, Transformation, Cooldown.
  - Client Keybinds (`R/F/G/V/C`, `M`, `[` / `]`) and top-left HUD (`com.fiskmods.heroes.client`).
  - `/fiskheroes` command (`list`, `suit <hero>`, `info`, `reload`).

### Build & Test Commands
```powershell
.\gradlew.bat test
.\gradlew.bat build
.\gradlew.bat runClient
```

---

## Phase 2: Ready for `/swarm` Parallel Porting
Each workstream below owns disjoint packages so multiple Swarm workers can build in parallel without merge conflicts.
*(Prerequisite before running `/swarm`: initialize a git repository in this directory with `git init && git add . && git commit -m "Phase 1 working core"` so `/swarm` worktrees work cleanly.)*

### Workstream 1 — Modifiers Pack A: Movement & Physics
- **Owns:** `com.fiskmods.heroes.common.hero.modifier.movement`
- **Scope:** `web_swinging`, `web_zip`, `wall_crawling`, `leaping`, `size_manipulation`, `intangibility`, `teleportation`, `slow_motion`, `frost_walking`.

### Workstream 2 — Modifiers Pack B: Combat, Beams & Summons
- **Owns:** `com.fiskmods.heroes.common.hero.modifier.combat`
- **Scope:** `charged_beam`, `heat_vision`, `energy_projection`, `energy_blast`, `energy_bolt`, `repulsor_blast`, `flame_blast`, `lightning_cast`, `sonic_waves`, `charged_punch`, `blade`, `shield`, `shield_throwing`, `archery`, `arrow_catching`, `equipment`, `tentacles`, `telekinesis`, `gravity_manipulation`, `shadowdome`, `shadowform`, `shape_shifting`, `spellcasting`, `ground_smash`, `earthquake`, `spike_burst`, `cryo_charge`, `icicles`, `fireball`, `sentry_mode`, `speed_disintegration`.

### Workstream 3 — Blocks, Items, Weapons & Suit Fabricator
- **Owns:** `com.fiskmods.heroes.common.block`, `com.fiskmods.heroes.common.tileentity`, `com.fiskmods.heroes.common.container`, `com.fiskmods.heroes.common.recipe`, `com.fiskmods.heroes.common.item.weapons`
- **Scope:** Suit Fabricator & Cosmic Fabricator blocks/menus/recipes (using the 102 extracted fabricator nodes), Display Stand/Case, ores/materials, primary equipment weapons (Cap's Shield, Compound Bow, Quiver, Grappling Gun, Cold/Heat/Chronos Guns, Katanas, Tonfas, Flash Ring).

### Workstream 4 — Entities, Projectiles & Worldgen
- **Owns:** `com.fiskmods.heroes.common.entity`, `com.fiskmods.heroes.common.projectile`, `com.fiskmods.heroes.common.world`
- **Scope:** Trick arrows, energy beams/projectiles, grappling hook, thrown shield, tentacles, shadow dome entity, ore/structure worldgen JSONs for 1.20.1.

### Workstream 5 — Client Rendering, Tabula `.tbl`, `.fsk` Animations & Shaders
- **Owns:** `com.fiskmods.heroes.client.pack`, `com.fiskmods.heroes.client.render`, `com.fiskmods.heroes.client.model`, `com.fiskmods.heroes.client.animation`, `com.fiskmods.fsk`
- **Scope:** Rhino JS renderer script engine (`assets/fiskheroes/renderers/**`), `.tbl` model loader, `.fsk` keyframe animation engine, 3D armor layers/capes/wings/beams, GLSL core shaders (`force_field`, `vibration`), and JSON power HUD circles/bars.

### Workstream 6 — Mixins (Replacing Legacy 1.7.10 ASM Transformers)
- **Owns:** `com.fiskmods.heroes.mixin` + `src/main/resources/fiskheroes.mixins.json`
- **Scope:** Replace `49` legacy ASM `CT*` classes with SpongePowered Mixins for 1.20.1 (intangibility block/entity pass-through, size scaling hitboxes & camera eye height, wall-crawling orientation, custom player arm/biped pose hooks, speedster slow-motion/sound hooks).

### Workstream 7 — Side Modules (`bookapi`, `fisktag`, `gameboii`)
- **Owns:** `com.fiskmods.bookapi`, `com.fiskmods.fisktag`, `com.fiskmods.gameboii`
- **Scope:** In-game comic/guide books (`15` book JSONs), FiskTag laser-tag arena mini-game, Gameboii + Batfish mini-game.
