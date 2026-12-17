package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.config.TCConfig;
import com.tinkerscataclysm.compat.CataclysmCompat;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.DamageTakenModifierHook;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/** 火环: attackers are set on fire; 20% of hits add one Blazing Brand stack. */
public class FireRingModifier extends CataclysmDerivedModifier implements DamageTakenModifierHook {
    @Override
    public void onDamageTaken(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, DamageSource source, float amount, boolean isDirectDamage) {
        if (slotType != EquipmentSlot.LEGS) return;
        LivingEntity wearer = context.getEntity();
        if (wearer.level.isClientSide) return;
        Entity sourceEntity = source.getEntity();
        if (!(sourceEntity instanceof LivingEntity attacker) || attacker == wearer || !attacker.isAlive()) return;
        if (!attacker.isOnFire()) {
            attacker.setSecondsOnFire(TCConfig.FIRE_RING_FIRE_SECONDS.get());
        }
        if (wearer.getRandom().nextFloat() < TCConfig.FIRE_RING_BRAND_CHANCE.get()) {
            CataclysmCompat.addBrandStack(attacker, TCConfig.FIRE_RING_BRAND_TICKS.get(), TCConfig.FIRE_RING_BRAND_MAX_STACKS.get());
        }
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.DAMAGE_TAKEN);
    }
}
