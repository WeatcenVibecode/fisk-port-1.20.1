package com.fiskmods.heroes;

import com.fiskmods.fisktag.SideModulesBootstrap;
import com.fiskmods.heroes.client.FiskHeroesClientInit;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.entity.EntitiesWorldModule;
import com.fiskmods.heroes.common.entity.SentryEntity;
import com.fiskmods.heroes.common.entity.ShadowDomeEntity;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatEntityHooks;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.fiskmods.heroes.common.item.ModCreativeTabs;
import com.fiskmods.heroes.common.item.ModItems;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.projectile.EnergyProjectileEntity;
import com.fiskmods.heroes.common.projectile.ThrownShieldEntity;
import com.fiskmods.heroes.pack.HeroPackLoader;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.nio.file.Path;

@Mod(FiskHeroesMod.MOD_ID)
public class FiskHeroesMod {
    public static final String MOD_ID = "fiskheroes";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FiskHeroesMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModItems.register(modBus);
        BlocksItemsModule.register(modBus);
        EntitiesWorldModule.register(modBus);
        SideModulesBootstrap.register(modBus);
        ModCreativeTabs.register(modBus);
        modBus.addListener(this::onCommonSetup);

        MinecraftForge.EVENT_BUS.addListener(this::onAddReloadListeners);

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> FiskHeroesClientInit.init(modBus));

        // Load HeroPack definitions early so CreativeTab and registries are populated
        HeroPackLoader.loadFromClasspath();
    }

    private void onCommonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ModNetwork.register();
            bindCombatEntityHooks();
            Path externalDir = FMLPaths.GAMEDIR.get().resolve("fiskheroes").resolve("heropacks");
            HeroPackLoader.loadFromClasspathAndDirectory(externalDir);
        });
    }

    private void onAddReloadListeners(final AddReloadListenerEvent event) {
        event.addListener((ResourceManagerReloadListener) resourceManager -> {
            Path externalDir = FMLPaths.GAMEDIR.get().resolve("fiskheroes").resolve("heropacks");
            HeroPackLoader.loadFromClasspathAndDirectory(externalDir);
        });
    }

    private static void bindCombatEntityHooks() {
        CombatEntityHooks.registerProjectileLauncher((shooter, abilityId, profile, cfg, origin, dir) -> {
            if (shooter == null || abilityId == null || !MOD_ID.equals(abilityId.getNamespace())) {
                return false;
            }
            String path = abilityId.getPath();
            if ("shield_throwing".equals(path)) {
                if (!shooter.level().isClientSide()) {
                    ThrownShieldEntity shield = new ThrownShieldEntity(shooter.level(), shooter);
                    Vec3 spawnPos = origin.add(dir.scale(0.65));
                    shield.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
                    shield.setDamage(CombatHelper.getFloat(cfg, "damage", 10.0f));
                    shield.setMaxRange(CombatHelper.getFloat(cfg, "range", 36.0f));
                    shield.setDeltaMovement(dir.scale(1.5));
                    shooter.level().addFreshEntity(shield);
                }
                return true;
            }

            EnergyProjectileEntity.Kind kind = switch (path) {
                case "energy_bolt" -> EnergyProjectileEntity.Kind.BOLT;
                case "energy_blast" -> EnergyProjectileEntity.Kind.BLAST;
                case "repulsor_blast" -> EnergyProjectileEntity.Kind.REPULSOR;
                case "fireball" -> EnergyProjectileEntity.Kind.FIREBALL;
                case "icicles" -> EnergyProjectileEntity.Kind.ICICLE;
                default -> null;
            };
            if (kind == null) {
                return false;
            }
            if (!shooter.level().isClientSide()) {
                EnergyProjectileEntity proj = new EnergyProjectileEntity(shooter.level(), shooter, kind);
                Vec3 spawnPos = origin.add(dir.scale(0.6));
                if (kind == EnergyProjectileEntity.Kind.REPULSOR) {
                    Vec3 right = dir.cross(new Vec3(0.0, 1.0, 0.0));
                    if (right.lengthSqr() > 1e-4) {
                        spawnPos = spawnPos.add(right.normalize().scale(0.28)).add(0.0, -0.15, 0.0);
                    }
                }
                proj.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
                proj.setDamage(CombatHelper.getFloat(cfg, "damage", kind.defaultDamage));
                proj.setMaxRange(CombatHelper.getFloat(cfg, "range", kind.defaultRange));
                proj.setDeltaMovement(dir.scale(1.65));
                shooter.level().addFreshEntity(proj);
            }
            return true;
        });

        CombatEntityHooks.registerSummonHandler((owner, abilityId, action, cfg, position) -> {
            if (owner == null || abilityId == null || owner.level().isClientSide() || !MOD_ID.equals(abilityId.getNamespace())) {
                return false;
            }
            String path = abilityId.getPath();
            if ("shadowdome".equals(path)) {
                if ("FORM".equals(action)) {
                    float radius = CombatHelper.getFloat(cfg, "radius", ShadowDomeEntity.DEFAULT_RADIUS);
                    int duration = CombatHelper.getInt(cfg, "duration", ShadowDomeEntity.DEFAULT_DURATION_TICKS);
                    ShadowDomeEntity dome = new ShadowDomeEntity(owner.level(), owner, position, radius, duration);
                    owner.level().addFreshEntity(dome);
                    return true;
                }
                if ("DISSOLVE".equals(action)) {
                    for (ShadowDomeEntity dome : owner.level().getEntitiesOfClass(
                            ShadowDomeEntity.class, owner.getBoundingBox().inflate(64.0), d -> d.isOwner(owner))) {
                        dome.discard();
                    }
                    return true;
                }
            } else if ("sentry_mode".equals(path)) {
                if ("OPEN".equals(action)) {
                    Hero hero = HeroHelper.getHero(owner);
                    String heroId = hero != null ? hero.getId().toString() : "fiskheroes:iron_man";
                    SentryEntity sentry = new SentryEntity(owner.level(), owner, heroId);
                    sentry.equipHeroArmor(heroId);
                    com.fiskmods.heroes.common.data.HeroDataProvider.get(sentry).ifPresent(sData -> {
                        sData.set("fiskheroes:dyn/nanites", true, true);
                        sData.set("fiskheroes:dyn/nanite_timer", 1.0f, true);
                    });
                    owner.level().addFreshEntity(sentry);
                    return true;
                }
                if ("CLOSE".equals(action)) {
                    for (SentryEntity sentry : owner.level().getEntitiesOfClass(
                            SentryEntity.class, owner.getBoundingBox().inflate(64.0),
                            s -> owner.getUUID().equals(s.getOwnerUuid()))) {
                        sentry.discard();
                    }
                    return true;
                }
            }
            return false;
        });
    }
}
