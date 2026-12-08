"""Cartas de 64×88. Cada cena usa peças de pixel art desenhadas no próprio atlas."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import random, math
ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'src/main/resources/assets/mineflux/textures/gui/cards'
OUT.mkdir(parents=True,exist_ok=True)
cards="duplication triplication overload fortune fracture domino time expansion alchemy speed midas singularity echo unstable infinite".split()
ranks=[1,3,5,1,3,2,2,0,4,0,4,5,2,4,6]
colors=['#B7C9CF','#6DE9A4','#65BBFF','#BE8AF8','#FFD473','#FF83AD','#93F8F9']
titles=["Duplicação","Triplicação","Sobrecarga","Fortuna","Fratura Sísmica","Efeito Dominó",
        "Dilatação Temporal","Expansão","Alquimia","Aceleração","Toque de Midas","Singularidade",
        "Eco Mineral","Núcleo Instável","Fluxo Infinito"]
font=ImageFont.truetype("DejaVuSans-Bold.ttf",13)
sheet=Image.new('RGB',(128*5,176*3))
for i,(name,r) in enumerate(zip(cards,ranks)):
    tint=colors[r]
    img=Image.new('RGB',(64,88),'#0e1826')
    d=ImageDraw.Draw(img)
    def line(points,fill,width=1): d.line(points,fill=fill,width=width)
    def poly(points,fill,edge='#0d1522'): d.polygon(points,fill=fill,outline=edge)
    def gem(x,y,s,c):
        poly([(x,y-s),(x+s,y),(x,y+s),(x-s,y)],c)
        poly([(x,y-s+1),(x+s-1,y),(x,y+1)],'#d8ffff',c)
        line([(x-s+1,y),(x,y+1),(x,y+s-1)],'#559ac3')
    def cube(x,y,s,c):
        poly([(x-s,y),(x,y-s//2),(x+s,y),(x,y+s//2)],c)
        poly([(x-s,y),(x,y+s//2),(x,y+s+2),(x-s,y+s//2+2)],'#49668a')
        poly([(x+s,y),(x,y+s//2),(x,y+s+2),(x+s,y+s//2+2)],'#284360')
    rng=random.Random(91+i)
    for y in range(6,81):
        d.line((4,y,59,y),fill=(20+y//4,25+y//6,44+y//5))
    for k in range(36):
        x,y=rng.randrange(6,58),rng.randrange(10,71)
        d.point((x,y),fill='#86a3ba')
    for k in range(3):
        x=8+16*k
        line([(x,68),(x+6,62),(x+10,62),(x+15,57)],'#405a70')
    if i in (0,1):
        coords=[(22,40),(42,31)] if i==0 else [(20,43),(44,43),(32,25)]
        for x,y in coords: cube(x,y,9,tint);gem(x,y,4,tint)
        line([(17,57),(33,61),(48,53)],tint)
    elif i==2:
        for x in (16,30,44):
            d.rectangle((x-4,31,x+4,54),fill='#676484',outline=tint)
            for y in (35,41,47):line([(x-5,y),(x+5,y)],'#f7bd73',2)
        poly([(35,16),(24,40),(32,38),(28,56),(44,31),(34,34)],'#fff2a1')
    elif i==3:
        poly([(10,31),(29,35),(38,51),(31,56),(18,49)],'#456a76',tint)
        for x,y in [(35,30),(43,22),(48,42)]:gem(x,y,5,'#f9d377')
    elif i==4:
        for x,y in [(17,44),(35,47),(46,38)]:cube(x,y,9,'#b08d85')
        line([(29,20),(25,30),(33,33),(28,41),(35,46),(31,56)],'#ffce79',3)
    elif i==5:
        for n in range(4):
            x,y=10+n*10,27+n*4
            poly([(x,y),(x+5,y-3),(x+12,y+11),(x+6,y+15)],tint)
            d.point((x+5,y+4),fill='white')
    elif i==6:
        poly([(18,22),(45,22),(36,36),(33,40),(45,55),(18,55),(29,40),(26,36)],'#5786a2',tint)
        poly([(22,28),(41,28),(32,38)],'#ffd372')
        poly([(22,52),(32,43),(41,52)],'#ffd372')
        for y in (21,55):line([(16,y),(47,y)],'#aa8153',3)
    elif i==7:
        cube(32,39,18,'#71b7ba')
        for x in (21,34):line([(x,39),(x,53)],'#ffc16e',3)
        d.rectangle((25,24,38,31),outline='#c4d9dd',width=2)
    elif i==8:
        poly([(27,21),(36,21),(36,34),(47,51),(45,56),(17,56),(16,51),(27,34)],'#466184',tint)
        poly([(22,43),(40,43),(45,52),(19,52)],'#58e7bd')
        gem(45,27,6,'#ffd683')
    elif i==9:
        for n in range(3):
            x=12+n*11
            poly([(x,28),(x+10,39),(x,52),(x+5,39)],'#7debff')
    elif i==10:
        for x,y in [(19,43),(39,45),(30,33)]:cube(x,y,10,'#ffe07a')
        line([(32,17),(34,24),(41,25),(34,27),(32,34),(30,27),(24,25),(30,23),(32,17)],'#fffbd7')
    elif i==11:
        for radius in (19,13,8):d.ellipse((32-radius,38-radius//2,32+radius,38+radius//2),outline=tint,width=2)
        d.ellipse((26,32,38,44),fill='#080c18',outline='#8a62ea')
        for x,y in [(14,29),(46,48),(22,53)]:gem(x,y,3,'#ffe6b1')
    elif i==12:
        gem(20,39,8,tint)
        for n in (0,7,14):line([(30+n,26),(36+n,32),(38+n,39),(35+n,47),(29+n,51)],'#83d8fe',2)
    elif i==13:
        for n in range(8):
            a=n*math.pi/4
            line([(32+10*math.cos(a),38+10*math.sin(a)),(32+20*math.cos(a),38+20*math.sin(a))],'#ff963d',2)
        cube(32,34,11,'#b56154');gem(32,39,6,'#ffdd71')
    else:
        pts=[(32+21*math.sin(n/12),39+10*math.sin(n/6)) for n in range(77)]
        line(pts,'#916eff',5);line(pts,'#adfdf2',2);gem(32,39,5,'#fff5c9')
    d.rectangle((1,1,62,86),outline=tint,width=2)
    for n in range(r+1):
        for x in (4,59):
            y=13+n*8
            line([(x,y),(x+(2 if x==4 else -2),y+2),(x,y+4)],tint)
    for x,y in [(5,5),(58,5),(5,82),(58,82)]:gem(x,y,3,tint)
    line([(9,71),(18,71),(21,74),(43,74),(46,71),(55,71)],tint)
    for n in range(r+1):d.rectangle((31-r*2+n*4,78,33-r*2+n*4,80),fill=tint)
    img=img.resize((128,176),Image.Resampling.NEAREST)
    plate=ImageDraw.Draw(img)
    plate.rectangle((10,116,117,150),fill='#101b29',outline=tint)
    title=titles[i]
    lines=[title] if font.getlength(title)<=102 else title.split(' ',1)
    for j,part in enumerate(lines):
        assert font.getlength(part)<=102
        plate.text((64,133+(j-(len(lines)-1)/2)*15),part,font=font,anchor='mm',fill='#f2f6ff')
    img.save(OUT/(name+'.png'));sheet.paste(img,(i%5*128,i//5*176))
sheet.resize((960,792),Image.Resampling.NEAREST).save(ROOT/'docs/flux_cards.png')
