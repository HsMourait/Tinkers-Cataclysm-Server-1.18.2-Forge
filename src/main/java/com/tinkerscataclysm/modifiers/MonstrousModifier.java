package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.compat.CataclysmCompat;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.SingleLevelModifier;
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.List;

/** 骇人之恶: low-health Monstrous effect with a wider area and a deliberately weaker vanilla blast than the helm. */
public class MonstrousModifier extends SingleLevelModifier implements InventoryTickModifierHook {
    private static final String COOLDOWN_UNTIL = "tinkers_cataclysm:monstrous_cooldown_until";
    private static final int COOLDOWN_TICKS = 350;
    /** Stage-one functional values. Kept separate from the explosion power so step-two balance can tune them independently. */
    public static final double EFFECT_RADIUS = 6.0;
    public static final float EXPLOSION_POWER = 1.0f;
    private static final double FORWARD_OFFSET = 0.75;

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level world, LivingEntity holder, int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (!isCorrectSlot || world.isClientSide || !(holder instanceof Player player)) return;
        long now = world.getGameTime();
        if (player.getPersistentData().getLong(COOLDOWN_UNTIL) > now) return;
        if (player.getHealth() > player.getMaxHealth() * 0.5f) return;

        List<Entity> targets = world.getEntities(player, player.getBoundingBox().inflate(EFFECT_RADIUS),
                entity -> entity instanceof LivingEntity living && living != player && living.isAlive() && !player.isAlliedTo(living));
        float damage = (float)player.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.5f;
        for (Entity target : targets) {
            LivingEntity living = (LivingEntity)target;
            living.hurt(DamageSource.playerAttack(player), damage);
            double dx = living.getX() - player.getX();
            double dz = living.getZ() - player.getZ();
            double distanceSq = Math.max(dx * dx + dz * dz, 0.001);
            living.push(dx / distanceSq * 1.5, 0.15, dz / distanceSq * 1.5);
        }

        double facingX = Math.cos(Math.toRadians(player.getYRot())) * FORWARD_OFFSET;
        double facingZ = Math.sin(Math.toRadians(player.getYRot())) * FORWARD_OFFSET;
        // The visual/vanilla blast is deliberately weaker than the Monstrous Helm, while the explicit damage and
        // knockback above cover the larger EFFECT_RADIUS.
        world.explode(player, player.getX() + facingX, player.getEyeY(), player.getZ() + facingZ, EXPLOSION_POWER, Explosion.BlockInteraction.NONE);
        CataclysmCompat.applyMonstrous(player, 200);
        player.getPersistentData().putLong(COOLDOWN_UNTIL, now + COOLDOWN_TICKS);
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.INVENTORY_TICK);
    }
}
