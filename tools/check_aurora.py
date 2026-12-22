"""Verifica a ligação entre V3.2, os modelos ativos e o JAR final."""
from pathlib import Path
from zipfile import ZipFile
import json
import sys

root = 'assets/mineflux/'
keys = ('industrial','cristalina','vulcanica','plasma','abissal','canhao')
items = ('industrial_pickaxe','crystalline_pickaxe','volcanic_pickaxe','plasma_drill',
         'abyssal_extractor','quantum_shredder')
with ZipFile(sys.argv[1]) as jar:
    hub = json.loads(jar.read('data/mineflux/dimension_type/hub.json'))
    assert hub['fixed_time']==3200 and hub['has_skylight']
    total = 0
    for key,item in zip(keys,items):
        bb = json.loads(Path(f'models/aurora/modelos/{key}.bbmodel').read_text())
        atlas = f'item/v32_{key}'
        assert jar.read(root+'textures/'+atlas+'.png') == Path(f'models/aurora/texturas/{key}.png').read_bytes()
        def load(name):
            m = json.loads(jar.read(root+'models/item/'+name+'.json'))
            assert m['textures']['atlas']=='mineflux:'+atlas
            assert len(m['elements'])==len(bb['elements'])
            for cube in m['elements']:
                assert all(-16<=a<b<=32 for a,b in zip(cube['from'],cube['to']))
                assert len(cube['faces'])==6
                for face in cube['faces'].values():
                    assert face['texture']=='#atlas' and all(0<=v<=16 for v in face['uv'])
            return m
        base = load(item)
        total += len(base['elements'])
        thresholds = [o['predicate']['mineflux:animation'] for o in base['overrides']]
        assert sorted(set(thresholds))==thresholds
        assert {o['model'] for o in base['overrides']}=={f'mineflux:item/{item}_forge_{n}' for n in range(8)}
        poses = [load(item+'_forge_'+str(n))['elements'] for n in range(8)]
        assert poses[0]==base['elements'] and len(set(map(str,poses)))>=4
        print(item,len(base['elements']),len(set(map(str,poses))),'poses distintas')
    assert total==875
