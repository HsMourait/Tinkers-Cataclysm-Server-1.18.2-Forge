package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.config.TCConfig;
import com.tinkerscataclysm.registry.Modifiers;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** 熔岩行者: the wearer walks on a temporary melting-netherrack shelf over lava; sneaking lets them sink normally. */
public class LavaWalkerModifier extends CataclysmDerivedModifier implements InventoryTickModifierHook {
    /** The modifier is a boots ability. Checking the actual feet stack also neutralizes modifiers moved there by old data. */
    public static boolean isWearing(Player player) {
        ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
        return ModifierUtil.getModifierLevel(boots, Modifiers.LAVA_WALKER_ID) > 0 && !ToolStack.from(boots).isBroken();
    }

    /** Same conditions on both logical sides: not sneaking/spectating/flying and no gravity override. */
    public static boolean isActive(Player player) {
        return isWearing(player) && !player.isSpectator() && !player.isShiftKeyDown() && !player.isFallFlying()
                && !player.getAbilities().flying && !player.isNoGravity() && !player.isPassenger();
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level world, LivingEntity holder, int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (!isCorrectSlot || !(holder instanceof Player player) || holder.getItemBySlot(EquipmentSlot.FEET) != stack) return;
        if (!isActive(player)) return;

        double lavaHeight = player.getFluidHeight(FluidTags.LAVA);
        if (lavaHeight <= 0.0) return;

        Vec3 motion = player.getDeltaMovement();
        if (lavaHeight <= TCConfig.LAVA_WALKER_BUOYANCY_DEPTH.get()) {
            // Safety net for the moment the shelf is still forming or melting under the wearer. The real walking
            // surface is the melting netherrack that LavaWalkerManager places into the feet layer; we only stop a
            // downward slide into the fluid here. Positive vertical motion (jumping) is left untouched.
            if (motion.y < 0.0) {
                player.setDeltaMovement(motion.x, 0.0, motion.z);
            }
            player.setOnGround(true);
            player.fallDistance = 0.0f;
        } else if (motion.y < TCConfig.LAVA_WALKER_RISE_THRESHOLD.get()) {
            // If already submerged, gently rise back to the surface.
            player.setDeltaMovement(motion.x, Math.min(TCConfig.LAVA_WALKER_MAX_RISE_PER_TICK.get(), motion.y + TCConfig.LAVA_WALKER_RISE_STEP.get()), motion.z);
        }
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.INVENTORY_TICK);
    }
}
