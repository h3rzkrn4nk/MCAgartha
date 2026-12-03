#!/usr/bin/env python3
"""Generate the partial laced tree sets: Violet (vael) and Amber laced log, wood, stripped
log and wood, leaves and sapling for the families and vanilla trees that had no laced form.

Idempotent. Writes only files it owns (listed in laced_variants.json), plus merged tag and
lang entries, and rewrites every laced block's loot so the block itself drops with Silk
Touch (shears too for leaves) while the ordinary drop is unchanged.

Textures are not invented: each laced texture is the base texture with the vein pattern
of an existing laced set of the same colour painted on (the vein pixels and their dark
halo), and the emissive layer is that set's emissive layer. Sapling veins move to the
nearest opaque pixel of the new sapling's own shape.

    tools/generate_laced_variants.py
Then: dev/generators/generate_recipe_advancements.py
"""
import copy
import io
import json
import zipfile
from pathlib import Path

from PIL import Image

BASE = Path(__file__).resolve().parents[1]
R = BASE / 'src/main/resources'
A = R / 'assets/agartha'
D = R / 'data/agartha'
V = zipfile.ZipFile(Path.home() / '.gradle/caches/neoformruntime/artifacts/minecraft_26.1.2_client.jar')
ORIGINAL = json.loads((R / 'wood_sets.json').read_text())
SUPPLEMENTAL = json.loads((R / 'wood_sets_new_all.json').read_text())

COLOURS = ('vael', 'amber')
AGARTHA_BOTH = ['frostpine', 'bonewood', 'crimsonmaple', 'moonbirch', 'brinewood', 'sinterwood',
                'cloudcedar', 'galewood', 'cinderthorn']
VANILLA = ['oak', 'birch', 'spruce', 'jungle', 'acacia', 'dark_oak', 'mangrove', 'cherry', 'pale_oak']
# (colour, base) pairs; pale already has both colours as full sets, palm has amber and
# dreambloom has violet.
VARIANTS = ([(c, b) for b in AGARTHA_BOTH for c in COLOURS] + [('vael', 'palm'), ('amber', 'dreambloom')]
            + [(c, b) for b in VANILLA for c in COLOURS])
# Existing full laced sets whose vein patterns are reused, per colour.
SOURCES = {'vael': ['spiritwood', 'great_tree', 'pale', 'dreambloom', 'duskwood'],
           'amber': ['spiritwood', 'great_tree', 'pale', 'palm', 'duskwood']}
LIGHT = {'vael': (4, 2), 'amber': (6, 3)}
# Vanilla leaves tints (BlockColors): foliage, or a constant. Cherry and pale oak are untinted.
FOLIAGE = {'oak', 'jungle', 'acacia', 'dark_oak', 'mangrove'}
CONSTANT_TINT = {'spruce': -10380959, 'birch': -8345771}
# Vanilla configured tree shapes that grow in Agartha (vanilla_tree_background), by species.
VANILLA_SHAPES = {'oak': ['oak', 'fancy_oak'], 'birch': ['birch'], 'spruce': ['spruce', 'pine', 'mega_spruce'],
                  'jungle': ['jungle_tree', 'mega_jungle_tree', 'jungle_bush'], 'acacia': ['acacia'],
                  'dark_oak': ['dark_oak'], 'mangrove': ['mangrove', 'tall_mangrove'], 'cherry': ['cherry'],
                  'pale_oak': ['pale_oak']}
# The single-sapling growth of each vanilla species' laced sapling.
SAPLING_SHAPE = {'oak': 'oak', 'birch': 'birch', 'spruce': 'spruce', 'jungle': 'jungle_tree', 'acacia': 'acacia',
                 'dark_oak': 'dark_oak', 'mangrove': 'mangrove', 'cherry': 'cherry', 'pale_oak': 'pale_oak'}
SILK = {'condition': 'minecraft:match_tool', 'predicate': {'predicates': {'minecraft:enchantments': [
    {'enchantments': 'minecraft:silk_touch', 'levels': {'min': 1}}]}}}
SHEARS = {'condition': 'minecraft:match_tool', 'predicate': {'items': 'minecraft:shears'}}

owned = []


def put(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(data, indent=2) + '\n'
    if not path.exists() or path.read_text() != text:
        path.write_text(text)
    owned.append(str(path.relative_to(R)))


def load(path):
    return json.loads(path.read_text())


def vanilla(path):
    return json.loads(V.read(path))


def vanilla_image(name):
    return Image.open(io.BytesIO(V.read(f'assets/minecraft/textures/block/{name}.png'))).convert('RGBA')


def agartha_image(name):
    return Image.open(A / 'textures/block' / f'{name}.png').convert('RGBA')


def title(n):
    return n.replace('_', ' ').title().replace('Vael Laced', 'Violet Laced')


def family(colour, base):
    return f'{colour}_laced_{base}'


def names(colour, base):
    """Block ids of a laced variant: log, stripped log, wood, stripped wood, leaves, sapling."""
    fam = family(colour, base)
    stripped = f'{colour}_laced_stripped_{base}_log'
    return {'log': fam + '_log', 'stripped': stripped, 'wood': fam + '_wood',
            'stripped_wood': stripped.replace('_log', '_wood'), 'leaves': fam + '_leaves', 'sapling': fam + '_sapling'}


def base_blocks(base):
    """Namespaced ids of the base tree's blocks and its plank."""
    if base in VANILLA:
        sapling = 'mangrove_propagule' if base == 'mangrove' else base + '_sapling'
        return {'log': f'minecraft:{base}_log', 'stripped': f'minecraft:stripped_{base}_log',
                'wood': f'minecraft:{base}_wood', 'stripped_wood': f'minecraft:stripped_{base}_wood',
                'leaves': f'minecraft:{base}_leaves', 'sapling': f'minecraft:{sapling}',
                'planks': f'minecraft:{base}_planks'}
    m = {**ORIGINAL, **SUPPLEMENTAL}[base]
    return {'log': 'agartha:' + m['log'], 'stripped': 'agartha:' + m['stripped'], 'wood': f'agartha:{base}_wood',
            'stripped_wood': 'agartha:' + m['stripped'].replace('_log', '_wood'), 'leaves': 'agartha:' + m['leaves'],
            'sapling': f'agartha:{base}_sapling', 'planks': 'agartha:' + m['planks']}


def base_textures(base):
    """Base images by kind: log, log_top, stripped, stripped_top, leaves, sapling."""
    if base in VANILLA:
        sapling = 'mangrove_propagule' if base == 'mangrove' else base + '_sapling'
        return {'log': vanilla_image(base + '_log'), 'log_top': vanilla_image(base + '_log_top'),
                'stripped': vanilla_image(f'stripped_{base}_log'), 'stripped_top': vanilla_image(f'stripped_{base}_log_top'),
                'leaves': vanilla_image(base + '_leaves'), 'sapling': vanilla_image(sapling)}
    m = {**ORIGINAL, **SUPPLEMENTAL}[base]
    return {k: agartha_image(m[k]) for k in ('log', 'log_top', 'stripped', 'stripped_top', 'leaves')} | {
        'sapling': agartha_image(base + '_sapling')}


def source_textures(colour, source):
    """(laced, base, emissive) images by kind for an existing full laced set."""
    laced = ORIGINAL[family(colour, source)]
    plain = ORIGINAL[source]
    out = {}
    for kind in ('log', 'log_top', 'stripped', 'stripped_top', 'leaves'):
        out[kind] = (agartha_image(laced[kind]), agartha_image(plain[kind]), agartha_image(laced[kind] + '_e'))
    out['sapling'] = (agartha_image(family(colour, source) + '_sapling'), agartha_image(source + '_sapling'),
                      agartha_image(family(colour, source) + '_sapling_e'))
    return out


def nearest_opaque(image, x, y, taken):
    best = None
    for yy in range(image.height):
        for xx in range(image.width):
            if image.getpixel((xx, yy))[3] == 0 or (xx, yy) in taken:
                continue
            d = (xx - x) ** 2 + (yy - y) ** 2
            if best is None or d < best[0]:
                best = (d, xx, yy)
    return None if best is None else (best[1], best[2])


def lace(base_image, source, snap):
    """Paint the source set's veins onto base_image: (laced, emissive)."""
    src_laced, src_base, src_e = source
    laced = base_image.copy()
    emissive = Image.new('RGBA', base_image.size, (0, 0, 0, 0))
    taken = set()
    for y in range(16):
        for x in range(16):
            painted = src_laced.getpixel((x, y))
            if painted == src_base.getpixel((x, y)):
                continue
            glow = src_e.getpixel((x, y))
            at = (x, y)
            if snap and base_image.getpixel(at)[3] == 0:
                at = nearest_opaque(base_image, x, y, taken)
                if at is None:
                    continue
            taken.add(at)
            laced.putpixel(at, painted)
            if glow[3] > 0:
                emissive.putpixel(at, glow)
    return laced, emissive


def save_png(image, name):
    path = A / 'textures/block' / f'{name}.png'
    buffer = io.BytesIO()
    image.save(buffer, 'PNG', optimize=True)
    data = buffer.getvalue()
    if not path.exists() or path.read_bytes() != data:
        path.write_bytes(data)
    owned.append(str(path.relative_to(R)))


def parent_elements(parent):
    """Elements of a vanilla model, following its parents."""
    while parent:
        d = vanilla('assets/minecraft/models/' + parent.removeprefix('minecraft:') + '.json')
        if 'elements' in d:
            return copy.deepcopy(d['elements']), d
        parent = d.get('parent')
    raise SystemExit('no elements under ' + parent)


def textures_of(parent):
    out = {}
    chain = []
    while parent:
        d = vanilla('assets/minecraft/models/' + parent.removeprefix('minecraft:') + '.json')
        chain.append(d.get('textures', {}))
        parent = d.get('parent')
    for t in reversed(chain):
        out.update(t)
    return out


def emissive_model(parent, textures, tinted=False, ambient=True):
    """The parent's geometry with these textures, plus a full-bright copy of every face
    drawn with the texture's _e layer (the glowing veins)."""
    elements, _ = parent_elements(parent)
    all_textures = {**textures_of(parent), **textures}

    def resolve(ref):
        seen = set()
        while ref.startswith('#') and ref[1:] in all_textures and ref not in seen:
            seen.add(ref)
            ref = all_textures[ref[1:]]
        return ref

    model_textures = dict(textures)
    overlays = []
    for element in elements:
        if not tinted:
            for face in element['faces'].values():
                face.pop('tintindex', None)
        overlay = copy.deepcopy(element)
        for side, face in overlay['faces'].items():
            target = resolve(face['texture'])
            key = 'emissive_' + side
            model_textures[key] = target + '_e'
            face['texture'] = '#' + key
            face.pop('tintindex', None)
        overlay['light_emission'] = 15
        overlay['shade'] = False
        overlays.append(overlay)
    model = {'parent': parent, 'textures': model_textures, 'elements': elements + overlays,
             'render_type': 'minecraft:cutout_mipped'}
    if not ambient:
        model['ambientocclusion'] = False
    return model


def pillar_state(model, horizontal):
    return {'variants': {'axis=x': {'model': horizontal, 'x': 90, 'y': 90}, 'axis=y': {'model': model},
                         'axis=z': {'model': horizontal, 'x': 90}}}


def self_loot(n):
    return {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'bonus_rolls': 0,
            'entries': [{'type': 'minecraft:item', 'name': 'agartha:' + n}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}]}],
            'random_sequence': 'agartha:blocks/' + n}


def silk_or(n, drop):
    """The block itself with Silk Touch, otherwise the base block."""
    return {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [
        {'type': 'minecraft:alternatives', 'children': [
            {'type': 'minecraft:item', 'name': 'agartha:' + n, 'conditions': [SILK]},
            {'type': 'minecraft:item', 'name': drop}]}],
        'conditions': [{'condition': 'minecraft:survives_explosion'}]}],
        'random_sequence': 'agartha:blocks/' + n}


def walk(d, fn):
    if isinstance(d, dict):
        return {k: walk(v, fn) for k, v in d.items()}
    if isinstance(d, list):
        return [walk(v, fn) for v in d]
    return fn(d) if isinstance(d, str) else d


def leaves_loot(colour, base, n):
    """The base leaves' table with the leaves and sapling swapped for the laced ones and no
    apples: shears or Silk Touch give the laced leaves."""
    b = base_blocks(base)
    if base in VANILLA:
        table = vanilla(f'data/minecraft/loot_table/blocks/{base}_leaves.json')
    else:
        table = load(D / 'loot_table/blocks' / (b['leaves'][8:] + '.json'))
    table = walk(table, lambda s: 'agartha:' + n['leaves'] if s == b['leaves']
                 else 'agartha:' + n['sapling'] if s == b['sapling'] else s)
    table['pools'] = [p for p in table['pools'] if 'minecraft:apple' not in json.dumps(p)]
    table['random_sequence'] = 'agartha:blocks/' + n['leaves']
    if 'agartha:' + n['leaves'] not in json.dumps(table):
        raise SystemExit('leaves loot without its own block: ' + n['leaves'])
    return table


def weighted(base_state, laced_name):
    laced = {'Name': 'agartha:' + laced_name, **({'Properties': base_state['Properties']} if 'Properties' in base_state else {})}
    return {'type': 'minecraft:weighted_state_provider', 'entries': [
        {'data': base_state, 'weight': 55}, {'data': laced, 'weight': 45}]}


def lace_tree(tree, swaps):
    """Swap simple trunk and foliage providers for the 55/45 base/laced mix (as the
    existing laced trees do). swaps: base block id -> laced block name."""
    tree = copy.deepcopy(tree)
    cfg = tree['config']
    changed = 0
    for field in ('trunk_provider', 'foliage_provider'):
        provider = cfg.get(field)
        if provider and provider.get('type') == 'minecraft:simple_state_provider':
            state = provider['state']
            if state['Name'] in swaps:
                cfg[field] = weighted(state, swaps[state['Name']])
                changed += 1
        elif provider and provider.get('type') == 'minecraft:weighted_state_provider':
            raise SystemExit('already weighted: ' + json.dumps(provider)[:80])
    if changed != 2:
        raise SystemExit(f'expected trunk and foliage swaps, got {changed}: {json.dumps(cfg)[:200]}')
    return tree


lang = load(A / 'lang/en_us.json')
tags = {}


def tag(kind, n, ids, namespace='minecraft'):
    tags.setdefault((namespace, kind, n), set()).update(ids)


manifest = {}
for index, (colour, base) in enumerate(VARIANTS):
    fam = family(colour, base)
    n = names(colour, base)
    b = base_blocks(base)
    source = SOURCES[colour][(sum(map(ord, base)) + index) % len(SOURCES[colour])]
    src = source_textures(colour, source)
    images = base_textures(base)
    for kind in ('log', 'log_top', 'stripped', 'stripped_top', 'leaves', 'sapling'):
        laced, emissive = lace(images[kind], src[kind], snap=kind == 'sapling')
        texture = {'log': n['log'], 'log_top': n['log'] + '_top', 'stripped': n['stripped'],
                   'stripped_top': n['stripped'] + '_top', 'leaves': n['leaves'], 'sapling': n['sapling']}[kind]
        save_png(laced, texture)
        save_png(emissive, texture + '_e')
    tex = lambda t: 'agartha:block/' + t
    # Logs and wood.
    for kind, side, end in [('log', n['log'], n['log'] + '_top'), ('stripped', n['stripped'], n['stripped'] + '_top')]:
        block = n[kind]
        put(A / 'models/block' / f'{block}.json', emissive_model('minecraft:block/cube_column', {'side': tex(side), 'end': tex(end)}))
        put(A / 'models/block' / f'{block}_horizontal.json',
            emissive_model('minecraft:block/cube_column_horizontal', {'side': tex(side), 'end': tex(end)}))
        put(A / 'blockstates' / f'{block}.json', pillar_state('agartha:block/' + block, 'agartha:block/' + block + '_horizontal'))
        wood = n['wood'] if kind == 'log' else n['stripped_wood']
        put(A / 'models/block' / f'{wood}.json', emissive_model('minecraft:block/cube_column', {'side': tex(side), 'end': tex(side)}))
        put(A / 'blockstates' / f'{wood}.json', pillar_state('agartha:block/' + wood, 'agartha:block/' + wood))
    tinted = base in FOLIAGE or base in CONSTANT_TINT
    leaves_parent = 'minecraft:block/leaves' if tinted else 'minecraft:block/cube_all'
    put(A / 'models/block' / f"{n['leaves']}.json", emissive_model(leaves_parent, {'all': tex(n['leaves'])}, tinted=tinted))
    put(A / 'blockstates' / f"{n['leaves']}.json", {'variants': {'': {'model': 'agartha:block/' + n['leaves']}}})
    put(A / 'models/block' / f"{n['sapling']}.json",
        emissive_model('minecraft:block/cross', {'cross': tex(n['sapling'])}, ambient=False))
    put(A / 'blockstates' / f"{n['sapling']}.json", {'variants': {'': {'model': 'agartha:block/' + n['sapling']}}})
    # Items.
    for kind in ('log', 'stripped', 'wood', 'stripped_wood', 'leaves'):
        item = {'model': {'type': 'minecraft:model', 'model': 'agartha:block/' + n[kind]}}
        if kind == 'leaves' and tinted:
            colour_value = CONSTANT_TINT.get(base, -12012264)
            item['model']['tints'] = [{'type': 'minecraft:constant', 'value': colour_value}]
        put(A / 'items' / f'{n[kind]}.json', item)
    put(A / 'models/item' / f"{n['sapling']}.json", {'parent': 'minecraft:item/generated', 'textures': {'layer0': tex(n['sapling'])}})
    put(A / 'items' / f"{n['sapling']}.json", {'model': {'type': 'minecraft:model', 'model': 'agartha:item/' + n['sapling']}})
    for block in n.values():
        lang['block.agartha.' + block] = title(block)
    # Loot: laced blocks drop themselves with Silk Touch, else the base block.
    for kind in ('log', 'stripped', 'wood', 'stripped_wood'):
        put(D / 'loot_table/blocks' / f'{n[kind]}.json', silk_or(n[kind], b[kind]))
    put(D / 'loot_table/blocks' / f"{n['leaves']}.json", leaves_loot(colour, base, n))
    put(D / 'loot_table/blocks' / f"{n['sapling']}.json", self_loot(n['sapling']))
    # Bark recipes, as for every log with a wood block.
    for log_kind, wood_kind in [('log', 'wood'), ('stripped', 'stripped_wood')]:
        recipe = vanilla('data/minecraft/recipe/oak_wood.json')
        recipe['key']['#'] = 'agartha:' + n[log_kind]
        recipe['result']['id'] = 'agartha:' + n[wood_kind]
        put(D / 'recipe' / f'{n[wood_kind]}.json', recipe)
    # Tags: logs craft the base planks (through the base's log tag), burn and are axe-mined;
    # leaves are hoe-mined through #minecraft:leaves.
    logs = [n['log'], n['stripped'], n['wood'], n['stripped_wood']]
    ids = ['agartha:' + x for x in logs]
    for kind in ('block', 'item'):
        tag(kind, 'logs', ids)
        tag(kind, 'logs_that_burn', ids)
        tag(kind, 'leaves', ['agartha:' + n['leaves']])
        tag(kind, 'saplings', ['agartha:' + n['sapling']])
        if base in VANILLA:
            tag(kind, f'{base}_logs', ids)
        else:
            tag(kind, f'{base}_logs', ids, namespace='agartha')
    tag('block', 'mineable/axe', ids)
    # Sapling growth: the base tree with the 55/45 crystal mix.
    swaps_for = lambda species: {f'minecraft:{species}_log': n['log'], f'minecraft:{species}_leaves': n['leaves']}
    if base in VANILLA:
        for shape in VANILLA_SHAPES[base]:
            swaps = swaps_for(base)
            if shape == 'jungle_bush':
                # Vanilla's jungle bush is a jungle trunk under oak leaves.
                swaps = {'minecraft:jungle_log': n['log'], 'minecraft:oak_leaves': names(colour, 'oak')['leaves']}
            tree = lace_tree(vanilla(f'data/minecraft/worldgen/configured_feature/{shape}.json'), swaps)
            put(D / 'worldgen/configured_feature' / f'{colour}_laced_{shape}.json', tree)
        put(D / 'worldgen/configured_feature' / f'{fam}_tree.json',
            lace_tree(vanilla(f'data/minecraft/worldgen/configured_feature/{SAPLING_SHAPE[base]}.json'), swaps_for(base)))
    elif base == 'palm':
        put(D / 'worldgen/configured_feature' / f'{fam}_tree.json', {'type': f'agartha:{fam}_growth', 'config': {}})
    else:
        tree = load(D / 'worldgen/configured_feature' / f'{base}_tree.json')
        swaps = {b['log']: n['log'], b['leaves']: n['leaves']}
        put(D / 'worldgen/configured_feature' / f'{fam}_tree.json', lace_tree(tree, swaps))
    manifest[fam] = {'colour': colour, 'base': base, 'vanilla': base in VANILLA, 'source': source,
                     'blocks': n, 'base_blocks': b,
                     'tint': 'foliage' if base in FOLIAGE else CONSTANT_TINT.get(base)}

# Tags and lang.
for (namespace, kind, n), ids in sorted(tags.items()):
    path = R / 'data' / namespace / 'tags' / kind / f'{n}.json'
    d = load(path) if path.exists() else {'replace': False, 'values': []}
    d['values'] = sorted(set(d['values']) | ids)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(d, indent=2) + '\n')
(A / 'lang/en_us.json').write_text(json.dumps(lang, indent=2) + '\n')


# Every laced block drops itself with Silk Touch (shears too for leaves). The ordinary drop
# stays: laced wood still yields the base family's block without it.
def own_item(block):
    return block.replace('_wall_sign', '_sign')


def silk_self(table, block):
    me = 'agartha:' + own_item(block)
    text = json.dumps(table)
    if 'minecraft:silk_touch' in text:
        # Leaves, bookshelves: the existing Silk Touch (or shears) branch gives the block.
        def fix(node):
            if isinstance(node, dict):
                if node.get('type') == 'minecraft:item' and 'silk_touch' in json.dumps(node.get('conditions', [])):
                    node['name'] = me
                for v in node.values():
                    fix(v)
            elif isinstance(node, list):
                for v in node:
                    fix(v)
        fix(table)
        return table
    for pool in table['pools']:
        entries = []
        for entry in pool['entries']:
            if entry.get('type') == 'minecraft:item' and entry['name'] != me:
                silk = copy.deepcopy(entry)
                silk['name'] = me
                silk['conditions'] = silk.get('conditions', []) + [SILK]
                entries.append({'type': 'minecraft:alternatives', 'children': [silk, entry]})
            else:
                entries.append(entry)
        pool['entries'] = entries
    return table


silk_fixed = []
for state in sorted((A / 'blockstates').glob('*.json')):
    block = state.stem
    if '_laced_' not in block or block.startswith('potted_'):
        continue
    path = D / 'loot_table/blocks' / f'{block}.json'
    table = load(path)
    me = 'agartha:' + own_item(block)
    fixed = silk_self(copy.deepcopy(table), block)
    if fixed != table:
        path.write_text(json.dumps(fixed, indent=2) + '\n')
        silk_fixed.append(block)
    if f'"{me}"' not in json.dumps(fixed):
        raise SystemExit('laced block not obtainable: ' + block)

put(R / 'laced_variants.json', manifest)
print(f'{len(VARIANTS)} laced variants, {len(owned)} files; Silk Touch drops added to {len(silk_fixed)} laced loot tables')
