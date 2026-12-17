package com.tinkerscataclysm.logic;

import com.tinkerscataclysm.TinkersCataclysm;
import com.tinkerscataclysm.modifiers.UnburnedSoulModifier;
import L_Ender.cataclysm.entity.effect.Flame_Strike_Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Owns the active Cataclysm Flame Strike sigil while Unburned Soul is charging. The sigil uses Cataclysm's own entity
 * ticking: after a very short warmup it remains in the active damage phase for the whole (unlimited) charge and deals
 * its native periodic damage to enemies inside its bounding box. Releasing discards it so SoulFlameEffects can fire the
 * native explosion; critical hits are handled separately with Ignis_Fireball_Entity.
 */
@Mod.EventBusSubscriber(modid = TinkersCataclysm.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SoulSigilManager {
    public static final String SIGIL_TAG = "tinkers_cataclysm:unburned_soul_charge_sigil";
    private static final Map<UUID, ActiveSigil> CHARGES = new HashMap<>();

    private SoulSigilManager() {}

    private static final class ActiveSigil {
        final Flame_Strike_Entity entity;
        float radius;

        ActiveSigil(Flame_Strike_Entity entity, float radius) {
            this.entity = entity;
            this.radius = radius;
        }
    }

    /** Creates the real damaging boss sigil if necessary, then keeps it under the charging player and grows it. */
    public static void updateCharge(ServerPlayer player, float radius) {
        ServerLevel level = player.getLevel();
        ActiveSigil active = CHARGES.get(player.getUUID());
        if (active != null && (active.entity.isRemoved() || active.entity.level != level)) {
            active.entity.discard();
            CHARGES.remove(player.getUUID());
            active = null;
        }
        if (active == null) {
            // duration=Integer.MAX_VALUE with no wait/delay: native active phase, native repeating damage, no expiry.
            Flame_Strike_Entity sigil = new Flame_Strike_Entity(level, player.getX(), player.getY() + 0.06, player.getZ(), player.getYRot(), Integer.MAX_VALUE, 0, 0, radius, true, player);
            sigil.addTag(SIGIL_TAG);
            active = new ActiveSigil(sigil, radius);
            CHARGES.put(player.getUUID(), active);
            if (!level.addFreshEntity(sigil)) {
                CHARGES.remove(player.getUUID());
                return;
            }
        } else {
            sigilPose(active.entity, player.getX(), player.getY() + 0.06, player.getZ());
            if (Math.abs(active.radius - radius) > 0.001f) {
                active.entity.setRadius(radius);
                active.radius = radius;
            }
        }
    }

    private static void sigilPose(Flame_Strike_Entity sigil, double x, double y, double z) {
        if (sigil.getX() != x || sigil.getY() != y || sigil.getZ() != z) sigil.setPos(x, y, z);
    }

    /** Removes the charge sigil when releasing, cancelling, dying or leaving. Its damage never runs after this call. */
    public static void clearCharge(UUID playerId) {
        ActiveSigil active = CHARGES.remove(playerId);
        if (active != null) active.entity.discard();
    }

    /** Drops the sigil promptly if a player dies, logs out or changes dimension without the release hook firing. */
    public static void tickPlayer(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || !CHARGES.containsKey(player.getUUID())) return;
        if (!UnburnedSoulModifier.isCharging(serverPlayer)) clearCharge(player.getUUID());
    }

    /** A persisted tagged sigil from an interrupted server must not reappear as a permanent damage field. */
    @SubscribeEvent
    public static void onEntityJoinWorld(EntityJoinWorldEvent event) {
        Entity entity = event.getEntity();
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
