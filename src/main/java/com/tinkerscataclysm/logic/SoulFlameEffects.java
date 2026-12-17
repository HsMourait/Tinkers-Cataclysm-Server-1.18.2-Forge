package com.tinkerscataclysm.logic;

import com.tinkerscataclysm.modifiers.UnburnedSoulModifier;
import net.minecraft.core.particles.ParticleOptions;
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

/** Server-side soul-flame circle particles, AoE damage, and charge scaling for 未焚之魂. */
public final class SoulFlameEffects {
    public static final int MIN_CHARGE_TICKS = 10;
    public static final int MAX_CHARGE_TICKS = 200;
    private static final float MIN_POWER = 0.05f;

    private SoulFlameEffects() {}

    /** Linear ramp from 0.05 at 0.5s to 1.0 at 10s, then clamped for unlimited overcharge. */
    public static float chargeRatio(int elapsedTicks) {
        return Mth.clamp(elapsedTicks / (float)MAX_CHARGE_TICKS, MIN_POWER, 1.0f);
    }

    /** Three concentric particle rings (blue soul flame, soul sparks, inner glyph) match the colour of Ignis' soul slash. */
    public static void renderChargeCircle(ServerLevel level, LivingEntity entity, float ratio) {
        double x = entity.getX();
        double y = entity.getY() + 0.08;
        double z = entity.getZ();
        float rotation = entity.tickCount * 0.07f;
        float radius = 1.15f + 1.0f * ratio;
        ring(level, x, y, z, radius, 18, rotation, ParticleTypes.SOUL_FIRE_FLAME);
        ring(level, x, y + 0.01, z, radius * 0.64f, 12, -rotation * 1.35f, ParticleTypes.SOUL);
        for (int i = 0; i < 4; i++) {
            double angle = rotation * 0.8 + i * (Math.PI / 2.0);
            for (int j = 1; j <= 2; j++) {
                double r = radius * (0.16 + 0.14 * j);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x + Math.cos(angle) * r, y + 0.01, z + Math.sin(angle) * r, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    private static void ring(ServerLevel level, double x, double y, double z, float radius, int points, float rotation, ParticleOptions particle) {
        for (int i = 0; i < points; i++) {
            double angle = rotation + i * (Math.PI * 2.0 / points);
            level.sendParticles(particle, x + Math.cos(angle) * radius, y, z + Math.sin(angle) * radius, 1, 0.0, 0.0, 0.0, 0.0);
        }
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
        explodeArea(player, level, x, y, z, radius, damage);
        explosionBurst(level, x, y, z, radius);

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
        explosionBurst(level, x, y, z, radius);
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

    private static void explosionBurst(ServerLevel level, double x, double y, double z, float radius) {
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, y + 0.4, z, 1, 0.0, 0.0, 0.0, 0.0);
        ring(level, x, y, z, radius, 22, 0.0f, ParticleTypes.SOUL_FIRE_FLAME);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y + 0.35, z, Math.round(20 * radius), radius * 0.45, 0.3, radius * 0.45, 0.06);
        level.sendParticles(ParticleTypes.SOUL, x, y + 0.35, z, Math.round(14 * radius), radius * 0.45, 0.3, radius * 0.45, 0.04);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.45, z, 6, radius * 0.2, 0.2, radius * 0.2, 0.01);
        level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.6f, 0.9f);
        level.playSound(null, x, y, z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0f, 0.6f + 0.5f * Math.min(1.0f, radius / 5.0f));
    }
}
