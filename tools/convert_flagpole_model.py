"""Convert the supplied 4x16px Blockbench free model into four Java block models.

Source: tools/silver_flagpole_source.bbmodel (untouched user artwork).
Coordinates: the source is centred on X/Z and spans Y=0..64. Java block models
are normalised into a 0..16 cube; X/Z gain 8, Y loses the segment's starting Y.
UVs in the v5 atlas are texture pixels; Java model UVs use 0..16, so multiply
by 16/texture_width. Vanilla 1.20.1 permits only 0/22.5/45 degree element
rotations; the four 24 degree gusset ribs are snapped to 22.5 degrees.
"""
from pathlib import Path
import base64, json

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / 'tools/silver_flagpole_source.bbmodel'
ASSETS = ROOT / 'src/main/resources/assets/yutong_flag'
PARTS = {'Base_01': ('flag_base', 0), 'Crank_post_02': ('flag_pole_special', 16),
         'Extension_03': ('flag_pole', 32), 'Finial_04': ('flag_top', 48)}

def num(v):
    r = round(float(v), 5)
    return int(r) if r.is_integer() else r

raw = json.loads(SOURCE.read_text(encoding='utf-8'))
res = raw['resolution']['width']
assert res == raw['resolution']['height'] == 64
by_uuid = {g['uuid']: g for g in raw['groups']}
elements = {e['uuid']: e for e in raw['elements']}

def convert(uuid, base, part, stats):
    e = elements[uuid]
    stats['cubes'] += 1
    if e.get('rotation'):
        stats['rotated'].append(e['name'])
    el = {'name': e['name'],
          'from': [num(e['from'][0] + 8), num(e['from'][1] - base), num(e['from'][2] + 8)],
          'to': [num(e['to'][0] + 8), num(e['to'][1] - base), num(e['to'][2] + 8)]}
    rot = e.get('rotation')
    if rot and any(abs(float(x)) > 1e-6 for x in rot):
        vals = [(('x', 'y', 'z')[i], abs(float(x)), float(rot[i])) for i, x in enumerate(rot) if abs(float(x)) > 1e-6]
        assert len(vals) == 1, (e['name'], rot)
        axis, angle, signed = vals[0]
        if abs(angle - 24.0) < 1e-6:
            angle = 22.5
            stats['snapped'].append(e['name'])
        assert abs(angle) in (22.5, 45.0), (e['name'], angle)
        o = e['origin']
        el['rotation'] = {'origin': [num(o[0] + 8), num(o[1] - base), num(o[2] + 8)],
                          'axis': axis, 'angle': num((1 if signed > 0 else -1) * angle)}
    el['shade'] = bool(e.get('shade', True))
    el['faces'] = {}
    for direction, face in e['faces'].items():
        assert face.get('texture') is not None
        uv = [num(float(x) * 16.0 / res) for x in face['uv']]
        f = {'uv': uv, 'texture': '#0'}
        if face.get('rotation'):
            f['rotation'] = face['rotation']
        if face.get('tintindex') is not None:
            f['tintindex'] = face['tintindex']
        el['faces'][direction] = f
    return el

for gname, (model_name, low) in PARTS.items():
    stats = {'cubes': 0, 'rotated': [], 'snapped': []}
    root = next(n for n in raw['outliner'] if by_uuid[n['uuid']]['name'] == gname)
    assert by_uuid[root['uuid']]['children'] == []
    out = []  # Blockbench outliner can list direct-out-of-order; element order does not matter
    def walk(node):
        if isinstance(node, str):
            out.append(convert(node, low, gname, stats))
        else:
            for c in node.get('children', []): walk(c)
    # In this free-format export groups[] only holds names; outliner holds the hierarchy.
    for c in root['children']: walk(c)
    assert stats['cubes'] > 0
    model = {'parent': 'minecraft:block/block',
             'textures': {'particle': 'yutong_flag:block/silver_flagpole', '0': 'yutong_flag:block/silver_flagpole'},
             'elements': out,
             'display': {'gui': {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [0.625, 0.625, 0.625]},
                         'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.25, 0.25, 0.25]},
                         'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [0.5, 0.5, 0.5]},
                         'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.375, 0.375, 0.375]},
                         'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0, 0], 'scale': [0.4, 0.4, 0.4]},
                         'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 0, 0], 'scale': [0.4, 0.4, 0.4]}}}
    (ASSETS / 'models/block' / (model_name + '.json')).write_text(json.dumps(model, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    (ASSETS / 'models/item' / (model_name + '.json')).write_text(json.dumps({'parent': 'yutong_flag:block/' + model_name}, indent=2) + '\n', encoding='utf-8')
    variants = {'': {'model': 'yutong_flag:block/' + model_name}}
    if model_name == 'flag_pole_special':
        # Activation is functional only. Native model y=0 has the crank towards north;
        # clockwise blockstate turns mirror the four placed FACING values.
        variants = {}
        for activated in ('false', 'true'):
            for facing, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
                variants[f'activated={activated},facing={facing}'] = {
                    'model': 'yutong_flag:block/' + model_name, 'y': y}
    (ASSETS / 'blockstates' / (model_name + '.json')).write_text(json.dumps({'variants': variants}, indent=2) + '\n', encoding='utf-8')
    print(f'{gname} -> {model_name}: {stats}')

texture = raw['textures'][0]
assert texture['name'] == 'Silver_Flagpole.png'
encoded = texture['source'].split(',', 1)[1]
tex_dir = ASSETS / 'textures/block'
(tex_dir / 'silver_flagpole.png').write_bytes(base64.b64decode(encoded))
for stale in ['flag_pole_special_active.json']:
    (ASSETS / 'models/block' / stale).unlink(missing_ok=True)
for stale in ['pole_base.png', 'pole_basic.png', 'pole_finial.png', 'pole_special.png', 'pole_special_active.png', 'pole_top.png']:
    (tex_dir / stale).unlink(missing_ok=True)
print('texture: silver_flagpole.png', (tex_dir / 'silver_flagpole.png').stat().st_size, 'bytes')
