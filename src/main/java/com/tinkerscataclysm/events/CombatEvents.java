package com.tinkerscataclysm.events;

import com.tinkerscataclysm.TinkersCataclysm;
import com.tinkerscataclysm.config.TCConfig;
import com.tinkerscataclysm.logic.ManiaManager;
import com.tinkerscataclysm.logic.LavaWalkerManager;
import com.tinkerscataclysm.logic.SoulFlameEffects;
import com.tinkerscataclysm.logic.SoulSigilManager;
import com.tinkerscataclysm.modifiers.MoltenFlameModifier;
import com.tinkerscataclysm.modifiers.ScorchingAtmosphereModifier;
import com.tinkerscataclysm.modifiers.UnburnedSoulModifier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TinkersCataclysm.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CombatEvents {
    public static final String MOLTEN_FLAME_UNTIL = "tinkers_cataclysm:molten_flame_until";
    public static final String MOLTEN_FLAME_DURATION = "tinkers_cataclysm:molten_flame_duration";

    private CombatEvents() {}

    /** Lava Walker prevents both the burn damage and the fire ticks that lavaHurt would otherwise apply. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingAttack(LivingAttackEvent event) {
        if (event.getEntityLiving().level.isClientSide || event.getSource() != DamageSource.LAVA) return;
        if (event.getEntityLiving() instanceof Player player && LavaWalkerManager.isProtected(player)) {
            player.clearFire();
            event.setCanceled(true);
        }
    }

    /**
     * Runs at the first modifiable damage stage in Forge (LivingHurtEvent, before armor, enchantments and Tinkers'
     * protection modifiers). Molten Flame uses the remaining fraction from the previous hit as a damage multiplier
     * and then starts a fresh 10 * total-level tick window; it never stacks a second damage reduction.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity entity = event.getEntityLiving();
        if (entity.level.isClientSide || event.getAmount() <= 0.0f) return;
        float amount = event.getAmount();

        amount = applyMoltenFlame(entity, amount);

        if (entity instanceof Player player && UnburnedSoulModifier.isCharging(player)) {
            amount *= TCConfig.UNBURNED_SOUL_CHARGE_DAMAGE_MULTIPLIER.get().floatValue();
        }
        if (amount != event.getAmount()) {
            event.setAmount(amount);
        }
    }

    private static float applyMoltenFlame(LivingEntity entity, float amount) {
        int totalLevel = MoltenFlameModifier.getTotalLevel(entity);
        if (totalLevel <= 0) return amount;

        CompoundTag data = entity.getPersistentData();
        long now = entity.level.getGameTime();
        long activeUntil = data.getLong(MOLTEN_FLAME_UNTIL);
        int maxDuration = data.getInt(MOLTEN_FLAME_DURATION);
        float result = amount;
        if (activeUntil > now && maxDuration > 0) {
            long remaining = Math.min(activeUntil - now, (long)maxDuration);
            float reduction = remaining / (float)maxDuration;
            result = amount * (1.0f - reduction);
        }

        long rawDuration = (long)TCConfig.MOLTEN_FLAME_WINDOW_TICKS_PER_LEVEL.get() * totalLevel;
        int duration = (int)Math.min(Integer.MAX_VALUE, rawDuration);
        data.putLong(MOLTEN_FLAME_UNTIL, now + duration);
        data.putInt(MOLTEN_FLAME_DURATION, duration);
        return result;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !event.player.level.isClientSide) {
            if (event.player instanceof ServerPlayer serverPlayer) {
                ScorchingAtmosphereModifier.reconcile(serverPlayer);
                ScorchingAtmosphereModifier.syncCreativeFlight(serverPlayer);
            }
            LavaWalkerManager.tick(event.player);
            UnburnedSoulModifier.tickCharging(event.player);
            SoulSigilManager.tickPlayer(event.player);
            ManiaManager.tick(event.player);
        }
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.world instanceof ServerLevel level) {
            SoulFlameEffects.tickDelayedFireballs(level);
        }
    }

    @SubscribeEvent
    public static void onEntityJoinWorld(EntityJoinWorldEvent event) {
        if (!event.getEntity().level.isClientSide) {
            SoulFlameEffects.restoreDelayedFireball(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        // A server stopped while a 0.2.7/0.2.8 charge was active leaves Tinkers markers in the saved held stack.
        UnburnedSoulModifier.sanitizePlayerTools(event.getPlayer());
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        ManiaManager.deactivate(event.getPlayer());
        SoulSigilManager.clearCharge(event.getPlayer().getUUID());
        UnburnedSoulModifier.clearChargeState(event.getPlayer());
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        SoulSigilManager.clearCharge(event.getPlayer().getUUID());
        UnburnedSoulModifier.clearChargeState(event.getPlayer());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            UnburnedSoulModifier.finishCharge(player, false);
            UnburnedSoulModifier.sanitizePlayerTools(player);
        }
        SoulSigilManager.clearAll();
        SoulFlameEffects.clearDelayedFireballTracking();
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntityLiving() instanceof Player player && !player.level.isClientSide) {
            ManiaManager.discard(player);
            SoulSigilManager.clearCharge(player.getUUID());
            UnburnedSoulModifier.clearChargeState(player);
            CompoundTag data = player.getPersistentData();
            data.remove(MOLTEN_FLAME_UNTIL);
            data.remove(MOLTEN_FLAME_DURATION);
            data.remove(UnburnedSoulModifier.EMPOWERED_UNTIL);
            data.remove(UnburnedSoulModifier.EMPOWERED_POWER);
        }
    }
}
