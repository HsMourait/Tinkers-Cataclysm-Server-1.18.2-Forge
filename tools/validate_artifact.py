from pathlib import Path
import hashlib, json, struct, sys, zipfile

ROOT = Path(__file__).resolve().parent.parent
LIBS = ROOT / 'build' / 'libs'
PROPERTIES = dict(line.split('=', 1) for line in (ROOT / 'gradle.properties').read_text(encoding='utf-8').splitlines() if '=' in line and not line.lstrip().startswith('#'))
VERSION = PROPERTIES['mod_version'].strip()
JAR = LIBS / f'tinkers_cataclysm-{VERSION}.jar'
PACK = LIBS / f'tinkers_cataclysm-server-resources-{VERSION}.zip'
MOD = 'tinkers_cataclysm'
ALL_MODIFIERS = ['cataclysm', 'blazing_soul', 'mania', 'burning_blood', 'unburned_soul', 'molten_flame', 'lava_sight',
                 'scorching_atmosphere', 'fire_ring', 'lava_walker', 'monstrous', 'soul_forging', 'void_erosion']

# Canonical localization fixture: user-final Chinese and its synchronized English text.
EXPECTED_LOCALES = json.loads((ROOT / 'tools' / 'expected_locales.json').read_text(encoding='utf-8'))

errors = []

def expect(cond, msg):
    if not cond:
        errors.append(msg)

def digest(path, algorithm):
    h = hashlib.new(algorithm)
    with path.open('rb') as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            h.update(chunk)
    return h.hexdigest()

expect(JAR.is_file(), f'missing {JAR}')
expect(PACK.is_file(), f'missing {PACK}')
if errors:
    print('ARTIFACT VALIDATION FAILED')
    for error in errors: print(' -', error)
    sys.exit(1)

with zipfile.ZipFile(JAR) as jar:
    names = set(jar.namelist())
    classes = sorted(n for n in names if n.endswith('.class'))
    expect('META-INF/MANIFEST.MF' in names, 'jar manifest missing')
    manifest = jar.read('META-INF/MANIFEST.MF').decode('utf-8')
    expect('MixinConfigs: tinkers_cataclysm.mixins.json' in manifest, f'jar manifest lacks MixinConfigs: {manifest!r}')
    expect(f'META-INF/mods.toml' in names, 'jar mods.toml missing')
    metadata = jar.read('META-INF/mods.toml').decode('utf-8')
    expect('modId="tinkers_cataclysm"' in metadata and f'version="{VERSION}"' in metadata, 'jar metadata id/version differs')
    expect('displayTest="IGNORE_ALL_VERSION"' in metadata, 'jar metadata lacks displayTest=IGNORE_ALL_VERSION')
    expect(f'{MOD}.mixins.json' in names, 'Mixin config missing from jar')
    mixin = json.loads(jar.read(f'{MOD}.mixins.json'))
    expect(mixin.get('required') is True and mixin.get('mixins') == ['InteractionHandlerMixin'], 'jar Mixin config differs')
    expect('com/tinkerscataclysm/mixin/InteractionHandlerMixin.class' in names, 'Mixin bridge class missing from jar')
    for removed in ('ClientEvents', 'ModNetwork', 'ToggleScorchingMessage', 'ModFluids'):
        expect(not any(removed in n for n in classes), f'removed class still packaged: {removed}')
    expect(not any(n.startswith('assets/') for n in names), 'jar must not contain client assets')
    expect(not any('molten_ignitium' in n for n in names), 'jar still contains molten_ignitium resources')
    data = sorted(n for n in names if n.startswith('data/'))
    recipes = [n for n in data if n.startswith(f'data/{MOD}/recipes/') and n.endswith('.json')]
    stubs = sorted(n for n in data if n.startswith(f'data/{MOD}/tinkering/modifiers/') and n.endswith('.json'))
    expect(len(recipes) == 11, f'jar should contain 11 recipe JSON files, got {len(recipes)}')
    expect(not any(('smeltery' in n or 'casting' in n or 'melting' in n) for n in recipes), 'jar contains a smeltery/casting/melting recipe')
    expect([Path(n).stem for n in stubs] == sorted(ALL_MODIFIERS + ['scorching_atmosphere_wings']), f'jar display stubs differ: {stubs}')
    for name in ALL_MODIFIERS:
        stub = json.loads(jar.read(f'data/{MOD}/tinkering/modifiers/{name}.json'))
        expected_rarity = 'rare' if name == 'cataclysm' else 'common'
        expect(stub.get('modules') == [{'type': 'tconstruct:rarity', 'rarity': expected_rarity}], f'jar display stub {name} is not loadable/harmless')
    wings = json.loads(jar.read(f'data/{MOD}/tinkering/modifiers/scorching_atmosphere_wings.json'))
    expect(wings.get('tooltip_display') == 'never' and wings.get('modules') == [{'type': 'tconstruct:volatile_flag', 'flag': 'tconstruct:elyta'}],
           'jar hidden wing flag stub differs')
    expect(f'data/{MOD}/tinkering/materials/definition/ignitium.json' in names, 'ignitium definition missing from jar')
    definition = json.loads(jar.read(f'data/{MOD}/tinkering/materials/definition/ignitium.json'))
    expect(definition.get('craftable') is True and definition.get('tier') == 1, 'ignitium definition in jar is not tier-1 craftable')
    expect(f'data/{MOD}/recipes/tools/materials/ignitium/ingot.json' in names, 'ingot material recipe missing from jar')
    expect(not any(n.startswith('data/forge/') for n in data), 'stale Forge fluid tag in jar')

with zipfile.ZipFile(PACK) as pack:
    pnames = set(pack.namelist())
    pack_source = ROOT / 'resourcepack'
    expected_files = {p.relative_to(pack_source).as_posix() for p in pack_source.rglob('*') if p.is_file()}
    file_entries = {n for n in pnames if not n.endswith('/')}
    expect(expected_files == file_entries, f'resource pack files differ from resourcepack/: missing {sorted(expected_files - file_entries)[:8]}, extra {sorted(file_entries - expected_files)[:8]}')
    expect(not any(n.endswith('.class') for n in pnames), 'resource pack must contain no code')
    for rel in sorted(expected_files & file_entries):
        expect(pack.read(rel) == (pack_source / rel).read_bytes(), f'packaged bytes differ from resourcepack/{rel}')
    sprites = [n for n in pnames if n.startswith('assets/tconstruct/textures/item/tool/') and n.endswith(f'_{MOD}_ignitium.png')]
    tiles = [n for n in pnames if n.startswith(f'assets/{MOD}/textures/item/materials/generator/ignitium_') and n.endswith('.png')]
    expect(len(sprites) == 120, f'expected 120 generated Ignitium sprites, got {len(sprites)}')
    expect(len(tiles) == 3, f'expected 3 Ignitium generator tiles, got {len(tiles)}')
    for rel in sprites + tiles:
        data_png = pack.read(rel)
        expect(data_png[:8] == b'\x89PNG\r\n\x1a\n', f'pack {rel} is not a PNG')
        expect(struct.unpack('>II', data_png[16:24]) in ((16, 16), (32, 32)), f'pack {rel} has unexpected dimensions')
    meta = json.loads(pack.read('pack.mcmeta'))['pack']
    expect(meta.get('pack_format') == 8, f'pack format is not 1.18.2 (8): {meta}')
    for lang in ('zh_cn', 'en_us'):
        texts = json.loads(pack.read(f'assets/{MOD}/lang/{lang}.json'))
        expect(not any('molten_ignitium' in key for key in texts), f'{lang} still has molten fluid text')
        for name in ALL_MODIFIERS:
            expect(f'modifier.{MOD}.{name}' in texts and f'modifier.{MOD}.{name}.description' in texts, f'{lang} missing {name} text')
        expect(texts == EXPECTED_LOCALES[lang], f'built pack {lang}: localization differs from canonical text in tools/expected_locales.json')
    render = json.loads(pack.read(f'assets/{MOD}/tinkering/materials/ignitium.json'))
    expect(render.get('color') == 'FC9600' and render.get('fallbacks') == ['metal'] and render.get('skipUniqueTexture') is not True, 'pack render info differs')
    expect(render['generator']['transformer']['type'] == 'tconstruct:grey_to_sprite', 'pack generator is not grey_to_sprite')

if errors:
    print(f'ARTIFACT VALIDATION FAILED ({len(errors)} errors)')
    for error in errors: print(' -', error)
    sys.exit(1)
print(f'ARTIFACT VALIDATION PASSED: {len(classes)} classes, manifest MixinConfigs, 11 recipes, 13 display stubs + hidden wing flag, no client classes/assets/fluid entries; resource pack has {len(file_entries)} files including 120 generated part sprites and 3 generator tiles')
print(f'jar  {JAR.stat().st_size} bytes  SHA-256 {digest(JAR, "sha256")}')
print(f'pack {PACK.stat().st_size} bytes  SHA-256 {digest(PACK, "sha256")}  SHA-1 {digest(PACK, "sha1")}')
