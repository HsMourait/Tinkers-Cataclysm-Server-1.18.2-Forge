package com.tinkerscataclysm.modifiers;

import com.tinkerscataclysm.config.TCConfig;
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
import slimeknights.tconstruct.library.modifiers.util.ModifierHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.List;

/** 骇人之恶: low-health Monstrous effect with a wider area and a deliberately weaker vanilla blast than the helm. */
public class MonstrousModifier extends CataclysmDerivedModifier implements InventoryTickModifierHook {
    private static final String COOLDOWN_UNTIL = "tinkers_cataclysm:monstrous_cooldown_until";

    /** Current radius in blocks (config-backed, exposed for hooks and the self-test). */
    public static double effectRadius() {
        return TCConfig.MONSTROUS_EFFECT_RADIUS.get();
    }

    /** Current vanilla explosion strength (config-backed). */
    public static float explosionPower() {
        return TCConfig.MONSTROUS_EXPLOSION_POWER.get().floatValue();
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level world, LivingEntity holder, int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (!isCorrectSlot || world.isClientSide || !(holder instanceof Player player)) return;
        long now = world.getGameTime();
        if (player.getPersistentData().getLong(COOLDOWN_UNTIL) > now) return;
        if (player.getHealth() > player.getMaxHealth() * TCConfig.MONSTROUS_HEALTH_THRESHOLD.get()) return;

        List<Entity> targets = world.getEntities(player, player.getBoundingBox().inflate(effectRadius()),
                entity -> entity instanceof LivingEntity living && living != player && living.isAlive() && !player.isAlliedTo(living));
        float damage = (float)player.getAttributeValue(Attributes.ATTACK_DAMAGE) * TCConfig.MONSTROUS_DAMAGE_MULTIPLIER.get().floatValue();
        for (Entity target : targets) {
            LivingEntity living = (LivingEntity)target;
            living.hurt(DamageSource.playerAttack(player), damage);
            double dx = living.getX() - player.getX();
            double dz = living.getZ() - player.getZ();
            double distanceSq = Math.max(dx * dx + dz * dz, 0.001);
            double push = TCConfig.MONSTROUS_KNOCKBACK_HORIZONTAL.get();
            living.push(dx / distanceSq * push, TCConfig.MONSTROUS_KNOCKBACK_VERTICAL.get(), dz / distanceSq * push);
        }

        double forward = TCConfig.MONSTROUS_FORWARD_OFFSET.get();
        double facingX = Math.cos(Math.toRadians(player.getYRot())) * forward;
        double facingZ = Math.sin(Math.toRadians(player.getYRot())) * forward;
        // The visual/vanilla blast is deliberately weaker than the Monstrous Helm, while the explicit damage and
        // knockback above cover the larger effect radius.
        world.explode(player, player.getX() + facingX, player.getEyeY(), player.getZ() + facingZ, explosionPower(), Explosion.BlockInteraction.NONE);
        CataclysmCompat.applyMonstrous(player, TCConfig.MONSTROUS_EFFECT_DURATION_TICKS.get());
        player.getPersistentData().putLong(COOLDOWN_UNTIL, now + TCConfig.MONSTROUS_COOLDOWN_TICKS.get());
    }

    @Override
    protected void registerHooks(ModifierHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, TinkerHooks.INVENTORY_TICK);
    }
}
