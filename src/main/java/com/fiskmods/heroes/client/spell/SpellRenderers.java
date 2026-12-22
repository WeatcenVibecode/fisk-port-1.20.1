package com.fiskmods.heroes.client.spell;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.render.WebRopeRenderer;
import com.fiskmods.heroes.common.spell.EarthCrackEntity;
import com.fiskmods.heroes.common.spell.SpellDuplicateEntity;
import com.fiskmods.heroes.common.spell.SpellEntities;
import com.fiskmods.heroes.common.spell.SpellWaveEntity;
import com.fiskmods.heroes.common.spell.SpellWhipEntity;
import com.fiskmods.heroes.common.spell.Spells;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.OptionalDouble;
import java.util.Random;

/** The looks of the spells: original {@code RenderSpellWhip}, {@code RenderEarthCrack}, {@code RenderSpellDuplicate}. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SpellRenderers {
    private SpellRenderers() {}

    @SubscribeEvent
    public static void onRegister(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SpellEntities.WHIP.get(), Whip::new);
        event.registerEntityRenderer(SpellEntities.WAVE.get(), Wave::new);
        event.registerEntityRenderer(SpellEntities.EARTH_CRACK.get(), Crack::new);
        event.registerEntityRenderer(SpellEntities.DUPLICATE.get(), Duplicate::new);
        event.registerEntityRenderer(SpellEntities.DRONE.get(), IllusionDroneRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(IllusionDroneModel.LAYER, IllusionDroneModel::create);
    }

    private static final class Types extends RenderStateShard {
        private static final RenderType WHIP = RenderType.create("fiskheroes_spell_whip", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.DEBUG_LINE_STRIP, 256, false, false, RenderType.CompositeState.builder()
                        .setShaderState(POSITION_COLOR_SHADER)
                        .setLineState(new LineStateShard(OptionalDouble.of(2.0)))
                        .setTransparencyState(LIGHTNING_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .createCompositeState(false));

        private Types() {
            super("fiskheroes_spell_types", () -> {}, () -> {});
        }
    }

    private abstract static class Untextured<T extends Entity> extends EntityRenderer<T> {
        Untextured(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public ResourceLocation getTextureLocation(T entity) {
            return TextureAtlas.LOCATION_BLOCKS;
        }
    }

    private static void vertex(VertexConsumer buffer, Matrix4f matrix, Vec3 p, int rgb, float alpha) {
        buffer.vertex(matrix, (float) p.x, (float) p.y, (float) p.z)
                .color((rgb >> 16 & 255) / 255.0f, (rgb >> 8 & 255) / 255.0f, (rgb & 255) / 255.0f, alpha).endVertex();
    }

    /** Both windings, so the face shows from either side. */
    private static void quad(VertexConsumer buffer, Matrix4f m, int rgb, Vec3 a, float aa, Vec3 b, float ab, Vec3 c, float ac,
                             Vec3 d, float ad) {
        vertex(buffer, m, a, rgb, aa);
        vertex(buffer, m, b, rgb, ab);
        vertex(buffer, m, c, rgb, ac);
        vertex(buffer, m, d, rgb, ad);
        vertex(buffer, m, d, rgb, ad);
        vertex(buffer, m, c, rgb, ac);
        vertex(buffer, m, b, rgb, ab);
        vertex(buffer, m, a, rgb, aa);
    }

    /** Two unit vectors square to {@code dir}. */
    private static Vec3[] basis(Vec3 dir) {
        Vec3 side = dir.cross(Math.abs(dir.y) > 0.99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        return new Vec3[]{side, side.cross(dir).normalize()};
    }

    /** Three jittering burning strands from the caster's right hand, sagging until they catch. */
    private static final class Whip extends Untextured<SpellWhipEntity> {
        Whip(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public void render(SpellWhipEntity whip, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            LivingEntity caster = whip.caster();
            if (caster == null) {
                return;
            }
            int rgb = SpellColors.of(Spells.real(caster), p -> p.colorWhip, 0xFF4800);
            Vec3 origin = whip.getPosition(partialTick);
            Entity hooked = whip.hooked();
            Vec3 dst = hooked != null ? hooked.getPosition(partialTick).add(0.0, hooked.getBbHeight() / 2.0, 0.0) : origin;
            Vec3 src = hand(caster, partialTick);
            float pull = 1.0f - Mth.lerp(partialTick, whip.prevWhipPull, whip.whipPull);
            float stretch = Mth.lerp(partialTick, whip.prevStretch, whip.stretch);
            if (pull < 1.0f) {
                dst = src.lerp(dst, Math.max(0.0f, pull));
            }
            Vec3 base = dst.subtract(origin);
            Vec3 d = src.subtract(dst);
            Matrix4f matrix = pose.last().pose();
            Random rand = new Random();
            Random prev = new Random();
            for (int i = 0; i < 3; i++) {
                VertexConsumer buffer = buffers.getBuffer(Types.WHIP);
                rand.setSeed(16430735L * i + whip.tickCount * 20L);
                prev.setSeed(16430735L * i + (whip.tickCount - 1) * 20L);
                for (int j = 0; j <= 16; j++) {
                    float f = j / 16.0f;
                    double y = Mth.lerp(stretch, (f * f * f + f) * 0.5f, f);
                    double dx = d.x, dy = d.y, dz = d.z;
                    if (i != 0 && j != 16) {
                        dx += (Mth.lerp(partialTick, prev.nextDouble(), rand.nextDouble()) - 0.5) * 0.2 * pull;
                        dy += (Mth.lerp(partialTick, prev.nextDouble(), rand.nextDouble()) - 0.5) * 0.2 * pull;
                        dz += (Mth.lerp(partialTick, prev.nextDouble(), rand.nextDouble()) - 0.5) * 0.2 * pull;
                    }
                    vertex(buffer, matrix, base.add(dx * f, dy * y, dz * f), rgb, 1.0f);
                }
                if (buffers instanceof MultiBufferSource.BufferSource source) {
                    source.endBatch(Types.WHIP);
                }
            }
        }

        private static Vec3 hand(LivingEntity caster, float partialTick) {
            Minecraft mc = Minecraft.getInstance();
            if (caster == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
                var camera = mc.gameRenderer.getMainCamera();
                return camera.getPosition().add(new Vec3(camera.getLookVector()).scale(0.4))
                        .add(new Vec3(camera.getUpVector()).scale(-0.15))
                        .add(new Vec3(camera.getLeftVector()).scale(-0.3));
            }
            if (caster instanceof SpellDuplicateEntity duplicate && duplicate.owner() != null) {
                Player owner = duplicate.owner();
                Vec3 offset = WebRopeRenderer.handPoint(owner, partialTick, false).subtract(owner.getPosition(partialTick));
                return duplicate.getPosition(partialTick).add(offset.yRot(duplicate.rotation(partialTick) * Mth.DEG_TO_RAD));
            }
            return WebRopeRenderer.handPoint(caster, partialTick, false);
        }
    }

    /** The ring of bent air flying out along the look. */
    private static final class Wave extends Untextured<SpellWaveEntity> {
        Wave(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public void render(SpellWaveEntity wave, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float f = (wave.tickCount + partialTick) / SpellWaveEntity.LIFETIME;
            if (f > 1.0f) {
                return;
            }
            int rgb = SpellColors.of(wave.caster() instanceof LivingEntity living ? living : null,
                    p -> p.colorAtmosphere, 0xFF8000);
            float opacity = 0.4f * (float) ((Math.sin(((1.0f - f) * 2.0f - 1.0f) * Math.PI / 2.0) + 1.0) / 2.0);
            float outer = f + f * (1.0f + f) * 10.0f;
            float inner = f + f * (1.0f + f) * 5.0f;
            Vec3[] axes = basis(wave.direction());
            VertexConsumer buffer = buffers.getBuffer(RenderType.lightning());
            Matrix4f matrix = pose.last().pose();
            Vec3 previous = axes[0];
            for (int i = 1; i <= 36; i++) {
                double rot = Math.PI * 2.0 * i / 36.0;
                Vec3 ray = axes[0].scale(Math.cos(rot)).add(axes[1].scale(Math.sin(rot)));
                quad(buffer, matrix, rgb, ray.scale(inner), 0.0f, ray.scale(outer), opacity,
                        previous.scale(outer), opacity, previous.scale(inner), 0.0f);
                previous = ray;
            }
        }
    }

    /** Lightning from the ground to the held body and a fading column around it. */
    private static final class Crack extends Untextured<EarthCrackEntity> {
        Crack(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public void render(EarthCrackEntity crack, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            LivingEntity target = crack.target();
            if (target == null) {
                return;
            }
            float age = crack.tickCount + partialTick;
            int rgb = SpellColors.of(crack.caster(), p -> p.colorEarthCrack, 0xB366FF);
            float alpha = (age < 10.0f ? age / 10.0f : age >= 57.0f ? Math.max(0.0f, (60.0f - age) / 3.0f) : 1.0f) / 2.0f;
            if (alpha <= 0.0f) {
                return;
            }
            Vec3 src = new Vec3(0.0, crack.getBbHeight() / 2.0, 0.0);
            Vec3 dst = target.getPosition(partialTick).subtract(crack.getPosition(partialTick));
            double d = src.distanceTo(dst);
            float intensity = (float) (1.5 / Math.max(0.1, d)
                    * Math.sin(Math.min(age / 60.0f * 2.5f, 1.0f) * Math.PI / 2.0));
            int layers = Minecraft.useAmbientOcclusion() ? 11 : 3;
            VertexConsumer buffer = buffers.getBuffer(RenderType.lightning());
            Matrix4f matrix = pose.last().pose();
            for (int i = 0; i < 3; i++) {
                dst = dst.add(0.0, target.getBbHeight() / 4.0, 0.0);
                int segments = 1 + Math.min(Mth.ceil(d / 3.0), 8);
                lightning(buffer, matrix, crack, crack.tickCount + i * 1000, layers, src, dst, segments, intensity, rgb,
                        alpha, partialTick);
            }
            Vec3 line = dst.subtract(src);
            double length = line.length() + target.getBbHeight();
            Vec3 dir = line.normalize();
            Vec3[] axes = basis(dir);
            for (int layer = 0; layer < layers; layer++) {
                double size = (target.getBbWidth() * 2.0f + layer * (16.0 / layers)) / 16.0;
                box(buffer, matrix, rgb, src, src.add(dir.scale(length)), axes, size, alpha / layers, 0.0f);
            }
        }

        private static void lightning(VertexConsumer buffer, Matrix4f matrix, EarthCrackEntity crack, int ticks, int layers,
                                      Vec3 src, Vec3 dst, int segments, float intensity, int rgb, float alpha, float partialTick) {
            long seed = -2743867098925L + 1047228L * crack.getId();
            Vec3 line = dst.subtract(src);
            double length = line.length();
            Vec3 dir = line.normalize();
            Vec3[] axes = basis(dir);
            Random rand = new Random();
            Random prev = new Random();
            for (int layer = 0; layer <= layers; layer++) {
                double size = (0.25 + (layer < layers ? layer * (4.0 / layers) : 0.0)) / 16.0;
                int color = layer < layers ? rgb : 0xFFFFFF;
                float opacity = layer < layers ? alpha * 0.5f / layers : alpha;
                rand.setSeed(seed + ticks / 2 * 10L);
                prev.setSeed(seed + (ticks - 1) / 2 * 10L);
                Vec3 from = src;
                for (int i = 0; i < segments; i++) {
                    Vec3 to = dst;
                    if (i < segments - 1) {
                        float angle = (float) Math.toRadians(90.0f * intensity) * (1.0f - (float) i / segments);
                        Vec3 local = new Vec3(0.0, (i + 1) * length / segments, 0.0)
                                .xRot((Mth.lerp(partialTick, prev.nextFloat(), rand.nextFloat()) - 0.5f) * 2.0f * angle)
                                .yRot((Mth.lerp(partialTick, prev.nextFloat(), rand.nextFloat()) - 0.5f) * 2.0f * angle)
                                .zRot((Mth.lerp(partialTick, prev.nextFloat(), rand.nextFloat()) - 0.5f) * 2.0f * angle);
                        to = src.add(axes[0].scale(local.x)).add(dir.scale(Mth.clamp(local.y, 0.0, length)))
                                .add(axes[1].scale(local.z));
                    }
                    box(buffer, matrix, color, from, to, basis(to.subtract(from).normalize()), size, opacity, opacity);
                    from = to;
                }
            }
        }

        private static void box(VertexConsumer buffer, Matrix4f m, int rgb, Vec3 from, Vec3 to, Vec3[] axes, double size,
                                float startAlpha, float endAlpha) {
            Vec3 a = axes[0].scale(size).add(axes[1].scale(size));
            Vec3 b = axes[0].scale(-size).add(axes[1].scale(size));
            Vec3[] corners = {a, b, a.scale(-1), b.scale(-1)};
            for (int i = 0; i < 4; i++) {
                Vec3 p = corners[i];
                Vec3 q = corners[(i + 1) % 4];
                quad(buffer, m, rgb, from.add(p), startAlpha, from.add(q), startAlpha, to.add(q), endAlpha, to.add(p), endAlpha);
            }
        }
    }

    /** A double is its owner drawn again, turned by its place on the circle. */
    private static final class Duplicate extends Untextured<SpellDuplicateEntity> {
        Duplicate(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public void render(SpellDuplicateEntity duplicate, float yaw, float partialTick, PoseStack pose,
                           MultiBufferSource buffers, int light) {
            Player owner = duplicate.owner();
            if (owner == null) {
                return;
            }
            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(duplicate.rotation(partialTick)));
            dispatcher.setRenderShadow(false);
            dispatcher.render(owner, 0.0, 0.0, 0.0, Mth.rotLerp(partialTick, owner.yRotO, owner.getYRot()), partialTick,
                    pose, buffers, light);
            dispatcher.setRenderShadow(true);
            pose.popPose();
        }
    }
}
