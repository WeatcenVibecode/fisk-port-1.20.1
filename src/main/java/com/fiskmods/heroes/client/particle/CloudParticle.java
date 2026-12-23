package com.fiskmods.heroes.client.particle;

import com.google.gson.JsonObject;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * A speck of a suit's particle cloud (original {@code EntitySHChainFX}, {@code EntitySHTelekinesisFX} and the
 * teleport burst): it fades through the cloud's colours, drifting, or circling the thing it was born around.
 */
final class CloudParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final CloudColors colors;
    @Nullable private final Entity orbit;
    private Vec3 spoke = Vec3.ZERO;
    private Vec3 spin = Vec3.ZERO;

    CloudParticle(ClientLevel level, Vec3 at, Vec3 motion, JsonObject cloud, SpriteSet sprites, float size, int life,
                  @Nullable Entity orbit) {
        super(level, at.x, at.y, at.z);
        this.sprites = sprites;
        this.colors = new CloudColors(cloud, random);
        this.orbit = orbit;
        xd = motion.x;
        yd = motion.y;
        zd = motion.z;
        quadSize = size;
        lifetime = Math.max(1, life);
        hasPhysics = false;
        if (orbit != null) {
            spoke = unit();
            spin = unit().scale(0.4);
            circle();
            xo = x;
            yo = y;
            zo = z;
        }
        tint();
        setSpriteFromAge(sprites);
    }

    private Vec3 unit() {
        return new Vec3(random.nextDouble() * 2 - 1, random.nextDouble() * 2 - 1, random.nextDouble() * 2 - 1).normalize();
    }

    private void circle() {
        spoke = spoke.xRot((float) spin.x).yRot((float) spin.y).zRot((float) spin.z);
        double wide = orbit.getBbWidth() * 1.25;
        setPos(orbit.getX() + spoke.x * wide, orbit.getY() + orbit.getBbHeight() / 2.0 + spoke.y * orbit.getBbHeight() * 0.75,
                orbit.getZ() + spoke.z * wide);
    }

    private void tint() {
        // curveCrests(2f): in and out again over the particle's life
        float progress = Mth.sin(Math.min(age / (float) lifetime, 1.0f) * (float) Math.PI);
        setColor(colors.get(0, progress), colors.get(1, progress), colors.get(2, progress));
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (++age >= lifetime) {
            remove();
            return;
        }
        tint();
        setSpriteFromAge(sprites);
        setAlpha(Mth.clamp(1.2f - 0.6f * age / lifetime, 0.0f, 1.0f));
        if (orbit != null) {
            circle();
        } else {
            move(xd, yd, zd);
            xd *= 0.9;
            yd *= 0.9;
            zd *= 0.9;
        }
    }

    @Override
    protected int getLightColor(float partialTick) {
        return 0xF000F0;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}
