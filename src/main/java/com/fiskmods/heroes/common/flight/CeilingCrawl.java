package com.fiskmods.heroes.common.flight;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hook.MixinHooks;
import com.fiskmods.heroes.common.web.WebSwing;
import com.fiskmods.heroes.mixin.ServerGamePacketListenerAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Hanging from a ceiling, 1.7.10's {@code ModifierWallCrawling} (the original only ever attaches to the underside of
 * a block). The local client moves the player, attaches and lets go; the server only remembers the state.
 */
public final class CeilingCrawl {
    public static final String DATA_CEILING = "fiskheroes:ceiling_crawl";
    private CeilingCrawl() {}

    public static boolean isCrawling(IHeroData data) {
        return data != null && data.getBoolean(DATA_CEILING);
    }

    public static void set(IHeroData data, boolean crawling) {
        if (data.getBoolean(DATA_CEILING) != crawling) {
            data.set(DATA_CEILING, crawling, true);
        }
    }

    public static void serverTick(LivingEntity entity, IHeroData data) {
        if (isCrawling(data)) {
            if (WebSwing.findModifier(entity, "wall_crawling") == null) {
                set(data, false);
                return;
            }
            entity.fallDistance = 0.0f;
            keepFromKick(entity);
        }
    }

    /**
     * Whether there is still a block above the head. The original server asks {@code onGround} here, but a 1.20.1 server
     * runs its own gravity over players between their movement packets, so the client, which moves the player, decides.
     */
    public static boolean underCeiling(LivingEntity entity) {
        AABB box = entity.getBoundingBox();
        return !entity.level().noCollision(entity, new AABB(box.minX, box.maxY, box.minZ, box.maxX, box.maxY + 0.25, box.maxZ));
    }

    /** The client moves itself; keep the vanilla floating check from kicking a wearer that hangs still. */
    public static void keepFromKick(Entity entity) {
        if (entity instanceof ServerPlayer player && player.connection != null) {
            ((ServerGamePacketListenerAccess) player.connection).fiskheroes$setAboveGroundTickCount(0);
        }
    }

    /** Mixin hook for {@code LivingEntity.travel}; {@code true} when crawling replaced the vanilla movement. */
    public static boolean travel(LivingEntity self) {
        if (!(self instanceof Player player) || !player.isLocalPlayer() || player.getAbilities().flying || player.isPassenger()) {
            return false;
        }
        IHeroData data = MixinHooks.getHeroData(self);
        if (!isCrawling(data)) {
            return false;
        }
        float friction = friction(self);
        float speed = self.onGround()
                ? self.getSpeed() * 0.16277136f / (friction * friction * friction)
                : self.isSprinting() ? 0.026f : 0.02f;
        // The wearer is upside down, so left and right swap
        self.moveRelative(speed / 1.5f, new Vec3(-self.xxa, 0.0, self.zza));
        friction = friction(self);

        Vec3 motion = self.getDeltaMovement();
        double up = Math.max(0.0, motion.y);
        // Not MoverType.SELF: that one stops a sneaking player at "ledges", and there is no floor up here
        self.move(MoverType.SHULKER, new Vec3(motion.x, up, motion.z));
        self.setOnGround(self.verticalCollision && up > 0.0);
        Vec3 after = self.getDeltaMovement();
        self.setDeltaMovement(after.x * friction, (after.y + 0.08) * 0.98, after.z * friction);
        self.fallDistance = 0.0f;
        self.calculateEntityAnimation(false);
        return true;
    }

    private static float friction(LivingEntity self) {
        if (!self.onGround()) {
            return 0.91f;
        }
        BlockPos above = BlockPos.containing(self.getX(), Mth.floor(self.getBoundingBox().maxY) + 1, self.getZ());
        return 0.91f * self.level().getBlockState(above).getFriction(self.level(), above, self);
    }
}
