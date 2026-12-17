package com.tinkerscataclysm.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * All gameplay-tuning numbers of Tinkers' Cataclysm in one Forge common config.
 * <p>
 * The generated file is {@code config/tinkers_cataclysm-common.toml} on the server. Edit it and restart the server;
 * the default values reproduce the 0.2.13 numbers. These values are only read on the logical server (the mod is
 * server-only), so a client does not need the config file.
 */
public final class TCConfig {
    public static final ForgeConfigSpec SPEC;

    // 炽魂 Blazing Soul
    public static final ForgeConfigSpec.IntValue BLAZING_SOUL_BRAND_TICKS;
    public static final ForgeConfigSpec.IntValue BLAZING_SOUL_MAX_STACKS;
    // 狂躁 Mania
    public static final ForgeConfigSpec.DoubleValue MANIA_LOW_HEALTH_THRESHOLD;
    public static final ForgeConfigSpec.DoubleValue MANIA_MID_HEALTH_THRESHOLD;
    public static final ForgeConfigSpec.IntValue MANIA_LOW_HEALTH_BONUS;
    public static final ForgeConfigSpec.IntValue MANIA_MID_HEALTH_BONUS;
    // 燃烧之血 Burning Blood
    public static final ForgeConfigSpec.DoubleValue BURNING_BLOOD_HEAL_PER_BRAND_LEVEL;
    // 熔岩明视 Lava Sight
    public static final ForgeConfigSpec.IntValue LAVA_SIGHT_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue LAVA_SIGHT_BRAND_TICKS;
    public static final ForgeConfigSpec.IntValue LAVA_SIGHT_BRAND_MAX_STACKS;
    // 火环 Fire Ring
    public static final ForgeConfigSpec.DoubleValue FIRE_RING_BRAND_CHANCE;
    public static final ForgeConfigSpec.IntValue FIRE_RING_FIRE_SECONDS;
    public static final ForgeConfigSpec.IntValue FIRE_RING_BRAND_TICKS;
    public static final ForgeConfigSpec.IntValue FIRE_RING_BRAND_MAX_STACKS;
    // 熔铸火焰 Molten Flame
    public static final ForgeConfigSpec.IntValue MOLTEN_FLAME_WINDOW_TICKS_PER_LEVEL;
    // 骇人之恶 Monstrous
    public static final ForgeConfigSpec.IntValue MONSTROUS_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue MONSTROUS_EFFECT_RADIUS;
    public static final ForgeConfigSpec.DoubleValue MONSTROUS_EXPLOSION_POWER;
    public static final ForgeConfigSpec.DoubleValue MONSTROUS_FORWARD_OFFSET;
    public static final ForgeConfigSpec.DoubleValue MONSTROUS_HEALTH_THRESHOLD;
    public static final ForgeConfigSpec.DoubleValue MONSTROUS_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MONSTROUS_KNOCKBACK_HORIZONTAL;
    public static final ForgeConfigSpec.DoubleValue MONSTROUS_KNOCKBACK_VERTICAL;
    public static final ForgeConfigSpec.IntValue MONSTROUS_EFFECT_DURATION_TICKS;
    // 灵锻 Soul Forging
    public static final ForgeConfigSpec.IntValue SOUL_FORGING_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue SOUL_FORGING_EFFECT_RADIUS;
    public static final ForgeConfigSpec.DoubleValue SOUL_FORGING_HEALTH_THRESHOLD;
    public static final ForgeConfigSpec.DoubleValue SOUL_FORGING_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue SOUL_FORGING_FIRE_SECONDS;
    public static final ForgeConfigSpec.DoubleValue SOUL_FORGING_KNOCKUP_MULTIPLIER;
    // 虚空侵蚀 Void Erosion
    public static final ForgeConfigSpec.DoubleValue VOID_EROSION_BONUS_PER_LEVEL;
    // 熔岩行者 Lava Walker
    public static final ForgeConfigSpec.IntValue LAVA_WALKER_TRANSFORM_RADIUS;
    public static final ForgeConfigSpec.IntValue LAVA_WALKER_MELT_DELAY_MIN_TICKS;
    public static final ForgeConfigSpec.IntValue LAVA_WALKER_MELT_DELAY_MAX_TICKS;
    public static final ForgeConfigSpec.DoubleValue LAVA_WALKER_BUOYANCY_DEPTH;
    public static final ForgeConfigSpec.DoubleValue LAVA_WALKER_RISE_THRESHOLD;
    public static final ForgeConfigSpec.DoubleValue LAVA_WALKER_RISE_STEP;
    public static final ForgeConfigSpec.DoubleValue LAVA_WALKER_MAX_RISE_PER_TICK;
    // 未焚之魂 Unburned Soul
    public static final ForgeConfigSpec.IntValue UNBURNED_SOUL_MIN_CHARGE_TICKS;
    public static final ForgeConfigSpec.IntValue UNBURNED_SOUL_MAX_CHARGE_TICKS;
    public static final ForgeConfigSpec.DoubleValue UNBURNED_SOUL_SIGIL_MIN_RADIUS;
    public static final ForgeConfigSpec.DoubleValue UNBURNED_SOUL_SIGIL_MAX_RADIUS;
    public static final ForgeConfigSpec.DoubleValue UNBURNED_SOUL_EXPLOSION_RADIUS_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue UNBURNED_SOUL_SIGIL_Y_OFFSET;
    public static final ForgeConfigSpec.IntValue UNBURNED_SOUL_DAMAGE_INTERVAL_TICKS;
    public static final ForgeConfigSpec.DoubleValue UNBURNED_SOUL_DAMAGE_PER_PULSE;
    public static final ForgeConfigSpec.DoubleValue UNBURNED_SOUL_BRAND_CHANCE;
    public static final ForgeConfigSpec.IntValue UNBURNED_SOUL_BRAND_TICKS;
    public static final ForgeConfigSpec.IntValue UNBURNED_SOUL_BRAND_MAX_STACKS;
    public static final ForgeConfigSpec.IntValue UNBURNED_SOUL_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue UNBURNED_SOUL_HOLD_REQUEST_INTERVAL_TICKS;
    public static final ForgeConfigSpec.IntValue UNBURNED_SOUL_HOLD_TIMEOUT_TICKS;
    public static final ForgeConfigSpec.IntValue UNBURNED_SOUL_CONFIRM_SLACK_TICKS;
    public static final ForgeConfigSpec.DoubleValue UNBURNED_SOUL_CHARGE_KNOCKBACK_RESISTANCE;
    public static final ForgeConfigSpec.DoubleValue UNBURNED_SOUL_CHARGE_SPEED_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue UNBURNED_SOUL_CHARGE_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue UNBURNED_SOUL_EMPOWERMENT_BASE_TICKS;
    public static final ForgeConfigSpec.IntValue UNBURNED_SOUL_EMPOWERMENT_TICKS_PER_POWER;
    public static final ForgeConfigSpec.DoubleValue UNBURNED_SOUL_FIREBALL_MIN_SPEED;
    public static final ForgeConfigSpec.DoubleValue UNBURNED_SOUL_FIREBALL_MAX_SPEED;
    public static final ForgeConfigSpec.DoubleValue UNBURNED_SOUL_FIREBALL_ABOVE_HEAD;
    public static final ForgeConfigSpec.IntValue UNBURNED_SOUL_FIREBALL_LAUNCH_DELAY_TICKS;
    public static final ForgeConfigSpec.DoubleValue UNBURNED_SOUL_FIREBALL_HOLD_RISE_PER_TICK;
    // 灾变 Cataclysm
    public static final ForgeConfigSpec.DoubleValue CATACLYSM_DURABILITY_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue CATACLYSM_ARMOR_TOUGHNESS_ADD;
    public static final ForgeConfigSpec.DoubleValue CATACLYSM_KNOCKBACK_RESISTANCE_ADD;
    public static final ForgeConfigSpec.DoubleValue CATACLYSM_ATTACK_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue CATACLYSM_MINING_SPEED_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue CATACLYSM_VELOCITY_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue CATACLYSM_DAMAGE_REDUCTION;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("炽魂: critical melee hits / full-draw bow hits add one Blazing Brand stack.").push("blazing_soul");
        BLAZING_SOUL_BRAND_TICKS = b.comment("Blazing Brand duration in ticks (300 = 15 s).").defineInRange("brand_ticks", 300, 1, 1000000);
        BLAZING_SOUL_MAX_STACKS = b.comment("Maximum Blazing Brand stacks.").defineInRange("max_stacks", 5, 1, 100);
        b.pop();

        b.comment("狂躁: Strength bonus based on health ratio.").push("mania");
        MANIA_LOW_HEALTH_THRESHOLD = b.comment("Below this health ratio the low-health bonus applies (must be lower than mid_health_threshold).").defineInRange("low_health_threshold", 0.33, 0.0, 1.0);
        MANIA_MID_HEALTH_THRESHOLD = b.comment("Below this health ratio the mid-health bonus applies.").defineInRange("mid_health_threshold", 0.66, 0.0, 1.0);
        MANIA_LOW_HEALTH_BONUS = b.comment("Strength amplifier added below low_health_threshold (2 = vanilla Strength II).").defineInRange("low_health_bonus", 2, 0, 10);
        MANIA_MID_HEALTH_BONUS = b.comment("Strength amplifier added below mid_health_threshold.").defineInRange("mid_health_bonus", 1, 0, 10);
        b.pop();

        b.comment("燃烧之血: hitting a branded target heals the attacker.").push("burning_blood");
        BURNING_BLOOD_HEAL_PER_BRAND_LEVEL = b.comment("Health healed per Blazing Brand level on the target.").defineInRange("heal_per_brand_level", 5.0, 0.0, 1000.0);
        b.pop();

        b.comment("熔岩明视: attacks apply Blazing Brand with a cooldown.").push("lava_sight");
        LAVA_SIGHT_COOLDOWN_TICKS = b.comment("Cooldown between brand applications in ticks (200 = 10 s).").defineInRange("cooldown_ticks", 200, 1, 1000000);
        LAVA_SIGHT_BRAND_TICKS = b.comment("Blazing Brand duration in ticks.").defineInRange("brand_ticks", 300, 1, 1000000);
        LAVA_SIGHT_BRAND_MAX_STACKS = b.comment("Maximum Blazing Brand stacks.").defineInRange("brand_max_stacks", 5, 1, 100);
        b.pop();

        b.comment("火环: attackers are ignited and may receive Blazing Brand.").push("fire_ring");
        FIRE_RING_BRAND_CHANCE = b.comment("Chance per hit to add one Blazing Brand stack (0.2 = 20%).").defineInRange("brand_chance", 0.20, 0.0, 1.0);
        FIRE_RING_FIRE_SECONDS = b.comment("Seconds the attacker is set on fire.").defineInRange("fire_seconds", 5, 0, 1000);
        FIRE_RING_BRAND_TICKS = b.comment("Blazing Brand duration in ticks.").defineInRange("brand_ticks", 300, 1, 1000000);
        FIRE_RING_BRAND_MAX_STACKS = b.comment("Maximum Blazing Brand stacks.").defineInRange("brand_max_stacks", 5, 1, 100);
        b.pop();

        b.comment("熔铸火焰: damage reduction window that shrinks with hits.").push("molten_flame");
        MOLTEN_FLAME_WINDOW_TICKS_PER_LEVEL = b.comment("Window length in ticks per total Molten Flame level (10 = 0.5 s per level).").defineInRange("window_ticks_per_level", 10, 1, 100000);
        b.pop();

        b.comment("骇人之恶: automatic low-health blast.").push("monstrous");
        MONSTROUS_COOLDOWN_TICKS = b.comment("Cooldown in ticks.").defineInRange("cooldown_ticks", 350, 1, 1000000);
        MONSTROUS_EFFECT_RADIUS = b.comment("Entity search radius in blocks.").defineInRange("effect_radius", 6.0, 0.0, 64.0);
        MONSTROUS_EXPLOSION_POWER = b.comment("Vanilla explosion strength (does not break blocks).").defineInRange("explosion_power", 1.0, 0.0, 20.0);
        MONSTROUS_FORWARD_OFFSET = b.comment("How far in front of the player the blast is centered.").defineInRange("forward_offset", 0.75, 0.0, 8.0);
        MONSTROUS_HEALTH_THRESHOLD = b.comment("Triggers at or below this health ratio (0.5 = 50%).").defineInRange("health_threshold", 0.5, 0.0, 1.0);
        MONSTROUS_DAMAGE_MULTIPLIER = b.comment("Damage dealt as a multiple of the player's attack damage.").defineInRange("damage_multiplier", 0.5, 0.0, 100.0);
        MONSTROUS_KNOCKBACK_HORIZONTAL = b.comment("Horizontal knockback strength.").defineInRange("knockback_horizontal", 1.5, 0.0, 100.0);
        MONSTROUS_KNOCKBACK_VERTICAL = b.comment("Vertical knockback strength.").defineInRange("knockback_vertical", 0.15, 0.0, 10.0);
        MONSTROUS_EFFECT_DURATION_TICKS = b.comment("Duration of the applied cataclysm:monstrous effect in ticks.").defineInRange("effect_duration_ticks", 200, 1, 1000000);
        b.pop();

        b.comment("灵锻: right-click block quake.").push("soul_forging");
        SOUL_FORGING_COOLDOWN_TICKS = b.comment("Cooldown in ticks.").defineInRange("cooldown_ticks", 80, 1, 1000000);
        SOUL_FORGING_EFFECT_RADIUS = b.comment("Entity search radius in blocks.").defineInRange("effect_radius", 6.0, 0.0, 64.0);
        SOUL_FORGING_HEALTH_THRESHOLD = b.comment("Triggers the fire effect at or below this health ratio.").defineInRange("health_threshold", 0.5, 0.0, 1.0);
        SOUL_FORGING_DAMAGE_MULTIPLIER = b.comment("Damage dealt as a multiple of the player's attack damage.").defineInRange("damage_multiplier", 1.0, 0.0, 100.0);
        SOUL_FORGING_FIRE_SECONDS = b.comment("Seconds targets are set on fire below the health threshold.").defineInRange("fire_seconds", 5, 0, 1000);
        SOUL_FORGING_KNOCKUP_MULTIPLIER = b.comment("Multiplier applied to the target's current vertical velocity.").defineInRange("knockup_multiplier", 2.0, 0.0, 20.0);
        b.pop();

        b.comment("虚空侵蚀: bonus melee damage per level.").push("void_erosion");
        VOID_EROSION_BONUS_PER_LEVEL = b.comment("Fraction of the hit's base damage added per level (0.03 = 3%). The max level remains the recipe's max_level.").defineInRange("bonus_per_level", 0.03, 0.0, 100.0);
        b.pop();

        b.comment("熔岩行者: 1.18.2 Cataclysm-style melting netherrack shelf.").push("lava_walker");
        LAVA_WALKER_TRANSFORM_RADIUS = b.comment("Radius in blocks of source-lava-to-melting-netherrack conversion.").defineInRange("transform_radius", 4, 0, 32);
        LAVA_WALKER_MELT_DELAY_MIN_TICKS = b.comment("Minimum first scheduled melt delay in ticks (same as Cataclysm 1.18.2: 60-120).").defineInRange("melt_delay_min_ticks", 60, 1, 1000000);
        LAVA_WALKER_MELT_DELAY_MAX_TICKS = b.comment("Maximum first scheduled melt delay in ticks.").defineInRange("melt_delay_max_ticks", 120, 1, 1000000);
        LAVA_WALKER_BUOYANCY_DEPTH = b.comment("Lava fluid height at or below which the buoyancy fallback stops a downward slide.").defineInRange("buoyancy_depth", 0.5, 0.0, 1.0);
        LAVA_WALKER_RISE_THRESHOLD = b.comment("When deeper than buoyancy_depth, rise only while vertical speed is below this value.").defineInRange("rise_threshold", 0.08, 0.0, 1.0);
        LAVA_WALKER_RISE_STEP = b.comment("Vertical speed added per tick while rising from deep lava.").defineInRange("rise_step", 0.08, 0.0, 1.0);
        LAVA_WALKER_MAX_RISE_PER_TICK = b.comment("Upper bound of the rise speed.").defineInRange("max_rise_per_tick", 0.16, 0.0, 2.0);
        b.pop();

        b.comment("未焚之魂: held right-click charge, sigil pulses, release explosion and empowered fireballs.").push("unburned_soul");
        UNBURNED_SOUL_MIN_CHARGE_TICKS = b.comment("Ticks the button must be held before the sigil appears and release works (30 = 1.5 s).").defineInRange("min_charge_ticks", 30, 1, 1000000);
        UNBURNED_SOUL_MAX_CHARGE_TICKS = b.comment("Ticks to reach full charge power (200 = 10 s).").defineInRange("max_charge_ticks", 200, 1, 1000000);
        UNBURNED_SOUL_SIGIL_MIN_RADIUS = b.comment("Sigil radius at minimum charge.").defineInRange("sigil_min_radius", 1.2, 0.0, 64.0);
        UNBURNED_SOUL_SIGIL_MAX_RADIUS = b.comment("Sigil radius at full charge.").defineInRange("sigil_max_radius", 3.5, 0.0, 64.0);
        UNBURNED_SOUL_EXPLOSION_RADIUS_MULTIPLIER = b.comment("Release explosion effective radius as a multiple of the sigil radius (1.5 = 150%).").defineInRange("explosion_radius_multiplier", 1.5, 0.0, 20.0);
        UNBURNED_SOUL_SIGIL_Y_OFFSET = b.comment("Vertical offset of the sigil from the player's feet.").defineInRange("sigil_y_offset", 0.18, -8.0, 8.0);
        UNBURNED_SOUL_DAMAGE_INTERVAL_TICKS = b.comment("Ticks between sigil damage pulses (10 = 0.5 s).").defineInRange("damage_interval_ticks", 10, 1, 1000000);
        UNBURNED_SOUL_DAMAGE_PER_PULSE = b.comment("Damage per sigil pulse.").defineInRange("damage_per_pulse", 3.0, 0.0, 10000.0);
        UNBURNED_SOUL_BRAND_CHANCE = b.comment("Chance per damaged target per pulse to add one Blazing Brand stack.").defineInRange("brand_chance", 0.15, 0.0, 1.0);
        UNBURNED_SOUL_BRAND_TICKS = b.comment("Blazing Brand duration added by the sigil in ticks.").defineInRange("brand_ticks", 200, 1, 1000000);
        UNBURNED_SOUL_BRAND_MAX_STACKS = b.comment("Maximum Blazing Brand stacks from the sigil.").defineInRange("brand_max_stacks", 5, 1, 100);
        UNBURNED_SOUL_COOLDOWN_TICKS = b.comment("Cooldown applied after every ended charge, in ticks (200 = 10 s).").defineInRange("cooldown_ticks", 200, 1, 1000000);
        UNBURNED_SOUL_HOLD_REQUEST_INTERVAL_TICKS = b.comment("Interval of the vanilla repeated right-click requests used as hold heartbeats (normally 5).").defineInRange("hold_request_interval_ticks", 5, 1, 1000);
        UNBURNED_SOUL_HOLD_TIMEOUT_TICKS = b.comment("Ticks without a heartbeat after which the charge is released (normally 5).").defineInRange("hold_timeout_ticks", 5, 1, 1000);
        UNBURNED_SOUL_CONFIRM_SLACK_TICKS = b.comment("Ticks after the last heartbeat during which pulse/sigil effects are still trusted (normally 2).").defineInRange("confirm_slack_ticks", 2, 0, 1000);
        UNBURNED_SOUL_CHARGE_KNOCKBACK_RESISTANCE = b.comment("Temporary knockback resistance added while charging.").defineInRange("charge_knockback_resistance", 0.5, 0.0, 1.0);
        UNBURNED_SOUL_CHARGE_SPEED_MULTIPLIER = b.comment("Temporary MOVEMENT_SPEED multiplier while charging (-1.0 = -100%, fully rooted horizontally).").defineInRange("charge_speed_multiplier", -1.0, -1.0, 1.0);
        UNBURNED_SOUL_CHARGE_DAMAGE_MULTIPLIER = b.comment("Incoming damage multiplier while charging (0.5 = half damage).").defineInRange("charge_damage_multiplier", 0.5, 0.0, 100.0);
        UNBURNED_SOUL_EMPOWERMENT_BASE_TICKS = b.comment("Empowered critical window base duration in ticks (window = base + per_power * power).").defineInRange("empowerment_base_ticks", 40, 0, 1000000);
        UNBURNED_SOUL_EMPOWERMENT_TICKS_PER_POWER = b.comment("Additional empowered window ticks at full charge.").defineInRange("empowerment_ticks_per_power", 160, 0, 1000000);
        UNBURNED_SOUL_FIREBALL_MIN_SPEED = b.comment("Empowered fireball launch speed at minimum charge.").defineInRange("fireball_min_speed", 0.9, 0.0, 100.0);
        UNBURNED_SOUL_FIREBALL_MAX_SPEED = b.comment("Empowered fireball launch speed at full charge.").defineInRange("fireball_max_speed", 1.5, 0.0, 100.0);
        UNBURNED_SOUL_FIREBALL_ABOVE_HEAD = b.comment("Blocks above the player's bounding box where the fireball spawns.").defineInRange("fireball_above_head", 2.0, 0.0, 64.0);
        UNBURNED_SOUL_FIREBALL_LAUNCH_DELAY_TICKS = b.comment("Ticks the fireball hovers before launching (10 = 0.5 s).").defineInRange("fireball_launch_delay_ticks", 10, 2, 1000);
        UNBURNED_SOUL_FIREBALL_HOLD_RISE_PER_TICK = b.comment("Blocks per tick the waiting fireball rises for delay-1 ticks.").defineInRange("fireball_hold_rise_per_tick", 0.025, 0.0, 10.0);
        b.pop();

        b.comment("灾变: Netherite + Unbreakable style effects of the Cataclysm trait.").push("cataclysm");
        CATACLYSM_DURABILITY_MULTIPLIER = b.comment("Multiplier added to base durability (0.20 = +20%).").defineInRange("durability_multiplier", 0.20, 0.0, 100.0);
        CATACLYSM_ARMOR_TOUGHNESS_ADD = b.comment("Armor toughness added.").defineInRange("armor_toughness_add", 1.0, 0.0, 1000.0);
        CATACLYSM_KNOCKBACK_RESISTANCE_ADD = b.comment("Knockback resistance added.").defineInRange("knockback_resistance_add", 0.05, 0.0, 1.0);
        CATACLYSM_ATTACK_DAMAGE_MULTIPLIER = b.comment("Multiplier added to base attack damage (0.20 = +20%).").defineInRange("attack_damage_multiplier", 0.20, 0.0, 100.0);
        CATACLYSM_MINING_SPEED_MULTIPLIER = b.comment("Multiplier added to base mining speed (0.25 = +25%).").defineInRange("mining_speed_multiplier", 0.25, 0.0, 100.0);
        CATACLYSM_VELOCITY_MULTIPLIER = b.comment("Multiplier added to base projectile velocity (0.10 = +10%).").defineInRange("velocity_multiplier", 0.10, 0.0, 100.0);
        CATACLYSM_DAMAGE_REDUCTION = b.comment("Fraction of tool damage removed (1.0 = unbreakable-style, 0 = no reduction).").defineInRange("damage_reduction", 1.0, 0.0, 1.0);
        b.pop();

        SPEC = b.build();
    }

    private TCConfig() {}
}
