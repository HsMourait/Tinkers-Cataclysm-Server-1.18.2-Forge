package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.TinkersCataclysm;
import com.tinkerscataclysm.config.TCConfig;
import com.tinkerscataclysm.logic.SoulFlameEffects;
import com.tinkerscataclysm.logic.SoulSigilManager;
import com.tinkerscataclysm.registry.Modifiers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 未焚之魂: hold right-click to charge (unlimited duration; effects cap at 10 seconds). Root and damage reduction
 * start immediately, but the stationary sigil is not shown and release does nothing until 1.5 seconds have elapsed.
 * Releasing after that resolves the scalable soul-flame area hit with a real Cataclysm soul sigil and empowers
 * critical hits.
 *
 * <p>The mod is deliberately server-only. Without its classes, a Tinkers client cannot report a positive use
 * duration, so vanilla's predicted use state begins and is discarded on the very next client tick. The client
 * therefore never sends RELEASE_USE_ITEM and the server-side Tinkers active marker is left behind forever.
 * Charging is consequently driven only by the server and kept alive by the repeated ServerboundUseItem packets
 * vanilla sends while right-click is held. No client code, item-use hook, active-modifier marker or custom
 * networking channel is required.</p>
 */
public class UnburnedSoulModifier extends CataclysmDerivedModifier implements GeneralInteractionModifierHook, MeleeHitModifierHook {
    public static final String EMPOWERED_UNTIL = "tinkers_cataclysm:unburned_soul_until";
    public static final String EMPOWERED_POWER = "tinkers_cataclysm:unburned_soul_power";
    private static final ResourceLocation LEGACY_CHARGING = TinkersCataclysm.id("unburned_soul_charging");
    private static final ResourceLocation LEGACY_CHARGE_START = TinkersCataclysm.id("unburned_soul_start");
    private static final String LEGACY_ROOT_ACTIVE = "tinkers_cataclysm:unburned_soul_root_active";
    private static final UUID ROOT_SPEED_UUID = UUID.fromString("9a6f0f3c-3a2c-4a15-8d24-7e77a2000001");
    private static final String ROOT_SPEED_NAME = "tinkers_cataclysm.unburned_soul.root";
    private static final UUID ROOT_KNOCKBACK_UUID = UUID.fromString("9a6f0f3c-3a2c-4a15-8d24-7e77a2000002");
    private static final String ROOT_KNOCKBACK_NAME = "tinkers_cataclysm.unburned_soul.knockback_resistance";
    private static final EnumSet<ClientboundPlayerPositionPacket.RelativeArgument> PRESERVE_CLIENT_ROTATION_AND_VERTICAL =
            EnumSet.of(ClientboundPlayerPositionPacket.RelativeArgument.Y_ROT, ClientboundPlayerPositionPacket.RelativeArgument.X_ROT,
                    ClientboundPlayerPositionPacket.RelativeArgument.Y);
    private static final Map<UUID, ActiveCharge> ACTIVE_CHARGES = new HashMap<>();

    // Config-backed tuning values (see TCConfig / config/tinkers_cataclysm-common.toml).
    public static int cooldownTicks() { return TCConfig.UNBURNED_SOUL_COOLDOWN_TICKS.get(); }
    /** Vanilla client retries startUseItem every five ticks while right-click is held and it is not locally using. */
    public static int holdRequestIntervalTicks() { return TCConfig.UNBURNED_SOUL_HOLD_REQUEST_INTERVAL_TICKS.get(); }
    /** Release is recognised one tick after the last heartbeat could have been on time. */
    public static int holdTimeoutTicks() { return TCConfig.UNBURNED_SOUL_HOLD_TIMEOUT_TICKS.get(); }
    /** Effect ticks are only trusted just past the last observed request; the root stays until the full timeout. */
    private static int confirmSlackTicks() { return TCConfig.UNBURNED_SOUL_CONFIRM_SLACK_TICKS.get(); }
    public static double chargeKnockbackResistance() { return TCConfig.UNBURNED_SOUL_CHARGE_KNOCKBACK_RESISTANCE.get(); }

    private static final class ActiveCharge {
        final InteractionHand hand;
        final Item toolItem;
        final int startTick;
        final double anchorX;
        final double anchorY;
        final double anchorZ;
        int lastRequestTick;

        ActiveCharge(InteractionHand hand, Item toolItem, int startTick, double anchorX, double anchorY, double anchorZ) {
            this.hand = hand;
            this.toolItem = toolItem;
            this.startTick = startTick;
            this.anchorX = anchorX;
            this.anchorY = anchorY;
            this.anchorZ = anchorZ;
            this.lastRequestTick = startTick;
        }
    }

    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand, InteractionSource source) {
        if (source != InteractionSource.RIGHT_CLICK) return InteractionResult.PASS;
        // This is a server-only mod. A copy accidentally installed on a physical client must never start a local charge.
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
        UUID playerId = serverPlayer.getUUID();
        ItemStack held = serverPlayer.getItemInHand(hand);
        ActiveCharge active = ACTIVE_CHARGES.get(playerId);
        if (active != null) {
            // Holding right-click makes the vanilla client retry its use request every five ticks. Each retry is only
            // a heartbeat: it must never move the anchor, restart the clock or re-apply the root.
            if (active.hand == hand && active.toolItem == held.getItem() && hasUnburnedSoul(held)) {
                active.lastRequestTick = Math.max(active.lastRequestTick, serverPlayer.tickCount);
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        }
        if (serverPlayer.getCooldowns().isOnCooldown(held.getItem())) return InteractionResult.PASS;
        if (serverPlayer.isUsingItem() || !isValidChargeHold(serverPlayer, hand)) return InteractionResult.PASS;
        clearLegacyChargeState(tool);
        ACTIVE_CHARGES.put(playerId, new ActiveCharge(hand, held.getItem(), serverPlayer.tickCount,
                serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ()));
        beginChargeLock(serverPlayer);
        return InteractionResult.CONSUME;
    }

    /** True only for a live player still holding an Unburned Soul tool in the hand that started the charge. */
    private static boolean isValidChargeHold(ServerPlayer player, InteractionHand hand) {
        if (player.isDeadOrDying() || player.isSpectator() || player.isPassenger() || player.isFallFlying() || player.isSleeping()) {
            return false;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty() || !stack.is(TinkerTags.Items.MODIFIABLE)) return false;
        return hasUnburnedSoul(stack);
    }

    private static boolean hasUnburnedSoul(ItemStack stack) {
        return !stack.isEmpty() && stack.is(TinkerTags.Items.MODIFIABLE)
                && ToolStack.from(stack).getModifiers().getLevel(Modifiers.UNBURNED_SOUL_ID) > 0;
    }

    /** Removes the old Tinkers active marker and 0.2.7/0.2.8 flags; the new state lives only in ACTIVE_CHARGES. */
    private static void clearLegacyChargeState(IToolStackView tool) {
        ModDataNBT data = tool.getPersistentData();
        data.remove(LEGACY_CHARGING);
        data.remove(LEGACY_CHARGE_START);
        ModifierEntry active = ModifierUtil.getActiveModifier(tool);
        if (active != null && active.matches(Modifiers.UNBURNED_SOUL_ID)) ModifierUtil.finishUsingItem(tool);
    }

    /** Cleans lingering 0.2.8 charge data from a player's inventory on login and before a server stop saves it. */
    public static void sanitizePlayerTools(Player player) {
        if (player.level.isClientSide) return;
        for (ItemStack stack : player.getInventory().items) sanitizeToolStack(stack);
        sanitizeToolStack(player.getMainHandItem());
        sanitizeToolStack(player.getOffhandItem());
    }

    private static void sanitizeToolStack(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(TinkerTags.Items.MODIFIABLE)) return;
        clearLegacyChargeState(ToolStack.from(stack));
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        if (!context.isCritical() || !(context.getPlayerAttacker() instanceof ServerPlayer player)) return;
        if (player.level.isClientSide) return;
        CompoundTag data = player.getPersistentData();
        long now = player.level.getGameTime();
        long until = data.getLong(EMPOWERED_UNTIL);
        if (until <= now) {
            data.remove(EMPOWERED_UNTIL);
            data.remove(EMPOWERED_POWER);
            return;
        }
        SoulFlameEffects.enhancedCritical(player, context.getTarget(), data.getFloat(EMPOWERED_POWER));
    }

    /** Applies zero movement speed and temporary knockback resistance while the server-owned charge is active. */
    private static void beginChargeLock(ServerPlayer player) {
        player.getPersistentData().remove(LEGACY_ROOT_ACTIVE);
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(ROOT_SPEED_UUID) == null) {
            speed.addTransientModifier(new AttributeModifier(ROOT_SPEED_UUID, ROOT_SPEED_NAME, TCConfig.UNBURNED_SOUL_CHARGE_SPEED_MULTIPLIER.get(), AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        AttributeInstance knockback = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (knockback != null && knockback.getModifier(ROOT_KNOCKBACK_UUID) == null) {
            knockback.addTransientModifier(new AttributeModifier(ROOT_KNOCKBACK_UUID, ROOT_KNOCKBACK_NAME, chargeKnockbackResistance(), AttributeModifier.Operation.ADDITION));
        }
        Vec3 motion = player.getDeltaMovement();
        if (motion.x != 0.0 || motion.z != 0.0) {
            player.setDeltaMovement(0.0, motion.y, 0.0);
            player.hurtMarked = true;
        }
    }

    /** Removes both temporary attribute modifiers. Safe to call repeatedly, including on death/logout/dimension change. */
    public static void clearChargeLock(Player player) {
        if (player instanceof ServerPlayer) {
            AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.removeModifier(ROOT_SPEED_UUID);
            AttributeInstance knockback = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
            if (knockback != null) knockback.removeModifier(ROOT_KNOCKBACK_UUID);
        }
        player.getPersistentData().remove(LEGACY_ROOT_ACTIVE);
    }

    /**
     * Server-tick driver for the charge. Only horizontal drift is anchored: vertical motion is left to normal jump,
     * gravity and fall physics, and horizontal corrections preserve the client's predicted height and rotation. The
     * sigil itself stays fixed at the position where it first appeared and is never moved by a correction.
     */
    public static void tickCharging(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        UUID playerId = serverPlayer.getUUID();
        ActiveCharge charge = ACTIVE_CHARGES.get(playerId);
        if (charge == null) {
            if (serverPlayer.getPersistentData().getBoolean(LEGACY_ROOT_ACTIVE)) clearChargeLock(serverPlayer);
            return;
        }
        if (!isValidChargeHold(serverPlayer, charge.hand)) {
            finishCharge(serverPlayer, false);
            return;
        }
        if (serverPlayer.tickCount - charge.lastRequestTick > holdTimeoutTicks()) {
            // No hold heartbeat arrived for more than one complete polling interval: the button was released.
            finishCharge(serverPlayer, true);
            return;
        }
        beginChargeLock(serverPlayer);
        enforceHorizontalAnchor(serverPlayer, charge);
        if (!areEffectsConfirmed(serverPlayer)) return;
        int elapsed = Math.max(0, serverPlayer.tickCount - charge.startTick);
        if (elapsed < SoulFlameEffects.minChargeTicks()) return;
        SoulFlameEffects.updateChargeSigil(serverPlayer, SoulFlameEffects.chargeRatio(elapsed), elapsed);
    }

    private static void enforceHorizontalAnchor(ServerPlayer player, ActiveCharge charge) {
        Vec3 motion = player.getDeltaMovement();
        if (motion.x != 0.0 || motion.z != 0.0) {
            player.setDeltaMovement(0.0, motion.y, 0.0);
            player.hurtMarked = true;
        }
        double dx = player.getX() - charge.anchorX;
        double dz = player.getZ() - charge.anchorZ;
        if (dx * dx + dz * dz > 1.0E-8) {
            if (player.connection != null) {
                // Keep the client's look angles and predicted height: only horizontal drift is corrected.
                player.connection.teleport(charge.anchorX, player.getY(), charge.anchorZ,
                        player.getYRot(), player.getXRot(), PRESERVE_CLIENT_ROTATION_AND_VERTICAL);
            }
            // FakePlayer's dummy connection ignores teleport; moving the server entity also covers that handler.
            player.moveTo(charge.anchorX, player.getY(), charge.anchorZ, player.getYRot(), player.getXRot());
            player.setDeltaMovement(0.0, motion.y, 0.0);
        }
    }

    /**
     * True while the held-charge heartbeat is fresh enough to trust combat effects. Root remains active until the
     * longer hold timeout, so transient network jitter cannot free a still-held player nor leave extra pulse damage.
     */
    public static boolean areEffectsConfirmed(Player player) {
        ActiveCharge charge = ACTIVE_CHARGES.get(player.getUUID());
        return charge != null && player.tickCount <= charge.lastRequestTick + confirmSlackTicks();
    }

    public static boolean isCharging(Player player) {
        return player != null && ACTIVE_CHARGES.containsKey(player.getUUID());
    }

    /** Ends a charge without releasing its explosion. Used for hotbar changes, death, logout and dimension changes. */
    public static void clearChargeState(Player player) {
        ACTIVE_CHARGES.remove(player.getUUID());
        clearChargeLock(player);
    }

    /** Normal release detected by the hold-request timeout: apply cooldown and, after 1.5s, resolve the sigil blast. */
    public static void finishCharge(ServerPlayer player, boolean released) {
        ActiveCharge charge = ACTIVE_CHARGES.remove(player.getUUID());
        if (charge == null) return;
        clearChargeLock(player);
        if (released) {
            int elapsed = Math.max(0, charge.lastRequestTick - charge.startTick);
            SoulSigilManager.SigilAnchor anchor = SoulSigilManager.removeCharge(player.getUUID());
            player.getCooldowns().addCooldown(charge.toolItem, cooldownTicks());
            if (elapsed < SoulFlameEffects.minChargeTicks()) return;
            float ratio = SoulFlameEffects.chargeRatio(elapsed);
            if (anchor == null) {
                anchor = new SoulSigilManager.SigilAnchor(charge.anchorX, charge.anchorY, charge.anchorZ,
                        SoulFlameEffects.chargeSigilRadius(ratio));
            }
            SoulFlameEffects.releaseSoulFlame(player, ratio, anchor);
        } else {
            SoulSigilManager.clearCharge(player.getUUID());
            player.getCooldowns().addCooldown(charge.toolItem, cooldownTicks());
        }
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.CHARGEABLE_INTERACT, TinkerHooks.MELEE_HIT);
    }
}
