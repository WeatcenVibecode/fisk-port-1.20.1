package com.fiskmods.heroes.client.render;

import com.fiskmods.heroes.FiskHeroesMod;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RegisterShadersEvent;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Registers and holds 1.20.1 GLSL {@code #version 150} core {@link ShaderInstance}s
 * ported from FiskHeroes 1.7.10 ({@code force_field}, {@code vibration}).
 */
public final class FiskShaders {
    public static final ResourceLocation FORCE_FIELD_ID = new ResourceLocation(FiskHeroesMod.MOD_ID, "force_field");
    public static final ResourceLocation VIBRATION_ID = new ResourceLocation(FiskHeroesMod.MOD_ID, "vibration");

    @Nullable
    private static ShaderInstance forceFieldShader;
    @Nullable
    private static ShaderInstance vibrationShader;

    @Nullable
    private static ShaderInstance shieldShader;

    private FiskShaders() {}

    @Nullable
    public static ShaderInstance getShieldShader() {
        return shieldShader;
    }

    public static void onRegisterShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), FORCE_FIELD_ID, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL),
                    shader -> forceFieldShader = shader
            );
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), VIBRATION_ID, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL),
                    shader -> vibrationShader = shader
            );
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), new ResourceLocation(FiskHeroesMod.MOD_ID, "shield"),
                            DefaultVertexFormat.POSITION_COLOR_TEX),
                    shader -> shieldShader = shader
            );
            FiskHeroesMod.LOGGER.info("[FiskHeroes] Registered core shaders: force_field, vibration");
        } catch (Exception e) {
            FiskHeroesMod.LOGGER.error("[FiskHeroes] Failed registering 1.20.1 core shaders", e);
        }
    }

    @Nullable
    public static ShaderInstance getForceFieldShader() {
        return forceFieldShader;
    }

    @Nullable
    public static ShaderInstance getVibrationShader() {
        return vibrationShader;
    }

    /**
     * Validates that all 1.20.1 core shader JSON, {@code .vsh}, and {@code .fsh} assets exist on the classpath
     * and declare {@code #version 150} core profile syntax.
     */
    public static List<String> validateCoreShaderAssets() {
        List<String> errors = new ArrayList<>();
        for (String name : new String[]{"force_field", "vibration", "shield"}) {
            String base = "assets/fiskheroes/shaders/core/" + name;
            String json = readResource(base + ".json");
            String vsh = readResource(base + ".vsh");
            String fsh = readResource(base + ".fsh");

            if (json == null) {
                errors.add("Missing core shader JSON: " + base + ".json");
            } else {
                try {
                    JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
                    if (!obj.has("vertex") || !obj.has("fragment") || !obj.has("attributes")) {
                        errors.add("Incomplete core shader JSON keys in " + base + ".json");
                    }
                } catch (Exception e) {
                    errors.add("Invalid core shader JSON in " + base + ".json: " + e.getMessage());
                }
            }
            if (vsh == null || !vsh.contains("#version 150") || !vsh.contains("ModelViewMat") || !vsh.contains("ProjMat")) {
                errors.add("Invalid #version 150 vertex shader: " + base + ".vsh");
            }
            if (fsh == null || !fsh.contains("#version 150") || !fsh.contains("fragColor")) {
                errors.add("Invalid #version 150 fragment shader: " + base + ".fsh");
            }
        }
        return errors;
    }

    @Nullable
    private static String readResource(String path) {
        try (InputStream in = FiskShaders.class.getClassLoader().getResourceAsStream(path)) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }
}
