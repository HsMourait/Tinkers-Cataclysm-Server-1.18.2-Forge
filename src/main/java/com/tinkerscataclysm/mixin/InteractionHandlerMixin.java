package com.tinkerscataclysm.mixin;

import com.tinkerscataclysm.modifiers.ScorchingAtmosphereModifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.tools.logic.InteractionHandler;

/**
 * Server-side bridge for the Scorching Atmosphere toggle.
 *
 * Tinkers' own client sends a TinkerControlPacket for its leggings-interact key when wearing Tinkers
 * leggings. Its server handler calls {@link InteractionHandler#startArmorInteract}. We observe that call
 * on the logical server, where a normal ServerPlayer is present, and toggle the Scorching Atmosphere
 * state on the chestplate if it has that modifier. No channel, client class, or keybinding is added.
 */
@Mixin(value = InteractionHandler.class, remap = false)
public abstract class InteractionHandlerMixin {
    private InteractionHandlerMixin() {}

    @Inject(method = "startArmorInteract", at = @At("HEAD"))
    private static void tinkersCataclysm$toggleScorchingAtmosphere(Player player, EquipmentSlot slotType, TooltipKey modifierKey, CallbackInfoReturnable<Boolean> callback) {
        if (slotType == EquipmentSlot.LEGS && player instanceof ServerPlayer serverPlayer) {
            ScorchingAtmosphereModifier.toggle(serverPlayer);
        }
    }
}
