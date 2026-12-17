package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.compat.CataclysmCompat;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.DamageDealtModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.SingleLevelModifier;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/** 熔岩明视（服务端版）: attacks brand the target on a 10 second cooldown. The client-only lava fog effect is intentionally omitted. */
public class LavaSightModifier extends SingleLevelModifier implements DamageDealtModifierHook {
    private static final String COOLDOWN_UNTIL = "tinkers_cataclysm:lava_sight_cooldown_until";
    private static final long COOLDOWN_TICKS = 10L * 20L;

    @Override
    public void onDamageDealt(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, LivingEntity target, DamageSource source, float amount, boolean isDirectDamage) {
        if (slotType != EquipmentSlot.HEAD || target.level.isClientSide || target == context.getEntity()) return;
        LivingEntity wearer = context.getEntity();
        long now = wearer.level.getGameTime();
        if (wearer.getPersistentData().getLong(COOLDOWN_UNTIL) > now) return;
        if (CataclysmCompat.addBrandStack(target, 15 * 20, 5)) {
            wearer.getPersistentData().putLong(COOLDOWN_UNTIL, now + COOLDOWN_TICKS);
        }
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.DAMAGE_DEALT);
    }
}
