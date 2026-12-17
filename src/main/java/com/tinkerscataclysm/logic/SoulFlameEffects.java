package com.tinkerscataclysm.logic;

import com.tinkerscataclysm.modifiers.UnburnedSoulModifier;
import L_Ender.cataclysm.entity.projectile.Ignis_Abyss_Fireball_Entity;
import L_Ender.cataclysm.init.ModParticle;
import net.minecraft.core.particles.ParticleTypes;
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
    public static final float FIREBALL_ABOVE_HEAD = 2.0f;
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
    public static void updateChargeSigil(ServerPlayer player, float ratio, int elapsedTicks) {
        SoulSigilManager.updateCharge(player, chargeSigilRadius(ratio), elapsedTicks);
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
        soulExplosionBurst(level, player.getX(), player.getY() + 0.35, player.getZ(), explosionPower);

        CompoundTag data = player.getPersistentData();
        int duration = Math.round(40.0f + 160.0f * clamped);
        data.putLong(UnburnedSoulModifier.EMPOWERED_UNTIL, level.getGameTime() + duration);
        data.putFloat(UnburnedSoulModifier.EMPOWERED_POWER, clamped);
    }

    /** Adds a layered soul-flame burst around the native explosion; Cataclysm 0.51 has no dedicated explosion particle. */
    private static void soulExplosionBurst(ServerLevel level, double x, double y, double z, float power) {
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, y + 0.35, z, 1, 0.0, 0.0, 0.0, 0.0);
        int ringPoints = Math.max(32, Math.round(power * 40.0f));
        double ringRadius = 0.9 + power * 0.65;
        for (int i = 0; i < ringPoints; i++) {
            double angle = i * (Math.PI * 2.0 / ringPoints);
            double px = x + Math.cos(angle) * ringRadius;
            double pz = z + Math.sin(angle) * ringRadius;
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, px, y + 0.1, pz, 1, 0.0, 0.04, 0.0, 0.0);
            if ((i & 1) == 0) {
                level.sendParticles(ModParticle.SOUL_LAVA.get(), px, y + 0.12, pz, 1, 0.04, 0.08, 0.04, 0.05);
            }
        }
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y + 0.3, z, Math.round(36.0f * power), power * 0.55, 0.4, power * 0.55, 0.12);
        level.sendParticles(ParticleTypes.SOUL, x, y + 0.3, z, Math.round(24.0f * power), power * 0.55, 0.4, power * 0.55, 0.08);
        level.sendParticles(ModParticle.SOUL_LAVA.get(), x, y + 0.25, z, Math.round(28.0f * power), power * 0.5, 0.35, power * 0.5, 0.18);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.55, z, Math.round(8.0f * power), power * 0.35, 0.3, power * 0.35, 0.02);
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

    /** Drops Cataclysm's purple abyss fireball from two blocks above the player's head onto the critical target. */
    private static void spawnCriticalFireball(ServerPlayer player, Entity target, float power) {
        ServerLevel level = (ServerLevel)player.level;
        Vec3 origin = new Vec3(player.getX(), player.getY() + player.getBbHeight() + FIREBALL_ABOVE_HEAD, player.getZ());
        Vec3 aim = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ());
        Vec3 direction = aim.subtract(origin);
        double distance = direction.length();
        if (distance < 1.0E-4) {
            direction = player.getLookAngle();
        } else {
            direction = direction.scale(1.0 / distance);
        }
        Ignis_Abyss_Fireball_Entity fireball = new Ignis_Abyss_Fireball_Entity(level, player);
        fireball.setPos(origin.x, origin.y, origin.z);
        float speed = Mth.lerp(power, FIREBALL_MIN_SPEED, FIREBALL_MAX_SPEED);
        fireball.shoot(direction.x, direction.y, direction.z, speed, 0.0f);
        // Arm immediately so the descent can damage on its first possible collision instead of passing through unarmed.
        fireball.setUp(0);
        fireball.setFired(true);
        if (!level.addFreshEntity(fireball)) fireball.discard();
    }
}
