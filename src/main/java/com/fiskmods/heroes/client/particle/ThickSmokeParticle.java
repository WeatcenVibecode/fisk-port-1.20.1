package com.fiskmods.heroes.client.particle;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.projectile.GadgetEntities;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Original {@code EntitySHThickSmokeFX}: big grey puffs that hang about for up to eighteen seconds. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ThickSmokeParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private static SpriteSet shared;

    /** The vanilla smoke frames, also used by the suit clouds. */
    static SpriteSet sprites() {
        return shared;
    }

    private ThickSmokeParticle(ClientLevel level, double x, double y, double z, double mx, double my, double mz,
                               SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        xd = mx;
        yd = my;
        zd = mz;
        quadSize = 0.1f * (random.nextFloat() * random.nextFloat() * 16.0f + 4.0f);
        lifetime = (int) (180.0 / (random.nextFloat() * 0.5 + 0.5)) + 2;
        float grey = random.nextFloat() * 0.3f + 0.2f;
        setColor(grey, grey, grey);
        setSize(0.2f, 0.2f);
        setSpriteFromAge(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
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
        yd += 0.002 / (quadSize * 10.0f) * random.nextFloat();
        move(xd, yd, zd);
        setSpriteFromAge(sprites);
        xd *= 0.95;
        yd *= 0.95;
        zd *= 0.95;
        quadSize -= quadSize / lifetime;
        if (onGround) {
            xd *= 0.7;
            zd *= 0.7;
        }
    }

    @SubscribeEvent
    public static void providers(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(GadgetEntities.THICK_SMOKE.get(), sprites -> {
            shared = sprites;
            return (type, level, x, y, z, mx, my, mz) -> new ThickSmokeParticle(level, x, y, z, mx, my, mz, sprites);
        });
    }
}
