# План доработки и паритета Fisk's Superheroes (1.7.10 -> Forge 1.20.1)

Репозиторий: `https://github.com/WeatcenVibecode/fisk-port-1.20.1.git`
Эталон оригинала: `legacy-src/FiskHeroes-1.7.10-2.4.0.jar`

## Ограничения и правила проекта
- **Совместимость с OptiFine 1.20.1**: **никогда** не использовать `ResourceLocation.fromNamespaceAndPath(...)` — только `new ResourceLocation(ns, path)`.
  - [x] Очистить 20 существующих вызовов `ResourceLocation.fromNamespaceAndPath(...)` в `src/test/java/com/fiskmods/heroes/modifier/CombatModifiersTest.java` (в `src/main/java` нарушений нет). *(Итерация 1)*
- **Изоляция Mixin**: **не размещать** обычные (не-`@Mixin`) классы-хелперы в пакете `com.fiskmods.heroes.mixin.*`.
- **Аддитивный рендер (`RenderType.eyes`)**: в 1.20.1 он смешивается как `(ONE, ONE)` и **игнорирует альфу вершин**; интенсивность свечения нужно запекать в цвет (см. `BeamTrailRenderer.scaleRgb`), иначе несколько слоёв всегда дают белый. Для полупрозрачности использовать `entityTranslucent[Emissive]`.
- **Проверка лучей на скриншотах**: смотреть **сбоку** (`Scenario.sideView` в `ClientAutotestHarness`), а не вдоль оси камеры — из-за спины/лица игрока луч сжимается в точку или заливает экран белым.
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

- [x] **P0.7 — 3 визуальных бага лучей из `VISUAL_REPORT.md` (итерация 3)** *(Итерация 4)*:
  - Белые «стены»/пятна (MK85 `autotest_07`, репульсор `autotest_03`): причина — (1) свечение луча рисовалось аддитивным `RenderType.eyes` с игнорируемой альфой, 4 слоя давали белый → `BeamTrailRenderer.computeBloomShells`/`scaleRgb`, ширина свечения ограничена `MAX_GLOW_BLOCKS`; (2) `AbstractBeamModifier.fireBeamTick` спавнил до 24 частиц `END_ROD` за тик вдоль всего луча → теперь только в точке попадания (`CombatHelper.spawnImpactParticles`); (3) снаряд репульсора (`EnergyProjectileRenderer`) — радиусы 0.02/0.045/0.075, слои не аддитивные, `END_ROD` только у летящего снаряда.
  - Луч Mysterio не виден (`autotest_09`): луч без `core` рисовался только свечением → добавлено тонированное тело луча; кадр снимался вдоль оси камеры, а у первого сценария могли теряться данные (`aiming`) → снимок сбоку, данные применяются повторно перед снимком.
  - Тест `BeamBloomTest` (толщина/яркость свечения всех `models/beams/*.json`).
  - Харнесс автотеста: `-Dfiskheroes.autotest.only=03,07` (фильтр сценариев), `-Dfiskheroes.autotest.suits=all` (все 67 героев спереди/сзади), боковая камера-стойка (`Scenario.sideView`), лог состояния героя перед каждым снимком, лимит времени растёт с числом сценариев, обход экрана onboarding в чистой папке `run/` (раньше харнесс висел до таймаута).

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

> **Итерация 4 — предварительный прогон:** `-Dfiskheroes.autotest=true -Dfiskheroes.autotest.suits=all` (134 снимка, спереди/сзади, поза покоя) прошёл за 3 мин в контейнере под `xvfb` + программным GL: `status=OK`, 0 исключений, 0 `MissingTexture`; все 67 костюмов отрисовываются с текстурами и плащами/шлемами. Это проверяет **только базовый рендер в покое** — способности (лучи, щиты, полёт и т. д.) и паритет с 1.7.10 не проверены, поэтому чекбоксы ниже **не отмечены**. Замечено визуально: `senor_cactus` — кольца сомбреро висели в воздухе над шляпой (**исправлено в итерации 4**: масштаб кубов Tabula `scale` не применялся к `ModelPart`, плюс `ModelPart.loadPose` сбрасывает масштаб → `TabulaModel.applyCubeScales` + восстановление в `resetPoses`; заодно поправлены ножны `deadpool_scabbard`/`prometheus_sheath` и шлем `mk46_helmet`, тест `TabulaScaleTest`); `anti_monitor` — белые кольца по бокам кистей в покое: это эффект `tubes` (модель `anti_monitor_tubes`, трубки на руках, `anti_monitor.js`), по коду штатный элемент костюма, дефектом не считается (при желании сверить форму с 1.7.10).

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

---

## Журнал сессий агентов
*(Отдельного журнала раньше не было: ход работ фиксировался пометками `*(Итерация N)*` у чекбоксов выше, в сообщениях коммитов, в `SYNC_STATUS.json` и в `VISUAL_REPORT.md`. Новые записи добавляются сюда, по-русски, в конец раздела. `SYNC_STATUS.json` и `VISUAL_REPORT.md` не трогаются без смены хода (`turn`).)*

### Сессия Claude — приёмка проекта, итерация 3 → 4 (код не менялся)
- **Дата / база:** 2026-12-18, `main` = `b28c81e` («Porting visual check report»). Запись сделана в ветке `claude/funny-bell-8b3snv`, в `main` ничего не пушилось.
- **Прочитано:** `PORTING_PLAN.md`, `VISUAL_REPORT.md`, `SYNC_STATUS.json`, `SWARM_ROADMAP.md`, `build.gradle`, `gradle.properties`, `settings.gradle`, вся история коммитов (28 коммитов до `b28c81e` включительно; единственная ветка на `origin` — `main`). Файлов-правил для агентов (`GEMINI.md`, `AGENTS.md`, `CLAUDE.md`, `README`) в репозитории нет; правила — раздел «Ограничения и правила проекта» выше.
- **Состояние на момент передачи (итерации 1–3 закрыты):**
  - P0 (6 пунктов) — закрыт; P1 (все `StubModifier`, 9 шт.) и движение — закрыт; P2 (рендер, `.tx.json`, `.fsk`, лучи/HUD, автотест-харнесс) — закрыт.
  - P3 — чеклист 67 костюмов по 9 группам: **выполнено 0 из 67** (все 67 пунктов `[ ]`).
  - `SYNC_STATUS.json`: `turn = remote_dev`, `iteration = 3` — очередь снова у удалённого разработчика (после `VISUAL_REPORT.md` от `b28c81e`).
  - Открытые визуальные баги из `VISUAL_REPORT.md` (Итерация 3), **в этой сессии не правились**: (1) MK85 `Repulsor Beams` — огромный белый полигон (`autotest_07`); (2) репульсор Iron Man слишком широкий и выбеленный (`autotest_03`; нужны тёпло-золотые `0xFFC462` / `0xFF9933`); (3) луч Mysterio не виден в `autotest_09` (проверить активацию и ракурс камеры).
- **Проверка сборки (JDK 17.0.21, Gradle 8.8 через wrapper, `./gradlew build -Dorg.gradle.jvmargs=-Xmx4G --no-daemon`):** `BUILD SUCCESSFUL` за 2 мин 26 с. 84 теста `PASSED`, 0 `FAILED`, 0 `SKIPPED`; `HeroPackLoadingTest`/`MovementModifiersTest` логируют «Loaded 67 heroes, 97 powers, 67 augments, 102 fabricator nodes (0 errors)». Собраны `build/libs/fiskheroes-2.4.0-1.20.1-core.jar` (8 471 620 Б) и `…-core-all.jar` (9 809 919 Б; `dist/` JAR — 9 809 917 Б, побайтово не равен из-за метаданных сборки). Предупреждения компилятора: `[removal]` для `new ResourceLocation(String[, String])` — это штатный стиль проекта (правило OptiFine), не ошибка.
- **Что НЕ проверено:** `runClient` / `-Dfiskheroes.autotest=true` (нужны дисплей и GPU; визуальную проверку делает локальная машина, см. `VISUAL_REPORT.md`), `runServer`, `runGameTestServer`. Визуальные баги выше поэтому подтверждены только по тексту отчёта, а не воспроизведены.
- **Нюансы окружения (облачный контейнер Claude Code):** в контейнере по умолчанию только JDK 21, а проект требует JDK 17 → поставлен `openjdk-17-jdk-headless` через `apt`, сборка запускается с `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64`. Первая попытка сборки падала на сети: прокси блокировал `maven.minecraftforge.net` и `repo.spongepowered.org` (HTTP 403), а Maven Central иногда отвечал 429 — после добавления хостов Forge/Sponge/Mojang в окружение и повтора сборка прошла. Это ограничение окружения, а не проекта.
- **Правила, которые соблюдаются дальше:** `new ResourceLocation(ns, path)` вместо `ResourceLocation.fromNamespaceAndPath` (проверено: 0 вхождений в `src/`); в `com.fiskmods.heroes.mixin.*` — только `@Mixin`-классы; сборка/проверка на JDK 17; коммиты — в рабочую ветку, не в `main`; после каждой итерации — отметка `*(Итерация N)*` у чекбоксов, обновление `dist/` JAR и `SYNC_STATUS.json` (передача хода `local_test`); `VISUAL_REPORT.md` пишет локальный тестировщик, а не агент.
- **Предлагаемый план итерации 4 (ждёт выбора пользователя):** (A) исправить три визуальных бага лучей и перегнать автотест; (B) начать P3 с Группы 1 (Iron Man/MK50/MK85) и Группы 2 (Mysterio/Doctor Strange) как с самых проработанных; (C) сначала расширить `-Dfiskheroes.autotest.suits` под группы P3, чтобы потом проверять костюмы пачками.

### Сессия Claude — итерация 4 (A: баги лучей; харнесс; P3-прогон)
- **Дата / база:** 2026-12-18, ветка `claude/funny-bell-8b3snv` (от `b28c81e`). В `main` ничего не пушилось и не мержилось.
- **Что сделано:** закрыт **P0.7** (3 визуальных бага из `VISUAL_REPORT.md`), подробности и причины — в пункте P0.7 выше; улучшен харнесс автотеста; выполнен предварительный прогон всех 67 костюмов (см. заметку в начале P3).
- **Главный вывод по багам:** «огромный белый луч» MK85 и «белый репульсор» — не толщина луча, а (1) аддитивный `RenderType.eyes` без учёта альфы, (2) облако `END_ROD`, которое сервер спавнил вдоль всего луча, (3) ракурс снимка вдоль оси луча. Баг 3 («луч Mysterio не виден») — комбинация ракурса «сзади/в упор» и потери данных первого сценария. Все три подтверждены и перепроверены **реальными скриншотами** (в контейнере запускается `runClient` под `xvfb-run` с `LIBGL_ALWAYS_SOFTWARE=1 MESA_GL_VERSION_OVERRIDE=4.5 MESA_GLSL_VERSION_OVERRIDE=450`, ~3.5 мин на прогон). Кадры 01–10 просмотрены: лучи тонкие и цветные (MK85 — бело-золотые, Mysterio — зелёные), снаряд репульсора золотистый, `latest.log` без `EvaluatorException`/`MissingTexture`.
- **Проверка:** `./gradlew build` — `BUILD SUCCESSFUL`, 90 тестов `PASSED` (+3 `BeamBloomTest`, +3 `TabulaScaleTest`), 0 `FAILED`. `dist/fiskheroes-2.4.0-1.20.1-core-all.jar` пересобран и обновлён; `SYNC_STATUS.json` → `turn: local_test`, `iteration: 4`.
- **Дополнительно в той же сессии:** исправлен масштаб кубов Tabula (`senor_cactus` сомбреро, ножны Deadpool/Prometheus, шлем MK46) — см. заметку в начале P3; `build.gradle`: `options.encoding = 'UTF-8'` для `JavaCompile` (под ASCII-локалью аннотационный процессор Mixin сыпал `unmappable character`).
- **Не сделано / риски:** `VISUAL_REPORT.md` не трогался (его пишет локальный тестировщик) — нужен повторный автотест на реальном GPU (`.\gradlew.bat runClient "-Dfiskheroes.autotest=true"`): здесь использовался программный GL, цвета/альфа на реальном драйвере могут отличаться. Остальные `RenderType.eyes(...)`-вызовы с «прозрачностью» через альфу (оверлеи `lights`, `HeroEffectsRenderer`) страдают той же особенностью (альфа игнорируется) — не исправлялись, кандидат на итерацию 5. P3 (способности и паритет по 67 костюмам) не начат, чекбоксы не отмечены.
- **Следующие шаги (итерация 5):** (1) по результату локального `VISUAL_REPORT.md`; (2) пройти Группы 1–2 P3 с проверкой способностей через автотест-сценарии; (3) аудит остальных `RenderType.eyes` с альфой.

### Сессия Claude — итерация 4б (проверка способностей всех героев, `-Dfiskheroes.autotest.abilities=all`)
- **Дата / база:** 2026-12-20, ветка `claude/funny-bell-8b3snv`. В `main` ничего не пушилось и не мержилось. `VISUAL_REPORT.md` не трогался.
- **Что сделано в харнессе:** режим `-Dfiskheroes.autotest.abilities=all|hero,...` — по сценарию на каждую привязку (слот) каждого героя: нажатие через `HeroKeyBindPacket.apply`, камера сбоку (маркер `ArmorStand`, теперь 4 блока от героя), 34 тика на «успокоение», кадр + лог состояния. Между сценариями удаляются сторожа и снаряды; **теперь перед каждым сценарием сбрасываются ВСЕ ключи данных героя** (раньше «Невидимость»/«Нематериальность» Марсианина и Vision утекали в следующие кадры).
- **Результат прогона (программный GL, `xvfb`, ~6 мин):** `status=OK`, **138 сценариев, 67 героев/костюмов**, 0 исключений в `run/*.log`, 0 `MissingTexture`. Все 138 кадров просмотрены глазами (монтажи по 12 кадров) + выборочно в полном размере (053, 066).
- **Лучи/эффекты, выглядящие правильно:** Mysterio (зелёный луч), Black Manta DCEU (розовый луч + глаза), Martian Manhunter comics (тепловое зрение), Harbinger/Anti-Monitor/The Monitor (энергопроекция), Vision (луч Mind Stone), Black Canary (звуковые волны), MK85 (три толстых бело-золотых луча — белая сердцевина по замыслу, цвет виден по краям), MK50/Agent Liberty/Killer Frost (клинки/лёд), Doctor Strange (щит и меню заклинаний), гигантский режим Ant-Man/Anti-Monitor (экран заполнен ногой — ожидаемо).
- **Исправлено:** (1) `en_us.json`: `Se\\u00f1or Cactus` показывалось в игре буквально (`Se\u00f1or Cactus`) — двойное экранирование; добавлен `LangFilesTest`, ловящий такое во всех lang-файлах. (2) HUD: для слотов `<= 0` (напр. «Aim») подпись была `[-1]`, теперь `[—]`. (3) Харнесс: сброс всех данных героя, ближняя камера (герои были слишком мелкими).
- **Проверка:** `./gradlew build` на JDK 17 — `BUILD SUCCESSFUL`, **92 теста `PASSED`** (на момент прогона; после щупалец — 96), 0 `FAILED`. `dist/fiskheroes-2.4.0-1.20.1-core-all.jar` пересобран (включает `AdditiveVertexConsumer`, `HeroKeyBindPacket.apply`, режим abilities, правки этой итерации).
- **Найдено, не исправлено (требует решения/реализации):**
  - ~~`doctor_octopus`: щупальца не рисуются~~ — **исправлено в той же сессии** (см. ниже): `HeroEffectsRenderer.renderTentacles` + `TentacleGeometry` (чистая геометрия, `TentacleGeometryTest`), `TentaclesModifier` пишет `fiskheroes:tentacle_extend_timer`, который читает скрипт рендера. Видны 4 щупальца с 16 сегментами и клешнёй (кадр `004_doctor_octopus_slot5_tentacles`). **Не сделано:** позы рывка/захвата/удара (jab/grab/strike) — клешня получает `grab`/`strike` в анимацию, но траектории щупалец при атаке не анимируются; физика (инерция, упор в землю) — приблизительная кривая Безье с покачиванием, а не оригинальная. Чекбокс `doctor_octopus` в P3 не отмечен до проверки на реальном GPU и в живой игре.
  - Слоты `-1` («Aim» у Captain Cold, Chronos, Deadpool, Deathstroke, Rip Hunter, Wild Dog) не привязаны ни к какой клавише на клиенте — прицелиться нельзя; нужна привязка (ПКМ?) — спорно, не менялось.
  - `killer_frost` «Charge Ice» — виден лишь тонкий голубой индикатор у ног, самого эффекта нет; `godspeed_comics` slow_motion — крупные облака частиц дыма (остатки частиц предыдущего сценария или speed-force) — оценить на реальном GPU/в живой игре.
  - Не проверяемо по статичному кадру: супер-скорость, замедление времени (slow-motion vision), паутинные способности Человека-паука (zip/swinging — нужна цель), телепорты Spectre/Monitor/Harbinger (игрок уходит из кадра), shape-shift Марсианина. Для них кадр показывает только отсутствие ошибок и HUD.
  - Без реального GPU нельзя оценить: корректность аддитивного смешивания (`RenderType.eyes`) на настоящем драйвере, OptiFine/шейдеры, производительность, реальную яркость лучей.
- **Следующие шаги:** локальный тестировщик берёт ветку `claude/funny-bell-8b3snv`, запускает `.\gradlew.bat runClient "-Dfiskheroes.autotest=true"` (кадры 03/07/09) и при желании `-Dfiskheroes.autotest.abilities=all` / `suits=all`, обновляет `VISUAL_REPORT.md`; затем — рендер щупалец Doctor Octopus и привязка слота `-1`.

- **Дополнение (щупальца Doctor Octopus):** по просьбе пользователя реализован клиентский рендер щупалец. База каждого щупальца берётся из `setTentacles([...])` скрипта (смещение/направление в пикселях, Y и Z переводятся в систему модели), цепочка строится кривой Безье с равными сегментами по `segmentLength` (1.8 px × 16), рост по `fiskheroes:tentacles_timer`, на конце — модель `ock_claw` с анимацией `ock_claw.fsk` (`TENTACLE`-прокси через `RenderEntityProxy.withTentacle`). Харнесс: для слотов jab/grab/strike у `doctor_octopus` щупальца предварительно развёрнуты. Сборка: 96 тестов `PASSED` (+`LangFilesTest`, +`TentacleGeometryTest`).

- **Дополнение 2 (эмиттеры частиц `bindParticles`):** при разборе «Killer Frost — Charge Ice не видно» выяснилось, что **клиентский рендер частиц из `models/particles/emitters/*.json` не был реализован вообще** (свойство `fiskheroes:particles` никто не читал; затронуты `killer_frost`, `firestorm`, `black_lightning`, `iron_man`, `mysterio`, `falcon`/`cap_falcon`, `atom`, `black_manta_dceu`, `harbinger` и др. — 13 рендереров). Добавлен `client/particle/ParticleEmitterEngine` (тик клиента): условия `condition`/`mirror` вычисляются Rhino-выражением (`ParticleExpressions`), позиция — от точки якоря части тела с учётом поворота корпуса (`ParticleEmitterMath`, `ParticleEmitterMathTest`), типы 1.7.10 отображены на ванильные (CRYO_SMOKE→снежинки, BLUE_FLAME→души-пламя, и т.д.). Кадр `001_killer_frost_slot1_charge_ice` теперь показывает снежинки. **Приближение:** позиция не учитывает поворот руки в анимации (только поворот корпуса); `lockFPYaw`, `impact_*` (их спавнит сервер) не обработаны. Сборка: 100 тестов `PASSED`.

- **Дополнение 3 (слот `-1` «Aim» — отдельная клавиша, по выбору пользователя):** добавлен переназначаемый `KeyMapping` `key.fiskheroes.aim` (`ClientKeyBindings.ABILITY_AIM`), **клавиша по умолчанию — `Y`** (в ванили 1.20.1 свободна: `X`/`C` — загрузка/сохранение хотбара, `F` — смена рук; в моде занято `Z V B R G`, `Right Shift`, `Left Alt`, `[ ]`). Клиент шлёт `HeroKeyBindPacket(ABILITY_SLOT, -1, pressed)` (сервер и так обрабатывал слот `-1`). Подписи в `en_us.json`/`ru_ru.json`; HUD показывает реальную клавишу (`[Y] Aim`) вместо `[—]`. **Попутно найден и исправлен баг:** `isHeldItemGun()` (скрипты `entity.getHeldItem().isGun()`) считал «оружием» только арбалет — поэтому у Deadpool/Deathstroke/Wild Dog/Falcon не включались ни прицел, ни `GUN_RELOAD`; теперь это арбалет, `BallisticGunItem` и `AbstractEnergyGunItem` (`LivingEntityBridge.isGunItem`, оба моста). Проверка: автотест выдаёт герою нужное оружие (`HELD_ITEMS`; у Doctor Strange — включён щит), у всех 9 героев со слотом `-1` (captain_cold, chronos, deadpool_xmen, deathstroke_dceu, doctor_strange, falcon, heatwave, rip_hunter, wild_dog) `aiming=true`, в кадрах поза прицеливания с оружием и `[Y] Aim` в HUD. Не проверено: стрельба после прицеливания (отдельные механики оружия).

- **Дополнение 4 (четыре оставшихся пункта по запросу пользователя «Да, исправляй»):**
  1. **Killer Frost «Charge Ice»** — причина: не рисовались частицы `killer_frost_ice` (см. дополнение 2). Теперь в кадре `…killer_frost_slot1_charge_ice` вокруг героя снежинки. Свечение рук (`overlay` по `cryo_charge`) видно только на руках в первом лице — в кадре со стороны не различимо. Тонкая полоска у ног — индикатор заряда, так и задумано.
  2. **`godspeed_comics` slow_motion — «облака частиц»:** причина не в способности, а в харнессе: дым `CAMPFIRE_COSY_SMOKE` землетрясения Geomancer (`EarthquakeModifier`) живёт ~15–20 с и попадал в кадры следующих героев. В `legacy-src` аналога нет (оригинал использует `EntityEarthquake`/`InteractionEarthquake` со своими эффектами; сверять размер облаков с оригиналом не стал — декомпилятора нет, только `javap`). Харнесс теперь сбрасывает частицы между сценариями; кадр Godspeed чистый. Сам дым Geomancer в игре остаётся как есть (не проверен на соответствие оригиналу).
  3. **HUD Mysterio — дубль `[V] Energy Projection`:** в `mysterio.js` (как и в оригинале 1.7.10) на слоте 2 два кейбинда `AIM` и `ENERGY_PROJECTION` с одинаковой подписью. HUD теперь выводит одинаковые строки один раз (`HeroHudOverlay.dedupeLines`, `HeroHudLinesTest`).
  4. **Щупальца Doctor Octopus — атаки:** оригинал (`legacy-src`, `EntityTentacle`, 29 КБ байткода: по сущности на каждое щупальце, якоря/лазание, крюк, `STATE_CHARGE/LUNGE`) физику воспроизвести не удалось. **Сделано приближение, не точная копия:** сервер пишет `tentacle_jab_timer/_count`, `tentacle_strike_timer`, `tentacle_grab_timer` (`TentaclesModifier`); клиент (`HeroEffectsRenderer.renderTentacles`, `TentacleGeometry.buildReachChain/worldToModel`) тянет кончик щупальца к цели: jab — к точке попадания по прицелу (щупальца по очереди), grab — к захваченной сущности (щупальце №2), strike — замах (заряд) и выпад (щупальца 0 и 1); сегменты растягиваются на дальние цели. Кадры: `…slot2_tentacle_grab` (щупальце держит жителя), `…slot1_jab_extended`, `…slot3_strike_lunge`, `…slot3_tentacle_strike` (замах). Выбор щупалец под действия, траектории и скорости — мои, не оригинальные. Попутно: неустановленный `tentacle_grab_id` читался как сущность №0 (`getInt`→0) — теперь `-1` (`TentacleGrabIdTest`). Харнесс: цель-житель перед героем (hostile-мобы на peaceful исчезают).
- **Проверка:** `./gradlew build` JDK 17 — 104 теста `PASSED`; полный прогон `abilities=all` — 140 сценариев, `status=OK`, 0 исключений.

### Сессия Claude — этап 1 «точного порта»: референс оригинала 2.4.0 (код мода не менялся)
- **Источник истины:** `legacy-src/FiskHeroes-1.7.10-2.4.0.jar` (2424 `.class`, 5616 файлов, `mcmod.info`: `fiskheroes` 2.4.0, MC 1.7.10, автор FiskFille). Распакован в `_ref_fisk_1_7_10/extracted/`, декомпилирован Vineflower 1.10.1 (Maven Central) в `_ref_fisk_1_7_10/decompiled/` (1885 `.java`; 2 метода не восстановились: `FiskServerUtils.cycle`, `SaveHelper.toBytes`). Каталог `_ref_fisk_1_7_10/` добавлен в `.gitignore` — в коммиты не попадает. Имена Minecraft в декомпиле SRG (`func_*`/`field_*`).
- **Аудит ассетов:** текстур в оригинале 1652, в порте 1620; после сопоставления `blocks→block`, `items→item` **не подключено 482**: `models/tiles` (67), `items/arrows` (35), `items/bullets` (23), `items/muzzle` (20), `gui/nodes` (13), `gui/container` (12), `models/gameboii` (8), `models/bullets` (7), 94 текстуры `blocks`, 24 `icons` (огонь), `entity` (7: `beam`, `illusion_drone`(+lights), `shadow_dome`, `creetle`…), `environment` (4: Земля/Луна/Солнце), `particle` (3: `big_smoke`, `mysterio_smoke`, `particles`), `misc/scope`. Списки — в `_ref_fisk_1_7_10/audit_*.txt`. Звуковых `.ogg` в jar нет; из 318 JSON-событий звуков (`events/*/sounds`) в порте только 44.
- **Тиры:** оригинал (`Tier.getProtection`): `100 − (100 − 75)·1.3 / 1.3^тир` (правила `DAMAGE_REDUCTION_BASELINE=75`, `FACTOR=1.3`) — даёт точно таблицу 75.0/80.8/85.2/88.6/91.2/93.3/94.8/96.0/96.9/97.6 %. **В порте тировое снижение урона не реализовано** (броня — фиксированные очки `FiskArmorMaterial`); удвоение вдвое для огня/взрыва, `indirectMagic` — мимо, `ArmorAttribute.DAMAGE_REDUCTION` с апгрейдами — см. `SHHelper.getDamageMult`, `CommonSuitHandler`.
- **Свойства рендера, которые скрипты оригинала привязывают, но порт не рисует:** `equipped_item` (14 героев), `equipment_wheel` (5), `livery` (1), `bindCloud` (7: `shadow_smoke`, `telekinesis`, `telekinesis_chain`, `breach`). Частицы (`bindParticles`, 16) и щупальца реализованы в итерации 4 приближённо — подлежат сверке с декомпилом (`EffectTentacles`, `EntityTentacle`, `RenderPropParticles`).
- **Следующее:** этап 2 — `Tier` по формуле оригинала + `DAMAGE_REDUCTION` в `LivingHurtEvent`; этап 3 — сверка рендер-фундамента с `client/render/effect/*`, `client/render/hero/property/*`, `client/hud/*`, `client/particle/*`.

### Сессия Claude — этап 2 «точного порта»: тировая защита (по оригиналу 2.4.0)
- **Источники в `_ref_fisk_1_7_10/decompiled/`:** `common/hero/Tier.java` (`getProtection`), `common/config/Rule.java` (`DAMAGE_REDUCTION_BASELINE=75`, `FACTOR=1.3`), `common/util/SHHelper.getDamageMult`, `common/entity/attribute/{SHAttributes,ArmorAttribute,AttributeProfile}` (`getArmorProtection`, уровни аугментов `1 − (1 − d)/(1 + 0.1·L)`), `common/event/hero/CommonSuitHandler.onLivingHurt`, `ModifierFireWeakness.damageReduction`, `ItemHeroArmor.getProperties` и `ModItems.MATERIAL_SUPERHERO` (ванильных очков брони у костюмов нет: `new int[4]`, поглощение 0).
- **Реализовано:** `TierProtection` (формула, аугменты, множитель по типу урона: огонь/лава ×0.5, «обходящий броню» урон не снижается, кроме `indirect_magic`), хук `IHeroModifier.modifyDamageReduction`, применение в `HeroEventHandler.onLivingHurt` после `modifyIncomingDamage` (порядок как в оригинале). `FireWeaknessModifier` теперь делит защиту пополам для огня (как оригинал) вместо ×2 урона. `FiskArmorMaterial` — защита, прочность-стойкость и сопротивление отбрасыванию 0 (раньше 3/6/8/3 + toughness 2 + 0.1 давали вторую, ванильную защиту поверх тировой).
- **Проверка:** `TierProtectionTest` (таблица 75.0…97.6 %, границы тиров, аугменты); в игре (`abilities`-харнесс, строка `TIERCHECK`): 10 урона `cactus` дают у Iron Man T7 0.52, Mk85 T8 0.40, Spectre/Anti-Monitor T10 0.24, Vision T9 0.31 — совпадает с таблицей. `generic`-урон не снижается (в 1.7.10 он тоже «обходил броню»).
- **Не сделано:** уровни аугментов `DAMAGE_REDUCTION` не подключены (Suit Augmentor не хранит уровни в предметах — нужен отдельный этап), правило `DURABILITY_SCALED_PROT`, правила `DAMAGE_REDUCTION_*` как настраиваемые (константы), смена тира через `tierOverride` проверена только кодом (`resolveTier`).

### Сессия Claude — этап 4 «точного порта»: `controlled_flight` (Iron Man) по оригиналу 2.4.0
- **Источники в `_ref_fisk_1_7_10/decompiled/`:** `common/hero/modifier/ModifierControlledFlight.java` (`onUpdate`, `moveEntityWithHeading`, `handleHovering`, `handleBoost`), `ToggleInput.java`, `ToggleInputJump.java`, `common/hero/power/prop/BarrelRoll.java`, `Collision.java`, `util/SHHelper.doFlightCollision`, `asm/ASMHooks.getEntityAcceleration`, `client/animation/fsk/BodyAnimation.java`, `client/model/ModelHelper.rotateCorpse`.
- **Что сделано (движение):**
  - `LivingEntityFlightMixin` перехватывает `LivingEntity.travel` (аналог ASM-хука `moveEntityWithHeading`); математика hover/boost/бочки/пикирования вынесена в чистый `FlightPhysics` (формулы 1:1: `0.96`/`0.9` drag, `0.99/0.98`, перенаправление импульса по взгляду ×0.1, бочка `sin(t·π)`, пикирование `1+0.0989·diveSpeedRetention`).
  - В 1.20 игрок двигается сам клиент, поэтому движение считает локальный клиент; сервер получает `ControlledFlightPacket` (SET_FLYING, DIVE, ROLL, IMPACT) и валидирует. Урон от столкновения (`doFlightCollision`: стена `(vel−newVel)·10−3`, сущности `newVel·5−2`, `IMPACT_DAMAGE`, `knockback`, `stopFlying`) считает сервер по числам клиента; значения ограничены.
  - Клиентский ввод (`ControlledFlightClient`): двойной пробел в воздухе включает/выключает полёт, Shift/земля/пассажир выключают; двойной A/D при спринте-ускорении — бочка; без зажатого спринта в полёте спринт сбрасывается; выключение полёта во время ускорения запускает пикирование (`flight_diving`).
  - Сервер (`ControlledFlightServer.tick`): таймеры `flight_timer` (10 т.), `flight_boost_timer` (8 т.), сброс `fallDistance` по правилам оригинала, автоокончание пикирования, звуки `ENABLE/BOOST/ROLL/DIVE/IMPACT_*` из `soundEvents`, сброс счётчика «Flying is not enabled» через accessor-миксин `ServerGamePacketListenerAccess`. Старый «креативный» `FlightModifier` оставлен только для `flight/hover/propelled_flight`.
  - Конфиг читается из JSON как в оригинале (`speed`, `boostSpeed`, `canBoost`, `barrelRoll`/`canRoll`, `diveSpeedRetention`, `collision`, `knockback`); дефолт отсутствующего `collision` = `Collision.GLIDING` (всё включено).
- **Что сделано (рендер):** клиент рисовал `.fsk`-позы костей, но игнорировал `out "rotate"/"translate"/"pivot"` (поворот всего тела) — без них нет горизонтальной позы ускорения и бочки. Добавлены упорядоченные `BodyOp` в `FskEvalContext` и `BodyTransformHook` (вызывается миксином после `setupRotations`, как `rotateCorpse` в оригинале); в контекст добавлены `lookY` и `ticks`.
- **Проверка:** `./gradlew build` (JDK 17) — 122 теста зелёные (`FlightPhysicsTest`, `BodyTransformHookTest`). В игре — сценарий `-Dfiskheroes.autotest.flight=iron_man` (скрипт ввода `FlightAutotestScript`, строки `FLIGHT t=…` в логе): взлёт двойным пробелом (t≈18), зависание с покачиванием, ход вперёд ≈0.95 бл/тик, ускорение до ≈4.8 бл/тик (теор. предел `0.99·0.25/(1−0.9504)`), бочка сдвигает на −X на ≈23 бл. и затухает за 10 тиков, двойной пробел при ускорении даёт `diving=true` с замедленным затуханием скорости. Скриншоты `run/screenshots/flight_*.png` (горизонтальная поза, наклон при бочке).
- **Чек-лист визуальной проверки (на реальном GPU):** поза ускорения у Iron Man/Mk50/Mk85/Falcon/Cap Sam; бочка и пикирование (`FLIGHT_DIVE`, `falcon_dive_roll`); тряска камеры при старте ускорения; частицы `bindParticles` у ног.
- **Отличия от оригинала / не сделано:**
  - Гравитационный фактор (`WorldHelper.getGravityFactor` × карта гравитации) = 1; отдельная клавиша ускорения (Falcon, Cap Sam, Mysterio), `superheroLanding` (таймер/анимация), `fallCatch` (Doctor Strange), `propelled_flight` не портированы.
  - События анимации `FLIGHT_DIVE`/`FLIGHT_DIVE_ROLL` (`addAnimationEvent`) хранятся, но нигде не проигрываются; `out`-директивы от первого лица (`firstPerson`) не применяются; камера-шейк `addCameraShake` не проверялся.
  - Антикик не проверен на выделенном сервере (в одиночной игре проверка пола у хоста не срабатывает); проверка «moved too quickly» выше ≈10 бл/тик не обходится.
  - Сервер оценивает вертикальную скорость по смещению позиции (в оригинале — `motionY`), поэтому порог сброса `fallDistance` при крутом пикировании приблизительный.
  - Звуки не проверялись (в контейнере нет аудиоустройства).

### Сессия Claude — визуальный автотест на `main` (`91d676a`) и доработки по диалогу из Antigravity
- **Визуальный набор** `-Dfiskheroes.autotest.visual=true` (26 сценариев, 54 кадра) — описание и покрытие структуры оригинала в `VISUAL_AUTOTEST.md`.
- **Пламя ускорителей** (`fiskheroes:booster`): рисовалось крошечным лучом, иконок `textures/icons/*` в порте не было. Портирован `HeroEffectBooster` + `SHRenderHooks.renderFire` (два анимированных слоя), добавлены 24 файла иконок.
- **`curve()` в `.fsk`**: был smoothstep, в оригинале (`FskMath.curve`) синусоидальный — исправлено (влияет на все анимации).
- **Щупальца**: удар/укол/граб выбирают одно случайное щупальце (`KeyPressTentacleJab`); цепляние за блоки и лазание только в режиме `TENTACLE_LIFT` (двойной пробел, `TentacleLiftClient`); прежнее автоматическое лазание убрано.
- **Краб-пушка**: толщина ячеек 0.014 → 0.0005, швы между сегментами пропали.
- **Проверка:** `./gradlew build` (JDK 17) — 123 теста; визуальный набор `status=OK`. Без реального GPU и звука; режим подъёма (лазание) проверен только по позе щупалец, не управлением в игре.

### Сессия Claude — визуал по кадрам оригинала (ветка `main`)
- **Лучи:** портированы `BeamRendererLaser`/`BeamRendererLightning` 1:1 (16 слоёв свечения, пульс, вращение, ломаные молнии) — `LegacyBeamRenderer`; старая упрощённая отрисовка удалена. Нужен шейдер без отсечения `alpha < 0.1` (используется eyes с блендингом `SRC_ALPHA, ONE`). Линии эффектов (`HeroEffectLines`) рисуются тем же рендером с шириной в 16 раз меньше.
- **Заряженный луч** переведён на цикл `ModifierChargedBeam`: заряд держится при стрельбе, спадает за `cooldownTime`, повторный выстрел только с нуля; отрисовка по `beam_shooting_timer` (плавное появление и затухание). Конструкция на спине MK85 поэтому убирается плавно.
- **Первое лицо:** применяются `out "firstPerson"` директивы из `.fsk` (прицеливание), самодельный наклон руки удалён.
- **Щупальца:** головы с инерцией `EntityTentacle` (`v = v·0.4 + Δ·0.2`, удар задаёт скорость), видны от первого лица.
- **Плащ:** `Cape.tick` и изгиб из `CapeRenderHandler`; порт раньше брал `deltaMovement` вместо смещения.
- **Полёт:** `superheroLanding`, `fallCatch` и клавиша ускорения заработали после исправления `motionY` на сервере и ключей `prev_*`.
- **Проверка:** `./gradlew build` (JDK 17), визуальный набор 31 сценарий `status=OK`. Без GPU и звука; плавность движения по кадрам не оценивается.

### Сессия Claude — сверка всего кода с оригиналом 2.4.0 (ветка `main`)
Сверял по `_ref_fisk_1_7_10/`; скрипты рендереров героев и `.fsk`-анимации порта совпадают с оригиналом (различия только в переводах строк) — расхождения были в Java.

**Исправлено:**
- **`.fsk`:** `%`, `e`, `if == 1.0`, `curve` без обрезки, `animate` вне окна = 0, недостающие функции.
- **Переменные и таймеры** (`AnimationVars`): levitate, intangibility, punchmode, wing_animation, gliding, web_rappel, web_aim, mask_open, aiming; длительности клинка/щита/щупалец; незаданные переменные берут значения по умолчанию оригинала (из-за `utility_belt_type = 0` вместо −1 не работали паутинный подвес и планирование).
- **Атрибуты:** порядок операций, урон падения и прыжок, урон оружием и кулаком, натяжение лука, базовая скорость и скорость спидстеров, FOV.
- **Планирование:** движение `ModifierGliding` 1:1, управление прыжком, поза, поворот тела, жёсткий плащ (`rigid`), опущенная камера и уменьшенный хитбокс (также при ускорении в полёте).
- **Позы:** кастомная анимация играет только при ненулевых данных (раньше `flight_lean` гасил руки и ноги у быстро движущихся); кости возвращаются на место каждый кадр (иначе при парении уплывали ноги); частицы следуют за повёрнутым телом.
- **Клавиши и пояс:** пояс открывается по отпусканию, листается колесом, применяется ПКМ; маска, теневая форма и щупальца не переключаются на середине перехода; веб-зип только с пустой рукой; кольцо шипов — 72 штуки, нужно 12 единиц голода; сброс облика только из чужого облика; телепорт с задержкой 6 тиков.
- **Методы скриптов:** `isInvulnerable`, `isBlocking`, `isSkinShown`, `motionInterpolated`.

**Осталось (не портировано или упрощено):**
- режим дозорного: костюм не раскрывается (`suit_open_timer` не ведётся);
- FiskTag: рендереры оружия из `renderers/fisktag/` не загружаются, нет части методов (`team`, `bindOverlay`, `createLineEffect`, `setHSB`, `generateMirror` и др.);
- события анимаций `addAnimationEvent`: проигрываются только `FLIGHT_DIVE`/`ROLL` и без своего таймера; взмахи на паутине, выстрелы паутиной, лазание по потолку не анимируются;
- `equipped_item`, `equipment_wheel`, `livery`, `spellcasting` (детали), `bindCloud`, гравитационный фактор, уровни аугментов, влияние температуры на скорость спидстеров, опускание камеры при лазании по стенам.

**Проверка:** `./gradlew build` (JDK 17) — тесты зелёные; визуальный набор 33 сценария `status=OK`; кадры сверены с предыдущим прогоном. Без GPU и звука; управление клавишами в живой игре и кадр-в-кадр с 1.7.10 не проверялись.

### Сессия Claude — паутина, события анимаций, лазание по потолку (ветка `main`)
- **Паутина:** портированы `EntityWebRope`/`RenderWebRope` (выстрел, натяжение, качание, отпускание, подтяжка веб-зипом, спуск/подъём), таймеры и камера при качании. Старый веб-зип на частицах удалён.
- **События анимаций** (`addAnimationEvent`): выстрелы паутиной, взмахи, прыжок-кувырок после раскачки; у каждого события свой таймер и приоритет.
- **Потолок:** лазание по потолку (присесть под блоком, спрыгнуть — прыжком), перевёрнутые поза, камера и хитбокс.
- **Управление, как в оригинале:** ПКМ пустой рукой — паутина, ЛКМ — отпустить, Shift — спуск, колесо — длина.
- **Вертикальное лазание по стенам** в порте не из оригинала (добавлено раньше), пока оставлено.
- **Проверка:** `./gradlew build` (JDK 17) — 130 тестов; визуальный набор 38 сценариев `status=OK` (5 новых `web_*`). Трюк при скорости > √2 бл/тик автотестом не вызывался. Сценарий `flight_landing` зависит от тайминга: в одном из прогонов посадка не сработала.

### Сессия Claude — режим дозорного (ветка `main`)
- Костюм раскрывается (`suit_open_timer`, 5 тиков, сначала закрывается маска), игрок выходит из него, оставляя дозорного в своей броне (`EntityIronMan`), и может забраться обратно сзади. ПКМ по дозорному открывает/закрывает, Shift+ПКМ — взлёт/посадка.
- Как в оригинале: убитый дозорный уносит костюм с собой (броня не выпадает).
- **Исправлено:** в `.tx.json` целое значение 1 (`suit_open_timer`) принималось за долю 1.0 и давало кадр полностью открытого костюма.
- **Проверка:** `./gradlew build` (JDK 17) — 130 тестов; сценарий `sentry_iron_man_3p` (открытие, выход, повторное открытие, вход). Бой дозорного и полёт вслед за хозяином в игре не проверялись.

### Сессия Claude — оружие FiskTag (ветка `main`)
- **Рендереры** `renderers/fisktag/weapons/*.js` загружаются и выполняются: Tabula-модели, `.fsk`-анимации оружия и рук, командные текстуры и свечение, линии зарядки, трансформации всех видов (`RenderItemFTWeapon`: от первого и третьего лица, инвентарь, земля, рамка).
- **HUD:** раздвигающийся прицел (разброс, перезарядка), оптика с увеличением, отдача и тряска камеры.
- **Выстрел:** трассер летит из дула со скоростью и хвостом снаряда (`FTLaserProjectileRenderer`); два пистолета во второй пустой руке.
- **Свечение** оружия рисуется альфа-смешиванием, как `TexturePair.renderLights`: у `rifle_lights.png` прозрачные пиксели белые, аддитивный слой заливал винтовку белым.
- **Не портировано:** зарядка `CHARGED`/`PRECHARGED` (в порте выстрел мгновенный), снижение чувствительности мыши в оптике. Прицеливание без костюма работает только в активном матче (в оригинале оно тоже ведётся правилами матча).
- **Проверка:** `./gradlew build` (JDK 17) — 131 тест; новые сценарии `weapon_*` автотеста (11 стволов, оптика, выстрелы, инвентарь, земля).

### Сессия Claude — колесо экипировки (ветка `main`)
- Портирован `HudElementUtilityBelt`: колесо гаджетов при удержании клавиши пояса (цвет из `fiskheroes:equipment_wheel`), заряды и перезарядка, индикатор выбранного гаджета под прицелом. Добавлен `textures/gui/icons.png` из оригинала.
- **Исправлено:** число зарядов и время перезарядки гаджетов по умолчанию брались 1 и 100 тиков вместо значений `EquipmentType` (бэтаранги — 3 и 40, паутины — 6 и 100 и т. д.).
- **Проверка:** `./gradlew build` (JDK 17); сценарии `weapon_wheel_*` (Бэтмен, Человек-паук).

### Сессия Claude — оружие героев и `livery` (ветка `main`)
- Вместо плоских заглушек перенесены 3D-модели и рендереры 15 видов оружия (щит, катана, чокуто, скимитар, тонфа, посох бо, коса, пушки Холода и Теплового, пистолет Рипа, винтовка Хроноса, крюк-пистолет, Desert Eagle, Beretta 93R, составной лук): от первого и третьего лица, инвентарь, земля и рамка; пары, блок щитом, натяжение лука со стрелой, отдача и затвор пистолетов.
- **`livery`:** костюмы перекрашивают своё оружие (`fiskheroes:livery`). Щит в базовом моде перекрашивают только рендереры `captain_america_stealth`/`_canada`, героев для которых нет.
- В порте не было текстур `textures/models/*` этого оружия — скопированы из оригинала; также иконки колчана и лука.
- **Исправлено:** использование этого оружия вызывало взмах рукой (`sidedSuccess` → `consume`).
- **Не портировано:** дульная вспышка, молнии пушки Холода и эффекты косы, отдача камеры, значок сломанного лука. Пистолеты в порте стреляют без режима прицеливания (в оригинале — только при прицеливании).
- **Проверка:** `./gradlew build` (JDK 17) — 131 тест; сценарии `weapon_hero_*`, `weapon_use_*`, `weapon_fire_*`, `weapon_livery_*`.

### Сессия Claude — оружие в костюме и `equipped_item` (ветка `main`)
- **Хранение:** оружие лежит в нагруднике (NBT `Equipment`), новый костюм выдаётся с ним. Клавиша экипировки достаёт/убирает одно оружие, при нескольких открывает радиальное меню (`GuiEquipmentMenu`). Условия из скриптов (`Dual`) работают, в подсказке нагрудника список оружия.
- **`fiskheroes:equipped_item`:** убранное оружие рисуется на спине, поясе и ногах по рендерерам костюмов. Смещение `QUIVER` не применяется: колчан на спине в порте не рисуется.
- **Убрано:** клавиша экипировки в порте тратила выбранный гаджет — в оригинале такого нет.
- **Проверка:** `./gradlew build` (JDK 17) — 131 тест; сценарии `weapon_suit_*` (11 костюмов) и `weapon_menu_*`. Выбор в меню мышью живой клавишей не проверялся.

### Сессия Claude — руна Мистерио, фигуры и луч `LINE` (ветка `main`)
- **Фигуры (`fiskheroes:lines`):** как в оригинале `ShapeFormatCircles`/`ShapeFormatLines`: кольца вращаются и покачиваются, `progress` разворачивает фигуру из кольца, размер линии по умолчанию 0.5 (был 1.0).
- **Луч `LINE`:** не был реализован (получалось ноль слоёв), из-за этого не было видно мандал щита Доктора Стрэнджа и остального, что им рисуется.
- **Эффекты без привязки от первого лица:** смещение камеры из `RenderPlayerHand.renderFromQueue`; не рисуются, когда в руке предмет.
- **Отступление от оригинала:** руна Мистерио от первого лица уменьшена вдвое (`mysterio.js`) — по просьбе владельца, при исходном размере она закрывала большую часть экрана.
- **Проверка:** `./gradlew build` (JDK 17) — 131 тест; `vis_mysterio_charge*`, `vis_strange_shield_block_*`.

### Сессия Claude — звуки по оригиналу (ветка `main`)
- **Причина обрывов:** порт играл событие один раз с сервера и не читал `loop`, условия, затухания и скрипты `events/sounds/funcs/*.js` (скриптов в ресурсах порта не было вовсе).
- **Клиентский проигрыватель (`client/sound`):** порт `JsonSound` + `MovingSoundEvent`: наследование `parent`, условия старта и продолжения, выражения громкости и тона, `loop`, `delay`, `fadeIn`/`fadeOut`, скрипты, дальности из `heropack.json` `sounds.range`, позиция следует за игроком.
- **Срабатывания:** как в оригинале — клиент следит за синхронизированными данными (`SoundStateListeners`: полёт, щит, лучи, размер, спидстеры и др.); с сервера идут только события-действия (`SoundEventPacket`). Добавлены надевание костюма, шаги, приземление, удар.
- **Профили звуков:** `soundProfile` из `heropack.json` подменяет звуки (`addSoundOverrides`) — у спидстеров раньше бега и остановки не было слышно.
- **FiskTag:** выстрел играет свой звук вместо фейерверка. Удержание автоматов и заряд (`START`/`STOP`) не перенесены: в порте нет самой механики.
- **Проверка:** `./gradlew build` (JDK 17) — 131 тест; визуальный прогон с фиктивным аудиоустройством (`ALSOFT_DRIVERS=null`), в логе `SOUNDS` видно, что петли полёта, бега и паутины длятся всё действие. На слух не проверялось.

### Сессия Claude — Доктор Осьминог по оригиналу (ветка `main`)

- **Было:** клиентская имитация щупалец и мгновенные лучи на сервере. **Стало:** порт `EntityTentacle`, `ModifierTentacles`, `EffectTentacles` — четыре сущности-клешни, удар, захват, заряжаемый удар, крепление к блокам, выдвижение и убирание.
- **Управление:** двойной прыжок включает подъём на щупальцах (клиентская часть лежала в репозитории, но нигде не вызывалась), колесо меняет дистанцию захвата; при подъёме ноги почти не двигаются, под подвесом копать впятеро быстрее.
- **Урон:** перенесён `DAMAGE_DROPOFF` (действует и на паутину, бэтаранги): частые попадания слабее.
- **Проверка:** `./gradlew build` (JDK 17) — 124 теста (7 тестов старой имитации удалены); сценарии `ock_*` (клавиши, как у игрока), полный визуальный прогон — 107 скриншотов. Звуки видны в логе, на слух не проверялись; в мультиплеере не проверялось.

### Сессия Claude — снаряды по оригиналу (ветка `main`)

- **Причина:** порт запускал все снаряды одним классом со скоростью 1,65 блока за тик.
- **Репульсор:** это не сущность, а быстрый луч (`ProjectileRay`): 20 блоков за тик, дальность 48, хвост 3 тика. Новые `ShotRay`/`ShotRays`/`ShotRayPacket`, отрисовка `ShotEffects` лучом `models/beams/repulsor_blast.json` из руки. Беспилотный костюм стреляет им же.
- **Сгусток энергии, огненный шар, сосульки, шипы:** скорость, гравитация, время жизни, урон и отрисовка как у `EntityEnergyBolt`, `EntityFireBlast`, `EntityIcicle`, `EntityCactusSpike`; перенесены частицы огня и дыма и модель шипа. Сосульки тратят накопленный холод, шипы идут конусом (при прицеле) или кольцом из 72.
- **Оружие:** винтовка Хроноса (урон 9, взрывная) и пистолет Рипа Хантера стреляют сгустком, а не мгновенным лучом. Режим стазиса винтовки оставлен (в оригинале его нет). Прицеливание, в отличие от оригинала, не требуется.
- **Щит:** скорость броска 2,5 вместо 1,5. Траектория, рикошеты и возврат — прежние, не из оригинала.
- **Отступления:** в первом лице первый клуб огня не создаётся и сам снаряд не рисуется ближе 1,5 блока — иначе на кадр закрывают обзор.
- **Не перенесено:** вид разряда молнии (`EntityLightningCast`), следы пуль.
- **Проверка:** `./gradlew build` (JDK 17) — 124 теста; сценарии `shot_*` (вид сбоку, от первого лица и попадание в жителя — урон проходит у всех восьми). На слух и в мультиплеере не проверялось.

### Сессия Claude — отрисовка брони по оригиналу (ветка `main`)

- **Модель:** `HeroArmorModel` — геометрия 1.7.10 (`ModelBipedMultiLayer`): раздув 0,05 (руки 0,025), второй слой 0,55/0,525, руки всегда широкие, ноги на ±1,9. Текстуры и проход свечения — `HeroArmorTextures`, слоты рисуются в порядке шлем, нагрудник, поножи, ботинки.
- **Плащ и крылья:** перелив «проступающего нижнего слоя» давали две совпадающие грани без отсечения; теперь отдельные типы отрисовки с отсечением задних граней.
- **Мистерио:** тёмный квадрат в шаре шлема — вместо обычной маски подставлялся кадр из одноимённого `.tx.json`; имена теперь различаются.
- **Невидимость:** скрытый герой был виден в костюме; перенесён расчёт прозрачности из оригинала (`SuitInvisibility`).
- **Удалено:** имитация свечения `AdditiveVertexConsumer` и её тест.
- **Не перенесено:** `/seemartians`; вспышка урона и блеск зачарования на глаз не проверялись.
- **Проверка:** новый режим `-Dfiskheroes.autotest.armor=all` (67 героев: спереди, сзади, от первого лица), полный визуальный прогон — 128 сценариев.

### Сессия Claude — камера в ускоренном полёте по оригиналу (ветка `main`)

- **Наклон экрана:** в поворотах экран кренится (`HeroCamera`, по `FlightMouseManager`): угол между взглядом и движением, с нарастанием по таймеру ускорения; поворот мыши добавляет крен, движение мыши по вертикали умножается на cos(крена).
- **Тряска камеры:** вместо синусоиды порта — формула оригинала: `factor × скорость^intensity`, случайный рывок на каждый тик.
- **Глаза:** опускаются по той же сглаженной кривой, что и в `PlayerPerspective`.
- **Проверка:** `./gradlew build` (JDK 17) — 123 теста; сценарии `flight_iron_man_*`, `flight_falcon` с поворотом во время ускорения (крен доходит до 17°). Мышью вручную не проверялось.

### Сессия Claude — управление гравитацией по оригиналу (ветка `main`)

- **Способность Предвестника:** действует, пока клавиша зажата; колесо мыши задаёт силу от `minGravity` до `maxGravity`; каждые 8 тиков волна (`GravityWaveEntity`) летит в точку взгляда и расходится кольцом.
- **Гравитация:** `GravityFields` — 16 тиков на всё в радиусе: живые существа через атрибут гравитации Forge, предметы, стрелы, снаряды, вагонетки и динамит — добавкой к скорости. Управляемый полёт читает тот же атрибут.
- **HUD:** круговая шкала вокруг прицела, как `HudElementPowerDial`.
- **Прицел:** `AIM` на одной клавише с гравитацией теперь включается (`canAim` проверяется после остальных действий клавиши).
- **Не перенесено:** луна и квантовый мир (в порте их нет); звук волны играет у героя, а не в точке удара.
- **Проверка:** `./gradlew build` (JDK 17), сценарии `grav_*` (гравитация 0,1× и 8×, падение свиньи и предмета). Колесо мышью вручную и мультиплеер не проверялись.

### Сессия Claude — улучшитель костюмов и уровни аугментов (ветка `main`)

- **Уровни:** `Augments` — набор из `data/augments/<герой>.json` (до 6 атрибутов), уровни по 4 бита в NBT `Upgrades` нагрудника (или первой части костюма), формулы `AugmentFunc`. Действуют на атрибуты костюма и на долю поглощаемого урона; профиль с `revokeAugments` их отключает.
- **Предметы и блок:** пять улучшений `suit_upgrade_0..4`, блок `suit_augmentor` с окном оригинала (улучшение тратится удержанием кнопки атрибута), рецепты, подпись на нагруднике при зажатом Ctrl.
- **Теги добычи:** в порте не было `data/minecraft/tags`, поэтому блоки с `requiresCorrectToolForDrops` не выпадали. Добавлены `mineable/*` и `needs_*_tool` с уровнями оригинала.
- **Проверка:** `./gradlew build` (JDK 17) — 125 тестов; сценарий `aug_gui` (окно, трата улучшения, отказ на максимуме, атрибуты надетого костюма). Удержание кнопки мышью, крафт по рецептам и мультиплеер вручную не проверялись.

### Решение владельца — лазание по стенам (ветка `main`)

- Лазания по отвесным стенам в оригинале нет, но владелец решил **оставить** его в порте. Не удалять при сверке с 1.7.10.

### Сессия Claude — бросок щита по оригиналу (ветка `main`)

- `ThrownShieldEntity` переписан по `EntityThrownShield`: гравитация 0,03, отскоки, разбитие стекла, электромагнитный возврат, поимка, урон 7×1,5 по скорости; рисуется сама модель щита. Бросается щит из руки (из способности и Shift-бегом + ПКМ, управление порта).
- Проверка: `./gradlew build`, сценарии `shot_shield_throwing_*`. Отскоки от стен и мультиплеер вручную не проверялись.

### Сессия Claude — колчан на спине (ветка `main`)

- Как в оригинале, надетым считается первый колчан в инвентаре (`QuiverSync` рассылает число стрел по слотам); `QuiverLayer` — модель `ModelQuiver` и стрелы по `QuiverRenderer`, текстуры костюма (`quiver`, `quiver_auto`, `arrow`). Перекраска по livery не перенесена.
- Проверка: `./gradlew build`, сценарии `aug_quiver*`. Мультиплеер не проверялся.

### Сессия Claude — вспышка выстрела пистолетов (ветка `main`)

- `SHRenderHooks.renderMuzzleFlash` для Desert Eagle и Beretta (порох, ванильный огонь). Цветные вспышки других порохов и смешивание оригинала не переносились (в порте у пистолетов нет типов патронов).
- Проверка: `./gradlew build`, сценарий `weapon_fire_desert_eagle`.

### Сессия Claude — искры на косе и холодной пушке (ветка `main`)

- `EnergyStatic` = `renderEnergyStatic`: коса Разрыв при заряде, холодная пушка при прицеливании. Искры пушки с размерами оригинала тонкие и почти сливаются с дулом.
- Проверка: `./gradlew build`, сценарии `aug_spark_*`.

### Сессия Claude — разряд молнии и энергии (ветка `main`)

- `BlastEffect`: луч костюма до точки попадания на 7 тиков (`EntityLightningCast`, `EntityEnergyDischarge`). Звенья цепи по соседним целям лучом не рисуются (только частицы).
- Проверка: `./gradlew build`, сценарии `aug_blast*`.

### Сессия Claude — следы пуль пистолетов (ветка `main`)

- Desert Eagle и Beretta: трассер по `BulletProjectileRenderer` (25 блоков/тик, хвост 2 тика). Урон остался мгновенным, гильзы и дымок дула не перенесены. От первого лица след почти не виден (смотрится с торца).
- Проверка: `./gradlew build`; отрисовка подтверждена по логу, на кадре след не виден.

### Сессия Claude — /seemartians (ветка `main`)

- Команда уровня 2: наблюдатель видит невидимых с прозрачностью 0,4 (только отрисовка костюма). Проверка: `./gradlew build`; в игре с двумя игроками не проверялось.

### Сессия Claude — классы FiskTag (ветка `main`)

- Подключены шесть классов (scout, assassin, tank, infantry, support, demolitionist): сценарии героев, способности, рендереры, текстуры, названия; атрибуты `FISKTAG_HEALTH`/`FISKTAG_ARMOR` читаются.
- Щит поддержки (`fisktag:shield`, ShieldBarrier) не перенесён и убран из `support.json`.
- Проверка: `./gradlew build` с тестами; сценарии `aug_class_*`, кадры со спины. Цвета команд и сами матчи не проверялись.

### Сессия Claude — отдача пистолетов (ветка `main`)

- Тряска камеры и подброс прицела по `GunEffectManager` и `ItemGun.shoot`. Проверка: сборка, кадр после выстрела.

### Сессия Claude — сломанный лук и чувствительность в прицеле (ветка `main`)

- Сюрикен ломает лук, поднятый горизонтально; починка верстаком (лук + нить) с сохранением чар; значок `compound_bow_broken`.
- В прицеле FiskTag мышь замедляется по формуле оригинала (`чувствительность × (1 − zoom × 0,7)`).
- Проверка: сборка и тесты, загрузка без ошибок; поломка, ремонт и прицел в игре не проверялись.

### Сессия Claude — здоровье и броня классов в матче (ветка `main`)

- Матч берёт максимум здоровья и брони из надетого класса (`FTPlayerData.updateHealthAndArmor`); броня поглощает урон первой и восстанавливается при возрождении.
- Полный визуальный набор перед этим: 147 сценариев, status=OK. Сборка и тесты проходят; сам матч с классами в игре не проверялся.

### Сессия Claude — заряжаемое оружие FiskTag (ветка `main`)

- Рельсотрон (`CHARGED`): держать и отпустить, урон растёт с зарядом. Тесла-пушка (`PRECHARGED`): удержание заряжает, следующее нажатие стреляет. Звуки START и CHARGED; зацикленные звуки заряда не перенесены.
- Проверка: сборка и тесты, сценарий `weapon_shot_railgun` (заряд, луч, патроны 2/3). Тесла-пушка и звуки на слух не проверялись.

### Сессия Claude — скорость копания (ветка `main`)

- `onPlayerBreakSpeed`: в полёте ×5, при суперскорости ×2, при росте больше 1 — кубический корень масштаба. Отмена копания для костюмов с действием на левую кнопку не переносилась.
- Проверка: сборка и тесты.

### Сессия Claude — гильзы пистолетов (ветка `main`)

- `EntitySHBulletCasingFX`: железная гильза вылетает из пистолета, кувыркается, падает, живёт 2 секунды. Дымок дула не перенесён; точка вылета приближённая.
- Проверка: сборка, кадры выстрела (след пули на них теперь тоже виден).

### Сессия Claude — щит поддержки FiskTag (ветка `main`)

- Правый клик пустой рукой в матче классом support ставит стену 6×2,5 с 15 здоровья (перезарядка 30 с). Выстрелы чужой команды упираются в неё и изнашивают её; стена раскрывается и схлопывается.
- Отличия: простая полупрозрачная стена цвета команды вместо шейдера, без полоски здоровья и звуков.
- Проверка: сборка и тесты; установка и вид в матче (временный сценарий). Попадания по стене в игре не проверялись.

### Сессия Claude — дымок из дула, итоговая проверка (ветка `main`)

- Пистолеты дают облачко дыма у дула (обычная частица дыма вместо своей).
- Расцветка колчана уже берётся из рендерера героя (`quiver`/`quiver_auto`), доработка не нужна.
- Перед этим полный визуальный набор: 148 сценариев, status=OK.

Не перенесено или приближённо: эффект крыльев; режим стазиса Chronos (свой, не из оригинала); луна и квантовое измерение для гравитации; звенья цепной молнии лучами; стрельба пистолетов без прицеливания; зацикленные звуки заряда FiskTag. Не проверено: мультиплеер, звуки на слух, управление настоящей мышью.

### Сессия Claude — винтовка Хроноса (ветка `main`)

- Убран режим «Temporal Stasis»: в `ItemChronosRifle` его нет, остался взрывной разряд. Проверка: сборка и тесты.

### Сессия Claude — зацикленные звуки заряда FiskTag (ветка `main`)

- Рельсотрон и тесла-пушка проигрывают все звуки START, включая зацикленные (их останавливают условия самих событий).
- Все виды оружия FiskTag называются для сценариев `fisktag:weapon`, как в оригинале, — без этого условия звуков и `canAim` не выполнялись.
- Проверка: сборка и тесты, сценарий рельсотрона; на слух не проверялось. Звуки START/STOP автоматического оружия не подключены.

### Сессия Claude — общее замедление для игроков в области (ветка `main`, по просьбе пользователя, не из оригинала)

- Замедление действует на всех игроков в радиусе 12 блоков от включившего (`TimeField`).
- Ранг скорости: суперскорость — 1 + текущий уровень, восприятие спидстера — 1 + максимум уровней, простое замедление — 1, без способности — 0. Кто быстрее, не замедляется; его замедление отключает чужое у более медленного.
- Включивший, как и раньше, замедляется сам.
- Проверка: сборка, тесты (`TimeFieldTest` — только ранги). С двумя игроками в игре не проверялось.

### Сессия Claude — радиус замедления (ветка `main`)

- По просьбе пользователя радиус `TimeField` и замедления мобов и снарядов увеличен с 12 до 64 блоков. Включивший, как и раньше, замедляется сам. Проверка: сборка и тесты.

### Сессия Claude — замедление игроков без костюма (ветка `main`)

- Исправлено: игроки без костюма не попадали в `TimeField.update` и не замедлялись. Проверка: сборка и тесты; вдвоём не проверялось.

### Сессия Claude — пассивные способности по оригиналу (ветка `main`)

- Фактор исцеления: 1 здоровья каждый тик после `delay` тиков без урона (было раз в секунду).
- Регенерация: ускоряет естественное восстановление от еды в `factor` раз (`FoodDataMixin`), а не лечит сама.
- Распад от суперскорости: по пройденному расстоянию, медленный бег не считается.
- Заряженный удар: заряжается в приседе, расходуется при ударе, играет звук.
- Проверка: сборка и тесты, запуск клиента без ошибок миксинов; сами эффекты в игре не измерялись.

### Сессия Claude — защитные способности по оригиналу (ветка `main`)

- Ловля стрел: только пустой рукой и глядя на стрелу, стрела ложится в руку (раньше отменялся урон любого снаряда и стрелы исчезали в радиусе).
- Теневая форма: неуязвимость к ударам, снарядам, огню и застреванию, взрывы вдвое сильнее, свои удары не проходят; убрано придуманное ночное зрение.
- Уязвимость марсианина к огню: тошнота, замедление IV и слабость III на полную длительность.
- Проверка: сборка и тесты; в игре не проверялось.

### Сессия Claude — огнестойкость и неуязвимость к снарядам (ветка `main`)

- `fire_resistance` задерживает возгорание на `duration` тиков (`PlayerFireMixin`), урон не снижает.
- `projectile_immunity`: отскакивают стрелы и пули, прочие снаряды ранят; звук отражения.
- Проверка: сборка, тесты, запуск клиента; эффекты в игре не проверялись.

### Сессия Claude — телепортация и телекинез (ветка `main`)

- Телепортация: только на блок, на который смотришь (не в воздух); если тело не помещается — под потолком ниже, иначе выше.
- Телекинез: затухающее притяжение как в оригинале; давление только в приседе (криперы, куры, дыни, метательное, неживое); колесо мыши меняет дальность.
- Проверка: сборка и тесты; в игре не проверялось. Телепортация на Луну не перенесена.

### Сессия Claude — размер и энергозаряд (ветка `main`)

- Изменение размера: здоровье растёт и убывает вместе с увеличенным телом; нельзя вырасти в стену или потолок; у маленького (меньше 1/4) удары мобов в 2 из 3 случаев проходят мимо.
- Заряженный энергией удар: надбавка 4 × заряд, как `DMG_ENERGYCHARGEBONUS` (тест исправлен под оригинал).
- Гравитация и режим дозорного по итогам сверки не менялись. Проверка: сборка и тесты; в игре не проверялось.

### Сессия Claude — звуковой крик держит в воздухе (ветка `main`)

- Как `ModifierSonicWaves`: крик вниз (взгляд круче 45°) подталкивает вверх и уменьшает накопленную высоту падения (кроме творческого полёта).
- Проверка: сборка и тесты; в игре не проверялось.

### Сессия Claude — смена облика (ветка `main`)

- Как `ModifierShapeShifting`/`GuiDisguise`: клавиша открывает окно ввода имени, через полсмены (50 тиков) персонаж получает скин, плащ и имя этого игрока, костюм скрывается; вторая клавиша возвращает свой облик. Прежнее «запомнить цель взглядом» убрано.
- Упрощено: облик переключается в середине смены без плавного растворения; список недавних имён не перенесён.
- Проверка: сборка и тесты; в клиенте проверены скин, имя и скрытие костюма (облик подставлен временно). Окно ввода и работа вдвоём не проверялись.

### Сессия Claude — неосязаемость (ветка `main`)

- Как `ModifierIntangibility`: обычная неосязаемость защищает только от удушья в стене; абсолютная — ещё от ударов и снарядов, и сам носитель не бьёт врукопашную. Взрывы, падение и огонь больше не гасятся.
- Проверка: сборка и тесты; в игре не проверялось.

### Сессия Claude — прицеливание и пистолеты (ветка `main`)

- Как в оригинале (слот -1 = кнопка атаки): удержание ЛКМ прицеливается там, где костюм сейчас может (`canAim`); удар и добыча блока этой кнопкой тогда не происходят. Прежняя клавиша прицеливания `Y` тоже работает. Подсказка на экране показывает кнопку атаки.
- Пистолеты (`ItemGun.canUseGun`) стреляют только в костюме с разрешением `USE_GUN` и при прицеливании.
- Проверка: сборка и тесты; в клиенте выстрел из Desert Eagle при удержании ЛКМ. Мышью вручную не проверялось.

### Сессия Claude — автоматическое оружие FiskTag (ветка `main`)

- Как `ActivationAuto`: пока кнопка удерживается, оружие «используется» и стреляет по тикам с разгоном (`rate`/`windup`), очередь burst-винтовки кончается по `maxDuration`; после отпускания — задержка `cooldown`.
- Звуки `START` (с зацикленным) при начале и `STOP` при отпускании; замедление ходьбы по `moveSlowdown`, как в `ASMHooksClient` (действует и на заряжаемое оружие).
- Проверка: сборка, тесты, сценарий `weapon_shot_automatic` в клиенте (расход зарядов). Звуки на слух и замедление не проверялись.

### Сессия Claude — цепная молния тесла-ружья (ветка `main`)

- Как `ImpactArc`: попадание перескакивает на ближайшее живое существо (8 блоков после попадания в тело, 2.5 — после стены), каждое не больше раза, до `maxArcs` скачков; клиенты рисуют лучи по цепочке с задержкой полёта.
- Отличия: урон наносится сразу; стрелок и союзники не выбираются, цель должна быть видна.
- Проверка: сборка и тесты; в игре с целями не проверялось.

### Сессия Claude — крылья Сокола по оригиналу (ветка `main`)

- Вместо двух плоских прямоугольников — `ModelFalconWings`: по 8 шарнирных сегментов на крыло с нижними полотнами, `DefaultWingAnimation` (скольжение, пикирование, повороты), правое крыло складывается щитом; сложенные крылья тоже видны.
- Не перенесено: щит-крыло на руке от первого лица.
- Проверка: сборка, тесты, автотест полёта `falcon` в клиенте (снимки просмотрены). Щит-крыло глазами не проверялось.

### Сессия Claude — стена щита поддержки (ветка `main`)

- Как `FTShieldRenderer`: сотовый шейдер оригинала (`shield.fsh`, переписан под core profile), отогнутые края, упругое раскрытие, прозрачность по прочности, мигание при попадании; над стеной полоска прочности, видная сквозь блоки.
- Упрощено/не перенесено: полоска без цифр и оформления оригинала; предпросмотр места установки; звуки.
- Проверка: сборка, тесты, снимок стены в клиенте (стена заспавнена временно, вне матча).

### Сессия Claude — заклинания (ветка `main`)

- Атмосферное: узкий конус ветра, толчок и урон слабеют с расстоянием (`SpellAtmospheric`).
- Ослепление — только тот, на кого смотришь (`SpellTargeted`), а не все вокруг; «поглощение землёй» бьёт тех, кто рядом с точкой взгляда; без целей оба не срабатывают и не уходят на перезарядку.
- Не перенесено: сущности хлыста и трещины земли, волна атмосферного заклинания.
- Проверка: сборка и тесты; в игре не проверялось.

### Сессия Claude — Луна (ветка `main`)

- Измерение `fiskheroes:moon`: высокая равнина из лунного грунта и камня с редкими широкими кратерами (формула `MapGenMoonCrater`), руды (железо, титан, красная, оливин), 8 новых блоков с текстурами оригинала.
- Небо: чёрное, звёзды, солнце, Земля слоями из `earth.png` (поверхность, облака, ночь, свечение). Гравитация 0.2, урон от падения меньше, без `BREATHE_SPACE` — удушье (творческий режим, нежить, големы — нет).
- Дорога: способность телепортации с `canReachMoon` — смотреть на Луну (на Луне — на Землю, юг, 20° над горизонтом); обратно к кровати или спавну.
- Не перенесено: лунные грибы, ступени/плиты/кирпичи, структуры, пещеры и овраги, переплавка лунных руд. Количество и размер жил руды подобраны приблизительно.
- При открытии мира игра покажет предупреждение об экспериментальных настройках (новое измерение).
- Проверка: сборка, тесты, снимки поверхности и неба в клиенте. Гравитация, удушье и переход взглядом в игре руками не проверялись.

### Сессия Claude — Квантовый мир (ветка `main`)

- Измерение `fiskheroes:quantum_realm`: оболочки из квантовой материи с полостями, бедрок сверху и снизу, светящиеся жилы нестабильной материи, аномалия плотности в среднем в одном чанке из 16. Зелёная дымка вместо неба.
- Правила оригинала: гравитация 0.25, нет урона от падения, нет воздуха (кроме `BREATHE_SPACE`), блоки не добываются, размер внутри не меняется.
- Вход: пробыть уменьшенным минуту (`TICKS_QRTIMER` 1200) или войти в аномалию в другом измерении; выход: аномалия внутри, на место входа.
- Отличия: рельеф построен своим шумом по формуле оригинала (косинус плотности), не повторяет его блок в блок; не перенесены тутритовая руда, скопления и пики плотности, кирпичи квантовой материи, особый вид аномалии и квантовые частицы.
- Проверка: сборка, тесты, снимки в клиенте, переход туда и обратно. Таймер уменьшения и вход в аномалию в игре не проверялись.

### Сессия Claude — руды в мире (ветка `main`)

- Титановая руда не генерировалась вовсе, поэтому в выживании нельзя было сделать верстак костюмов. Добавлена (жилы 8, 4 на чанк, y от -32 до 32).
- Звёздная руда только в пустыне, саванне и бесплодных землях (в оригинале температура от 2.0); в джунглях оливина вчетверо больше.
- Проверено подсчётом блоков в обычном мире (49 чанков на биом: равнины, саванна, пустыня, джунгли).

### Сессия Claude — сплавная печь (ветка `main`)

- `fiskheroes:alloy_smeltery`: два входа, порошок ифрита на восемь сплавов, 200 тиков, все шесть сплавов `AlloyRecipes`; крафт как в оригинале.
- Убраны замены порта: крафт золото-титана в верстаке и переплавка сырого вибраниума/звёздного сплава в обычной печи; руды вибраниума и звезды в печи дают сырьё.
- Тутритовая руда в квантовом мире и кристаллический тутрит.
- Проверено в клиенте: сплавление золото-титана.

### Сессия Claude — условия открытия веток (ветка `main`)

- Ветки верстака снова требуют действий из оригинала: лук и колчан (стрельба из лука), добыть и сплавить вибраниум, попасть стрелой с 70 блоков, уровни костюмов по порядку (2-3 после 1, и так далее). Вместо покупки показывается, что сделать.
- Пока без условий: Ваканда (нет травы в форме сердца) и космос (нет Нексуса вечности).
- Проверка: сборка и тесты; в игре условия не проверялись.

### Сессия Claude — строительные блоки (ветка `main`)

- Блоки оригинала: кирпичи Нексуса, квантовые и лунные кирпичи со ступенями и плитами, ступени и плита лунного булыжника, полированный и резной лунный камень, спрессованный оливин, блок кристаллического тутрита, этерниевый и тутридиевый камень; рецепты из `SHRecipes`, переплавка лунного булыжника.
- Этерниевый камень пока негде добыть (появится с Нексусом вечности), поэтому кирпичи Нексуса в выживании недоступны.
- Проверка: сборка, тесты, загрузка клиента без ошибок моделей и данных.

### Сессия Claude — криттл и переливчатое золото (ветка `main`)

- Моб `fiskheroes:creetle`: модель и анимации `ModelCreetle`, светящиеся глаза в злости, полёт, стая злится вместе, звуки; появляется в тайге, лесах, болоте и тёмном лесу выше уровня моря.
- Панцирь (1, часто 2), крошка из панциря в печи; переливчатое золото снова из панциря (замена порта убрана).
- Не перенесено: банка с криттлом, редкий криттл с Desert Eagle, боснийский вариант звука.
- Проверено в клиенте: внешний вид. Появление в мире, полёт и бой в игре не проверялись.

### Сессия Claude — трава в форме сердца и Нексус вечности (ветка `main`)

- `heart_shaped_herb_plant`: культура на грядке (пять стадий, медленный рост, свечение), дикие заросли в саванне (1 чанк из 16); ветка «Ваканда» снова требует сорвать созревшую.
- Структура `eternity_nexus` блок в блок по `StructureNexus` (сетка 64 чанка, разброс 16), этерниевый камень теперь добывается; ветка «Космос» требует побывать внутри. `/locate structure fiskheroes:eternity_nexus`.
- Не перенесено: бесплодная стадия травы (5).
- Проверено в клиенте: вид Нексуса и травы, засчитывание посещения.

### Сессия Claude — овраги и лунные грибы (ветка `main`)

- Луна: овраги по `MapGenMoonRavine`, лунные грибы на открытом лунном грунте в низинах, расползаются; костная мука может вырастить огромный гриб.
- Шляпка, ножка, грибные кирпичи, ступени, плита и палка с рецептами; кирпичи годятся вместо досок.
- Проверено в клиенте: грибы находятся в оврагах (68 штук в 245 чанках). Костная мука и расползание в игре не проверялись.

### Сессия Claude — ящик с оружием (ветка `main`)

- `fiskheroes:weapon_crate`: на поверхности обычного мира (1 чанк из 512), ломается железной киркой, даёт одно оружие или заготовку по весам `BlockWeaponCrate`. Нет клинков меча (не перенесены).
- Проверка: сборка, тесты, загрузка клиента без ошибок данных; в мире ящик не искался.

### Сессия Claude — Velocity-9 и шкала скоростей (ветка `main`)

- Предмет `fiskheroes:velocity_nine` (рецепт оригинала; вместо «зелья 8226» — зелье скорости II): 6000/(доза+1) тиков, после действия — скоростная болезнь, забирающая нижние ступени; возвращает бутылку. Без костюма спидстера даёт свои ступени и скорость.
- Шкала скоростей справа внизу: ступени цветом молний костюма и Velocity-9, номер ступени, км/ч. Колесо/клавиши учитывают добавленные ступени.
- Не перенесено: тахионы, беговая дорожка и прокачка скорости.
- Проверено в клиенте (Zoom + Velocity-9): шкала и скорость на экране. Питьё, болезнь и крафт в игре не проверялись.

### Сессия Claude — тахионы (ветка `main`)

- Тахионная батарея, устройство и прототип (3D-модели сгенерированы из оригинальных), рецепты оригинала, подзарядка ядрами (+20 за ядро), ядро тахионной частицы (генерируется в квантовом мире).
- Устройство в инвентаре видно на груди и даёт до 4 ступеней; заряд костюма (до 200 на часть) — до 3 ступеней; расходуется раз в 2 с. Прототип на стойке (в слоте руки) заряжает костюм спидстера.
- Проверено в клиенте: устройство на груди, свечение, ступени на шкале, иконки; полный визуальный прогон на 44ff12c — OK, 149 кадров. Расход заряда, подзарядка, зарядка на стойке и генерация ядер в игре не проверялись.
- Осталось по скоростям: беговая дорожка и прокачка.

### Сессия Claude — патроны (ветка `main`)

- Патроны (15 наконечников × 7 гильз × пороха, свойства и эффекты оригинала), пресс для пуль (3D-модель оригинала, анимация, давит попавшее под штамп), сумка для патронов (5 слотов), рецепты пресса и сумки.
- Пистолеты теперь пустые без патронов и перезаряжаются из сумки и инвентаря (Shift + ПКМ, 16 тиков). Магазин Desert Eagle 8, дальность 75, урон = множитель оружия (1.2 / 0.8) × урон пули. В творческом режиме как раньше.
- Упрощено: разброс пуль не перенесён; стекло пули не разбивают; сумка не отрисовывается на теле.
- Проверено в клиенте: перезарядка в выживании, пресс в мире, окно пресса с нестабильным сочетанием. Выдача пуль прессом, окно сумки и эффекты пуль в игре не проверялись.

### Сессия Claude — клинки, тутридий, электромагнит (ветка `main`)

- Клинки катаны и скимитара (рецепты оригинала; катана и скимитар теперь делаются из них), выпадают из ящиков с оружием.
- Кирка и лопата из тутридия (уровень 3, прочность 1652). Этерний и нексус другими инструментами не ломаются: взрыв, отбрасывание и сообщение.
- Электромагнитная насадка и её установка на щит Капитана Америки в наковальне (30 уровней).
- Проверено: сборка, тесты, загрузка клиента без ошибок данных. Добыча, наковальня и крафт в игре не проверялись.

### Сессия Claude — колесо мыши для скорости (ветка `main`)

- Как в оригинале: удерживая клавишу суперскорости (Z), колесом мыши выбирается ступень 1..макс; выключение скорости срабатывает при отпускании клавиши, если колесо не крутили. Клавиши `[` и `]` остались.
- Проверено в клиенте: логика нажатия, отпускания и изменения ступени на сервере; само колесо мыши не нажималось.

### Сессия Claude — база костюмов, диски и точка выстрела FiskTag (ветка `main`)

- Добавлены база костюмов и 16 дисков с данными (текстуры и крафты оригинала). Нажатие диском по базе открывает список открытых костюмов, выбранные записываются на диск.
- **Изменение поведения:** в выживании фабрикатор печатает только костюм, который есть на диске в его слоте (как в оригинале). Открытие узлов осталось в фабрикаторе.
- Итератор костюмов не переносился: у базового мода нет ни одного варианта костюма, он нужен только аддонам.
- FiskTag: луч выходит из дула нарисованной модели в обоих видах (проверено в клиенте на тесла-пушке, дробовом бластере, ракетнице, рейлгане). Жёсткие смещения оригинала с его моделями не сходились и остались только запасным вариантом. Отдельно исправлен лишний подъём на 0,21 блока от первого лица.

### Сессия Claude — морф Марсианского охотника (ветка `main`)

- Проверено в клиенте: клавиша открывает окно, после ввода ника облик меняется.
- Добавлено плавное превращение, как в оригинале: костюм гаснет к середине и сменяется новым обликом.
- Скин по нику теперь ищется самим клиентом: ванильный поиск черепов не работает у игрока, подключившегося к чужому миру или серверу (проверено только по коду; загрузку настоящего скина здесь проверить нельзя, нет доступа к серверам Mojang).

### Сессия Claude — скин при морфе (ветка `main`)

- Игрок в сети находится по нику без учёта регистра.
- Если скин по нику найти не удалось, в чат выводится сообщение с причиной (в игре не проверено).
- Полный визуальный автотест перед этим: 149 сценариев, ошибок нет.

### Сессия Claude — стойки для костюмов (ветка `main`)

- У стоек в порте не было отрисовки: костюм на них не был виден. Теперь рисуется манекен оригинала и надетый на него костюм.
- Добавлены стеклянная, терракотовая и деревянная стойки, цвета шерсти и терракоты, шесть пород дерева; крафты оригинала (старый крафт стойки из титана заменён).
- Проверено в клиенте: четыре материала, костюм на манекене, значки предметов. Обмен костюмом с игроком и крафты в игре не проверялись.

### Сессия Claude — пицца целиком (ветка `main`)
- Помидоры: семена, двухблочный куст на грядке (8 стадий, сбор ПКМ без выкорчёвывания), помидор, гнилой помидор (бросается), томатный соус, тесто, основа; рецепты оригинала.
- Каменная печь: заготовка, до 4 начинок, уголь; пицца готова на 400 тиках, на 600 сгорает в древесный уголь; достаётся рукой (обжигает) или лопатой; воронки работают.
- Пицца: лежит блоком и съедается за 8 кусков, коробка открывается/закрывается, в пустую можно положить пиццу; эффекты начинок — таблица `PizzaRecipes` оригинала; крафт коробки (8 бумаги вокруг пиццы) сохраняет начинку.
- Источники: помидор с зомби (как в оригинале). Отклонение: жителя-пиццайоло и пиццерии нет, их запасы добавлены в сундуки деревенских домов.
- Проверено в клиенте: закладка и готовка в печи, рецепты, куст, коробка, откусывание. Не проверено: бросок гнилого помидора, дроп с зомби, сундуки деревень.

### Сессия Claude — мини-костюм Атома (ветка `main`)
- Клавиша «уменьшить костюм» (MINIATURIZE_SUIT) с пустой рукой складывает надетую броню в предмет; ПКМ надевает обратно. Иконка — фигурка в этом костюме, в креативе есть готовый.
- Креатив: сетка вкладки и список для поиска теперь строятся одним методом — в сетке появились варианты подставок и пуль и предметы SideModules, которых там не было.
- Проверено в клиенте: сжатие, надевание, иконка.

### Сессия Claude — космическая беговая дорожка (ветка `main`)
- Блок из двух половин (рецепт оригинала), ПКМ — встать на дорожку, Shift — сойти. Мини-игра: по очереди «влево»/«вправо», пока шкала выше 2/3; серия шагов даёт очко опыта скорости.
- Опыт скорости (до 30 уровней, сохраняется после смерти) добавляет «естественные» деления скорости спидстерам с `canUseTreadmill` (или под Velocity-9).
- Проверено в клиенте: постановка, встать/сойти, шаги через клавиши, рост шкалы опыта, отрисовка. Не проверено: повышение уровня, игра вдвоём по сети.

### Сессия Claude — мазки лучистого оливина и свечение лунной руды (ветка `main`)
- Пыль лучистого оливина мажется на стены и пол (на потолок нельзя), светится (уровень 11), возвращает пыль по числу граней.
- Лунная красная руда загорается при касании, как в оригинале (ванильный `RedStoneOreBlock`; добавляет небольшой опыт при добыче).
- Проверено в клиенте: мазки на стене и полу, свечение руды. Дроп при ломании не проверялся.

### Сессия Claude — банка с крытлом, большой крытл, крытл с пистолетом (ветка `main`)
- Банка: крытл внутри смотрит на ближайшего игрока (компаратор показывает расстояние), кормится стружкой крытла; на восьмой порции банка разбивается и выходит крытл размера 2. Как в оригинале, рецепта нет (только креатив).
- Крытл размера 2: 50 HP, урон 4, крупнее, голос ниже.
- Крытл изредка рождается с Desert Eagle (или подбирает брошенный) и стреляет из него.
- Не перенесено: «боснийские» звуки крытла (пасхалка).
- Проверено в клиенте: банка, кормление, выход большого крытла, стрельба по игроку.

### Сессия Claude — бесплодная трава-сердечко (ветка `main`)
- Как в оригинале: на грядке растение может стать бесплодным (10% на шаг роста, 40% от костной муки); выросшее бесплодное даёт только корень и не засчитывается для веток Ваканды.
- Проверено: сборка, загрузка моделей без ошибок. Сам рост в игре не проверялся.

### Сессия Claude — меню и заклинания по оригиналу (ветка `main`)

- Меню: круговое, открывается удержанием клавиши заклинаний, выбор левой кнопкой, перезарядка по краю сектора (`client/spell/SpellMenuScreen`). Затем строка клавиш над прицелом; ошибка или 5 секунд простоя отменяют. Прежний набор WASD при зажатой клавише и текстовая рамка удалены.
- Добавлены `spellcast_timer` (магический рисунок на руках раньше не появлялся) и эффекты: волна воздуха, огненный хлыст, трещина земли с молниями, дроны-иллюзии (модель переведена по частям), двойники (копии игрока по кругу вокруг цели, повторяют его действия и заклинания).
- Проверено в клиенте: меню, строка клавиш, рисунок на руке, волна, хлыст, трещина, дроны (наносят урон), двойники. Выбор мышью и набор клавиш живыми руками не проверялись (тест вызывал их из кода); слепота и двое игроков не проверялись.
- Отличия: дроны, двойники и хлыст не сохраняются при выходе из мира; правила усилений на параметры заклинаний не действуют.
- В очереди: щиты и индикатор защиты; круг зарядки (в оригинале вокруг прицела); заряженные и обычные лучи по оригиналу (песок в стекло, частицы попадания); затем шейдеры в отдельной ветке.

### Сессия Claude — щиты и круг зарядки по оригиналу (ветка `main`)

- Добавлен индикатор щита рядом с прицелом (оригинальный `HudElementShieldIndicator`): значок и полоска прочности при блоке, мигает, пока разбитый щит восстанавливается.
- Щит гасит урон только во время блока (правая кнопка), как в оригинале; раньше гасил и просто поднятый.
- Круг зарядки перенесён вокруг прицела (оригинальный `HudElementPowerCircle`); раньше рисовался внизу экрана.
- Проверено в клиенте: щиты Доктора Стрэнджа, MK85 и Сокола гасят удар, ломаются и восстанавливаются (Стрэндж). Щиты от снарядов и предмет-щит Капитана отдельно не проверялись.

- Планирование: взмахи рук и ног от бега гасятся по мере перехода в планирование (по просьбе; в оригинале код планирования тоже задаёт взмах). На экране не проверялось.

### Сессия Claude — размер по оригиналу (ветка `main`)

- Управление как в оригинале: держать клавишу размера и крутить колесо (вверх — расти, вниз — уменьшаться). Мгновенное изменение занимает 7 тиков, плавное 3 секунды (вниз вдвое быстрее), поворот колеса обратно останавливает плавное. Урон кулаком зависит от размера.
- Проверено модульными тестами; в игре колесом не проверялось.

### Сессия Claude — попадание лучей по оригиналу (ветка `main`)

- Заряженный луч и тепловое зрение переплавляют блок, если из него получается блок (песок в стекло); лёд тает во всех трёх лучах, энергетический поток только это и делает (`Griefing.melt`).
- В точке попадания работает эмиттер частиц из рендерера костюма (взрыв и оранжевые искры) вместо капель лавы.
- Проверено в клиенте на MK85: песок стал стеклом, искры видны. Мистерио блоки не меняет (`canDoGriefing` выключен в оригинале).

### Сессия Claude — урон заклинаний, кольцо луча, щит Стрэнджа (ветка `main`)

- Урон заклинаний получил свой тип (`fiskheroes:spell`): броня учитывается, не считается ударом и не горением; пули дронов — снаряд.
- Убрано самодельное кольцо зарядки в мире у заряженного луча (остался круг HUD у прицела).
- Охват щита Доктора Стрэнджа расширен до 90° в стороны и по высоте (отступление от оригинала по просьбе).
- Исправлена ошибка скрипта автомата FiskTag (`offset` и `offset()` конфликтовали в Rhino).

### Сессия Claude — дрожание при зависании (ветка `main`)

- Позы из скриптов костюма считались со временем без доли кадра (`partialTick = 1.0`), поэтому покачивание при парении двигалось рывками 20 раз в секунду. Теперь берётся время кадра. В игре глазами не проверено.

### Сессия Claude — откат правки дрожания (ветка `main`)

- Передача времени кадра в позы (прошлая запись) усилила дрожание при зависании по отзыву из игры. Откачено; причина не найдена.

### Сессия Claude — летящие гаджеты пояса (ветка `main`)

- Бетаранг, метательная звёздочка, граната, ледяная граната и дымовая шашка теперь летят объектами с моделями, скоростями и гравитацией оригинала (раньше срабатывали мгновенно по лучу). Клинки втыкаются в блоки, граната отскакивает и взрывается по таймеру.
- Отступления: эффекта `STEALTH` в порте нет, дым даёт невидимость; ледяная граната не кладёт ледяные слои; частицы дыма ванильные.
- Проверено в клиенте: все пять видны в полёте. Урон по мобам и отскок гранаты в игре не проверялись.

### Сессия Claude — причина дрожания при зависании (ветка `main`)

- `entity.loop(n)` в порте возвращал остаток в тиках, в оригинале — фазу 0..1. Покачивание при парении проходило полный период за каждый тик (дрожали Стрэндж, Мистерио и все с такой анимацией). Исправлено; время кадра в позах возвращено.
- Замерено по кадрам на Докторе Стрэндже: поза меняется плавно. Глазами не проверено.

### Сессия Claude — крик Чёрной Канарейки (ветка `main`)

- Вместо частиц вардена и конуса урона — поток колец `EntitySonicWave` из оригинала (урон, отталкивание, стекло, отрисовка). Проверено в клиенте: кольца видны.
- Звук крика (`batfish.scream`) добавлен по просьбе: в коде оригинала у способности звука нет.

### Сессия Claude — способности на правой кнопке мыши (ветка `main`)

- Проверка персонажей: огненный шар (Firestorm ×2), сосульки, молния (Шазам, Чёрная Молния), шипы и призыв кактусов в оригинале запускаются правой кнопкой; в порте у огненного шара и молнии не было способа применения. Добавлено.
- Землетрясение и удар по земле Геоманта: правый клик по блоку с зажатой клавишей, поведение по оригиналу (летящие блоки, взрывы на земле, тряска стоящих).
- В игре не проверено, только сборка и тесты.

### Сессия Claude — проверка персонажей: молния (ветка `main`)

- `lightning_cast` по оригиналу: разряд в точку прицела и дуги на всех в `chainRadius` от неё с делением урона, взрывы в точках попадания (вместо цепочки из 4 прыжков и искр). Проверено в клиенте на коровах.

### Сессия Claude — проверка персонажей: пламя и энергозаряд (ветка `main`)

- `flame_blast` по оригиналу: поток коротких язычков пламени от правой руки к точке прицела, переплавляет блоки. Проверено в клиенте (Firestorm).
- `energy_manipulation`: заряд выпускается кликом использования, а не отпусканием клавиши (в клиенте не проверено).

### Сессия Claude — проверка персонажей: металлическая кожа (ветка `main`)

- `metal_skin` по оригиналу: `HEAT_TRANSFER` — это число попаданий до перегрева (было наоборот: чем больше, тем сильнее грело); греет лава и тепловая пушка, а не любой огонь; при перегреве 10 секунд без остывания и без иммунитета к огню. В клиенте не проверено.

### Сессия Claude — проверка персонажей: шипы, огненный шар, сосульки (ветка `main`)

- Клик использования у `spike_burst` бросает конус из 11 шипов (кольцо остаётся на клавише). Клик проверен в клиенте (Señor Cactus).
- Огненный шар и сосульки больше не стреляют при отпускании клавиши прицеливания — в оригинале этого нет.

### Сессия Claude — проверка персонажей: урон лучей (ветка `main`)

- `energy_projection` и заряженный луч по оригиналу пробивают неуязвимость цели каждые 4 и 6 тиков — раньше урон проходил раз в 10 тиков. В клиенте не проверено.

### Сессия Claude — проверка персонажей: энергетический залп (ветка `main`)

- `energy_blast` по оригиналу стреляет ПКМ во время прицеливания, а не при отпускании клавиши прицела. В клиенте не проверено.

### Сессия Claude — проверка персонажей: типы урона у защит (ветка `main`)

- Исправлено: неизвестный тип урона (`CACTUS`) совпадал с любым уроном, и у Señor Cactus иммунитет гасил почти всё. Защиты и слабости теперь смотрят на типы из профиля урона (`ELECTRICITY`, `COLD`, `BULLET` и т.д.), как `DamageType` оригинала. В клиенте не проверено.

### Сессия Claude — встроенное оружие костюмов (ветка `main`)

- Взять оружие из костюма уже можно было (левый Alt с пустой рукой; проверено в клиенте на Captain America), но порт не показывал это в подсказке клавиш. Добавлена строка «[Left Alt] Equip/Unequip Item», как в `HudElementKeybinds` оригинала.

### Сессия Claude — возвращающийся щит (ветка `main`)

- Это электромагнитный щит (наковальня: щит + электромагнит). Механика уже была: в клиенте электромагнитный щит вернулся в руку, обычный — нет. Добавил электромагнитный вариант в творческую вкладку, как `getSubItems` оригинала.

### Сессия Claude — внешние hero packs (ветка `main`)

- База перед изменениями: полный визуальный прогон `status=OK`, 149 скриншотов, без ошибок мода.
- Оригинальные hero packs: zip или папка с `heropack.json` и `assets/` в `<игра>/fiskheroes/` (и `fiskheroes/heropacks/`). Читаются герои, способности, аугменты, узлы верстака, рендереры, модели и анимации, текстуры, звуки, `.lang` 1.7.10, `alts` и `sounds.range` из `heropack.json`. Пак может переопределять встроенные файлы. `/fiskheroes reload` перечитывает папку.
- Пример: `python3 examples/make_example_heropack.py <папка игры>/fiskheroes/example.zip`. Проверен в клиенте (имя, способность, текстуры, щит).
- Значки предметов для костюмов из паков генерируются из их текстур. Инструкция — `HEROPACKS.md`.
- Оригинальный jar 1.7.10, положенный в `fiskheroes/` как пак, грузится без ошибок (73 героя, 127 рендереров).
- `/fiskheroes reload` сбрасывает кэши звуков; исправлена ошибка высоты тона в звуке гравитации (`context` был пуст).

### Сессия Claude — варианты костюмов и Suit Iterator (ветка `main`)

- 43 варианта из `alts` (AoU, Stealth, Nomad, EarthX, TASM и т.д.) — отдельные герои `<костюм>_<вариант>` с общими способностями; части разных вариантов составляют полный костюм. Работают и для внешних паков.
- Блок Suit Iterator как в оригинале: 4 слота брони (или стойка сверху), список вариантов, вращающееся превью; редстоун-импульс переключает вариант на стойке. Рецепт: железо, тутридий, вибраниум, редстоун. Проверено в клиенте (выбор Stealth, Nomad на игроке).
- Отличие: наградные (жёлтые) варианты доступны только в творческом режиме — достижений оригинала в порте нет. Редстоун-режим в клиенте не проверен.

### Сессия Claude — замечания пользователя: Мистерио, Сокол, канарейка (ветка `main`)

- Мистерио: купол, который рисуется только проходом «lights», не писал глубину — стекло, вода, облака позади проступали сквозь него. Добавлен проход глубины (действует на все lights-слои).
- Сокол: крыло-щит видно от первого лица (`HeroEffectWings.renderFirstPerson` оригинала).
- Крик канарейки снова без звука, как в оригинале.

### Сессия Claude — hero packs: API скриптов (ветка `main`)

- Сравнил API оригинала с портом: скриптам паков не хватало многих методов сущности (`posX/Y/Z`, `motion*`, `getHealth`, `isPlayer`, `isBurning`, предметы и NBT, `world()`), нескольких методов `hero` и рендерера. Добавлены (`ScriptEntity`, `ScriptStack`, `ScriptNbt`, `ScriptVector`).
- Не добавлены редкие: методы NBT в `manager`, источники урона, биомы, `JSTeam` кроме имени, колчан, FiskTag.
- Ошибки загрузки паков показываются в чате при входе и после `/fiskheroes reload`.

### Сессия Claude — hero pack пользователя (TG Heroes 5.0.0) (ветка `main`)

- Герои пака: 72, все грузятся и надеваются (проверены скриншотами). Было 23 ошибки внешнего вида и тысячи ошибок скриптов; остались только опечатка самого пака в `jetboots_booster.js`.
- Добавлено: `load(true)`, `true/false` в числовые поля, `setRotation` силового поля, текстуры паутины из рендерера, `getEntitiesInRangeOf`/`getEntityById`, запись NBT через `manager`, `newCoords` (телепорт из скрипта), `PackLoader.getSide`, `dataVars` из `heropack.json` (значения по умолчанию, `resetWithoutSuit`), выражения в `hud.data`.
- Шкалы `CHARGE`/`PROGRESS` перенесены по `HudElementHotbar`: слева над здоровьем и только когда значение больше нуля.
- Оружие пака (31 шт.): один предмет `fisktag_weapon` с тегом `WeaponType`, ближнее бьёт по `melee.attackDamage`; рендереры и модели из пака. `suitType()` у вариантов — `домен:герой/вариант`, как в оригинале.

### Сессия Claude — увеличение: досягаемость, скорость, шаг (ветка `main`)

- По оригиналу увеличенное тело дотягивается дальше (×(1 + 0.35·(масштаб−1))), ходит быстрее (×∛масштаб) и перешагивает блоки высотой до половины масштаба. Урон, здоровье, прыжок, падение и копание уже масштабировались. В клиенте не проверено.

### Сессия Claude — список замечаний: от первого лица и полёт (ветка `main`)

- Слои поверх костюма от первого лица (когти, стальная кожа, свечения) рисовались «детской» моделью рядом с рукой — исправлено.
- Крыло Сокола от первого лица крепится к правой руке, как в оригинале.
- Частицы полёта от третьего лица берутся из реальной позы руки (Black Lightning, Firestorm). Размер пламени booster по умолчанию — 2×4, как в оригинале.
- Креативный полёт не включается в костюмах с собственным полётом и со щупальцами. `flight` (Обсидиан и Anti-Monitor в теневой форме) переписан по `ModifierFlight`. Дальности щупалец совпадают с оригиналом.

### Сессия Claude — список замечаний: оружие и лучи (ветка `main`)

- Клавиша прицела управляет видом оружия; диглы поднимаются обеими руками; винтовка Хроноса держится и стреляет только прицелившись.
- Ближнее оружие на ПКМ — как в оригинале, без подбрасывающего рывка.
- Гарпун: крюк с нитью (`GrapplingHookEntity`), тянет игрока или существо, повторный выстрел связывает. В клиенте проверено подтягивание к стене.
- Убрано принудительное поднятие обеих рук при лучах: позу задаёт анимация костюма.

### Сессия Claude — список замечаний: эффекты и звуки (ветка `main`)

- Дымовые гранаты и стрелы оставляют облако (`thick_smoke`, по `EntitySHThickSmokeFX`).
- Бетаранг и звезда при попадании в блок беззвучны, как в оригинале (`bowhit` — только по существу).
- Паутина перенесена (`WebShotEntity`): ударная, липкая (замедляет), рикошет, очередь из пяти. Раньше вместо них был невидимый луч.

### Сессия Claude — список замечаний: Sentry, Луна, неосязаемость (ветка `main`)

- Sentry: дальний костюм появляется рядом с владельцем; Shift-клик приподнимает на полблока без эффектов полёта.
- Смена измерения ломала все способности: capability инвалидировалась и не создавалась заново (`HeroDataProvider`). Клиенту данные шлются повторно.
- Неосязаемость: от первого лица блоки не закрывают экран и не отсекаются чанки; «абсолютная» пропускает взрывы и любой урон от других.

### Сессия Claude — список замечаний: Обсидиан (ветка `main`)

- Купол — дымчатая сфера по `RenderShadowDome` (вместо колец), растёт сверху вниз и гасится; под ним темнеет свет неба.
- Облака частиц (`PARTICLE_CLOUD`) не рисовались вовсе. Добавлены там же, где в оригинале: цепь и аура телекинеза, вспышка телепортации (телепорт в клиенте не проверен).
- Спидстеры бегают по стоячей воде (скорость ≥4, спринт), как `SpeedsterPerms.WATER_RUN`.

### Сессия Claude — список замечаний: предметы (ветка `main`)

- 27 трюковых стрел оригинала как предметы (лук и колчан их берут; обычный лук — нет). Нет только vial (нужна крафтовая механика зелий). Рецептов стрел нет — только творческий режим.
- Семь творческих вкладок, как в оригинале.
- Значок шлема Zoom в клиенте верный (4 варианта) — замечание не воспроизведено.

### Сессия Claude — способности героев из хиропаков (ветка `main`)

Все клавиши всех героев TG Heroes 5.0.0 нажаты по одной в клиенте (476 пар герой–клавиша). Корневые причины:
- `TransformationModifier` каждый тик выключал щит, луч, клинок, прицел, маску и полёт, пока переключатель трансформации не включён. В оригинале `ModifierTransformation` только ведёт таймер. Сброс убран.
- `world().getEntitiesInRangeOf` и `getContainedEntities` возвращали массив, а скрипты паков вызывают `size()/get()/forEach` (падал тик у s_witch, ultron, storm). Теперь `List`.
Оставшиеся «без реакции» ожидаемы: меню заклинаний открывается на клиенте, изменение размера требует удержания, перезарядка — потраченных патронов, телепорт — взгляда на блок, AIM без слота — это ПКМ оружия. Видимый эффект каждой способности глазами не проверялся.

### Сессия Claude — лук, стрелы, скины, крафты (ветка `main`)

- Выпущенная из составного лука стрела не берёт скорость стрелка (полёт), есть приближение при натяжении.
- Модели всех стрел в полёте и на тетиве по оригинальным `ArrowRenderer`.
- Колесо мыши над костюмом в креативе меняет его вариант.
- Значок шлема Hunter Zolomon — маска Джея Гаррика.
- Рецепты переписаны по `SHRecipes` (включая 27 стрел, парные клинки и пистолеты, цветные диски). Не перенесены рецепты предметов, которых нет в порте: gameboii, журнал метачеловека, авто-колчан, vial/пицца-коробка с начинкой, ледяной слой, зарядка тахионных устройств.
- 23 значка-заглушки заменены оригинальными текстурами.

### Сессия Claude — панель клавиш, руды, верстак (ветка `main`)

- Панель клавиш — по `HudElementKeybinds`; Z + колесо (или Shift + колесо) с луком в руке выбирает стрелу.
- Руды на современном камне и глубинном сланце; вибраниевая — два слоя со свечением.
- Верстак — по `TileEntitySuitFabricator`/`GuiSuitFabricator`: накопитель, ядро костюма, 10 ячеек, печать 1200 тиков, вращающийся предпросмотр, ПКМ по блоку забирает костюм.
- Открытие веток — в базе данных костюмов пустой рукой. Дерево упрощённое (колонки по зависимостям), а не копия `NodeTree` оригинала.
- Содержимое верстаков из старых миров окажется в других ячейках.

### Сессия Claude — недостающие предметы и крафты (ветка `main`)

- Добавлены: стрела с зельем, заряд фейерверка в стреле, автоматический колчан, ледяной слой; рецепты геймбоя, вставки картриджа, журнала метачеловека; картридж в сундуках данжей и пирамид.
- Геймбой, картридж и обе книги были в порте, но после разбиения вкладок попали в «огнестрел»; разнесены по своим.
- Не перенесено: зарядка субатомной батареи в аномалии плотности (рецепты берут обычную батарею), цвета геймбоя внешне не различаются (значок-заглушка), вид геймбоя/кольца Флэша/Velocity-9, токен эксклюзивности, отладочная книга, погасший факел на Луне.

### Сессия Claude — база данных костюмов и достижения (ветка `main`)

- Экран базы данных переделан: вкладки «Костюмы»/«Улучшения», поиск; клик по узлу показывает только его цепочку требований и цену. Это не копия `NodeTree` оригинала.
- `tier1` открывается сам, как в оригинале (`autoUnlock`).
- Рецепты верстака и космического верстака возвращены к `SHRecipes`.
- Достижения оригинала — ванильные advancements (24 шт.). Не перенесены: Batfish и Spodermen (в порте игра без титров и тайника), Black Hole (чёрных дыр нет).

### Сессия Claude — руды под высоты 1.20 (ветка `main`)

По просьбе пользователя верх оригинала умножен на 1,5 (высота мира 256 → 384), дно −64, жил столько, чтобы плотность на уровень осталась: тутридий −64..48 (21), титан −64..48 (7), вибраниум 32..72 (5), карликовая звезда −64..24 (6), этерний −64..−54 (6) и 0..24 (3), оливин −64..72 (редкий).

### Сессия Claude — меню Suit Database по оригиналу (ветка `main`)

`GuiHeroTree`, `NodeTree`, `Node`, `Sidebar`, `GuiSuitDownload` перенесены в `client/suitdata`: шестиугольные узлы, кольцо улучшений, соты узлов и костюмов, фокус на узле с требованиями снизу и открываемым сверху, история, масштаб, отсечение веток, поиск, боковая панель с превью, анимация открытия, два списка накопителя (до 8 костюмов). Выполненные задания узлов синхронизируются клиенту (`fiskheroes:deeds`). Заменяет прежний упрощённый экран.

### Сессия Claude — Suit Fabricator по оригиналу (ветка `main`)

Два блока (на полу или вертикально у стены), модель `ModelSuitFabricator` и свечение, костюм растёт на столе под листом света и двумя лучами, звук печати, редстоун (полный сигнал — печать, сигнал 1 — следующий костюм), компараторы. Верстаки, поставленные до этого, остаются половинками: переставить.

### Сессия Claude — справочник крафтов (ветка `main`)

`client/gui/RecipeGuideScreen` (клавиша J, кнопка «Крафты мода» в инвентаре, верстаке и креативе): все предметы и костюмы с поиском; верстак, печи, сплавная печь, пресс пуль, верстак костюмов, «где взять»; клик по ингредиенту — его рецепт, правый клик — где используется.

### Сессия Claude — дым буста и двигателей по оригиналу (ветка `main`)

`EmitterSmokeParticle`: `MYSTERIO_SMOKE`, `BIG_SMOKE` (свои листы по 12 кадров), `SMOKE`/`SMOKE_SMALL` (ванильные кадры дыма) вместо цветной пыли. Скорость буста проверена в клиенте: 3,7 блока/тик обычное ускорение, 4,9 с бустом — как по формулам оригинала (0.19 / 0.25).

### Сессия Claude — сверка частиц с оригиналом (ветка `main`)

Эмиттеры как `RenderPropParticles`: без `anchor` смещение в блоках (дым Мистерио идёт из-под ног, а не на уровне шеи); вид от первого лица — от глаз, `lockFPYaw`; направление поворачивается по курсу; масштаб героя; создание в начале тика. `EmitterParticle` заменил цветную пыль и ванильные замены: дым, крио, энергодым и вспышка (там «motion» — это цвет), пламя, синее пламя, огненный шар. Ресурсы `data/events/models/sounds/renderers` сверены с оригиналом: отличаются только два намеренных изменения (щит Стрэнджа, глиф Мистерио). Полный визуальный прогон: OK, 150 кадров.
