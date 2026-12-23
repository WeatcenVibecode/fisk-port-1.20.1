package com.fiskmods.heroes.common.command;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.AugmentRegistry;
import com.fiskmods.heroes.common.hero.FabricatorRegistry;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.hero.PowerRegistry;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.fiskmods.heroes.pack.HeroPackLoader;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.util.stream.Stream;

@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FiskHeroesCommand {
    private static final SuggestionProvider<CommandSourceStack> HERO_SUGGESTIONS = (ctx, builder) -> {
        Stream<String> names = HeroRegistry.getAll().stream()
                .flatMap(h -> Stream.of(h.getId().getPath(), h.getId().toString()));
        return SharedSuggestionProvider.suggest(names, builder);
    };

    private FiskHeroesCommand() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        // Original CommandSeeMartians
        event.getDispatcher().register(Commands.literal("seemartians")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("flag", com.mojang.brigadier.arguments.BoolArgumentType.bool())
                        .executes(ctx -> seeMartians(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                com.mojang.brigadier.arguments.BoolArgumentType.getBool(ctx, "flag")))
                        .then(Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player())
                                .executes(ctx -> seeMartians(ctx.getSource(),
                                        net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "player"),
                                        com.mojang.brigadier.arguments.BoolArgumentType.getBool(ctx, "flag"))))));
        event.getDispatcher().register(
                Commands.literal("fiskheroes")
                        .then(Commands.literal("list")
                                .executes(ctx -> {
                                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                                            "[FiskHeroes] Loaded: %d heroes, %d powers, %d augments, %d fabricator nodes.",
                                            HeroRegistry.size(), PowerRegistry.size(), AugmentRegistry.size(), FabricatorRegistry.size())), false);
                                    return 1;
                                }))
                        .then(Commands.literal("suit")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("hero", StringArgumentType.greedyString())
                                        .suggests(HERO_SUGGESTIONS)
                                        .executes(ctx -> equipSuit(ctx.getSource(), StringArgumentType.getString(ctx, "hero")))))
                        .then(Commands.literal("info")
                                .executes(ctx -> showInfo(ctx.getSource())))
                        .then(Commands.literal("reload")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> {
                                    // Look through the hero pack folder again
                                    com.fiskmods.heroes.pack.ExternalPacks.setGameDir(FMLPaths.GAMEDIR.get());
                                    com.fiskmods.heroes.common.sound.FiskSoundEvents.forget();
                                    com.fiskmods.heroes.common.sound.SoundRange.forget();
                                    com.fiskmods.heroes.common.sound.HeroSounds.forget();
                                    com.fiskmods.heroes.common.data.AnimationVars.forget();
                                    com.fiskmods.heroes.pack.PackData.forget();
                                    HeroPackLoader.LoadReport report = HeroPackLoader.loadFromClasspath();
                                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                                            "[FiskHeroes] Reloaded %d heroes, %d powers (%d errors).",
                                            report.heroes(), report.powers(), report.errors().size())), true);
                                    com.fiskmods.heroes.pack.PackProblems.tell(message -> ctx.getSource().sendSuccess(() -> message, false));
                                    return 1;
                                }))
        );
    }

    private static int equipSuit(CommandSourceStack source, String query) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Only players can equip suits."));
            return 0;
        }
        Hero hero = HeroRegistry.findByNameOrAlias(query);
        if (hero == null) {
            source.sendFailure(Component.literal("Unknown hero: " + query));
            return 0;
        }
        for (EquipmentSlot slot : hero.getRequiredSlots()) {
            ItemStack piece = SuperheroArmorItem.createSuitPiece(hero, slot);
            player.setItemSlot(slot, piece);
        }
        source.sendSuccess(() -> Component.literal("Equipped suit: ").append(Component.translatable(hero.getName())), true);
        return 1;
    }

    private static int showInfo(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Only players have worn hero info."));
            return 0;
        }
        Hero hero = HeroHelper.getHero(player);
        if (hero == null) {
            source.sendSuccess(() -> Component.literal("No complete FiskHeroes suit equipped."), false);
            return 1;
        }
        HeroDataProvider.get(player).ifPresent(data -> {
            var proxy = HeroHelper.createProxy(player, data);
            int tier = hero.resolveTier(proxy);
            source.sendSuccess(() -> Component.literal("Hero: ")
                    .append(Component.translatable(hero.getName()))
                    .append(" (Tier " + tier + ", ID: " + hero.getId() + ")"), false);
            source.sendSuccess(() -> Component.literal("Powers: " + hero.getPowers()), false);
            source.sendSuccess(() -> Component.literal("Data: " + data.getAll()), false);
        });
        return 1;
    }

    private static int seeMartians(CommandSourceStack source, ServerPlayer player, boolean flag) {
        com.fiskmods.heroes.common.data.HeroDataProvider.get(player).ifPresent(data -> {
            data.set("fiskheroes:penetrate_martian_invis", flag, true);
            com.fiskmods.heroes.common.network.ModNetwork.sendToTrackingAndSelf(player,
                    new com.fiskmods.heroes.common.network.SyncHeroDataPacket(player.getId(), data.popDirtyTag()));
        });
        boolean self = source.getEntity() == player;
        source.sendSuccess(() -> self
                ? Component.translatable("commands.seemartians.success.self", flag)
                : Component.translatable("commands.seemartians.success.other", player.getGameProfile().getName(), flag), true);
        return 1;
    }
}
