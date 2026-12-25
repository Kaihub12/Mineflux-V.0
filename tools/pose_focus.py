"""Diagnostic flat-face projection of exact model geometry; approximate pixel scale at 5m/10m, not gameplay."""
import math,pathlib,sys
from PIL import Image,ImageDraw,ImageFont
from collections import defaultdict
repo,source,out=map(pathlib.Path,sys.argv[1:4]);by=defaultdict(list)
for line in source.read_text().splitlines():
 p=line.split();r=int(p[0]);s=p[1];u,v,w,h,d=map(int,p[3:8]);xyz=list(map(float,p[8:]));by[r,s].append((u,v,w,h,d,[xyz[i:i+3] for i in range(0,24,3)]))
im=Image.new('RGB',(1380,800),(17,23,31));dr=ImageDraw.Draw(im)
def text(x,y,t,n=16):dr.text((x,y),t,font=ImageFont.truetype('DejaVuSans.ttf',n),fill='#dae4ed')
text(15,10,'ASCENSÃO · comparação de posturas',24);text(15,38,'Estudo ortogonal de malhas originais; escala aproximada simulada, não jogo.',14)
for col,(r,s) in enumerate([(2,'BRACED'),(2,'READ'),(3,'BRACED'),(3,'READ')]):
 name='reality' if r==2 else 'soul'; tex=Image.open(repo/('src/main/resources/assets/mineflux/textures/entity/guardian/'+name+'.png')).convert('RGB')
 text(col*345+15,69,('Espelho' if r==2 else 'Caçador')+(' · defesa' if s=='BRACED' else ' · leitura'),18)
 for row,(cy,dist) in enumerate([(0,5),(math.pi/2,5),(0,10),(math.pi/2,10)]):
  baseY=[190,380,555,680][row];scale=4.05 if dist==5 else 2.025
  faces=[]
  for u,v,w,h,d,verts in by[r,s]:
   rgb=tex.getpixel((u+d+w//2,v+d+h//2));pp=[]
   for x,y,z in verts:
    xt=x*math.cos(cy)-z*math.sin(cy);zt=x*math.sin(cy)+z*math.cos(cy);pp.append((col*345+172+scale*xt,baseY+scale*(y-3),zt))
   for inds,sh in [([0,2,3,1],1.08),([4,5,7,6],.70),([0,4,6,2],.72),([1,3,7,5],.86),([0,1,5,4],1.16),([2,6,7,3],.62)]:
    poly=[pp[i] for i in inds];faces.append((sum(z for x,y,z in poly)/4,[(x,y) for x,y,z in poly],tuple(min(255,int(c*sh)) for c in rgb)))
  for _,poly,c in sorted(faces,key=lambda f:-f[0]):dr.polygon(poly,fill=c)
  text(col*345+15,baseY+(85 if dist==5 else 45),('Frontal' if row in (0,2) else 'Lateral')+f' / {dist} m',13)
im.save(out)
