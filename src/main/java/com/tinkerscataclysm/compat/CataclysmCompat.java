package com.tinkerscataclysm.compat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;

/** All Cataclysm references are resolved by registry name so no Cataclysm internals are linked at runtime. */
public final class CataclysmCompat {
    private static final ResourceLocation BLAZING_BRAND_ID = new ResourceLocation("cataclysm", "blazing_brand");
    private static final ResourceLocation MONSTROUS_ID = new ResourceLocation("cataclysm", "monstrous");

    private CataclysmCompat() {}

    @Nullable
    public static MobEffect blazingBrand() {
        return ForgeRegistries.MOB_EFFECTS.getValue(BLAZING_BRAND_ID);
    }

    @Nullable
    public static MobEffect monstrous() {
        return ForgeRegistries.MOB_EFFECTS.getValue(MONSTROUS_ID);
    }

    /** Returns the visible stack count (1-5+) of Blazing Brand, or zero when absent. */
    public static int brandLevel(LivingEntity target) {
        MobEffect effect = blazingBrand();
        if (effect == null) return 0;
        MobEffectInstance instance = target.getEffect(effect);
        return instance == null ? 0 : instance.getAmplifier() + 1;
    }

    /**
     * Adds one Blazing Brand stack and refreshes its duration. The vanilla Cataclysm effect stores stack count
     * as amplifier + 1, so five stacks correspond to amplifier four.
     *
     * @return true when the effect exists and was applied
     */
    public static boolean addBrandStack(LivingEntity target, int durationTicks, int maxStacks) {
        MobEffect effect = blazingBrand();
        if (effect == null) return false;
        MobEffectInstance existing = target.getEffect(effect);
        int amplifier = existing == null ? 0 : Math.min(existing.getAmplifier() + 1, maxStacks - 1);
        if (existing != null && existing.getAmplifier() > maxStacks - 1) {
            amplifier = existing.getAmplifier();
        }
        int duration = durationTicks;
        if (existing != null) {
            duration = Math.max(duration, existing.getDuration());
        }
        target.removeEffectNoUpdate(effect);
        target.addEffect(new MobEffectInstance(effect, duration, amplifier, false, false, true));
        return true;
    }

    public static void applyMonstrous(LivingEntity target, int durationTicks) {
        MobEffect effect = monstrous();
        if (effect != null) {
            target.addEffect(new MobEffectInstance(effect, durationTicks, 0, false, true));
        }
    }
}
