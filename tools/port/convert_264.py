#!/usr/bin/env python3
"""26.3 -> 26.4 data formats. Idempotent. Run from the root of the worktree: python3 -I tools/port/convert_264.py"""
import json, pathlib

ROOTS = [pathlib.Path('common/src/generated/resources'), pathlib.Path('common/src/main/resources')]
# entity type tags of effect immunity (LivingEntity.canBeAffected reads only these now)
RENAMED = {'freeze_immune_entity_types': ['immune_to_freezing'], 'ignores_poison_and_regen': ['immune_to_poison', 'immune_to_regeneration']}


def density(node):
    """minecraft:interpolated {cell_size_xz, cell_size_y, X} -> minecraft:upscale {X, x, y, z}"""
    if isinstance(node, list): return [density(n) for n in node]
    if not isinstance(node, dict): return node
    node = {k: density(v) for k, v in node.items()}
    if node.get('type') == 'minecraft:interpolated':
        xz, y = node.pop('cell_size_xz'), node.pop('cell_size_y')
        node['type'] = 'minecraft:upscale'
        for axis, size in (('x', xz), ('y', y), ('z', xz)):
            node[axis] = {'cell_size': size, 'mode': 'interpolate_linear'}
    return node


def save(path, old, new):
    if new != old:
        path.write_text(json.dumps(new, indent=2, ensure_ascii=False) + '\n')
        print('converted', path)


for root in ROOTS:
    for path in list(root.glob('**/worldgen/noise_settings/*.json')) + list(root.glob('**/worldgen/density_function/**/*.json')):
        old = json.loads(path.read_text())
        new = density(old)
        block = new.pop('default_block', None) if 'noise_settings' in path.parts else None
        save(path, old, new)
        if block:
            # no default block any more: the material rule has to end with it, or the world is air
            name = new['material_rule'] if isinstance(new.get('material_rule'), str) else None
            if name is None:
                raise SystemExit('%s: inline material rule, add the default block by hand: %s' % (path, new.keys()))
            ns, rule = name.split(':')
            rule_path = path.parents[1] / 'material_rule' / (rule + '.json')
            old = json.loads(rule_path.read_text())
            last = {'type': 'minecraft:block', 'result_state': block}
            assert old['type'] == 'minecraft:sequence'
            save(rule_path, old, old if old['sequence'][-1] == last else {**old, 'sequence': old['sequence'] + [last]})
    for old_name, names in RENAMED.items():
        for path in root.glob('**/minecraft/tags/entity_type/%s.json' % old_name):
            for name in names:
                path.with_name(name + '.json').write_text(path.read_text())
            path.unlink()
            print('renamed', path, names)
