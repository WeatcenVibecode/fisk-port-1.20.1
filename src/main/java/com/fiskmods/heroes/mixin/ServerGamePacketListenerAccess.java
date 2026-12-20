package com.fiskmods.heroes.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets controlled flight clear the server's "floating too long" kick counter (the client moves itself in 1.20). */
@Mixin(ServerGamePacketListenerImpl.class)
public interface ServerGamePacketListenerAccess {
    @Accessor("aboveGroundTickCount")
    void fiskheroes$setAboveGroundTickCount(int value);
}
