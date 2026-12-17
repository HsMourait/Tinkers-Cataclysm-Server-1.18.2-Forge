package com.tinkerscataclysm.logic;

import com.tinkerscataclysm.TinkersCataclysm;
import com.tinkerscataclysm.config.TCConfig;
import com.tinkerscataclysm.compat.CataclysmCompat;
import com.tinkerscataclysm.modifiers.UnburnedSoulModifier;
import L_Ender.cataclysm.entity.effect.Flame_Strike_Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Owns the Cataclysm Flame Strike sigil manifested at 1.5 seconds of Unburned Soul charge. The entity is kept in
 * Cataclysm's waiting state (so its built-in damage never fires), never changes position after spawning, and grows
 * only in radius. This manager emits a 3-damage pulse every 10 ticks; each successful pulse has a 15% chance to add
 * one Blazing Brand stack. Waiting state also avoids the dense active-state particles that washed out low views.
 */
@Mod.EventBusSubscriber(modid = TinkersCataclysm.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SoulSigilManager {
    public static final String SIGIL_TAG = "tinkers_cataclysm:unburned_soul_charge_sigil";
    private static final Map<UUID, ActiveSigil> CHARGES = new HashMap<>();

    private SoulSigilManager() {}

    public static int damageIntervalTicks() { return TCConfig.UNBURNED_SOUL_DAMAGE_INTERVAL_TICKS.get(); }
    public static float damagePerPulse() { return TCConfig.UNBURNED_SOUL_DAMAGE_PER_PULSE.get().floatValue(); }
    public static float brandChance() { return TCConfig.UNBURNED_SOUL_BRAND_CHANCE.get().floatValue(); }
    public static int brandDurationTicks() { return TCConfig.UNBURNED_SOUL_BRAND_TICKS.get(); }
    public static int brandMaxStacks() { return TCConfig.UNBURNED_SOUL_BRAND_MAX_STACKS.get(); }
    public static float sigilYOffset() { return TCConfig.UNBURNED_SOUL_SIGIL_Y_OFFSET.get().floatValue(); }

    /** Immutable release snapshot; the visual entity may already be discarded when this is used. */
    public record SigilAnchor(double x, double y, double z, float radius) {}

    private static final class ActiveSigil {
        final Flame_Strike_Entity entity;
        float radius;
        int nextDamageTick;

        ActiveSigil(Flame_Strike_Entity entity, float radius, int nextDamageTick) {
            this.entity = entity;
            this.radius = radius;
            this.nextDamageTick = nextDamageTick;
        }
    }

    /** Creates the real boss-looking sigil at the player's current position and thereafter only grows its radius. */
    public static void updateCharge(ServerPlayer player, float radius, int elapsedTicks) {
        ServerLevel level = player.getLevel();
        ActiveSigil active = CHARGES.get(player.getUUID());
        if (active != null && (active.entity.isRemoved() || active.entity.level != level)) {
            active.entity.discard();
            CHARGES.remove(player.getUUID());
            active = null;
        }
        if (active == null) {
            // duration=0, waitTime=Integer.MAX_VALUE: real Flame Strike renderer, permanently in waiting state.
            Flame_Strike_Entity sigil = new Flame_Strike_Entity(level, player.getX(), player.getY() + sigilYOffset(), player.getZ(), player.getYRot(), 0, Integer.MAX_VALUE, 0, radius, true, player);
            sigil.addTag(SIGIL_TAG);
            int waitForFirstPulse = Math.max(0, damageIntervalTicks() - elapsedTicks);
            active = new ActiveSigil(sigil, radius, player.tickCount + waitForFirstPulse);
            CHARGES.put(player.getUUID(), active);
            if (!level.addFreshEntity(sigil)) {
                CHARGES.remove(player.getUUID());
                return;
            }
        } else {
            if (Math.abs(active.radius - radius) > 0.001f) {
                active.entity.setRadius(radius);
                active.radius = radius;
            }
        }
    }

    /** The sigil's own damage is disabled; this timer is the only periodic damage path of the charge effect. */
    private static void damagePulse(ServerPlayer player, ActiveSigil active) {
        List<LivingEntity> targets = player.level.getEntitiesOfClass(LivingEntity.class, active.entity.getBoundingBox(),
                entity -> entity.isAlive() && entity != player && !entity.isSpectator() && !player.isAlliedTo(entity));
        DamageSource source = DamageSource.indirectMagic(active.entity, player);
        for (LivingEntity target : targets) {
            if (target.hurt(source, damagePerPulse())) {
                if (brandRollSucceeds(target.getRandom().nextFloat())) {
                    CataclysmCompat.addBrandStack(target, brandDurationTicks(), brandMaxStacks());
                }
            }
        }
    }

    /** A per-damaged-target roll; 15% of successful sigil pulses add one Blazing Brand stack. */
    public static boolean brandRollSucceeds(float roll) {
        return roll < brandChance();
    }

    /** Removes the charge sigil when releasing, cancelling, dying or leaving. */
    public static void clearCharge(UUID playerId) {
        ActiveSigil active = CHARGES.remove(playerId);
        if (active != null) active.entity.discard();
    }

    /** Takes a release snapshot of the fixed sigil and removes its visual entity. */
    @Nullable
    public static SigilAnchor removeCharge(UUID playerId) {
        ActiveSigil active = CHARGES.remove(playerId);
        if (active == null) return null;
        SigilAnchor anchor = new SigilAnchor(active.entity.getX(), active.entity.getY(), active.entity.getZ(), active.radius);
        active.entity.discard();
        return anchor;
    }

    /** Called every server player tick: emits the fixed 0.5s damage pulse at the stationary sigil. */
    public static void tickPlayer(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        ActiveSigil active = CHARGES.get(player.getUUID());
        if (active == null) return;
        if (!UnburnedSoulModifier.isCharging(serverPlayer)) {
            clearCharge(player.getUUID());
            return;
        }
        // Do not deal a ghost pulse after the last observed right-click heartbeat; the root timeout is longer so
        // a few ticks of network jitter cannot free the player or discard the charge.
        if (!UnburnedSoulModifier.areEffectsConfirmed(serverPlayer)) return;
        if (active.entity.isRemoved()) {
            clearCharge(player.getUUID());
            return;
        }
        if (serverPlayer.tickCount >= active.nextDamageTick) {
            active.nextDamageTick = serverPlayer.tickCount + damageIntervalTicks();
            damagePulse(serverPlayer, active);
        }
    }

    /** A persisted tagged sigil from an interrupted server must not reappear as a permanent damage field. */
    @SubscribeEvent
    public static void onEntityJoinWorld(EntityJoinWorldEvent event) {
        Entity entity = event.getEntity();
        // Server-only bookkeeping: a physical client must render the synced sigil normally and never cancel it.
        if (entity.level.isClientSide) return;
        if (entity instanceof Flame_Strike_Entity && entity.getTags().contains(SIGIL_TAG)) {
            boolean managed = false;
            for (ActiveSigil active : CHARGES.values()) {
                if (active.entity == entity) {
                    managed = true;
                    break;
                }
            }
            if (!managed) event.setCanceled(true);
        }
    }

    /** Called on death, logout, dimension change and server stop. */
    public static void clearAll() {
        for (ActiveSigil active : CHARGES.values()) active.entity.discard();
        CHARGES.clear();
    }

    public static boolean hasCharge(UUID playerId) {
        return CHARGES.containsKey(playerId);
    }
}
