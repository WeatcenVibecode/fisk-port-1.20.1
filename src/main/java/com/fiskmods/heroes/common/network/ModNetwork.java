package com.fiskmods.heroes.common.network;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class ModNetwork {
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(FiskHeroesMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int packetId = 0;

    private ModNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(packetId++, SyncHeroDataPacket.class,
                SyncHeroDataPacket::encode, SyncHeroDataPacket::decode, SyncHeroDataPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        CHANNEL.registerMessage(packetId++, HeroKeyBindPacket.class,
                HeroKeyBindPacket::encode, HeroKeyBindPacket::decode, HeroKeyBindPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        CHANNEL.registerMessage(packetId++, SpellCastPacket.class,
                SpellCastPacket::encode, SpellCastPacket::decode, SpellCastPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        CHANNEL.registerMessage(packetId++, ControlledFlightPacket.class,
                ControlledFlightPacket::encode, ControlledFlightPacket::decode, ControlledFlightPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        CHANNEL.registerMessage(packetId++, PlayAnimationPacket.class,
                PlayAnimationPacket::encode, PlayAnimationPacket::decode, PlayAnimationPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        CHANNEL.registerMessage(packetId++, SoundEventPacket.class,
                SoundEventPacket::encode, SoundEventPacket::decode, SoundEventPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        CHANNEL.registerMessage(packetId++, TentacleAnchorPacket.class,
                TentacleAnchorPacket::encode, TentacleAnchorPacket::decode, TentacleAnchorPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        CHANNEL.registerMessage(packetId++, ShotRayPacket.class,
                ShotRayPacket::encode, ShotRayPacket::decode, ShotRayPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        CHANNEL.registerMessage(packetId++, DisguisePacket.class,
                DisguisePacket::encode, DisguisePacket::decode, DisguisePacket::handle);

        CHANNEL.registerMessage(packetId++, com.fiskmods.heroes.common.suitdata.SuitDownloadPacket.class,
                com.fiskmods.heroes.common.suitdata.SuitDownloadPacket::encode,
                com.fiskmods.heroes.common.suitdata.SuitDownloadPacket::decode,
                com.fiskmods.heroes.common.suitdata.SuitDownloadPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        CHANNEL.registerMessage(packetId++, com.fiskmods.heroes.common.treadmill.TreadmillPacket.class,
                com.fiskmods.heroes.common.treadmill.TreadmillPacket::encode,
                com.fiskmods.heroes.common.treadmill.TreadmillPacket::decode,
                com.fiskmods.heroes.common.treadmill.TreadmillPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        BlocksItemsModule.registerPackets(CHANNEL, () -> packetId++);
    }

    public static void sendToPlayer(ServerPlayer player, Object packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void sendToTrackingAndSelf(Entity entity, Object packet) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), packet);
    }

    public static void send(PacketDistributor.PacketTarget target, Object packet) {
        CHANNEL.send(target, packet);
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }
}
