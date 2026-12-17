package com.tinkerscataclysm.logic;

import com.tinkerscataclysm.modifiers.UnburnedSoulModifier;
import L_Ender.cataclysm.entity.projectile.Ignis_Fireball_Entity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;

/** Charge scaling and the native combat effects used by 未焚之魂. */
public final class SoulFlameEffects {
    public static final int MIN_CHARGE_TICKS = 10;
    public static final int MAX_CHARGE_TICKS = 200;
    public static final float CHARGE_SIGIL_MIN_RADIUS = 1.2f;
    public static final float CHARGE_SIGIL_MAX_RADIUS = 3.5f;
    /** Stage-one values: a native explosion is twice as wide as its strength at full charge. */
    public static final float EXPLOSION_MIN_POWER = 0.75f;
    public static final float EXPLOSION_MAX_POWER = 2.0f;
    public static final float FIREBALL_MIN_SPEED = 0.9f;
    public static final float FIREBALL_MAX_SPEED = 1.5f;
    private static final float MIN_POWER = 0.05f;

    private SoulFlameEffects() {}

    /** Linear ramp from 0.05 at 0.5s to 1.0 at 10s, then clamped for unlimited overcharge. */
    public static float chargeRatio(int elapsedTicks) {
        return Mth.clamp(elapsedTicks / (float)MAX_CHARGE_TICKS, MIN_POWER, 1.0f);
    }

    /** Growing footprint of the real boss sigil while the weapon is charged. */
    public static float chargeSigilRadius(float ratio) {
        return Mth.lerp(Mth.clamp(ratio, 0.0f, 1.0f), CHARGE_SIGIL_MIN_RADIUS, CHARGE_SIGIL_MAX_RADIUS);
    }

    /** Keeps the active Cataclysm Flame Strike sigil under the player while charging. */
    public static void updateChargeSigil(ServerPlayer player, float ratio) {
        SoulSigilManager.updateCharge(player, chargeSigilRadius(ratio));
    }

    /**
     * Ends a charge of at least 0.5s. The active sigil is removed and a native explosion (no block damage) resolves the
     * release; damage, knockback, particles and sound are all produced by vanilla's explosion path. The charged
     * window for critical-hit fireballs starts at the same time.
     */
    public static void releaseSoulFlame(ServerPlayer player, float power) {
        float clamped = Mth.clamp(power, MIN_POWER, 1.0f);
        ServerLevel level = (ServerLevel)player.level;
        SoulSigilManager.clearCharge(player.getUUID());
        float explosionPower = Mth.lerp(clamped, EXPLOSION_MIN_POWER, EXPLOSION_MAX_POWER);
        level.explode(player, player.getX(), player.getY() + 0.1, player.getZ(), explosionPower, Explosion.BlockInteraction.NONE);

        CompoundTag data = player.getPersistentData();
        int duration = Math.round(40.0f + 160.0f * clamped);
        data.putLong(UnburnedSoulModifier.EMPOWERED_UNTIL, level.getGameTime() + duration);
        data.putFloat(UnburnedSoulModifier.EMPOWERED_POWER, clamped);
    }

    /** Called after a successful critical melee hit while the empowerment window is active. */
    public static void enhancedCritical(ServerPlayer player, Entity target, float power) {
        long now = player.level.getGameTime();
        CompoundTag data = player.getPersistentData();
        long until = data.getLong(UnburnedSoulModifier.EMPOWERED_UNTIL);
        if (until <= now) {
            data.remove(UnburnedSoulModifier.EMPOWERED_UNTIL);
            data.remove(UnburnedSoulModifier.EMPOWERED_POWER);
            return;
        }
        spawnCriticalFireball(player, target, Mth.clamp(power, MIN_POWER, 1.0f));
    }

    /** Summons Cataclysm's own blue Ignis fireball from the attacker toward the critically hit target. */
    private static void spawnCriticalFireball(ServerPlayer player, Entity target, float power) {
        ServerLevel level = (ServerLevel)player.level;
        Vec3 origin = player.getEyePosition();
        Vec3 aim = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ());
        Vec3 direction = aim.subtract(origin);
        double distance = direction.length();
        if (distance < 1.0E-4) {
            direction = player.getLookAngle();
        } else {
            direction = direction.scale(1.0 / distance);
        }
        double spawnDistance = Math.min(0.9, Math.max(0.25, distance * 0.25));
        Vec3 spawn = origin.add(direction.scale(spawnDistance));

        Ignis_Fireball_Entity fireball = new Ignis_Fireball_Entity(level, player);
        fireball.setPos(spawn.x, spawn.y, spawn.z);
        fireball.setSoul(true);
        float speed = Mth.lerp(power, FIREBALL_MIN_SPEED, FIREBALL_MAX_SPEED);
        fireball.shoot(direction.x, direction.y, direction.z, speed, 0.0f);
        // Start already armed so an adjacent target cannot be passed through on the first tick before timer-- fires it.
        fireball.setUp(0);
        fireball.setFired(true);
        if (!level.addFreshEntity(fireball)) fireball.discard();
    }
}
