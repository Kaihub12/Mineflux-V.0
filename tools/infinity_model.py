"""Manopla do MineFlux. Sete estados em cubos nativos e atlas procedural de 64 px."""
from pathlib import Path
import json
from PIL import Image

root=Path('src/main/resources/assets/mineflux')
palette=['7A401F','AD621F','EB9A31','FFC347','FFE28B','FFF5C8','472D31','806252',
         'A554FF','258AFC','F3395E','FF8419','17C586','FFD523','B2CBD7','56728D']
atlas=Image.new('RGBA',(64,64))
for i,h in enumerate(palette):
    color=bytes.fromhex(h)
    for y in range(16):
        for x in range(16):
            light=(26 if y==0 or x==0 else -28 if y==15 or x==15 else 0)
            light+=((x//4+y*3)%7)-3
            if i in range(8,14):
                light+=55 if x+y<12 else -29 if x+y>20 else 0
            atlas.putpixel((i%4*16+x,i//4*16+y),tuple(max(0,min(255,c+light)) for c in color)+(255,))
atlas.save(root/'textures/item/infinity.png')

def model(stage,part=None):
    group=0
    cubes=[]
    def box(x,y,z,w,h,d,c,angle=0,axis='z'):
        center=[x+8,y+8,z+8]
        size=(w,h,d)
        u,v=c%4*4,c//4*4
        faces={name:{'uv':[u,v,u+4,v+4],'texture':'#metal'} for name in 'north south east west up down'.split()}
        e={'from':[round(a-b/2,3) for a,b in zip(center,size)],
           'to':[round(a+b/2,3) for a,b in zip(center,size)],'faces':faces}
        if angle:e['rotation']=dict(angle=angle,axis=axis,origin=center)
        if 8<=c<=13:e['shade']=False
        if part is None or group==part:cubes.append(e)
    def ring(x,y,z,r,c,depth=.32):
        for a in (0,45):
            box(x,y,z,r*1.82,r*.76,depth,c,a)
            box(x,y,z,r*.76,r*1.82,depth,c,a)
    def gem(n,x,y,z,r):
        ring(x,y,z,r,0)
        ring(x,y,z+.21,r*.88,4)
        ring(x,y,z+.39,r*.71,6)
        if n<stage:
            ring(x,y,z+.55,r*.59,n+8)
            box(x,y,z+.78,r*.69,r*.69,.24,n+8,45)
            box(x-.15*r,y+.21*r,z+.94,r*.26,r*.23,.1,5)
        else:box(x,y,z+.6,r*.5,r*.5,.12,7,45)
    # Punho escalonado, nervuras e brasão.
    box(0,-7,0,8.2,8.4,5.4,0)
    for j in range(3):
        y=-10+j*2.35
        box(0,y,0,10.8-j*.85,2.22,6.3-j*.22,2+j%2)
        box(0,y-.86,0,11-j*.85,.42,6.5-j*.22,4)
        for s in (-1,1):box(s*3.6,y,3.18,.45,1.55,.42,1,22.5*s)
    box(0,-7.7,3.24,4.4,5.8,.53,1)
    box(0,-7.7,3.58,3.82,5.3,.26,3)
    for s in (-1,1):
        for j in range(3):box(s*.8,-9+j*.99,3.86,1.96,.39,.2,0,s*22.5)
    box(0,-4.25,0,8.8,.68,6.4,6)
    box(0,-3.82,0,9.22,.48,6.62,4)
    # Palma, dedos articulados e polegar.
    box(0,.16,0,10.5,7.6,5.9,1)
    box(0,.43,2.74,9.94,6.72,1.25,3)
    for s in (-1,1):
        box(4.7*s,-.65,3,1.23,5.88,.97,2,-22.5*s)
        box(3.07*s,-1.87,3.48,.4,4.5,.33,4,-45*s)
        box(3.25*s,1.89,3.48,.35,3.98,.33,1,45*s)
        box(4.5*s,-2.6,3.6,.6,.6,.4,5,45)
    for j in range(4):
        x=(j-1.5)*2.71
        height=[6.25,7.7,7.26,5.7][j]
        if stage==7 and j<2:
            # Anelar e mínimo se fecham sobre a palma. Indicador e médio conduzem os ecos.
            box(x,4.7,0,2.4,2.12,3.85,6)
            box(x,5.4,-.46,2.48,2.36,3.82,3,-45,'x')
            box(x,6,-2.53,2.47,1.85,2.48,2)
            box(x,4.37,-3.65,2.29,2.16,1.97,4)
            box(x,5.44,1.06,2.01,.38,.32,4,-45,'x')
        else:
            if part is None:box(x,3.5+height/2,-.15,2.37,height,3.85,6)
            for k in range(3):
                group=15+j*3+k
                y=3.6+(k+.5)*height/3
                if part is not None:box(x,y,-.23*k,2.3,height/3+.32,3.58,6)
                box(x,y,-.23*k,2.5,height/3-.21,4.1,2+k%2)
                box(x,y+.34,-.23*k+2.1,1.95,.36,.28,4)
                box(x,y-.27,-.23*k+2.07,1.65,.24,.23,1)
            box(x,3.6+height,-.34,2.38,.55,4.02,4)
        group=0
        box(x,3.55,2.47,2.6,2.73,1.8,3)
        gem([3,0,2,1][j],x,3.86,3.48,1.21)
    box(5.8,-.8,.64,3.28,4.87,4.36,2,22.5)
    group=27
    box(6.87,1.24,-.2,2.94,3.17,3.94,1,22.5)
    box(7.45,2.98,-.88,2.79,2.66,3.42,3,22.5)
    group=0
    gem(4,5.96,-.55,2.96,1.23)
    ring(0,-.14,3.64,2.74,1)
    for s in [-1,1]:
        box(s*2.6,-.14,3.91,.72,.77,.35,5,45)
    gem(5,0,-.14,3.94,2.42)
    return dict(gui_light='front',textures=dict(metal='mineflux:item/infinity',particle='mineflux:item/infinity'),
        elements=cubes,display=dict(gui=dict(rotation=[8,-16,-12],scale=[.57]*3),
        fixed=dict(scale=[.55]*3),ground=dict(scale=[.35]*3)))
out=root/'models/item'
for i in range(8):
    obj=model(i)
    if i==0:
        obj['overrides']=[dict(predicate={'custom_model_data':n},model='mineflux:item/infinity_gauntlet_'+str(n)) for n in range(1,40)]
    path=out/('infinity_gauntlet'+('_'+str(i) if i else '')+'.json')
    path.write_text(json.dumps(obj,separators=(',',':'))+'\n')

# As peças permanecem no espaço local da luva e das ferramentas.
def write_part(n,obj):
    assert obj['elements']
    (out/f'infinity_gauntlet_{n}.json').write_text(json.dumps(obj,separators=(',',':'))+'\n')

for i in range(7):
    write_part(i+8,model(i,0))
for i in range(15,28):
    write_part(i,model(6,i))
for start,key,item,groups in [
        (28,'plasma','plasma_drill',['body','drill_rotor']),
        (30,'abissal','abyssal_extractor',['body','jaw_lower','jaw_upper','orb'])]:
    m=json.loads(Path('models/aurora/modelos',key+'.bbmodel').read_text())
    baked=json.loads((out/(item+'_forge_0.json')).read_text())
    positions={e['uuid']:i for i,e in enumerate(m['elements'])}
    bones={g['uuid']:g['name'] for g in m['groups']}
    for g in m['outliner']:
        part=start+groups.index(bones[g['uuid']])
        elements=[baked['elements'][positions[uid]] for uid in g['children']]
        write_part(part,dict(textures=baked['textures'],elements=elements))
for i,c in enumerate([8,9,10,11,12,13]):
    uv=[(c%4)*4,(c//4)*4,(c%4)*4+4,(c//4)*4+4]
    faces={side:dict(uv=uv,texture='#metal') for side in 'north south east west up down'.split()}
    spark={'from':[7.74]*3,'to':[8.26]*3,'shade':False,'faces':faces}
    write_part(34+i,dict(textures={'metal':'mineflux:item/infinity','particle':'mineflux:item/infinity'},elements=[spark]))
