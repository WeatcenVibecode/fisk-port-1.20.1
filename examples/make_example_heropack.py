#!/usr/bin/env python3
"""Builds a small HeroPack in the 1.7.10 layout: python3 examples/make_example_heropack.py <output.zip>

One suit (a recolour of Captain America) with a power of its own, names in .lang files and its own textures.
Put the zip into <game directory>/fiskheroes/.
"""
import io
import json
import sys
import zipfile
from pathlib import Path

from PIL import Image

TEXTURES = Path(__file__).resolve().parent.parent / "src/main/resources/assets/fiskheroes/textures/heroes"

HERO = """function init(hero) {
    hero.setName("hero.examplepack.red_captain.name");
    hero.setTier(6);

    hero.setHelmet("item.superhero_armor.piece.helmet");
    hero.setChestplate("item.superhero_armor.piece.chestpiece");
    hero.setLeggings("item.superhero_armor.piece.pants");
    hero.setBoots("item.superhero_armor.piece.boots");
    hero.addPrimaryEquipment("fiskheroes:captain_americas_shield", true);

    hero.addPowers("examplepack:red_serum", "fiskheroes:shield_throwing");
    hero.addAttribute("PUNCH_DAMAGE", 9.0, 0);
    hero.addAttribute("JUMP_HEIGHT", 3.0, 0);
    hero.addAttribute("FALL_RESISTANCE", 10.0, 0);

    hero.addKeyBind("SHIELD_THROW", "key.shieldThrow", 1);
    hero.setTickHandler(tick);
}

// Uses what packs commonly ask an entity, so that loading the example checks it
function tick(entity, manager) {
    if (entity.ticksExisted() % 40 == 0 && entity.isPlayer() && entity.posY() > -64) {
        var speed = entity.motion().length() + Math.abs(entity.motionY()) + entity.pos().distanceTo(entity.eyePos());
        var food = entity.asPlayer().getFoodLevel();
        var low = entity.getHealth() < entity.getMaxHealth() / 2 || entity.isBurning();
        var head = entity.getWornHelmet().suitType() + entity.getHeldItem().displayName() + entity.getEquipmentInSlot(4).isEmpty();
        var world = entity.world().isDaytime() + entity.world().getBlock(entity.pos()) + entity.world().getDimension();
    }
}
"""

RENDERER = """extend("fiskheroes:hero_basic");
loadTextures({
    "layer1": "examplepack:red_captain_layer1",
    "layer2": "examplepack:red_captain_layer2"
});
"""

POWER = {"name": "power.examplepack.red_serum.name", "modifiers": {"fiskheroes:healing_factor": {"delay": 60}}}

LANG = """hero.examplepack.red_captain.name=Red Captain
power.examplepack.red_serum.name=Red Serum
"""

LANG_RU = """hero.examplepack.red_captain.name=Красный Капитан
power.examplepack.red_serum.name=Красная сыворотка
"""


def recolour(name):
    image = Image.open(TEXTURES / name).convert("RGBA")
    r, g, b, a = image.split()
    out = io.BytesIO()
    Image.merge("RGBA", (b, g, r, a)).save(out, "PNG")
    return out.getvalue()


def main(target):
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as pack:
        pack.writestr("heropack.json", json.dumps(
            {"name": "Example HeroPack", "domain": "examplepack", "packFormat": 1}))
        root = "assets/examplepack/"
        pack.writestr(root + "data/heroes/red_captain.js", HERO)
        pack.writestr(root + "data/powers/red_serum.json", json.dumps(POWER))
        pack.writestr(root + "renderers/heroes/red_captain.js", RENDERER)
        pack.writestr(root + "lang/en_US.lang", LANG)
        pack.writestr(root + "lang/ru_RU.lang", LANG_RU)
        for layer in ("layer1", "layer2"):
            pack.writestr(root + "textures/heroes/red_captain_%s.png" % layer,
                          recolour("captain_america_%s.png" % layer))


if __name__ == "__main__":
    main(sys.argv[1])
