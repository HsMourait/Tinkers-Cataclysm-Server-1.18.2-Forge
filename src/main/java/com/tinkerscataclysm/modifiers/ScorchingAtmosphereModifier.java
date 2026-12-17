package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.TinkersCataclysm;
import com.tinkerscataclysm.registry.Modifiers;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.ElytraFlightModifierHook;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.context.ToolRebuildContext;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.item.ModifiableArmorItem;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** 灼伤大气: grants elytra flight; Tinkers' leggings-interact key toggles the ability for the wearer. */
public class ScorchingAtmosphereModifier extends CataclysmDerivedModifier implements ElytraFlightModifierHook {
    // Stored on the chestplate rather than the player so the state travels with the armor and, more importantly, is
    // synchronized as part of the item stack. The client-side canElytraFly check can then see a disabled wing immediately.
    private static final ResourceLocation DISABLED_TAG = TinkersCataclysm.id("scorching_atmosphere_disabled");
    /** Marks creative mayfly temporarily handed back so the worn elytra gets the jump key instead of double-jump flight. */
    private static final String CREATIVE_FLIGHT_SUPPRESSED = "tinkers_cataclysm:scorching_suppressed_creative_flight";

    @Override
    public void addVolatileData(ToolRebuildContext context, int level, ModDataNBT volatileData) {
        // Tinkers' ModifiableArmorItem.canElytraFly checks this volatile data flag on both sides. Rebuilding the tool
        // when the key is toggled keeps this flag (and therefore the vanilla client prediction) in sync.
        if (!context.getPersistentData().getBoolean(DISABLED_TAG)) {
            volatileData.putBoolean(ModifiableArmorItem.ELYTRA, true);
        }
    }

    @Override
    public boolean elytraFlightTick(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int flightTicks) {
        // Tinkers interprets true as "stop flight". The persistent value is part of the armor stack, so both logical
        // sides make the same decision; a disabled wing also loses its volatile ELYTRA flag during rebuildStats().
        return !isEnabled(tool);
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.ELYTRA_FLIGHT);
    }

    public static boolean isEnabled(IToolStackView tool) {
        return !tool.getPersistentData().getBoolean(DISABLED_TAG);
    }

    /**
     * True when the chestplate's upgrade list carries the data-driven wing-flag carrier. Tinkers rebuilds
     * tic_volatile_data on the client whenever an ItemStack is received from the server (ItemStack.setTag calls
     * verifyTagAfterLoad). The server-only static modifier does not exist on that client, so its addVolatileData
     * never runs there. tconstruct:volatile_flag on this data-driven modifier reconstructs the ELYTRA flag during the
     * client rebuild, and removing it is what makes the toggle-off state visible to the client's canElytraFly check.
     */
    public static boolean hasWingFlag(IToolStackView tool) {
        return tool.getUpgrades().getLevel(Modifiers.SCORCHING_ATMOSPHERE_WINGS_ID) > 0;
    }

    /** Adds or removes the data-driven wing flag carrier. ToolStack already rebuilds stats when it is applied. */
    private static void setWingFlag(ToolStack tool, boolean enabled) {
        boolean has = hasWingFlag(tool);
        if (enabled && !has) {
            tool.addModifier(Modifiers.SCORCHING_ATMOSPHERE_WINGS_ID, 1);
        } else if (!enabled && has) {
            tool.removeModifier(Modifiers.SCORCHING_ATMOSPHERE_WINGS_ID, 1);
        }
    }

    /**
     * Repairs the client-visible wing flag for chestplates built before the flag existed (0.2.11 and earlier) and
     * drops a stale carrier left behind by an interrupted toggle. Cheap enough for the per-player server tick: it only
     * rebuilds the stack when the flag is out of sync with the persistent enabled state.
     */
    public static void reconcile(ServerPlayer player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (ModifierUtil.getModifierLevel(chest, Modifiers.SCORCHING_ATMOSPHERE_ID) <= 0) return;
        ToolStack tool = ToolStack.from(chest);
        boolean enabled = isEnabled(tool);
        if (hasWingFlag(tool) == enabled) return;
        setWingFlag(tool, enabled);
        tool.rebuildStats();
        ItemStack rebuiltChest = tool.updateStack(chest);
        player.setItemSlot(EquipmentSlot.CHEST, rebuiltChest);
        if (player.connection != null) player.inventoryMenu.sendAllDataToRemote();
        if (player.containerMenu != player.inventoryMenu) player.containerMenu.broadcastChanges();
    }

    /** Reads the toggle from the currently worn chestplate. Missing or non-modifiable chestplates read as enabled. */
    public static boolean isEnabled(LivingEntity entity) {
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        if (ModifierUtil.getModifierLevel(chest, Modifiers.SCORCHING_ATMOSPHERE_ID) <= 0) return true;
        return isEnabled(ToolStack.from(chest));
    }

    /**
     * Creative mode gives jump to double-tap flight before elytra, which is why the wing only worked immediately after
     * joining before the ability packet arrived. While an enabled Scorching chestplate is worn, temporarily remove only
     * creative mayfly/flying so the ordinary jump key can open the elytra. Disabling or removing it restores mayfly.
     * Survival and other flight sources are untouched.
     */
    public static void syncCreativeFlight(ServerPlayer player) {
        boolean suppress = player.isCreative() && isWornWingEnabled(player);
        boolean suppressed = player.getPersistentData().getBoolean(CREATIVE_FLIGHT_SUPPRESSED);
        if (suppress) {
            if (!suppressed) player.getPersistentData().putBoolean(CREATIVE_FLIGHT_SUPPRESSED, true);
            if (player.getAbilities().mayfly || player.getAbilities().flying) {
                player.getAbilities().mayfly = false;
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        } else if (suppressed) {
            player.getPersistentData().remove(CREATIVE_FLIGHT_SUPPRESSED);
            if (player.isCreative()) {
                player.getAbilities().mayfly = true;
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        }
    }

    private static boolean isWornWingEnabled(ServerPlayer player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (ModifierUtil.getModifierLevel(chest, Modifiers.SCORCHING_ATMOSPHERE_ID) <= 0) return false;
        ToolStack tool = ToolStack.from(chest);
        return !tool.isBroken() && isEnabled(tool);
    }

    /** Called on the server when Tinkers handles a fresh press of its leggings-interact key (see InteractionHandlerMixin). */
    public static void toggle(ServerPlayer player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (ModifierUtil.getModifierLevel(chest, Modifiers.SCORCHING_ATMOSPHERE_ID) <= 0) return;
        ToolStack tool = ToolStack.from(chest);
        boolean enabled = !isEnabled(tool);
        tool.getPersistentData().putBoolean(DISABLED_TAG, !enabled);
        setWingFlag(tool, enabled);
        // Re-run the normal Tinkers rebuild: it derives tic_volatile_data from persistent data, so ELYTRA is added or
        // removed in exactly the same field ModifiableArmorItem.canElytraFly reads on the client.
        tool.rebuildStats();
        ItemStack rebuiltChest = tool.updateStack(chest);
        player.setItemSlot(EquipmentSlot.CHEST, rebuiltChest);
        // Rebuilding replaces the volatile-data compound. Send the complete inventory snapshot (normally a click-event
        // broadcast misses nothing, but the full snapshot also covers an open container) so the owner's local
        // canElytraFly predicate switches on the exact same tick as the server-side state.
        if (player.connection != null) player.inventoryMenu.sendAllDataToRemote();
        if (player.containerMenu != player.inventoryMenu) {
            player.containerMenu.broadcastChanges();
        }
        syncCreativeFlight(player);
        player.displayClientMessage(new TranslatableComponent(
                enabled ? "message.tinkers_cataclysm.scorching_atmosphere.enabled" : "message.tinkers_cataclysm.scorching_atmosphere.disabled"
        ), true);
        player.playNotifySound(SoundEvents.UI_BUTTON_CLICK, SoundSource.PLAYERS, 1.0f, enabled ? 1.2f : 0.8f);
    }
}
