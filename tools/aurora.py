"""Converte os seis projetos V3.2 para poses Java 1.21.1. Requer NumPy."""
import json
from pathlib import Path
import shutil
import numpy as np

SRC = Path('models/aurora')
ROOT = Path('src/main/resources/assets/mineflux')
ITEMS = ROOT/'models/item'
TOOLS = dict(industrial='industrial_pickaxe', cristalina='crystalline_pickaxe',
             vulcanica='volcanic_pickaxe', plasma='plasma_drill',
             abissal='abyssal_extractor', canhao='quantum_shredder')


def matrix(axis, angle):
    i, j = (axis+1)%3, (axis+2)%3
    result = np.eye(3)
    c, s = np.cos(np.deg2rad(angle)), np.sin(np.deg2rad(angle))
    result[i,i] = result[j,j] = c
    result[i,j], result[j,i] = -s, s
    return result


def rotation(angles):
    result = np.eye(3)
    for axis, angle in enumerate(angles):
        result = matrix(axis, angle) @ result
    return result


def pose(model, frame, key):
    bones = {a['uuid']: a for a in model['groups']}
    clips = model['animations'][0]['animators']
    parts = {}
    for group in model['outliner']:
        uid = group['uuid']
        pivot = np.array(bones[uid]['origin'])
        channels = {}
        for k in clips.get(uid, {}).get('keyframes', []):
            if abs(k['time'] - frame/4) < .001:
                channels[k['channel']] = np.array([float(k['data_points'][0][c]) for c in 'xyz'])
        angles = channels.get('rotation', [0]*3)
        # Uma volta contínua por ciclo evita aliasing do rotor de três voltas.
        if bones[uid]['name'] == 'drill_rotor':
            angles = [45*frame, 0, 0]
        transform = rotation(angles) @ np.diag(channels.get('scale', [1]*3))
        offset = pivot + channels.get('position', 0) - transform @ pivot
        for child in group['children']:
            parts[child] = transform, offset
    result = []
    for cube in model['elements']:
        transform, offset = parts[cube['uuid']]
        origin = np.array(cube['origin'])
        lo, hi = np.array(cube['from']), np.array(cube['to'])
        local = rotation(cube['rotation'])
        center = transform @ (origin + local @ ((lo+hi)/2-origin)) + offset + 8
        basis = transform @ local
        # Escolhe orientação legal com o menor erro de alinhamento dos eixos.
        axes = basis / np.maximum(np.linalg.norm(basis, axis=0), 1e-8)
        scores = np.abs(CANDIDATES.transpose(0,2,1) @ axes)
        best = np.argmax(np.sum(np.max(scores, axis=1)**2, axis=1))
        axis, angle = OPTIONS[best]
        lengths = np.maximum(.02, np.linalg.norm(basis,axis=0)*(hi-lo))
        # Uma troca de eixos representa quartos de volta sem perder volume.
        order = np.argmax(scores[best], axis=0)
        size = lengths[np.argsort(order)] if len(set(order)) == 3 else lengths
        def vec(v):
            return v.round(4).tolist()
        item = {'from':vec(center-size/2), 'to':vec(center+size/2),
                'faces':{face:{'uv':[v/16 for v in data['uv']], 'texture':'#atlas'}
                         for face,data in cube['faces'].items()}}
        if angle:
            item['rotation'] = dict(axis='xyz'[axis], angle=angle, origin=vec(center))
        if cube['name'] in ('lit','glow','light'):
            item['shade'] = False
        assert all(-16 <= a < b <= 32 for a,b in zip(item['from'],item['to'])), key
        result.append(item)
    return result


OPTIONS = [(axis,angle) for axis in range(3) for angle in (0,22.5,-22.5,45,-45)]
CANDIDATES = np.array([matrix(*opt) for opt in OPTIONS])


def bake(key, name):
    source = json.loads((SRC/'modelos'/f'{key}.bbmodel').read_text())
    base = ITEMS/f'{name}.json'
    old = json.loads(base.read_text())
    display = old['display']
    pick = key in ('industrial','cristalina','vulcanica')
    display['gui'] = dict(rotation=[14,-24,-20 if pick else -10],
                          translation=[0,-.9 if pick else 0,0], scale=[.55]*3)
    for hand in ('left','right'):
        display[f'firstperson_{hand}hand']['scale'] = [.45 if pick else .46]*3
        display[f'thirdperson_{hand}hand']['scale'] = [.5]*3
    atlas = f'v32_{key}'
    shutil.copyfile(SRC/'texturas'/f'{key}.png', ROOT/'textures/item'/f'{atlas}.png')
    def save(path, data):
        path.write_text(json.dumps(data,separators=(',',':'))+'\n')
    for frame in range(8):
        data = dict(gui_light='front', textures=dict(atlas='mineflux:item/'+atlas,particle='mineflux:item/'+atlas),
                    display=display,elements=pose(source, frame, key))
        save(ITEMS/f'{name}_forge_{frame}.json',data)
        if frame==0:
            overrides = old['overrides']
            for i,entry in enumerate(overrides,1):
                # Recuo somente nos estados de mineração e carga.
                index = 0 if key=='canhao' and i<8 else i%8
                entry['model'] = f'mineflux:item/{name}_forge_{index}'
            save(base,dict(data,overrides=overrides))
    print(name,len(source['elements']))


if __name__ == '__main__':
    for key,name in TOOLS.items():
        bake(key,name)
