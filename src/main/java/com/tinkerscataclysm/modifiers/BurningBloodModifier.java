package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.config.TCConfig;
import com.tinkerscataclysm.compat.CataclysmCompat;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;
import slimeknights.tconstruct.library.tools.nbt.NamespacedNBT;

import javax.annotation.Nullable;

/** 燃烧之血: attacking a branded target heals 5 HP per Blazing Brand level, like Ignis. */
public class BurningBloodModifier extends CataclysmDerivedModifier implements MeleeHitModifierHook, ProjectileHitModifierHook {
    @Override
    public int getPriority() {
        return 150; // heal before same-hit brand traits add a stack
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target != null) {
            healFromBrand(context.getAttacker(), target);
        }
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, NamespacedNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target) {
        if (attacker != null && target != null) {
            healFromBrand(attacker, target);
        }
        return false;
    }

    private static void healFromBrand(LivingEntity attacker, LivingEntity target) {
        if (attacker.level.isClientSide || !attacker.isAlive()) return;
        int level = CataclysmCompat.brandLevel(target);
        if (level <= 0) return;
        float before = attacker.getHealth();
        attacker.heal((float)(TCConfig.BURNING_BLOOD_HEAL_PER_BRAND_LEVEL.get() * level));
        if (attacker.getHealth() > before && attacker.level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.HEART, attacker.getX(), attacker.getY() + attacker.getBbHeight() * 0.7, attacker.getZ(), 3, 0.25, 0.25, 0.25, 0.0);
        }
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.MELEE_HIT, TinkerHooks.PROJECTILE_HIT);
    }
}
