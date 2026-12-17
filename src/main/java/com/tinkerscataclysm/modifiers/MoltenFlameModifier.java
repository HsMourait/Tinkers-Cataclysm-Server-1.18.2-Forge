package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.registry.Modifiers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import slimeknights.tconstruct.library.modifiers.impl.SingleLevelModifier;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/** 熔铸火焰 I: marker on armor; CombatEvents totals levels across all four worn pieces. */
public class MoltenFlameModifier extends SingleLevelModifier {
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    public static int getTotalLevel(LivingEntity entity) {
        int total = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            total += ModifierUtil.getModifierLevel(entity.getItemBySlot(slot), Modifiers.MOLTEN_FLAME_ID);
        }
        return total;
    }
}
