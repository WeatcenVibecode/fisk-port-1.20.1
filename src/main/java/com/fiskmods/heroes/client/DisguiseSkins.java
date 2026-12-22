package com.fiskmods.heroes.client;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.SkullBlockEntity;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/** Skins of the players a shape shifter looks like, found by name. */
public final class DisguiseSkins {
    private static final Map<String, GameProfile> PROFILES = new HashMap<>();

    private DisguiseSkins() {}

    public static ResourceLocation skin(String name) {
        PlayerInfo online = online(name);
        return online != null ? online.getSkinLocation()
                : Minecraft.getInstance().getSkinManager().getInsecureSkinLocation(profile(name));
    }

    @Nullable
    public static ResourceLocation cape(String name) {
        PlayerInfo online = online(name);
        return online != null ? online.getCapeLocation() : null;
    }

    @Nullable
    private static PlayerInfo online(String name) {
        var connection = Minecraft.getInstance().getConnection();
        return connection != null ? connection.getPlayerInfo(name) : null;
    }

    private static GameProfile profile(String name) {
        GameProfile known = PROFILES.get(name);
        if (known != null) {
            return known;
        }
        GameProfile plain = new GameProfile(null, name);
        PROFILES.put(name, plain);
        SkullBlockEntity.updateGameprofile(plain,
                full -> Minecraft.getInstance().execute(() -> PROFILES.put(name, full)));
        return plain;
    }
}
