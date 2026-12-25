"""Two-state diagnostic orthographic draw from exact ModelPart geometry and sampled atlas colour.
Flat UV samples/painter sorting, NOT a Minecraft client screenshot."""
import math,pathlib,sys
from PIL import Image,ImageDraw,ImageFont
from collections import defaultdict
root,source,out=map(pathlib.Path,sys.argv[1:4])
by=defaultdict(list); names=['power','space','reality','soul','time','mind']
for line in source.read_text().splitlines():
 p=line.split();r=int(p[0]);s=p[1];u,v,w,h,d=map(int,p[3:8]);xyz=list(map(float,p[8:]))
 by[r,s].append((u,v,w,h,d,[xyz[i:i+3] for i in range(0,24,3)]))
W,H=1250,540;im=Image.new('RGB',(W,H),(17,23,31));dr=ImageDraw.Draw(im)
def label(x,y,t,size=17,color='#d7e6ef'):
 f=ImageFont.truetype("DejaVuSans.ttf",size=size);dr.text((x,y),t,font=f,fill=color)
label(16,8,'ASCENSÃO · silhuetas do guardião',24);label(16,39,'Estudo de malha em repouso · base 57c1141 · não é uma captura do jogo',14)
labels=['Blindagem','Bloqueio','Espelho','Caçador','Rastreador']
for col,r in enumerate([0,1,2,3,5]):
 tex=Image.open(root/('src/main/resources/assets/mineflux/textures/entity/guardian/'+names[r]+'.png')).convert('RGB')
 label(col*250+16,70,labels[col],18)
 for row,s in enumerate(['BRACED','READ']):
  faces=[]
  for u,v,w,h,d,verts in by[r,s]:
   rgb=tex.getpixel((u+d+w//2,v+d+h//2))
   pp=[];cy=.4;cx=.08
   for x,y,z in verts:
    xt=x*math.cos(cy)-z*math.sin(cy);zt=x*math.sin(cy)+z*math.cos(cy)
    yt=y*math.cos(cx)-zt*math.sin(cx);zp=y*math.sin(cx)+zt*math.cos(cx)
    pp.append((col*250+123+4.12*xt,170+214*row+4.12*yt,zp))
   for inds,shade in [([0,2,3,1],1.08),([4,5,7,6],.70),([0,4,6,2],.72),([1,3,7,5],.86),([0,1,5,4],1.16),([2,6,7,3],.62)]:
    poly=[pp[i] for i in inds];faces.append((sum(z for x,y,z in poly)/4,[(x,y) for x,y,z in poly],tuple(min(255,int(i*shade)) for i in rgb)))
  for _,poly,c in sorted(faces,key=lambda f:-f[0]):dr.polygon(poly,fill=c)
  label(col*250+16,281+214*row,'Defesa armada' if row==0 else 'Abertura confirmada',13)
  if row==0:dr.line((col*250+12,313,col*250+235,313),fill='#344255')
im.save(out)
