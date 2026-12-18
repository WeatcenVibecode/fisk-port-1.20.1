extend("fisktag:fisktag_base");
loadTextures({
    "base": "fisktag:assassin",
    "lights": "fisktag:assassin_lights",
    "lights_red": "fisktag:assassin_lights_red",
    "lights_blue": "fisktag:assassin_lights_blue",
    "blade": "fisktag:assassin_blade",
    "blade_red": "fisktag:assassin_blade_lights_red",
    "blade_blue": "fisktag:assassin_blade_lights_blue",
    "blade_neutral": "fisktag:assassin_blade_lights",
    "cape": "fisktag:assassin_cape"
});

var capes = implement("fiskheroes:external/capes");

var cape;
var blade;
var blade_model;

function initEffects(renderer) {
    parent.initEffects(renderer);
    
    var physics = renderer.createResource("CAPE_PHYSICS", null);
    physics.maxFlare = 0.6;
    physics.flareDegree = 1.5;
    physics.restFlare = 0.2;
    cape = capes.createDefault(renderer, 23, "fiskheroes:cape_default.mesh.json", physics);
    cape.effect.texture.set("cape");
    cape.effect.width = 16;

    blade_model = renderer.createResource("MODEL", "fisktag:assassin_blade");
    blade = renderer.createEffect("fiskheroes:model");
    blade.setOffset(1.0, 8.0, 0.0);
    blade.setModel(blade_model);
    blade.anchor.set("rightArm");
}

function initAnimations(renderer) {
    parent.initAnimations(renderer);
    addAnimation(renderer, "assassin.blade", "fisktag:blade_pose")
        .setData((entity, data) => {
            data.load(0, entity.getPunchTimerInterpolated());
            data.load(1, 1);
        })
        .setCondition(entity => entity.getData("fiskheroes:blade"))
        .priority = -10;
    renderer.reprioritizeDefaultAnimation("PUNCH", -9);
}

function render(entity, renderLayer, isFirstPersonArm) {
    switch (entity.team().name()) {
        case "fisktag_RED":
            blade_model.texture.set("blade", "blade_red");
            break;
        case "fisktag_BLUE":
            blade_model.texture.set("blade", "blade_blue");
            break;
        default:
            blade_model.texture.set("blade", "blade_neutral");
            break;
    }
    if (entity.getData("fiskheroes:blade")) {
        if (isFirstPersonArm) {
            blade.setRotation(0, 0, 0);
        }
        else {
            var f = Math.sin(Math.PI * entity.getPunchTimerInterpolated());
            blade.setRotation(-f * 20, 0, 0);
        }
        blade.render();
    }
    if (!isFirstPersonArm) {
        cape.render(entity);
    }
}
