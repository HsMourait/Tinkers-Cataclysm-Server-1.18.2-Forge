package com.tinkerscataclysm.modifiers;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.BlockInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.impl.SingleLevelModifier;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.List;

/** 灵锻: right-clicking a block performs the Infernal Forge's earthquake with an expanded radius and its 80-tick cooldown. */
public class SoulForgingModifier extends SingleLevelModifier implements BlockInteractionModifierHook {
    private static final int COOLDOWN_TICKS = 80;
    /** Stage-one functional value; kept named so step-two balance can tune it independently of damage. */
    public static final double EFFECT_RADIUS = 6.0;

    @Override
    public InteractionResult afterBlockUse(IToolStackView tool, ModifierEntry modifier, UseOnContext context, InteractionSource source) {
        if (source != InteractionSource.RIGHT_CLICK || context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        ItemStack stack = context.getItemInHand();
        if (player.getCooldowns().isOnCooldown(stack.getItem())) return InteractionResult.PASS;

        if (!context.getLevel().isClientSide) {
            earthquake(player, context.getLevel());
        }
        player.getCooldowns().addCooldown(stack.getItem(), COOLDOWN_TICKS);
        player.swing(context.getHand());
        return InteractionResult.SUCCESS;
    }

    private static void earthquake(Player player, Level world) {
        if (!(world instanceof ServerLevel server)) return;
        boolean berserk = player.getHealth() <= player.getMaxHealth() * 0.5f;
        float damage = (float)player.getAttributeValue(Attributes.ATTACK_DAMAGE);

        server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.5f, 1.0f / (player.getRandom().nextFloat() * 0.4f + 0.8f));
        List<Entity> targets = world.getEntities(player, player.getBoundingBox().inflate(EFFECT_RADIUS),
                entity -> entity instanceof LivingEntity living && living.isAlive() && !player.isAlliedTo(living));
        for (Entity target : targets) {
            target.hurt(DamageSource.playerAttack(player), damage);
            // Exact Infernal Forge quake knock-up: horizontal velocity is cleared and Y velocity is doubled.
            target.setDeltaMovement(0.0, target.getDeltaMovement().y * 2.0, 0.0);
            if (berserk) {
                target.setSecondsOnFire(5);
            }
        }

        BlockState below = world.getBlockState(player.blockPosition().below());
        int ringPoints = 80;
        for (int i = 0; i < ringPoints; i++) {
            double angle = (i / (double)ringPoints) * Math.PI * 2.0;
            double x = player.getX() + EFFECT_RADIUS * Math.cos(angle);
            double y = player.getY() + 0.15;
            double z = player.getZ() + EFFECT_RADIUS * Math.sin(angle);
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), x, y, z, 1, 0.15, 0.15, 0.15, 0.0);
            if (berserk) {
                server.sendParticles(ParticleTypes.FLAME, x, y, z, 1, 0.15, 0.15, 0.15, 0.0);
            }
        }
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.BLOCK_INTERACT);
    }
}
