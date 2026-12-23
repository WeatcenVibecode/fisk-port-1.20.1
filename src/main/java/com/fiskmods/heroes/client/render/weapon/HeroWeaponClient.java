package com.fiskmods.heroes.client.render.weapon;

import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.network.HeroKeyBindPacket;
import com.fiskmods.heroes.common.hero.SuitWeapons;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.fisktag.client.weapon.WeaponItemRenderer;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.item.weapons.AbstractEnergyGunItem;
import com.fiskmods.heroes.common.item.weapons.CompoundBowItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * What the hero weapons need from the client: the hook that routes their items to {@link HeroWeaponRenderer}, the
 * 1.7.10 first person arm, the second weapon of a dual pair, and the timers their renderers read
 * ({@code AIMING_TIMER}, {@code HORIZONTAL_BOW_TIMER}, the gun effect timers and the tonfa grip).
 */
public enum HeroWeaponClient implements IClientItemExtensions {
    INSTANCE;

    private static final class State {
        float aiming, prevAiming;
        float horizontal, prevHorizontal;
        final float[] recoil = new float[2];
        final float[] prevRecoil = new float[2];
        final int[] flash = new int[2];
        /** Bit 0: the left tonfa is turned around, bit 1: the right one. */
        int tonfa;
    }

    private static final Map<LivingEntity, State> STATES = new WeakHashMap<>();
    static final int LEFT = 0;
    static final int RIGHT = 1;

    @Nullable private static LivingEntity renderedEntity;
    private static int shots;
    private int usedAt = Integer.MIN_VALUE;

    public static void register(IEventBus modBus) {
        modBus.addListener(HeroWeaponClient::addLayers);
        MinecraftForge.EVENT_BUS.addListener(HeroWeaponClient::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(HeroWeaponClient::onRenderHand);
        MinecraftForge.EVENT_BUS.addListener((RenderLivingEvent.Pre<?, ?> event) -> renderedEntity = event.getEntity());
        MinecraftForge.EVENT_BUS.addListener((RenderLivingEvent.Post<?, ?> event) -> renderedEntity = null);
    }

    /** The entity whose held items are being drawn in the world, if any. */
    @Nullable
    static LivingEntity renderedEntity() {
        return renderedEntity;
    }

    private static State state(LivingEntity entity) {
        return STATES.computeIfAbsent(entity, e -> new State());
    }

    /** The weapon key: a single weapon changes hands at once, several open the menu. */
    public static void weaponKey(LocalPlayer player) {
        Hero hero = HeroHelper.getHero(player);
        IHeroData data = HeroDataProvider.get(player).orElse(null);
        if (hero == null || data == null || player.isUsingItem() || data.getBoolean("fiskheroes:aiming")
                || !SuitWeapons.canEquip(player, hero)) {
            return;
        }
        if (hero.getWeapons().size() == 1) {
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.EQUIP_ITEM, 0, true));
        } else {
            Minecraft.getInstance().setScreen(new EquipmentMenuScreen(hero));
        }
    }

    /** A gun fired on this client: {@code GunEffectManager.shoot}. A pair takes turns. */
    public static void shot(Player player, boolean dual) {
        State state = state(player);
        int side = dual && (shots++ & 1) != 0 ? LEFT : RIGHT;
        state.recoil[side] += 1;
        // Propellant recoil (1 for gunpowder) times the gun's: 0.4 for the Beretta, 0.7 for the Desert Eagle
        com.fiskmods.heroes.client.HeroCamera.gunShot(player, side == RIGHT ? 1 : -1, dual ? 0.4f : 0.7f);
        state.flash[side] = 3;
        INSTANCE.usedAt = player.tickCount;
    }

    /** The tonfa swung: the original turns the grip around on every swing. */
    public static void tonfaSwung(LivingEntity entity, InteractionHand hand) {
        state(entity).tonfa ^= hand == InteractionHand.MAIN_HAND ? 2 : 1;
    }

    static boolean tonfaTurned(LivingEntity entity, boolean left) {
        return (state(entity).tonfa & (left ? 1 : 2)) != 0;
    }

    static float aiming(@Nullable LivingEntity entity, float partial) {
        State state = entity == null ? null : STATES.get(entity);
        return state == null ? 0 : Mth.lerp(partial, state.prevAiming, state.aiming);
    }

    static float horizontalBow(@Nullable LivingEntity entity, float partial) {
        State state = entity == null ? null : STATES.get(entity);
        return state == null ? 0 : Mth.lerp(partial, state.prevHorizontal, state.horizontal);
    }

    static float gunRecoil(@Nullable LivingEntity entity, int side, float partial) {
        State state = entity == null ? null : STATES.get(entity);
        return state == null ? 0 : Mth.lerp(partial, state.prevRecoil[side], state.recoil[side]);
    }

    static float muzzleFlash(@Nullable LivingEntity entity, int side, float partial) {
        State state = entity == null ? null : STATES.get(entity);
        return state == null || state.flash[side] <= 0 ? 0 : (state.flash[side] - partial) / 3;
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused()) {
            return;
        }
        for (Player player : mc.level.players()) {
            ItemStack held = player.getMainHandItem();
            boolean suited = HeroHelper.getHero(player) != null;
            // Original AIMING_TIMER: the aim key (or a stream weapon being held down)
            boolean aiming = suited && (player.isUsingItem() && player.getUseItem().getItem() instanceof AbstractEnergyGunItem
                    || com.fiskmods.heroes.common.data.HeroDataProvider.get(player)
                    .map(data -> data.getBoolean("fiskheroes:aiming")).orElse(false));
            boolean horizontal = suited && held.getItem() instanceof CompoundBowItem && CompoundBowItem.isHorizontal(held);
            State state = STATES.get(player);
            if (state == null) {
                if (!aiming && !horizontal) {
                    continue;
                }
                state = state(player);
            }
            state.prevAiming = state.aiming;
            state.aiming = Mth.clamp(state.aiming + (aiming ? 0.25f : -0.25f), 0, 1);
            state.prevHorizontal = state.horizontal;
            state.horizontal = Mth.clamp(state.horizontal + (horizontal ? 0.2f : -0.2f), 0, 1);
            for (int i = 0; i < 2; i++) {
                state.prevRecoil[i] = state.recoil[i];
                state.recoil[i] *= 0.35f;
                if (state.flash[i] > 0) {
                    state.flash[i]--;
                }
            }
        }
    }

    @Override
    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
        return HeroWeaponRenderer.instance();
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equipProcess, float swingProcess) {
        int since = player.tickCount - usedAt;
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        WeaponItemRenderer.legacyFirstPersonArm(pose, side, since >= 0 && since <= 4 ? 0 : equipProcess, swingProcess);
        HumanoidArm using = player.getUsedItemHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
        if (player.isUsingItem() && using == arm) {
            switch (stack.getUseAnimation()) {
                case BLOCK -> {
                    pose.translate(side * -0.5, 0.2, 0);
                    pose.mulPose(Axis.YP.rotationDegrees(side * 30));
                    pose.mulPose(Axis.XP.rotationDegrees(-80));
                    pose.mulPose(Axis.YP.rotationDegrees(side * 60));
                }
                case BOW -> {
                    // The guns use the bow animation too, but only the bow was drawn in the original
                    if (stack.getItem() instanceof CompoundBowItem) {
                        drawBow(pose, player, stack, partialTick);
                    }
                }
                default -> {}
            }
        }
        return true;
    }

    /** The bow drawing pose of 1.7.10's {@code ItemRenderer}. */
    private static void drawBow(PoseStack pose, LocalPlayer player, ItemStack stack, float partial) {
        pose.mulPose(Axis.ZP.rotationDegrees(-18));
        pose.mulPose(Axis.YP.rotationDegrees(-12));
        pose.mulPose(Axis.XP.rotationDegrees(-8));
        pose.translate(-0.9f, 0.2f, 0);
        float ticks = stack.getUseDuration() - (player.getUseItemRemainingTicks() - partial + 1);
        float pull = ticks / 20;
        pull = Math.min((pull * pull + pull * 2) / 3, 1);
        if (pull > 0.1f) {
            pose.translate(0, Mth.sin((ticks - 0.1f) * 1.3f) * 0.01f * (pull - 0.1f), 0);
        }
        pose.translate(0, 0, pull * 0.1f);
        pose.mulPose(Axis.ZP.rotationDegrees(-335));
        pose.mulPose(Axis.YP.rotationDegrees(-50));
        pose.translate(0, 0.5f, 0);
        pose.scale(1, 1, 1 + pull * 0.2f);
        pose.translate(0, -0.5f, 0);
        pose.mulPose(Axis.YP.rotationDegrees(50));
        pose.mulPose(Axis.ZP.rotationDegrees(335));
    }

    @Nullable
    private static HeroWeapon pairInHand(Player player) {
        ItemStack stack = player.getMainHandItem();
        HeroWeapon weapon = HeroWeapon.of(stack);
        return weapon != null && weapon.isDual(stack) && player.getOffhandItem().isEmpty() && !player.isInvisible()
                ? weapon : null;
    }

    /** First person: the second weapon in the empty off hand (original {@code SHRenderHooks.renderItemInFirstPerson}). */
    private static void onRenderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || event.getHand() != InteractionHand.OFF_HAND || !event.getItemStack().isEmpty()) {
            return;
        }
        HeroWeapon weapon = pairInHand(player);
        if (weapon == null) {
            return;
        }
        boolean mirrored = player.getMainArm() == HumanoidArm.RIGHT;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        WeaponItemRenderer.legacyFirstPersonArm(pose, mirrored ? -1 : 1, 0, 0);
        WeaponItemRenderer.legacyEquipped(pose, mirrored);
        HeroWeaponRenderer.instance().firstPerson(pose, event.getMultiBufferSource(), weapon, player.getMainHandItem(),
                player, mirrored, event.getPackedLight(), event.getPartialTick());
        pose.popPose();
    }

    private static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new OffhandLayer(renderer));
                renderer.addLayer(new EquippedWeaponLayer(renderer));
                renderer.addLayer(new QuiverLayer(renderer));
            }
        }
    }

    private static final class OffhandLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        private OffhandLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                           float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                           float netHeadYaw, float headPitch) {
            HeroWeapon weapon = pairInHand(player);
            if (weapon == null) {
                return;
            }
            HumanoidArm arm = player.getMainArm().getOpposite();
            pose.pushPose();
            getParentModel().translateToHand(arm, pose);
            HeroWeaponRenderer.instance().thirdPerson(pose, buffers, weapon, player.getMainHandItem(), player,
                    arm == HumanoidArm.LEFT, light, Minecraft.getInstance().getFrameTime());
            pose.popPose();
        }
    }
}
