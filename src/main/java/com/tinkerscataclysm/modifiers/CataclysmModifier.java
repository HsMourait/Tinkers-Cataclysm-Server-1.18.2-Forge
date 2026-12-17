package com.tinkerscataclysm.modifiers;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tiers;
import slimeknights.tconstruct.library.modifiers.impl.SingleLevelModifier;
import slimeknights.tconstruct.library.modifiers.modules.behavior.ReduceToolDamageModule;
import slimeknights.tconstruct.library.modifiers.modules.build.RarityModule;
import slimeknights.tconstruct.library.modifiers.modules.build.SetStatModule;
import slimeknights.tconstruct.library.modifiers.modules.build.StatBoostModule;
import slimeknights.tconstruct.library.modifiers.modules.build.VolatileFlagModule;
import slimeknights.tconstruct.library.modifiers.modules.display.DurabilityBarColorModule;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

/**
 * 灾变: directly provides all effects of Tinkers' Netherite upgrade and Unbreakable ability without granting either
 * modifier. The native build modules reproduce Netherite's stat boosts, harvest tier and indestructible-item flag, as
 * well as Unbreakable's white durability bar and 100% tool-damage reduction. Its effective modifier list stays just
 * Cataclysm (plus whatever raw modifiers the tool already has).
 */
public class CataclysmModifier extends SingleLevelModifier {
    private static final ResourceLocation INDESTRUCTIBLE = new ResourceLocation("tconstruct", "indestructible");

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        // Effects of tconstruct:netherite, using the same native modules as its data definition.
        hookBuilder.addModule(new RarityModule(Rarity.RARE));
        hookBuilder.addModule(new VolatileFlagModule(INDESTRUCTIBLE));
        hookBuilder.addModule(StatBoostModule.multiplyBase(ToolStats.DURABILITY).flat(0.20f));
        hookBuilder.addModule(StatBoostModule.add(ToolStats.ARMOR_TOUGHNESS).flat(1.0f));
        hookBuilder.addModule(StatBoostModule.add(ToolStats.KNOCKBACK_RESISTANCE).flat(0.05f));
        hookBuilder.addModule(StatBoostModule.multiplyBase(ToolStats.ATTACK_DAMAGE).flat(0.20f));
        hookBuilder.addModule(StatBoostModule.multiplyBase(ToolStats.MINING_SPEED).flat(0.25f));
        hookBuilder.addModule(SetStatModule.set(ToolStats.HARVEST_TIER).value(Tiers.NETHERITE));
        hookBuilder.addModule(StatBoostModule.multiplyBase(ToolStats.VELOCITY).flat(0.10f));
        // Effects of tconstruct:unbreakable, again using Tinkers' own modules rather than deriving that trait.
        hookBuilder.addModule(new DurabilityBarColorModule(0xFFFFFF));
        hookBuilder.addModule(ReduceToolDamageModule.builder().flat(1.0f));
    }
}
