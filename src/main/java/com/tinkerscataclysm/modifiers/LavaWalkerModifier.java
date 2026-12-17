package com.tinkerscataclysm.modifiers;

import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.SingleLevelModifier;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/** 熔岩行者: the wearer floats at the lava surface and can walk on it; sneaking lets them sink normally. */
public class LavaWalkerModifier extends SingleLevelModifier implements InventoryTickModifierHook {
    private static final String ENABLED_MARKER = "tinkers_cataclysm:lava_walker_active";

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level world, LivingEntity holder, int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (!isCorrectSlot || !(holder instanceof Player player)) return;
        if (player.isSpectator() || player.isShiftKeyDown() || player.isFallFlying()) return;
        if (player.getAbilities().flying || player.isNoGravity()) return;

        double lavaHeight = player.getFluidHeight(FluidTags.LAVA);
        if (lavaHeight <= 0.0) return;

        Vec3 motion = player.getDeltaMovement();
        if (lavaHeight <= 0.5) {
            // Keep the feet on the lava surface. Positive vertical motion (jumping) is left untouched.
            if (motion.y < 0.0) {
                player.setDeltaMovement(motion.x, 0.0, motion.z);
            }
            player.setOnGround(true);
            player.fallDistance = 0.0f;
        } else if (motion.y < 0.08) {
            // If already submerged, gently rise back to the surface.
            player.setDeltaMovement(motion.x, Math.min(0.16, motion.y + 0.08), motion.z);
        }
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.INVENTORY_TICK);
    }
}
