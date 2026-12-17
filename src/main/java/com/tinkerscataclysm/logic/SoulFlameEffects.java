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

import javax.annotation.Nullable;

/** Charge scaling and the native combat effects used by 未焚之魂. */
public final class SoulFlameEffects {
    /** No sigil or release effect before 1.5 seconds; the root and damage reduction still begin on use. */
    public static final int MIN_CHARGE_TICKS = 30;
    public static final int MAX_CHARGE_TICKS = 200;
    public static final float CHARGE_SIGIL_MIN_RADIUS = 1.2f;
    public static final float CHARGE_SIGIL_MAX_RADIUS = 3.5f;
    /** Native explosions affect entities out to twice the strength passed to {@code Level.explode}. */
    public static final float NATIVE_EXPLOSION_RADIUS_PER_POWER = 2.0f;
    public static final float EXPLOSION_RADIUS_MULTIPLIER = 1.5f;
    public static final float FIREBALL_MIN_SPEED = 0.9f;
    public static final float FIREBALL_MAX_SPEED = 1.5f;
    public static final float FIREBALL_ABOVE_HEAD = 2.0f;
    private static final float MIN_POWER = MIN_CHARGE_TICKS / (float)MAX_CHARGE_TICKS;

    private SoulFlameEffects() {}

    /** Linear ramp from 0.15 at 1.5s to 1.0 at 10s, then clamped for unlimited overcharge. */
    public static float chargeRatio(int elapsedTicks) {
        return Mth.clamp(elapsedTicks / (float)MAX_CHARGE_TICKS, MIN_POWER, 1.0f);
    }

    /** Growing footprint of the real boss sigil while the weapon is charged. */
    public static float chargeSigilRadius(float ratio) {
        return Mth.lerp(Mth.clamp(ratio, 0.0f, 1.0f), CHARGE_SIGIL_MIN_RADIUS, CHARGE_SIGIL_MAX_RADIUS);
    }

    /** Effective entity reach of the native release explosion for a given visible sigil radius. */
    public static float explosionRadiusForSigil(float sigilRadius) {
        return sigilRadius * EXPLOSION_RADIUS_MULTIPLIER;
    }

    /** Converts the requested blast radius into the strength argument consumed by vanilla's explosion formula. */
    public static float explosionPowerForSigil(float sigilRadius) {
        return explosionRadiusForSigil(sigilRadius) / NATIVE_EXPLOSION_RADIUS_PER_POWER;
    }

    /** Grows the active Cataclysm Flame Strike sigil's radius; its spawn position stays fixed. */
    public static void updateChargeSigil(ServerPlayer player, float ratio, int elapsedTicks) {
        SoulSigilManager.updateCharge(player, chargeSigilRadius(ratio), elapsedTicks);
    }

    /**
     * Ends a charge of at least 1.5s. A native explosion (no block damage) originates at the fixed sigil's position and
     * its effective entity reach is 1.5 times that sigil's radius. Damage, knockback, particles and sound use vanilla's
     * explosion path; the empowered critical-hit window starts at the same time.
     */
    public static void releaseSoulFlame(ServerPlayer player, float power, @Nullable SoulSigilManager.SigilAnchor anchor) {
        float clamped = Mth.clamp(power, MIN_POWER, 1.0f);
        ServerLevel level = (ServerLevel)player.level;
        float sigilRadius = anchor != null ? anchor.radius() : chargeSigilRadius(clamped);
        double blastX = anchor != null ? anchor.x() : player.getX();
        double blastY = anchor != null ? anchor.y() : player.getY() + 0.1;
        double blastZ = anchor != null ? anchor.z() : player.getZ();
        double burstY = anchor != null ? anchor.y() + 0.17 : player.getY() + 0.35;
        float explosionPower = explosionPowerForSigil(sigilRadius);
        level.explode(player, blastX, blastY, blastZ, explosionPower, Explosion.BlockInteraction.NONE);
        soulExplosionBurst(level, blastX, burstY, blastZ, explosionPower);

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
