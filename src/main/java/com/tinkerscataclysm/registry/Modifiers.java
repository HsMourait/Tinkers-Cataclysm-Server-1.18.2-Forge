package com.tinkerscataclysm.registry;

import com.tinkerscataclysm.TinkersCataclysm;
import com.tinkerscataclysm.modifiers.*;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.util.ModifierDeferredRegister;
import slimeknights.tconstruct.library.modifiers.util.StaticModifier;

public final class Modifiers {
    private Modifiers() {}

    public static final ModifierDeferredRegister REGISTER = ModifierDeferredRegister.create(TinkersCataclysm.MOD_ID);

    public static final ModifierId CATACLYSM_ID = new ModifierId(TinkersCataclysm.MOD_ID, "cataclysm");
    public static final ModifierId BLAZING_SOUL_ID = new ModifierId(TinkersCataclysm.MOD_ID, "blazing_soul");
    public static final ModifierId MANIA_ID = new ModifierId(TinkersCataclysm.MOD_ID, "mania");
    public static final ModifierId BURNING_BLOOD_ID = new ModifierId(TinkersCataclysm.MOD_ID, "burning_blood");
    public static final ModifierId UNBURNED_SOUL_ID = new ModifierId(TinkersCataclysm.MOD_ID, "unburned_soul");
    public static final ModifierId MOLTEN_FLAME_ID = new ModifierId(TinkersCataclysm.MOD_ID, "molten_flame");
    public static final ModifierId LAVA_SIGHT_ID = new ModifierId(TinkersCataclysm.MOD_ID, "lava_sight");
    public static final ModifierId SCORCHING_ATMOSPHERE_ID = new ModifierId(TinkersCataclysm.MOD_ID, "scorching_atmosphere");
    /** Data-driven volatile-flag carrier added to the chestplate's upgrade list while the wing is enabled. */
    public static final ModifierId SCORCHING_ATMOSPHERE_WINGS_ID = new ModifierId(TinkersCataclysm.MOD_ID, "scorching_atmosphere_wings");
    public static final ModifierId FIRE_RING_ID = new ModifierId(TinkersCataclysm.MOD_ID, "fire_ring");
    public static final ModifierId LAVA_WALKER_ID = new ModifierId(TinkersCataclysm.MOD_ID, "lava_walker");
    public static final ModifierId MONSTROUS_ID = new ModifierId(TinkersCataclysm.MOD_ID, "monstrous");
    public static final ModifierId SOUL_FORGING_ID = new ModifierId(TinkersCataclysm.MOD_ID, "soul_forging");
    public static final ModifierId VOID_EROSION_ID = new ModifierId(TinkersCataclysm.MOD_ID, "void_erosion");

    public static final StaticModifier<CataclysmModifier> CATACLYSM = REGISTER.register("cataclysm", CataclysmModifier::new);
    public static final StaticModifier<BlazingSoulModifier> BLAZING_SOUL = REGISTER.register("blazing_soul", BlazingSoulModifier::new);
    public static final StaticModifier<ManiaModifier> MANIA = REGISTER.register("mania", ManiaModifier::new);
    public static final StaticModifier<BurningBloodModifier> BURNING_BLOOD = REGISTER.register("burning_blood", BurningBloodModifier::new);
    public static final StaticModifier<UnburnedSoulModifier> UNBURNED_SOUL = REGISTER.register("unburned_soul", UnburnedSoulModifier::new);
    public static final StaticModifier<MoltenFlameModifier> MOLTEN_FLAME = REGISTER.register("molten_flame", MoltenFlameModifier::new);
    public static final StaticModifier<LavaSightModifier> LAVA_SIGHT = REGISTER.register("lava_sight", LavaSightModifier::new);
    public static final StaticModifier<ScorchingAtmosphereModifier> SCORCHING_ATMOSPHERE = REGISTER.register("scorching_atmosphere", ScorchingAtmosphereModifier::new);
    public static final StaticModifier<FireRingModifier> FIRE_RING = REGISTER.register("fire_ring", FireRingModifier::new);
    public static final StaticModifier<LavaWalkerModifier> LAVA_WALKER = REGISTER.register("lava_walker", LavaWalkerModifier::new);
    public static final StaticModifier<MonstrousModifier> MONSTROUS = REGISTER.register("monstrous", MonstrousModifier::new);
    public static final StaticModifier<SoulForgingModifier> SOUL_FORGING = REGISTER.register("soul_forging", SoulForgingModifier::new);
    public static final StaticModifier<VoidErosionModifier> VOID_EROSION = REGISTER.register("void_erosion", VoidErosionModifier::new);
}
