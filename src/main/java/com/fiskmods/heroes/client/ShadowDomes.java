package com.fiskmods.heroes.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.entity.ShadowDomeEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** Original {@code ShadowDome}: under a dome the sky gives almost no light. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT)
public final class ShadowDomes {
    private record Dome(double x, double y, double z, float radius, int steps) {
        boolean contains(BlockPos pos) {
            double dx = pos.getX() + 0.5 - x, dy = pos.getY() + 0.5 - y, dz = pos.getZ() + 0.5 - z;
            return dx * dx + dy * dy + dz * dz < radius * radius;
        }
    }

    /** Read by the chunk builders on their own threads. */
    private static volatile Dome[] domes = {};

    private ShadowDomes() {}

    /** The packed light of {@code pos}, with the sky's share taken away under a dome. */
    public static int darken(int light, BlockPos pos) {
        for (Dome dome : domes) {
            if (dome.contains(pos)) {
                int sky = light >> 20 & 15;
                int dimmed = Mth.ceil(Mth.lerp(dome.steps / 4.0f, sky, Math.min(sky, 2)));
                return light & ~(15 << 20) | dimmed << 20;
            }
        }
        return light;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        List<Dome> now = new ArrayList<>();
        if (mc.level != null) {
            for (var entity : mc.level.entitiesForRendering()) {
                if (entity instanceof ShadowDomeEntity dome) {
                    int steps = Math.round(Math.min(dome.castTimer(1.0f) * 2.0f, 1.0f) * 4.0f);
                    now.add(new Dome(dome.getX(), dome.getY() + 0.5, dome.getZ(), dome.getMaxRadius(), steps));
                }
            }
        }
        Dome[] next = now.toArray(Dome[]::new);
        if (java.util.Arrays.equals(domes, next)) {
            return;
        }
        List<Dome> changed = new ArrayList<>(now);
        for (Dome old : domes) {
            if (!changed.remove(old)) {
                changed.add(old);
            }
        }
        domes = next;
        if (mc.level != null) {
            for (Dome dome : changed) {
                int r = Mth.ceil(dome.radius);
                int x = Mth.floor(dome.x), y = Mth.floor(dome.y), z = Mth.floor(dome.z);
                mc.levelRenderer.setBlocksDirty(x - r, y - r, z - r, x + r, y + r, z + r);
            }
        }
    }
}
