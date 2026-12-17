package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.TinkersCataclysm;
import com.tinkerscataclysm.logic.SoulFlameEffects;
import com.tinkerscataclysm.logic.SoulSigilManager;
import com.tinkerscataclysm.registry.Modifiers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.impl.SingleLevelModifier;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import java.util.UUID;
import java.util.EnumSet;
import java.util.Set;

/**
 * 未焚之魂: hold right-click to charge (unlimited duration; effects cap at 10 seconds). The first 0.5 seconds do not count.
 * Releasing after 0.5s resolves the scalable soul-flame area hit with a real Cataclysm soul sigil and empowers critical hits.
 */
public class UnburnedSoulModifier extends SingleLevelModifier implements GeneralInteractionModifierHook, MeleeHitModifierHook {
    private static final ResourceLocation CHARGING = TinkersCataclysm.id("unburned_soul_charging");
    private static final ResourceLocation CHARGE_START = TinkersCataclysm.id("unburned_soul_start");
    public static final String EMPOWERED_UNTIL = "tinkers_cataclysm:unburned_soul_until";
    public static final String EMPOWERED_POWER = "tinkers_cataclysm:unburned_soul_power";
    public static final int COOLDOWN_TICKS = 200;
    private static final UUID ROOT_SPEED_UUID = UUID.fromString("9a6f0f3c-3a2c-4a15-8d24-7e77a2000001");
    private static final String ROOT_SPEED_NAME = "tinkers_cataclysm.unburned_soul.root";
    private static final String ROOT_ACTIVE = "tinkers_cataclysm:unburned_soul_root_active";
    private static final String ANCHOR_X = "tinkers_cataclysm:unburned_soul_anchor_x";
    private static final String ANCHOR_Y = "tinkers_cataclysm:unburned_soul_anchor_y";
    private static final String ANCHOR_Z = "tinkers_cataclysm:unburned_soul_anchor_z";
    private static final Set<ClientboundPlayerPositionPacket.RelativeArgument> KEEP_CLIENT_ROTATION =
            EnumSet.of(ClientboundPlayerPositionPacket.RelativeArgument.Y_ROT, ClientboundPlayerPositionPacket.RelativeArgument.X_ROT);

    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand, InteractionSource source) {
        if (source != InteractionSource.RIGHT_CLICK) return InteractionResult.PASS;
        if (player.getCooldowns().isOnCooldown(player.getItemInHand(hand).getItem())) return InteractionResult.PASS;
        ModDataNBT data = tool.getPersistentData();
        data.putBoolean(CHARGING, true);
        data.putInt(CHARGE_START, player.tickCount);
        if (player instanceof ServerPlayer serverPlayer) {
            beginChargeLock(serverPlayer);
        }
        ModifierUtil.startUsingItem(tool, modifier.getId(), player, hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(IToolStackView tool, ModifierEntry modifier) {
        // Integer.MAX_VALUE is a practical infinity (~3.4 years); combat scaling is capped separately at 200 ticks.
        return tool.getPersistentData().getBoolean(CHARGING) ? Integer.MAX_VALUE : 0;
    }

    @Override
    public UseAnim getUseAction(IToolStackView tool, ModifierEntry modifier) {
        return tool.getPersistentData().getBoolean(CHARGING) ? UseAnim.BLOCK : UseAnim.NONE;
    }

    @Override
    public void onUsingTick(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof ServerPlayer player) || !tool.getPersistentData().getBoolean(CHARGING)) return;
        tickChargeLock(player);
        if ((entity.tickCount & 1) != 0) return;
        int elapsed = Math.max(0, entity.tickCount - tool.getPersistentData().getInt(CHARGE_START));
        SoulFlameEffects.updateChargeSigil(player, SoulFlameEffects.chargeRatio(elapsed));
    }

    @Override
    public boolean onStoppedUsing(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int timeLeft) {
        finishCharge(tool, entity);
        return true;
    }

    @Override
    public boolean onFinishUsing(IToolStackView tool, ModifierEntry modifier, LivingEntity entity) {
        finishCharge(tool, entity);
        return true;
    }

    private static void finishCharge(IToolStackView tool, LivingEntity entity) {
        ModDataNBT data = tool.getPersistentData();
        boolean wasCharging = data.getBoolean(CHARGING);
        int startTick = data.getInt(CHARGE_START);
        data.remove(CHARGING);
        data.remove(CHARGE_START);
        if (!wasCharging) return;
        SoulSigilManager.clearCharge(entity.getUUID());
        if (!(entity instanceof ServerPlayer player)) return;
        player.getCooldowns().addCooldown(tool.getItem(), COOLDOWN_TICKS);
        clearChargeLock(player);

        int elapsed = Math.max(0, player.tickCount - startTick);
        if (elapsed < SoulFlameEffects.MIN_CHARGE_TICKS) return;
        SoulFlameEffects.releaseSoulFlame(player, SoulFlameEffects.chargeRatio(elapsed));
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

    /** Records the initial position and applies a synchronized movement-speed modifier while charging. */
    private static void beginChargeLock(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        data.putDouble(ANCHOR_X, player.getX());
        data.putDouble(ANCHOR_Y, player.getY());
        data.putDouble(ANCHOR_Z, player.getZ());
        data.putBoolean(ROOT_ACTIVE, true);
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(ROOT_SPEED_UUID);
            speed.addTransientModifier(new AttributeModifier(ROOT_SPEED_UUID, ROOT_SPEED_NAME, -1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        player.setDeltaMovement(Vec3.ZERO);
    }

    /** Removes the root modifier and anchor. Safe to call repeatedly, including on death/logout/dimension change. */
    public static void clearChargeLock(Player player) {
        CompoundTag data = player.getPersistentData();
        if (player instanceof ServerPlayer) {
            AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.removeModifier(ROOT_SPEED_UUID);
        }
        data.remove(ROOT_ACTIVE);
        data.remove(ANCHOR_X);
        data.remove(ANCHOR_Y);
        data.remove(ANCHOR_Z);
    }

    /**
     * Called both from onUsingTick and every server player tick. Tinkers/vanilla movement is client-predicted, so besides
     * syncing zero movement speed we hold the player at the anchor only if some movement (a jump or knockback) actually
     * slips through. Corrections mark both rotation components relative with zero deltas, so the client's current view
     * is never snapped back; walking normally produces no correction packets at all because the attribute is already 0.
     */
    public static void tickChargeLock(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        CompoundTag data = serverPlayer.getPersistentData();
        if (!isCharging(serverPlayer)) {
            if (data.getBoolean(ROOT_ACTIVE)) clearChargeLock(serverPlayer);
            return;
        }
        if (!data.getBoolean(ROOT_ACTIVE)) beginChargeLock(serverPlayer);
        double anchorX = data.getDouble(ANCHOR_X);
        double anchorY = data.getDouble(ANCHOR_Y);
        double anchorZ = data.getDouble(ANCHOR_Z);
        serverPlayer.setDeltaMovement(Vec3.ZERO);
        double dx = serverPlayer.getX() - anchorX;
        double dy = serverPlayer.getY() - anchorY;
        double dz = serverPlayer.getZ() - anchorZ;
        if (dx * dx + dy * dy + dz * dz > 1.0E-8) {
            serverPlayer.fallDistance = 0.0f;
            if (serverPlayer.connection != null) {
                // Passing the server's current rotation with relative flags makes the packet's yaw/pitch deltas zero.
                serverPlayer.connection.teleport(anchorX, anchorY, anchorZ, serverPlayer.getYRot(), serverPlayer.getXRot(), KEEP_CLIENT_ROTATION);
            }
            // FakePlayer's dummy connection ignores teleport; real connections set the position in teleport(). Keeping the
            // server-side move here also covers that dummy handler and is harmless for a real player.
            serverPlayer.moveTo(anchorX, anchorY, anchorZ, serverPlayer.getYRot(), serverPlayer.getXRot());
        }
    }

    /** True while the player is actively using a modifiable melee weapon whose charging modifier is Unburned Soul. */
    public static boolean isCharging(Player player) {
        if (!player.isUsingItem()) return false;
        ItemStack stack = player.getUseItem();
        if (!stack.is(TinkerTags.Items.MODIFIABLE)) return false;
        ToolStack tool = ToolStack.from(stack);
        ModifierEntry active = ModifierUtil.getActiveModifier(tool);
        return active != null && active.matches(Modifiers.UNBURNED_SOUL_ID) && tool.getPersistentData().getBoolean(CHARGING);
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.CHARGEABLE_INTERACT, TinkerHooks.MELEE_HIT);
    }
}
