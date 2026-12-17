package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.TinkersCataclysm;
import com.tinkerscataclysm.logic.SoulFlameEffects;
import com.tinkerscataclysm.logic.SoulSigilManager;
import com.tinkerscataclysm.registry.Modifiers;
import net.minecraft.nbt.CompoundTag;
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

import java.util.UUID;

/**
 * 未焚之魂: hold right-click to charge (unlimited duration; effects cap at 10 seconds). Root and damage reduction start
 * immediately, but the stationary sigil is not shown and release does nothing until 1.5 seconds have elapsed. Releasing
 * after that resolves the scalable soul-flame area hit with a real Cataclysm soul sigil and empowers critical hits.
 */
public class UnburnedSoulModifier extends CataclysmDerivedModifier implements GeneralInteractionModifierHook, MeleeHitModifierHook {
    private static final ResourceLocation CHARGING = TinkersCataclysm.id("unburned_soul_charging");
    private static final ResourceLocation CHARGE_START = TinkersCataclysm.id("unburned_soul_start");
    public static final String EMPOWERED_UNTIL = "tinkers_cataclysm:unburned_soul_until";
    public static final String EMPOWERED_POWER = "tinkers_cataclysm:unburned_soul_power";
    public static final int COOLDOWN_TICKS = 200;
    private static final UUID ROOT_SPEED_UUID = UUID.fromString("9a6f0f3c-3a2c-4a15-8d24-7e77a2000001");
    private static final String ROOT_SPEED_NAME = "tinkers_cataclysm.unburned_soul.root";
    private static final UUID ROOT_KNOCKBACK_UUID = UUID.fromString("9a6f0f3c-3a2c-4a15-8d24-7e77a2000002");
    private static final String ROOT_KNOCKBACK_NAME = "tinkers_cataclysm.unburned_soul.knockback_resistance";
    public static final double CHARGE_KNOCKBACK_RESISTANCE = 0.5;
    private static final String ROOT_ACTIVE = "tinkers_cataclysm:unburned_soul_root_active";

    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand, InteractionSource source) {
        if (source != InteractionSource.RIGHT_CLICK) return InteractionResult.PASS;
        // This is a server-only mod. If its jar is accidentally loaded on a physical client (for example in a
        // singleplayer instance), the client-side copy must behave like the display stub and never start a local
        // charge or touch the shared server state used by the integrated server.
        if (!(player instanceof ServerPlayer)) return InteractionResult.PASS;
        if (player.getCooldowns().isOnCooldown(player.getItemInHand(hand).getItem())) return InteractionResult.PASS;
        ModDataNBT data = tool.getPersistentData();
        // While right click is held the client may resend its use request before it has received the using-item
        // state (for example on a high latency connection). Restarting an already active charge would move
        // CHARGE_START forward, so the eventual release could look like an early cancel even after a long hold.
        // Repeated use requests are therefore no-ops and the original start tick is kept.
        if (data.getBoolean(CHARGING) && player.isUsingItem()) return InteractionResult.CONSUME;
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
        if (entity instanceof ServerPlayer player) tickCharging(player);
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
        // Only the logical server may consume the sigil anchor or release effects. Clearing the local flags above is
        // harmless on the client; the shared static manager maps must never be mutated by a client-side copy.
        if (!(entity instanceof ServerPlayer player)) return;
        SoulSigilManager.SigilAnchor anchor = SoulSigilManager.removeCharge(player.getUUID());
        player.getCooldowns().addCooldown(tool.getItem(), COOLDOWN_TICKS);
        clearChargeLock(player);

        int elapsed = Math.max(0, player.tickCount - startTick);
        if (elapsed < SoulFlameEffects.MIN_CHARGE_TICKS) return;
        SoulFlameEffects.releaseSoulFlame(player, SoulFlameEffects.chargeRatio(elapsed), anchor);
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

    /** Applies synchronized zero movement-speed and temporary knockback-resistance modifiers while charging. */
    private static void beginChargeLock(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        data.putBoolean(ROOT_ACTIVE, true);
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(ROOT_SPEED_UUID);
            speed.addTransientModifier(new AttributeModifier(ROOT_SPEED_UUID, ROOT_SPEED_NAME, -1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        AttributeInstance knockback = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (knockback != null) {
            knockback.removeModifier(ROOT_KNOCKBACK_UUID);
            knockback.addTransientModifier(new AttributeModifier(ROOT_KNOCKBACK_UUID, ROOT_KNOCKBACK_NAME, CHARGE_KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADDITION));
        }
    }

    /** Removes both temporary attribute modifiers. Safe to call repeatedly, including on death/logout/dimension change. */
    public static void clearChargeLock(Player player) {
        CompoundTag data = player.getPersistentData();
        if (player instanceof ServerPlayer) {
            AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.removeModifier(ROOT_SPEED_UUID);
            AttributeInstance knockback = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
            if (knockback != null) knockback.removeModifier(ROOT_KNOCKBACK_UUID);
        }
        data.remove(ROOT_ACTIVE);
    }

    /**
     * Called from onUsingTick and every server player tick. This only keeps the two transient attribute modifiers in
     * sync. It never resets velocity or position: jumping, being knocked back and moving with an external effect remain
     * completely client-predicted and smooth. The persistent movement-speed goal is zero; temporary knockback resistance
     * takes the edge off forced pushes without binding the player to a spot.
     */
    public static void tickChargeLock(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        CompoundTag data = serverPlayer.getPersistentData();
        if (!isCharging(serverPlayer)) {
            if (data.getBoolean(ROOT_ACTIVE)) clearChargeLock(serverPlayer);
            return;
        }
        if (!data.getBoolean(ROOT_ACTIVE)) beginChargeLock(serverPlayer);
    }

    /**
     * True while the player is actively using a modifiable melee weapon whose charging modifier is Unburned Soul.
     * Tinkers normally exposes the active modifier ID from tool NBT, but that marker can be cleared while vanilla
     * still reports the item as in use (for example when another system replaces the held stack without our NBT).
     * In that case fall back to the tool's effective modifier list and our own CHARGING flag, which stays authoritative.
     */
    public static boolean isCharging(Player player) {
        if (!player.isUsingItem()) return false;
        ItemStack stack = player.getUseItem();
        if (!stack.is(TinkerTags.Items.MODIFIABLE)) return false;
        ToolStack tool = ToolStack.from(stack);
        if (!tool.getPersistentData().getBoolean(CHARGING)) return false;
        ModifierEntry active = ModifierUtil.getActiveModifier(tool);
        if (active != null) return active.matches(Modifiers.UNBURNED_SOUL_ID);
        return tool.getModifiers().getLevel(Modifiers.UNBURNED_SOUL_ID) > 0;
    }

    /**
     * Server-tick progression for an active charge. This is intentionally independent of Tinkers' active-modifier
     * marker: the player's using-item state, our CHARGING flag and the tool's effective Unburned Soul entry are
     * enough to keep the root and grow the sigil. Also called from onUsingTick, so both delivery paths agree.
     */
    public static void tickCharging(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        tickChargeLock(serverPlayer);
        if (!isCharging(serverPlayer)) return;
        ToolStack tool = ToolStack.from(serverPlayer.getUseItem());
        int elapsed = Math.max(0, serverPlayer.tickCount - tool.getPersistentData().getInt(CHARGE_START));
        if (elapsed < SoulFlameEffects.MIN_CHARGE_TICKS) return;
        SoulFlameEffects.updateChargeSigil(serverPlayer, SoulFlameEffects.chargeRatio(elapsed), elapsed);
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        // CHARGEABLE_INTERACT starts the charge. GENERAL_INTERACT is the fallback Tinkers uses for release,
        // duration and animation pointers when the active-modifier marker is unavailable; both reach the same code.
        hookBuilder.addHook(this, TinkerHooks.CHARGEABLE_INTERACT, TinkerHooks.GENERAL_INTERACT, TinkerHooks.MELEE_HIT);
    }
}
