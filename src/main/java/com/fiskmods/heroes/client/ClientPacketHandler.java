package com.fiskmods.heroes.client;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class ClientPacketHandler {
    private ClientPacketHandler() {}

    public static void handleSyncHeroData(int entityId, CompoundTag tag) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity entity = mc.level.getEntity(entityId);
        if (entity instanceof LivingEntity living) {
            if (entity == mc.player) {
                // The local client owns its barrel roll (it drives the movement); the server's copy would arrive a few ticks stale.
                tag.remove(com.fiskmods.heroes.common.flight.ControlledFlight.ROLL_TIMER);
            }
            HeroDataProvider.get(living).ifPresent(data -> data.deserializeNBT(tag));
        }
    }
}
