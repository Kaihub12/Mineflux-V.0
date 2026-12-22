"""Modelo da ferramenta inicial. Execute com Python e Pillow."""
from pathlib import Path
from PIL import Image
import json

def build(root):
    base=Path(root)
    colors=['224566','477294','86a6c4','c5e2ed','fff7df','008796','09c4bd','7bfff4','d15c31','ff9625','ffce49','bbffff']
    atlas=Image.new('RGB',(64,64))
    for i,c in enumerate(colors):
        pixel=tuple(bytes.fromhex(c))
        for y in range(16):
            for x in range(16):
                v=8 if y==0 else -9 if y==15 else (x*17+y*7)%7-3
                atlas.putpixel((16*(i%4)+x,16*(i//4)+y),tuple(min(255,max(0,n+v)) for n in pixel))
    atlas.save(base/'textures/item/service_pickaxe.png')
    models=base/'models/item'
    elements=[]
    def box(x,y,z,w,h,d,c,a=0):
        lo=[round(v-s/2,4) for v,s in zip((x,y,z),(w,h,d))]
        hi=[round(v+s/2,4) for v,s in zip((x,y,z),(w,h,d))]
        u,v=c%4*4,c//4*4
        e={'from':lo,'to':hi,'faces':{f:{'uv':[u,v,u+4,v+4],'texture':'#atlas'} for f in ('north','south','up','down','east','west')}}
        if a:e['rotation']={'origin':[x,y,z],'axis':'z','angle':a}
        if c in [7,11]:e['shade']=False
        elements.append(e)
    box(8,5.6,8,1.7,14.6,1.7,0)
    box(8,7.8,8,1.88,6,1.87,2)
    box(8,8,8,1.94,4.6,1.95,5)
    for s in (-1,1):
        box(8,8,8+s*1.04,.58,4,.22,7)
        box(8+s*.76,8,8,.38,5.5,2.12,3)
    for i in range(6):
        box(8,-.35+i*.89,8,2.03,.71,2.03,1 if i%2 else 5)
    for y in (-1.22,4.95,10.38):
        box(8,y,8,2.57,.82,2.37,8)
        box(8,y+.19,8,2.64,.4,2.44,10)
    box(8,-1.96,8,1.9,.64,1.96,1)
    box(8,13.2,8,13.3,2.9,2.46,0)
    for s in (-1,1):
        def arm(x,y,w,h,d,c,a=0):box(8+s*x,y,8,w,h,d,c,-s*a)
        arm(4.38,13.86,4.6,2.32,3.12,5)
        arm(4.38,14.77,4.48,.68,3.27,6)
        arm(4.39,12.15,4.5,.6,2.84,3)
        arm(7.05,13.05,2.35,2.97,2.79,4,22.5)
        arm(8.41,11.89,2.49,2.15,2.03,2,45)
        arm(9.38,10.59,2.76,1.34,1.51,3,45)
        arm(10.22,9.37,1,1.89,1.13,4,-22.5)
        arm(5.97,13.52,.85,3.62,3.58,9,22.5)
        arm(2.82,13.46,.77,3.86,3.47,10)
        for face in (-1,1):
            for i in range(3):
                box(8+s*(3.58+i*.6),13.61,8+face*1.61,.31,1.03,.19,7,-s*22.5)
            box(8+s*7.16,13,8+face*1.45,.72,.72,.18,1,45)
    box(8,13.18,8,4.48,4.14,3.92,1)
    box(8,15.38,8,3.55,.72,3.39,4)
    box(8,15.91,8,1.71,.46,2.44,9)
    for face in (-1,1):
        for j,(w,c) in enumerate([(3.52,0),(3.04,10),(2.41,5),(1.91,7),(.94,11)]):
            box(8,13.19,8+face*(2+j*.19),w,w,.26,c,45)
        for dx in (-1.81,1.81):
            for dy in (-1.59,1.59):box(8+dx,13.19+dy,8+face*2.08,.46,.46,.3,3)
    display=json.loads((models/'industrial_pickaxe.json').read_text())['display']
    display['gui'].update(rotation=[12,-24,-31],translation=[-.7,.22,0],scale=[.63]*3)
    model=dict(gui_light='front',textures=dict(atlas='mineflux:item/service_pickaxe',particle='mineflux:item/service_pickaxe'),display=display,elements=elements)
    (models/'service_pickaxe.json').write_text(json.dumps(model,separators=(',',':'))+'\n')
    print('Serviço:',len(elements),'volumes')
if __name__=='__main__':
    build(Path(__file__).resolve().parents[1]/'src/main/resources/assets/mineflux')
