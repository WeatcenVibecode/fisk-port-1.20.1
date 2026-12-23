package com.fiskmods.fisktag.client.weapon;

import com.fiskmods.fisktag.FiskTagWeaponItem;
import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.pack.RenderScriptEngine;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.ScriptableObject;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Compiles {@code assets/fisktag/renderers/fisktag/weapons/<weapon>.js} on first use. */
public final class WeaponRenderers {
    private static final Map<String, Optional<WeaponRenderer>> CACHE = new HashMap<>();

    private WeaponRenderers() {}

    @Nullable
    public static WeaponRenderer of(ItemStack stack) {
        return stack.getItem() instanceof FiskTagWeaponItem weapon ? get(weapon.getWeaponId(stack)) : null;
    }

    @Nullable
    public static WeaponRenderer get(String weaponId) {
        return CACHE.computeIfAbsent(weaponId, id -> {
            try {
                return Optional.of(load(id));
            } catch (Exception e) {
                FiskHeroesMod.LOGGER.error("[FiskTag] Could not load the renderer of weapon {}", id, e);
                return Optional.empty();
            }
        }).orElse(null);
    }

    /** Compiles a renderer; tests call this to check every script. */
    public static WeaponRenderer load(String weaponId) throws IOException {
        ResourceLocation id = weaponId.indexOf(':') < 0 ? new ResourceLocation("fisktag", weaponId)
                : new ResourceLocation(weaponId);
        String path = "assets/" + id.getNamespace() + "/renderers/fisktag/weapons/" + id.getPath() + ".js";
        String source = read(path);
        if (source == null) {
            throw new IOException("Missing weapon renderer " + path);
        }
        RenderScriptEngine engine = new RenderScriptEngine(WeaponRenderers::read, "renderers/fisktag/weapons/");
        Context cx = RenderScriptEngine.enterContext();
        try {
            RenderScriptEngine.LoadedScript loaded = engine.evaluateScript(cx, id, source);
            ScriptableObject scope = loaded.scope();
            WeaponScript script = new WeaponScript(scope);
            if (ScriptableObject.getProperty(scope, "init") instanceof Function init) {
                init.call(cx, scope, scope, new Object[]{Context.javaToJS(script, scope)});
            }
            Function render = ScriptableObject.getProperty(scope, "render") instanceof Function f ? f : null;
            return new WeaponRenderer(id, script, scope, render, loaded.textures());
        } finally {
            Context.exit();
        }
    }

    @Nullable
    private static String read(String path) throws IOException {
        try (InputStream in = com.fiskmods.heroes.pack.ExternalPacks.open(path)) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
