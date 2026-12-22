package com.fiskmods.heroes.common.web;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.movement.MovementHelper;
import com.fiskmods.heroes.common.hero.modifier.movement.WebSwingingModifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/** Shooting web ropes, their per-player tick and the swing timers (original {@code ModifierWebSwinging}). */
@Mod.EventBusSubscriber(modid = com.fiskmods.heroes.FiskHeroesMod.MOD_ID)
public final class WebSwing {
    public static final String DATA_ROPE_ID = "fiskheroes:web_rope_id";
    public static final String DATA_SWING_TIMER = "fiskheroes:web_swinging_timer";
    public static final String DATA_PREV_SWING_TIMER = "fiskheroes:prev_web_swinging_timer";
    public static final String DATA_RAPPEL_TIMER = "fiskheroes:web_rappel_timer";

    /** What the client adds to the rope's simulation: its animations. */
    public interface ClientListener {
        default void webShot(WebRopeEntity rope) {}

        default void webTrick(Player player, WebRopeEntity.Arm arm, float horizontalDistance) {}
    }

    public static ClientListener clientListener = new ClientListener() {};

    private WebSwing() {}

    /** The modifier entry with this path, if the wearer has it and the hero script currently enables it. */
    @Nullable
    public static ModifierEntry findModifier(LivingEntity entity, String path) {
        Hero hero = HeroHelper.getHero(entity);
        IHeroData data = HeroDataProvider.get(entity).orElse(null);
        if (hero == null || data == null) {
            return null;
        }
        for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, HeroHelper.createProxy(entity, data))) {
            if (path.equals(entry.getBaseId().getPath())) {
                return entry;
            }
        }
        return null;
    }

    public static void playModifierSound(LivingEntity entity, String path, String eventKey) {
        ModifierEntry entry = findModifier(entity, path);
        if (entry != null) {
            MovementHelper.playSoundEvent(entity, HeroHelper.getHero(entity), entry, eventKey);
        }
    }

    public static java.util.List<String> modifierSounds(LivingEntity entity, String path, String eventKey) {
        ModifierEntry entry = findModifier(entity, path);
        return entry == null ? java.util.List.of()
                : MovementHelper.resolveSoundIds(HeroHelper.getHero(entity), entry, eventKey);
    }

    /** Pure rope constraint: nothing while within {@code length}, otherwise a fifth of the excess towards the anchor. */
    @Nullable
    public static net.minecraft.world.phys.Vec3 restrictMotion(net.minecraft.world.phys.Vec3 anchor, net.minecraft.world.phys.Vec3 pos,
                                                                double length) {
        net.minecraft.world.phys.Vec3 d = anchor.subtract(pos);
        double distSq = d.lengthSqr();
        if (distSq <= length * length) {
            return null;
        }
        return d.normalize().scale((Math.sqrt(distSq) - length) * 0.2);
    }

    @Nullable
    public static WebRopeEntity ropeOf(LivingEntity entity, IHeroData data) {
        int id = data.getInt(DATA_ROPE_ID);
        Entity e = id >= 0 ? entity.level().getEntity(id) : null;
        return e instanceof WebRopeEntity rope ? rope : null;
    }

    private static void spawn(ServerPlayer player, IHeroData data, WebRopeEntity rope) {
        player.level().addFreshEntity(rope);
        data.set(DATA_ROPE_ID, rope.getId(), true);
    }

    /** Original {@code InteractionWebSwing}: right click with an empty hand while web swinging is on. */
    public static void shoot(ServerPlayer player, Hero hero, IHeroData data) {
        if (!player.getMainHandItem().isEmpty() || !data.getBoolean(WebSwingingModifier.DATA_WEB_SWINGING)
                || data.getInt(WebSwingingModifier.DATA_COOLDOWN) > 0) {
            return;
        }
        ModifierEntry entry = findModifier(player, "web_swinging");
        if (entry == null) {
            return;
        }
        WebRopeEntity.Arm arm = WebRopeEntity.Arm.DEFAULT;
        double diff = Mth.wrapDegrees((double) (player.yBodyRot - player.getYRot()));
        if (Math.random() < 0.25 + Math.min(Math.abs(diff) / 40.0, 0.5)) {
            arm = diff > 0.0 ? WebRopeEntity.Arm.LEFT : WebRopeEntity.Arm.RIGHT;
        }
        spawn(player, data, new WebRopeEntity(player.level(), player, arm, false, 0.0f));
        data.set(WebSwingingModifier.DATA_COOLDOWN,
                Math.max(0, MovementHelper.getInt(entry.getConfig(), "cooldownTime", 5)), false);
        MovementHelper.playSoundEvent(player, hero, entry, "SHOOT");
    }

    /** Original {@code KeyPressWebZip}: a short line that yanks the wearer to whatever it hits. */
    public static void zip(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, float range) {
        spawn(player, data, new WebRopeEntity(player.level(), player, WebRopeEntity.Arm.DEFAULT, true, range));
        player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        MovementHelper.playSoundEvent(player, hero, entry, "SHOOT");
    }

    /** Original {@code ModifierWebSwinging.onUpdate}: what the rope is doing right now, and the two timers. */
    public static void tickTimers(Player player, IHeroData data) {
        boolean attached = false;
        boolean swinging = false;
        boolean rappelling = false;
        WebRopeEntity rope = ropeOf(player, data);
        if (!player.onGround() && rope != null) {
            attached = !rope.isDisconnected() && rope.getHooked() == null;
            swinging = attached && rope.isInGround() && !rope.pullWeb;
            if (swinging && player.isShiftKeyDown()) {
                double speed = new net.minecraft.world.phys.Vec3(player.getX() - player.xo, player.getY() - player.yo,
                        player.getZ() - player.zo).length();
                rappelling = data.getFloat(DATA_RAPPEL_TIMER) > 0.0f || speed < 0.05;
            }
        }
        data.set(WebSwingingModifier.DATA_ATTACHED, attached, false);
        data.set(DATA_PREV_SWING_TIMER, data.getFloat(DATA_SWING_TIMER), false);
        data.incrementData(DATA_SWING_TIMER, 6, swinging);
        data.set("fiskheroes:prev_web_rappel_timer", data.getFloat(DATA_RAPPEL_TIMER), false);
        data.incrementData(DATA_RAPPEL_TIMER, 8, rappelling);
    }

    /** Original {@code CommonEntityHandler}: every rope in range pulls on the ticking player. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Player player = event.player;
        for (WebRopeEntity rope : player.level().getEntitiesOfClass(WebRopeEntity.class, player.getBoundingBox().inflate(128.0))) {
            rope.updateAll(player);
        }
    }
}
