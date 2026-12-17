package com.tinkerscataclysm.logic;

import com.tinkerscataclysm.TinkersCataclysm;
import com.tinkerscataclysm.modifiers.UnburnedSoulModifier;
import L_Ender.cataclysm.entity.effect.Flame_Strike_Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Uses Cataclysm's own Flame Strike entity and client renderer for the soul-flame sigils. The entities created here are
 * deliberately kept in the waiting state forever: they are the real boss sigil texture/animation, while damage remains
 * owned by SoulFlameEffects' existing area formulas. A managed entity is removed at the end of its short visual life.
 */
@Mod.EventBusSubscriber(modid = TinkersCataclysm.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SoulSigilManager {
    public static final String VISUAL_TAG = "tinkers_cataclysm:soul_sigil_visual";
    private static final int NEVER = Integer.MAX_VALUE;
    private static final int SHRINK_TICKS = 6;
    private static final Map<UUID, PreviewSigil> PREVIEWS = new HashMap<>();
    private static final List<TransientSigil> TRANSIENTS = new ArrayList<>();

    private SoulSigilManager() {}

    private static final class PreviewSigil {
        final Flame_Strike_Entity entity;
        float radius;

        PreviewSigil(Flame_Strike_Entity entity, float radius) {
            this.entity = entity;
            this.radius = radius;
        }
    }

    private static final class TransientSigil {
        final ServerLevel level;
        final Flame_Strike_Entity entity;
        final float initialRadius;
        final long expireTick;
        float lastRadius;

        TransientSigil(ServerLevel level, Flame_Strike_Entity entity, float initialRadius, long expireTick) {
            this.level = level;
            this.entity = entity;
            this.initialRadius = initialRadius;
            this.expireTick = expireTick;
            this.lastRadius = initialRadius;
        }
    }

    /** Creates the genuine boss soul sigil if necessary, then keeps it under the charging player and grows it. */
    public static void updateCharge(ServerPlayer player, float radius) {
        ServerLevel level = player.getLevel();
        PreviewSigil preview = PREVIEWS.get(player.getUUID());
        if (preview != null && (preview.entity.isRemoved() || preview.entity.level != level)) {
            preview.entity.discard();
            PREVIEWS.remove(player.getUUID());
            preview = null;
        }
        if (preview == null) {
            Flame_Strike_Entity sigil = createWaitingSigil(level, player, player.getX(), player.getY() + 0.06, player.getZ(), player.getYRot(), radius);
            preview = new PreviewSigil(sigil, radius);
            PREVIEWS.put(player.getUUID(), preview);
            if (!level.addFreshEntity(sigil)) {
                PREVIEWS.remove(player.getUUID());
                return;
            }
        } else {
            sigilPose(preview.entity, player.getX(), player.getY() + 0.06, player.getZ());
            if (Math.abs(preview.radius - radius) > 0.001f) {
                preview.entity.setRadius(radius);
                preview.radius = radius;
            }
        }
    }

    /** Spawns a short-lived visual-only blue sigil at an already resolved impact position. */
    public static void spawnTransient(ServerLevel level, LivingEntity caster, double x, double y, double z, float rotation, float radius, int lifetimeTicks) {
        Flame_Strike_Entity sigil = createWaitingSigil(level, caster, x, y, z, rotation, radius);
        TransientSigil entry = new TransientSigil(level, sigil, radius, level.getGameTime() + lifetimeTicks);
        TRANSIENTS.add(entry);
        if (!level.addFreshEntity(sigil)) {
            TRANSIENTS.remove(entry);
        }
    }

    private static Flame_Strike_Entity createWaitingSigil(ServerLevel level, LivingEntity caster, double x, double y, double z, float rotation, float radius) {
        Flame_Strike_Entity sigil = new Flame_Strike_Entity(level, x, y, z, rotation, 0, NEVER, 0, radius, true, caster);
        sigil.addTag(VISUAL_TAG);
        return sigil;
    }

    private static void sigilPose(Flame_Strike_Entity sigil, double x, double y, double z) {
        if (sigil.getX() != x || sigil.getY() != y || sigil.getZ() != z) sigil.setPos(x, y, z);
    }

    /** Removes the charge sigil, normally called on release or when charging ends. */
    public static void clearCharge(UUID playerId) {
        PreviewSigil preview = PREVIEWS.remove(playerId);
        if (preview != null) preview.entity.discard();
    }

    /** Drops a preview promptly if a player dies, logs out or changes dimension before the item hook fires. */
    public static void tickPlayer(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || !PREVIEWS.containsKey(player.getUUID())) return;
        if (!UnburnedSoulModifier.isCharging(serverPlayer)) clearCharge(player.getUUID());
    }

    private static boolean isManaged(Entity entity) {
        for (PreviewSigil preview : PREVIEWS.values()) if (preview.entity == entity) return true;
        for (TransientSigil transientSigil : TRANSIENTS) if (transientSigil.entity == entity) return true;
        return false;
    }

    /** Persisted visual tags from an interrupted server must never leave permanent ghost sigils in a world. */
    @SubscribeEvent
    public static void onEntityJoinWorld(EntityJoinWorldEvent event) {
        Entity entity = event.getEntity();
        if (entity instanceof Flame_Strike_Entity && entity.getTags().contains(VISUAL_TAG) && !isManaged(entity)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Iterator<TransientSigil> iterator = TRANSIENTS.iterator();
        while (iterator.hasNext()) {
            TransientSigil sigil = iterator.next();
            if (sigil.entity.isRemoved()) {
                iterator.remove();
                continue;
            }
            long remaining = sigil.expireTick - sigil.level.getGameTime();
            if (remaining <= 0L) {
                sigil.entity.discard();
                iterator.remove();
                continue;
            }
            if (remaining < SHRINK_TICKS) {
                float nextRadius = sigil.initialRadius * Math.max(0.05f, remaining / (float)SHRINK_TICKS);
                if (Math.abs(nextRadius - sigil.lastRadius) > 0.001f) {
                    sigil.entity.setRadius(nextRadius);
                    sigil.lastRadius = nextRadius;
                }
            }
        }
    }

    /** Called on death, logout, dimension change and server stop. */
    public static void clearAll() {
        for (PreviewSigil preview : PREVIEWS.values()) preview.entity.discard();
        for (TransientSigil sigil : TRANSIENTS) sigil.entity.discard();
        PREVIEWS.clear();
        TRANSIENTS.clear();
    }

    public static int activeTransientCount() {
        return TRANSIENTS.size();
    }

    public static boolean hasCharge(UUID playerId) {
        return PREVIEWS.containsKey(playerId);
    }
}
