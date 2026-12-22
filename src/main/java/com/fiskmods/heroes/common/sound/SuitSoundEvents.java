package com.fiskmods.heroes.common.sound;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

/** The suit sounds the original played from the server: putting a suit on, footsteps, landing and punches. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SuitSoundEvents {
    private static final Map<ServerPlayer, Wearer> WEARERS = new WeakHashMap<>();

    private SuitSoundEvents() {
    }

    private static final class Wearer {
        private Hero hero;
        private double x;
        private double z;
        /** Vanilla's walked distance and the next one a step sounds at. */
        private float walked;
        private float nextStep = 1.0f;
    }

    private static void play(LivingEntity entity, Hero hero, SoundTrigger trigger) {
        FiskSoundEvents.play(entity, HeroSounds.suit(hero, trigger.name()));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        Hero hero = HeroHelper.getHero(player);
        Wearer wearer = WEARERS.get(player);
        if (wearer == null) {
            wearer = new Wearer();
            wearer.x = player.getX();
            wearer.z = player.getZ();
            WEARERS.put(player, wearer);
        }
        if (hero != wearer.hero) {
            if (wearer.hero != null) {
                play(player, wearer.hero, SoundTrigger.UNEQUIP);
            }
            wearer.hero = hero;
            if (hero != null) {
                play(player, hero, SoundTrigger.EQUIP);
            }
        }

        double dx = player.getX() - wearer.x;
        double dz = player.getZ() - wearer.z;
        wearer.x = player.getX();
        wearer.z = player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < 4.0 && player.onGround() && !player.isCrouching() && !player.isPassenger() && !player.isInWater()) {
            wearer.walked += (float) (distance * 0.6);
            if (wearer.walked > wearer.nextStep) {
                wearer.nextStep = (int) wearer.walked + 1;
                if (hero != null) {
                    play(player, hero, SoundTrigger.STEP);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingFall(LivingFallEvent event) {
        LivingEntity entity = event.getEntity();
        Hero hero = HeroHelper.getHero(entity);
        if (hero != null && !entity.level().isClientSide()) {
            play(entity, hero, SoundTrigger.LAND);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingHurt(LivingHurtEvent event) {
        var source = event.getSource();
        if (source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker
                && attacker != event.getEntity() && !attacker.level().isClientSide()) {
            Hero hero = HeroHelper.getHero(attacker);
            if (hero != null) {
                play(attacker, hero, SoundTrigger.PUNCH);
            }
        }
    }
}
