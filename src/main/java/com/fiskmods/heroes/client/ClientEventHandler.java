package com.fiskmods.heroes.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.network.HeroKeyBindPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientEventHandler {
    private static final boolean[] LAST_ABILITY_STATE = new boolean[5];
    private static boolean lastAimState;
    private static boolean lastUseState;
    private static boolean lastShieldBlockState;

    private ClientEventHandler() {}

    /** Holding the utility belt key turns the scroll wheel into gadget selection. */
    /** The original zoomed in by 15% as the compound bow was drawn; vanilla only does so for its own bow. */
    @SubscribeEvent
    public static void onBowZoom(net.minecraftforge.client.event.ComputeFovModifierEvent event) {
        var player = event.getPlayer();
        if (player.isUsingItem() && player.getUseItem().getItem()
                instanceof com.fiskmods.heroes.common.item.weapons.CompoundBowItem) {
            float draw = (float) Math.min(1, player.getTicksUsingItem() / Math.max(1,
                    com.fiskmods.heroes.common.item.weapons.WeaponRaycastHelper.getHeroReducedAttribute(player,
                            com.fiskmods.heroes.common.hero.HeroAttribute.BOW_DRAWBACK, 30)));
            event.setNewFovModifier(event.getNewFovModifier() * (1 - draw * draw * 0.15f));
        }
    }

    @SubscribeEvent
    public static void onScroll(net.minecraftforge.client.event.InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || event.getScrollDelta() == 0.0) {
            return;
        }
        Hero hero = HeroHelper.getHero(mc.player);
        if (hero == null) {
            return;
        }
        if (com.fiskmods.heroes.common.data.HeroDataProvider.get(mc.player)
                .map(d -> d.getBoolean("fiskheroes:telekinesis")).orElse(false)) {
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.TELEKINESIS_SCROLL,
                    event.getScrollDelta() > 0.0 ? 1 : -1, true));
            event.setCanceled(true);
            return;
        }
        // Holding the super-speed key, the wheel picks the speed (original ModifierSuperSpeed.onScrollWheel)
        if (keyHeld(hero, "SUPER_SPEED") && com.fiskmods.heroes.common.data.HeroDataProvider.get(mc.player)
                .map(d -> d.getBoolean("fiskheroes:speeding")).orElse(false)) {
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.SPEED_DELTA,
                    event.getScrollDelta() > 0.0 ? 1 : -1, true));
            event.setCanceled(true);
            return;
        }
        // Original ItemCompoundBow: with the bow in hand, the wheel picks the arrow while sneaking or cycling
        if (mc.player.getMainHandItem().getItem() instanceof com.fiskmods.heroes.common.item.weapons.CompoundBowItem
                && (mc.player.isShiftKeyDown() || keyHeld(hero, "QUIVER_CYCLE"))
                && com.fiskmods.heroes.common.item.weapons.QuiverItem.findQuiverWithArrows(mc.player) != null) {
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.QUIVER_SCROLL,
                    event.getScrollDelta() > 0.0 ? 1 : -1, true));
            event.setCanceled(true);
            return;
        }
        if (keyHeld(hero, "SIZE_MANIPULATION")) {
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.SIZE_SCROLL,
                    event.getScrollDelta() > 0.0 ? 1 : -1, true));
            event.setCanceled(true);
            return;
        }
        if (keyHeld(hero, "GRAVITY_MANIPULATION")) {
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.GRAVITY_SCROLL,
                    event.getScrollDelta() > 0.0 ? 1 : -1, true));
            event.setCanceled(true);
            return;
        }
        if (keyHeld(hero, "UTILITY_BELT")) {
            EquipmentWheelHud.scrolled(event.getScrollDelta() > 0.0 ? -1 : 1);
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.EQUIPMENT_SCROLL,
                    event.getScrollDelta() > 0.0 ? -1 : 1, true));
            event.setCanceled(true);
            return;
        }
        // While a tentacle holds something the wheel moves it closer or further instead of switching slots
        var data = HeroDataProvider.get(mc.player).orElse(null);
        if (data != null && com.fiskmods.heroes.common.hero.modifier.combat.TentaclesModifier.isDeployed(data)
                && data.getInt("fiskheroes:grab_id") > -1) {
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.TENTACLE_SCROLL,
                    event.getScrollDelta() > 0.0 ? 1 : -1, true));
            event.setCanceled(true);
        }
    }

    private static boolean keyHeld(Hero hero, String keyBind) {
        return hero.getKeyBinds().stream().anyMatch(def -> keyBind.equals(def.id())
                && def.slot() > 0 && def.slot() <= ClientKeyBindings.ABILITY_KEYS.length
                && ClientKeyBindings.ABILITY_KEYS[def.slot() - 1].isDown());
    }

    /** Original key slot -1 is the attack button: held, it takes aim where the suit can aim right now. */
    private static boolean attackAims(Minecraft mc) {
        if (mc.player == null || mc.screen != null) {
            return false;
        }
        Hero hero = HeroHelper.getHero(mc.player);
        var data = HeroDataProvider.get(mc.player).orElse(null);
        if (hero == null || data == null
                || hero.getKeyBinds().stream().noneMatch(def -> def.slot() == ClientKeyBindings.AIM_SLOT)) {
            return false;
        }
        var proxy = HeroHelper.createProxy(mc.player, data);
        var canAim = hero.getSuppliedFunctions().get("canAim");
        return hero.isKeyBindEnabled(proxy, "AIM")
                && (canAim == null || !Boolean.FALSE.equals(canAim.invoke(proxy)));
    }

    /** The button that aims neither strikes nor mines. */
    @SubscribeEvent
    public static void onAttack(net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isAttack() && attackAims(Minecraft.getInstance())) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    /** Original: no block over the eyes while phasing, no flames over them for the fire proof. */
    @SubscribeEvent
    public static void onScreenEffect(net.minecraftforge.client.event.RenderBlockScreenEffectEvent event) {
        var player = event.getPlayer();
        Hero hero = HeroHelper.getHero(player);
        if (hero == null) {
            return;
        }
        var type = event.getOverlayType();
        if (type == net.minecraftforge.client.event.RenderBlockScreenEffectEvent.OverlayType.BLOCK
                && com.fiskmods.heroes.common.hook.MixinHooks.isIntangible(player)) {
            event.setCanceled(true);
        } else if (type == net.minecraftforge.client.event.RenderBlockScreenEffectEvent.OverlayType.FIRE
                && HeroDataProvider.get(player).map(data -> HeroHelper.getActiveModifiers(hero,
                        HeroHelper.createProxy(player, data)).stream()
                .anyMatch(entry -> "fire_immunity".equals(entry.getBaseId().getPath()))).orElse(false)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END) {
            // Original RenderPropParticles emits as the tick starts: at speed the trail is left behind, not ahead
            com.fiskmods.heroes.client.particle.ParticleEmitterEngine.tick(mc);
            return;
        }
        if (mc.level != null && !mc.isPaused()) {
            com.fiskmods.heroes.common.gravity.GravityFields.tick(mc.level);
        }
        com.fiskmods.heroes.client.sound.SoundStateListeners.tick(mc);
        if (mc.player == null || mc.screen != null) {
            if (mc.player == null) {
                com.fiskmods.heroes.client.spell.SpellClient.reset();
            }
            return;
        }

        Hero hero = HeroHelper.getHero(mc.player);
        if (hero == null) {
            com.fiskmods.heroes.client.spell.SpellClient.reset();
            return;
        }

        HeroDataProvider.get(mc.player).ifPresent(data -> {
            ControlledFlightClient.tick(mc, mc.player, data);
            GlideClient.tick(mc.player, data);
            TentacleLiftClient.tick(mc.player, hero, data);
            PlainFlightClient.tick(mc.player, hero, data);
            // Original ModifierSonicWaves: screaming downward holds the body up
            if (data.getBoolean("fiskheroes:sonic_waves") && !mc.player.getAbilities().flying && !mc.isPaused()) {
                float down = Math.max(mc.player.getXRot() - 45.0f, 0.0f) / 45.0f;
                mc.player.setDeltaMovement(mc.player.getDeltaMovement().add(0.0, 0.05 * down, 0.0));
            }
            // Hold-to-aim + Right-Click-to-fire for non-charging hold attacks (repulsor_blast, energy_bolt/crab cannon)
            // Use raw isDown() edge detection because vanilla handleKeybinds() consumes keyUse clicks earlier in the tick.
            boolean useDown = mc.options.keyUse.isDown();
            if (useDown && !lastUseState && data.getBoolean("fiskheroes:aiming")) {
                ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.AIM_FIRE, 0, true));
            }
            if (useDown && !lastUseState && !data.getBoolean("fiskheroes:aiming") && mc.player.getMainHandItem().isEmpty()
                    && data.getInt("fiskheroes:utility_belt_type") >= 0) {
                ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.USE_GADGET, 0, true));
            }
            // Original RIGHT_CLICK_AIR / RIGHT_CLICK_BLOCK abilities; a click on an entity is neither
            if (useDown && !lastUseState && (mc.hitResult == null
                    || mc.hitResult.getType() != net.minecraft.world.phys.HitResult.Type.ENTITY)) {
                boolean onBlock = mc.hitResult != null
                        && mc.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK;
                ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.RIGHT_CLICK,
                        onBlock ? 1 : 0, true));
            }
            lastUseState = useDown;

            // Right-click hold enters shield block stance when shield is deployed (and not aiming)
            boolean blockDown = !data.getBoolean("fiskheroes:aiming") && data.getBoolean("fiskheroes:shield") && useDown;
            if (blockDown != lastShieldBlockState) {
                lastShieldBlockState = blockDown;
                ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.SHIELD_BLOCK, 0, blockDown));
            }
        });

        for (int i = 0; i < ClientKeyBindings.ABILITY_KEYS.length; i++) {
            KeyMapping key = ClientKeyBindings.ABILITY_KEYS[i];
            boolean down = key.isDown();
            if (down != LAST_ABILITY_STATE[i]) {
                LAST_ABILITY_STATE[i] = down;
                ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.ABILITY_SLOT, i + 1, down));
            }
            while (key.consumeClick()) {
                // Drain queued clicks cleanly
            }
        }

        boolean aimDown = ClientKeyBindings.ABILITY_AIM.isDown() || mc.options.keyAttack.isDown() && attackAims(mc);
        if (aimDown != lastAimState) {
            lastAimState = aimDown;
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.ABILITY_SLOT, ClientKeyBindings.AIM_SLOT, aimDown));
        }
        while (ClientKeyBindings.ABILITY_AIM.consumeClick()) {
            // Drain queued clicks cleanly
        }

        while (ClientKeyBindings.MASK_TOGGLE.consumeClick()) {
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.MASK_TOGGLE, 0, true));
        }
        while (ClientKeyBindings.EQUIP_ITEM.consumeClick()) {
            com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.weaponKey(mc.player);
        }
        while (ClientKeyBindings.SPEED_UP.consumeClick()) {
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.SPEED_DELTA, 1, true));
        }
        while (ClientKeyBindings.SPEED_DOWN.consumeClick()) {
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.SPEED_DELTA, -1, true));
        }

        HeroDataProvider.get(mc.player).ifPresent(data -> {
            HeroEntityProxy proxy = HeroHelper.createProxy(mc.player, data);
            com.fiskmods.heroes.client.spell.SpellClient.tick(mc, hero, proxy, data);
        });
    }
}
