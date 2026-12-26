from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
import numpy as np
P=Path(__file__).parent
def font(n,b=False):return ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans'+('-Bold' if b else '')+'.ttf',n)
def grad(w,h,top,bottom):
 arr=np.zeros((h,w,4),np.uint8)
 for y in range(h):
  u=y/max(1,h-1);arr[y,:,:3]=np.array(top)*(1-u)+np.array(bottom)*u;arr[y,:,3]=255
 return Image.fromarray(arr,'RGBA')
def board(raw,output,view,title,small,sky):
 src=Image.open(P/raw).convert('RGBA');w,h=src.size
 H=h+165;board=Image.new('RGB',(w,H),(18,34,40));d=ImageDraw.Draw(board)
 d.text((42,18),'MINEFLUX / RAÍZES DA FENDA',font=font(30,True),fill='#efdfbc')
 d.text((43,59),title,font=font(20),fill='#bfd0c7')
 bg=grad(w,h,*sky);bg.alpha_composite(src)
 board.paste(bg.convert('RGB'),(0,98))
 d.text((43,h+109),view,font=font(20,True),fill='#d9bc86')
 d.text((43,h+139),small,font=font(17),fill='#baccc3')
 board.save(P/output,quality=97)
board('aerial.png','Nexus_42_Aerea_Geometria.png','VISTA AÉREA · PROTÓTIPO V42','NEXUS RAÍZES DA FENDA: geometria do próprio gerador','244.208 blocos • 110 chunks • cores aproximadas. Sem render de entidades, animações ou Minecraft.',((24,44,55),(75,105,107)))
board('arrival.png','Nexus_42_Chegada_Geometria.png','VISTA DE CHEGADA · PROTÓTIPO V42','CÂMERA A PARTIR DO SPAWN REAL: Y66,62','Mesma geometria final testada offline. O cubo orbitante é dinâmico e não aparece nesta prévia.',((90,148,179),(222,216,184)))
