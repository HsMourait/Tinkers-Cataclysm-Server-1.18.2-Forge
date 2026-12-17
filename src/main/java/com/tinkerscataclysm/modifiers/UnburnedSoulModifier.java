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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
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

/**
 * 未焚之魂: hold right-click to charge (unlimited duration; effects cap at 10 seconds). The first 0.5 seconds do not count.
 * Releasing after 0.5s resolves the scalable soul-flame area hit with a real Cataclysm soul sigil and empowers critical hits.
 */
public class UnburnedSoulModifier extends SingleLevelModifier implements GeneralInteractionModifierHook, MeleeHitModifierHook {
    private static final ResourceLocation CHARGING = TinkersCataclysm.id("unburned_soul_charging");
    private static final ResourceLocation CHARGE_START = TinkersCataclysm.id("unburned_soul_start");
    public static final String EMPOWERED_UNTIL = "tinkers_cataclysm:unburned_soul_until";
    public static final String EMPOWERED_POWER = "tinkers_cataclysm:unburned_soul_power";

    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand, InteractionSource source) {
        if (source != InteractionSource.RIGHT_CLICK) return InteractionResult.PASS;
        ModDataNBT data = tool.getPersistentData();
        data.putBoolean(CHARGING, true);
        data.putInt(CHARGE_START, player.tickCount);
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
