"""Validate shipped physical Nexus models; no external dependencies, no Minecraft runtime."""
import hashlib
import json
import struct
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
A=ROOT/'src/main/resources/assets/mineflux'
IDS=(ROOT/'tools/atelier_ids.txt').read_text().splitlines()
MOVING={'sell','bag','receipt','balance','album','talents','forge','modules',
        'oracle_0','oracle_1','oracle_2','compass'}
AXES={'west':(0,0),'east':(0,16),'down':(1,0),'up':(1,16),'north':(2,0),'south':(2,16)}
def read(path):
    return json.loads((A/path).read_text(encoding='utf8'))
def model(id,active=False):
    return read('models/block/'+id+('_active' if active else '')+'.json')
def material(e):
    return next(iter(e['faces'].values()))['texture']

def validate():
    faces=boxes=states=0
    assert len(IDS)==len(set(IDS))==43
    for id in IDS:
        active=id.removeprefix('atelier_') in MOVING
        variants=read('blockstates/'+id+'.json')['variants']
        assert set(variants)==({'active=false','active=true'} if active else {''}),id
        assert read('models/item/'+id+'.json')['parent']=='mineflux:block/'+id
        seen=set()
        for prop,var in variants.items():
            a=prop=='active=true'
            assert var['model']=='mineflux:block/'+id+('_active' if a else '') and var['y'] in (0,90,180,270)
            m=model(id,a); states+=1
            encoded=json.dumps(m,sort_keys=True).encode()
            seen.add(hashlib.sha256(encoded).digest())
            for path in m['textures'].values():
                assert path.startswith('mineflux:block/atelier_')
                data=(A/'textures'/(path.split(':',1)[1]+'.png')).read_bytes()
                assert data[:8]==b'\x89PNG\r\n\x1a\n' and struct.unpack('>II',data[16:24])==(16,16)
            assert 3<=len(m['elements'])<=50,id
            for e in m['elements']:
                lo,hi=e['from'],e['to']
                assert all(-3<=l<h<=17 for l,h in zip(lo,hi)),(id,lo,hi)
                assert e['faces'] and set(e['faces']).issubset(AXES)
                boxes+=1;faces+=len(e['faces'])
                for side,f in e['faces'].items():
                    assert f['texture'][1:] in m['textures'] and f['texture'].startswith('#')
                    u,v,U,V=f['uv'];assert 0<=u<U<=16 and 0<=v<V<=16
                    if 'cullface' in f:
                        axis,edge=AXES[side]
                        assert f['cullface']==side and (lo if edge==0 else hi)[axis]==edge
                        assert all(0<=lo[k]<hi[k]<=16 for k in range(3) if k!=axis)
        assert len(seen)==len(variants),(id,'poses identical')
    # The actual ward geometry projected into a binary grid must differ independent of colors.
    grids=[]
    for i in range(8):
        pieces=[e for e in model('atelier_gate_'+str(i))['elements']
                if e['from'][2]==-1.25 and e['to'][2]-e['from'][2]>=1.95]
        grid=set()
        for j in range(7):
            for x in range(7):
                X,Y=3.45+(x+.5)*1.3,11.7-(j-.5)*1.3
                if any(e['from'][0]<X<e['to'][0] and e['from'][1]<Y<e['to'][1] for e in pieces):
                    grid.add((x,j))
        assert 13<=len(grid)<=37 and all(len(grid^other)>=7 for other in grids),(i,grid)
        grids.append(grid)
    # Both pans really tip about the central support, and recorded poses stay in their target.
    def pans(active):
        return {e['from'][0]:e['from'][1] for e in model('atelier_sell',active)['elements']
                if material(e)=='#gold' and e['from'][2]==5 and e['to'][0]-e['from'][0]==5}
    idle,used=pans(False),pans(True)
    assert idle[1]==idle[10] and used[1]<idle[1] and used[10]>idle[10]
    assert states==55 and faces<=7100,(states,faces)
    print(f'OK: {len(IDS)} blocos / {states} poses, {boxes} cuboides e {faces} faces; 8 chaves legíveis sem cor.')
if __name__=='__main__':validate()
