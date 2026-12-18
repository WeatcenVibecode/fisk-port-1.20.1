# План доработки и паритета Fisk's Superheroes (1.7.10 -> Forge 1.20.1)

Репозиторий: `https://github.com/WeatcenVibecode/fisk-port-1.20.1.git`
Эталон оригинала: `legacy-src/FiskHeroes-1.7.10-2.4.0.jar`

## Ограничения и правила проекта
- **Совместимость с OptiFine 1.20.1**: **никогда** не использовать `ResourceLocation.fromNamespaceAndPath(...)` — только `new ResourceLocation(ns, path)`.
  - [x] Очистить 20 существующих вызовов `ResourceLocation.fromNamespaceAndPath(...)` в `src/test/java/com/fiskmods/heroes/modifier/CombatModifiersTest.java` (в `src/main/java` нарушений нет). *(Итерация 1)*
- **Изоляция Mixin**: **не размещать** обычные (не-`@Mixin`) классы-хелперы в пакете `com.fiskmods.heroes.mixin.*`.
- **Сборка и проверка**: JDK 17 (`JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64`), `./gradlew test build -Dorg.gradle.jvmargs=-Xmx4G`, при необходимости `./gradlew runServer` / `runGameTestServer`, автотесты (`-Dfiskheroes.autotest=true` для скриншотов в `run/screenshots/`).

---

## Приоритет 0 — Известные критические проблемы (Priority Known Issues)
- [x] **P0.1 — Rhino в `runClient` (`build.gradle`)**: добавить `minecraftLibrary 'org.mozilla:rhino:1.7.15'` в `dependencies`, чтобы на ПК не падал `./gradlew runClient` с `NoClassDefFoundError: org/mozilla/javascript/Scriptable`. *(Итерация 1)*
- [x] **P0.2 — Закрытая маска Iron Man (`fiskheroes:opening_mask`)**: исправить рендер в `HeroEffectsRenderer.java` и `HeroArmorLayer.java` (реализован `renderOpeningMaskEffect` по байткоду `HeroEffectOpeningMask` 1.7.10, порядок поворотов `ZYX`, инициализация поз Tabula в `renderTabulaEffect`, извлечён `textures/stitchers/mk46_helmet.json` + поддержка `STITCH` и строковых `.tx.json` в `DynamicTxTextureManager`, а также виртуальное наследование функций в `RenderScriptEngine` для `hasFoldingHelmet`). *(Итерация 1)*
- [x] **P0.3 — Поломка брони Iron Man Mark 50 и Mark 85 после коммита `7c7d7d0`**: исправлен цикл `AIM` / `canAim` / `aiming_timer` / `aimed_timer`, защита `MASK_TOGGLE` до трансформации нанитов (`hasProperty("MASK_TOGGLE")`), сброс полёта при детрансформации, `HeroKeyBindPacket` snapshot активных модификаторов для слота 2 (`BLADE`/`SHIELD`), порядок поворотов `ZYX` и рендер `boundLines` для краб-пушек MK50. *(Итерация 1)*
- [x] **P0.4 — `Sentry Mode` показывает скин Alex вместо брони Iron Man (`SentryRenderer.java`, `SentryEntity.java`, `FiskHeroesMod.java`)**: экипировка брони героя на `SentryEntity` (без дропа при смерти, с активными нанитами для MK50/MK85), подключён `HeroArmorLayer` к `SentryRenderer`, прозрачный скин `empty_armor.png`, масштаб `0.9375f`. *(Итерация 1)*
- [x] **P0.5 — Снаряды репульсора Iron Man отображаются как неправильные синие шары (`EnergyProjectileEntity.java`, `EnergyProjectileRenderer.java`, `SentryEntity.java`)**: задан тёпло-золотой цвет `0xFFC462` по умолчанию для `Kind.REPULSOR`, частицы `END_ROD`, вытянутый трёхслойный светящийся луч вместо синего куба. *(Итерация 1)*
- [x] **P0.6 — Mysterio: 2 из 3 способностей не работают и криво отображается плащ (`mysterio.js`, `drone_illusions.json`, `EnergyProjectionModifier.java`, `SpellcastingModifier.java`, `ClientSpellMenuHandler.java`, `SpellCastPacket.java`, `HeroHudOverlay.java`, `MeshDefinition.java`, `HeroEffectsRenderer.java`)**: *(Итерация 1)*
  - Способность 2 (`AIM` + `ENERGY_PROJECTION` на слоте 2): цикл прицеливания (`time_since_damaged`, `aimed_timer >= 1`), автоматическая активация `energy_projection` и 3D-рендер зелёного луча `0x66FF47`.
  - Способность 3 (`SPELL_MENU` / `fiskheroes:spellcasting` — `drones` `dwasdsa`, `duplication` `ddaas`, `blindness` `ssda`): клиентский ввод WASD (`ClientSpellMenuHandler`), HUD меню заклинаний и кулдаунов (`HeroHudOverlay`), пакет `SpellCastPacket`, улучшенные эффекты дронов, дубликатов и ослепления.
  - Плащ: ширина `width = 16` (по умолчанию `10`), точные UV 64x32, двусторонний рендер, единицы сетки в метрах, рендер светящегося слоя `cape_lights`.

---

## Приоритет 1 — Оставшиеся непортированные модификаторы (`StubModifier` в `ModifierRegistry`)
- [x] `fiskheroes:metal_skin` (`iron_man`, `iron_man_mk50`, `iron_man_mk85`, `colossus_xmen`, `citizen_steel`, `savitar`) *(Итерация 2 — `MetalSkinModifier`, нагрев/охлаждение в воде/воздухе, `HEAT_TRANSFER`)*
- [x] `fiskheroes:potion_immunity` (`deadpool_xmen`, `black_panther`, `martian_manhunter`, `martian_manhunter_comics`, спидстеры, `spider_man*`, `citizen_steel`, `captain_america`) *(Итерация 2 — `PotionImmunityModifier`)*
- [x] `fiskheroes:damage_bonus` (`killer_frost`) *(Итерация 2 — `DamageBonusModifier`, исходящий урон + расход зарядов)*
- [x] `fiskheroes:damage_weakness` (`killer_frost`, `shazam_dceu`, `firestorm`, `firestorm_jax`) *(Итерация 2 — `DamageWeaknessModifier` + поддержка `ETERNIUM`)*
- [x] `fiskheroes:fire_weakness` (`martian_manhunter`, `martian_manhunter_comics`) *(Итерация 2 — `FireWeaknessModifier`, радиус огня + 2x урон)*
- [x] `fiskheroes:eternium_weakness` (`shazam_dceu`) *(Итерация 2 — `EterniumWeaknessModifier`, блоки/предметы этерния)*
- [x] `fiskheroes:energy_manipulation` (`rupture`) *(Итерация 2 — `EnergyManipulationModifier`, заряд косы + дальний/ближний разряд)*
- [x] `fiskheroes:thorns` (`senor_cactus`) *(Итерация 2 — `ThornsModifier` с защитой от рекурсии)*
- [x] `fiskheroes:cactus_recruitment` (`senor_cactus`) *(Итерация 2 — `CactusRecruitmentModifier`, призыв миньона-кактуса)*
- [x] Проверить и довести до паритета с 1.7.10 модификаторы движения (`web_swinging`, `web_zip`, `wall_crawling`, `leaping`, `size_manipulation`, `intangibility`, `teleportation`, `slow_motion`, `frost_walking`) и их регистрацию. *(Итерация 3 — сброс scale/состояний в `HeroEventHandler`, фикс серверного `WallCrawlingModifier` и `LeapingModifier.isUpwardJump` по `deltaY`, частицы паутины `WebSwinging`/`WebZip`)*

---

## Приоритет 2 — Подсистемы рендера, анимаций, HUD и автотестов
- [x] Довести до паритета все 14 типов эффектов в `HeroEffectsRenderer.java` (`opening_mask`, `ears`, `antennae`, `shield`, `cape`, `wings`, `wingsuit`, `booster`, `lines`, `model`, `overlay`, `glowerlay`, `arm_overlay`, `chest`, `metal_heat`, `vibration`). *(Итерация 3 — поддержаны все 16 типов в `RenderScriptObjects` и `HeroEffectsRenderer`, добавлены юнит-тесты draw-call)*
- [x] Проверить все 25 `.tx.json` динамических текстур в `DynamicTxTextureManager.java` (`XOR`, `OR`, `STITCH`, `HUE`, перезагрузка ресурсов). *(Итерация 3 — все 25 `.tx.json` и 210+ ссылок на PNG/stitcher проверены автотестом)*
- [x] Проверить все 74 `.fsk` + 10 `.anim.json` анимаций (`HeroPoseEvaluator`, `HumanoidModelMixin`, полёт, ховер, пикирование, бочка, приземление, прицеливание). *(Итерация 3 — убрано двойное применение `.fsk` в `HeroArmorLayer`, синхронизированы слои `PlayerModel`, проверена загрузка всех 84+ анимаций)*
- [x] Проверить 3D-лучи (`bindBeam` для `charged_beam`, `energy_projection`, `heat_vision`, `repulsor_blast`), трейлы (`BeamTrailRenderer`), шейдеры (`FiskShaders`) и HUD-круги/шкалы (`HeroHudRenderer`). *(Итерация 3 — добавлены 7 текстур `textures/gui/bars/*.png` и центрированный `blit` в `HeroHudRenderer`, проверены `FiskShaders`)*
- [x] Добавить Forge GameTests и/или режим `-Dfiskheroes.autotest=true` со скриншотами в `run/screenshots/` для автоматической проверки костюмов и способностей. *(Итерация 2 — `ClientAutotestHarness`, плоский мир + 10 скриншотов P0.2–P0.6 + `autotest_summary.txt` + автовыход)*

---

## Приоритет 3 — Чеклист всех 67 костюмов по группам

### Группа 1 — Iron Man и Нанотехнологии (3 костюма)
- [ ] `iron_man` (T7 | `iron_man_armor` | маска `opening_mask`, `suit_open_timer`, `repulsor_blast`, `sentry_mode`, бустеры, варианты mk45/mk46/mk47)
- [ ] `iron_man_mk50` (T8 | `mk50_nanites` | наниты `.tx.json`, `crabCannon`/`energy_bolt`, `blade`, `shield`, бустеры, `metal_heat`)
- [ ] `iron_man_mk85` (T8 | `mk85_nanites` | наниты `.tx.json`, `backpack` + `charged_beam`, `blade`, `shield`, бустеры, `metal_heat`)

### Группа 2 — Мистика и Иллюзии (2 костюма)
- [ ] `mysterio` (T3 | `drone_illusions` | `charged_beam`, `aim`+`energy_projection`, `spellcasting` (`drones`/`duplication`/`blindness`), глифы, дым, плащ `width=16` + `cape_lights`, маска/воротник `.tx.json`)
- [ ] `doctor_strange` (T2 | `cloak_of_levitation`, `eldritch_magic` | плащ левитации, `spellcasting` (`whip`/`atmospheric`/`earth_swallowing`/`duplication`), мандалы `lines`, щиты)

### Группа 3 — Пауки и Щупальца (6 костюмов)
- [ ] `spider_man` (T7 | `spider_physiology`, `web_shooters`, `web_wings` | `web_swinging`, `web_zip`, `wall_crawling`, `web_wings`, `slow_motion`, 9 вариантов рендера)
- [ ] `spider_man_ps4` (T7 | `spider_physiology`, `web_shooters_ps4`)
- [ ] `spider_man_raimi` (T7 | `spider_physiology`, `web_shooters_organic`)
- [ ] `spider_man_webb` (T7 | `spider_physiology`, `web_shooters_webb`)
- [ ] `spodermen` (T1 | базовый костюм и рендер)
- [ ] `doctor_octopus` (T2 | `mechanical_smart_arms` | 4 механических щупальца `tentacles`, захват/удар/передвижение, модели `.tbl`)

### Группа 4 — Спидстеры (11 костюмов)
- [ ] `the_flash` (T5 | `speed_force` | `super_speed`, уровни скорости `[` / `]`, `slow_motion`, молнии, `vibration`, 7 вариантов)
- [ ] `the_flash_hunter` (T4 | `speed_force`)
- [ ] `the_flash_jay` (T5 | `speed_force` | шлем `.tbl`)
- [ ] `kid_flash` (T4 | `speed_force`)
- [ ] `reverse_flash` (T5 | `speed_force` | `vibration`, красные молнии, `speed_disintegration`)
- [ ] `zoom` (T5 | `speed_force` | синие молнии, 3 варианта)
- [ ] `savitar` (T7 | `speed_force`, `savitar_armor` | `blade`, `metal_skin`, RGB `.tx.json` подсветка, 2 варианта)
- [ ] `godspeed_comics` (T5 | `speed_force`)
- [ ] `august_heart_comics` (T4 | `speed_force`)
- [ ] `the_rival` (T5 | `speed_force`)
- [ ] `trajectory` (T3 | `velocity_nine`)

### Группа 5 — Изменение размера и Тяжеловесы/Металл (8 костюмов)
- [ ] `ant_man` (T4 | `pym_particles` | `size_manipulation`, хитбоксы и камера, `antennae`, шлем)
- [ ] `atom` (T6 | `atom_exosuit` | `size_manipulation`, `controlled_flight`, `energy_blast`, `atom_visor.tx.json`)
- [ ] `atom_smasher` (T6 | `radiokinesis`, `water_breathing` | гигантизм `size_manipulation`, `atom_smasher_mask.tx.json`)
- [ ] `citizen_steel` (T5 | `steel_transformation` | `transformation`, `metal_skin`, `potion_immunity`)
- [ ] `colossus_xmen` (T7 | `organic_steel` | `metal_skin`, `leaping`)
- [ ] `the_tick` (T8 | `near_invulnerability`, `leaping` | `antennae`)
- [ ] `crossbones` (T5 | `charged_punch`, `pain_resistance` | `crossbones_gauntlets.tx.json`, `charged_punch`)
- [ ] `black_panther` (T7 | `vibranium_weave_suit`, `heart_shaped_herbs` | кинетический взрыв, `ears`, когти, `potion_immunity`)

### Группа 6 — Космические, Фазировка и Полёт (9 костюмов)
- [ ] `vision` (T9 | `vibranium_physiology`, `mind_stone` | `intangibility`, `controlled_flight`, `charged_beam`, плащ)
- [ ] `martian_manhunter` (T8 | `martian_physiology` | `shape_shifting`, `intangibility`, `invisibility`, `heat_vision`, `controlled_flight`, `fire_weakness`)
- [ ] `martian_manhunter_comics` (T9 | `martian_physiology_comics` | `telekinesis`, `fire_weakness`)
- [ ] `shazam_dceu` (T9 | `divine_empowerment` | `lightning_cast`, `controlled_flight`, `eternium_weakness`, плащ)
- [ ] `anti_monitor` (T10 | `antimatter_physiology` | `size_manipulation`, `charged_beam`, `energy_projection`, `ground_smash`)
- [ ] `the_monitor` (T10 | `cosmic_physiology` | `teleportation`, `energy_projection`, `telekinesis`/`gravity_manipulation`, плащ)
- [ ] `harbinger` (T9 | `cosmic_empowerment` | `teleportation`, `energy_blast`, `controlled_flight`, `shield`)
- [ ] `spectre` (T10 | `spirit_physiology` | `intangibility`, `teleportation`, `invisibility`, плащ)
- [ ] `obsidian` (T5 | `umbrakinesis` | `shadowform`, `shadowdome`, `invisibility`, плащ)

### Группа 7 — Стихийные и Лучевые герои (9 костюмов)
- [ ] `firestorm` (T4 | `firestorm_matrix` | `fireball`, `flame_blast`, `controlled_flight`, `fire_immunity`, `damage_weakness`)
- [ ] `firestorm_jax` (T5 | `firestorm_matrix`)
- [ ] `killer_frost` (T3 | `cryogenic_physiology` | `cryo_charge`, `icicles`, `frost_walking`, `damage_bonus`, `damage_weakness`, 2 варианта)
- [ ] `black_lightning` (T6 | `electrokinesis` | `lightning_cast`, `energy_projection`, `hover`, `forcefield`)
- [ ] `black_manta_dceu` (T7 | `manta_armor` | `heat_vision`, `blade`, `water_breathing`, `black_manta_dceu_jetpack_lights.tx.json`)
- [ ] `geomancer` (T4 | `geokinesis` | `earthquake`, `ground_smash`)
- [ ] `rupture` (T3 | `energy_manipulation` | `energy_manipulation`, коса/оружие)
- [ ] `black_canary` (T3 | `canary_cry` | `sonic_waves`)
- [ ] `black_canary_dinah` (T4 | `canary_cry` | `sonic_waves`)

### Группа 8 — Крылатые, Щиты и Тактика (7 костюмов)
- [ ] `captain_america` (T6 | `super_soldier_serum`, `shield_throwing` | бросок щита `ThrownShieldEntity`, `equipment`, `potion_immunity`)
- [ ] `captain_america_sam` (T5 | `wakandan_flightpack`, `shield_throwing` | крылья `wings`, `controlled_flight`/`gliding`, щит)
- [ ] `falcon` (T4 | `exo7_flightpack` | крылья `wings`/`wingsuit`, `controlled_flight`, `gliding`, визор, пушки)
- [ ] `batman_dceu` (T6 | `batsuit` | `equipment`, крюк-кошка `GrapplingHookEntity`, `gliding`, плащ, `ears`)
- [ ] `guardian` (T5 | `retractable_shield` | складной щит `fiskheroes:shield`, шлем)
- [ ] `agent_liberty` (T4 | `retractable_blade` | выдвижной клинок `blade`)
- [ ] `senor_cactus` (T5 | `cactus_physiology` | `spike_burst`, `thorns`, `cactus_recruitment`)

### Группа 9 — Лучники, Наёмники и Стрелковое оружие (12 костюмов)
- [ ] `arrow` (T4 | `archery` | `CompoundBow`, `Quiver`, трюковые стрелы `TrickArrowEntity`, `arrow_catching`, капюшон)
- [ ] `green_arrow` (T5 | `archery`)
- [ ] `arsenal` (T3 | `archery`)
- [ ] `dark_archer` (T4 | `archery`, `smoke_bombs`)
- [ ] `prometheus` (T5 | `archery`, `throwing_stars`)
- [ ] `deadpool_xmen` (T5 | `healing_factor` | `equipment` катаны, `potion_immunity`)
- [ ] `deathstroke_dceu` (T6 | `bullet_immunity`, `enhanced_physiology`, `grenades` | `equipment`)
- [ ] `wild_dog` (T4 | `bullet_resistance` | `equipment`, `projectile_immunity`)
- [ ] `captain_cold` (T1 | `cold_resistance` | `ColdGun` + `equipment`)
- [ ] `heatwave` (T2 | `heat_resistance` | `HeatGun` + `equipment`)
- [ ] `chronos` (T5 | `ChronosRifle` + `equipment`, шлем)
- [ ] `rip_hunter` (T1 | `equipment` револьвер, плащ)
