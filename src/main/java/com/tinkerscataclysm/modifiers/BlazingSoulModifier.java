package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.TinkersCataclysm;
import com.tinkerscataclysm.compat.CataclysmCompat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.SingleLevelModifier;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;
import slimeknights.tconstruct.library.tools.nbt.NamespacedNBT;

import javax.annotation.Nullable;

/** 炽魂: critical melee hits and fully drawn bow hits add one Blazing Brand stack for 15 seconds (max 5). */
public class BlazingSoulModifier extends SingleLevelModifier implements MeleeHitModifierHook, ProjectileLaunchModifierHook, ProjectileHitModifierHook {
    private static final ResourceLocation FULL_DRAW = TinkersCataclysm.id("blazing_soul_full_draw");
    private static final int BRAND_TICKS = 15 * 20;
    private static final int MAX_STACKS = 5;

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (context.isCritical() && target != null) {
            CataclysmCompat.addBrandStack(target, BRAND_TICKS, MAX_STACKS);
        }
    }

    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, NamespacedNBT persistentData, boolean primary) {
        // Tinkers sets the crit arrow flag only when a bow was drawn to full charge.
        if (arrow != null && arrow.isCritArrow()) {
            persistentData.putBoolean(FULL_DRAW, true);
        }
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, NamespacedNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target) {
        if (target != null && persistentData.getBoolean(FULL_DRAW)) {
            CataclysmCompat.addBrandStack(target, BRAND_TICKS, MAX_STACKS);
        }
        return false;
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.MELEE_HIT, TinkerHooks.PROJECTILE_LAUNCH, TinkerHooks.PROJECTILE_HIT);
    }
}
