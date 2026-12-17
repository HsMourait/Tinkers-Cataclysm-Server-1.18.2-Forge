package com.tinkerscataclysm.logic;

import com.tinkerscataclysm.config.TCConfig;
import com.tinkerscataclysm.registry.Modifiers;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 狂躁 Strength handling. The player's natural Strength instance is snapshotted when the bonus starts, its amplifier
 * is raised on a short refreshed instance, and the natural instance is restored when the trait stops applying.
 */
public final class ManiaManager {
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final int REFRESH_DURATION = 20;

    private ManiaManager() {}

    private static final class State {
        final MobEffectInstance base;
        final long startTick;
        int lastAppliedAmp = -1;
        int desiredAmp = -1;

        State(MobEffectInstance base, long startTick) {
            this.base = base;
            this.startTick = startTick;
        }
    }

    public static int getStrengthBonus(Player player) {
        if (ModifierUtil.getModifierLevel(player.getMainHandItem(), Modifiers.MANIA_ID) <= 0) return 0;
        double max = player.getMaxHealth();
        if (max <= 0.0) return 0;
        double ratio = player.getHealth() / max;
        if (ratio < TCConfig.MANIA_LOW_HEALTH_THRESHOLD.get()) return TCConfig.MANIA_LOW_HEALTH_BONUS.get();
        if (ratio < TCConfig.MANIA_MID_HEALTH_THRESHOLD.get()) return TCConfig.MANIA_MID_HEALTH_BONUS.get();
        return 0;
    }

    public static void tick(Player player) {
        if (player.level.isClientSide) return;
        int bonus = getStrengthBonus(player);
        if (bonus <= 0) {
            deactivate(player);
            return;
        }

        long now = player.level.getGameTime();
        UUID uuid = player.getUUID();
        MobEffectInstance current = player.getEffect(MobEffects.DAMAGE_BOOST);
        State state = STATES.get(uuid);
        if (state == null) {
            state = new State(current == null ? null : new MobEffectInstance(current), now);
            STATES.put(uuid, state);
        } else if (state.lastAppliedAmp >= 0) {
            if (current == null) {
                // Milk or another effect remover wiped everything since last tick; forget the old natural instance.
                state = new State(null, now);
                STATES.put(uuid, state);
            } else if (current.getAmplifier() != state.lastAppliedAmp && current.getDuration() > REFRESH_DURATION + 5) {
                // A longer external Strength appeared while active. Adopt it as the new natural baseline.
                state = new State(new MobEffectInstance(current), now);
                STATES.put(uuid, state);
            }
        }

        int baseAmp = state.base == null ? -1 : state.base.getAmplifier();
        int desired = baseAmp + bonus;
        state.desiredAmp = desired;
        if (current == null || current.getAmplifier() != desired || current.getDuration() < 10) {
            player.removeEffectNoUpdate(MobEffects.DAMAGE_BOOST);
            boolean ambient = state.base != null && state.base.isAmbient();
            boolean visible = state.base == null || state.base.isVisible();
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, REFRESH_DURATION, desired, ambient, visible, true));
        }
        state.lastAppliedAmp = desired;
    }

    /** Removes the temporary boost and restores the remaining duration of the player's natural Strength, if any. */
    public static void deactivate(Player player) {
        State state = STATES.remove(player.getUUID());
        if (state == null || state.lastAppliedAmp < 0) return;
        MobEffectInstance current = player.getEffect(MobEffects.DAMAGE_BOOST);
        // Only touch the instance we created. A long external instance was not ours.
        if (current == null || current.getAmplifier() != state.lastAppliedAmp || current.getDuration() > REFRESH_DURATION + 5) return;
        player.removeEffectNoUpdate(MobEffects.DAMAGE_BOOST);
        if (state.base == null) return;

        int remaining = state.base.getDuration();
        if (remaining != -1) {
            long elapsed = Math.max(0L, player.level.getGameTime() - state.startTick);
            long restored = (long)remaining - elapsed;
            if (restored <= 0) return;
            remaining = (int)Math.min(Integer.MAX_VALUE, restored);
        }
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, remaining, state.base.getAmplifier(),
                state.base.isAmbient(), state.base.isVisible(), state.base.showIcon()));
    }

    /** Called on death: vanilla clears effects, so drop our state without restoring the snapshot. */
    public static void discard(Player player) {
        STATES.remove(player.getUUID());
    }
}
