package com.tinkerscataclysm.modifiers;

import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/** 虚空侵蚀: each level adds bonus melee damage equal to 3% of the hit's original base damage (max 5 levels). */
public class VoidErosionModifier extends Modifier implements MeleeDamageModifierHook {
    public static final float BONUS_PER_LEVEL = 0.03f;

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage) {
        return damage + baseDamage * BONUS_PER_LEVEL * modifier.getLevel();
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.MELEE_DAMAGE);
    }
}
