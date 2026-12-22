package com.fiskmods.heroes.common.bullet;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Original {@code ItemBullet}. */
public class BulletItem extends Item {
    private static final ChatFormatting[] BARS = {ChatFormatting.GREEN, ChatFormatting.YELLOW, ChatFormatting.GOLD,
            ChatFormatting.RED, ChatFormatting.DARK_RED};

    public BulletItem(Properties properties) {
        super(properties);
    }

    private static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getDescriptionId(ItemStack stack) {
        return "item.bullet." + name(Bullet.get(stack).tip()) + ".name";
    }

    /** Every bullet that can be pressed, for the creative tab. */
    public List<ItemStack> variants() {
        List<ItemStack> list = new ArrayList<>();
        for (Bullet.Tip tip : Bullet.Tip.values()) {
            for (Bullet.Casing casing : Bullet.Casing.values()) {
                for (Bullet.Propellant propellant : Bullet.Propellant.values()) {
                    Bullet bullet = Bullet.of(tip, casing, propellant);
                    if (bullet.isStable()) {
                        list.add(bullet.create(this, 1));
                    }
                }
            }
        }
        return list;
    }

    private static MutableComponent strength(int strength, String key) {
        return Component.literal("▮".repeat(strength)).withStyle(BARS[strength - 1])
                .append(Component.literal("▮".repeat(5 - strength)).withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal(" ").append(Component.translatable(key)).withStyle(ChatFormatting.GRAY));
    }

    private static void percent(List<Component> tooltip, String key, float amount, boolean moreIsBetter) {
        if (Math.abs(amount) > 1.0e-4f) {
            String text = (amount > 0 ? "+" : "") + new DecimalFormat("#.##").format(amount * 100.0f) + "%";
            tooltip.add(Component.translatable(key, Component.literal(text)
                            .withStyle(amount > 0 == moreIsBetter ? ChatFormatting.BLUE : ChatFormatting.RED))
                    .withStyle(ChatFormatting.DARK_GREEN));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        Bullet bullet = Bullet.get(stack);
        tooltip.add(strength(bullet.casing().tolerance, "tooltip.bullet.casing." + name(bullet.casing())));
        tooltip.add(strength(bullet.propellant().power, "tooltip.bullet.propellant." + name(bullet.propellant())));
        for (Bullet.Modifier modifier : bullet.tip().modifiers) {
            tooltip.add(Component.translatable("tooltip.bullet.modifier." + name(modifier))
                    .withStyle(modifier.color, ChatFormatting.ITALIC));
            if (flag.isAdvanced()) {
                tooltip.add(Component.translatable("tooltip.bullet.modifier." + name(modifier) + ".desc")
                        .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            }
        }
        tooltip.add(Component.translatable("tooltip.bullet.damage", Component.literal(
                        "+" + new DecimalFormat("#.##").format(bullet.damage())).withStyle(ChatFormatting.GOLD))
                .withStyle(ChatFormatting.DARK_GREEN));
        percent(tooltip, "tooltip.bullet.accuracy", bullet.accuracy() - 1.0f, true);
        percent(tooltip, "tooltip.bullet.range", bullet.range() - 1.0f, true);
        percent(tooltip, "tooltip.bullet.speed", bullet.speed() - 1.0f, true);
        percent(tooltip, "tooltip.bullet.recoil", bullet.propellant().recoil - 1.0f, false);
    }
}
