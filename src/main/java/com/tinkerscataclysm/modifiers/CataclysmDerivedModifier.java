package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.registry.Modifiers;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ModifierTraitHook;
import slimeknights.tconstruct.library.modifiers.impl.SingleLevelModifier;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.context.ToolRebuildContext;

/**
 * Base for the mod's original modifiers. Each one derives the Cataclysm trait during the tool rebuild. The original
 * raw modifier stays the only upgrade stored in the tool; the shared Cataclysm entry is derived and added at most once.
 * Void Erosion deliberately does not extend this class.
 *
 * Tinkers only records a modifier as seen after running its trait hook, and Cataclysm intentionally has no trait hook
 * (it grants no other traits). So Cataclysm itself never appears in the builder's seen set. Instead the sources
 * cooperate: the first source processed adds Cataclysm, and every later source sees that earlier source in the seen
 * set and skips. An explicitly present Cataclysm (for example the binding material trait) also suppresses derivation.
 */
public abstract class CataclysmDerivedModifier extends SingleLevelModifier implements ModifierTraitHook {
    @Override
    public void addTraits(ToolRebuildContext context, ModifierEntry modifier, ModifierTraitHook.TraitBuilder traitBuilder, boolean firstVisit) {
        if (!firstVisit || context.getModifiers().getLevel(Modifiers.CATACLYSM_ID) > 0) return;
        for (ModifierEntry entry : context.getModifiers().getModifiers()) {
            Modifier candidate = entry.getModifier();
            if (candidate != this && candidate instanceof CataclysmDerivedModifier && traitBuilder.hasSeenModifier(candidate)) {
                return;
            }
        }
        traitBuilder.addEntry(new ModifierEntry(Modifiers.CATACLYSM_ID, 1));
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.MODIFIER_TRAITS);
    }
}
