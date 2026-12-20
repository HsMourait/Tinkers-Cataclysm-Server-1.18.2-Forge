from pathlib import Path
import json, struct, sys, zipfile

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / 'src' / 'main' / 'resources'
PACK = ROOT / 'resourcepack'
MOD = 'tinkers_cataclysm'
errors = []

def load(path):
    try:
        return json.loads(path.read_text(encoding='utf-8'))
    except Exception as exc:
        errors.append(f'{path.relative_to(ROOT)}: {exc}')
        return {}

def expect(cond, msg):
    if not cond:
        errors.append(msg)

def inputs(pairs):
    return [{'item': item} if count == 1 else {'item': item, 'amount_needed': count} for item, count in pairs]

MODIFIER_SPECS = {
    'burning_blood': ('abilities', {'tag': f'{MOD}:burning_blood_applicable'}, 1, [
        ('cataclysm:ignitium_ingot', 1), ('minecraft:enchanted_golden_apple', 1), ('minecraft:golden_apple', 32),
        ('minecraft:blaze_rod', 64), ('minecraft:glowstone_dust', 64)]),
    'unburned_soul': ('abilities', {'tag': 'tconstruct:modifiable/melee/primary'}, 1, [
        ('cataclysm:ignitium_ingot', 1), ('cataclysm:the_incinerator', 1), ('cataclysm:bulwark_of_the_flame', 1)]),
    'molten_flame': ('abilities', {'tag': 'tconstruct:modifiable/armor/worn'}, 1, [
        ('cataclysm:ignitium_ingot', 1), ('cataclysm:burning_ashes', 1), ('minecraft:netherite_ingot', 8)]),
    'lava_sight': ('upgrades', {'tag': 'tconstruct:modifiable/armor/helmets'}, 1, [
        ('cataclysm:ignitium_helmet', 1), ('minecraft:pufferfish', 1), ('minecraft:carrot', 1)]),
    'scorching_atmosphere': ('upgrades', {'tag': 'tconstruct:modifiable/armor/chestplate'}, 1, [
        ('cataclysm:ignitium_elytra_chestplate', 1), ('minecraft:amethyst_shard', 16), ('minecraft:redstone', 32)]),
    'fire_ring': ('upgrades', {'tag': 'tconstruct:modifiable/armor/leggings'}, 1, [
        ('cataclysm:ignitium_leggings', 1), ('minecraft:magma_block', 16), ('minecraft:blaze_powder', 32)]),
    'lava_walker': ('abilities', {'tag': 'tconstruct:modifiable/armor/boots'}, 1, [
        ('cataclysm:ignitium_boots', 1), ('minecraft:phantom_membrane', 8), ('minecraft:netherite_scrap', 8)]),
    'monstrous': ('abilities', {'tag': 'tconstruct:modifiable/armor/helmets'}, 1, [
        ('cataclysm:monstrous_horn', 1), ('minecraft:golden_apple', 1), ('minecraft:golden_carrot', 1),
        ('minecraft:glistering_melon_slice', 1), ('minecraft:nether_wart', 1)]),
    'soul_forging': ('abilities', {'tag': 'tconstruct:modifiable/interactable/right'}, 1, [
        ('cataclysm:infernal_forge', 1), ('minecraft:iron_block', 1), ('minecraft:gold_block', 1),
        ('minecraft:copper_block', 1), ('minecraft:netherite_block', 1)]),
    'void_erosion': ('upgrades', {'tag': 'tconstruct:modifiable/melee/primary'}, 5, [
        ('cataclysm:void_core', 1), ('cataclysm:void_jaw', 24), ('minecraft:ender_pearl', 16)]),
}
ALL_MODIFIERS = ['cataclysm', 'blazing_soul', 'mania', *MODIFIER_SPECS.keys()]

# Canonical text: the user's final zh_cn wording plus the synchronized en_us translation.
EXPECTED_LOCALES = load(ROOT / 'tools' / 'expected_locales.json')

# 1. Recipes: exactly ten ModifierRecipe JSON files plus one material assignment. No fluid or smeltery recipes.
recipe_dir = RES / 'data' / MOD / 'recipes'
recipe_files = sorted(recipe_dir.rglob('*.json'))
expect(len(recipe_files) == 11, f'expected 11 recipe JSON files, got {len(recipe_files)}')
recipes = {p.relative_to(recipe_dir).as_posix(): load(p) for p in recipe_files}
expected_material = 'tools/materials/ignitium/ingot.json'
expect(expected_material in recipes, f'missing material assignment recipe {expected_material}')
material_recipe = recipes.get(expected_material, {})
expect(material_recipe == {
    'type': 'tconstruct:material', 'ingredient': {'item': 'cataclysm:ignitium_ingot'},
    'value': 1, 'needed': 1, 'material': f'{MOD}:ignitium'
}, f'ignitium material recipe differs: {material_recipe}')
for path in recipes:
    expect('smeltery' not in path and 'casting' not in path and 'melting' not in path, f'fluid/smeltery recipe must not exist: {path}')

for name, (slot, tools, max_level, pairs) in MODIFIER_SPECS.items():
    folder = 'ability' if slot == 'abilities' else 'upgrade'
    key = f'tools/modifiers/{folder}/{name}.json'
    expect(key in recipes, f'missing modifier recipe {key}')
    r = recipes.get(key, {})
    expect(r.get('type') == 'tconstruct:modifier', f'{name}: wrong recipe type')
    actual_inputs = [{k: v for k, v in item.items() if k in ('item', 'amount_needed')} for item in r.get('inputs', [])]
    expect(actual_inputs == inputs(pairs), f'{name}: inputs differ: {actual_inputs}')
    expect(r.get('tools') == tools, f'{name}: tools restriction differs: {r.get("tools")}')
    expect(r.get('slots') == {slot: 1}, f'{name}: slots differ: {r.get("slots")}')
    expect(r.get('max_level') == max_level, f'{name}: max_level should be {max_level}')
    expect(r.get('result') == {'name': f'{MOD}:{name}', 'level': 1}, f'{name}: result differs')

# 2. Material: native Part Builder material, tier 1, with the six stat types and the 0.2.14 tuned values.
definition = load(RES / 'data' / MOD / 'tinkering' / 'materials' / 'definition' / 'ignitium.json')
expect(definition == {'craftable': True, 'tier': 1, 'sortOrder': 110, 'hidden': False}, f'ignitium must be craftable and tier 1: {definition}')
stats = load(RES / 'data' / MOD / 'tinkering' / 'materials' / 'stats' / 'ignitium.json').get('stats', {})
expect(set(stats) == {'tconstruct:head', 'tconstruct:handle', 'tconstruct:extra', 'tconstruct:repair_kit', 'tconstruct:limb', 'tconstruct:grip'}, f'unexpected ignitium stat types: {sorted(stats)}')
expect(stats.get('tconstruct:head') == {'durability': 1650, 'miningSpeed': 8, 'harvestTier': 'minecraft:netherite', 'attack': 4},
       f'head stats differ from the tuned values: {stats.get("tconstruct:head")}')
expect(stats.get('tconstruct:handle') == {'durability': 1.2, 'miningSpeed': 1.5, 'attackSpeed': 0.85, 'attackDamage': 1.35}, 'handle stats differ from the tuned values')
expect(stats.get('tconstruct:extra') == {}, 'extra stats must stay empty')
expect(stats.get('tconstruct:repair_kit') == {'durability': 825}, 'repair kit stats differ from the tuned values')
expect(stats.get('tconstruct:limb') == {'durability': 1650, 'drawSpeed': -0.4, 'velocity': 0.3, 'accuracy': 0}, 'limb stats differ from the tuned values')
expect(stats.get('tconstruct:grip') == {'durability': 1.2, 'accuracy': 0, 'meleeAttack': 4}, 'grip stats differ from the tuned values')
traits = load(RES / 'data' / MOD / 'tinkering' / 'materials' / 'traits' / 'ignitium.json').get('perStat', {})
expect(traits.get('tconstruct:head') == [{'name': f'{MOD}:blazing_soul', 'level': 1}], 'head trait must be blazing_soul')
expect(traits.get('tconstruct:limb') == [{'name': f'{MOD}:blazing_soul', 'level': 1}], 'limb trait must be blazing_soul')
expect(traits.get('tconstruct:handle') == [{'name': f'{MOD}:mania', 'level': 1}], 'handle trait must be mania')
expect(traits.get('tconstruct:grip') == [{'name': f'{MOD}:mania', 'level': 1}], 'grip trait must be mania')

# 3. Twelve Tinkers dynamic modifiers act only as client display stubs; server-side classes stay authoritative.
stub_dir = RES / 'data' / MOD / 'tinkering' / 'modifiers'
stub_files = sorted(stub_dir.glob('*.json'))
expect({p.stem for p in stub_files} == set(ALL_MODIFIERS) | {'scorching_atmosphere_wings'}, f'display stub file set differs: {sorted(p.stem for p in stub_files)}')
for name in ALL_MODIFIERS:
    stub = load(stub_dir / f'{name}.json')
    expect(stub.get('type') == 'tconstruct:composable', f'{name}: display stub has wrong dynamic type')
    expect(stub.get('level_display') == ('tconstruct:default' if name == 'void_erosion' else 'tconstruct:single_level'), f'{name}: display stub level display differs')
    expect(stub.get('tooltip_display') == 'always', f'{name}: display stub must always show its name')
    expected_rarity = 'rare' if name == 'cataclysm' else 'common'
    expect(stub.get('modules') == [{'type': 'tconstruct:rarity', 'rarity': expected_rarity}], f'{name}: display stub needs the expected rarity fallback module')

# The wing-flag carrier is data-driven only: it exists to re-add the ELYTRA volatile flag during the client-side
# Tinkers tool rebuild (the client has no static modifier classes) and must never show up in tooltips.
wings_stub = load(stub_dir / 'scorching_atmosphere_wings.json')
expect(wings_stub.get('type') == 'tconstruct:composable' and wings_stub.get('level_display') == 'tconstruct:no_levels'
       and wings_stub.get('tooltip_display') == 'never'
       and wings_stub.get('modules') == [{'type': 'tconstruct:volatile_flag', 'flag': 'tconstruct:elyta'}],
       'scorching_atmosphere_wings must be a hidden data-driven tconstruct:elyta volatile flag carrier')

# 4. Strict server-only source/resource hygiene.
expect(not (RES / 'assets').exists(), 'the server-only jar must not ship client assets; they belong to resourcepack/')
expect(not (RES / 'data' / 'forge').exists(), 'stale Forge fluid tag directory remains')
expect(not any((RES / 'data' / MOD / 'tags' / 'fluids').rglob('*')) if (RES / 'data' / MOD / 'tags' / 'fluids').exists() else True, 'stale fluid tag directory remains')
expect(not any('molten_ignitium' in p.name for p in RES.rglob('*')), 'a removed molten ignitium resource is still present')
java_files = sorted((ROOT / 'src' / 'main' / 'java').rglob('*.java'))
expect(len(java_files) == 26, f'expected 26 Java source files, got {len(java_files)}')
config_text = (ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / 'config' / 'TCConfig.java').read_text(encoding='utf-8')
expect('registerConfig(ModConfig.Type.COMMON, TCConfig.SPEC' in (ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / 'TinkersCataclysm.java').read_text(encoding='utf-8'), 'TCConfig must be registered as a Forge common config')
expect(config_text.count('defineInRange(') == 70, f'expected 70 numeric config keys, got {config_text.count("defineInRange(")}')
removed = [ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / p for p in (
    'events/ClientEvents.java', 'events/ModNetwork.java', 'events/ToggleScorchingMessage.java', 'registry/ModFluids.java')]
for path in removed:
    expect(not path.exists(), f'removed client/fluid source still exists: {path.name}')
all_java = '\n'.join(p.read_text(encoding='utf-8') for p in java_files)
for banned in ('import net.minecraft.client.', 'import net.minecraftforge.api.distmarker.', 'Dist.CLIENT', 'ModNetwork', 'ModFluids', 'ToggleScorchingMessage'):
    expect(banned not in all_java, f'client/custom-network reference remains in Java: {banned}')
mixin_text = (ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / 'mixin' / 'InteractionHandlerMixin.java').read_text(encoding='utf-8')
for required in ('@Mixin(value = InteractionHandler.class, remap = false)', 'method = "startArmorInteract"', 'slotType == EquipmentSlot.LEGS', 'player instanceof ServerPlayer serverPlayer'):
    expect(required in mixin_text, f'Mixin bridge is missing {required}')
unburned_text = (ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / 'modifiers' / 'UnburnedSoulModifier.java').read_text(encoding='utf-8')
expect('ClientboundSetEntityMotionPacket' not in unburned_text, 'rooting must not spam zero-motion packets')
expect('enforceHorizontalAnchor' in unburned_text and 'connection.teleport' in unburned_text and 'ClientboundPlayerPositionPacket.RelativeArgument.Y_ROT' in unburned_text and 'PRESERVE_CLIENT_ROTATION_AND_VERTICAL' in unburned_text, 'charging must enforce a horizontal anchor while preserving client rotation and height')
expect('Attributes.KNOCKBACK_RESISTANCE' in unburned_text and 'chargeKnockbackResistance()' in unburned_text, 'charging should add temporary knockback resistance alongside its anchored root')
expect('addCooldown(charge.toolItem, cooldownTicks())' in unburned_text and 'defineInRange("cooldown_ticks", 200,' in config_text, 'every charge must apply the configured tool cooldown')
expect("active.lastRequestTick = Math.max(active.lastRequestTick, serverPlayer.tickCount)" in unburned_text, 'repeated right-click heartbeats must only refresh the timeout, not restart the active charge')
selftests_text = (ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / 'test' / 'SelfTests.java').read_text(encoding='utf-8')
expect('advanceHeldCharge' in selftests_text and 'repeated hold requests restarted or lost the rooted charge' in selftests_text, 'Unburned Soul must keep a regression test for repeated hold requests')
expect('private static final Map<UUID, ActiveCharge> ACTIVE_CHARGES' in unburned_text and 'ACTIVE_CHARGES.get(player.getUUID())' in unburned_text and 'tickCharging(Player player)' in unburned_text, 'Unburned Soul charging must use the server-owned per-player state rather than a Tinkers active marker')
expect('hookBuilder.addHook(this, TinkerHooks.CHARGEABLE_INTERACT, TinkerHooks.MELEE_HIT)' in unburned_text and 'GENERAL_INTERACT' not in unburned_text.split('/**',1)[0], 'Unburned Soul must not rely on the old general-interaction duration/release fallback')
expect('the charge must not rely on the client-discarded vanilla using state' in selftests_text and 'new charge must not depend on Tinkers\' active marker or the old tool flag' in selftests_text, 'Unburned Soul must keep a regression test for the client without its modifier hooks')
expect('if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;' in unburned_text and 'if (!(player instanceof ServerPlayer serverPlayer)) return;' in unburned_text, 'client-side copies must not start or advance server-authoritative Unburned Soul charges')
expect('holdRequestIntervalTicks()' in unburned_text and 'holdTimeoutTicks()' in unburned_text and 'stopping use requests did not release the charge at the hold timeout' in selftests_text and 'defineInRange("hold_request_interval_ticks", 5,' in config_text and 'defineInRange("hold_timeout_ticks", 5,' in config_text, 'server-only heartbeat timeout release must stay covered by a regression test')
manager_text_guard = (ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / 'logic' / 'SoulSigilManager.java').read_text(encoding='utf-8')
expect('if (entity.level.isClientSide) return;' in manager_text_guard, 'client-side sigil join handling must not cancel synced sigils')
expect('defineInRange("min_charge_ticks", 30,' in config_text, 'minimum charge default must be 30 ticks (1.5s)')
sigil_text = (ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / 'logic' / 'SoulFlameEffects.java').read_text(encoding='utf-8')
expect('if (elapsed < SoulFlameEffects.minChargeTicks()) return;' in unburned_text, 'sigil must not be shown before the minimum charge finishes')
expect('explosionRadiusMultiplier()' in sigil_text and 'explosionPowerForSigil' in sigil_text and 'defineInRange("explosion_radius_multiplier", 1.5,' in config_text, 'release explosion must use the configured multiple of the sigil radius')
manager_text = (ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / 'logic' / 'SoulSigilManager.java').read_text(encoding='utf-8')
expect('sigilPose(' not in manager_text and 'sigil.setPos(' not in manager_text and 'active.entity.setPos(' not in manager_text, 'sigil must not follow the player after appearing')
expect('brandChance()' in manager_text and 'brandRollSucceeds(target.getRandom().nextFloat())' in manager_text and 'defineInRange("brand_chance", 0.15,' in config_text, 'sigil brand application must roll the configured chance')
expect('removeCharge(player.getUUID())' in unburned_text, 'release must snapshot the fixed sigil position before discarding it')
effects_text = (ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / 'logic' / 'SoulFlameEffects.java').read_text(encoding='utf-8')
expect('Ignis_Fireball_Entity' in effects_text and 'Ignis_Abyss_Fireball_Entity' not in effects_text, 'critical fireball must use the base Ignis_Fireball_Entity, not the purple abyss variant')
expect('fireball.setSoul(true)' in effects_text, 'critical Ignis fireball must select the blue soul renderer variant')
expect('fireballLaunchDelayTicks()' in effects_text and 'fireball.tickCount < fireballLaunchDelayTicks()' in effects_text and 'defineInRange("fireball_launch_delay_ticks", 10,' in config_text, 'critical fireball must hold for the configured delay before launch')
expect('fireballHoldRiseTicks()' in effects_text and 'fireballHoldRisePerTick()' in effects_text and 'defineInRange("fireball_hold_rise_per_tick", 0.025,' in config_text, 'critical fireball must rise slightly during launch delay - 1 hold ticks')
expect('fireball.setUp(fireballLaunchDelayTicks() + 1)' in effects_text and 'fireball.setDeltaMovement(0.0, fireballHoldRisePerTick(), 0.0)' in effects_text, 'critical fireball must spawn unarmed with only the slight upward drift')
expect('restoreDelayedFireball' in effects_text and 'DELAYED_SHOT_TAG' in effects_text and 'ElapsedTicks' in effects_text, 'waiting fireball state must persist on the entity and restore after reload')
expect('if (target == null || !target.isAlive()) {\n                fireball.discard();' not in effects_text, 'a missing target must not cancel the waiting fireball')
combat_text = (ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / 'events' / 'CombatEvents.java').read_text(encoding='utf-8')
expect('UnburnedSoulModifier.tickCharging(event.player)' in combat_text, 'server player ticks must drive Unburned Soul charge progression')
expect('if (event.getEntityLiving() instanceof Player player && !player.level.isClientSide)' in combat_text, 'death cleanup must only touch logical-server state')
traits_text = (RES / 'data' / MOD / 'tinkering' / 'materials' / 'traits' / 'ignitium.json').read_text(encoding='utf-8')
expect('"tconstruct:extra"' in traits_text and 'tinkers_cataclysm:cataclysm' in traits_text, 'Cataclysm must be a material trait on the Ignitium binding (tconstruct:extra)')
cataclysm_text = (ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / 'modifiers' / 'CataclysmModifier.java').read_text(encoding='utf-8')
expect('MODIFIER_TRAITS' not in cataclysm_text and 'traitBuilder.addEntry' not in cataclysm_text, 'Cataclysm must implement effects directly instead of deriving traits')
expect('RarityModule(Rarity.RARE)' in cataclysm_text and 'new VolatileFlagModule(INDESTRUCTIBLE)' in cataclysm_text, 'Cataclysm must directly add Netherite rarity and indestructible-item flag')
expect('TCConfig.CATACLYSM_DURABILITY_MULTIPLIER' in cataclysm_text and 'TCConfig.CATACLYSM_ARMOR_TOUGHNESS_ADD' in cataclysm_text and 'TCConfig.CATACLYSM_KNOCKBACK_RESISTANCE_ADD' in cataclysm_text and 'defineInRange("durability_multiplier", 0.20,' in config_text, 'Cataclysm Netherite stat boosts missing')
expect('TCConfig.CATACLYSM_ATTACK_DAMAGE_MULTIPLIER' in cataclysm_text and 'TCConfig.CATACLYSM_MINING_SPEED_MULTIPLIER' in cataclysm_text and 'TCConfig.CATACLYSM_VELOCITY_MULTIPLIER' in cataclysm_text, 'Cataclysm Netherite attack/mining/velocity boosts missing')
expect('SetStatModule.set(ToolStats.HARVEST_TIER).value(Tiers.NETHERITE)' in cataclysm_text, 'Cataclysm must directly set the Netherite harvest tier')
expect('DurabilityBarColorModule(0xFFFFFF)' in cataclysm_text and 'TCConfig.CATACLYSM_DAMAGE_REDUCTION' in cataclysm_text and 'defineInRange("damage_reduction", 1.0,' in config_text, 'Cataclysm direct Unbreakable color/damage reduction missing')
derived_classes = ['BlazingSoulModifier','BurningBloodModifier','FireRingModifier','LavaSightModifier','LavaWalkerModifier','ManiaModifier','MoltenFlameModifier','MonstrousModifier','ScorchingAtmosphereModifier','SoulForgingModifier','UnburnedSoulModifier']
for class_name in derived_classes:
    source = (ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / 'modifiers' / (class_name + '.java')).read_text(encoding='utf-8')
    expect('extends CataclysmDerivedModifier' in source, f'{class_name} must derive Cataclysm')
expect('extends CataclysmDerivedModifier' not in (ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / 'modifiers' / 'VoidErosionModifier.java').read_text(encoding='utf-8'), 'Void Erosion must not derive Cataclysm')
derived_base = (ROOT / 'src' / 'main' / 'java' / 'com' / 'tinkerscataclysm' / 'modifiers' / 'CataclysmDerivedModifier.java').read_text(encoding='utf-8')
expect('traitBuilder.hasSeenModifier(candidate)' in derived_base and 'candidate instanceof CataclysmDerivedModifier' in derived_base and '!firstVisit' in derived_base, 'derived sources must cooperate so Cataclysm is added only once across several sources')
expect('tickDelayedFireballs(level)' in combat_text and 'restoreDelayedFireball(event.getEntity())' in combat_text and 'clearDelayedFireballTracking()' in combat_text, 'server ticks and entity joins must drive/restore delayed fireballs without discarding them')
build_text = (ROOT / 'build.gradle').read_text(encoding='utf-8')
expect('MixinConfigs' in build_text and '${mod_id}.mixins.json' in build_text, 'build.gradle must put MixinConfigs in the jar manifest')
expect("tasks.register('serverResourcePack', Zip)" in build_text, 'serverResourcePack build task missing')
mods_toml = (RES / 'META-INF' / 'mods.toml').read_text(encoding='utf-8')
expect('displayTest="IGNORE_ALL_VERSION"' in mods_toml, 'mods.toml must ignore the absent server-only mod on other sides')
mixin_cfg = load(RES / f'{MOD}.mixins.json')
expect(mixin_cfg.get('required') is True and mixin_cfg.get('package') == 'com.tinkerscataclysm.mixin' and mixin_cfg.get('mixins') == ['InteractionHandlerMixin'], f'wrong Mixin config: {mixin_cfg}')

# 5. Optional client resource pack: everything visual, no code, no fluid leftovers.
meta = load(PACK / 'pack.mcmeta').get('pack', {})
expect(meta.get('pack_format') == 8, f'1.18.2 resource pack format must be 8: {meta}')
expect((PACK / 'pack.png').is_file(), 'pack.png missing')
render_info = load(PACK / 'assets' / MOD / 'tinkering' / 'materials' / 'ignitium.json')
expect(render_info.get('fallbacks') == ['metal'] and render_info.get('color') == 'FC9600' and render_info.get('luminosity') == 10, f'ignitium fallback render info differs: {render_info}')
expect(render_info.get('skipUniqueTexture') is not True, 'skipUniqueTexture must be off so the generated unique part sprites are used')
expected_palette = [
    {'grey': 0, 'color': 'FF000000'},
    {'grey': 63, 'color': 'FFC8C8C8', 'path': f'{MOD}:item/materials/generator/ignitium_crust'},
    {'grey': 102, 'path': f'{MOD}:item/materials/generator/ignitium_crust'},
    {'grey': 140, 'color': 'FFE1E1E1', 'path': f'{MOD}:item/materials/generator/ignitium_ember'},
    {'grey': 178, 'path': f'{MOD}:item/materials/generator/ignitium_ember'},
    {'grey': 216, 'color': 'FFE1E1E1', 'path': f'{MOD}:item/materials/generator/ignitium_blaze'},
    {'grey': 255, 'path': f'{MOD}:item/materials/generator/ignitium_blaze'},
]
generator = render_info.get('generator', {})
transformer = generator.get('transformer', {})
expect(transformer.get('type') == 'tconstruct:grey_to_sprite' and transformer.get('palette') == expected_palette, f'ignitium grey_to_sprite palette differs: {transformer}')
expected_stats = ['tconstruct:head', 'tconstruct:handle', 'tconstruct:extra', 'tconstruct:repair_kit', 'tconstruct:limb', 'tconstruct:grip']
expect(generator.get('supportedStats') == expected_stats and generator.get('ignoreMaterialStats') is False, f'ignitium generator stats differ: {generator}')
for tile_name in ('ignitium_crust', 'ignitium_ember', 'ignitium_blaze'):
    tile_path = PACK / 'assets' / MOD / 'textures' / 'item' / 'materials' / 'generator' / f'{tile_name}.png'
    expect(tile_path.is_file(), f'missing generator tile {tile_name}')
    if tile_path.is_file():
        tile_data = tile_path.read_bytes()
        expect(tile_data[:8] == b'\x89PNG\r\n\x1a\n', f'{tile_name} is not a PNG')
        expect(struct.unpack('>II', tile_data[16:24]) == (32, 32), f'{tile_name} must be 32x32')
sigil_shader = PACK / 'assets' / 'minecraft' / 'shaders' / 'core' / 'rendertype_beacon_beam.fsh'
expect(sigil_shader.is_file(), 'missing no-fog glow shader override for the soul sigil')
if sigil_shader.is_file():
    shader_text = sigil_shader.read_text(encoding='utf-8')
    expect('linear_fog' not in shader_text and 'fog.glsl' not in shader_text, 'sigil shader still applies fog and can wash out the color')
    expect('texture(Sampler0, texCoord0)' in shader_text and 'vertexColor' in shader_text, 'sigil shader override does not preserve the original texture/color path')
sigil_shader_def = PACK / 'assets' / 'minecraft' / 'shaders' / 'core' / 'rendertype_beacon_beam.json'
expect(sigil_shader_def.is_file(), 'missing no-fog glow shader definition for the soul sigil')
if sigil_shader_def.is_file():
    shader_def = load(sigil_shader_def)
    uniform_names = [u.get('name') for u in shader_def.get('uniforms', [])]
    expect(shader_def.get('fragment') == 'rendertype_beacon_beam' and shader_def.get('vertex') == 'rendertype_beacon_beam', 'sigil shader definition points to the wrong programs')
    expect('FogStart' not in uniform_names and 'FogEnd' not in uniform_names and 'FogColor' not in uniform_names, 'sigil shader definition still passes fog uniforms')
# Expected part sprite list comes from Tinkers' own generator_part_textures config filtered by our six supported stats.
tconstruct_jars = sorted((ROOT / 'local-mods' / 'local' / 'mods' / 'tconstruct' / '1.18.2-3.7.2.167').glob('*.jar'))
expect(bool(tconstruct_jars), 'Tinkers dependency jar missing for generator-config validation')
if tconstruct_jars:
    with zipfile.ZipFile(tconstruct_jars[0]) as tjar:
        generator_parts = json.loads(tjar.read('assets/tconstruct/tinkering/generator_part_textures.json'))['parts']
    expected_sprites = set()
    for part in generator_parts:
        if part['statType'] in expected_stats:
            ns, path = part['path'].split(':', 1)
            expected_sprites.add(f'assets/{ns}/textures/{path}_{MOD}_ignitium.png')
    actual_sprites = {p.relative_to(PACK).as_posix() for p in (PACK / 'assets' / 'tconstruct' / 'textures' / 'item' / 'tool').rglob(f'*_{MOD}_ignitium.png')}
    expect(len(expected_sprites) == 120, f'expected 120 target sprites from Tinkers config, got {len(expected_sprites)}')
    expect(actual_sprites == expected_sprites, f'generated Ignitium sprites differ from Tinkers config: missing {sorted(expected_sprites - actual_sprites)[:8]}, extra {sorted(actual_sprites - expected_sprites)[:8]}')
    for rel in sorted(actual_sprites):
        data_png = (PACK / rel).read_bytes()
        expect(data_png[:8] == b'\x89PNG\r\n\x1a\n', f'{rel} is not a PNG')
        if data_png[:8] == b'\x89PNG\r\n\x1a\n':
            expect(struct.unpack('>II', data_png[16:24]) in ((16, 16), (32, 32)), f'{rel} has unexpected dimensions')
for lang in ('zh_cn', 'en_us'):
    data = load(PACK / 'assets' / MOD / 'lang' / f'{lang}.json')
    for name in ALL_MODIFIERS:
        for suffix in ('', '.flavor', '.description'):
            expect(f'modifier.{MOD}.{name}{suffix}' in data, f'{lang}: missing modifier text for {name}{suffix or " (name)"}')
    for key in (f'material.{MOD}.ignitium', f'material.{MOD}.ignitium.flavor', 'message.tinkers_cataclysm.scorching_atmosphere.enabled', 'message.tinkers_cataclysm.scorching_atmosphere.disabled', 'death.attack.tinkers_cataclysm.soul_flame'):
        expect(key in data, f'{lang}: missing {key}')
    for key in data:
        expect(not any(word in key for word in ('molten_ignitium', 'molten_ignitium_bucket', 'flowing_molten_ignitium')), f'{lang}: stale fluid text key {key}')
    expect(data == EXPECTED_LOCALES[lang], f'{lang}: localization differs from canonical text in tools/expected_locales.json; differing keys: {sorted(k for k in set(data) | set(EXPECTED_LOCALES.get(lang, {})) if data.get(k) != EXPECTED_LOCALES.get(lang, {}).get(k))}')

if errors:
    print(f'VALIDATION FAILED ({len(errors)} errors)')
    for error in errors:
        print(' -', error)
    sys.exit(1)
print(f'VALIDATION PASSED: {len(recipes)} recipes (10 modifiers + 1 material), tier-1 craftable material, {len(stub_files)} synced display stubs, no client/fluid sources, grey_to_sprite material generator, {len(actual_sprites)} generated part sprites, optional resource pack and both locales')
