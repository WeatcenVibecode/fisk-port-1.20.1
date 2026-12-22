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
        com.fiskmods.heroes.common.world.moon.Moon.register(modBus);
        com.fiskmods.heroes.common.speed.Velocity9.register(modBus);
        com.fiskmods.heroes.common.speed.Tachyon.register(modBus);
        com.fiskmods.heroes.common.bullet.TutridiumPoison.register(modBus);
        com.fiskmods.heroes.common.world.nexus.EternityNexus.register(modBus);
        com.fiskmods.heroes.common.pizza.PizzaBoxRecipe.register(modBus);
        EntitiesWorldModule.register(modBus);
        com.fiskmods.heroes.common.spell.SpellEntities.register(modBus);
        com.fiskmods.heroes.common.projectile.GadgetEntities.register(modBus);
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
                ThrownShieldEntity.throwHeld(shooter,
                        !cfg.has("canDoGriefing") || cfg.get("canDoGriefing").getAsBoolean());
                return true;
            }

            EnergyProjectileEntity.Kind kind = switch (path) {
                case "energy_bolt" -> EnergyProjectileEntity.Kind.BOLT;
                case "energy_blast" -> EnergyProjectileEntity.Kind.BLAST;
                case "fireball" -> EnergyProjectileEntity.Kind.FIREBALL;
                case "icicles" -> EnergyProjectileEntity.Kind.ICICLE;
                case "spike_burst" -> EnergyProjectileEntity.Kind.SPIKE;
                default -> null;
            };
            if (kind == null) {
                return false;
            }
            if (!shooter.level().isClientSide()) {
                EnergyProjectileEntity proj = new EnergyProjectileEntity(shooter.level(), shooter, kind);
                proj.setDamageProfile(profile);
                if (profile != null) {
                    proj.setDamage((float) profile.getDamage());
                }
                if (kind == EnergyProjectileEntity.Kind.BOLT) {
                    // Original: from beside and below the face, slightly to the shooter's right
                    Vec3 right = dir.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
                    Vec3 spawn = shooter.getEyePosition().add(dir.scale(0.6)).add(right.scale(0.3)).add(0.0, -0.3, 0.0);
                    proj.setPos(spawn.x, spawn.y, spawn.z);
                    proj.setExplosive(CombatHelper.getBoolean(cfg, "isExplosive", false));
                } else {
                    // Vanilla 1.7.10 thrown entities leave from a little to the thrower's right
                    double yaw = Math.toRadians(shooter.getYRot());
                    proj.setPos(shooter.getX() - Math.cos(yaw) * 0.16, shooter.getEyeY() - 0.1,
                            shooter.getZ() - Math.sin(yaw) * 0.16);
                }
                if (kind == EnergyProjectileEntity.Kind.BLAST) {
                    proj.setMaxRange(CombatHelper.getFloat(cfg, "range", kind.defaultRange));
                }
                if (kind == EnergyProjectileEntity.Kind.FIREBALL) {
                    proj.setAoeRadius(CombatHelper.getFloat(cfg, "radius", kind.defaultAoeRadius));
                }
                proj.launch(dir, kind.fliesUntilHit() ? 1.0f : 0.0f);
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
            }
            return false;
        });
    }
}
