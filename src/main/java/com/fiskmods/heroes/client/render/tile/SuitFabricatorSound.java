package com.fiskmods.heroes.client.render.tile;

import com.fiskmods.heroes.common.tileentity.SuitFabricatorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** The original {@code PositionedSoundFabricator}: the hum of printing, swelling and dying with the head. */
public class SuitFabricatorSound extends AbstractTickableSoundInstance {
    private final SuitFabricatorBlockEntity tile;

    private SuitFabricatorSound(SuitFabricatorBlockEntity tile) {
        super(SoundEvent.createVariableRangeEvent(new ResourceLocation("fiskheroes", "block.suitfabricator.print")),
                SoundSource.BLOCKS, net.minecraft.util.RandomSource.create());
        this.tile = tile;
        this.looping = true;
        this.x = tile.getBlockPos().getX() + 0.5;
        this.y = tile.getBlockPos().getY() + 0.5;
        this.z = tile.getBlockPos().getZ() + 0.5;
        this.volume = 0.01f;
    }

    public static void play(SuitFabricatorBlockEntity tile) {
        Minecraft.getInstance().getSoundManager().play(new SuitFabricatorSound(tile));
    }

    @Override
    public void tick() {
        if (tile.isRemoved() || tile.warmup < 1.0e-4f) {
            tile.humming = false;
            stop();
        } else {
            volume = 0.3f * tile.warmup;
        }
    }
}
