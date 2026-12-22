package com.fiskmods.heroes.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.animation.ClientAnimations;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.flight.CeilingCrawl;
import com.fiskmods.heroes.common.network.HeroKeyBindPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.web.WebSwing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/**
 * Client input and camera of web swinging and ceiling crawling: the right click that shoots, the rappel wheel, attaching
 * to and dropping from ceilings, the upside-down view and the swing field of view.
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class WebClient {
    private static boolean prevJump;
    /** Ticks since attaching; as in the original, the wearer may only fall off the end of a ceiling after half a second. */
    private static int crawlTicks;

    private WebClient() {}

    @Nullable
    private static IHeroData data(@Nullable LocalPlayer player) {
        return player == null ? null : HeroDataProvider.get(player).orElse(null);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.END) {
            ClientAnimations.tick(mc);
            tryAttach(mc);
            return;
        }
        boolean jump = mc.options.keyJump.isDown();
        IHeroData data = data(mc.player);
        if (CeilingCrawl.isCrawling(data) && !mc.isPaused()) {
            if (jump && !prevJump && mc.screen == null) {
                mc.player.setOnGround(false); // no jump off the ceiling, just let go
                crawl(data, false);
            } else if (++crawlTicks >= 10 && !CeilingCrawl.underCeiling(mc.player)) {
                crawl(data, false);
            }
        }
        prevJump = jump;
    }

    /** Original {@code ModifierWallCrawling}: sneaking while bumping into a ceiling you look at sticks to it. */
    private static void tryAttach(Minecraft mc) {
        LocalPlayer player = mc.player;
        IHeroData data = data(player);
        if (data == null || mc.isPaused() || CeilingCrawl.isCrawling(data) || !player.isShiftKeyDown() || !player.verticalCollision
                || player.onGround() || data.getFloat(WebSwing.DATA_RAPPEL_TIMER) != 0.0f
                || data.getBoolean("fiskheroes:wall_crawling_disabled") || WebSwing.findModifier(player, "wall_crawling") == null) {
            return;
        }
        HitResult hit = player.pick(3.0, 1.0f, false);
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK && block.getDirection() == Direction.DOWN) {
            float height = player.getBbHeight();
            player.setDeltaMovement(Vec3.ZERO);
            crawl(data, true);
            // Crouched against the ceiling: make room for the full height the wearer hangs with
            player.refreshDimensions();
            player.setPos(player.getX(), player.getY() - Math.max(0.0f, player.getBbHeight() - height), player.getZ());
        }
    }

    private static void crawl(IHeroData data, boolean attach) {
        crawlTicks = 0;
        data.set(CeilingCrawl.DATA_CEILING, attach, false);
        ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.CEILING_CRAWL, attach ? 1 : 0, true));
    }

    /** Right click with an empty hand shoots a web instead of using whatever is under the crosshair. */
    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        IHeroData data = data(player);
        if (data == null || !event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND
                || !player.getMainHandItem().isEmpty() || !data.getBoolean("fiskheroes:web_swinging")
                || data.getBoolean("fiskheroes:aiming") || mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY
                || WebSwing.findModifier(player, "web_swinging") == null) {
            return;
        }
        if (data.getInt("fiskheroes:web_swing_cooldown") <= 0) {
            ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.WEB_SHOOT, 0, true));
        }
        event.setCanceled(true);
        event.setSwingHand(false); // swinging the arm would cut the line
    }

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        IHeroData data = data(Minecraft.getInstance().player);
        if (data == null || Minecraft.getInstance().screen != null || event.getScrollDelta() == 0.0
                || data.getFloat(WebSwing.DATA_RAPPEL_TIMER) < 1.0f) {
            return;
        }
        ModNetwork.sendToServer(new HeroKeyBindPacket(HeroKeyBindPacket.ActionType.WEB_RAPPEL,
                event.getScrollDelta() > 0.0 ? 1 : -1, true));
        event.setCanceled(true);
    }

    private static float rappel(IHeroData data, float partialTick) {
        float now = data.getFloat(WebSwing.DATA_RAPPEL_TIMER);
        float prev = data.getRaw("fiskheroes:prev_web_rappel_timer") != null ? data.getFloat("fiskheroes:prev_web_rappel_timer") : now;
        return Mth.lerp(partialTick, prev, now);
    }

    /** The view turns upside down on ceilings and on a rappel line (original {@code CameraHandler}). */
    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer player = Minecraft.getInstance().player;
        IHeroData data = data(player);
        if (data == null || Minecraft.getInstance().getCameraEntity() != player) {
            return;
        }
        float partial = (float) event.getPartialTick();
        float turn = ClientAnimations.invertTimer(player, partial) + rappel(data, partial);
        if (turn != 0.0f) {
            event.setRoll(event.getRoll() + turn * 180.0f);
        }
    }

    /** While upside down the mouse has to work the other way round (original {@code SHEntityRenderer}). */
    public static boolean isViewInverted() {
        IHeroData data = data(Minecraft.getInstance().player);
        return data != null && (data.getFloat(WebSwing.DATA_RAPPEL_TIMER) > 0.0f || CeilingCrawl.isCrawling(data));
    }

    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        IHeroData data = HeroDataProvider.get(event.getPlayer()).orElse(null);
        if (data == null) {
            return;
        }
        float swing = data.getFloat(WebSwing.DATA_SWING_TIMER) * (1.0f - data.getFloat(WebSwing.DATA_RAPPEL_TIMER));
        if (swing > 0.0f) {
            event.setNewFovModifier(event.getNewFovModifier() + swing * 0.5f);
        }
    }
}
