package com.tinkerscataclysm.logic;

import com.tinkerscataclysm.modifiers.UnburnedSoulModifier;
import com.tinkerscataclysm.config.TCConfig;
import L_Ender.cataclysm.entity.projectile.Ignis_Fireball_Entity;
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
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Charge scaling and the native combat effects used by 未焚之魂. */
public final class SoulFlameEffects {
    /** Native explosions affect entities out to twice the strength passed to {@code Level.explode}. */
    public static final float NATIVE_EXPLOSION_RADIUS_PER_POWER = 2.0f;
    private static final String DELAYED_SHOT_TAG = "tinkers_cataclysm:delayed_soul_shot";
    private static final Map<UUID, DelayedFireball> DELAYED_FIREBALLS = new HashMap<>();

    private SoulFlameEffects() {}

    // All balance numbers below are read from the Forge common config (TCConfig) on demand. Edit
    // config/tinkers_cataclysm-common.toml and restart the server to retune the Unburned Soul.
    public static int minChargeTicks() { return TCConfig.UNBURNED_SOUL_MIN_CHARGE_TICKS.get(); }
    public static int maxChargeTicks() { return Math.max(1, TCConfig.UNBURNED_SOUL_MAX_CHARGE_TICKS.get()); }
    public static float sigilMinRadius() { return TCConfig.UNBURNED_SOUL_SIGIL_MIN_RADIUS.get().floatValue(); }
    public static float sigilMaxRadius() { return TCConfig.UNBURNED_SOUL_SIGIL_MAX_RADIUS.get().floatValue(); }
    public static float explosionRadiusMultiplier() { return TCConfig.UNBURNED_SOUL_EXPLOSION_RADIUS_MULTIPLIER.get().floatValue(); }
    public static float fireballMinSpeed() { return TCConfig.UNBURNED_SOUL_FIREBALL_MIN_SPEED.get().floatValue(); }
    public static float fireballMaxSpeed() { return TCConfig.UNBURNED_SOUL_FIREBALL_MAX_SPEED.get().floatValue(); }
    public static float fireballAboveHead() { return TCConfig.UNBURNED_SOUL_FIREBALL_ABOVE_HEAD.get().floatValue(); }
    public static int fireballLaunchDelayTicks() { return Math.max(1, TCConfig.UNBURNED_SOUL_FIREBALL_LAUNCH_DELAY_TICKS.get()); }
    public static int fireballHoldRiseTicks() { return Math.max(0, fireballLaunchDelayTicks() - 1); }
    public static double fireballHoldRisePerTick() { return TCConfig.UNBURNED_SOUL_FIREBALL_HOLD_RISE_PER_TICK.get(); }
    public static int empowermentBaseTicks() { return TCConfig.UNBURNED_SOUL_EMPOWERMENT_BASE_TICKS.get(); }
    public static int empowermentTicksPerPower() { return TCConfig.UNBURNED_SOUL_EMPOWERMENT_TICKS_PER_POWER.get(); }
    /** The smallest possible charge ratio (min_charge_ticks / max_charge_ticks), clamped into [0, 1]. */
    public static float minPower() { return Mth.clamp(minChargeTicks() / (float)maxChargeTicks(), 0.0f, 1.0f); }

    private static final class DelayedFireball {
        final Ignis_Fireball_Entity fireball;
        final UUID targetId;
        final float speed;
        Vec3 fallbackAim;

        DelayedFireball(Ignis_Fireball_Entity fireball, UUID targetId, Vec3 fallbackAim, float speed) {
            this.fireball = fireball;
            this.targetId = targetId;
            this.fallbackAim = fallbackAim;
            this.speed = speed;
        }
    }

    /** Linear ramp from 0.15 at 1.5s to 1.0 at 10s, then clamped for unlimited overcharge. */
    public static float chargeRatio(int elapsedTicks) {
        return Mth.clamp(elapsedTicks / (float)maxChargeTicks(), minPower(), 1.0f);
    }

    /** Growing footprint of the real boss sigil while the weapon is charged. */
    public static float chargeSigilRadius(float ratio) {
        return Mth.lerp(Mth.clamp(ratio, 0.0f, 1.0f), sigilMinRadius(), sigilMaxRadius());
    }

    /** Effective entity reach of the native release explosion for a given visible sigil radius. */
    public static float explosionRadiusForSigil(float sigilRadius) {
        return sigilRadius * explosionRadiusMultiplier();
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
        float clamped = Mth.clamp(power, minPower(), 1.0f);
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
        int duration = Math.round(empowermentBaseTicks() + empowermentTicksPerPower() * clamped);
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
        spawnCriticalFireball(player, target, Mth.clamp(power, minPower(), 1.0f));
    }

    /**
     * Summons Cataclysm's blue soul Ignis fireball two blocks above the player's head. It stays unarmed and drifts up
     * for 0.5 seconds, then {@link #tickDelayedFireballs} aims the same projectile at the target's current position.
     */
    private static void spawnCriticalFireball(ServerPlayer player, Entity target, float power) {
        ServerLevel level = (ServerLevel)player.level;
        Vec3 origin = new Vec3(player.getX(), player.getY() + player.getBbHeight() + fireballAboveHead(), player.getZ());
        Ignis_Fireball_Entity fireball = new Ignis_Fireball_Entity(level, player);
        fireball.setPos(origin.x, origin.y, origin.z);
        fireball.setSoul(true);
        float speed = Mth.lerp(power, fireballMinSpeed(), fireballMaxSpeed());
        Vec3 initialAim = targetCenter(target);
        CompoundTag delayed = new CompoundTag();
        delayed.putString("Target", target.getStringUUID());
        delayed.putDouble("AimX", initialAim.x);
        delayed.putDouble("AimY", initialAim.y);
        delayed.putDouble("AimZ", initialAim.z);
        delayed.putFloat("Speed", speed);
        delayed.putInt("ElapsedTicks", 0);
        fireball.getPersistentData().put(DELAYED_SHOT_TAG, delayed);
        // Keep the native countdown from arming it before our scheduler launches it after exactly 10 entity ticks.
        fireball.setUp(fireballLaunchDelayTicks() + 1);
        fireball.setDeltaMovement(0.0, fireballHoldRisePerTick(), 0.0);
        if (level.addFreshEntity(fireball)) {
            DELAYED_FIREBALLS.put(fireball.getUUID(), new DelayedFireball(fireball, target.getUUID(), initialAim, speed));
        } else {
            fireball.discard();
        }
    }

    /**
     * Advances pending blue fireballs at the end of each server level tick. During the first nine hold ticks the same
     * fireball rises by 0.025 blocks per tick; tick ten arms and launches it. A missing or dead target never cancels the
     * shot: the launch falls back to its last known centre. Progress and the fallback are persisted on the entity.
     */
    public static void tickDelayedFireballs(ServerLevel level) {
        if (DELAYED_FIREBALLS.isEmpty()) return;
        Iterator<Map.Entry<UUID, DelayedFireball>> iterator = DELAYED_FIREBALLS.entrySet().iterator();
        while (iterator.hasNext()) {
            DelayedFireball pending = iterator.next().getValue();
            Ignis_Fireball_Entity fireball = pending.fireball;
            if (!fireball.isAlive()) {
                iterator.remove();
                continue;
            }
            if (fireball.level != level) continue;
            if (fireball.tickCount < fireballLaunchDelayTicks()) {
                Entity target = level.getEntity(pending.targetId);
                if (target != null && target.isAlive()) pending.fallbackAim = targetCenter(target);
                fireball.setDeltaMovement(0.0, fireball.tickCount < fireballHoldRiseTicks() ? fireballHoldRisePerTick() : 0.0, 0.0);
                saveDelayedState(fireball, pending);
                continue;
            }
            iterator.remove();
            fireball.getPersistentData().remove(DELAYED_SHOT_TAG);
            Entity target = level.getEntity(pending.targetId);
            Vec3 aim = target != null && target.isAlive() ? targetCenter(target) : pending.fallbackAim;
            Vec3 direction = aim.subtract(fireball.position());
            if (direction.lengthSqr() < 1.0E-8) {
                direction = new Vec3(0.0, -1.0, 0.0);
            } else {
                direction = direction.normalize();
            }
            fireball.shoot(direction.x, direction.y, direction.z, pending.speed, 0.0f);
            fireball.setUp(0);
            fireball.setFired(true);
        }
    }

    private static Vec3 targetCenter(Entity target) {
        return new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ());
    }

    private static void saveDelayedState(Ignis_Fireball_Entity fireball, DelayedFireball pending) {
        CompoundTag delayed = fireball.getPersistentData().getCompound(DELAYED_SHOT_TAG);
        if (delayed.isEmpty()) return;
        delayed.putDouble("AimX", pending.fallbackAim.x);
        delayed.putDouble("AimY", pending.fallbackAim.y);
        delayed.putDouble("AimZ", pending.fallbackAim.z);
        delayed.putInt("ElapsedTicks", fireball.tickCount);
        fireball.getPersistentData().put(DELAYED_SHOT_TAG, delayed);
    }

    /** Restores the in-memory scheduler when a waiting fireball joins a level after a chunk reload or server restart. */
    public static void restoreDelayedFireball(Entity entity) {
        if (!(entity instanceof Ignis_Fireball_Entity fireball)) return;
        CompoundTag delayed = fireball.getPersistentData().getCompound(DELAYED_SHOT_TAG);
        if (!delayed.contains("Target") || !delayed.contains("Speed")) return;
        UUID targetId;
        try {
            targetId = UUID.fromString(delayed.getString("Target"));
        } catch (IllegalArgumentException ignored) {
            return;
        }
        Vec3 fallback = new Vec3(delayed.getDouble("AimX"), delayed.getDouble("AimY"), delayed.getDouble("AimZ"));
        int elapsed = Math.max(0, Math.min(delayed.getInt("ElapsedTicks"), fireballLaunchDelayTicks()));
        if (elapsed > fireball.tickCount) fireball.tickCount = elapsed;
        if (elapsed < fireballLaunchDelayTicks()) {
            fireball.setDeltaMovement(0.0, elapsed < fireballHoldRiseTicks() ? fireballHoldRisePerTick() : 0.0, 0.0);
        }
        DELAYED_FIREBALLS.put(fireball.getUUID(), new DelayedFireball(fireball, targetId, fallback, delayed.getFloat("Speed")));
    }

    /** Drops only the in-memory bookkeeping on server stop; saved fireballs reload and resume their countdown. */
    public static void clearDelayedFireballTracking() {
        DELAYED_FIREBALLS.clear();
    }
}
