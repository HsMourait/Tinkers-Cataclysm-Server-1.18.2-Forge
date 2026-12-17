package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.compat.CataclysmCompat;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.DamageTakenModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.SingleLevelModifier;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/** 火环: attackers are set on fire; 20% of hits add one Blazing Brand stack. */
public class FireRingModifier extends SingleLevelModifier implements DamageTakenModifierHook {
    private static final float BRAND_CHANCE = 0.20f;

    @Override
    public void onDamageTaken(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, DamageSource source, float amount, boolean isDirectDamage) {
        if (slotType != EquipmentSlot.LEGS) return;
        LivingEntity wearer = context.getEntity();
        if (wearer.level.isClientSide) return;
        Entity sourceEntity = source.getEntity();
        if (!(sourceEntity instanceof LivingEntity attacker) || attacker == wearer || !attacker.isAlive()) return;
        if (!attacker.isOnFire()) {
            attacker.setSecondsOnFire(5);
        }
        if (wearer.getRandom().nextFloat() < BRAND_CHANCE) {
            CataclysmCompat.addBrandStack(attacker, 15 * 20, 5);
        }
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.DAMAGE_TAKEN);
    }
}
