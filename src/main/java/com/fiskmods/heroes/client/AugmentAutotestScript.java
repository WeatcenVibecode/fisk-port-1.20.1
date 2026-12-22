package com.fiskmods.heroes.client;

import com.fiskmods.heroes.common.augment.Augments;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.container.SuitAugmentorMenu;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@code aug_gui}: the Suit Augmentor with an Iron Man chestplate and a stack of tier III upgrades; one is spent, then the
 * augmented piece is worn and the resulting attributes are logged.
 */
final class AugmentAutotestScript {
    private static final Logger LOGGER = LoggerFactory.getLogger("FiskHeroes-Autotest");

    private AugmentAutotestScript() {
    }

    static void tick(Minecraft mc, int t, String fileName) {
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) {
            return;
        }
        if (fileName.startsWith("aug_blast")) {
            if (t == 26) {
                server.execute(() -> {
                    ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                    HeroDataProvider.get(sp).ifPresent(data -> com.fiskmods.heroes.common.combat.BlastEffect.cast(sp, data,
                            "fiskheroes:lightning_cast", sp.getEyePosition().add(sp.getLookAngle().scale(10.0))));
                });
            }
            return;
        }
        if (fileName.startsWith("aug_class")) {
            return;
        }
        if (fileName.startsWith("aug_spark")) {
            boolean scythe = fileName.contains("scythe");
            if (t >= 4) {
                server.execute(() -> {
                    ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                    if (t == 4) {
                        sp.getInventory().selected = 0;
                        sp.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(scythe
                                ? BlocksItemsModule.RUPTURES_SCYTHE.get() : BlocksItemsModule.COLD_GUN.get()));
                    }
                    HeroDataProvider.get(sp).ifPresent(data -> {
                        if (scythe) {
                            data.set("fiskheroes:energy_charge", 1.0f, true);
                        } else {
                            data.set("fiskheroes:aiming", true, true);
                            data.set("fiskheroes:aiming_timer", 1.0f, true);
                        }
                    });
                });
            }
            return;
        }
        if (fileName.startsWith("aug_quiver")) {
            if (t == 4) {
                server.execute(() -> {
                    ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                    ItemStack quiver = new ItemStack(BlocksItemsModule.QUIVER.get());
                    com.fiskmods.heroes.common.item.weapons.QuiverItem.saveSlots(quiver, java.util.List.of(
                            new ItemStack(net.minecraft.world.item.Items.ARROW, 20),
                            new ItemStack(net.minecraft.world.item.Items.ARROW, 12)));
                    sp.getInventory().setItem(9, quiver);
                });
            }
            return;
        }
        if (t == 4) {
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                ItemStack suit = sp.getItemBySlot(EquipmentSlot.CHEST).copy();
                Augments.setLevel(suit, 1, 2);
                Augments.setLevel(suit, 3, 2);
                sp.openMenu(new SimpleMenuProvider(
                        (id, inventory, player) -> new SuitAugmentorMenu(id, inventory, ContainerLevelAccess.NULL),
                        Component.translatable("gui.suit_augmentor")));
                sp.containerMenu.getSlot(SuitAugmentorMenu.SUIT).set(suit);
                sp.containerMenu.getSlot(SuitAugmentorMenu.UPGRADE)
                        .set(new ItemStack(BlocksItemsModule.SUIT_UPGRADES.get(2).get(), 8));
            });
        }
        if (t == 18) {
            Screenshot.grab(mc.gameDirectory, fileName.replace(".png", "_before.png"), mc.getMainRenderTarget(), c -> { });
        }
        if (t == 20) {
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                if (!(sp.containerMenu instanceof SuitAugmentorMenu menu)) {
                    LOGGER.error("[FiskHeroes-Autotest] AUG menu did not open: {}", sp.containerMenu);
                    return;
                }
                log(sp, "plain");
                boolean spent = menu.clickMenuButton(sp, 0);
                boolean maxed = menu.clickMenuButton(sp, 1);
                LOGGER.info("[FiskHeroes-Autotest] AUG spent={} maxedRefused={} upgrades={} left={}", spent, !maxed,
                        Integer.toHexString(Augments.upgrades(menu.suit())), menu.upgrade().getCount());
                sp.setItemSlot(EquipmentSlot.CHEST, menu.suit().copy());
            });
        }
        if (t == 26) {
            server.execute(() -> log(server.getPlayerList().getPlayers().get(0), "augmented"));
        }
    }

    private static void log(ServerPlayer sp, String label) {
        Hero hero = HeroHelper.getHero(sp);
        if (hero == null) {
            return;
        }
        HeroDataProvider.get(sp).ifPresent(data -> {
            var proxy = HeroHelper.createProxy(sp, data);
            LOGGER.info("[FiskHeroes-Autotest] AUG {} attributes={}", label, hero.resolveAttributes(proxy));
        });
    }
}
