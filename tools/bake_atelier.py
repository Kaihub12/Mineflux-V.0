"""Bake the Nexus workstations. Run from the repository root with Pillow."""
from pathlib import Path
from PIL import Image,ImageDraw
import json,random
ROOT=Path('src/main/resources/assets/mineflux')
def save(p,obj):
    f=ROOT/p
    f.parent.mkdir(exist_ok=True,parents=True)
    f.write_bytes((json.dumps(obj,ensure_ascii=False,separators=(',',':'))+'\n').encode())
def rgb(c):
    return tuple(bytes.fromhex(c))
def tint(c,k):
    return tuple(min(255,max(0,v+k)) for v in c)
palette=dict(iron='414053',steel='9294a3',shadow='211c32',walnut='634130',oak='a86a40',brass='d39845',gold='ffce57',
             paper='efdcab',ink='39274f',citrine='ff964c',leather='a44535',jade='39c6a8',mint='86f4ce',arcane='9950d8',
             lilac='dfaffc',ember='ef5226',ice='8cdaff',blush='ff9bb5',pearl='fffce8',leaf='628947',lime='b1e03f',
             cobalt='4466bd',auburn='854739')
def bake():
    for name,h in palette.items():
        c=rgb(h);rng=random.Random(name)
        im=Image.new('RGB',(16,16));d=ImageDraw.Draw(im)
        for y in range(16):
            grain=rng.randrange(-12,12) if name in ('oak','walnut','leather') else 0
            for x in range(16):
                v=grain+rng.randrange(-9,10)
                if name in ('steel','iron','brass','gold'):v+=12 if (x+y)%14 in (0,1,2) else -4
                if name in ('arcane','mint','jade','lilac','citrine','ice'):v+=16 if (x-2*y)%11<3 else -7
                d.point((x,y),tint(c,v))
        d.line([(0,15),(0,0),(15,0)],tint(c,18))
        d.line([(0,15),(15,15),(15,0)],tint(c,-24))
        im.save(ROOT/f'textures/block/atelier_{name}.png')
bake()
def box(t,x,y,z,X,Y,Z):
    assert -8<=x<X<=24 and -8<=y<Y<=24 and -8<=z<Z<=24,(t,x,y,z,X,Y,Z)
    faces={}
    for side in ('north','south','east','west','up','down'):
        u,v=(X-x,Y-y) if side in ('north','south') else (Z-z,Y-y) if side in ('east','west') else (X-x,Z-z)
        faces[side]={'texture':'#'+t,'uv':[0,0,min(16,max(2,u)),min(16,max(2,v))]}
    parts.append({'from':[x,y,z],'to':[X,Y,Z],'faces':faces})
def band(t,x,y,z,w,h,d):box(t,x,y,z,x+w,y+h,z+d)
def coin(x,y,z,h):
    band('brass',x,y,z,4,h,4)
    for j in range(h):band('gold',x-.15,y+j+.4,z-.15,4.3,.45,4.3)
def book(x,y,z,w,h,c):
    band(c,x,y,z,w,1,h);band('paper',x+.25,y+1,z+.25,w-.5,1,h-.5);band(c,x,y+2,z,w, .5,h)
def cabinet(accent,base='walnut'):
    box(base,0,0,0,16,15,16);box('iron',0,0,-.12,16,2,16)
    box('brass',0,14,-.25,16,15,16);box(base,0,15,-.5,16,16,16)
    for x in (0,14):
        band('iron',x,2,-.3,2,12,.5)
        for y in (3,12):band('gold',x+.5,y,-.55,1,1,.3)
    box('shadow',2,3,-.25,14,13,.25)
    box(accent,3,3.5,-.45,13,4.5,-.25)
def drawer(y=6):
    box('oak',2,y,-.75,14,y+3.5,0)
    box('brass',6,y+1,-1.3,10,y+2,-.75)
def twoPages(y):
    for x in (1,8.5):
        band('leather',x,y,2,6.5,.5,12)
        band('paper',x+.25,y+.5,2.25,6,1.5,11.5)
        for j in range(4):band('ink',x+1,y+2,5+2*j,4-j%2,.2,.45)
    band('gold',7.5,y,1,1,2,14)
def special(s,a):
    # a is the short server-confirmed active frame
    if s=='sell':
        cabinet('gold');drawer(5)
        box('brass',4,10,-1,12,12,0);box('shadow',5,10.5,-1.2,11,11.5,-1)
        coin(2,16,3,3);coin(5,16,9,2)
        band('brass',8,16,5,6,1,5);band('iron',10,17,6,2,5,2)
        band('gold',6,21-a,6,10,1,2)
        for x in (6,13):
            band('brass',x+1,18-a,6.5,.5,3,1)
            band('gold',x,17.5-a,5,3,.7,4)
    elif s=='bag':
        cabinet('jade')
        box('leather',3,4,-1,13,12,0);box('auburn',4,5,-2,12,8,-1)
        for x in (4,10):band('oak',x,5,-2.3,1.5,7,1);band('gold',x,8,-2.6,1.5,1.5,.4)
        box('leather',3,16,3,13,20,13);box('shadow',4,20,4,12,20.2,12)
        box('oak',2,20+a,3+4*a,14,21+a,13)
        for x in (4,10):band('brass',x,17,2.6,2,3,.5)
        band('jade',6,21,7,4,1+a,2)
    elif s=='receipt':
        cabinet('paper','iron')
        box('brass',3,10,-1,13,12,0);box('shadow',4,10.5,-1.2,12,11.5,-1)
        box('paper',5,5-2*a,-1.5,11,11,-1)
        for i in range(3+a):band('ink',6,9-i*1.6,-1.75,4-i%2,.45,.3)
        box('oak',2,16,4,14,18,13)
        for x in (2,12):band('brass',x,18,8,2,4,3)
        box('paper',4,18,7,12,22,11);box('paper',5,18,3,11,18.4,8)
        band('leather',6,18,3,4,1,1)
    elif s=='balance':
        cabinet('gold','iron')
        box('steel',3,5,-1,13,13,0);box('iron',4,6,-1.3,12,12,-1)
        box('brass',7,5,-2,9,13,-1.4);box('brass',4,8,-2,12,10,-1.4)
        box('mint' if a else 'gold',6,7,-2.6,10,11,-2)
        coin(1,16,4,3);coin(6,16,8,5);coin(11,16,4,2+a)
    elif s=='album':
        cabinet('blush')
        for j,c in enumerate(['jade','auburn','cobalt','arcane','leather']):
            band(c,3+j*2,5,-1,1.8,6+j%2,1.2);band('gold',3+j*2,6,-1.2,1.8,.5,.3)
        twoPages(16)
        band('blush',9-6*a,18.3,2,1, .25,13)
    elif s=='talents':
        cabinet('mint')
        band('brass',7,5,-1,2,6,1)
        for x,y in [(4,8),(10,8),(7,11)]:
            band('brass',min(8,x),y,-1,abs(x-8)+1,1,.5)
            band('mint' if a else 'jade',x,y,-1.4,2,2,.5)
        band('oak',6,16,6,3,6,3);band('brass',3,19,6,10,1,2)
        for x,y in [(2,19),(10,19),(6,21)]:
            band('leaf',x,y,5,4,2,5);band('mint' if a else 'jade',x+1,y+1,4,2,1.5,2)
    elif s=='forge':
        cabinet('ember','iron')
        box('shadow',3,4,-1,13,11,0)
        for j in range(5):
            band('ember' if j%2==0 else 'citrine',3+2*j,4,-1.2,2,2+(j%3)+2*a,.5)
        for x in range(3,14,3):band('steel',x,4,-1.6,1,7,.6)
        box('iron',3,16,4,13,17,12);box('steel',5,17,5,11,20,11)
        box('iron',1,20,4,13,22,12);box('steel',12,20,5,16,21.5,11)
        box('citrine',3,22,6,10,22.5,10)
        band('oak',1,16,1,10,1,1);band('steel',9,16,0,4,2,3)
    elif s=='modules':
        cabinet('ice','iron')
        for j,c in enumerate(('jade','lilac','citrine')):
            band('steel',3+3.5*j,5,-1,3,7,1.2)
            band('shadow',3.5+3.5*j,6,-1.3,2,5,.4)
            band(c,3.5+3.5*j,7+a,-1.6,2,3,.4)
            band('iron',1+5*j,16,4,4,1,8)
            band(c,2+5*j,17,5,2,3+j-a,6)
            band('gold',2+5*j,20+j-a,5,2,.5,6)
    elif s.startswith('oracle_'):
        idx=int(s[-1])
        col=['jade','arcane','citrine'][idx]
        cabinet(col,'ink')
        for i in range(3):
            band('gold',4+i*3,5+i%2,-1.2,2.5,5,.9)
            band(col,4.5+i*3,6+i%2,-1.5,1.5,3,.4)
        band('brass',2,16,2,12,1,12);band('shadow',3,17,3,10,1,10)
        for j in range(3):
            band('paper',4+j,18+j*.5,4,6,.5,8)
        band(col,6,19.5,4,6,.5,8)
        band('gold',8,20,7,2,.25,2)
        if a:
            band('gold',5,18,4,6,6,.6);band('lilac',6,19,3.8,4,4,.3)
    elif s.startswith('supply_'):
        kind=s.split('_')[1]
        box('walnut',0,0,0,16,16,16)
        for j in (2,7,12):band('oak',0,j,-.35,16,1,.5)
        for x in (2,12):band('brass',x,0,-.55,1,16,.7)
        if kind=='sell':
            for j,(x,z) in enumerate(((2,7),(7,4),(9,10))):band(['steel','arcane','jade'][j],x,16,z,4,3+j%2,4)
        elif kind=='bag':
            for j in range(3):
                band('leather' if j%2 else 'oak',3,16+j,3,10,1,9)
            band('brass',6,19,3,2,.4,9)
        elif kind=='receipt':
            for x in (2,6,10):band('paper',x,16,4,3,3,8);band('leather',x,16,7,3,3.5,1.5)
        elif kind=='balance':
            for x,h in ((1,2),(6,4),(11,1)):coin(x,16,6,h)
        elif kind=='album':
            book(3,16,4,10,8,'ink');book(4,18.5,3,9,8,'leather')
        else:
            band('oak',5,16,4,6,3,7)
            for x in range(4,12,3):band('leaf',x,18,5,3,2+x%3,4)
    elif s.startswith('drawer_'):
        box('walnut',0,0,0,16,16,16)
        for y in (1,6,11):drawer(y)
        box('oak',0,15,-.25,16,16,16)
    elif s=='compass':
        box('iron',0,0,0,16,15.5,16);box('ink',0,15.5,0,16,16,16)
        for k in range(4):
            for x,z in ((k+1,4-k),(14-k,4-k),(k+1,11+k),(14-k,11+k)):
                band('brass',x,16,z,1,.15,1)
        for i in range(3):
            band('mint' if a else 'jade',7-i,16.15,2+i*2,2+2*i,.15,2)
            band('lilac',7-i,16.15,12-i*2,2+2*i,.15,2)
        band('pearl',7,16.4,7,2,.2,2)
        for x in (2,11):band('gold',x,16,7,3,.15,2)
    elif s.startswith('rack_'):
        j=int(s[-1])
        col=['citrine','lilac','ember','ice','jade','gold'][j]
        box('iron',0,0,0,16,16,16)
        for y in (1,13):band('steel',0,y,-.4,16,2,.5)
        for x in (1,13):
            band('brass',x,0,-.8,2,16,1)
            for y in (3,11):
                band(col,x,y,-1.4,2,2,.7)
                band('steel',x,y,-3,2,1,2)
        for i in range(j+1):band(col,3+i*1.75,1,-.8,1,1,.6)
    elif s.startswith('folio_'):
        col=['steel','jade','ice','lilac','citrine','blush','arcane'][int(s[-1])]
        box('ink',0,0,0,16,16,16)
        for x in (0,14):
            band('brass',x,0,-.4,2,16,.6)
            band(col,x+.5,1,-.7,1,14,.4)
        for y in (0,14):band('brass',2,y,-.4,12,2,.6)
        for i in range(3):band(col,5+i*2,.5,-.7,1,1,.4)
        band(col,6,13,-.8,4,2,.5)
        band('pearl',7,12,-.95,2,4,.3)
    elif s.startswith('gate_'):
        j=int(s[-1])
        col=['citrine','lilac','ember','ice','lime','cobalt','blush','jade'][j]
        box('iron',0,0,0,16,16,16)
        for x in (0,14):band('brass',x,0,-.5,2,16,.7)
        for y in (1,13):band(col,1,y,-.7,14,2,.8)
        for x in (3,11):band(col,x,5,-1.2,2,6,1.3)
        band(col,5,10,-1.2,6,2,1.3)
        band('shadow',5,4,-.6,6,6,.8)
        band('pearl',7,5,-1,2,4,.6)
        band('pearl',6,7,-1,4,1,.6)
        for k in range(j+1):band('pearl',1+k*1.8,1,-1.1,1,1,.4)
    else:raise ValueError(s)
def rotation(s):
    if s in ('sell','receipt','bag','drawer_e') or s.startswith(('rack_','oracle_')):return 90
    if s in ('balance','album','talents','drawer_w'):return 270
    if s.startswith('supply_'):return rotation(s.split('_')[-1])
    if s.startswith('gate_'):return 180 if int(s[-1])<4 else 0
    if s.startswith('folio_s'):return 180
    return 0
labels={
'sell':('Balança de venda','Trade scales'),'bag':('Mochila de expedição','Expedition pack'),
'receipt':('Impressora de recibos','Receipt press'),'balance':('Cofre de Fluxcoins','Fluxcoin safe'),
'album':('Álbum de cartas','Card album'),'talents':('Árvore de talentos','Talent tree'),
'forge':('Bigorna da forja','Forge anvil'),'modules':('Encaixe de módulos','Module sockets'),
'compass':('Rosa dos caminhos','Wayfinder compass')}
def label(s,i):
    if s in labels:return labels[s][i]
    cat,n=s.split('_',1)
    title={'supply':('Suprimentos','Supplies'),'drawer':('Gaveteiro','Drawers'),
           'rack':('Suporte de ferramentas','Tool rack'),'oracle':('Oráculo de cartas','Card oracle'),
           'gate':('Chave do portal','Portal key'),'folio':('Moldura do arcano','Arcana frame')}[cat][i]
    return title+' · '+(labels[n][i] if n in labels else n.upper())
ids=Path('tools/atelier_ids.txt').read_text(encoding='utf8').splitlines()
for id in ids:
    s=id.removeprefix('atelier_')
    moving=s in labels or s.startswith('oracle_')
    variants={}
    for a in range(1+moving):
        parts=[]
        special(s,a)
        # Keep the controls inside the target block. No phantom second click volume.
        if s in labels and s!='compass' or s.startswith(('oracle_','supply_')):
            for part in parts:
                for edge in ('from','to'):
                    y=part[edge][1]
                    part[edge][1]=round(y*.625 if y<=16 else 10+(y-16)*.75,4)
        model='block/'+id+('_active' if a else '')
        use={f['texture'][1:] for part in parts for f in part['faces'].values()}
        textures={t:'mineflux:block/atelier_'+t for t in sorted(use)}
        textures['particle']='mineflux:block/atelier_iron'
        save('models/'+model+'.json',{'parent':'minecraft:block/block','textures':textures,'elements':parts})
        variants[('active='+str(bool(a)).lower()) if moving else '']={'model':'mineflux:'+model,'y':rotation(s)}
    save('blockstates/'+id+'.json',{'variants':variants})
    save('models/item/'+id+'.json',{'parent':'mineflux:block/'+id})
for i,locale in enumerate(('pt_br','en_us')):
    f=ROOT/f'lang/{locale}.json'
    text=f.read_text(encoding='utf8')
    data=json.loads(text)
    addition={'block.mineflux.'+id:label(id[8:],i) for id in ids}
    for k,v in addition.items():
        if k not in data:
            text=text.rstrip()[:-1].rstrip()+',\n  '+json.dumps(k)+': '+json.dumps(v,ensure_ascii=False)+'\n}\n'
    f.write_bytes(text.encode())
print(len(ids),'modelos de serviço')
