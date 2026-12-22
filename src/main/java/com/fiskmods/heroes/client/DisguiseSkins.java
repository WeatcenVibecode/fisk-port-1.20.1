package com.fiskmods.heroes.client;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.Agent;
import com.mojang.authlib.ProfileLookupCallback;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.ResourceLocation;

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
        // Whatever the case it was typed in
        return connection == null ? null : connection.getOnlinePlayers().stream()
                .filter(player -> player.getProfile().getName().equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    private static GameProfile profile(String name) {
        GameProfile known = PROFILES.get(name);
        if (known != null) {
            return known;
        }
        GameProfile plain = new GameProfile(null, name);
        PROFILES.put(name, plain);
        // Looked up here: vanilla's skull lookup works only in a world this client hosts
        var proxy = Minecraft.getInstance().getProxy();
        var sessions = Minecraft.getInstance().getMinecraftSessionService();
        Util.backgroundExecutor().execute(() -> new YggdrasilAuthenticationService(proxy).createProfileRepository()
                .findProfilesByNames(new String[]{name}, Agent.MINECRAFT, new ProfileLookupCallback() {
                    @Override
                    public void onProfileLookupSucceeded(GameProfile found) {
                        GameProfile full = sessions.fillProfileProperties(found, true);
                        Minecraft.getInstance().execute(() -> PROFILES.put(name, full));
                    }

                    @Override
                    public void onProfileLookupFailed(GameProfile missing, Exception error) {
                        // No such account, or no way to ask: the default skin stays, and the player is told why
                        Minecraft.getInstance().execute(() -> {
                            var player = Minecraft.getInstance().player;
                            if (player != null) {
                                player.displayClientMessage(Component.translatable("gui.fiskheroes.disguise.noSkin", name), false);
                            }
                        });
                    }
                }));
        return plain;
    }
}
