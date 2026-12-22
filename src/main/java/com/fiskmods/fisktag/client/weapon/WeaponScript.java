package com.fiskmods.fisktag.client.weapon;

import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import org.mozilla.javascript.Scriptable;

import java.util.ArrayList;
import java.util.List;

/** The {@code renderer} object handed to a weapon script's {@code init} and {@code render} (original {@code JSWeaponRenderer}). */
public final class WeaponScript {
    public double opacity = 1.0;
    public final WeaponResources.Crosshair crosshair = new WeaponResources.Crosshair();

    final List<WeaponResources.BeamProperty> beams = new ArrayList<>();
    final List<WeaponResources.LineEffect> lines = new ArrayList<>();
    final List<WeaponResources.Overlay> overlays = new ArrayList<>();
    final List<RenderScriptObjects.JsAnimationResource> playerAnimations = new ArrayList<>();
    RenderScriptObjects.ModelResource model;

    private final Scriptable scope;

    WeaponScript(Scriptable scope) {
        this.scope = scope;
    }

    public Object createResource(String type, Object id) {
        String name = id instanceof String || id instanceof CharSequence ? id.toString() : null;
        return switch (type) {
            case "SHAPE" -> new WeaponResources.Shape();
            case "BEAM_CONSTELLATION" -> new WeaponResources.Constellation();
            default -> RenderScriptObjects.createResource(type, name, scope);
        };
    }

    public RenderScriptObjects.ModelResource model() {
        return model;
    }

    public java.util.List<WeaponResources.BeamProperty> beams() {
        return beams;
    }

    public java.util.List<WeaponResources.LineEffect> lines() {
        return lines;
    }

    public void setModel(RenderScriptObjects.ModelResource value) {
        model = value;
    }

    public WeaponResources.BeamProperty bindBeamProperty() {
        WeaponResources.BeamProperty property = new WeaponResources.BeamProperty(scope);
        beams.add(property);
        return property;
    }

    public WeaponResources.Overlay bindOverlay() {
        WeaponResources.Overlay overlay = new WeaponResources.Overlay();
        overlays.add(overlay);
        return overlay;
    }

    public WeaponResources.LineEffect createLineEffect() {
        WeaponResources.LineEffect effect = new WeaponResources.LineEffect();
        lines.add(effect);
        return effect;
    }

    public void addPlayerAnimation(RenderScriptObjects.JsAnimationResource animation) {
        playerAnimations.add(animation);
    }
}
