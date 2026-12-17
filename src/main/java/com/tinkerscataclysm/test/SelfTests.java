package com.tinkerscataclysm.test;

import com.tinkerscataclysm.TinkersCataclysm;
import com.tinkerscataclysm.compat.CataclysmCompat;
import com.tinkerscataclysm.config.TCConfig;
import com.tinkerscataclysm.events.CombatEvents;
import com.tinkerscataclysm.logic.LavaWalkerManager;
import com.tinkerscataclysm.modifiers.*;
import com.tinkerscataclysm.logic.ManiaManager;
import com.tinkerscataclysm.logic.SoulFlameEffects;
import com.tinkerscataclysm.logic.SoulSigilManager;
import com.tinkerscataclysm.registry.Modifiers;
import L_Ender.cataclysm.entity.effect.Flame_Strike_Entity;
import L_Ender.cataclysm.entity.projectile.Ignis_Fireball_Entity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.EntityDamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.recipe.container.ISingleStackContainer;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.IMaterialRegistry;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.ModifierManager;
import slimeknights.tconstruct.library.modifiers.TinkerHooks;
import slimeknights.tconstruct.library.modifiers.dynamic.ComposableModifier;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.material.IMaterialValue;
import slimeknights.tconstruct.library.recipe.modifiers.adding.ModifierRecipe;
import slimeknights.tconstruct.library.recipe.partbuilder.IPartBuilderContainer;
import slimeknights.tconstruct.library.recipe.partbuilder.PartRecipe;
import slimeknights.tconstruct.library.tools.SlotType;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;
import slimeknights.tconstruct.library.tools.nbt.NamespacedNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.item.ArmorSlotType;
import slimeknights.tconstruct.tools.logic.InteractionHandler;
import slimeknights.tconstruct.tools.stats.ExtraMaterialStats;
import slimeknights.tconstruct.tools.stats.GripMaterialStats;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;
import slimeknights.tconstruct.tools.stats.LimbMaterialStats;
import slimeknights.tconstruct.tools.stats.RepairKitStats;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/** Server-side, disposable integration checks runnable through /tcat_selftest. They use a Forge FakePlayer. */
public final class SelfTests {
    private static final String FAIL = "FAIL";

    private SelfTests() {}

    private interface Check {
        void run() throws Exception;
    }

    public static List<String> run(ServerLevel level) {
        List<String> results = new ArrayList<>();
        FakePlayer fake = FakePlayerFactory.getMinecraft(level);
        BlockPos spawn = level.getSharedSpawnPos();
        resetPlayer(fake);
        fake.moveTo(spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5, 0.0f, 0.0f);

        test(results, "registries and material data", SelfTests::testRegistries);
        test(results, "Cataclysm binding, built-in gifts and derivation", () -> testCataclysm(fake));
        test(results, "craftable tier 1 material at the Part Builder", () -> testPartBuilding(level));
        test(results, "all 11 recipes present with no smeltery recipes", () -> testRecipes(level));
        test(results, "blazing brand stacking", () -> testBrand(level, spawn));
        test(results, "Blazing Soul crit and full draw", () -> testBlazingSoul(level, fake, spawn));
        test(results, "Burning Blood healing", () -> testBurningBlood(level, fake, spawn));
        test(results, "Mania Strength levels and restore", () -> testMania(level, fake));
        test(results, "Molten Flame dynamic DR formula", () -> testMoltenFlame(level, fake));
        test(results, "Lava Sight brand and cooldown", () -> testLavaSight(level, fake, spawn));
        test(results, "Fire Ring ignition and brand", () -> testFireRing(level, fake, spawn));
        test(results, "Void Erosion scaling", SelfTests::testVoidErosion);
        test(results, "Unburned Soul charge, explosion and crit empowerment", () -> testUnburnedSoul(level, fake, spawn));
        test(results, "Scorching Atmosphere toggle and elytra flag", () -> testScorching(level, fake));
        test(results, "Lava Walker melting-netherrack shelf", () -> testLavaWalker(level, fake, spawn));
        test(results, "Soul Forging quake and cooldown", () -> testSoulForging(level, fake, spawn));
        test(results, "Monstrous low-health blast", () -> testMonstrous(level, fake, spawn));

        resetPlayer(fake);
        return results;
    }

    private static void test(List<String> out, String name, Check check) {
        try {
            check.run();
            out.add("PASS " + name);
        } catch (Throwable throwable) {
            TinkersCataclysm.LOGGER.error("[tcat_selftest] FAIL {}: {}", name, throwable.toString(), throwable);
            out.add("FAIL " + name + ": " + throwable.getMessage());
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void resetPlayer(FakePlayer fake) {
        fake.stopUsingItem();
        UnburnedSoulModifier.clearChargeState(fake);
        SoulSigilManager.clearCharge(fake.getUUID());
        fake.getInventory().clearContent();
        fake.removeAllEffects();
        fake.setHealth(fake.getMaxHealth());
        fake.setRemainingFireTicks(0);
        fake.invulnerableTime = 0;
        fake.hurtTime = 0;
        fake.setDeltaMovement(Vec3.ZERO);
        CompoundTag data = fake.getPersistentData();
        for (String key : data.getAllKeys().toArray(new String[0])) data.remove(key);
        for (EquipmentSlot slot : EquipmentSlot.values()) fake.setItemSlot(slot, ItemStack.EMPTY);
        fake.setGameMode(GameType.SURVIVAL);
        fake.getAbilities().mayfly = false;
        fake.getAbilities().flying = false;
        fake.getCooldowns().removeCooldown(TinkerTools.sword.get());
        fake.getCooldowns().removeCooldown(TinkerTools.pickaxe.get());
        for (ArmorSlotType type : ArmorSlotType.values()) fake.getCooldowns().removeCooldown(TinkerTools.plateArmor.get(type).asItem());
    }

    private static ItemStack makeTool(Item item, ModifierId[] modifiers, int[] levels) {
        ItemStack stack = new ItemStack(item);
        ToolStack tool = ToolStack.from(stack);
        tool.ensureHasData();
        for (int i = 0; i < modifiers.length; i++) {
            tool.addModifier(modifiers[i], levels[i]);
        }
        tool.rebuildStats();
        return tool.updateStack(stack);
    }

    private static ItemStack makeTool(Item item, ModifierId modifier) {
        return makeTool(item, new ModifierId[]{modifier}, new int[]{1});
    }

    /** Builds a test tool with deterministic, trait-neutral gold parts instead of Tinkers' random default materials. */
    private static ItemStack makeStableTool(Item item, ModifierId[] modifiers, int[] levels) {
        ItemStack stack = new ItemStack(item);
        ToolStack tool = ToolStack.from(stack);
        tool.ensureHasData();
        IMaterial gold = MaterialRegistry.getMaterial(new MaterialId("tconstruct", "gold"));
        MaterialNBT.Builder materials = MaterialNBT.builder();
        for (int i = 0; i < tool.getMaterials().size(); i++) materials.add(gold);
        tool.setMaterials(materials.build());
        for (int i = 0; i < modifiers.length; i++) tool.addModifier(modifiers[i], levels[i]);
        tool.rebuildStats();
        return tool.updateStack(stack);
    }

    private static ItemStack makeStableTool(Item item, ModifierId modifier) {
        return makeStableTool(item, new ModifierId[]{modifier}, new int[]{1});
    }

    private static Zombie spawnTarget(ServerLevel level, double x, double y, double z) {
        Zombie zombie = EntityType.ZOMBIE.create(level);
        if (zombie == null) throw new AssertionError("Could not create zombie");
        zombie.moveTo(x, y, z, 0.0f, 0.0f);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        if (zombie.getAttribute(Attributes.MAX_HEALTH) != null) {
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        }
        zombie.setHealth(200.0f);
        zombie.invulnerableTime = 0;
        level.addFreshEntity(zombie);
        return zombie;
    }

    private static void testRegistries() {
        MaterialId materialId = new MaterialId(TinkersCataclysm.MOD_ID, "ignitium");
        IMaterial material = MaterialRegistry.getMaterial(materialId);
        check(material != IMaterial.UNKNOWN && material.getTier() == 1 && material.isCraftable(), "ignitium material must be craftable and tier 1");
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        check(registry.getMaterialStats(materialId, ExtraMaterialStats.ID).isPresent(), "binding stats missing");
        check(registry.getMaterialStats(materialId, HeadMaterialStats.ID).isPresent(), "head stats missing");
        check(registry.getMaterialStats(materialId, LimbMaterialStats.ID).isPresent(), "limb stats missing");
        check(registry.getMaterialStats(materialId, GripMaterialStats.ID).isPresent(), "grip stats missing");
        check(registry.getMaterialStats(materialId, RepairKitStats.ID).isPresent(), "repair kit stats missing");
        check(hasTrait(registry.getTraits(materialId, ExtraMaterialStats.ID), Modifiers.CATACLYSM_ID), "binding lacks Cataclysm");
        check(hasTrait(registry.getTraits(materialId, HeadMaterialStats.ID), Modifiers.BLAZING_SOUL_ID), "head lacks Blazing Soul");
        check(hasTrait(registry.getTraits(materialId, LimbMaterialStats.ID), Modifiers.BLAZING_SOUL_ID), "limb lacks Blazing Soul");
        check(hasTrait(registry.getTraits(materialId, GripMaterialStats.ID), Modifiers.MANIA_ID), "grip lacks Mania");
        check(hasTrait(registry.getTraits(materialId, HeadMaterialStats.ID), Modifiers.MANIA_ID) == false, "head unexpectedly has Mania");
        ModifierId[] modifierIds = {Modifiers.CATACLYSM_ID, Modifiers.BLAZING_SOUL_ID, Modifiers.MANIA_ID, Modifiers.BURNING_BLOOD_ID, Modifiers.UNBURNED_SOUL_ID, Modifiers.MOLTEN_FLAME_ID, Modifiers.LAVA_SIGHT_ID, Modifiers.SCORCHING_ATMOSPHERE_ID, Modifiers.FIRE_RING_ID, Modifiers.LAVA_WALKER_ID, Modifiers.MONSTROUS_ID, Modifiers.SOUL_FORGING_ID, Modifiers.VOID_EROSION_ID};
        for (ModifierId id : modifierIds) {
            check(ModifierManager.getValue(id).getId().equals(id), "modifier not registered: " + id);
            check(!(ModifierManager.getValue(id) instanceof ComposableModifier), "server-side modifier unexpectedly resolved to a display stub: " + id);
            check(ModifierManager.INSTANCE.getAllValues().anyMatch(value -> value.getId().equals(id) && value instanceof ComposableModifier), "data-driven client display stub missing for " + id);
        }
        check(ForgeRegistries.ITEMS.getKeys().stream().noneMatch(key -> key.getNamespace().equals(TinkersCataclysm.MOD_ID)), "server-only edition must not register items");
        check(ForgeRegistries.BLOCKS.getKeys().stream().noneMatch(key -> key.getNamespace().equals(TinkersCataclysm.MOD_ID)), "server-only edition must not register blocks");
        check(ForgeRegistries.FLUIDS.getKeys().stream().noneMatch(key -> key.getNamespace().equals(TinkersCataclysm.MOD_ID)), "server-only edition must not register fluids");
        // Verify each static modifier registered the hooks it implements with Tinkers.
        check(!Modifiers.CATACLYSM.get().getHooks().hasHook(TinkerHooks.MODIFIER_TRAITS), "Cataclysm must not derive any trait");
        check(Modifiers.CATACLYSM.get().getHooks().hasHook(TinkerHooks.TOOL_STATS) && Modifiers.CATACLYSM.get().getHooks().hasHook(TinkerHooks.TOOL_DAMAGE) && Modifiers.CATACLYSM.get().getHooks().hasHook(TinkerHooks.VOLATILE_DATA), "Cataclysm direct effect modules did not register their native hooks");
        check(Modifiers.BLAZING_SOUL.get().getHooks().hasHook(TinkerHooks.MODIFIER_TRAITS), "Blazing Soul MODIFIER_TRAITS hook missing");
        check(Modifiers.BLAZING_SOUL.get().getHooks().hasHook(TinkerHooks.MELEE_HIT) && Modifiers.BLAZING_SOUL.get().getHooks().hasHook(TinkerHooks.PROJECTILE_LAUNCH) && Modifiers.BLAZING_SOUL.get().getHooks().hasHook(TinkerHooks.PROJECTILE_HIT), "Blazing Soul hooks missing");
        check(Modifiers.BURNING_BLOOD.get().getHooks().hasHook(TinkerHooks.MELEE_HIT) && Modifiers.BURNING_BLOOD.get().getHooks().hasHook(TinkerHooks.PROJECTILE_HIT), "Burning Blood hooks missing");
        check(Modifiers.UNBURNED_SOUL.get().getHooks().hasHook(TinkerHooks.CHARGEABLE_INTERACT) && Modifiers.UNBURNED_SOUL.get().getHooks().hasHook(TinkerHooks.MELEE_HIT) && !Modifiers.UNBURNED_SOUL.get().getHooks().hasHook(TinkerHooks.GENERAL_INTERACT), "Unburned Soul must register only right-click start and melee; old general-interaction item-use hooks must stay unused");
        check(Modifiers.LAVA_SIGHT.get().getHooks().hasHook(TinkerHooks.DAMAGE_DEALT), "Lava Sight DAMAGE_DEALT hook missing");
        check(Modifiers.SCORCHING_ATMOSPHERE.get().getHooks().hasHook(TinkerHooks.ELYTRA_FLIGHT), "Scorching Atmosphere ELYTRA_FLIGHT hook missing");
        check(Modifiers.FIRE_RING.get().getHooks().hasHook(TinkerHooks.DAMAGE_TAKEN), "Fire Ring DAMAGE_TAKEN hook missing");
        check(Modifiers.LAVA_WALKER.get().getHooks().hasHook(TinkerHooks.INVENTORY_TICK), "Lava Walker INVENTORY_TICK hook missing");
        check(Modifiers.MONSTROUS.get().getHooks().hasHook(TinkerHooks.INVENTORY_TICK), "Monstrous INVENTORY_TICK hook missing");
        check(Modifiers.SOUL_FORGING.get().getHooks().hasHook(TinkerHooks.BLOCK_INTERACT), "Soul Forging BLOCK_INTERACT hook missing");
        check(Modifiers.VOID_EROSION.get().getHooks().hasHook(TinkerHooks.MELEE_DAMAGE), "Void Erosion MELEE_DAMAGE hook missing");
        check(!Modifiers.VOID_EROSION.get().getHooks().hasHook(TinkerHooks.MODIFIER_TRAITS), "Void Erosion must not derive Cataclysm");
        ModifierId[] cataclysmDerived = {Modifiers.BLAZING_SOUL_ID, Modifiers.MANIA_ID, Modifiers.BURNING_BLOOD_ID, Modifiers.UNBURNED_SOUL_ID, Modifiers.MOLTEN_FLAME_ID, Modifiers.LAVA_SIGHT_ID, Modifiers.SCORCHING_ATMOSPHERE_ID, Modifiers.FIRE_RING_ID, Modifiers.LAVA_WALKER_ID, Modifiers.MONSTROUS_ID, Modifiers.SOUL_FORGING_ID};
        for (ModifierId id : cataclysmDerived) {
            check(ModifierManager.getValue(id).getHooks().hasHook(TinkerHooks.MODIFIER_TRAITS), "modifier does not derive Cataclysm: " + id);
        }
        check(!ForgeRegistries.ITEMS.containsKey(TinkersCataclysm.id("molten_ignitium_bucket")), "removed molten ignitium bucket is still registered");
        check(CataclysmCompat.blazingBrand() != null, "Cataclysm blazing_brand effect missing");
    }

    private static boolean hasTrait(List<ModifierEntry> traits, ModifierId id) {
        return traits.stream().anyMatch(entry -> entry.matches(id));
    }

    private static void testCataclysm(FakePlayer fake) {
        resetPlayer(fake);
        ModifierId netherite = new ModifierId("tconstruct", "netherite");
        ModifierId unbreakable = new ModifierId("tconstruct", "unbreakable");
        try {
            ItemStack plainStack = makeStableTool(TinkerTools.sword.get(), new ModifierId[0], new int[0]);
            ToolStack plainTool = ToolStack.from(plainStack);
            ItemStack cataclysmStack = makeStableTool(TinkerTools.sword.get(), Modifiers.CATACLYSM_ID);
            ToolStack cataclysmTool = ToolStack.from(cataclysmStack);
            check(cataclysmTool.getUpgrades().getLevel(Modifiers.CATACLYSM_ID) == 1, "Cataclysm was not stored as its single raw modifier");
            check(cataclysmTool.getModifiers().getLevel(Modifiers.CATACLYSM_ID) == 1, "Cataclysm is missing from the effective modifier list");
            check(cataclysmTool.getModifiers().getLevel(netherite) == 0 && cataclysmTool.getModifiers().getLevel(unbreakable) == 0, "Cataclysm must implement the effects directly, not grant Netherite or Unbreakable traits");
            check(cataclysmTool.getVolatileData().getBoolean(new ResourceLocation("tconstruct", "indestructible")), "Cataclysm's Netherite-style fire-immunity flag is missing");

            ItemStack builtInsStack = makeStableTool(TinkerTools.sword.get(), new ModifierId[]{netherite, unbreakable}, new int[]{1, 1});
            ToolStack builtInsTool = ToolStack.from(builtInsStack);
            check(builtInsTool.getModifiers().getLevel(netherite) == 1 && builtInsTool.getModifiers().getLevel(unbreakable) == 1, "built-in effect reference tool was not constructed");
            check(cataclysmTool.getStats().serializeToNBT().equals(builtInsTool.getStats().serializeToNBT()), "Cataclysm stats differ from Netherite + Unbreakable on identical materials: Cataclysm=" + cataclysmTool.getStats() + ", reference=" + builtInsTool.getStats() + ", plain=" + plainTool.getStats());
            check(!ToolDamageUtil.damage(cataclysmTool, 100, fake, cataclysmStack) && cataclysmTool.getDamage() == 0, "Cataclysm direct Unbreakable effect did not prevent tool damage");

            check(plainTool.getModifiers().getLevel(Modifiers.CATACLYSM_ID) == 0 && plainTool.getModifiers().getLevel(netherite) == 0 && plainTool.getModifiers().getLevel(unbreakable) == 0, "plain identical-material control unexpectedly has one of the tested traits");
            check(plainTool.getStats().get(ToolStats.DURABILITY) < cataclysmTool.getStats().get(ToolStats.DURABILITY), "Cataclysm's direct Netherite durability boost is missing");
            check(plainTool.getStats().get(ToolStats.ATTACK_DAMAGE) < cataclysmTool.getStats().get(ToolStats.ATTACK_DAMAGE), "Cataclysm's direct Netherite attack boost is missing");
            check(plainTool.getStats().get(ToolStats.MINING_SPEED) < cataclysmTool.getStats().get(ToolStats.MINING_SPEED), "Cataclysm's direct Netherite mining-speed boost is missing");
            ToolDamageUtil.damage(plainTool, 10, fake, plainStack);
            check(plainTool.getDamage() > 0, "identical-material control without Cataclysm should lose durability, got " + plainTool.getDamage());

            ItemStack voidStack = makeStableTool(TinkerTools.sword.get(), Modifiers.VOID_EROSION_ID);
            ToolStack voidTool = ToolStack.from(voidStack);
            check(voidTool.getUpgrades().getLevel(Modifiers.VOID_EROSION_ID) == 1, "Void Erosion control tool was not built");
            check(voidTool.getModifiers().getLevel(Modifiers.CATACLYSM_ID) == 0 && voidTool.getModifiers().getLevel(netherite) == 0 && voidTool.getModifiers().getLevel(unbreakable) == 0, "Void Erosion must not derive Cataclysm or any Netherite/Unbreakable trait");
            check(voidTool.getVolatileData().getBoolean(new ResourceLocation("tconstruct", "indestructible")) == false, "Void Erosion unexpectedly gained the fire-immunity flag");

            ModifierId[] derivedSources = {Modifiers.BLAZING_SOUL_ID, Modifiers.MANIA_ID, Modifiers.BURNING_BLOOD_ID, Modifiers.UNBURNED_SOUL_ID, Modifiers.MOLTEN_FLAME_ID, Modifiers.LAVA_SIGHT_ID, Modifiers.SCORCHING_ATMOSPHERE_ID, Modifiers.FIRE_RING_ID, Modifiers.LAVA_WALKER_ID, Modifiers.MONSTROUS_ID, Modifiers.SOUL_FORGING_ID};
            for (ModifierId source : derivedSources) {
                ToolStack derived = ToolStack.from(makeStableTool(TinkerTools.sword.get(), source));
                check(derived.getUpgrades().getLevel(source) == 1 && derived.getUpgrades().getLevel(Modifiers.CATACLYSM_ID) == 0, "source upgrade storage changed for " + source);
                check(derived.getModifiers().getLevel(source) == 1, "derived modifier lost its own effective entry: " + source);
                check(derived.getModifiers().getLevel(Modifiers.CATACLYSM_ID) == 1, "modifier did not derive exactly one Cataclysm: " + source);
                check(derived.getModifiers().getLevel(netherite) == 0 && derived.getModifiers().getLevel(unbreakable) == 0, "derived Cataclysm unexpectedly exposed Netherite/Unbreakable as traits for " + source);
                check(derived.getVolatileData().getBoolean(new ResourceLocation("tconstruct", "indestructible")), "derived Cataclysm lacks fire immunity for " + source);
                check(derived.getStats().get(ToolStats.DURABILITY) > plainTool.getStats().get(ToolStats.DURABILITY), "derived Cataclysm lacks the Netherite durability boost for " + source);
            }

            ToolStack multi = ToolStack.from(makeStableTool(TinkerTools.sword.get(), new ModifierId[]{Modifiers.BLAZING_SOUL_ID, Modifiers.MANIA_ID}, new int[]{1, 1}));
            check(multi.getModifiers().getLevel(Modifiers.CATACLYSM_ID) == 1, "several derived sources stacked Cataclysm levels");
            ToolStack triple = ToolStack.from(makeStableTool(TinkerTools.sword.get(), new ModifierId[]{Modifiers.BLAZING_SOUL_ID, Modifiers.MANIA_ID, Modifiers.BURNING_BLOOD_ID}, new int[]{1, 1, 1}));
            check(triple.getModifiers().getLevel(Modifiers.CATACLYSM_ID) == 1, "three derived sources stacked Cataclysm levels");
            check(triple.getUpgrades().getLevel(Modifiers.CATACLYSM_ID) == 0, "derived Cataclysm was stored as a real upgrade");
            ToolStack explicitAndSource = ToolStack.from(makeStableTool(TinkerTools.sword.get(), new ModifierId[]{Modifiers.CATACLYSM_ID, Modifiers.MANIA_ID}, new int[]{1, 1}));
            check(explicitAndSource.getModifiers().getLevel(Modifiers.CATACLYSM_ID) == 1, "existing Cataclysm plus a derived source stacked Cataclysm levels");
            ToolStack explicit = ToolStack.from(makeStableTool(TinkerTools.sword.get(), new ModifierId[]{Modifiers.UNBURNED_SOUL_ID, netherite, unbreakable}, new int[]{1, 1, 1}));
            check(explicit.getModifiers().getLevel(Modifiers.CATACLYSM_ID) == 1 && explicit.getModifiers().getLevel(netherite) == 1 && explicit.getModifiers().getLevel(unbreakable) == 1, "real Netherite/Unbreakable upgrades were lost when Cataclysm was derived");
        } finally {
            resetPlayer(fake);
        }
    }

    private static void testRecipes(ServerLevel level) {
        Map<String, Integer> own = new TreeMap<>();
        for (var recipe : level.getRecipeManager().getRecipes()) {
            if (recipe.getId().getNamespace().equals(TinkersCataclysm.MOD_ID)) {
                own.merge(recipe.getId().getPath(), 1, Integer::sum);
                if (recipe.getId().getPath().endsWith("unburned_soul")) {
                    check(recipe instanceof ModifierRecipe, "unburned_soul recipe is not a Tinkers ModifierRecipe");
                }
            }
        }
        check(own.size() == 11, "expected 11 own recipes (10 modifiers + 1 material assignment), found " + own.size() + ": " + own.keySet());
        check(own.containsKey("tools/materials/ignitium/ingot"), "ignitium ingot material recipe missing");
        check(own.containsKey("tools/modifiers/ability/lava_walker"), "Lava Walker must be a boots ability recipe");
        check(!own.containsKey("tools/modifiers/upgrade/lava_walker"), "old leggings-upgrade Lava Walker recipe still exists");
        check(own.keySet().stream().noneMatch(path -> path.contains("smeltery") || path.contains("casting") || path.contains("melting")), "server-only edition must not include smeltery recipes: " + own.keySet());

        // Verify Tinkers actually parsed the sized ingredients, slots and max levels the way the data files specify.
        Map<String, int[]> expectedCounts = Map.of(
                "burning_blood", new int[]{1, 1, 32, 64, 64},
                "unburned_soul", new int[]{1, 1, 1},
                "molten_flame", new int[]{1, 1, 8},
                "lava_sight", new int[]{1, 1, 1},
                "scorching_atmosphere", new int[]{1, 16, 32},
                "fire_ring", new int[]{1, 16, 32},
                "lava_walker", new int[]{1, 8, 8},
                "monstrous", new int[]{1, 1, 1, 1, 1},
                "soul_forging", new int[]{1, 1, 1, 1, 1},
                "void_erosion", new int[]{1, 24, 16}
        );
        Map<String, ModifierRecipe> parsedModifierRecipes = new TreeMap<>();
        for (var recipe : level.getRecipeManager().getRecipes()) {
            if (recipe instanceof ModifierRecipe modifierRecipe && modifierRecipe.getId().getNamespace().equals(TinkersCataclysm.MOD_ID)) {
                parsedModifierRecipes.put(modifierRecipe.getDisplayResult().getId().getPath(), modifierRecipe);
            }
        }
        check(parsedModifierRecipes.size() == 10, "expected 10 parsed Tinkers modifier recipes, got " + parsedModifierRecipes.size());
        for (var entry : expectedCounts.entrySet()) {
            String name = entry.getKey();
            int[] counts = entry.getValue();
            ModifierRecipe recipe = parsedModifierRecipes.get(name);
            check(recipe != null, "Tinkers did not parse recipe for " + name);
            check(recipe.getInputCount() == counts.length, name + " parsed input count " + recipe.getInputCount() + " != " + counts.length);
            for (int i = 0; i < counts.length; i++) {
                var display = recipe.getDisplayItems(i);
                check(!display.isEmpty() && display.get(0).getCount() == counts[i], name + " input " + i + " parsed count is wrong: " + (display.isEmpty() ? "empty" : display.get(0).getCount()));
            }
            boolean ability = name.equals("burning_blood") || name.equals("unburned_soul") || name.equals("molten_flame") || name.equals("monstrous") || name.equals("soul_forging") || name.equals("lava_walker");
            check(recipe.getSlotType() == (ability ? SlotType.ABILITY : SlotType.UPGRADE), name + " has wrong slot type");
            check(recipe.getSlots() != null && recipe.getSlots().getCount() == 1, name + " must consume one slot");
            check(recipe.getMaxLevel() == (name.equals("void_erosion") ? 5 : 1), name + " parsed max level is wrong: " + recipe.getMaxLevel());
        }
    }

    /**
     * Exercises Tinkers' real material lookup and generic part-builder recipes with 64 ignitium ingots and the
     * generic pattern item. This is the same matching and assembly path used by the Part Builder block entity.
     */
    private static void testPartBuilding(ServerLevel level) {
        MaterialId materialId = new MaterialId(TinkersCataclysm.MOD_ID, "ignitium");
        Item ignitiumIngot = ForgeRegistries.ITEMS.getValue(new ResourceLocation("cataclysm", "ignitium_ingot"));
        check(ignitiumIngot != null, "Cataclysm ignitium ingot missing");
        final ItemStack ignitiumIngots = new ItemStack(ignitiumIngot, 64);
        IMaterialValue materialValue = level.getRecipeManager().getRecipeFor(
                TinkerRecipeTypes.MATERIAL.get(), (ISingleStackContainer) () -> ignitiumIngots, level).orElse(null);
        check(materialValue != null, "Tinkers cannot resolve cataclysm:ignitium_ingot as a material");
        check(materialValue.getMaterial().getId().equals(materialId), "ignitium ingot resolves to wrong material: " + materialValue.getMaterial());
        check(materialValue.getValue() == 1 && materialValue.getNeeded() == 1, "one ignitium ingot must equal one material unit");
        check(materialValue.getItemsUsed(1) == 1 && materialValue.getItemsUsed(2) == 2, "unexpected part-builder material cost calculation");

        final ItemStack genericPattern = new ItemStack(TinkerTables.pattern.get());
        final IMaterialValue resolvedMaterial = materialValue;
        IPartBuilderContainer inventory = new IPartBuilderContainer() {
            @Override public ItemStack getStack() { return ignitiumIngots; }
            @Override public ItemStack getPatternStack() { return genericPattern; }
            @Override public IMaterialValue getMaterial() { return resolvedMaterial; }
        };

        Map<String, Integer> usablePatterns = new HashMap<>();
        for (var recipe : level.getRecipeManager().getRecipes()) {
            if (recipe.getType() != TinkerRecipeTypes.PART_BUILDER.get()) continue;
            if (recipe instanceof PartRecipe partRecipe && partRecipe.partialMatch(inventory) && partRecipe.matches(inventory, level)) {
                String pattern = partRecipe.getPattern().toString();
                usablePatterns.put(pattern, partRecipe.getCost());
                ItemStack result = partRecipe.assemble(inventory);
                check(result.getCount() == 1, "Part Builder returned unexpected count for " + pattern);
                check(IMaterialItem.getMaterialFromStack(result).getId().equals(materialId), "Part Builder returned wrong material for " + pattern + ": " + IMaterialItem.getMaterialFromStack(result));
            }
        }
        // These are all 14 Tinkers default part patterns whose required stat type ignitium defines.
        // bowstring is intentionally absent because this material has no BowstringMaterialStats.
        Map<String, Integer> requiredPatterns = new HashMap<>();
        requiredPatterns.put("tconstruct:pick_head", 2);
        requiredPatterns.put("tconstruct:small_axe_head", 2);
        requiredPatterns.put("tconstruct:broad_axe_head", 8);
        requiredPatterns.put("tconstruct:hammer_head", 8);
        requiredPatterns.put("tconstruct:small_blade", 2);
        requiredPatterns.put("tconstruct:broad_blade", 8);
        requiredPatterns.put("tconstruct:round_plate", 2);
        requiredPatterns.put("tconstruct:large_plate", 4);
        requiredPatterns.put("tconstruct:tool_handle", 1);
        requiredPatterns.put("tconstruct:tough_handle", 3);
        requiredPatterns.put("tconstruct:tool_binding", 1);
        requiredPatterns.put("tconstruct:bow_limb", 2);
        requiredPatterns.put("tconstruct:bow_grip", 2);
        requiredPatterns.put("tconstruct:repair_kit", 2);
        check(usablePatterns.equals(requiredPatterns), "Part Builder usable patterns/costs differ; expected " + new TreeMap<>(requiredPatterns) + ", got " + new TreeMap<>(usablePatterns));
    }

    private static void testBrand(ServerLevel level, BlockPos spawn) {
        Zombie zombie = spawnTarget(level, spawn.getX() + 2.5, spawn.getY() + 1.0, spawn.getZ() + 0.5);
        try {
            for (int i = 0; i < 7; i++) check(CataclysmCompat.addBrandStack(zombie, 300, 5), "brand application failed");
            check(CataclysmCompat.brandLevel(zombie) == 5, "brand level should cap at 5, got " + CataclysmCompat.brandLevel(zombie));
            MobEffectInstance instance = zombie.getEffect(CataclysmCompat.blazingBrand());
            check(instance != null && instance.getDuration() == 300 && instance.getAmplifier() == 4, "wrong brand duration/amplifier");
        } finally { zombie.discard(); }
    }

    private static void testBlazingSoul(ServerLevel level, FakePlayer fake, BlockPos spawn) {
        Zombie zombie = spawnTarget(level, spawn.getX() + 2.5, spawn.getY() + 1.0, spawn.getZ() + 0.5);
        try {
            BlazingSoulModifier modifier = new BlazingSoulModifier();
            ModifierEntry entry = new ModifierEntry(Modifiers.BLAZING_SOUL_ID, 1);
            ToolAttackContext normal = new ToolAttackContext(fake, fake, InteractionHand.MAIN_HAND, zombie, zombie, false, 1.0f, false);
            modifier.afterMeleeHit(null, entry, normal, 1.0f);
            check(CataclysmCompat.brandLevel(zombie) == 0, "non-critical hit must not brand");
            ToolAttackContext crit = new ToolAttackContext(fake, fake, InteractionHand.MAIN_HAND, zombie, zombie, true, 1.0f, false);
            modifier.afterMeleeHit(null, entry, crit, 1.0f);
            modifier.afterMeleeHit(null, entry, crit, 1.0f);
            check(CataclysmCompat.brandLevel(zombie) == 2, "two critical hits should give two brand stacks, got " + CataclysmCompat.brandLevel(zombie));

            Arrow fullDraw = new Arrow(level, fake);
            fullDraw.setCritArrow(true);
            NamespacedNBT fullData = new NamespacedNBT();
            modifier.onProjectileLaunch(null, entry, fake, fullDraw, fullDraw, fullData, true);
            modifier.onProjectileHitEntity(ModifierNBT.EMPTY, fullData, entry, fullDraw, null, fake, zombie);
            check(CataclysmCompat.brandLevel(zombie) == 3, "fully drawn shot should add one brand stack");

            Arrow weakDraw = new Arrow(level, fake);
            weakDraw.setCritArrow(false);
            NamespacedNBT weakData = new NamespacedNBT();
            modifier.onProjectileLaunch(null, entry, fake, weakDraw, weakDraw, weakData, true);
            modifier.onProjectileHitEntity(ModifierNBT.EMPTY, weakData, entry, weakDraw, null, fake, zombie);
            check(CataclysmCompat.brandLevel(zombie) == 3, "non-full-draw shot must not brand");
        } finally { zombie.discard(); }
    }

    private static void testBurningBlood(ServerLevel level, FakePlayer fake, BlockPos spawn) {
        resetPlayer(fake);
        fake.setHealth(5.0f);
        Zombie zombie = spawnTarget(level, spawn.getX() - 2.5, spawn.getY() + 1.0, spawn.getZ() + 0.5);
        try {
            CataclysmCompat.addBrandStack(zombie, 300, 5);
            CataclysmCompat.addBrandStack(zombie, 300, 5);
            check(CataclysmCompat.brandLevel(zombie) == 2, "expected brand level 2");
            ToolAttackContext context = new ToolAttackContext(fake, fake, InteractionHand.MAIN_HAND, zombie, zombie, false, 1.0f, false);
            new BurningBloodModifier().afterMeleeHit(null, null, context, 1.0f);
            float healPerStack = TCConfig.BURNING_BLOOD_HEAL_PER_BRAND_LEVEL.get().floatValue();
            float expectedHealth = Math.min(fake.getMaxHealth(), 5.0f + 2.0f * healPerStack);
            check(Math.abs(fake.getHealth() - expectedHealth) < 0.001f, "expected 5 + 2*heal = " + expectedHealth + " health, got " + fake.getHealth());
        } finally { zombie.discard(); resetPlayer(fake); }
    }

    private static void testMania(ServerLevel level, FakePlayer fake) {
        resetPlayer(fake);
        ItemStack sword = makeTool(TinkerTools.sword.get(), Modifiers.MANIA_ID);
        fake.setItemSlot(EquipmentSlot.MAINHAND, sword);
        double lowThreshold = TCConfig.MANIA_LOW_HEALTH_THRESHOLD.get();
        double midThreshold = TCConfig.MANIA_MID_HEALTH_THRESHOLD.get();
        int lowBonus = TCConfig.MANIA_LOW_HEALTH_BONUS.get();
        int midBonus = TCConfig.MANIA_MID_HEALTH_BONUS.get();
        check(lowThreshold > 0.0 && midThreshold > lowThreshold && midThreshold <= 1.0, "invalid Mania thresholds: low=" + lowThreshold + ", mid=" + midThreshold);
        float midHealth = (float)(fake.getMaxHealth() * ((lowThreshold + midThreshold) / 2.0));
        fake.setHealth(midHealth);
        ManiaManager.tick(fake);
        MobEffectInstance strength = fake.getEffect(MobEffects.DAMAGE_BOOST);
        check(strength != null && strength.getAmplifier() == midBonus - 1, "mid health band: expected amplifier " + (midBonus - 1) + ", got " + strength);
        fake.setHealth((float)(fake.getMaxHealth() * lowThreshold * 0.5));
        ManiaManager.tick(fake);
        strength = fake.getEffect(MobEffects.DAMAGE_BOOST);
        check(strength != null && strength.getAmplifier() == lowBonus - 1, "low health band: expected amplifier " + (lowBonus - 1) + ", got " + strength);
        fake.setHealth(fake.getMaxHealth());
        ManiaManager.tick(fake);
        check(fake.getEffect(MobEffects.DAMAGE_BOOST) == null, "effect should be removed at full health when there was no base");

        fake.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 1000, 0));
        fake.setHealth(midHealth);
        ManiaManager.tick(fake);
        strength = fake.getEffect(MobEffects.DAMAGE_BOOST);
        check(strength != null && strength.getAmplifier() == midBonus, "natural Strength I + Mania should be amplifier " + midBonus + ", got " + strength);
        fake.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        ManiaManager.tick(fake);
        strength = fake.getEffect(MobEffects.DAMAGE_BOOST);
        check(strength != null && strength.getAmplifier() == 0 && strength.getDuration() > 300, "natural Strength I was not restored: " + strength);
        resetPlayer(fake);
    }

    private static void testMoltenFlame(ServerLevel level, FakePlayer fake) {
        resetPlayer(fake);
        fake.setItemSlot(EquipmentSlot.HEAD, makeTool(TinkerTools.pickaxe.get(), Modifiers.MOLTEN_FLAME_ID));
        fake.setItemSlot(EquipmentSlot.CHEST, makeTool(TinkerTools.pickaxe.get(), Modifiers.MOLTEN_FLAME_ID));
        fake.setItemSlot(EquipmentSlot.LEGS, makeTool(TinkerTools.pickaxe.get(), Modifiers.MOLTEN_FLAME_ID));
        int totalLevel = MoltenFlameModifier.getTotalLevel(fake);
        check(totalLevel == 3, "total Molten Flame level should be 3, got " + totalLevel);
        int window = Math.max(1, totalLevel * TCConfig.MOLTEN_FLAME_WINDOW_TICKS_PER_LEVEL.get());
        int remaining = Math.max(1, Math.round(window * 0.6f));
        long now = level.getGameTime();
        CompoundTag data = fake.getPersistentData();
        data.putLong(CombatEvents.MOLTEN_FLAME_UNTIL, now + remaining);
        data.putInt(CombatEvents.MOLTEN_FLAME_DURATION, window);
        LivingHurtEvent event = new LivingHurtEvent(fake, DamageSource.GENERIC, 20.0f);
        MinecraftForge.EVENT_BUS.post(event);
        float expected = 20.0f * (1.0f - remaining / (float)window);
        check(Math.abs(event.getAmount() - expected) < 0.001f, "20 damage with " + remaining + "/" + window + " ticks remaining should become " + expected + ", got " + event.getAmount());
        check(data.getInt(CombatEvents.MOLTEN_FLAME_DURATION) == window, "window should reset to " + window + " ticks");
        check(data.getLong(CombatEvents.MOLTEN_FLAME_UNTIL) == now + window, "window end should be now+" + window + ", got " + (data.getLong(CombatEvents.MOLTEN_FLAME_UNTIL) - now));
        resetPlayer(fake);
    }

    private static void testLavaSight(ServerLevel level, FakePlayer fake, BlockPos spawn) {
        resetPlayer(fake);
        fake.setItemSlot(EquipmentSlot.HEAD, makeTool(TinkerTools.plateArmor.get(ArmorSlotType.HELMET), Modifiers.LAVA_SIGHT_ID));
        Zombie zombie = spawnTarget(level, spawn.getX() + 2.5, spawn.getY() + 1.0, spawn.getZ() + 0.5);
        try {
            LavaSightModifier modifier = new LavaSightModifier();
            ModifierEntry entry = new ModifierEntry(Modifiers.LAVA_SIGHT_ID, 1);
            EquipmentContext context = new EquipmentContext(fake);
            modifier.onDamageDealt(null, entry, context, EquipmentSlot.HEAD, zombie, DamageSource.playerAttack(fake), 1.0f, true);
            check(CataclysmCompat.brandLevel(zombie) == 1, "first Lava Sight attack should brand");
            modifier.onDamageDealt(null, entry, context, EquipmentSlot.HEAD, zombie, DamageSource.playerAttack(fake), 1.0f, true);
            check(CataclysmCompat.brandLevel(zombie) == 1, "second attack inside 10s cooldown must not add a stack");
            check(fake.getPersistentData().getLong("tinkers_cataclysm:lava_sight_cooldown_until") > level.getGameTime(), "Lava Sight cooldown was not stored");
        } finally { zombie.discard(); resetPlayer(fake); }
    }

    private static void testFireRing(ServerLevel level, FakePlayer fake, BlockPos spawn) {
        resetPlayer(fake);
        Zombie attacker = spawnTarget(level, spawn.getX() - 2.5, spawn.getY() + 1.0, spawn.getZ() - 0.5);
        try {
            FireRingModifier modifier = new FireRingModifier();
            ModifierEntry entry = new ModifierEntry(Modifiers.FIRE_RING_ID, 1);
            EquipmentContext context = new EquipmentContext(fake);
            float brandChance = TCConfig.FIRE_RING_BRAND_CHANCE.get().floatValue();
            int fireSeconds = TCConfig.FIRE_RING_FIRE_SECONDS.get();
            int attempts = brandChance <= 0.0f || brandChance >= 1.0f ? 1
                    : Math.min(5000, (int)Math.ceil(Math.log(1.0E-6) / Math.log(1.0 - brandChance)));
            boolean branded = false;
            for (int i = 0; i < attempts; i++) {
                attacker.setRemainingFireTicks(0);
                modifier.onDamageTaken(null, entry, context, EquipmentSlot.LEGS, new EntityDamageSource("mob", attacker), 1.0f, true);
                if (i == 0 && fireSeconds > 0) check(attacker.getRemainingFireTicks() > 0, "attacker was not ignited");
                if (CataclysmCompat.brandLevel(attacker) > 0) branded = true;
            }
            if (brandChance > 0.0f) check(branded, attempts + " trigger attempts never rolled the configured brand chance " + brandChance);
        } finally { attacker.discard(); resetPlayer(fake); }
    }

    private static void testVoidErosion() {
        VoidErosionModifier modifier = new VoidErosionModifier();
        float bonus = VoidErosionModifier.bonusPerLevel();
        float three = modifier.getMeleeDamage(null, new ModifierEntry(Modifiers.VOID_EROSION_ID, 3), null, 10.0f, 10.0f);
        float five = modifier.getMeleeDamage(null, new ModifierEntry(Modifiers.VOID_EROSION_ID, 5), null, 10.0f, 10.0f);
        check(Math.abs(three - 10.0f * (1.0f + 3.0f * bonus)) < 0.001f, "level 3 should add 3*bonus: " + three);
        check(Math.abs(five - 10.0f * (1.0f + 5.0f * bonus)) < 0.001f, "level 5 should add 5*bonus: " + five);
    }

    private static Flame_Strike_Entity findChargeSigil(ServerLevel level, FakePlayer fake) {
        return level.getEntitiesOfClass(Flame_Strike_Entity.class, fake.getBoundingBox().inflate(8.0),
                entity -> entity.getTags().contains(SoulSigilManager.SIGIL_TAG)).stream().findFirst().orElse(null);
    }

    private static Ignis_Fireball_Entity findSoulFireball(ServerLevel level, FakePlayer fake) {
        return level.getEntitiesOfClass(Ignis_Fireball_Entity.class, fake.getBoundingBox().inflate(12.0),
                entity -> entity.getOwner() == fake && entity.isSoul()).stream().findFirst().orElse(null);
    }

    /** Simulates the vanilla client's repeated right-click requests while the server-only charge is held. */
    private static void advanceHeldCharge(FakePlayer fake, ItemStack stack, int startTick, int targetTick) {
        while (fake.tickCount < targetTick) {
            fake.tickCount++;
            if ((fake.tickCount - startTick) % UnburnedSoulModifier.holdRequestIntervalTicks() == 0) {
                InteractionResultHolder<ItemStack> request = stack.use(fake.level, fake, InteractionHand.MAIN_HAND);
                check(request.getResult().consumesAction() && UnburnedSoulModifier.isCharging(fake),
                        "hold request at tick " + fake.tickCount + " restarted or lost the charge");
            }
            UnburnedSoulModifier.tickCharging(fake);
        }
    }

    private static void testUnburnedSoul(ServerLevel level, FakePlayer fake, BlockPos spawn) {
        resetPlayer(fake);
        int minCharge = SoulFlameEffects.minChargeTicks();
        int maxCharge = SoulFlameEffects.maxChargeTicks();
        check(minCharge > 0 && maxCharge >= minCharge, "invalid charge bounds: min=" + minCharge + ", max=" + maxCharge);
        float minPower = SoulFlameEffects.minPower();
        check(Math.abs(SoulFlameEffects.chargeRatio(minCharge) - minPower) < 0.0001f, "minimum charge should map to the configured minimum power");
        check(Math.abs(SoulFlameEffects.chargeRatio((minCharge + maxCharge) / 2) - ((minCharge + maxCharge) / 2f / maxCharge)) < 0.0001f, "mid charge should map linearly");
        check(SoulFlameEffects.chargeRatio(maxCharge) == 1.0f && SoulFlameEffects.chargeRatio(maxCharge * 10) == 1.0f, "power should cap at 1.0");
        check(SoulFlameEffects.chargeSigilRadius(0.0f) == SoulFlameEffects.sigilMinRadius(), "minimum charge sigil radius differs");
        check(SoulFlameEffects.chargeSigilRadius(1.0f) == SoulFlameEffects.sigilMaxRadius(), "maximum charge sigil radius differs");
        float minimumSigilRadius = SoulFlameEffects.chargeSigilRadius(SoulFlameEffects.chargeRatio(minCharge));
        float maximumSigilRadius = SoulFlameEffects.chargeSigilRadius(1.0f);
        float explosionMultiplier = SoulFlameEffects.explosionRadiusMultiplier();
        check(Math.abs(SoulFlameEffects.explosionRadiusForSigil(minimumSigilRadius) - minimumSigilRadius * explosionMultiplier) < 0.0001f, "minimum release blast is not the configured multiple of the sigil radius");
        check(Math.abs(SoulFlameEffects.explosionPowerForSigil(maximumSigilRadius) * SoulFlameEffects.NATIVE_EXPLOSION_RADIUS_PER_POWER - maximumSigilRadius * explosionMultiplier) < 0.0001f, "maximum native release blast is not the configured multiple of the sigil radius");
        check(SoulSigilManager.damageIntervalTicks() > 0 && SoulSigilManager.damagePerPulse() > 0.0f, "charge pulse interval/damage must be positive");
        float sigilBrandChance = SoulSigilManager.brandChance();
        check(sigilBrandChance > 0.0f && sigilBrandChance <= 1.0f, "sigil Blazing Brand chance must be in (0, 1]");
        check(SoulSigilManager.brandRollSucceeds(0.0f) && !SoulSigilManager.brandRollSucceeds(sigilBrandChance), "Blazing Brand roll boundary must be the configured chance");
        if (sigilBrandChance < 1.0f) check(!SoulSigilManager.brandRollSucceeds(0.9999f), "Blazing Brand roll near 1.0 must fail below the configured chance");
        check(sigilBrandChance <= 0.0001f || SoulSigilManager.brandRollSucceeds(sigilBrandChance - 0.0001f), "Blazing Brand roll just below the configured chance must succeed");
        // Scaled test power: 30% of full charge (60 held ticks at the default 200-tick max charge), clamped to the range.
        int powerTick = Math.max(minCharge, Math.min(maxCharge, Math.round(0.3f * maxCharge)));
        float powerRatio = SoulFlameEffects.chargeRatio(powerTick);
        float sigilRadiusAtPower = SoulFlameEffects.chargeSigilRadius(powerRatio);
        float blastRadiusAtPower = SoulFlameEffects.explosionRadiusForSigil(sigilRadiusAtPower);
        float chargeDamageMultiplier = TCConfig.UNBURNED_SOUL_CHARGE_DAMAGE_MULTIPLIER.get().floatValue();
        double chargeKnockback = UnburnedSoulModifier.chargeKnockbackResistance();

        // Regression for a dedicated server with an unmodified Tinkers client: vanilla discards its predicted item
        // use because the client lacks this mod's duration hook and therefore never sends RELEASE_USE_ITEM.
        // Repeated use requests are the hold signal; after they stop the server must end the charge, fire its
        // effects, remove the sigil and apply the cooldown without any client class or Tinkers active marker.
        resetPlayer(fake);
        fake.moveTo(spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5, 0.0f, 0.0f);
        double pollBaseSpeed = fake.getAttributeValue(Attributes.MOVEMENT_SPEED);
        ItemStack pollStack = makeStableTool(TinkerTools.sword.get(), Modifiers.UNBURNED_SOUL_ID);
        fake.setItemSlot(EquipmentSlot.MAINHAND, pollStack);
        ToolStack pollTool = ToolStack.from(pollStack);
        // Stage the exact kind of stuck NBT saved by the live 0.2.8 test session; the first new use must clean it.
        pollTool.getPersistentData().putBoolean(TinkersCataclysm.id("unburned_soul_charging"), true);
        pollTool.getPersistentData().putInt(TinkersCataclysm.id("unburned_soul_start"), fake.tickCount - 500);
        ModifierUtil.startUsingItem(pollTool, Modifiers.UNBURNED_SOUL_ID, fake, InteractionHand.MAIN_HAND);
        check(ModifierUtil.getActiveModifier(pollTool) != null, "could not stage the legacy stuck charge marker");
        fake.stopUsingItem();
        InteractionResultHolder<ItemStack> firstUse = pollStack.use(level, fake, InteractionHand.MAIN_HAND);
        check(firstUse.getResult().consumesAction() && UnburnedSoulModifier.isCharging(fake), "real right-click use did not enter the server-owned charging state");
        check(!fake.isUsingItem(), "the charge must not rely on the client-discarded vanilla using state");
        check(pollTool.getModifiers().getLevel(Modifiers.UNBURNED_SOUL_ID) == 1 && pollTool.getModifiers().getLevel(Modifiers.CATACLYSM_ID) == 1, "real Unburned Soul tool lacks its own or the derived Cataclysm entry");
        check(ModifierUtil.getActiveModifier(pollTool) == null && !pollTool.getPersistentData().getBoolean(TinkersCataclysm.id("unburned_soul_charging")), "new charge must not depend on Tinkers' active marker or the old tool flag");
        int firstStart = fake.tickCount;
        int earlyHold = Math.max(1, minCharge / 2);
        advanceHeldCharge(fake, pollStack, firstStart, firstStart + earlyHold);
        check(UnburnedSoulModifier.isCharging(fake) && fake.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1.0E-8, "repeated hold requests restarted or lost the rooted charge");
        check(!SoulSigilManager.hasCharge(fake.getUUID()), "a repeated request at tick " + earlyHold + " created the sigil too early");
        advanceHeldCharge(fake, pollStack, firstStart, firstStart + SoulFlameEffects.minChargeTicks() - 1);
        check(UnburnedSoulModifier.isCharging(fake) && !SoulSigilManager.hasCharge(fake.getUUID()), "sigil existed before the original press had been held for 1.5 seconds");
        advanceHeldCharge(fake, pollStack, firstStart, firstStart + SoulFlameEffects.minChargeTicks());
        check(UnburnedSoulModifier.isCharging(fake) && SoulSigilManager.hasCharge(fake.getUUID()), "repeated hold requests prevented the sigil at the original 1.5-second mark");
        int lastHeldRequest = firstStart + SoulFlameEffects.minChargeTicks();
        for (int t = lastHeldRequest + 1; t <= lastHeldRequest + UnburnedSoulModifier.holdTimeoutTicks(); t++) {
            fake.tickCount = t;
            UnburnedSoulModifier.tickCharging(fake);
            check(UnburnedSoulModifier.isCharging(fake), "charge ended before missing requests exceeded one polling timeout at tick " + t);
        }
        fake.tickCount = lastHeldRequest + UnburnedSoulModifier.holdTimeoutTicks() + 1;
        UnburnedSoulModifier.tickCharging(fake);
        check(!UnburnedSoulModifier.isCharging(fake), "stopping use requests did not release the charge at the hold timeout");
        check(!fake.isUsingItem(), "test must still cover the client-without-mod path with no vanilla using state");
        check(fake.getPersistentData().getLong(UnburnedSoulModifier.EMPOWERED_UNTIL) > level.getGameTime(), "server-detected release did not enter the empowered state");
        check(fake.getCooldowns().isOnCooldown(pollStack.getItem()) && Math.abs(fake.getCooldowns().getCooldownPercent(pollStack.getItem(), 0.0f) - 1.0f) < 0.001f, "server-detected release did not apply the full 10-second cooldown");
        check(!SoulSigilManager.hasCharge(fake.getUUID()), "server-detected release left the charge sigil behind");
        check(Math.abs(fake.getAttributeValue(Attributes.MOVEMENT_SPEED) - pollBaseSpeed) < 1.0E-8, "server-detected release did not restore movement speed");
        SoulFlameEffects.clearDelayedFireballTracking();
        resetPlayer(fake);

        // Switching hotbar slots must cancel the anchored charge instead of leaving an invisible lock or sigil.
        fake.moveTo(spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5, 0.0f, 0.0f);
        double cancelBaseSpeed = fake.getAttributeValue(Attributes.MOVEMENT_SPEED);
        ItemStack cancelStack = makeStableTool(TinkerTools.sword.get(), Modifiers.UNBURNED_SOUL_ID);
        fake.setItemSlot(EquipmentSlot.MAINHAND, cancelStack);
        int cancelStart = fake.tickCount;
        check(cancelStack.use(level, fake, InteractionHand.MAIN_HAND).getResult().consumesAction() && UnburnedSoulModifier.isCharging(fake), "hotbar-switch charge test could not start charging");
        fake.tickCount = cancelStart + Math.max(1, minCharge - 2);
        fake.setItemSlot(EquipmentSlot.MAINHAND, makeStableTool(TinkerTools.sword.get(), Modifiers.VOID_EROSION_ID));
        UnburnedSoulModifier.tickCharging(fake);
        check(!UnburnedSoulModifier.isCharging(fake) && !SoulSigilManager.hasCharge(fake.getUUID()), "switching away from the charging tool left an active charge or sigil");
        check(fake.getCooldowns().isOnCooldown(cancelStack.getItem()), "switching away from a short charge did not apply its cooldown");
        check(fake.getPersistentData().getLong(UnburnedSoulModifier.EMPOWERED_UNTIL) == 0L, "switching away from a charge unexpectedly released its explosion");
        check(Math.abs(fake.getAttributeValue(Attributes.MOVEMENT_SPEED) - cancelBaseSpeed) < 1.0E-8, "switching away from a charge left the player rooted");
        resetPlayer(fake);

        fake.moveTo(spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5, 0.0f, 0.0f);
        if ((fake.tickCount & 1) != 0) fake.tickCount++;
        int startTick = fake.tickCount;
        double baseSpeed = fake.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double baseKnockback = fake.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        double anchorX = fake.getX();
        double anchorY = fake.getY();
        double anchorZ = fake.getZ();
        ItemStack sword = makeTool(TinkerTools.sword.get(), Modifiers.UNBURNED_SOUL_ID);
        fake.setItemSlot(EquipmentSlot.MAINHAND, sword);
        ToolStack tool = ToolStack.from(sword);
        UnburnedSoulModifier modifier = new UnburnedSoulModifier();
        ModifierEntry entry = new ModifierEntry(Modifiers.UNBURNED_SOUL_ID, 1);
        // Targets are placed relative to the configured sigil radius at the scaled test power: inside the sigil,
        // outside the sigil but inside the 1.5x release blast, and beyond the blast.
        double playerX = spawn.getX() + 0.5;
        Zombie insideSigil = spawnTarget(level, playerX + sigilRadiusAtPower * 0.53, spawn.getY() + 1.0, spawn.getZ() + 0.5);
        if (insideSigil.getAttribute(Attributes.ARMOR) != null) insideSigil.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
        Zombie outsideSigil = spawnTarget(level, playerX + sigilRadiusAtPower * 1.22, spawn.getY() + 1.0, spawn.getZ() + 0.5);
        Zombie outsideBlast = spawnTarget(level, playerX + blastRadiusAtPower * 1.06, spawn.getY() + 1.0, spawn.getZ() + 0.5);
        Zombie critTarget = null;
        Ignis_Fireball_Entity fireball = null;
        Zombie lostTarget = null;
        Ignis_Fireball_Entity persistedFireball = null;
        try {
            InteractionResult use = sword.use(level, fake, InteractionHand.MAIN_HAND).getResult();
            check(use.consumesAction(), "right-click charge did not start");
            check(!fake.isUsingItem(), "main charge test must run with the client-discarded vanilla using state");
            check(UnburnedSoulModifier.isCharging(fake), "isCharging should be true right after use");
            check(fake.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1.0E-8, "root did not start immediately when charging began");
            check(Math.abs(fake.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - Math.min(1.0, baseKnockback + UnburnedSoulModifier.chargeKnockbackResistance())) < 1.0E-8, "charging did not add temporary knockback resistance");
            LivingHurtEvent event = new LivingHurtEvent(fake, DamageSource.GENERIC, 20.0f);
            MinecraftForge.EVENT_BUS.post(event);
            check(Math.abs(event.getAmount() - 20.0f * chargeDamageMultiplier) < 0.001f, "charging damage multiplier differs: expected " + (20.0f * chargeDamageMultiplier) + ", got " + event.getAmount());

            // A horizontal root, not a position freeze: jumping/falling remains vertical and smooth, while horizontal
            // drift is pulled back to the anchor and horizontal velocity is cleared. Rotation stays client-owned.
            fake.moveTo(anchorX + 1.0, anchorY + 0.7, anchorZ - 0.4, 37.5f, 18.25f);
            fake.setDeltaMovement(0.4, 0.3, 0.2);
            UnburnedSoulModifier.tickCharging(fake);
            check(Math.abs(fake.getX() - anchorX) < 1.0E-8 && Math.abs(fake.getZ() - anchorZ) < 1.0E-8, "horizontal jump/knockback displacement was not pulled back by the server root");
            check(Math.abs(fake.getY() - (anchorY + 0.7)) < 1.0E-8, "the root froze the player's vertical position in the air");
            check(Math.abs(fake.getDeltaMovement().x) < 1.0E-8 && Math.abs(fake.getDeltaMovement().z) < 1.0E-8 && Math.abs(fake.getDeltaMovement().y - 0.3) < 1.0E-8, "the horizontal root cleared vertical jump/fall velocity or left horizontal drift");
            check(Math.abs(fake.getYRot() - 37.5f) < 0.001f && Math.abs(fake.getXRot() - 18.25f) < 0.001f, "the server root reset the player's look rotation");
            fake.moveTo(anchorX, anchorY, anchorZ, 37.5f, 18.25f);
            fake.setDeltaMovement(Vec3.ZERO);

            // 1.4 seconds: still charging and rooted, but no sigil or periodic pulse exists yet.
            advanceHeldCharge(fake, sword, startTick, startTick + SoulFlameEffects.minChargeTicks() - 1);
            check(!SoulSigilManager.hasCharge(fake.getUUID()), "sigil manager created a charge before 1.5 seconds");
            check(findChargeSigil(level, fake) == null, "visual sigil appeared before 1.5 seconds");
            check(fake.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1.0E-8, "root did not persist through the wait for sigil appearance");

            // Exactly 1.5 seconds: the real Cataclysm sigil appears at the anchored position.
            advanceHeldCharge(fake, sword, startTick, startTick + SoulFlameEffects.minChargeTicks());
            check(SoulSigilManager.hasCharge(fake.getUUID()), "charging did not create the Cataclysm flame sigil at 1.5 seconds");
            Flame_Strike_Entity sigil = findChargeSigil(level, fake);
            check(sigil != null && sigil.isSoul() && sigil.isWaiting(), "charge effect is not the real blue waiting Flame Strike sigil");
            check(sigil.getDuration() == 0 && sigil.getWaitTime() == Integer.MAX_VALUE, "charge sigil must stay in waiting state so only the custom pulse damages");
            check(Math.abs(sigil.getRadius() - minimumSigilRadius) < 0.01f, "1.5-second sigil has the wrong initial radius: " + sigil.getRadius());
            check(Math.abs(sigil.getX() - anchorX) < 0.001 && Math.abs(sigil.getY() - (anchorY + SoulSigilManager.sigilYOffset())) < 0.001 && Math.abs(sigil.getZ() - anchorZ) < 0.001, "charge sigil did not appear at the anchored position");

            long brandSeed = 0L;
            long noBrandSeed = 0L;
            boolean foundBrand = false;
            boolean foundNoBrand = false;
            for (int i = 0; i < 1000 && !(foundBrand && foundNoBrand); i++) {
                long seed = 0x9E3779B97F4A7C15L * (i + 1);
                if (new Random(seed).nextFloat() < SoulSigilManager.brandChance()) {
                    brandSeed = seed;
                    foundBrand = true;
                } else {
                    noBrandSeed = seed;
                    foundNoBrand = true;
                }
            }
            check(foundBrand && foundNoBrand, "could not find deterministic brand roll seeds");

            // First pulse at appearance: 3 damage; a successful roll adds exactly one brand stack.
            float insideBefore = insideSigil.getHealth();
            float outsideBefore = outsideSigil.getHealth();
            float beyondBefore = outsideBlast.getHealth();
            insideSigil.invulnerableTime = 0;
            insideSigil.getRandom().setSeed(brandSeed);
            SoulSigilManager.tickPlayer(fake);
            check(Math.abs(insideSigil.getHealth() - (insideBefore - SoulSigilManager.damagePerPulse())) < 0.001f, "first charge pulse should deal exactly 3 damage, drop=" + (insideBefore - insideSigil.getHealth()));
            check(outsideSigil.getHealth() == outsideBefore && outsideBlast.getHealth() == beyondBefore, "charge damage used the wrong stationary footprint");
            check(CataclysmCompat.brandLevel(insideSigil) == 1, "a successful 15% brand roll did not add its first Blazing Brand stack");
            float afterFirstPulse = insideSigil.getHealth();
            advanceHeldCharge(fake, sword, startTick, startTick + SoulFlameEffects.minChargeTicks() + SoulSigilManager.damageIntervalTicks() - 1);
            insideSigil.invulnerableTime = 0;
            SoulSigilManager.tickPlayer(fake);
            check(insideSigil.getHealth() == afterFirstPulse, "charge damage repeated before the 0.5-second interval elapsed");
            check(CataclysmCompat.brandLevel(insideSigil) == 1, "brand changed on a tick without a damage pulse");
            advanceHeldCharge(fake, sword, startTick, startTick + SoulFlameEffects.minChargeTicks() + SoulSigilManager.damageIntervalTicks());
            insideSigil.invulnerableTime = 0;
            insideSigil.getRandom().setSeed(noBrandSeed);
            SoulSigilManager.tickPlayer(fake);
            check(Math.abs(insideSigil.getHealth() - (afterFirstPulse - SoulSigilManager.damagePerPulse())) < 0.001f, "second 0.5-second pulse should deal exactly 3 damage, drop=" + (afterFirstPulse - insideSigil.getHealth()));
            check(CataclysmCompat.brandLevel(insideSigil) == 1, "a failed 15% brand roll still added a Blazing Brand stack");

            // Grow to the scaled test power tier, then try to jump 7 blocks away. The horizontal root must pull X/Z back,
            // keep vertical displacement/velocity, preserve look angles and keep the sigil at its fixed anchor.
            advanceHeldCharge(fake, sword, startTick, startTick + powerTick);
            check(Math.abs(sigil.getRadius() - sigilRadiusAtPower) < 0.01f, "charge sigil radius does not scale with charge: " + sigil.getRadius());
            double displacedX = anchorX + 7.0;
            double displacedY = anchorY + 0.6;
            double displacedZ = anchorZ - 1.25;
            fake.moveTo(displacedX, displacedY, displacedZ, 37.5f, 18.25f);
            fake.setDeltaMovement(0.4, 0.3, 0.2);
            UnburnedSoulModifier.tickCharging(fake);
            check(Math.abs(fake.getX() - anchorX) < 1.0E-8 && Math.abs(fake.getZ() - anchorZ) < 1.0E-8, "horizontal server root did not reverse a seven-block displacement");
            check(Math.abs(fake.getY() - displacedY) < 1.0E-8, "server root froze vertical displacement after the sigil appeared");
            check(Math.abs(fake.getDeltaMovement().x) < 1.0E-8 && Math.abs(fake.getDeltaMovement().z) < 1.0E-8 && Math.abs(fake.getDeltaMovement().y - 0.3) < 1.0E-8, "server root cleared vertical velocity or left horizontal drift after the sigil appeared");
            check(Math.abs(fake.getYRot() - 37.5f) < 0.001f && Math.abs(fake.getXRot() - 18.25f) < 0.001f, "server root changed the displaced player's look rotation");
            check(fake.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1.0E-8 && Math.abs(fake.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - Math.min(1.0, baseKnockback + UnburnedSoulModifier.chargeKnockbackResistance())) < 1.0E-8, "root modifiers did not persist on the anchored player");
            check(Math.abs(sigil.getX() - anchorX) < 0.001 && Math.abs(sigil.getY() - (anchorY + SoulSigilManager.sigilYOffset())) < 0.001 && Math.abs(sigil.getZ() - anchorZ) < 0.001, "sigil moved instead of staying at the manifestation anchor");

            // A pulse still lands around the fixed sigil footprint.
            float displacedPulseBefore = insideSigil.getHealth();
            insideSigil.invulnerableTime = 0;
            insideSigil.getRandom().setSeed(noBrandSeed);
            SoulSigilManager.tickPlayer(fake);
            check(Math.abs(insideSigil.getHealth() - (displacedPulseBefore - SoulSigilManager.damagePerPulse())) < 0.001f, "the stationary sigil stopped damaging its own footprint while the player was rooted");
            check(CataclysmCompat.brandLevel(insideSigil) == 1, "rooted pulse changed brand without a successful roll");

            float blastBefore = outsideSigil.getHealth();
            float beyondBlastBefore = outsideBlast.getHealth();
            float fakeBefore = fake.getHealth();
            // The client sent no RELEASE_USE_ITEM. Stop heartbeats and let the server detect release by timeout.
            for (int t = startTick + powerTick + 1; t <= startTick + powerTick + UnburnedSoulModifier.holdTimeoutTicks(); t++) {
                fake.tickCount = t;
                UnburnedSoulModifier.tickCharging(fake);
                check(UnburnedSoulModifier.isCharging(fake), "release arrived before the full hold timeout at tick " + t);
            }
            fake.tickCount = startTick + powerTick + UnburnedSoulModifier.holdTimeoutTicks() + 1;
            UnburnedSoulModifier.tickCharging(fake);
            check(!UnburnedSoulModifier.isCharging(fake), "server-detected release did not clear the charging state");
            check(Math.abs(fake.getAttributeValue(Attributes.MOVEMENT_SPEED) - baseSpeed) < 1.0E-8, "server-detected release did not restore the player's movement speed");
            check(Math.abs(fake.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - baseKnockback) < 1.0E-8, "server-detected release did not restore the player's knockback resistance");
            check(fake.getCooldowns().isOnCooldown(sword.getItem()), "charging did not apply the 200-tick cooldown");
            check(Math.abs(fake.getCooldowns().getCooldownPercent(sword.getItem(), 0.0f) - 1.0f) < 0.001f, "cooldown is not a full 10 seconds");
            check(!SoulSigilManager.hasCharge(fake.getUUID()) && sigil.isRemoved(), "release did not remove the charge sigil before the explosion");
            check(outsideSigil.getHealth() < blastBefore, "release explosion was not centered on the fixed sigil or did not reach 1.5x its radius");
            check(outsideBlast.getHealth() == beyondBlastBefore, "release explosion reached beyond 1.5x the sigil radius");
            check(fake.getHealth() == fakeBefore, "native release explosion damaged its player source");
            check(fake.getPersistentData().getLong(UnburnedSoulModifier.EMPOWERED_UNTIL) > level.getGameTime(), "empowered critical window not started");
            float power = fake.getPersistentData().getFloat(UnburnedSoulModifier.EMPOWERED_POWER);
            check(Math.abs(power - powerRatio) < 0.001f, "" + powerTick + " observed hold ticks should store power " + powerRatio + ", got " + power);

            fake.moveTo(anchorX, anchorY, anchorZ, 0.0f, 0.0f);
            fake.setDeltaMovement(Vec3.ZERO);
            critTarget = spawnTarget(level, spawn.getX() + 2.5, spawn.getY() + 1.0, spawn.getZ() + 2.5);
            float critBefore = critTarget.getHealth();
            ToolAttackContext critContext = new ToolAttackContext(fake, fake, InteractionHand.MAIN_HAND, critTarget, critTarget, true, 1.0f, false);
            modifier.afterMeleeHit(tool, entry, critContext, 1.0f);
            fireball = findSoulFireball(level, fake);
            check(fireball != null, "empowered critical did not summon Cataclysm's blue soul Ignis fireball");
            check(fireball.isSoul(), "summoned Ignis fireball is not using the blue soul texture variant");
            double holdOriginX = anchorX;
            double holdOriginY = anchorY + fake.getBbHeight() + SoulFlameEffects.fireballAboveHead();
            double holdOriginZ = anchorZ;
            check(Math.abs(fireball.getY() - holdOriginY) < 0.001, "soul fireball did not spawn two blocks above the player's head: y=" + fireball.getY());
            check(Math.abs(fireball.getX() - holdOriginX) < 0.001 && Math.abs(fireball.getZ() - holdOriginZ) < 0.001, "soul fireball did not spawn above the player");
            check(!fireball.getFired() && Math.abs(fireball.getDeltaMovement().x) < 1.0E-8 && Math.abs(fireball.getDeltaMovement().z) < 1.0E-8 && Math.abs(fireball.getDeltaMovement().y - SoulFlameEffects.fireballHoldRisePerTick()) < 1.0E-8, "soul fireball must start unarmed with only a slight upward drift");
            check(SoulFlameEffects.fireballLaunchDelayTicks() >= 2 && SoulFlameEffects.fireballHoldRiseTicks() == SoulFlameEffects.fireballLaunchDelayTicks() - 1, "fireball must rise during launch delay - 1 ticks");
            for (int i = 1; i < SoulFlameEffects.fireballLaunchDelayTicks(); i++) {
                // Mirror ServerLevel.tickNonPassenger: tickCount is incremented before Entity.tick.
                fireball.tickCount++;
                fireball.tick();
                SoulFlameEffects.tickDelayedFireballs(level);
                check(fireball.isAlive() && !fireball.getFired(), "soul fireball launched before 0.5 seconds at tick " + i);
                check(Math.abs(fireball.getX() - holdOriginX) < 1.0E-8 && Math.abs(fireball.getZ() - holdOriginZ) < 1.0E-8, "soul fireball drifted sideways during its launch delay at tick " + i);
                if (i <= SoulFlameEffects.fireballHoldRiseTicks()) {
                    double expectedY = holdOriginY + i * SoulFlameEffects.fireballHoldRisePerTick();
                    check(Math.abs(fireball.getY() - expectedY) < 1.0E-6, "soul fireball did not rise slightly on hold tick " + i + ": y=" + fireball.getY() + ", expected=" + expectedY);
                    check(Math.abs(fireball.getDeltaMovement().y - (i < SoulFlameEffects.fireballHoldRiseTicks() ? SoulFlameEffects.fireballHoldRisePerTick() : 0.0)) < 1.0E-8, "soul fireball vertical drift did not stop after 9 hold ticks");
                }
            }
            check(critTarget.getHealth() == critBefore, "target was hit while the soul fireball was still suspended");
            double holdTopY = fireball.getY();
            fireball.tickCount++;
            fireball.tick();
            SoulFlameEffects.tickDelayedFireballs(level);
            check(fireball.getFired() && fireball.getDeltaMovement().lengthSqr() > 0.0 && fireball.getDeltaMovement().y < 0.0, "soul fireball did not launch toward the target after 10 ticks");
            check(Math.abs(fireball.getY() - holdTopY) < 1.0E-8, "soul fireball kept rising on its launch tick instead of starting the downward strike");
            Vec3 launchAim = new Vec3(critTarget.getX() - fireball.getX(), critTarget.getY() + critTarget.getBbHeight() * 0.5 - fireball.getY(), critTarget.getZ() - fireball.getZ()).normalize();
            check(fireball.getDeltaMovement().normalize().dot(launchAim) > 0.999, "soul fireball launched in the wrong direction");
            for (int i = 0; i < 40 && !fireball.isRemoved(); i++) fireball.tick();
            check(critTarget.getHealth() < critBefore || !critTarget.isAlive(), "native blue soul fireball did not hit and damage the critical target");
            check(fireball.isRemoved(), "native blue soul fireball did not resolve its hit");

            // A second shot proves that server-stop bookkeeping, chunk reload, and a lost target never cancel the fireball.
            lostTarget = spawnTarget(level, spawn.getX() + 2.5, spawn.getY() + 1.0, spawn.getZ() - 1.5);
            Vec3 lastKnownAim = new Vec3(lostTarget.getX(), lostTarget.getY() + lostTarget.getBbHeight() * 0.5, lostTarget.getZ());
            ToolAttackContext secondCrit = new ToolAttackContext(fake, fake, InteractionHand.MAIN_HAND, lostTarget, lostTarget, true, 1.0f, false);
            modifier.afterMeleeHit(tool, entry, secondCrit, 1.0f);
            persistedFireball = findSoulFireball(level, fake);
            check(persistedFireball != null && persistedFireball != fireball, "second empowered critical did not summon a separate blue fireball");
            double persistedOriginY = persistedFireball.getY();
            int persistedEarly = Math.max(1, Math.min(4, SoulFlameEffects.fireballLaunchDelayTicks() - 2));
            for (int i = 1; i <= persistedEarly; i++) {
                persistedFireball.tickCount++;
                persistedFireball.tick();
                SoulFlameEffects.tickDelayedFireballs(level);
                check(persistedFireball.isAlive() && !persistedFireball.getFired(), "persisting fireball launched early at tick " + i);
                check(Math.abs(persistedFireball.getY() - (persistedOriginY + i * SoulFlameEffects.fireballHoldRisePerTick())) < 1.0E-6, "persisting fireball lost its gradual rise at tick " + i);
            }
            SoulFlameEffects.clearDelayedFireballTracking();
            check(persistedFireball.isAlive(), "server-stop bookkeeping clearing canceled a waiting fireball");
            SoulFlameEffects.restoreDelayedFireball(persistedFireball);
            check(persistedFireball.tickCount == persistedEarly, "reloaded fireball did not restore its save progress: " + persistedFireball.tickCount);
            lostTarget.discard();
            for (int i = persistedEarly + 1; i < SoulFlameEffects.fireballLaunchDelayTicks(); i++) {
                persistedFireball.tickCount++;
                persistedFireball.tick();
                SoulFlameEffects.tickDelayedFireballs(level);
                check(persistedFireball.isAlive() && !persistedFireball.getFired(), "reloaded fireball launched early or was canceled at tick " + i);
                check(Math.abs(persistedFireball.getY() - (persistedOriginY + i * SoulFlameEffects.fireballHoldRisePerTick())) < 1.0E-6, "reloaded fireball lost its gradual rise at tick " + i);
            }
            persistedFireball.tickCount++;
            persistedFireball.tick();
            SoulFlameEffects.tickDelayedFireballs(level);
            check(persistedFireball.isAlive(), "fireball was canceled instead of launching after its target disappeared");
            check(persistedFireball.getFired() && persistedFireball.getDeltaMovement().y < 0.0, "fireball with a lost target did not launch toward its last known position");
            Vec3 fallbackAim = lastKnownAim.subtract(persistedFireball.position()).normalize();
            check(persistedFireball.getDeltaMovement().normalize().dot(fallbackAim) > 0.999, "fireball with a lost target did not use its last known target position");

            InteractionResult blocked = modifier.onToolUse(tool, entry, fake, InteractionHand.MAIN_HAND, InteractionSource.RIGHT_CLICK);
            check(!blocked.consumesAction() && !UnburnedSoulModifier.isCharging(fake), "player could start another charge during the 10-second cooldown");
            fake.getCooldowns().removeCooldown(sword.getItem());
            fake.getPersistentData().remove(UnburnedSoulModifier.EMPOWERED_UNTIL);
            fake.getPersistentData().remove(UnburnedSoulModifier.EMPOWERED_POWER);
            InteractionResult shortUse = modifier.onToolUse(tool, entry, fake, InteractionHand.MAIN_HAND, InteractionSource.RIGHT_CLICK);
            check(shortUse.consumesAction() && UnburnedSoulModifier.isCharging(fake), "short-charge cooldown test could not start charging");
            int shortStart = fake.tickCount;
            int shortHold = Math.max(1, minCharge - 5);
            for (int t = shortStart + 1; t <= shortStart + shortHold; t++) {
                fake.tickCount = t;
                if ((t - shortStart) % UnburnedSoulModifier.holdRequestIntervalTicks() == 0) {
                    InteractionResult refresh = modifier.onToolUse(tool, entry, fake, InteractionHand.MAIN_HAND, InteractionSource.RIGHT_CLICK);
                    check(refresh.consumesAction() && UnburnedSoulModifier.isCharging(fake), "short-charge heartbeat restarted the charge");
                }
                UnburnedSoulModifier.tickCharging(fake);
            }
            check(UnburnedSoulModifier.isCharging(fake) && !SoulSigilManager.hasCharge(fake.getUUID()), "a " + shortHold + "-tick hold left the wrong charge state");
            for (int t = shortStart + shortHold + 1; t <= shortStart + shortHold + UnburnedSoulModifier.holdTimeoutTicks(); t++) {
                fake.tickCount = t;
                UnburnedSoulModifier.tickCharging(fake);
                check(UnburnedSoulModifier.isCharging(fake), "short charge ended before its hold timeout at tick " + t);
            }
            fake.tickCount = shortStart + shortHold + UnburnedSoulModifier.holdTimeoutTicks() + 1;
            UnburnedSoulModifier.tickCharging(fake);
            check(!UnburnedSoulModifier.isCharging(fake), "short charge was not cleared by the hold timeout");
            check(fake.getCooldowns().isOnCooldown(sword.getItem()), "even a short released charge must apply the 10-second cooldown");
            check(!SoulSigilManager.hasCharge(fake.getUUID()), "a charge below 1.5 seconds left a sigil behind");
            check(fake.getPersistentData().getLong(UnburnedSoulModifier.EMPOWERED_UNTIL) == 0L, "short charge below 1.5s must not trigger the explosion or empowerment");
            check(Math.abs(fake.getAttributeValue(Attributes.MOVEMENT_SPEED) - baseSpeed) < 1.0E-8, "short charge cleanup did not restore movement speed");
            check(Math.abs(fake.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - baseKnockback) < 1.0E-8, "short charge cleanup did not restore knockback resistance");
        } finally {
            SoulSigilManager.clearAll();
            SoulFlameEffects.clearDelayedFireballTracking();
            UnburnedSoulModifier.clearChargeState(fake);
            if (fireball != null) fireball.discard();
            if (persistedFireball != null) persistedFireball.discard();
            if (lostTarget != null) lostTarget.discard();
            if (critTarget != null) critTarget.discard();
            insideSigil.discard();
            outsideSigil.discard();
            outsideBlast.discard();
            resetPlayer(fake);
        }
    }

    private static void testScorching(ServerLevel level, FakePlayer fake) {
        resetPlayer(fake);
        ItemStack chest = makeTool(TinkerTools.plateArmor.get(ArmorSlotType.CHESTPLATE).asItem(), Modifiers.SCORCHING_ATMOSPHERE_ID);
        fake.setItemSlot(EquipmentSlot.CHEST, chest);
        // Tinkers only sends its leggings-interact key packet when a Tinkers armor item is worn in the legs slot.
        // Wearing Tinkers leggings here makes this the exact server-side path used after TinkerControlPacket arrives.
        fake.setItemSlot(EquipmentSlot.LEGS, new ItemStack(TinkerTools.plateArmor.get(ArmorSlotType.LEGGINGS).asItem()));
        ScorchingAtmosphereModifier modifier = new ScorchingAtmosphereModifier();
        ModifierEntry entry = new ModifierEntry(Modifiers.SCORCHING_ATMOSPHERE_ID, 1);
        ToolStack tool = ToolStack.from(chest);
        check(ScorchingAtmosphereModifier.isEnabled(fake), "Scorching Atmosphere should default to enabled");
        check(!ScorchingAtmosphereModifier.hasWingFlag(tool), "fresh chestplate unexpectedly already carries the wing flag modifier");
        // The client rebuilds tic_volatile_data from the upgrade list; the data-driven carrier must be present there
        // for the client-side canElytraFly predicate to see ELYTRA. reconcile() adds it on the first server tick.
        ScorchingAtmosphereModifier.reconcile(fake);
        tool = ToolStack.from(chest);
        check(ScorchingAtmosphereModifier.hasWingFlag(tool), "reconcile did not add the data-driven wing flag carrier");
        check(ModifierManager.getValue(Modifiers.SCORCHING_ATMOSPHERE_WINGS_ID) instanceof ComposableModifier,
                "wing flag carrier must be a data-driven composable modifier available on clients as well");
        // Prove the data-driven path alone: a chestplate that only has the wing carrier in its upgrade list must get
        // the same volatile flag from the dynamic tconstruct:volatile_flag module that the client-side rebuild runs.
        ItemStack carrierOnly = makeStableTool(TinkerTools.plateArmor.get(ArmorSlotType.CHESTPLATE).asItem(), new ModifierId[0], new int[0]);
        ToolStack carrierTool = ToolStack.from(carrierOnly);
        carrierTool.addModifier(Modifiers.SCORCHING_ATMOSPHERE_WINGS_ID, 1);
        check(carrierOnly.getItem().canElytraFly(carrierOnly, fake),
                "data-driven wing flag module did not rebuild the ELYTRA flag by itself");
        check(!modifier.elytraFlightTick(tool, entry, fake, 1), "enabled state should keep flying");
        check(chest.getItem().canElytraFly(chest, fake), "volatile ELYTRA flag missing; armor cannot start elytra flight");
        // In Creative, vanilla gives jump to double-tap flight before elytra. Enabled Scorching must hand the jump key
        // to the wing by temporarily clearing mayfly/flying; disabling it must give creative mayfly back.
        fake.setGameMode(GameType.CREATIVE);
        fake.getAbilities().mayfly = true;
        fake.getAbilities().flying = true;
        ScorchingAtmosphereModifier.syncCreativeFlight(fake);
        check(!fake.getAbilities().mayfly && !fake.getAbilities().flying, "enabled Scorching did not yield creative flight to the elytra");
        check(chest.getItem().canElytraFly(chest, fake), "creative handoff lost the ELYTRA flag needed to start the wing");
        check(InteractionHandler.startArmorInteract(fake, EquipmentSlot.LEGS, TooltipKey.NORMAL), "Tinkers leggings did not accept the armor-interact call");
        check(!ScorchingAtmosphereModifier.isEnabled(fake), "server-side Tinkers leggings-interact bridge should toggle Scorching Atmosphere off");
        check(!ScorchingAtmosphereModifier.hasWingFlag(ToolStack.from(chest)), "disabling the wing did not remove the client-visible ELYTRA flag carrier");
        check(!chest.getItem().canElytraFly(chest, fake), "disabled wing still exposes ELYTRA to the client-side canElytraFly check");
        check(fake.getAbilities().mayfly && !fake.getAbilities().flying, "disabling Scorching did not restore creative mayfly");
        check(modifier.elytraFlightTick(ToolStack.from(chest), entry, fake, 2), "disabled state should stop flying");
        check(InteractionHandler.startArmorInteract(fake, EquipmentSlot.LEGS, TooltipKey.NORMAL), "Tinkers leggings did not accept the second armor-interact call");
        check(ScorchingAtmosphereModifier.isEnabled(fake), "server-side Tinkers leggings-interact bridge should toggle Scorching Atmosphere back on");
        check(ScorchingAtmosphereModifier.hasWingFlag(ToolStack.from(chest)), "re-enabling the wing did not restore the client-visible ELYTRA flag carrier");
        check(!fake.getAbilities().mayfly && !fake.getAbilities().flying, "re-enabling Scorching in creative did not hand jump back to the wing");
        check(chest.getItem().canElytraFly(chest, fake), "re-enabled wing did not restore the ELYTRA flag");
        check(!modifier.elytraFlightTick(ToolStack.from(chest), entry, fake, 3), "re-enabled state should keep flying");
        resetPlayer(fake);
    }

    private static void testLavaWalker(ServerLevel level, FakePlayer fake, BlockPos spawn) {
        resetPlayer(fake);
        Block melting = LavaWalkerManager.meltingNetherrack();
        check(melting != null, "Cataclysm's melting_netherrack block is not registered; 1.18.2-style Lava Walker cannot work");
        BlockState meltingState = melting.defaultBlockState();

        int radius = LavaWalkerManager.transformRadius();
        BlockPos center = new BlockPos(spawn.getX() + 30, 0, spawn.getZ() + 30);
        // Build the temporary pool high in the air so terrain and wandering mobs cannot affect the conversion set.
        int floorY = 200;
        BlockPos under = new BlockPos(center.getX(), floorY, center.getZ());
        Map<BlockPos, BlockState> saved = new HashMap<>();
        Zombie obstructing = null;
        try {
            // A clean 11x11 lava pool: source lava at the feet layer, air above, so the conversion set is deterministic.
            for (int dx = -radius - 1; dx <= radius + 1; dx++) {
                for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                    BlockPos base = new BlockPos(center.getX() + dx, floorY, center.getZ() + dz);
                    setTestBlock(level, saved, base, Blocks.LAVA.defaultBlockState());
                    setTestBlock(level, saved, base.above(), Blocks.AIR.defaultBlockState());
                    setTestBlock(level, saved, base.above(2), Blocks.AIR.defaultBlockState());
                }
            }
            // The individual exclusions Cataclysm 1.18.2's server event enforces on every candidate block: a lid above,
            // flowing (non-source) lava and an entity occupying the block. Water is checked separately below so that
            // its lava-neighbour reaction cannot interfere with the expected conversion set.
            BlockPos blockedAbove = new BlockPos(center.getX() + 1, floorY, center.getZ());
            BlockPos flowingLava = new BlockPos(center.getX(), floorY, center.getZ() + 1);
            BlockPos obstructed = new BlockPos(center.getX() - 1, floorY, center.getZ());
            setTestBlock(level, saved, blockedAbove.above(), Blocks.STONE.defaultBlockState());
            setTestBlock(level, saved, flowingLava, Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 2));
            obstructing = spawnTarget(level, obstructed.getX() + 0.5, floorY + 0.2, obstructed.getZ() + 0.5);

            fake.moveTo(center.getX() + 0.5, floorY + 1.0, center.getZ() + 0.5, 0.0f, 0.0f);
            check(fake.getX() == center.getX() + 0.5 && fake.getY() == floorY + 1.0 && fake.getZ() == center.getZ() + 0.5, "test setup: fake did not move to the lava pool: " + new Vec3(fake.getX(), fake.getY(), fake.getZ()) + " want " + center + " floorY " + floorY);
            fake.setDeltaMovement(Vec3.ZERO);
            fake.setOnGround(true);

            ItemStack leggings = makeTool(TinkerTools.plateArmor.get(ArmorSlotType.LEGGINGS).asItem(), Modifiers.LAVA_WALKER_ID);
            fake.setItemSlot(EquipmentSlot.LEGS, leggings);
            check(!LavaWalkerModifier.isActive(fake), "Lava Walker must not activate from the leggings slot");
            LavaWalkerManager.tick(fake);
            check(level.getBlockState(under).is(Blocks.LAVA), "legs-only Lava Walker converted lava");

            ItemStack boots = makeTool(TinkerTools.plateArmor.get(ArmorSlotType.BOOTS).asItem(), Modifiers.LAVA_WALKER_ID);
            fake.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            fake.setItemSlot(EquipmentSlot.FEET, boots);
            check(LavaWalkerModifier.isActive(fake), "Lava Walker did not activate from worn boots");

            fake.getAbilities().flying = true;
            check(!LavaWalkerModifier.isActive(fake), "creative flight must disable Lava Walker");
            LavaWalkerManager.tick(fake);
            check(level.getBlockState(under).is(Blocks.LAVA), "creative flight must not convert lava");
            fake.getAbilities().flying = false;
            fake.setNoGravity(true);
            check(!LavaWalkerModifier.isActive(fake), "no-gravity must disable Lava Walker");
            fake.setNoGravity(false);

            fake.setShiftKeyDown(true);
            check(!LavaWalkerModifier.isActive(fake), "sneaking must disable Lava Walker");
            LavaWalkerManager.tick(fake);
            check(level.getBlockState(under).is(Blocks.LAVA), "sneaking must not convert lava");
            fake.setShiftKeyDown(false);

            fake.setOnGround(false);
            LavaWalkerManager.tick(fake);
            check(level.getBlockState(under).is(Blocks.LAVA), "airborne Lava Walker must not convert lava");
            fake.setOnGround(true);

            Set<BlockPos> expected = new HashSet<>();
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos pos = new BlockPos(center.getX() + dx, floorY, center.getZ() + dz);
                    if (pos.closerToCenterThan(new Vec3(fake.getX(), fake.getY(), fake.getZ()), radius) && !pos.equals(blockedAbove)
                            && !pos.equals(flowingLava) && !pos.equals(obstructed)) {
                        expected.add(pos);
                    }
                }
            }
            double beforeX = fake.getX(), beforeY = fake.getY(), beforeZ = fake.getZ();
            LavaWalkerManager.tick(fake);
            check(fake.getX() == beforeX && fake.getY() == beforeY && fake.getZ() == beforeZ,
                    "1.18.2-style Lava Walker must not teleport or move the player");
            check(fake.getDeltaMovement().lengthSqr() == 0.0, "Lava Walker must not change the player's motion");

            Set<BlockPos> converted = new HashSet<>();
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos pos = new BlockPos(center.getX() + dx, floorY, center.getZ() + dz);
                    if (level.getBlockState(pos).equals(meltingState)) converted.add(pos);
                }
            }
            check(converted.equals(expected), "Lava Walker shelf differs from the Cataclysm 1.18.2 conversion set: expected "
                    + expected.size() + ", got " + converted.size());
            for (BlockPos pos : expected) {
                check(level.getBlockTicks().hasScheduledTick(pos, melting), "melting netherrack was not scheduled to melt back at " + pos);
            }
            check(level.getBlockState(blockedAbove).is(Blocks.LAVA), "lava with a block above must not be converted");
            check(level.getBlockState(flowingLava).getValue(LiquidBlock.LEVEL) == 2, "flowing lava must not be converted");
            check(level.getBlockState(obstructed).is(Blocks.LAVA), "lava occupied by an entity must not be converted");

            // Water is never a conversion target: a water source placed in the candidate layer must stay water.
            setTestBlock(level, saved, under, Blocks.WATER.defaultBlockState());
            LavaWalkerManager.tick(fake);
            check(level.getBlockState(under).is(Blocks.WATER), "water must not be converted");

            // Removing the lid exposes one more source block: sneaking still blocks the conversion, standing converts it.
            setTestBlock(level, saved, blockedAbove.above(), Blocks.AIR.defaultBlockState());
            fake.setShiftKeyDown(true);
            LavaWalkerManager.tick(fake);
            check(level.getBlockState(blockedAbove).is(Blocks.LAVA), "sneaking wearer must not convert newly exposed lava");
            fake.setShiftKeyDown(false);
            LavaWalkerManager.tick(fake);
            check(level.getBlockState(blockedAbove).equals(meltingState), "reactivated Lava Walker did not convert the unblocked lava: state=" + level.getBlockState(blockedAbove) + " active=" + LavaWalkerModifier.isActive(fake) + " onGround=" + fake.isOnGround() + " shift=" + fake.isShiftKeyDown() + " above=" + level.getBlockState(blockedAbove.above()) + " inRadius=" + blockedAbove.closerToCenterThan(new Vec3(fake.getX(), fake.getY(), fake.getZ()), radius) + " pos=" + new Vec3(fake.getX(), fake.getY(), fake.getZ()) + " blockedAbove=" + blockedAbove + " expected=" + expected.size() + " converted=" + converted.size());

            fake.setRemainingFireTicks(300);
            LivingAttackEvent protectedAttack = new LivingAttackEvent(fake, DamageSource.LAVA, 4.0f);
            MinecraftForge.EVENT_BUS.post(protectedAttack);
            check(protectedAttack.isCanceled(), "active Lava Walker did not cancel a lava damage event");
            check(fake.getRemainingFireTicks() == 0, "active Lava Walker did not clear the fire ticks set by lavaHurt");
            fake.setShiftKeyDown(true);
            LivingAttackEvent sneakAttack = new LivingAttackEvent(fake, DamageSource.LAVA, 4.0f);
            MinecraftForge.EVENT_BUS.post(sneakAttack);
            check(!sneakAttack.isCanceled(), "sneaking must allow normal lava damage and sinking");
            fake.setShiftKeyDown(false);
        } finally {
            if (obstructing != null) obstructing.discard();
            for (Map.Entry<BlockPos, BlockState> entry : saved.entrySet()) {
                level.setBlock(entry.getKey(), entry.getValue(), 2);
            }
            fake.setShiftKeyDown(false);
            fake.setOnGround(false);
            resetPlayer(fake);
        }
    }

    private static void setTestBlock(ServerLevel level, Map<BlockPos, BlockState> saved, BlockPos pos, BlockState state) {
        saved.putIfAbsent(pos, level.getBlockState(pos));
        level.setBlock(pos, state, 2);
    }

    private static void testSoulForging(ServerLevel level, FakePlayer fake, BlockPos spawn) {
        resetPlayer(fake);
        fake.moveTo(spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5, 0.0f, 0.0f);
        ItemStack toolStack = makeTool(TinkerTools.pickaxe.get(), Modifiers.SOUL_FORGING_ID);
        fake.setItemSlot(EquipmentSlot.MAINHAND, toolStack);
        double radius = SoulForgingModifier.effectRadius();
        double baseX = spawn.getX() + 0.5;
        Zombie close = spawnTarget(level, baseX + Math.min(2.0, radius * 0.4), spawn.getY() + 1.0, spawn.getZ() + 0.5);
        Zombie expanded = spawnTarget(level, baseX + Math.max(0.5, radius - 1.0), spawn.getY() + 1.0, spawn.getZ() + 0.5);
        Zombie outside = spawnTarget(level, baseX + radius + 2.5, spawn.getY() + 1.0, spawn.getZ() + 0.5);
        try {
            check(radius > 0.0, "Soul Forging effect radius must be positive");
            float closeBefore = close.getHealth();
            float expandedBefore = expanded.getHealth();
            float outsideBefore = outside.getHealth();
            SoulForgingModifier modifier = new SoulForgingModifier();
            ModifierEntry entry = new ModifierEntry(Modifiers.SOUL_FORGING_ID, 1);
            BlockPos hitPos = new BlockPos(spawn.getX(), spawn.getY(), spawn.getZ());
            UseOnContext context = new UseOnContext(fake, InteractionHand.MAIN_HAND, new BlockHitResult(new Vec3(hitPos.getX() + 0.5, hitPos.getY() + 1.0, hitPos.getZ() + 0.5), Direction.UP, hitPos, false));
            InteractionResult result = modifier.afterBlockUse(ToolStack.from(toolStack), entry, context, InteractionSource.RIGHT_CLICK);
            check(result.consumesAction(), "Soul Forging block interaction did not consume");
            check(close.getHealth() < closeBefore || !close.isAlive(), "Soul Forging quake did not hurt close target");
            check(expanded.getHealth() < expandedBefore || !expanded.isAlive(), "Soul Forging radius did not reach a target near its configured edge");
            check(outside.getHealth() == outsideBefore, "Soul Forging reached past its configured radius: outside target was hurt");
            check(fake.getCooldowns().isOnCooldown(toolStack.getItem()), "Soul Forging cooldown missing");
        } finally { close.discard(); expanded.discard(); outside.discard(); resetPlayer(fake); }
    }

    private static void testMonstrous(ServerLevel level, FakePlayer fake, BlockPos spawn) {
        resetPlayer(fake);
        fake.moveTo(spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5, 0.0f, 0.0f);
        fake.setHealth(4.0f);
        ItemStack helmet = makeTool(TinkerTools.plateArmor.get(ArmorSlotType.HELMET).asItem(), Modifiers.MONSTROUS_ID);
        fake.setItemSlot(EquipmentSlot.HEAD, helmet);
        double radius = MonstrousModifier.effectRadius();
        double baseX = spawn.getX() + 0.5;
        Zombie close = spawnTarget(level, baseX + Math.min(2.0, radius * 0.4), spawn.getY() + 1.0, spawn.getZ() + 0.5);
        Zombie expanded = spawnTarget(level, baseX + Math.max(0.5, radius - 1.0), spawn.getY() + 1.0, spawn.getZ() + 0.5);
        Zombie outside = spawnTarget(level, baseX + radius + 2.5, spawn.getY() + 1.0, spawn.getZ() + 0.5);
        try {
            check(MonstrousModifier.explosionPower() >= 0.0f, "Monstrous explosion power must not be negative");
            check(radius > 0.0, "Monstrous effect radius must be positive");
            float closeBefore = close.getHealth();
            float expandedBefore = expanded.getHealth();
            float outsideBefore = outside.getHealth();
            MonstrousModifier modifier = new MonstrousModifier();
            ModifierEntry entry = new ModifierEntry(Modifiers.MONSTROUS_ID, 1);
            modifier.onInventoryTick(ToolStack.from(helmet), entry, level, fake, 3, false, true, helmet);
            check(close.getHealth() < closeBefore || !close.isAlive(), "Monstrous blast did not hurt close target");
            check(expanded.getHealth() < expandedBefore || !expanded.isAlive(), "Monstrous radius did not reach a target near its configured edge");
            check(outside.getHealth() == outsideBefore, "Monstrous reached past its configured radius: outside target was hurt");
            check(fake.hasEffect(CataclysmCompat.monstrous()), "Monstrous effect was not applied");
            check(fake.getPersistentData().getLong("tinkers_cataclysm:monstrous_cooldown_until") > level.getGameTime(), "Monstrous cooldown was not stored");
        } finally { close.discard(); expanded.discard(); outside.discard(); resetPlayer(fake); }
    }
}
