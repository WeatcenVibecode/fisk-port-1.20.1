package com.fiskmods.heroes.common.speed;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.hero.HeroHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.UUID;

/**
 * Original Velocity-9 ({@code ItemVel9}, {@code StatEffectV9}): anyone who drinks it runs like a speedster for a while
 * and pays with speed sickness after; each further dose is stronger and shorter.
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID)
public final class Velocity9 {
    private static final int DURATION = 6000;
    private static final UUID SPEED = UUID.fromString("7b0f3c9e-5a2d-4d8e-9a57-3f0f8b1c9d42");

    private static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, FiskHeroesMod.MOD_ID);

    public static final RegistryObject<MobEffect> EFFECT = EFFECTS.register("velocity_nine",
            () -> new Plain(MobEffectCategory.BENEFICIAL, 6356992));
    public static final RegistryObject<MobEffect> SICKNESS = EFFECTS.register("speed_sickness",
            () -> new Plain(MobEffectCategory.HARMFUL, 5578058));

    private Velocity9() {}

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
    }

    private static final class Plain extends MobEffect {
        private Plain(MobEffectCategory category, int color) {
            super(category, color);
        }
    }

    public static final class Drink extends Item {
        public Drink(Properties properties) {
            super(properties);
        }

        @Override
        public int getUseDuration(ItemStack stack) {
            return 32;
        }

        @Override
        public UseAnim getUseAnimation(ItemStack stack) {
            return UseAnim.DRINK;
        }

        @Override
        public boolean isFoil(ItemStack stack) {
            return true;
        }

        @Override
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                                          net.minecraft.world.InteractionHand hand) {
            return net.minecraft.world.item.ItemUtils.startUsingInstantly(level, player, hand);
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
            if (!level.isClientSide()) {
                MobEffectInstance running = entity.getEffect(EFFECT.get());
                MobEffectInstance sick = entity.getEffect(SICKNESS.get());
                int amplifier = running != null ? running.getAmplifier() + 1 : sick != null ? sick.getAmplifier() + 1 : 0;
                if (sick != null && entity instanceof Player drinker) {
                    com.fiskmods.heroes.common.event.Achievements.grant(drinker, "speed_cure");
                }
                entity.removeEffect(SICKNESS.get());
                entity.removeEffect(EFFECT.get());
                entity.addEffect(new MobEffectInstance(EFFECT.get(), DURATION / (amplifier + 1), amplifier));
            }
            if (entity instanceof Player player && player.getAbilities().instabuild) {
                return stack;
            }
            stack.shrink(1);
            ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
            if (stack.isEmpty()) {
                return bottle;
            }
            if (entity instanceof Player player) {
                player.getInventory().add(bottle);
            }
            return stack;
        }
    }

    @SubscribeEvent
    public static void onExpired(MobEffectEvent.Expired event) {
        MobEffectInstance effect = event.getEffectInstance();
        if (effect != null && effect.getEffect() == EFFECT.get()) {
            event.getEntity().addEffect(new MobEffectInstance(SICKNESS.get(), MobEffectInstance.INFINITE_DURATION,
                    effect.getAmplifier()));
        }
    }

    /** Without a speedster's suit the drink alone does the running (suits add its bars to their own). */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        double amount = 0.0;
        if (player.hasEffect(EFFECT.get()) && !SpeedBars.isSpeedster(HeroHelper.getHero(player))) {
            int bars = SpeedBars.list(player).size();
            if (bars > 0) {
                amount = 0.0049467960817423 * (bars * 50.0 - 20.0);
            }
        }
        AttributeModifier current = speed.getModifier(SPEED);
        if (current != null && current.getAmount() != amount) {
            speed.removeModifier(SPEED);
            current = null;
        }
        if (current == null && amount != 0.0) {
            speed.addTransientModifier(new AttributeModifier(SPEED, "fiskheroes:velocity_nine", amount,
                    AttributeModifier.Operation.ADDITION));
        }
    }

    public static ResourceLocation id(String name) {
        return new ResourceLocation(FiskHeroesMod.MOD_ID, name);
    }
}
