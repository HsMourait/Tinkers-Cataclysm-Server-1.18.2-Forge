package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.registry.Modifiers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.ElytraFlightModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.SingleLevelModifier;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.context.ToolRebuildContext;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.item.ModifiableArmorItem;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;

/** 灼伤大气: grants elytra flight; Tinkers' leggings-interact key toggles the ability for the wearer. */
public class ScorchingAtmosphereModifier extends SingleLevelModifier implements ElytraFlightModifierHook {
    private static final String ENABLED_TAG = "tinkers_cataclysm:scorching_atmosphere_enabled";

    @Override
    public void addVolatileData(ToolRebuildContext context, int level, ModDataNBT volatileData) {
        // Tinkers' ModifiableArmorItem.canElytraFly checks this volatile data flag on both sides.
        // The flag is in the rebuilt tool NBT, so vanilla/Tinkers clients can start elytra flight too.
        volatileData.putBoolean(ModifiableArmorItem.ELYTRA, true);
    }

    @Override
    public boolean elytraFlightTick(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int flightTicks) {
        // The server is authoritative for the toggle; no custom client code or packet is needed.
        // Returning true asks Tinkers/Forge to stop flight.
        return !entity.level.isClientSide && !isEnabled(entity);
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.ELYTRA_FLIGHT);
    }

    public static boolean isEnabled(LivingEntity entity) {
        CompoundTag data = entity.getPersistentData();
        return !data.contains(ENABLED_TAG) || data.getBoolean(ENABLED_TAG);
    }

    /** Called on the server when Tinkers handles a fresh press of its leggings-interact key (see InteractionHandlerMixin). */
    public static void toggle(ServerPlayer player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (ModifierUtil.getModifierLevel(chest, Modifiers.SCORCHING_ATMOSPHERE_ID) <= 0) return;
        boolean enabled = !isEnabled(player);
        player.getPersistentData().putBoolean(ENABLED_TAG, enabled);
        player.displayClientMessage(new TranslatableComponent(
                enabled ? "message.tinkers_cataclysm.scorching_atmosphere.enabled" : "message.tinkers_cataclysm.scorching_atmosphere.disabled"
        ), true);
        player.playNotifySound(SoundEvents.UI_BUTTON_CLICK, SoundSource.PLAYERS, 1.0f, enabled ? 1.2f : 0.8f);
    }
}
