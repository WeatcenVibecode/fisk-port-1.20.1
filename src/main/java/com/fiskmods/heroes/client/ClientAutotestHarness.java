package com.fiskmods.heroes.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.entity.SentryEntity;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.hero.KeyBindDef;
import com.fiskmods.heroes.common.network.HeroKeyBindPacket;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.network.SyncHeroDataPacket;
import com.fiskmods.heroes.common.projectile.EnergyProjectileEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;

/**
 * Automated visual verification harness activated via {@code -Dfiskheroes.autotest=true}.
 * Creates a flat creative test world, cycles through target suits/abilities, saves screenshots
 * into {@code run/screenshots/}, writes {@code autotest_summary.txt}, and exits cleanly with 0.
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientAutotestHarness {
    private static final Logger LOGGER = LoggerFactory.getLogger("FiskHeroes-Autotest");
    private static final int BASE_MAX_TOTAL_TICKS = 2400;
    private static int maxTotalTicks = BASE_MAX_TOTAL_TICKS;

    private enum Phase {
        IDLE,
        WAIT_TITLE,
        WAIT_WORLD_READY,
        RUNNING_SCENARIO,
        WAIT_CAPTURE,
        WAIT_SAVES_FLUSH,
        DONE
    }

    private record Scenario(
            String fileName,
            String heroId,
            CameraType cameraType,
            float playerYaw,
            float playerPitch,
            int settleTicks,
            @Nullable BiConsumer<ServerPlayer, IHeroData> setup,
            boolean sideView,
            boolean reapply
    ) {
        /**
         * {@code sideView}: the screenshot is taken from an invisible marker entity standing 4 blocks to the player's
         * side and looking at the player. A beam travelling along the normal third-person camera axis collapses to a
         * point (behind) or fills the whole screen (in front), so beams must be judged from the side.
         */
        Scenario(String fileName, String heroId, CameraType cameraType, float playerYaw, float playerPitch,
                 int settleTicks, @Nullable BiConsumer<ServerPlayer, IHeroData> setup) {
            this(fileName, heroId, cameraType, playerYaw, playerPitch, settleTicks, setup, false, true);
        }

        Scenario(String fileName, String heroId, CameraType cameraType, float playerYaw, float playerPitch,
                 int settleTicks, @Nullable BiConsumer<ServerPlayer, IHeroData> setup, boolean sideView) {
            this(fileName, heroId, cameraType, playerYaw, playerPitch, settleTicks, setup, sideView, true);
        }
    }

    private static Phase phase = Phase.IDLE;
    private static int totalTicks = 0;
    private static int phaseTicks = 0;
    private static int scenarioIndex = 0;
    private static boolean scenarioArmed = false;
    private static List<Scenario> scenarios = List.of();
    private static final List<String> capturedFiles = new ArrayList<>();
    private static final List<Integer> spawnedEntityIds = new ArrayList<>();
    private static final AtomicInteger pendingSaves = new AtomicInteger(0);
    private static volatile @Nullable String pendingCaptureFileName = null;

    static {
        if (isEnabled()) {
            phase = Phase.WAIT_TITLE;
        }
    }

    private ClientAutotestHarness() {}

    public static boolean isEnabled() {
        return Boolean.parseBoolean(System.getProperty("fiskheroes.autotest", "false"));
    }

    public static List<String> parseSuitList(@Nullable String raw) {
        List<String> result = new ArrayList<>();
        if (raw == null || raw.isBlank()) {
            return result;
        }
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (!isEnabled() || event.phase != TickEvent.Phase.END || phase == Phase.DONE) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        totalTicks++;
        phaseTicks++;

        if (totalTicks > maxTotalTicks) {
            LOGGER.warn("[FiskHeroes-Autotest] Safety timeout reached after {} ticks. Writing summary and shutting down.", totalTicks);
            writeSummary(mc, "TIMEOUT");
            phase = Phase.DONE;
            mc.stop();
            return;
        }

        if (mc.level != null && mc.screen instanceof PauseScreen) {
            mc.setScreen(null);
        }

        switch (phase) {
            case IDLE -> phase = Phase.WAIT_TITLE;
            case WAIT_TITLE -> {
                mc.options.pauseOnLostFocus = false;
                // A fresh run/ directory shows the first-launch accessibility onboarding screen instead of
                // the title screen, which used to stall the whole harness until the safety timeout.
                if (mc.getOverlay() == null && mc.screen != null && !(mc.screen instanceof TitleScreen)) {
                    mc.options.onboardAccessibility = false;
                    mc.options.save();
                    mc.setScreen(new TitleScreen());
                }
                if (mc.getOverlay() == null && mc.screen instanceof TitleScreen && phaseTicks >= 20) {
                    scenarios = buildScenarios();
                    // Safety timeout scales with the number of scenarios (e.g. a 67-suit sweep is ~130 shots).
                    maxTotalTicks = Math.max(BASE_MAX_TOTAL_TICKS, 1500 + scenarios.size() * 45
                            + scenarios.stream().mapToInt(sc -> sc.settleTicks() > 100 ? sc.settleTicks() : 0).sum());
                    scenarioIndex = 0;
                    scenarioArmed = false;
                    capturedFiles.clear();
                    pendingCaptureFileName = null;

                    String levelName = "fiskheroes_autotest_" + (System.currentTimeMillis() % 100000L);
                    LOGGER.info("[FiskHeroes-Autotest] Creating flat test world '{}'", levelName);
                    GameRules rules = new GameRules();
                    rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                    rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
                    rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                    LevelSettings settings = new LevelSettings(
                            levelName,
                            GameType.CREATIVE,
                            false,
                            Difficulty.PEACEFUL,
                            true,
                            rules,
                            WorldDataConfiguration.DEFAULT
                    );
                    WorldOptions worldOptions = new WorldOptions(12345L, false, false);
                    mc.createWorldOpenFlows().createFreshLevel(
                            levelName,
                            settings,
                            worldOptions,
                            reg -> reg.registryOrThrow(Registries.WORLD_PRESET)
                                    .getHolderOrThrow(WorldPresets.FLAT)
                                    .value()
                                    .createWorldDimensions()
                    );
                    phase = Phase.WAIT_WORLD_READY;
                    phaseTicks = 0;
                }
            }
            case WAIT_WORLD_READY -> {
                if (mc.level != null && mc.player != null && mc.getSingleplayerServer() != null && mc.screen == null) {
                    if (phaseTicks == 15) {
                        IntegratedServer server = mc.getSingleplayerServer();
                        server.execute(() -> {
                            ServerPlayer sp = server.getPlayerList().getPlayers().isEmpty()
                                    ? null : server.getPlayerList().getPlayers().get(0);
                            if (sp != null) {
                                ServerLevel sl = sp.serverLevel();
                                sl.setDayTime(6000L);
                                sl.setWeatherParameters(100000, 0, false, false);
                                sp.teleportTo(sl, 0.5, -60.0, 0.5, 0.0f, 10.0f);
                            }
                        });
                    }
                    if (phaseTicks >= 45) {
                        phase = Phase.RUNNING_SCENARIO;
                        phaseTicks = 0;
                        scenarioArmed = false;
                    }
                }
            }
            case RUNNING_SCENARIO -> {
                if (scenarioIndex >= scenarios.size()) {
                    phase = Phase.WAIT_SAVES_FLUSH;
                    phaseTicks = 0;
                    break;
                }
                Scenario scenario = scenarios.get(scenarioIndex);
                if (scenarioArmed && phaseTicks % 10 == 0) {
                    logSounds(mc, scenario.fileName(), phaseTicks);
                }
                if (scenarioArmed && FlightAutotestScript.isScripted(scenario.fileName())) {
                    FlightAutotestScript.tick(mc, phaseTicks, scenario.fileName());
                }
                // A player only walks while it is the camera, so walking shots move to the side camera at the last moment
                if (scenarioArmed && scenario.sideView() && cameraMarkerId >= 0 && mc.level != null
                        && ((!scenario.fileName().startsWith("walk_") && !scenario.fileName().startsWith("flight_glide"))
                                || (scenario.fileName().startsWith("flight_glide") && phaseTicks >= 45)
                                || phaseTicks >= scenario.settleTicks() - 1)) {
                    Entity marker = mc.level.getEntity(cameraMarkerId);
                    if (marker != null && mc.getCameraEntity() != marker) {
                        mc.options.setCameraType(CameraType.FIRST_PERSON);
                        mc.setCameraEntity(marker);
                        mc.gameRenderer.setRenderHand(false);
                    }
                    // Walking scenarios: the side camera keeps pace with the player
                    // Gliding scenarios: the side camera flies alongside at the height of the lying body
                    if (marker != null && mc.player != null && scenario.fileName().startsWith("flight_glide")) {
                        marker.xo = marker.getX();
                        marker.yo = marker.getY();
                        marker.zo = marker.getZ();
                        marker.setPos(mc.player.getX() + 3.5, mc.player.getY() - 1.3, mc.player.getZ() + 0.6);
                    }
                    if (marker != null && mc.player != null && scenario.fileName().startsWith("walk_")) {
                        marker.xo = marker.getX();
                        marker.zo = marker.getZ();
                        marker.setPos(mc.player.getX() + 4.0, marker.getY(), mc.player.getZ());
                    }
                }
                if (!scenarioArmed) {
                    scenarioArmed = true;
                    phaseTicks = 0;
                    armScenario(mc, scenario);
                } else if (scenario.reapply() && phaseTicks == Math.max(6, scenario.settleTicks() - 8)) {
                    reapplyScenarioData(mc, scenario);
                } else if (phaseTicks >= scenario.settleTicks()) {
                    logClientState(mc, scenario);
                    pendingCaptureFileName = scenario.fileName();
                    phase = Phase.WAIT_CAPTURE;
                    phaseTicks = 0;
                }
            }
            case WAIT_CAPTURE -> {
                if (pendingCaptureFileName == null) {
                    scenarioIndex++;
                    scenarioArmed = false;
                    phase = Phase.RUNNING_SCENARIO;
                    phaseTicks = 0;
                }
            }
            case WAIT_SAVES_FLUSH -> {
                if (pendingSaves.get() <= 0 || phaseTicks >= 60) {
                    writeSummary(mc, "OK");
                    LOGGER.info("[FiskHeroes-Autotest] Completed {} scenarios cleanly. Stopping client.", capturedFiles.size());
                    phase = Phase.DONE;
                    mc.stop();
                }
            }
            case DONE -> {
                // Waiting for shutdown
            }
        }
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (!isEnabled() || event.phase != TickEvent.Phase.END) {
            return;
        }
        String fileName = pendingCaptureFileName;
        if (fileName == null) {
            return;
        }
        pendingCaptureFileName = null;

        Minecraft mc = Minecraft.getInstance();
        pendingSaves.incrementAndGet();
        capturedFiles.add(fileName);
        Screenshot.grab(mc.gameDirectory, fileName, mc.getMainRenderTarget(), msg -> {
            pendingSaves.decrementAndGet();
            LOGGER.info("[FiskHeroes-Autotest] Saved screenshot '{}'", fileName);
        });
    }

    /** Logs the client-side hero data that drives poses/beams, so a bad screenshot can be explained from latest.log. */
    /** Sound events playing right now, to see that loops last as long as their action does. */
    private static void logSounds(Minecraft mc, String fileName, int t) {
        var sounds = com.fiskmods.heroes.client.sound.ClientSounds.active();
        if (sounds.isEmpty()) {
            return;
        }
        StringBuilder out = new StringBuilder();
        for (var sound : sounds) {
            out.append(String.format(java.util.Locale.ROOT, " %s[t=%d,vol=%.2f,pitch=%.2f,live=%b]", sound.def().id().getPath(),
                    sound.ticksPlaying(), sound.currentVolume(), sound.currentPitch(), mc.getSoundManager().isActive(sound)));
        }
        LOGGER.info("SOUNDS {} t={}{}", fileName, t, out);
    }

    private static void logClientState(Minecraft mc, Scenario scenario) {
        if (mc.player == null) {
            return;
        }
        if (mc.level != null) {
            int projectiles = 0;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof EnergyProjectileEntity) {
                    projectiles++;
                }
            }
            LOGGER.info("[FiskHeroes-Autotest] {} energy projectile entities in view of the client level", projectiles);
        }
        HeroDataProvider.get(mc.player).ifPresent(d -> LOGGER.info(
                "[FiskHeroes-Autotest] state {} hero={} aiming={} aiming_timer={} aimed_timer={} energy_projection={} "
                        + "beam_shooting={} beam_charge={} nanites={} nanite_timer={} shield={} blade={}",
                scenario.fileName(), scenario.heroId(),
                d.getBoolean("fiskheroes:aiming"), d.getFloat("fiskheroes:aiming_timer"), d.getFloat("fiskheroes:aimed_timer"),
                d.getBoolean("fiskheroes:energy_projection"), d.getBoolean("fiskheroes:beam_shooting"),
                d.getFloat("fiskheroes:beam_charge"), d.getBoolean("fiskheroes:dyn/nanites"),
                d.getFloat("fiskheroes:dyn/nanite_timer"), d.getBoolean("fiskheroes:shield"), d.getBoolean("fiskheroes:blade")));
        var cape = com.fiskmods.heroes.client.render.effect.CapeSimulation.peek(mc.player);
        if (cape != null) {
            LOGGER.info("[FiskHeroes-Autotest] cape {} angle={} curve={} flare={} bodyPitch={}", scenario.fileName(),
                    cape.angle(1.0f), cape.curve(1.0f), cape.flare(1.0f),
                    com.fiskmods.heroes.client.render.BodyTransformHook.bodyPitch(mc.player));
        }
        HeroDataProvider.get(mc.player).ifPresent(d -> LOGGER.info(
                "[FiskHeroes-Autotest] tentacles {} on={} timer={} grab_id={} grab_timer={} jab_timer={} strike_charge={} strike_timer={}",
                scenario.fileName(), d.getBoolean("fiskheroes:tentacles"), d.getFloat("fiskheroes:tentacles_timer"),
                d.getRaw("fiskheroes:tentacle_grab_id"), d.getFloat("fiskheroes:tentacle_grab_timer"),
                d.getFloat("fiskheroes:tentacle_jab_timer"), d.getFloat("fiskheroes:tentacle_strike_charge"),
                d.getFloat("fiskheroes:tentacle_strike_timer")));
    }

    private static volatile int cameraMarkerId = -1;

    private static void armScenario(Minecraft mc, Scenario scenario) {
        cameraMarkerId = -1;
        FlightAutotestScript.releaseKeys(mc);
        // Long-lived particles of the previous scenario (Geomancer's earthquake smoke) must not leak into this frame.
        if (mc.level != null) {
            mc.particleEngine.setLevel(mc.level); // drops all live particles
        }
        mc.gameRenderer.setRenderHand(true);
        if (mc.player != null) {
            mc.setCameraEntity(mc.player);
        }
        mc.options.setCameraType(scenario.cameraType());
        mc.options.hideGui = false;
        if (mc.player != null) {
            mc.player.setYRot(scenario.playerYaw());
            mc.player.setYHeadRot(scenario.playerYaw());
            mc.player.setYBodyRot(scenario.playerYaw());
            mc.player.setXRot(scenario.playerPitch());
        }

        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            List<ServerPlayer> players = server.getPlayerList().getPlayers();
            if (players.isEmpty()) {
                return;
            }
            ServerPlayer sp = players.get(0);
            ServerLevel sl = sp.serverLevel();

            for (int id : spawnedEntityIds) {
                Entity existing = sl.getEntity(id);
                if (existing != null) {
                    existing.discard();
                }
            }
            spawnedEntityIds.clear();
            // Entities spawned by abilities themselves (sentries, projectiles) must not leak into the next shot.
            for (Entity e : sl.getAllEntities()) {
                if (e instanceof SentryEntity || e instanceof EnergyProjectileEntity) {
                    e.discard();
                }
            }

            sp.teleportTo(sl, 0.5, -60.0, 0.5, scenario.playerYaw(), scenario.playerPitch());

            if (scenario.sideView()) {
                // Player faces +Z (yaw 0); the marker stands at +X looking west (yaw 90) at roughly chest height.
                net.minecraft.world.entity.decoration.ArmorStand marker =
                        new net.minecraft.world.entity.decoration.ArmorStand(sl, 4.5, -60.4, 0.5);
                marker.setInvisible(true);
                marker.setNoGravity(true);
                marker.setSilent(true);
                marker.moveTo(4.5, -60.4, 0.5, 90.0f, 0.0f);
                marker.setYHeadRot(90.0f);
                if (sl.addFreshEntity(marker)) {
                    spawnedEntityIds.add(marker.getId());
                    cameraMarkerId = marker.getId();
                }
            }

            // Weapon scenarios wear no suit and arm themselves; nothing held carries over between shots
            sp.getInventory().clearContent();
            if (scenario.heroId().isEmpty()) {
                applyScenarioData(sp, scenario, true, true);
                return;
            }

            Hero hero = HeroRegistry.findByNameOrAlias(scenario.heroId());
            if (hero == null) {
                LOGGER.warn("[FiskHeroes-Autotest] Unknown hero '{}'", scenario.heroId());
                return;
            }
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot.getType() == EquipmentSlot.Type.ARMOR) {
                    sp.setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
                }
            }
            for (EquipmentSlot slot : hero.getRequiredSlots()) {
                sp.setItemSlot(slot, SuperheroArmorItem.createSuitPiece(hero, slot));
            }

            applyScenarioData(sp, scenario, true, true);
        });
    }

    private static Scenario weaponScenario(String fileName, int ticks) {
        return new Scenario(fileName, "", CameraType.FIRST_PERSON, 0.0f, 0.0f, ticks, null, false, false);
    }

    /** Weapon each aiming hero must hold for its "Aim" key to work. */
    private static final java.util.Map<String, String> HELD_ITEMS = java.util.Map.of(
            "captain_cold", "cold_gun",
            "chronos", "chronos_rifle",
            "heatwave", "heat_gun",
            "rip_hunter", "rip_hunters_gun",
            "deadpool_xmen", "desert_eagle",
            "deathstroke_dceu", "desert_eagle",
            "wild_dog", "desert_eagle",
            "falcon", "beretta_93r");

    private static void applyScenarioData(ServerPlayer sp, Scenario scenario, boolean runSetup, boolean wipeAll) {
        HeroDataProvider.get(sp).ifPresent(data -> {
            // Wipe EVERY hero data key (persistent toggles such as intangibility/invisibility leaked between scenarios).
            // Only on the first application: the re-application a few ticks before the screenshot must keep the
            // state accumulated by the modifiers (beam charge etc.).
            if (wipeAll) {
                for (String key : new java.util.ArrayList<>(data.getAll().keySet())) {
                    data.set(key, null, false);
                }
                // The removals travel as "__NULL__" entries; the client keeps stale values otherwise.
                ModNetwork.sendToPlayer(sp, new SyncHeroDataPacket(sp.getId(), data.popDirtyTag()));
            }
            resetHeroState(data);
            if (scenario.setup() != null && runSetup) {
                scenario.setup().accept(sp, data);
            }
            ModNetwork.sendToPlayer(sp, new SyncHeroDataPacket(sp.getId(), data.serializeNBT()));
        });
    }

    /**
     * Server-side re-application of a scenario's hero data a few ticks before the screenshot. Without it the first
     * scenario of a run could end up with its data (e.g. {@code aiming}) wiped by the post-join sync, producing a
     * screenshot of an idle hero (seen as "Mysterio beam not visible").
     */
    private static void reapplyScenarioData(Minecraft mc, Scenario scenario) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            List<ServerPlayer> players = server.getPlayerList().getPlayers();
            if (!players.isEmpty()) {
                ServerPlayer sp = players.get(0);
                // setup() may spawn entities (bolt, sentry); drop them first so they are not duplicated.
                ServerLevel sl = sp.serverLevel();
                spawnedEntityIds.removeIf(id -> {
                    if (id == cameraMarkerId) {
                        return false;
                    }
                    Entity existing = sl.getEntity(id);
                    if (existing != null) {
                        existing.discard();
                    }
                    return true;
                });
                applyScenarioData(sp, scenario, true, false);
            }
        });
    }

    private static void resetHeroState(IHeroData data) {
        data.set("fiskheroes:mask_open", false, true);
        data.set("fiskheroes:mask_open_timer", 0.0f, true);
        data.set("fiskheroes:mask_open_timer2", 0.0f, true);
        data.set("fiskheroes:suit_open_timer", 0.0f, true);
        data.set("fiskheroes:aiming", false, true);
        data.set("fiskheroes:aiming_timer", 0.0f, true);
        data.set("fiskheroes:aimed_timer", 0.0f, true);
        data.set("fiskheroes:shield", false, true);
        data.set("fiskheroes:shield_timer", 0.0f, true);
        data.set("fiskheroes:shield_blocking", false, true);
        data.set("fiskheroes:shield_blocking_timer", 0.0f, true);
        data.set("fiskheroes:blade", false, true);
        data.set("fiskheroes:blade_timer", 0.0f, true);
        data.set("fiskheroes:beam_charging", false, true);
        data.set("fiskheroes:beam_shooting", false, true);
        data.set("fiskheroes:beam_charge", 0.0f, true);
        data.set("fiskheroes:beam_shoot_ticks", 0, true);
        data.set("fiskheroes:beam_shooting_timer", 0.0f, true);
        data.set("fiskheroes:energy_projection", false, true);
        data.set("fiskheroes:energy_projection_timer", 0.0f, true);
        data.set("fiskheroes:spell_menu", false, true);
        data.set("fiskheroes:dyn/nanites", false, true);
        data.set("fiskheroes:dyn/nanite_timer", 0.0f, true);
        data.set("fiskheroes:dyn/nanite_cooldown", 0.0f, true);
    }

    /** Optional {@code -Dfiskheroes.autotest.only=03,07} filter: keep scenarios whose file name contains any token. */
    private static List<Scenario> buildScenarios() {
        if (FlightAutotestScript.enabled()) {
            return List.of(new Scenario("flight_" + FlightAutotestScript.hero() + ".png", FlightAutotestScript.hero(),
                    CameraType.THIRD_PERSON_BACK, 0.0f, 0.0f, 345, null, false, false));
        }

        List<Scenario> all = buildAllScenarios();
        List<String> only = parseSuitList(System.getProperty("fiskheroes.autotest.only", ""));
        if (only.isEmpty()) {
            return all;
        }
        List<Scenario> filtered = new ArrayList<>();
        for (Scenario sc : all) {
            for (String token : only) {
                if (sc.fileName().contains(token)) {
                    filtered.add(sc);
                    break;
                }
            }
        }
        return filtered;
    }

    /**
     * {@code -Dfiskheroes.autotest.abilities=all|hero1,hero2}: for every hero and every key-bind slot one side-view
     * screenshot taken while that slot is held (simulated through {@link HeroKeyBindPacket#apply}). Any exception in
     * a modifier tick/key handler crashes the integrated server, so a clean run is a smoke test of all abilities.
     */
    private static List<Scenario> buildAbilityScenarios(List<String> heroes) {
        List<String> ids = new ArrayList<>();
        if (heroes.size() == 1 && "all".equalsIgnoreCase(heroes.get(0))) {
            for (Hero h : HeroRegistry.getAll()) {
                ids.add(h.getId().toString());
            }
        } else {
            ids.addAll(heroes);
        }
        List<Scenario> list = new ArrayList<>();
        int idx = 1;
        for (String id : ids) {
            Hero hero = HeroRegistry.findByNameOrAlias(id);
            if (hero == null) {
                LOGGER.warn("[FiskHeroes-Autotest] Unknown hero '{}' for abilities mode", id);
                continue;
            }
            java.util.TreeMap<Integer, List<String>> bySlot = new java.util.TreeMap<>();
            for (KeyBindDef def : hero.getKeyBinds()) {
                bySlot.computeIfAbsent(def.slot(), k -> new ArrayList<>()).add(def.id());
            }
            boolean naniteSuit = id.contains("mk50") || id.contains("mk85");
            for (var entry : bySlot.entrySet()) {
                int slot = entry.getKey();
                String label = String.join("+", entry.getValue()).toLowerCase(java.util.Locale.ROOT)
                        .replaceAll("[^a-z0-9_+]", "_");
                String fileName = String.format("autotest_%03d_%s_slot%d_%s.png", idx++,
                        hero.getId().getPath(), slot, label);
                final String heldItemId = HELD_ITEMS.get(hero.getId().getPath());
                final boolean shieldPrerequisite = "doctor_strange".equals(hero.getId().getPath());
                final boolean tentaclesPrerequisite = "doctor_octopus".equals(hero.getId().getPath()) && slot != 5;
                list.add(new Scenario(fileName, hero.getId().toString(), CameraType.FIRST_PERSON, 0.0f, 0.0f, 34,
                        (sp, data) -> {
                            if (naniteSuit) {
                                data.set("fiskheroes:dyn/nanites", true, true);
                                data.set("fiskheroes:dyn/nanite_timer", 1.0f, true);
                            }
                            if (slot == bySlot.firstKey()) {
                                // Tier protection check: 10 points of generic damage should arrive as 10 * (1 - protection).
                                sp.setHealth(sp.getMaxHealth());
                                sp.invulnerableTime = 0;
                                net.minecraft.world.level.GameType mode = sp.gameMode.getGameModeForPlayer();
                                sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                                float before = sp.getHealth();
                                sp.hurt(sp.damageSources().cactus(), 10.0f); // generic damage bypasses armor (and tiers) in both versions
                                sp.setGameMode(mode);
                                LOGGER.info("[FiskHeroes-Autotest] TIERCHECK hero={} tier={} taken={} expected={}",
                                        hero.getId().getPath(), hero.getTier(), before - sp.getHealth(),
                                        10.0f * (1.0f - (float) com.fiskmods.heroes.common.hero.TierProtection.protection(hero.getTier())));
                                sp.setHealth(sp.getMaxHealth());
                                sp.invulnerableTime = 0;
                            }
                            // Aim/reload need the weapon in hand (canAim checks the held item); everyone else holds nothing.
                            sp.setItemSlot(EquipmentSlot.MAINHAND, heldItemId == null
                                    ? net.minecraft.world.item.ItemStack.EMPTY
                                    : new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM
                                            .get(new net.minecraft.resources.ResourceLocation("fiskheroes", heldItemId))));
                            if (shieldPrerequisite) {
                                data.set("fiskheroes:shield", true, true);
                            }
                            if (tentaclesPrerequisite && (slot == 1 || slot == 2)) {
                                spawnTentacleTarget(sp);
                            }
                            if (tentaclesPrerequisite) {
                                // Jab/grab/strike only work with deployed tentacles; slot 5 is the deploy toggle itself.
                                data.set("fiskheroes:tentacles", true, true);
                                data.set("fiskheroes:tentacles_timer", 1.0f, true);
                                data.set("fiskheroes:tentacle_extend_timer", 1.0f, true);
                            }
                            for (int k = 0; k <= 9; k++) {
                                HeroKeyBindPacket.apply(sp, new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.ABILITY_SLOT, k, false));
                            }
                            HeroKeyBindPacket.apply(sp, new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.ABILITY_SLOT, slot, true));
                        }, true, false));
            }
            if ("doctor_octopus".equals(hero.getId().getPath())) {
                list.add(new Scenario(String.format("autotest_%03d_doctor_octopus_slot1_jab_extended.png", idx++),
                        hero.getId().toString(), CameraType.FIRST_PERSON, 0.0f, 0.0f, 4,
                        (sp, data) -> {
                            data.set("fiskheroes:tentacles", true, true);
                            data.set("fiskheroes:tentacles_timer", 1.0f, true);
                            data.set("fiskheroes:tentacle_extend_timer", 1.0f, true);
                            spawnTentacleTarget(sp);
                            HeroKeyBindPacket.apply(sp, new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.ABILITY_SLOT, 1, true));
                        }, true, false));
                // Quick strike: press+release in one tick, short settle so the lunge (10 ticks) is still in progress.
                list.add(new Scenario(String.format("autotest_%03d_doctor_octopus_slot3_strike_lunge.png", idx++),
                        hero.getId().toString(), CameraType.FIRST_PERSON, 0.0f, 0.0f, 5,
                        (sp, data) -> {
                            data.set("fiskheroes:tentacles", true, true);
                            data.set("fiskheroes:tentacles_timer", 1.0f, true);
                            data.set("fiskheroes:tentacle_extend_timer", 1.0f, true);
                            spawnTentacleTarget(sp);
                            HeroKeyBindPacket.apply(sp, new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.ABILITY_SLOT, 3, true));
                            HeroKeyBindPacket.apply(sp, new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.ABILITY_SLOT, 3, false));
                        }, true, false));
            }
        }
        return list;
    }

    /** A motionless villager (tall enough to be hit by the eye-height ray) 3 blocks in front of the player: target for tentacle jab / grab / strike. */
    private static void spawnTentacleTarget(ServerPlayer sp) {
        // A passive mob: hostile ones are despawned at once on the peaceful difficulty of the test world.
        net.minecraft.world.entity.npc.Villager dummy = new net.minecraft.world.entity.npc.Villager(
                net.minecraft.world.entity.EntityType.VILLAGER, sp.level());
        dummy.setNoAi(true);
        dummy.setSilent(true);
        dummy.setInvulnerable(true);
        dummy.setPersistenceRequired();
        dummy.moveTo(0.5, -60.0, 3.5, 180.0f, 0.0f);
        boolean added = sp.level().addFreshEntity(dummy);
        LOGGER.info("[FiskHeroes-Autotest] tentacle target villager added={} pos={}", added, dummy.position());
        if (added) {
            spawnedEntityIds.add(dummy.getId());
        }
    }

    /**
     * {@code -Dfiskheroes.autotest.visual=true}: the visual regression suite. Every shot is tied to a behaviour of the original
     * 1.7.10 mod that users reported (see VISUAL_AUTOTEST.md): flight poses, first-person arms/beams, shield state, cape lift
     * while walking, crab cannon from several sides, MK85 back construction, Doctor Octopus tentacle modes.
     */
    private static List<Scenario> buildVisualSuite() {
        List<Scenario> list = new ArrayList<>();
        java.util.function.BiConsumer<ServerPlayer, IHeroData> nanites = (sp, data) -> {
            data.set("fiskheroes:dyn/nanites", true, true);
            data.set("fiskheroes:dyn/nanite_timer", 1.0f, true);
        };
        java.util.function.BiConsumer<ServerPlayer, IHeroData> charged = (sp, data) -> {
            nanites.accept(sp, data);
            data.set("fiskheroes:beam_charging", true, true);
            data.set("fiskheroes:beam_shooting", true, true);
            data.set("fiskheroes:beam_shooting_timer", 1.0f, true);
            data.set("fiskheroes:beam_shoot_ticks", 40, true);
            data.set("fiskheroes:beam_charge", 1.0f, true);
        };
        java.util.function.BiConsumer<ServerPlayer, IHeroData> tentacles = (sp, data) -> {
            data.set("fiskheroes:tentacles", true, true);
            data.set("fiskheroes:tentacles_timer", 1.0f, true);
            data.set("fiskheroes:tentacle_extend_timer", 1.0f, true);
        };

        // Web slinging and ceiling crawling (scripted input, see WebAutotestScript)
        list.add(new Scenario("web_swing_3p.png", "fiskheroes:spider_man", CameraType.THIRD_PERSON_BACK, 0.0f, -40.0f, 64, null, false, false));
        list.add(new Scenario("web_swing_fp.png", "fiskheroes:spider_man", CameraType.FIRST_PERSON, 0.0f, -40.0f, 64, null, false, false));
        list.add(new Scenario("web_ceiling_3p.png", "fiskheroes:spider_man", CameraType.THIRD_PERSON_BACK, 0.0f, -70.0f, 70, null, false, false));
        list.add(new Scenario("web_ceiling_fp.png", "fiskheroes:spider_man", CameraType.FIRST_PERSON, 0.0f, -70.0f, 70, null, false, false));
        list.add(new Scenario("web_zip_3p.png", "fiskheroes:spider_man", CameraType.THIRD_PERSON_BACK, 0.0f, -20.0f, 34, null, false, false));
        list.add(new Scenario("sentry_iron_man_3p.png", "fiskheroes:iron_man", CameraType.THIRD_PERSON_BACK, 0.0f, 0.0f, 80, null, false, false));

        // FiskTag weapons without a suit (scripted, several shots per scenario, see WeaponAutotestScript)
        for (String weapon : WeaponAutotestScript.WEAPONS) {
            list.add(weaponScenario("weapon_" + weapon + ".png", 34));
        }
        list.add(weaponScenario("weapon_scope_sniper.png", 40));
        list.add(weaponScenario("weapon_scope_rifle.png", 40));
        list.add(weaponScenario("weapon_shot_rifle.png", 20));
        list.add(weaponScenario("weapon_shot_sniper.png", 20));
        list.add(weaponScenario("weapon_shot_pistols_fp.png", 20));
        list.add(weaponScenario("weapon_gui.png", 24));
        list.add(weaponScenario("weapon_ground.png", 30));

        // The suit weapons, alone, as pairs, in use, firing and repainted by a suit's livery
        for (String item : WeaponAutotestScript.HERO_WEAPONS) {
            list.add(weaponScenario("weapon_hero_" + item + ".png", 34));
        }
        for (String item : new String[]{"katana", "tactical_tonfa", "desert_eagle"}) {
            list.add(weaponScenario("weapon_hero_" + item + "_dual.png", 34));
        }
        for (String item : new String[]{"compound_bow", "captain_americas_shield", "cold_gun"}) {
            list.add(new Scenario("weapon_use_" + item + ".png", "fiskheroes:dark_archer", CameraType.FIRST_PERSON,
                    0.0f, 0.0f, 34, null, false, false));
        }
        list.add(weaponScenario("weapon_fire_desert_eagle.png", 20));
        for (String[] livery : new String[][]{{"katana", "deathstroke_dceu"},
                {"katana_dual", "deadpool_xmen"}, {"desert_eagle", "deathstroke_dceu"}, {"compound_bow", "arsenal"}}) {
            list.add(new Scenario("weapon_livery_" + livery[0] + "__" + livery[1] + ".png", "fiskheroes:" + livery[1],
                    CameraType.FIRST_PERSON, 0.0f, 0.0f, 34, null, false, false));
        }
        // The weapons stored in the suits, and the menu of a suit with two
        for (String hero : new String[]{"captain_america", "deathstroke_dceu", "deadpool_xmen", "batman_dceu",
                "black_canary", "rupture", "chronos", "captain_cold", "heatwave", "rip_hunter", "wild_dog"}) {
            list.add(new Scenario("weapon_suit_" + hero + ".png", "fiskheroes:" + hero, CameraType.FIRST_PERSON,
                    0.0f, 0.0f, 66, null, false, false));
        }
        list.add(new Scenario("weapon_menu_deathstroke_dceu.png", "fiskheroes:deathstroke_dceu", CameraType.FIRST_PERSON,
                0.0f, 0.0f, 30, null, false, false));
        list.add(weaponScenario("weapon_hero_gui.png", 24));
        list.add(weaponScenario("weapon_hero_ground.png", 30));
        for (String hero : new String[]{"batman_dceu", "spider_man"}) {
            list.add(new Scenario("weapon_wheel_" + hero + ".png", "fiskheroes:" + hero, CameraType.FIRST_PERSON, 0.0f, 0.0f,
                    46, null, false, false));
        }

        // Flight (scripted input, several shots per scenario, see FlightAutotestScript)
        list.add(new Scenario("flight_speed_the_flash.png", "fiskheroes:the_flash", CameraType.THIRD_PERSON_BACK, 0.0f, 0.0f, 260, null, false, false));
        list.add(new Scenario("flight_iron_man_3p.png", "fiskheroes:iron_man", CameraType.THIRD_PERSON_BACK, 0.0f, 0.0f, 345, null, false, false));
        list.add(new Scenario("flight_iron_man_fp.png", "fiskheroes:iron_man", CameraType.FIRST_PERSON, 0.0f, 0.0f, 345, null, false, false));
        list.add(new Scenario("flight_mk85_3p.png", "fiskheroes:iron_man_mk85", CameraType.THIRD_PERSON_BACK, 0.0f, 0.0f, 345, nanites, false, false));
        list.add(new Scenario("flight_falcon_3p.png", "fiskheroes:falcon", CameraType.THIRD_PERSON_BACK, 0.0f, 0.0f, 345, null, false, false));

        list.add(new Scenario("flight_mysterio_3p.png", "fiskheroes:mysterio", CameraType.THIRD_PERSON_BACK, 0.0f, 0.0f, 150, null, false, false));
        list.add(new Scenario("flight_landing_iron_man.png", "fiskheroes:iron_man", CameraType.THIRD_PERSON_BACK, 0.0f, 0.0f, 120, null, false, false));
        list.add(new Scenario("flight_catch_strange.png", "fiskheroes:doctor_strange", CameraType.THIRD_PERSON_BACK, 0.0f, 10.0f, 60, null, false, false));
        list.add(new Scenario("flight_glide_batman.png", "fiskheroes:batman_dceu", CameraType.FIRST_PERSON, 0.0f, 10.0f, 90, null, true, false));
        list.add(new Scenario("flight_glide_spider.png", "fiskheroes:spider_man", CameraType.FIRST_PERSON, 0.0f, 10.0f, 90, null, true, false));

        // Cape / limbs while walking and sprinting
        list.add(new Scenario("walk_mysterio_cape_back.png", "fiskheroes:mysterio", CameraType.THIRD_PERSON_BACK, 0.0f, 10.0f, 90, null, false, false));
        list.add(new Scenario("walk_iron_man_back.png", "fiskheroes:iron_man", CameraType.THIRD_PERSON_BACK, 0.0f, 10.0f, 90, null, false, false));

        // Side view while walking: the cape lift angle is only visible from the side
        list.add(new Scenario("walk_mysterio_cape_side.png", "fiskheroes:mysterio", CameraType.FIRST_PERSON, 0.0f, 0.0f, 50, null, true, false));

        // Shield: idle must not look "blocking"; blocking pose only while shield_blocking is set (RMB hold)
        for (CameraType cam : new CameraType[]{CameraType.THIRD_PERSON_FRONT, CameraType.FIRST_PERSON}) {
            String tag = cam == CameraType.FIRST_PERSON ? "fp" : "front";
            list.add(new Scenario("vis_mk85_shield_idle_" + tag + ".png", "fiskheroes:iron_man_mk85", cam, 0.0f, 0.0f, 24,
                    (sp, data) -> {
                        nanites.accept(sp, data);
                        data.set("fiskheroes:shield", true, true);
                        data.set("fiskheroes:shield_timer", 1.0f, true);
                    }));
            list.add(new Scenario("vis_mk85_shield_block_" + tag + ".png", "fiskheroes:iron_man_mk85", cam, 0.0f, 0.0f, 24,
                    (sp, data) -> {
                        nanites.accept(sp, data);
                        data.set("fiskheroes:shield", true, true);
                        data.set("fiskheroes:shield_timer", 1.0f, true);
                        data.set("fiskheroes:shield_blocking", true, true);
                        data.set("fiskheroes:shield_blocking_timer", 1.0f, true);
                    }));
        }

        // Doctor Strange's mandala shields (shape rings)
        for (CameraType cam : new CameraType[]{CameraType.THIRD_PERSON_FRONT, CameraType.FIRST_PERSON}) {
            String tag = cam == CameraType.FIRST_PERSON ? "fp" : "front";
            list.add(new Scenario("vis_strange_shield_block_" + tag + ".png", "fiskheroes:doctor_strange", cam, 0.0f, 0.0f, 30,
                    (sp, data) -> {
                        data.set("fiskheroes:shield", true, true);
                        data.set("fiskheroes:shield_timer", 1.0f, true);
                        data.set("fiskheroes:shield_blocking", true, true);
                        data.set("fiskheroes:shield_blocking_timer", 1.0f, true);
                    }));
        }

        // Crab cannon from several sides + first person
        java.util.function.BiConsumer<ServerPlayer, IHeroData> cannon = (sp, data) -> {
            nanites.accept(sp, data);
            data.set("fiskheroes:aiming", true, true);
            data.set("fiskheroes:aiming_timer", 1.0f, true);
            data.set("fiskheroes:aimed_timer", 1.0f, true);
        };
        list.add(new Scenario("vis_mk50_cannon_front.png", "fiskheroes:iron_man_mk50", CameraType.THIRD_PERSON_FRONT, 0.0f, 0.0f, 24, cannon));
        list.add(new Scenario("vis_mk50_cannon_back.png", "fiskheroes:iron_man_mk50", CameraType.THIRD_PERSON_BACK, 0.0f, 0.0f, 24, cannon));
        list.add(new Scenario("vis_mk50_cannon_side.png", "fiskheroes:iron_man_mk50", CameraType.FIRST_PERSON, 0.0f, 0.0f, 24, cannon, true));
        list.add(new Scenario("vis_mk50_cannon_fp.png", "fiskheroes:iron_man_mk50", CameraType.FIRST_PERSON, 0.0f, 0.0f, 24, cannon));

        // Hold semantics: the key was pressed and released again, the cannon must be gone
        list.add(new Scenario("vis_mk50_cannon_released.png", "fiskheroes:iron_man_mk50", CameraType.THIRD_PERSON_FRONT, 0.0f, 0.0f, 24,
                (sp, data) -> {
                    nanites.accept(sp, data);
                    HeroKeyBindPacket.apply(sp, new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.ABILITY_SLOT, 1, true));
                    HeroKeyBindPacket.apply(sp, new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.ABILITY_SLOT, 1, false));
                }, false, false));

        // MK85 six-beam backpack (charge timeline: charging, full, side view)
        list.add(new Scenario("vis_mk85_backpack_back.png", "fiskheroes:iron_man_mk85", CameraType.THIRD_PERSON_BACK, 0.0f, 8.0f, 24, charged));
        list.add(new Scenario("vis_mk85_backpack_side.png", "fiskheroes:iron_man_mk85", CameraType.FIRST_PERSON, 0.0f, 0.0f, 24, charged, true));
        list.add(new Scenario("vis_mk85_beams_fp.png", "fiskheroes:iron_man_mk85", CameraType.FIRST_PERSON, 0.0f, 0.0f, 24, charged));

        // Mysterio beams from the hands, first person + side
        java.util.function.BiConsumer<ServerPlayer, IHeroData> mysterioBeam = (sp, data) -> {
            data.set("fiskheroes:aiming", true, true);
            data.set("fiskheroes:aiming_timer", 1.0f, true);
            data.set("fiskheroes:aimed_timer", 1.0f, true);
            data.set("fiskheroes:energy_projection", true, true);
            data.set("fiskheroes:energy_projection_timer", 1.0f, true);
        };
        list.add(new Scenario("vis_mysterio_beam_fp.png", "fiskheroes:mysterio", CameraType.FIRST_PERSON, 0.0f, 0.0f, 24, mysterioBeam));
        list.add(new Scenario("vis_mysterio_beam_side.png", "fiskheroes:mysterio", CameraType.FIRST_PERSON, 0.0f, 0.0f, 24, mysterioBeam, true));
        // The charged beam's big rune: while charging and while firing
        java.util.function.BiConsumer<ServerPlayer, IHeroData> mysterioCharge = (sp, data) -> {
            data.set("fiskheroes:beam_charging", true, true);
            data.set("fiskheroes:beam_charge", 0.4f, true);
        };
        java.util.function.BiConsumer<ServerPlayer, IHeroData> mysterioFire = (sp, data) -> {
            data.set("fiskheroes:beam_charging", true, true);
            data.set("fiskheroes:beam_charge", 1.0f, true);
        };
        list.add(new Scenario("vis_mysterio_charge_fp.png", "fiskheroes:mysterio", CameraType.FIRST_PERSON, 0.0f, 0.0f, 24, mysterioCharge));
        list.add(new Scenario("vis_mysterio_charge_fire_fp.png", "fiskheroes:mysterio", CameraType.FIRST_PERSON, 0.0f, 0.0f, 16, mysterioFire));
        list.add(new Scenario("vis_mysterio_charge_fire_side.png", "fiskheroes:mysterio", CameraType.FIRST_PERSON, 0.0f, 0.0f, 16, mysterioFire, true));

        // Doctor Octopus: idle (gaze-following), jab/strike, flight-mode anchoring, first person
        list.add(new Scenario("vis_docock_idle_back.png", "fiskheroes:doctor_octopus", CameraType.THIRD_PERSON_BACK, 0.0f, 8.0f, 24, tentacles));
        list.add(new Scenario("vis_docock_idle_fp.png", "fiskheroes:doctor_octopus", CameraType.FIRST_PERSON, 0.0f, 0.0f, 24, tentacles));
        list.add(new Scenario("vis_docock_idle_side.png", "fiskheroes:doctor_octopus", CameraType.FIRST_PERSON, 0.0f, 0.0f, 24, tentacles, true));
        // Lift mode (double-tap jump): only now may the tentacles anchor to blocks
        list.add(new Scenario("vis_docock_lift_back.png", "fiskheroes:doctor_octopus", CameraType.THIRD_PERSON_BACK, 0.0f, 20.0f, 40,
                (sp, data) -> {
                    tentacles.accept(sp, data);
                    data.set("fiskheroes:tentacle_lift", true, true);
                }));

        // Jab / grab / strike are driven through the real key handlers (slots 1 / 2 / 3) so a broken ability shows up.
        for (int slot = 1; slot <= 3; slot++) {
            final int key = slot;
            String name = key == 1 ? "jab" : key == 2 ? "grab" : "strike";
            list.add(new Scenario("vis_docock_" + name + "_side.png", "fiskheroes:doctor_octopus", CameraType.FIRST_PERSON,
                    0.0f, 0.0f, key == 2 ? 16 : 7, // long enough for the data to reach the client, short enough to catch the lunge
                    (sp, data) -> {
                        tentacles.accept(sp, data);
                        spawnTentacleTarget(sp);
                        HeroKeyBindPacket.apply(sp, new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.ABILITY_SLOT, key, true));
                        if (key == 3) {
                            HeroKeyBindPacket.apply(sp, new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.ABILITY_SLOT, key, false));
                        }
                    }, true, false));
        }
        return list;
    }

    private static List<Scenario> buildAllScenarios() {
        if (Boolean.parseBoolean(System.getProperty("fiskheroes.autotest.visual", "false"))) {
            return buildVisualSuite(); // honours the "only" filter of buildScenarios
        }
        List<String> abilityHeroes = parseSuitList(System.getProperty("fiskheroes.autotest.abilities", ""));
        if (!abilityHeroes.isEmpty()) {
            return buildAbilityScenarios(abilityHeroes);
        }
        List<String> customSuits = parseSuitList(System.getProperty("fiskheroes.autotest.suits", ""));
        if (customSuits.size() == 1 && "all".equalsIgnoreCase(customSuits.get(0))) {
            // -Dfiskheroes.autotest.suits=all : front + back shot of every registered hero (P3 sweep).
            customSuits = new ArrayList<>();
            for (Hero h : HeroRegistry.getAll()) {
                customSuits.add(h.getId().toString());
            }
        }
        if (!customSuits.isEmpty()) {
            List<Scenario> list = new ArrayList<>();
            int idx = 1;
            for (String suit : customSuits) {
                String safeName = suit.replace(':', '_').replaceAll("[^a-zA-Z0-9_\\-]", "_");
                boolean naniteSuit = suit.contains("mk50") || suit.contains("mk85");
                BiConsumer<ServerPlayer, IHeroData> setup = naniteSuit ? (sp, data) -> {
                    data.set("fiskheroes:dyn/nanites", true, true);
                    data.set("fiskheroes:dyn/nanite_timer", 1.0f, true);
                } : null;
                list.add(new Scenario(String.format("autotest_%02d_%s_front.png", idx++, safeName),
                        suit, CameraType.THIRD_PERSON_FRONT, 0.0f, 8.0f, 18, setup));
                list.add(new Scenario(String.format("autotest_%02d_%s_back.png", idx++, safeName),
                        suit, CameraType.THIRD_PERSON_BACK, 0.0f, 8.0f, 18, setup));
            }
            return list;
        }

        List<Scenario> list = new ArrayList<>();
        list.add(new Scenario("autotest_01_iron_man_closed_front.png", "fiskheroes:iron_man",
                CameraType.THIRD_PERSON_FRONT, 0.0f, 6.0f, 18, null));

        list.add(new Scenario("autotest_02_iron_man_open_front.png", "fiskheroes:iron_man",
                CameraType.THIRD_PERSON_FRONT, 0.0f, 6.0f, 25,
                (sp, data) -> data.set("fiskheroes:mask_open", true, true)));

        list.add(new Scenario("autotest_03_iron_man_repulsor_back.png", "fiskheroes:iron_man",
                CameraType.THIRD_PERSON_FRONT, 0.0f, 14.0f, 16,
                (sp, data) -> {
                    data.set("fiskheroes:aiming", true, true);
                    data.set("fiskheroes:aiming_timer", 1.0f, true);
                    data.set("fiskheroes:aimed_timer", 1.0f, true);
                    Vec3 look = sp.getLookAngle().normalize();
                    Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
                    if (right.lengthSqr() > 1e-4) {
                        right = right.normalize();
                    }
                    Vec3 pos = sp.getEyePosition().add(look.scale(1.85)).add(right.scale(0.42)).add(0.0, -0.22, 0.0);
                    EnergyProjectileEntity bolt = new EnergyProjectileEntity(sp.level(), sp, EnergyProjectileEntity.Kind.REPULSOR);
                    bolt.setColor(0xFFC462);
                    bolt.setRenderScale(1.0f);
                    bolt.setNoGravity(true);
                    bolt.moveTo(pos.x, pos.y, pos.z, sp.getYRot(), sp.getXRot());
                    bolt.setDeltaMovement(look.scale(0.002));
                    if (sp.level().addFreshEntity(bolt)) {
                        spawnedEntityIds.add(bolt.getId());
                    }
                }));

        list.add(new Scenario("autotest_04_iron_man_sentry_view.png", "fiskheroes:iron_man",
                CameraType.FIRST_PERSON, 0.0f, 0.0f, 18,
                (sp, data) -> {
                    Vec3 look = new Vec3(0.0, 0.0, 1.0);
                    Vec3 pos = sp.position().add(look.scale(2.8));
                    SentryEntity sentry = new SentryEntity(sp.level(), sp, "fiskheroes:iron_man");
                    sentry.equipHeroArmor("fiskheroes:iron_man");
                    sentry.setNoAi(true);
                    sentry.moveTo(pos.x, pos.y, pos.z, 180.0f, 0.0f);
                    sentry.setYHeadRot(180.0f);
                    sentry.setYBodyRot(180.0f);
                    HeroDataProvider.get(sentry).ifPresent(sData -> {
                        sData.set("fiskheroes:dyn/nanites", true, true);
                        sData.set("fiskheroes:dyn/nanite_timer", 1.0f, true);
                    });
                    if (sp.level().addFreshEntity(sentry)) {
                        spawnedEntityIds.add(sentry.getId());
                    }
                }));

        list.add(new Scenario("autotest_05_mk50_nanites_front.png", "fiskheroes:iron_man_mk50",
                CameraType.THIRD_PERSON_FRONT, 0.0f, 8.0f, 20,
                (sp, data) -> {
                    data.set("fiskheroes:dyn/nanites", true, true);
                    data.set("fiskheroes:dyn/nanite_timer", 1.0f, true);
                    data.set("fiskheroes:blade", true, true);
                    data.set("fiskheroes:blade_timer", 1.0f, true);
                    data.set("fiskheroes:shield", true, true);
                    data.set("fiskheroes:shield_timer", 1.0f, true);
                }));

        list.add(new Scenario("autotest_06_mk50_cannon_front.png", "fiskheroes:iron_man_mk50",
                CameraType.THIRD_PERSON_FRONT, 0.0f, 8.0f, 20,
                (sp, data) -> {
                    data.set("fiskheroes:dyn/nanites", true, true);
                    data.set("fiskheroes:dyn/nanite_timer", 1.0f, true);
                    data.set("fiskheroes:aiming", true, true);
                    data.set("fiskheroes:aiming_timer", 1.0f, true);
                    data.set("fiskheroes:aimed_timer", 1.0f, true);
                }));

        list.add(new Scenario("autotest_07_mk85_nanites_front.png", "fiskheroes:iron_man_mk85",
                CameraType.THIRD_PERSON_FRONT, 0.0f, 0.0f, 24,
                (sp, data) -> {
                    data.set("fiskheroes:dyn/nanites", true, true);
                    data.set("fiskheroes:dyn/nanite_timer", 1.0f, true);
                    data.set("fiskheroes:blade", true, true);
                    data.set("fiskheroes:blade_timer", 1.0f, true);
                    data.set("fiskheroes:shield", true, true);
                    data.set("fiskheroes:shield_timer", 1.0f, true);
                    data.set("fiskheroes:beam_charging", true, true);
                    data.set("fiskheroes:beam_shooting", true, true);
                    data.set("fiskheroes:beam_shooting_timer", 1.0f, true);
                    data.set("fiskheroes:beam_shoot_ticks", 40, true);
                    data.set("fiskheroes:beam_charge", 1.0f, true);
                }, true));

        list.add(new Scenario("autotest_08_mysterio_cape_back.png", "fiskheroes:mysterio",
                CameraType.THIRD_PERSON_BACK, 0.0f, 10.0f, 18, null));

        // Side-on view (see Scenario.sideView): arm beams must be judged from the side, not along the camera axis.
        list.add(new Scenario("autotest_09_mysterio_beam_front.png", "fiskheroes:mysterio",
                CameraType.FIRST_PERSON, 0.0f, 0.0f, 24,
                (sp, data) -> {
                    data.set("fiskheroes:aiming", true, true);
                    data.set("fiskheroes:aiming_timer", 1.0f, true);
                    data.set("fiskheroes:aimed_timer", 1.0f, true);
                    data.set("fiskheroes:energy_projection", true, true);
                    data.set("fiskheroes:energy_projection_timer", 1.0f, true);
                }, true));

        list.add(new Scenario("autotest_10_mysterio_spellmenu_hud.png", "fiskheroes:mysterio",
                CameraType.THIRD_PERSON_BACK, 0.0f, 8.0f, 18,
                (sp, data) -> data.set("fiskheroes:spell_menu", true, true)));

        list.add(new Scenario("autotest_11_mysterio_mask_front.png", "fiskheroes:mysterio",
                CameraType.THIRD_PERSON_FRONT, 0.0f, 0.0f, 18, null));

        list.add(new Scenario("autotest_12_mysterio_beam_fp.png", "fiskheroes:mysterio",
                CameraType.FIRST_PERSON, 0.0f, 0.0f, 20,
                (sp, data) -> {
                    data.set("fiskheroes:aiming", true, true);
                    data.set("fiskheroes:aiming_timer", 1.0f, true);
                    data.set("fiskheroes:aimed_timer", 1.0f, true);
                    data.set("fiskheroes:energy_projection", true, true);
                    data.set("fiskheroes:energy_projection_timer", 1.0f, true);
                }));

        list.add(new Scenario("autotest_13_mk50_cannon_fp.png", "fiskheroes:iron_man_mk50",
                CameraType.FIRST_PERSON, 0.0f, 0.0f, 20,
                (sp, data) -> {
                    data.set("fiskheroes:dyn/nanites", true, true);
                    data.set("fiskheroes:dyn/nanite_timer", 1.0f, true);
                    data.set("fiskheroes:aiming", true, true);
                    data.set("fiskheroes:aiming_timer", 1.0f, true);
                    data.set("fiskheroes:aimed_timer", 1.0f, true);
                }));

        list.add(new Scenario("autotest_14_mk85_beams_fp.png", "fiskheroes:iron_man_mk85",
                CameraType.FIRST_PERSON, 0.0f, 0.0f, 20,
                (sp, data) -> {
                    data.set("fiskheroes:dyn/nanites", true, true);
                    data.set("fiskheroes:dyn/nanite_timer", 1.0f, true);
                    data.set("fiskheroes:beam_charging", true, true);
                    data.set("fiskheroes:beam_shooting", true, true);
                    data.set("fiskheroes:beam_shooting_timer", 1.0f, true);
                    data.set("fiskheroes:beam_shoot_ticks", 40, true);
                    data.set("fiskheroes:beam_charge", 1.0f, true);
                }));

        list.add(new Scenario("autotest_15_mk85_backpack_back.png", "fiskheroes:iron_man_mk85",
                CameraType.THIRD_PERSON_BACK, 0.0f, 8.0f, 22,
                (sp, data) -> {
                    data.set("fiskheroes:dyn/nanites", true, true);
                    data.set("fiskheroes:dyn/nanite_timer", 1.0f, true);
                    data.set("fiskheroes:beam_charging", true, true);
                    data.set("fiskheroes:beam_shooting", true, true);
                    data.set("fiskheroes:beam_shooting_timer", 1.0f, true);
                    data.set("fiskheroes:beam_shoot_ticks", 40, true);
                    data.set("fiskheroes:beam_charge", 1.0f, true);
                }));

        list.add(new Scenario("autotest_16_docock_idle_back.png", "fiskheroes:doctor_octopus",
                CameraType.THIRD_PERSON_BACK, 0.0f, 8.0f, 22,
                (sp, data) -> {
                    data.set("fiskheroes:tentacles", true, true);
                    data.set("fiskheroes:tentacles_timer", 1.0f, true);
                    data.set("fiskheroes:tentacle_extend_timer", 1.0f, true);
                }));

        list.add(new Scenario("autotest_17_docock_attack_fp.png", "fiskheroes:doctor_octopus",
                CameraType.FIRST_PERSON, 0.0f, 0.0f, 6,
                (sp, data) -> {
                    data.set("fiskheroes:tentacles", true, true);
                    data.set("fiskheroes:tentacles_timer", 1.0f, true);
                    data.set("fiskheroes:tentacle_extend_timer", 1.0f, true);
                    data.set("fiskheroes:tentacle_jab_timer", 0.55f, true);
                    data.set("fiskheroes:tentacle_jab_count", 1, true);
                    data.set("fiskheroes:tentacle_strike_timer", 0.55f, true);
                    spawnTentacleTarget(sp);
                }));

        list.add(new Scenario("autotest_18_docock_jab_side.png", "fiskheroes:doctor_octopus",
                CameraType.FIRST_PERSON, 0.0f, 0.0f, 18,
                (sp, data) -> {
                    data.set("fiskheroes:tentacles", true, true);
                    data.set("fiskheroes:tentacles_timer", 1.0f, true);
                    data.set("fiskheroes:tentacle_extend_timer", 1.0f, true);
                    data.set("fiskheroes:tentacle_jab_timer", 0.55f, true);
                    data.set("fiskheroes:tentacle_jab_count", 1, true);
                    data.set("fiskheroes:tentacle_strike_timer", 0.55f, true);
                    spawnTentacleTarget(sp);
                }, true));

        return list;
    }

    private static void writeSummary(Minecraft mc, String status) {
        try {
            Path dir = mc.gameDirectory.toPath().resolve("screenshots");
            Files.createDirectories(dir);
            StringBuilder sb = new StringBuilder();
            sb.append("status=").append(status).append('\n');
            sb.append("timestamp=").append(Instant.now()).append('\n');
            sb.append("count=").append(capturedFiles.size()).append('\n');
            for (String f : capturedFiles) {
                sb.append("file=").append(f).append('\n');
            }
            Files.writeString(dir.resolve("autotest_summary.txt"), sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("[FiskHeroes-Autotest] Failed writing summary: {}", e.getMessage());
        }
    }
}
