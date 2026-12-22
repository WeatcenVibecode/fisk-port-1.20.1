package com.fiskmods.heroes.client.gadget;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.LegacyBeamRenderer;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.projectile.BlastArcEntity;
import com.fiskmods.heroes.common.projectile.GadgetEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Original {@code RenderBlastEffect} for an anchor other than the caster: the caster's lightning, between two points. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BlastArcRenderer extends EntityRenderer<BlastArcEntity> {
    private BlastArcRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GadgetEntities.BLAST_ARC.get(), BlastArcRenderer::new);
    }

    @Override
    public ResourceLocation getTextureLocation(BlastArcEntity entity) {
        return new ResourceLocation("minecraft", "textures/misc/white.png");
    }

    @Override
    public void render(BlastArcEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light) {
        Entity anchor = entity.anchor();
        float age = entity.tickCount + partialTick;
        if (anchor == null || !(entity.caster() instanceof LivingEntity caster) || age >= 7.0f) {
            return;
        }
        Hero hero = HeroHelper.getHero(caster);
        HeroRenderer renderer = hero != null ? HeroRendererRegistry.get(hero.getId()) : null;
        RenderScriptObjects.RenderProperty prop =
                renderer != null ? renderer.findProperty("fiskheroes:lightning_cast") : null;
        if (prop == null || prop.beamRenderer == null || prop.beamRenderer.definition == null) {
            return;
        }
        Vec3 from = anchor.getPosition(partialTick).add(0.0, anchor.getBbHeight() / 2.0, 0.0)
                .subtract(entity.getPosition(partialTick));
        LegacyBeamRenderer.render(pose, buffers, prop.beamRenderer.definition, prop.color.rgb, 1.0f, 1.0f, from,
                Vec3.ZERO, Mth.sin((float) Math.PI * age / 7.0f), age, entity.getId() * 1013L, 1.0f / 16.0f);
    }
}
