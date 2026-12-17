package com.tinkerscataclysm.logic;

import com.tinkerscataclysm.modifiers.UnburnedSoulModifier;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.EntityDamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Server-side charge scaling, area damage, and visual pulse timing for 未焚之魂. */
public final class SoulFlameEffects {
    public static final int MIN_CHARGE_TICKS = 10;
    public static final int MAX_CHARGE_TICKS = 200;
    public static final int RELEASE_SIGIL_TICKS = 24;
    public static final int CRIT_SIGIL_TICKS = 14;
    public static final float CHARGE_SIGIL_MIN_RADIUS = 1.2f;
    public static final float CHARGE_SIGIL_MAX_RADIUS = 3.5f;
    private static final float MIN_POWER = 0.05f;

    private SoulFlameEffects() {}

    /** Linear ramp from 0.05 at 0.5s to 1.0 at 10s, then clamped for unlimited overcharge. */
    public static float chargeRatio(int elapsedTicks) {
        return Mth.clamp(elapsedTicks / (float)MAX_CHARGE_TICKS, MIN_POWER, 1.0f);
    }

    /** Warmup radius shown by the boss's blue soul sigil while the weapon is being charged. */
    public static float chargeSigilRadius(float ratio) {
        return Mth.lerp(Mth.clamp(ratio, 0.0f, 1.0f), CHARGE_SIGIL_MIN_RADIUS, CHARGE_SIGIL_MAX_RADIUS);
    }

    /** Keeps the genuine Cataclysm Flame Strike sigil under the player while charging. */
    public static void updateChargeSigil(ServerPlayer player, float ratio) {
        SoulSigilManager.updateCharge(player, chargeSigilRadius(ratio));
    }

    /** Called when a charge of at least 0.5s is released. */
    public static void releaseSoulFlame(ServerPlayer player, float power) {
        float clamped = Mth.clamp(power, MIN_POWER, 1.0f);
        ServerLevel level = (ServerLevel)player.level;
        double x = player.getX();
        double y = player.getY() + 0.1;
        double z = player.getZ();
        float radius = 1.5f + 3.5f * clamped;
        float damage = 6.0f + 20.0f * clamped;
        SoulSigilManager.clearCharge(player.getUUID());
        explodeArea(player, level, x, y, z, radius, damage);
        SoulSigilManager.spawnTransient(level, player, x, y, z, player.getYRot(), radius, RELEASE_SIGIL_TICKS);
        sigilPulse(level, x, y, z, radius);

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
        float clamped = Mth.clamp(power, MIN_POWER, 1.0f);
        ServerLevel level = (ServerLevel)player.level;
        double x = target.getX();
        double y = target.getY() + 0.08;
        double z = target.getZ();
        float radius = 1.2f + 1.3f * clamped;
        float damage = 4.0f + 12.0f * clamped;
        explodeArea(player, level, x, y, z, radius, damage);
        SoulSigilManager.spawnTransient(level, player, x, y, z, target.getYRot(), radius, CRIT_SIGIL_TICKS);
        sigilPulse(level, x, y, z, radius);
    }

    private static void explodeArea(ServerPlayer player, ServerLevel level, double x, double y, double z, float radius, float damage) {
        AABB area = new AABB(x - radius, y - radius, z - radius, x + radius, y + radius, z + radius);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, area,
                entity -> entity.isAlive() && entity != player && !entity.isSpectator() && !player.isAlliedTo(entity));
        DamageSource source = new EntityDamageSource("tinkers_cataclysm.soul_flame", player);
        for (LivingEntity target : targets) {
            if (target.hurt(source, damage)) {
                target.knockback(0.35, x - target.getX(), z - target.getZ());
            }
        }
    }

    /** Sound and loose soul sparks complement the real sigil; no synthetic ring of particles remains. */
    private static void sigilPulse(ServerLevel level, double x, double y, double z, float radius) {
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y + 0.35, z, Math.round(10 * radius), radius * 0.35, 0.3, radius * 0.35, 0.06);
        level.sendParticles(ParticleTypes.SOUL, x, y + 0.35, z, Math.round(7 * radius), radius * 0.35, 0.3, radius * 0.35, 0.04);
        level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.6f, 0.9f);
        level.playSound(null, x, y, z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0f, 0.6f + 0.5f * Math.min(1.0f, radius / 5.0f));
    }
}
