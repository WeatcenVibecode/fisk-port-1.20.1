package com.fiskmods.fisktag.client;

import com.fiskmods.fisktag.FiskTagShieldEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** A see-through wall of the team's colour that opens from its middle; the original's shader is not ported. */
public class FiskTagShieldRenderer extends EntityRenderer<FiskTagShieldEntity> {
    public FiskTagShieldRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(FiskTagShieldEntity shield, float yaw, float partial, PoseStack poseStack,
            MultiBufferSource buffers, int light) {
        float open = Mth.lerp(partial, shield.prevTimer, shield.timer);
        if (open <= 0.0f) {
            return;
        }
        AABB box = shield.getBoundingBox().move(shield.position().reverse());
        boolean alongX = box.getXsize() > box.getZsize();
        float half = (float) (alongX ? box.getXsize() : box.getZsize()) / 2.0f * open;
        float height = (float) box.getYsize() * Math.min(1.0f, open * 1.5f);
        int color = shield.team().getGameColor();
        float alpha = 0.3f + 0.4f * shield.flash / 6.0f;
        VertexConsumer out = buffers.getBuffer(RenderType.debugQuads());
        float[][] corners = {{-half, 0.0f}, {half, 0.0f}, {half, height}, {-half, height}};
        for (float[] c : corners) {
            out.vertex(poseStack.last().pose(), alongX ? c[0] : 0.0f, c[1], alongX ? 0.0f : c[0])
                    .color((color >> 16 & 255) / 255.0f, (color >> 8 & 255) / 255.0f, (color & 255) / 255.0f, alpha)
                    .endVertex();
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public ResourceLocation getTextureLocation(FiskTagShieldEntity shield) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
