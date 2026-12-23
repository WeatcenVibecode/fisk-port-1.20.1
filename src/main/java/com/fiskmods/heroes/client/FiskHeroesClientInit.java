package com.fiskmods.heroes.client;

import com.fiskmods.fsk.FskEvalContext;
import com.fiskmods.heroes.client.animation.HeroPoseEvaluator;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.render.ClientRenderEntityBridge;
import com.fiskmods.heroes.client.render.ClientRenderModule;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.entity.EntitiesWorldModule;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hook.MixinHooks;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Client-only initialization helper invoked under {@code Dist.CLIENT} so dedicated servers
 * never load client-only rendering or model classes during mod bootstrap.
 */
public final class FiskHeroesClientInit {
    private FiskHeroesClientInit() {}

    public static void init(IEventBus modBus) {
        ClientRenderModule.register(modBus);
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(BlocksItemsModule::registerClientScreens));
        modBus.addListener(com.fiskmods.heroes.pack.HeroPackResources::register);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) -> com.fiskmods.heroes.pack.PackProblems
                        .tell(message -> event.getPlayer().displayClientMessage(message, false)));
        modBus.addListener((net.minecraftforge.client.event.RegisterColorHandlersEvent.Block event) -> event.register(
                (state, level, pos, tint) -> {
                    int grass = level != null && pos != null
                            ? net.minecraft.client.renderer.BiomeColors.getAverageGrassColor(level, pos)
                            : net.minecraft.world.level.GrassColor.getDefaultColor();
                    if (tint != 0 || !state.getValue(com.fiskmods.heroes.common.block.HeartShapedHerbBlock.WILD)) {
                        return grass;
                    }
                    int green = Math.round((grass >> 8 & 0xFF) * 0.8f);
                    int blue = Math.min(Math.round((grass & 0xFF) * 1.2f), 255);
                    return grass & 0xFF0000 | green << 8 | blue;
                }, com.fiskmods.heroes.common.block.BlocksItemsModule.HEART_SHAPED_HERB_PLANT.get()));
        // A drive with suits on it shows as lit
        modBus.addListener((net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) -> event.enqueueWork(() ->
                com.fiskmods.heroes.common.block.BlocksItemsModule.SUIT_DRIVES.forEach(drive ->
                        net.minecraft.client.renderer.item.ItemProperties.register(drive.get(),
                                new net.minecraft.resources.ResourceLocation("fiskheroes", "stored"), (stack, level, entity, seed) ->
                                        com.fiskmods.heroes.common.suitdata.SuitDriveItem.get(stack).isEmpty() ? 0.0f : 1.0f))));
        // The Velocity-9 bottle's contents, in the original's colour
        modBus.addListener((net.minecraftforge.client.event.RegisterColorHandlersEvent.Item event) -> event.register(
                (stack, layer) -> layer == 0 ? 0x610000 : -1,
                com.fiskmods.heroes.common.block.BlocksItemsModule.VELOCITY_NINE.get()));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> EntitiesWorldModule.registerRenderers(event));
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> event.registerLayerDefinition(
                com.fiskmods.heroes.common.entity.client.CreetleModel.LAYER,
                com.fiskmods.heroes.common.entity.client.CreetleModel::createLayer));
        MixinHooks.registerPoseCallback(FiskHeroesClientInit::applyHeroPose);
        com.fiskmods.fisktag.client.weapon.WeaponClientEvents.register(modBus);
        com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.register(modBus);
        com.fiskmods.heroes.client.animation.ClientAnimations.init();
    }

    private static void applyHeroPose(
            Object modelObj,
            LivingEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        if (!(modelObj instanceof HumanoidModel<?> model) || entity == null) {
            return;
        }
        ModelRestPose.restore(model);
        Hero hero = HeroHelper.getHero(entity);
        if (hero == null) {
            return;
        }
        ModelRestPose.remember(model);
        float partial = net.minecraft.client.Minecraft.getInstance().getFrameTime();
        applyCustomAnimations(model, hero, entity, limbSwing, limbSwingAmount, partial);
        // Original order: the gliding pose is laid over the hero's own animations
        com.fiskmods.heroes.client.render.GlidePose.apply(model, entity, partial);
        if (model instanceof net.minecraft.client.model.PlayerModel<?> pm) {
            pm.jacket.copyFrom(pm.body);
            pm.leftSleeve.copyFrom(pm.leftArm);
            pm.rightSleeve.copyFrom(pm.rightArm);
            pm.leftPants.copyFrom(pm.leftLeg);
            pm.rightPants.copyFrom(pm.rightLeg);
        }
    }

    private static void applyCustomAnimations(
            HumanoidModel<?> model,
            Hero hero,
            LivingEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float partial
    ) {
        HeroRenderer renderer = HeroRendererRegistry.get(hero.getId());
        if (renderer == null || renderer.getCustomAnimations().isEmpty() && renderer.getAnimationEvents().isEmpty()) {
            return;
        }
        IHeroData data = HeroDataProvider.get(entity).orElse(null);
        if (data == null) {
            return;
        }

        RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(entity, data, partial);
        FskEvalContext ctx = new FskEvalContext();
        HeroPoseEvaluator.seedHumanoidBones(ctx, model);
        ClientRenderEntityBridge.populateFskContext(ctx, entity, data, limbSwing, limbSwingAmount, partial);
        HeroPoseEvaluator.evaluateWithEvents(renderer, data, proxy, ctx);
        HeroPoseEvaluator.applyToHumanoidModel(ctx, model);
        // Keep arms raised and following look direction while firing or charging beam abilities
        // so beams never clip through lowered arms.
        boolean beamActive = data.getBoolean("fiskheroes:beam_shooting")
                || data.getBoolean("fiskheroes:energy_projection")
                || (data.getBoolean("fiskheroes:beam_charging") && data.getFloat("fiskheroes:beam_charge") > 0.1f);
        if (beamActive) {
            float targetX = model.head.xRot - (float) (Math.PI / 2.0);
            float targetY = model.head.yRot;
            model.rightArm.xRot = targetX;
            model.rightArm.yRot = targetY - 0.12f;
            model.leftArm.xRot = targetX;
            model.leftArm.yRot = targetY + 0.12f;
        }
        // Hide the player's bare outer hat/hair layer while wearing a closed hero helmet/mask
        // so skin pixels never poke through helmets (e.g. Mysterio's glass bowl).
        boolean helmetEquipped = !entity.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty();
        boolean maskClosed = !data.getBoolean("fiskheroes:mask_open") && data.getFloat("fiskheroes:mask_open_timer2") <= 0.05f;
        if (helmetEquipped && maskClosed) {
            model.hat.visible = false;
        }
    }
}
