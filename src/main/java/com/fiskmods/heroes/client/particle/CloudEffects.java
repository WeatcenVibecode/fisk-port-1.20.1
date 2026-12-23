package com.fiskmods.heroes.client.particle;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.ClientRenderEntityBridge;
import com.fiskmods.heroes.client.render.projectile.BonePoses;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hook.MixinHooks;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The particle clouds of hero renderers, used in the three places the original used them: the chain and the aura of
 * telekinesis, and the burst where a teleport leaves and arrives.
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT)
public final class CloudEffects {
    private record Jump(boolean winding, Vec3 from) {
    }

    private static final Map<LivingEntity, Jump> JUMPS = new WeakHashMap<>();

    private CloudEffects() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.player == null || mc.isPaused()
                || ThickSmokeParticle.sprites() == null) {
            return;
        }
        for (var player : mc.level.players()) {
            Hero hero = HeroHelper.getHero(player);
            HeroRenderer renderer = hero == null ? null : HeroRendererRegistry.get(hero.getId());
            IHeroData data = HeroDataProvider.get(player).orElse(null);
            if (renderer == null || data == null) {
                continue;
            }
            teleport(mc.level, player, renderer, data);
            if (!data.getBoolean("fiskheroes:telekinesis")) {
                continue;
            }
            Entity grabbed = mc.level.getEntity(data.getInt("fiskheroes:grab_id"));
            if (grabbed == null) {
                continue;
            }
            aura(mc.level, player, renderer, grabbed);
            chain(mc, player, renderer, data, grabbed);
        }
    }

    @Nullable
    private static JsonObject cloudOf(@Nullable RenderScriptObjects.RenderProperty prop) {
        return prop == null || prop.cloud == null || prop.cloud.definition == null ? null : prop.cloud.definition.raw();
    }

    private static void add(ClientLevel level, Vec3 at, Vec3 motion, JsonObject cloud, float size, int life,
                            @Nullable Entity orbit) {
        Minecraft.getInstance().particleEngine.add(new CloudParticle(level, at, motion, cloud,
                ThickSmokeParticle.sprites(), size, life, orbit));
    }

    private static void aura(ClientLevel level, LivingEntity user, HeroRenderer renderer, Entity grabbed) {
        JsonObject cloud = cloudOf(renderer.findProperty("fiskheroes:telekinesis"));
        if (cloud == null) {
            return;
        }
        int specks = (int) Math.floor(1.0 + Math.sqrt(grabbed.getBbWidth() * grabbed.getBbHeight()) * 10.0);
        for (int i = 0; i < specks; i++) {
            add(level, grabbed.position(), Vec3.ZERO, cloud, 0.1f * (0.8f + user.getRandom().nextFloat() * 0.2f),
                    6 + user.getRandom().nextInt(5), grabbed);
        }
    }

    private static void chain(Minecraft mc, LivingEntity user, HeroRenderer renderer, IHeroData data, Entity grabbed) {
        var prop = renderer.findProperty("fiskheroes:telekinesis_chain");
        JsonObject cloud = cloudOf(prop);
        if (cloud == null) {
            return;
        }
        float scale = MixinHooks.getScale(user);
        boolean firstPerson = user == mc.player && mc.options.getCameraType().isFirstPerson();
        Vec3 from;
        if (firstPerson && (prop.firstPersonX != 0 || prop.firstPersonY != 0 || prop.firstPersonZ != 0)) {
            Vec3 offset = new Vec3(prop.firstPersonX, -prop.firstPersonY, -prop.firstPersonZ).scale(scale / 16.0)
                    .xRot(-user.getXRot() * (float) Math.PI / 180.0f).yRot(-user.getYRot() * (float) Math.PI / 180.0f);
            from = user.getEyePosition().add(offset);
        } else {
            double[] offset = {prop.offsetX, prop.offsetY, prop.offsetZ};
            from = BonePoses.attachment(user, "rightArm", offset, 1.0f);
            if (from == null) {
                from = BonePoses.estimate(user, "rightArm");
            }
        }
        Vec3 to = grabbed.position().add(0.0, grabbed.getBbHeight() / 2.0, 0.0);
        double length = from.distanceTo(to);
        // A curve leaving the hand along the look and ending in the held thing
        Vec3 middle = user.getEyePosition().add(user.getLookAngle().scale(length));
        var random = user.getRandom();
        for (double f = 0.0; f <= length; f += 0.15) {
            double t = f / length;
            Vec3 at = from.scale((1 - t) * (1 - t)).add(middle.scale(2 * t * (1 - t))).add(to.scale(t * t));
            add(mc.level, at, Vec3.ZERO, cloud, 0.035f * (random.nextFloat() * 4.0f + 2.0f) * 0.5f,
                    (int) (7.0 / (random.nextFloat() * 0.5 + 0.5)) / 2 + 1, null);
        }
    }

    /** Where the wind-up ends the wearer is somewhere else: a sphere of specks at both places. */
    private static void teleport(ClientLevel level, LivingEntity user, HeroRenderer renderer, IHeroData data) {
        boolean winding = data.getInt("fiskheroes:teleport_delay") > 0;
        Jump before = JUMPS.put(user, new Jump(winding, winding && JUMPS.containsKey(user) && JUMPS.get(user).winding()
                ? JUMPS.get(user).from() : user.position()));
        if (before == null || winding || !before.winding()) {
            return;
        }
        JsonObject cloud = cloudOf(renderer.findProperty("fiskheroes:teleportation"));
        if (cloud == null) {
            return;
        }
        burst(level, user, before.from(), cloud);
        burst(level, user, user.position(), cloud);
    }

    private static void burst(ClientLevel level, LivingEntity user, Vec3 feet, JsonObject cloud) {
        Vec3 centre = feet.add(0.0, user.getBbHeight() / 2.0, 0.0);
        for (int i = 1; i < 10; i++) {
            double down = Math.PI * i / 10.0;
            for (int j = 0; j < 20; j++) {
                double round = Math.PI * 2.0 * j / 20.0;
                Vec3 way = new Vec3(Math.sin(down) * Math.sin(round) * user.getBbWidth(),
                        Math.cos(down) * user.getBbHeight() / 2.0, Math.sin(down) * Math.cos(round) * user.getBbWidth());
                add(level, centre.add(way), way.scale(0.15), cloud, 0.12f, 8 + user.getRandom().nextInt(6), null);
            }
        }
    }
}
