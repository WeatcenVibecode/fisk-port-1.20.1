package com.fiskmods.heroes.mixin.client;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hook.MixinHooks;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends LivingEntity> {

    /** Original {@code ModelHelper.getLimbSwing[Amount]}: the legs barely move while the arms carry the wearer. */
    @ModifyVariable(
            method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At("HEAD"), ordinal = 0, argsOnly = true
    )
    private float fiskheroes$liftLimbSwing(float limbSwing, T entity) {
        return entity != null && HeroDataProvider.get(entity).map(d -> d.getBoolean("fiskheroes:tentacle_lift")).orElse(false)
                ? limbSwing * 0.35F : limbSwing;
    }

    @ModifyVariable(
            method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At("HEAD"), ordinal = 1, argsOnly = true
    )
    private float fiskheroes$liftLimbSwingAmount(float limbSwingAmount, T entity) {
        return entity != null && HeroDataProvider.get(entity).map(d -> d.getBoolean("fiskheroes:tentacle_lift")).orElse(false)
                ? limbSwingAmount * 0.35F : limbSwingAmount;
    }

    @Inject(
            method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At("TAIL")
    )
    private void fiskheroes$onSetupAnimTail(
            T entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (entity != null) {
            MixinHooks.dispatchPoseCallbacks(this, entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        }
    }
}
