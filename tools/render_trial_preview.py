#!/usr/bin/env python3
"""Orthographic studio proof derived from the exact authored voxel asset.
Not textures/shaders, dynamic effects, or a Minecraft screenshot."""
from pathlib import Path
import argparse
from PIL import Image, ImageDraw, ImageFont

ROOT=Path(__file__).resolve().parents[1]
p=argparse.ArgumentParser();p.add_argument('out',type=Path);args=p.parse_args()
vox={}
for line in (ROOT/'src/main/resources/data/mineflux/trial/voxels.tsv').read_text().splitlines():
    x,y,z,b=line.split('\t');vox[int(x),int(y),int(z)]=b
colors={'deepslate_bricks':(58,64,73),'polished_deepslate':(77,84,93),'deepslate_tiles':(43,49,58),
'calcite':(217,214,200),'waxed_weathered_cut_copper':(99,143,124),'ochre_froglight':(241,194,110),
'polished_blackstone':(38,35,48),'chiseled_deepslate':(111,113,122),
'waxed_oxidized_cut_copper':(72,135,130),'pearlescent_froglight':(204,174,198),
'polished_tuff':(105,116,108),'verdant_froglight':(189,225,164)}
W,H=1700,1050
im=Image.new('RGB',(W,H),(18,23,33));d=ImageDraw.Draw(im)
def font(n,b=False):
    file='/usr/share/fonts/truetype/dejavu/DejaVuSans-'+('Bold' if b else 'Book')+'.ttf'
    try:return ImageFont.truetype(file,n)
    except OSError:return ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',n)
d.rounded_rectangle((32,32,1668,1018),radius=26,fill=(25,32,44),outline=(70,88,98),width=2)
d.text((62,52),'MERIDIANO PARTIDO',font=font(43,True),fill=(236,240,238))
d.text((62,110),'PROVA INFINITA   /   MINEFLUX 0.53',font=font(22),fill=(127,186,169))
d.text((62,147),'Vista do volume gerada diretamente do mapa empacotado',font=font(19),fill=(183,196,205))
d.rounded_rectangle((56,190,1115,885),radius=18,fill=(16,22,33),outline=(50,66,78))
# Transform z for an entrance-facing view.
v={(x,y,63-z):b for (x,y,z),b in vox.items()}
s=10.3; ox=756;oy=250
def proj(x,y,z):return (ox+(x-z)*s,oy+(x+z)*s*.43-(y-63)*s*.88)
faces=[((1,0,0),[(1,0,0),(1,1,0),(1,1,1),(1,0,1)],.72),
       ((0,0,1),[(0,0,1),(1,0,1),(1,1,1),(0,1,1)],.55),
       ((0,1,0),[(0,1,0),(1,1,0),(1,1,1),(0,1,1)],1.0)]
for (x,y,z),block in sorted(v.items(),key=lambda a:(sum(a[0]),a[0][1],a[0][2])):
    rgb=colors[block]
    for (dx,dy,dz),points,shade in faces:
        if (x+dx,y+dy,z+dz) in v:continue
        col=tuple(int(a*shade) for a in rgb)
        ps=[proj(x+a,y+b,z+c) for a,b,c in points]
        d.polygon(ps,fill=col)
        # subtle edge to read blocks without making the build look like a wire mesh.
        if block in ('calcite','ochre_froglight','pearlescent_froglight','verdant_froglight'):
            d.line(ps+[ps[0]],fill=tuple(int(a*.78) for a in col),width=1)
d.text((72,844),'Geometria estática • materiais aproximados • sem renderizador do Minecraft',font=font(17),fill=(168,185,195))
# Floor plan: show only the actual floor and obstacle solids up to Y67 (exclude roofs).
d.rounded_rectangle((1130,190,1646,885),radius=18,fill=(16,22,33),outline=(50,66,78))
d.text((1150,210),'PLANTA DA CIRCULAÇÃO',font=font(21,True),fill=(228,235,237))
scale=9.0; x0=1165; z0=263
for x in range(32):
    for z in range(64):
        rgb=colors[vox[x,64,z]]
        obstacle=any((x,y,z) in vox for y in (65,66,67))
        if obstacle: rgb=tuple(int(c*.42) for c in colors[vox.get((x,65,z),'polished_blackstone')])
        X=x0+x*scale;Z=z0+z*scale
        d.rectangle((X,Z,X+scale-0.15,Z+scale-0.15),fill=rgb)
        if obstacle:d.line((X,Z,X+scale,Z+scale),fill=(93,99,105),width=1)
def center(x,z):return (x0+(x+.5)*scale,z0+(z+.5)*scale)
for x,z in [(15,7),(7,16),(23,16),(15,23),(7,31),(23,31),(7,37),(23,37),(15,41),(7,49),(7,55),(23,49),(23,55),(15,60)]:
    cx,cz=center(x,z);d.ellipse((cx-4,cz-4,cx+4,cz+4),outline=(255,247,220),width=2)
def label(z,n,title,desc):
    Y=z0+z*scale
    d.line((x0+32*scale+5,Y,x0+32*scale+20,Y),fill=(99,151,140),width=2)
    X=x0+32*scale+22
    d.text((X,Y-15),n,font=font(19,True),fill=(126,193,175))
    d.text((X,Y+8),title,font=font(17,True),fill=(230,236,239))
    d.text((X,Y+30),desc,font=font(14),fill=(165,181,191))
label(13,'I','TRAVESSIA','2 rotas')
label(32,'II','RUPTURA','4 alvos')
label(49,'III','ECO','4 abrigos')
d.text((1165,844),'14 alvos físicos em Y64',font=font(16),fill=(177,193,202))
d.text((62,918),'6.856 blocos   /   1.667 células de piso conectadas   /   8 chunks',font=font(26,True),fill=(218,229,226))
d.text((62,962),'Estudo de geometria do código; não representa gameplay, HUD, iluminação real nem desempenho.',font=font(20),fill=(164,183,194))
args.out.parent.mkdir(parents=True,exist_ok=True);im.save(args.out)
print(args.out)
