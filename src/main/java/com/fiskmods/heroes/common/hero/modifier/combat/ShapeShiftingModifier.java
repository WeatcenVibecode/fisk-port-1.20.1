package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.network.DisguisePacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

/** Original {@code ModifierShapeShifting}: taking the appearance of a player picked by name. */
public class ShapeShiftingModifier extends AbstractCombatModifier {
    public static final String KEY_DISGUISE = "fiskheroes:disguise";
    public static final String KEY_TO = "fiskheroes:shape_shifting_to";
    public static final String KEY_TIMER = "fiskheroes:shape_shift_timer";
    private static final float SHIFT_TICKS = 50.0f;

    public ShapeShiftingModifier() {
        super("shape_shifting");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        float timer = data.getFloat(KEY_TIMER);
        if (timer <= 0.0f) {
            return;
        }
        float next = Math.max(timer - 1.0f / SHIFT_TICKS, 0.0f);
        data.set(KEY_TIMER, next, true);
        if (timer > 0.5f && next <= 0.5f) {
            data.set(KEY_DISGUISE, text(data, KEY_TO), true);
        }
    }

    /** Starts turning into {@code name}; an empty name returns the own appearance. */
    public static boolean shift(IHeroData data, String name) {
        if (data.getFloat(KEY_TIMER) > 0.0f || !name.matches("[A-Za-z0-9_]{0,16}")
                || name.equals(text(data, KEY_DISGUISE))) {
            return false;
        }
        data.set(KEY_TO, name, true);
        data.set(KEY_TIMER, 1.0f, true);
        return true;
    }

    /** The name a shape shifter is wearing the face of, or null. */
    @Nullable
    public static String disguiseOf(Player player) {
        Hero hero = HeroHelper.getHero(player);
        if (hero == null || hero.getKeyBinds().stream().noneMatch(def -> "SHAPE_SHIFT".equals(def.id()))) {
            return null;
        }
        String name = HeroDataProvider.get(player).map(data -> text(data, KEY_DISGUISE)).orElse("");
        return name.isEmpty() ? null : name;
    }

    private static String text(IHeroData data, String key) {
        return data.getRaw(key) instanceof String name ? name : "";
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed) return;
        if ("SHAPE_SHIFT".equals(keyBindId)) {
            if (data.getFloat(KEY_TIMER) <= 0.0f) {
                ModNetwork.sendToPlayer(player, new DisguisePacket(""));
            }
        } else if ("SHAPE_SHIFT_RESET".equals(keyBindId)) {
            shift(data, "");
        }
    }
}
