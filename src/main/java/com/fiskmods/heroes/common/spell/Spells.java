package com.fiskmods.heroes.common.spell;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** The server side of the original {@code Spell} classes. */
public final class Spells {
    public record Spell(SpellType type, JsonObject config) {
        public int cooldown() {
            return CombatHelper.getInt(config, "cooldown", type.cooldown);
        }

        public String sequence() {
            return CombatHelper.getString(config, "sequence", type.sequence);
        }
    }

    private Spells() {}

    /** The wearer's spellcasting modifier, or null without one. */
    @Nullable
    public static ModifierEntry entry(LivingEntity entity, IHeroData data) {
        Hero hero = HeroHelper.getHero(entity);
        if (hero == null) {
            return null;
        }
        HeroEntityProxy proxy = HeroHelper.createProxy(entity, data);
        for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
            if ("spellcasting".equals(entry.getBaseId().getPath())) {
                return entry;
            }
        }
        return null;
    }

    /** The spells a power lists, in its order; a bare modifier knows all of them (original {@code SpellSet.ALL}). */
    public static List<Spell> list(ModifierEntry entry) {
        List<Spell> spells = new ArrayList<>();
        JsonObject json = CombatHelper.getObject(entry.getConfig(), "spells");
        if (json != null) {
            for (String id : json.keySet()) {
                SpellType type = SpellType.byId(id);
                if (type != null && json.get(id).isJsonObject()) {
                    spells.add(new Spell(type, json.getAsJsonObject(id)));
                }
            }
        }
        if (spells.isEmpty()) {
            for (SpellType type : SpellType.values()) {
                spells.add(new Spell(type, new JsonObject()));
            }
        }
        return spells;
    }

    /**
     * A finished key sequence, or a fumbled one ({@code id} empty). The original plays the cast sound for any right
     * sequence; a targeted spell with nobody to take it then just does not go off and stays ready.
     */
    public static void cast(LivingEntity caster, IHeroData data, String id) {
        ModifierEntry entry = entry(caster, data);
        if (entry == null) {
            return;
        }
        Spell spell = list(entry).stream().filter(s -> s.type.id().equals(id)).findFirst().orElse(null);
        if (spell == null || data.getInt(spell.type.cooldownKey()) > 0) {
            CombatHelper.playConfiguredSound(caster, entry.getConfig(), "CAST_FAIL", 1.0f, 1.0f);
            return;
        }
        CombatHelper.playConfiguredSound(caster, entry.getConfig(), "CAST", 1.0f, 1.0f);
        List<LivingEntity> targets = targets(caster, spell);
        if (targets != null && targets.isEmpty()) {
            return;
        }
        List<SpellDuplicateEntity> duplicates = SpellDuplicateEntity.of(caster);
        trigger(caster, caster, spell, targets);
        if (spell.type.duplicatesUse) {
            for (SpellDuplicateEntity duplicate : duplicates) {
                List<LivingEntity> own = targets(duplicate, spell);
                if (own == null || !own.isEmpty()) {
                    trigger(duplicate, caster, spell, own);
                }
            }
        }
        data.set(spell.type.cooldownKey(), Math.max(1, spell.cooldown()), false);
    }

    /** Who a targeted spell would take, or null for a spell that needs nobody. */
    @Nullable
    private static List<LivingEntity> targets(LivingEntity caster, Spell spell) {
        JsonObject cfg = spell.config;
        switch (spell.type) {
            case BLINDNESS, DRONES, DUPLICATION -> {
                double range = spell.type == SpellType.DUPLICATION ? 32.0
                        : CombatHelper.getDouble(cfg, "range", spell.type == SpellType.DRONES ? 24.0 : 48.0);
                LivingEntity target = CombatHelper.raycast(caster, range, 0.3).entity();
                return target != null && !ownSide(caster, target) ? List.of(target) : List.of();
            }
            case EARTH_SWALLOWING -> {
                Vec3 start = caster.getEyePosition();
                Vec3 end = start.add(caster.getLookAngle().scale(CombatHelper.getDouble(cfg, "range", 48.0)));
                Vec3 hit;
                LivingEntity aimed = CombatHelper.raycast(caster, CombatHelper.getDouble(cfg, "range", 48.0), 0.3).entity();
                if (aimed != null) {
                    hit = aimed.position();
                } else {
                    HitResult block = caster.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE, caster));
                    if (block.getType() == HitResult.Type.MISS) {
                        return List.of();
                    }
                    hit = block.getLocation();
                }
                double radius = CombatHelper.getDouble(cfg, "radius", 6.0);
                return caster.level().getEntitiesOfClass(LivingEntity.class, new AABB(hit, hit).inflate(radius),
                        e -> e.isAlive() && !e.isSpectator() && !ownSide(caster, e) && !e.isAlliedTo(caster)
                                && !EarthCrackEntity.holds(e));
            }
            default -> {
                return null;
            }
        }
    }

    /** The caster itself and the caster's own doubles. */
    private static boolean ownSide(LivingEntity caster, LivingEntity target) {
        LivingEntity real = real(caster);
        return real(target) == real;
    }

    /**
     * Original {@code MAGIC}, {@code ELDRITCH_WHIP} and {@code EARTH_CRACK} sources: armour applies, fire immunity
     * does not, the caster gets the kill, and it is not a punch.
     */
    static DamageSource damage(LivingEntity caster) {
        return new DamageSource(caster.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation("fiskheroes", "spell"))),
                null, caster);
    }

    /** Original {@code SHHelper.filterDuplicate}. */
    public static LivingEntity real(LivingEntity entity) {
        if (entity instanceof SpellDuplicateEntity duplicate && duplicate.owner() != null) {
            return duplicate.owner();
        }
        return entity;
    }

    private static void trigger(LivingEntity caster, LivingEntity owner, Spell spell, @Nullable List<LivingEntity> targets) {
        Level level = caster.level();
        JsonObject cfg = spell.config;
        switch (spell.type) {
            case WHIP -> {
                level.getEntitiesOfClass(SpellWhipEntity.class, caster.getBoundingBox().inflate(48.0),
                        w -> w.caster() == caster).forEach(SpellWhipEntity::discard);
                level.addFreshEntity(SpellWhipEntity.create(caster, spell));
            }
            case ATMOSPHERIC -> {
                atmospheric(caster, owner, spell);
                level.addFreshEntity(SpellWaveEntity.create(caster));
            }
            case EARTH_SWALLOWING -> {
                DamageProfile profile = profile(spell, 14.0f);
                for (LivingEntity target : targets) {
                    EarthCrackEntity crack = EarthCrackEntity.create(owner, target, profile);
                    level.addFreshEntity(crack);
                }
            }
            case BLINDNESS -> {
                int duration = CombatHelper.getInt(cfg, "duration", 400);
                targets.forEach(t -> t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, duration, 0)));
            }
            case DRONES -> IllusionDroneEntity.uncloak(owner, targets.get(0),
                    CombatHelper.getInt(cfg, "quantity", 2) + 1, CombatHelper.getDouble(cfg, "centerDist", 5.0),
                    profile(spell, 1.5f));
            case DUPLICATION -> {
                int quantity = CombatHelper.getInt(cfg, "quantity", 5) + 1;
                SpellDuplicateEntity.of(owner).forEach(d -> d.setHealth(0.0f));
                for (int i = 1; i < quantity; i++) {
                    level.addFreshEntity(SpellDuplicateEntity.create((Player) owner, targets.get(0), 360.0f / quantity * i));
                }
            }
        }
    }

    @Nullable
    private static DamageProfile profile(Spell spell, float damage) {
        return CombatHelper.getDamageProfile(spell.config, spell.type.id());
    }

    /** Original {@code SpellAtmospheric}: a narrow cone of wind, weaker the farther the body. */
    private static void atmospheric(LivingEntity caster, LivingEntity owner, Spell spell) {
        Vec3 look = caster.getLookAngle().normalize();
        float push = CombatHelper.getFloat(spell.config, "pushPower", 1.0f);
        DamageProfile profile = profile(spell, 2.0f);
        AABB box = caster.getBoundingBox().expandTowards(look.scale(34.0)).inflate(1.0);
        for (net.minecraft.world.entity.Entity target : caster.level().getEntities(caster, box,
                net.minecraft.world.entity.Entity::isPickable)) {
            if (target instanceof SpellDuplicateEntity || target == owner && caster != owner) {
                continue;
            }
            Vec3 to = target.getEyePosition().subtract(caster.getEyePosition());
            double length = to.length();
            double d = Math.pow(target.distanceTo(caster), 0.25) / 2.0;
            if (length < 1.0e-4 || look.dot(to.normalize()) <= 1.0 - 0.9 / length
                    || !caster.hasLineOfSight(target) || d >= 1.2 * push) {
                continue;
            }
            if (target instanceof LivingEntity living) {
                living.invulnerableTime = 0;
                CombatHelper.applyDamageProfile(owner, living, profile, 2.0f, (float) (1.0 / d), look, 0.0f,
                        damage(owner));
            }
            target.setDeltaMovement(target.getDeltaMovement().add(look.scale(push / d)));
            target.hurtMarked = true;
        }
    }

    /** Original {@code ModifierSpellcasting.onUpdate}: cooldowns run down, the hand magic eases after the sequence. */
    public static void tick(LivingEntity entity, IHeroData data) {
        for (SpellType type : SpellType.values()) {
            int cd = data.getInt(type.cooldownKey());
            if (cd > 0) {
                data.set(type.cooldownKey(), cd - 1, false);
            }
        }
        float timer = data.getFloat("fiskheroes:spellcast_timer");
        float next = timer + (data.getFloat("fiskheroes:spell_fraction") - timer) / 4.0f;
        next = next < 0.001f ? 0.0f : Math.min(next, 1.0f);
        if (next != timer) {
            data.set("fiskheroes:spellcast_timer", next, false);
        }
    }
}
