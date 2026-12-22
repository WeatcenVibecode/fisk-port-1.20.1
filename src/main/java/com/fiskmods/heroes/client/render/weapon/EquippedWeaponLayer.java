package com.fiskmods.heroes.client.render.weapon;

import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.ClientRenderEntityBridge;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.SuitWeapons;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

/**
 * Original {@code EquippedItemRenderer}: the weapons stored in the suit, hung on the body where the suit's
 * {@code fiskheroes:equipped_item} properties place them. The original's item transforms after the placement
 * undo the ones Forge applied, so each model is drawn right at it.
 */
final class EquippedWeaponLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    EquippedWeaponLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        Hero hero = player.isInvisible() ? null : HeroHelper.getHero(player);
        ItemStack[] weapons = SuitWeapons.equipped(player, hero);
        HeroRenderer renderer = weapons == null ? null : HeroRendererRegistry.get(hero.getId());
        IHeroData data = renderer == null ? null : HeroDataProvider.get(player).orElse(null);
        if (data == null) {
            return;
        }
        RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(player, data, partialTick);
        for (RenderScriptObjects.RenderProperty property : renderer.getBoundProperties()) {
            if (!"fiskheroes:equipped_item".equals(property.type)) {
                continue;
            }
            int slot = property.slotIndex;
            if (slot < 0 || slot >= weapons.length || weapons[slot].isEmpty() || !property.isConditionMet(proxy)) {
                continue;
            }
            double[] offset = property.itemOffsets.get("EQUIPPED_ITEM");
            for (Map<String, Object> item : property.items) {
                float[] at = vector(item.get("offset"));
                if (offset != null) {
                    at[0] += offset[0];
                    at[1] += offset[1];
                    at[2] += offset[2];
                }
                float[] rotation = vector(item.get("rotation"));
                float scale = item.get("scale") instanceof Number n ? n.floatValue() : 1;
                pose.pushPose();
                anchor(item.get("anchor")).translateAndRotate(pose);
                pose.translate(at[0] / 16, at[1] / 16, at[2] / 16);
                pose.mulPose(Axis.ZP.rotationDegrees(rotation[2]));
                pose.mulPose(Axis.YP.rotationDegrees(rotation[1]));
                pose.mulPose(Axis.XP.rotationDegrees(rotation[0]));
                pose.scale(scale, scale, scale);
                HeroWeaponRenderer.instance().onSuit(pose, buffers, weapons[slot], player, light, partialTick);
                pose.popPose();
            }
        }
    }

    private ModelPart anchor(Object name) {
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        return switch (String.valueOf(name)) {
            case "head" -> model.head;
            case "rightArm" -> model.rightArm;
            case "leftArm" -> model.leftArm;
            case "rightLeg" -> model.rightLeg;
            case "leftLeg" -> model.leftLeg;
            default -> model.body;
        };
    }

    private static float[] vector(Object value) {
        float[] vector = new float[3];
        if (value instanceof List<?> list) {
            for (int i = 0; i < Math.min(3, list.size()); i++) {
                if (list.get(i) instanceof Number n) {
                    vector[i] = n.floatValue();
                }
            }
        }
        return vector;
    }
}
