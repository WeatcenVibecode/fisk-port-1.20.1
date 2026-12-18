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
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> EntitiesWorldModule.registerRenderers(event));
        MixinHooks.registerPoseCallback(FiskHeroesClientInit::applyHeroPose);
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
        Hero hero = HeroHelper.getHero(entity);
        if (hero == null) {
            return;
        }
        HeroRenderer renderer = HeroRendererRegistry.get(hero.getId());
        if (renderer == null || renderer.getCustomAnimations().isEmpty()) {
            return;
        }
        IHeroData data = HeroDataProvider.get(entity).orElse(null);
        if (data == null) {
            return;
        }

        RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(entity, data, 1.0f);
        FskEvalContext ctx = new FskEvalContext();
        HeroPoseEvaluator.seedHumanoidBones(ctx, model);
        ClientRenderEntityBridge.populateFskContext(ctx, entity, data, limbSwing, limbSwingAmount, 1.0f);
        HeroPoseEvaluator.evaluateAnimations(renderer.getCustomAnimations().values(), proxy, ctx);
        HeroPoseEvaluator.applyToHumanoidModel(ctx, model);
        if (model instanceof net.minecraft.client.model.PlayerModel<?> pm) {
            pm.jacket.copyFrom(pm.body);
            pm.leftSleeve.copyFrom(pm.leftArm);
            pm.rightSleeve.copyFrom(pm.rightArm);
            pm.leftPants.copyFrom(pm.leftLeg);
            pm.rightPants.copyFrom(pm.rightLeg);
        }
    }
}
