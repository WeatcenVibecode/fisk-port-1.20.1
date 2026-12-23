package com.fiskmods.heroes.pack;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** What did not load from the hero packs, to be told in chat: the log alone is easy to miss. */
public final class PackProblems {
    private static final int SHOWN = 8;
    private static volatile List<String> heroes = List.of();
    private static volatile List<String> looks = List.of();

    private PackProblems() {}

    /** Errors of the hero, power and recipe files. */
    public static void heroes(List<String> errors) {
        heroes = List.copyOf(errors);
    }

    /** Errors of the renderers, models and animations; the client's side of a pack. */
    public static void looks(List<String> errors) {
        looks = List.copyOf(errors);
    }

    /** Says what is wrong, if hero packs are installed and something is. */
    public static void tell(Consumer<Component> chat) {
        if (ExternalPacks.packs().isEmpty()) {
            return;
        }
        List<String> all = new ArrayList<>(heroes);
        all.addAll(looks);
        if (all.isEmpty()) {
            return;
        }
        chat.accept(Component.literal("[FiskHeroes] Hero pack errors: " + all.size()).withStyle(ChatFormatting.RED));
        all.stream().limit(SHOWN).forEach(error -> chat.accept(Component.literal(" " + error).withStyle(ChatFormatting.GRAY)));
        if (all.size() > SHOWN) {
            chat.accept(Component.literal(" ... (logs/latest.log)").withStyle(ChatFormatting.GRAY));
        }
    }
}
