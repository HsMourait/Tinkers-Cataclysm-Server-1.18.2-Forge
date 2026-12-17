package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.config.TCConfig;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/** 虚空侵蚀: each level adds bonus melee damage equal to 3% of the hit's original base damage (max 5 levels). */
public class VoidErosionModifier extends Modifier implements MeleeDamageModifierHook {
    /** Current bonus fraction per level for hooks and the self-test. */
    public static float bonusPerLevel() {
        return TCConfig.VOID_EROSION_BONUS_PER_LEVEL.get().floatValue();
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage) {
        return damage + baseDamage * bonusPerLevel() * modifier.getLevel();
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.MELEE_DAMAGE);
    }
}
