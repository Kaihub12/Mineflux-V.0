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
# Materiais de 16px: marchetaria de raiz, pátina, cerâmica e amostras do veio local.
strata=['ore','geode','caldera','frost','cask','abyss','star','vein']
palette.update(enamel='215666',verdigris='458e82',sap='ef9e32',codex='ffe5ad',clamp='535366')
palette.update(zip(strata,['88634e','715ab1','502337','7aaece','5b6831','20345f','422967','1c867f']))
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
        # Manual pixel patterns stay in the existing 16px material slots.
        if name in ('oak','walnut'):
            for x,y in ((1,3),(5,7),(2,11),(9,14)):
                d.line((x,y,min(x+6,15),y),fill=tint(c,-17))
                d.line((x+2,y-1,min(x+4,15),y-1),fill=tint(c,13))
        elif name in ('leather','auburn'):
            for u in (1,5,9,13): d.line((u,2,u+1,2),fill=tint(c,48))
            d.line((1,4,14,4),fill=tint(c,-21))
            for x,y in ((4,9),(8,11),(11,7)): d.point((x,y),fill=tint(c,22))
        elif name=='paper':
            for x,y,w in ((2,3,9),(2,5,7),(3,10,6),(3,12,10)):
                d.line((x,y,x+w,y),fill=tint(c,-17))
            d.line((1,0,1,15),fill=tint(c,-24))
        elif name in ('iron','steel','brass'):
            for x,y in ((3,4),(8,10),(13,6)):
                d.line((x,y,x+1,y-1),fill=tint(c,22))
                d.point((x,y+1),fill=tint(c,-17))
        if name in strata:
            idx=strata.index(name)
            accent=['#edc39b','#dfaffc','#ff8728','#d4ffff','#ddff68','#5f92ec','#ffb7ed','#79ffd9'][idx]
            folds=[(0,4),(3,5),(7,4),(10,7),(15,6)]
            if idx in (0,2,5):
                for offset in (-2,3,7):
                    d.line([(x,y+offset) for x,y in folds],tint(c,-21),2)
                d.line([(1,14),(5,9),(5,7),(11,3),(11,0)],accent)
            elif idx in (1,3,6):
                for x,y in [(1,6),(7,8),(11,3),(12,12)]:
                    d.polygon([(x,y),(x+2,y-3),(x+3,y),(x+1,y+3)],fill=tint(c,35))
                    d.line((x,y,x+2,y-3),accent)
            else:
                for x in (2,10):
                    d.line([(x,15),(x,11),(x+3,8),(x+3,2)],accent)
                    d.rectangle((x+2,1,x+4,3),fill=tint(c,34),outline=accent)
        elif name=='sap':
            for r,col in [(7,'#553824'),(6,'#f9c961'),(4,'#bd5322'),(3,'#ffec99'),(1,'#fffce2')]:
                d.polygon([(7,7-r),(7+r,7),(7,7+r),(7-r,7)],fill=col)
        elif name in ('verdigris','clamp','enamel'):
            d.rectangle((1,1,14,14),outline=tint(c,-25))
            for x in (2,12):
                for y in (2,12):
                    d.rectangle((x,y,x+1,y+1),fill='#382f32')
                    d.point((x,y),'#f8d491')
            if name=='verdigris':
                d.line([(0,12),(4,11),(9,12),(15,8)],'#98613c',2)
                d.line([(3,15),(4,12),(10,14)],'#69ad91',2)
            if name=='enamel':
                d.line([(2,7),(6,7),(8,5),(12,5)],'#73dfde')
        elif name=='codex':
            d.rectangle((1,1,14,14),outline='#ac7648')
            d.rectangle((3,3,6,6),fill='#952f53')
            for y in (4,6,9,11):d.line((8 if y<7 else 3,y,12,y),'#654055')
        path=ROOT/f'textures/block/atelier_{name}.png'
        # A Pillow/zlib upgrade must not churn byte-identical pixel art in git.
        if path.exists():
            with Image.open(path) as old:
                if old.mode==im.mode and old.size==im.size and old.tobytes()==im.tobytes():continue
        im.save(path)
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
def counter(style):
    # Different negative spaces: a scale on a trestle, a press on two iron feet,
    # books between end boards, and a living crystal tree in a tapered stone pot.
    if style=='talents':
        box('iron',3,0,3,13,2,13);box('steel',2.5,2,2.5,13.5,4,13.5)
        for y,inset,h in ((4,3,2.5),(6.5,2.5,2.5),(9,2,2.5),(11.5,1.5,2.5)):
            box('iron' if y==4 else 'steel',inset,y,inset,16-inset,y+h,16-inset)
        box('brass',1,14,1,15,14.8,15);box('iron',.75,14.8,.75,15.25,15.75,15.25)
        box('walnut',1.5,15.75,1.5,14.5,16,14.5)
        return
    if style=='receipt':
        for x in (1,12):
            box('iron',x-.5,0,1,x+3.5,1.3,15);box('iron',x,1.3,2,x+3,13.8,5.2)
            box('iron',x,1.3,10.8,x+3,13.8,14)
        box('steel',1.4,4,1.5,14.6,13.8,8.6)
        box('iron',2.4,8.2,-.1,13.6,13,2.2)
        # A ribbed rear housing is visible through the slot below the press.
        box('iron',2,6,8.6,14,12,13)
        for z in (9,11.2):box('steel',1.6,6,z,14.4,12,z+.7)
        box('iron',.5,13.8,.5,15.5,16,15.5);return
    if style=='album':
        # Open-backed lectern. The collection on the exposed shelf is not a painted decal.
        for x in (.75,13.5):
            box('walnut',x,0,1.5,x+1.75,14,14.5)
            box('brass',x-.25,0,1,x+2,1.4,15)
        box('oak',2.5,3,1,13.5,4.8,14.5)
        box('walnut',2,5,12,14,13.8,14)
        box('brass',.5,13.8,1,15.5,14.3,15);box('walnut',0,14.3,.75,16,16,15.25);return
    # Public weighing bench with an open shelf below the cash drawer.
    for x in (1,12.5):
        box('iron',x-.4,0,1,x+2.9,1,15);box('walnut',x,1,1.5,x+2.5,14,5)
        box('walnut',x,1,11,x+2.5,14,14.5)
    box('oak',1.2,2.6,1.5,14.8,4.2,14.5)
    box('walnut',1,4.2,0,15,13.8,11.8)
    box('brass',0,13.8,0,16,14.6,16);box('oak',0,14.6,-.25,16,16,16)
def drawer(y=6):
    box('oak',2,y,-.75,14,y+3.5,0)
    box('brass',6,y+1,-1.3,10,y+2,-.75)
def special(s,a):
    # a is the short server-confirmed active frame
    if s=='sell':
        counter('sell');drawer(5)
        box('brass',4,10,-1,12,12,0);box('shadow',5,10.5,-1.2,11,11.5,-1)
        # Two suspended pans pivot in opposite directions; the base & coins don't move.
        band('iron',5,16,6,6,1,5);band('brass',7,17,7,2,5.5,2)
        band('gold',7,22.5,7,2,1,2)
        for x,delta in ((1,-a),(10,a)):
            band('brass',x+2,21+delta,7,5 if x==1 else 2,1,2)
            if x==10: band('brass',8.5,21+delta/2,7,3.5,1,2)
            # Forked stirrups carry the rim, not a post through the contents.
            for z in (5.25,10): band('iron',x+2.2,18+delta,z,.8,3.5,1)
            band('brass',x+2.2,21+delta,5.25,.8,.7,5.75)
            band('gold',x,18+delta,5,5,.7,6)
            band('brass',x+.6,17.5+delta,5.7,3.8,.5,4.6)
        band('steel',2,18.7-a,6.3,2.5,1.6,2.8)
        band('gold',11,18.7+a,6.8,2,.85,2.4)
        coin(1,16,1,1)
    elif s=='bag':
        cabinet('jade');drawer(5)
        # One freestanding pack: raised shoulder loops, gusset pockets, rolled flap.
        band('leather',3,16,5,10,6.5,6);band('auburn',4,16.5,2.8,8,3.4,2.2)
        for x in (1.6,12.8): band('auburn',x,16.5,6.5,1.6,4,3.7)
        for x in (4.1,10.3):
            band('oak',x,17.7,11,1.4,4.7,1);band('oak',x,21.5,11.5,1.4,.9,2.6)
            band('oak',x,17.5,13.1,1.4,4.2,.9);band('oak',x,17.3,11.8,1.4,.9,2.1)
            band('brass',x,18.8,2.5,1.4,1.2,.4)
        band('shadow',3.3,22.35,5.5,9.4,.25,4.7)
        band('oak',2.8,22.6+a*.55,4.4+3.5*a,10.4,.8,5.4-2.3*a)
        band('jade',7,19.5,2.45,2,1.5,.55)
    elif s=='receipt':
        counter('receipt')
        box('brass',3,10,-1,13,12,0);box('shadow',4,10.5,-1.2,12,11.5,-1)
        box('paper',5,5-2*a,-1.5,11,11,-1)
        for i in range(3+a):band('ink',6,9-i*1.6,-1.75,4-i%2,.45,.3)
        band('walnut',1,16,3,12,1.25,10)
        for x in (2,10.5):band('brass',x,17.25,7.5,1.5,4.75,3)
        band('iron',1.5,20.25,8.75,12.5,1,1)
        band('paper',3.5,19,7,7,3.5,4.5);band('paper',4.1,18,6.5,5.8,2.6,1.4)
        band('paper',4.1,17.3,3,5.8,.7,4.9)
        band('iron',2,17.2,4.5,10,1.1,1)
        band('brass',12.9,19+a,8.55,1,2.5,1.3)
        band('leather',13.7,19+2.5*a,8.35,1.8,.95,1.7)
    elif s=='balance':
        cabinet('gold','iron')
        # Side hinges stay put; top and bottom locking pins retract in the active pose.
        box('steel',3,3,-1,14,13,-.4);box('iron',4,4,-1.4,13,12,-1)
        for y in (4,10): band('brass',2,y,-1.55,2.5,2,1.4)
        for y in (3.5+a,10.5-a):band('steel',12.25,y,-1.6,1,2,.5)
        for x,y,w,h in ((7,4,3,1),(7,11,3,1),(5,6,1,4),(11,6,1,4),
                        (6,5,1,1),(10,5,1,1),(6,10,1,1),(10,10,1,1)):
            band('brass',x,y,-2.7,w,h,.7)
        band('brass',6,7.3,-2.3,5,1.4,.8)
        band('mint' if a else 'gold',7.5,6.5,-2.9,2,3,1)
        coin(1,16,4,3);coin(6,16,8,4);coin(11,16,4,2)
    elif s=='album':
        counter('album')
        for j,c in enumerate(['jade','auburn','cobalt','arcane','leather']):
            band(c,3+j*2,4.8,1.5,1.8,6+j%2,7.5);band('gold',3+j*2,6,1.37,1.8,.5,.14)
        # Stepped lectern is level with each leaf; no free-floating book.
        for j,(z,depth) in enumerate(((2,4),(6,4),(10,4))):
            band('walnut',1.5,16,z,13,1+j*.8,depth)
            for x in (1,8.35):
                band('ink',x,17+j*.8,z,6.65,.45,depth)
                band('paper',x+.2,17.45+j*.8,z+.1,6.25,.7,depth-.2)
            band('gold',7.65,17+j*.8,z,.7,1,depth)
            band('blush',10-6*a,18.15+j*.8,z,.85,.18,depth)
        band('cobalt',2.2+7*a,18.95,6.5,3.6,.25,2.7)
        band('gold',3.4+7*a,19.2,7.35,1.2,.18,1.1)
    elif s=='talents':
        counter('talents')
        # Stepped limbs rise out of asymmetric roots. Crystals grow from the branches,
        # not from hovering dots: upper nodes reach the silhouette of the sapling.
        band('walnut',6.7,16,6,2.8,5,3.4)
        for x,z,w,d in ((3,6.5,4,1.6),(9.5,7.7,3.7,1.6),(6.9,9.4,1.5,2.6)):
            band('oak',x,16,z,w,1.25,d)
        for x,y,z,w,h,d in ((4.3,17.8,6.5,2.4,1.4,1.8),(3.3,18.7,6.6,1.8,1.4,1.5),
                             (9.5,18.9,7.2,2.7,1.4,1.8),(11.1,20,7.3,1.35,1.4,1.6),
                             (7.1,20.7,6.4,1.8,1.5,1.9),(6.7,19.4,8.7,1.7,1.5,2.3)):
            band('oak',x,y,z,w,h,d)
        for x,y,z,w in ((1.6,20.1,5.2,4.5),(10.1,21.4,6.3,3.8),(6,22.2,5.5,4.1),(6.2,20.9,9,3)):
            band('leaf',x,y,z,w,.7,3.3)
            band('mint' if a else 'jade',x+w*.27,y+.7,z+.7,w*.44,.8,1.75)
            band('pearl' if a else 'lime',x+w*.38,y+1.5,z+.99,w*.23,.25,1.0)
    elif s=='forge':
        cabinet('ember','iron')
        box('shadow',3,4,-1,13,11,0)
        for j in range(5):
            band('ember' if j%2==0 else 'citrine',3+2*j,4,-1.2,2,2+(j%3)+2*a,.5)
        for x in range(3,14,3):band('steel',x,4,-1.6,1,7,.6)
        for x,y,z,w,h,d in ((2,16,5,11,1,7),(5,17,6,5,3,5),(2,20,4,10,2,7),
                            (12,20.25,5,2,1.6,5),(14,20.5,6.2,1.7,1,2.5)):
            band('steel' if y>=20 else 'iron',x,y,z,w,h,d)
        band('ember' if a else 'citrine',4,22,6,5,.55,2) # Hot billet on the face.
        band('oak',1,16,1,7.5,1,1);band('steel',8,16,.3,3,1.8,2.5)
        for x in (2,3.9):band('iron',x,16,12, .65,.65,3)
        band('brass',2,16,12,2.55,.5,.75)
    elif s=='modules':
        cabinet('ice','iron')
        band('paper',2,16,1,8,.25,2)
        band('ink',3,16.25,1.6,4,.15,.45)
        for j,c in enumerate(('jade','lilac','citrine')):
            band('steel',3+3.5*j,5,-1,3,7,1.2)
            band('shadow',3.5+3.5*j,6,-1.3,2,5,.4)
            band(c,3.5+3.5*j,7+a,-1.6,2,3,.4)
            band('iron',1+5*j,16,4,4,1,8)
            band(c,2+5*j,17,5,2,3+j-a,6)
            band('gold',2+5*j,20+j-a,5,2,.5,6)
            # Rear stop and jaws hold each cartridge, not floating product samples.
            band('steel',1+5*j,17,10.75,4,2.5,.8)
            band('brass',1+5*j,17,5,1,1.4,2)
            band('brass',4+5*j,17,5,1,1.4,2)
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
        # A different open reliquary holds each deck: forks, steps, then a crown.
        for x in (2,12):
            band('brass',x,17,5,2,2+idx,5)
            if idx>=1:band(col,x+.4,19+idx,6,1.2,1,3)
            if idx==2:band('pearl',x+.65,22,7,.7,1.5,1)
        if a:
            band('gold',5,18,4,6,6,.6);band('lilac',6,19,3.8,4,4,.3)
    elif s.startswith('supply_'):
        kind=s.split('_')[1]
        box('walnut',0,0,0,16,16,16)
        # Mortises and lifted lid rim separate these bins from the service counters.
        band('oak',0,15.75,.25,16,.6,15.5)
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
        for j,y in enumerate((1,6,11)):
            drawer(y)
            band('paper',3,y+.6,-1.1,2.6,1.35,.45)
            band('ink',3.2,y+1.0,-1.16,.5+j*.65,.3,.1)
        box('oak',0,15,-.25,16,16,16)
    elif s=='compass':
        box('iron',0,0,0,16,15.5,16);box('ink',0,15.5,0,16,16,16)
        for k in range(4):
            for x,z in ((k+1,4-k),(14-k,4-k),(k+1,11+k),(14-k,11+k)):
                band('brass',x,16,z,1,.15,1)
        for i in range(3):
            band('mint' if a else 'jade',7-i,16.15,2+i*2,2+2*i,.15,2)
            band('lilac',7-i,16.15,12-i*2,2+2*i,.15,2)
        # Four short cardinal rivets and an indexed center needle on the walking surface.
        for x,z in ((1.5,7),(13.5,7),(7,1.5),(7,13.5)):
            band('brass',x,16.16,z,1.2,.17,1.2)
        band('pearl',7,16.4,7,2,.2,2)
        band('gold',7.6,16.60,4.5 if a else 6, .8,.14,2.5)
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
        # Brackets frame the real displayed tool. Leave the center free for its renderer.
        # Paired pegs (picks), crucible (volcanic), then collars of three distinct widths.
        height=(9,10,7,10,8,6)[j]
        for x in (3,10.5):
            band('steel',x,height,-1.75,2.5,1.75,1.9)
            band(col,x+.35,height+1,-2.15,1.8,1.4,.8)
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
        # Level of the frame is visible from its stepped corner bosses, not only the hue.
        rarity=int(s[-1])
        for x in (1,12):
            band(col,x,12.5,-1.1,3,1.2,1.1)
            if rarity>=2:band('gold',x+.4,11.5,-1.2,2,1,1.1)
            if rarity>=4:band(col,x+1,10.5,-1.3,1,1,1.1)
        if rarity==6:band('pearl',4,14,-1.1,8,.6,.65)
    elif s.startswith('gate_'):
        j=int(s[-1])
        col=['citrine','lilac','ember','ice','lime','cobalt','blush','jade'][j]
        # Recessed cassette: heavy rim at the rear, individually cut ward at the front.
        # The different shape and its negative space remain legible in monochrome.
        box(strata[j],0,0,1.6,16,16,16)
        for x in (1,13):band('steel',x,1,.65,2,14,1.3)
        for x,z in ((2,1),(12,1)):band('brass',x,12,z-.8,1.4,1.4,.7)
        band('verdigris',2.5,1,-.5,11,1.6,2.25)
        band('shadow',3.0,2.5,.45,10,11,1.2)
        # Iron clevis, crystal spear, magma caldera, glacial flake, reactor trefoil,
        # abyssal anchor, orbital star, bifurcated flux path. Rows coalesce into prisms.
        wards=(
           ("###.###","#.....#","#.....#","##...##",".#####.","...#...","..###.."),
           ("...#...","..###..",".#####.","#######",".#####.","..###..","...#..."),
           ("..#....","..#..#.",".##..##",".######","##.###.","##...##",".#####."),
           ("#..#..#",".#.#.#.","..###..","#######","..###..",".#.#.#.","#..#..#"),
           (".##.##.",".##.##.","..#.#..","...#...","..#.#..",".##.##.","..###.."),
           ("..###..","..#.#..","...#...",".#####.","#..#..#","##.#.##",".#####."),
           (".....##",".###..#","#..###.","#.###.#",".###..#","#..###.","##....."),
           (".##.##.",".#...#.",".##.##.","..###..","..#.#..",".##.##.",".#...#."))[j]
        for row,bits in enumerate(wards):
            x=0
            while x<len(bits):
                if bits[x]!='#': x+=1;continue
                end=x+1
                while end<len(bits) and bits[end]=='#':end+=1
                band(col,3.45+x*1.3,11.7-row*1.3,-1.25,(end-x)*1.3,1.3,2)
                x=end
        band('pearl',3.68+wards[3].index('#')*1.3,8.0,-1.48,.75,.75,.29)
        for k in range(j+1):band('pearl',2.6+k*1.45,1.4,-.71,.8,.65,.27)
    else:raise ValueError(s)
def cut_hidden(parts):
    """Cull only whole faces behind a solid cuboid; no runtime renderer or per-tick work."""
    axes={'west':(0,-1),'east':(0,1),'down':(1,-1),'up':(1,1),'north':(2,-1),'south':(2,1)}
    for part in parts:
        for side,(axis,sign) in axes.items():
            plane=part['from' if sign<0 else 'to'][axis]
            u,v=[i for i in range(3) if i!=axis]
            left,bottom=part['from'][u],part['from'][v]
            right,top=part['to'][u],part['to'][v]
            uncovered=[(left,bottom,right,top)]
            for other in parts:
                if other is part:continue
                lo,hi=other['from'],other['to']
                # Strict on the outside: coincident exterior faces stay, so never cut a hole.
                if not (lo[axis]<plane<=hi[axis] if sign<0 else lo[axis]<=plane<hi[axis]):continue
                # Subtract opaque rectangles. A sliver left outside = retain the full quad.
                remaining=[]
                for l,b,r,t in uncovered:
                    L,B,R,T=max(l,lo[u]),max(b,lo[v]),min(r,hi[u]),min(t,hi[v])
                    if R<=L or T<=B:remaining.append((l,b,r,t));continue
                    if l<L:remaining.append((l,b,L,t))
                    if R<r:remaining.append((R,b,r,t))
                    if b<B:remaining.append((L,b,R,B))
                    if T<t:remaining.append((L,T,R,t))
                uncovered=remaining
                if not uncovered:
                    del part['faces'][side]
                    break
            else:
                # Let Minecraft cull ordinary shared cell boundaries at chunk-bake time.
                if plane==(0 if sign<0 else 16) and left>=0 and bottom>=0 and right<=16 and top<=16:
                    part['faces'][side]['cullface']=side
    return [part for part in parts if part['faces']]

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
        if s=='sell':
            band('verdigris',6.2,19,6.5,3.6,2,0.5)
            band('gold',7.6+a*.5,19.25,6.1,.7,1.5,.4)
        elif s=='forge':
            for x in (1,13):band('clamp',x,2,-.7,2,11,.7)
        elif s=='modules':
            band('enamel',2,13,-.75,12,2,.75)
        elif s=='album':
            for x in (2,9):band('codex',x,18.95,6.25,4.65,.1,3.45)
        elif s.startswith('oracle_'):
            band('verdigris',3,11,-.7,10,2,.7)
            band('sap',7,11,-1.1,2,2,.4)
        # Keep the controls inside the target block. No phantom second click volume.
        if s in labels and s!='compass' or s.startswith(('oracle_','supply_')):
            worktop={'talents':6.5,'album':8.5,'sell':8.0,'receipt':8.5,'bag':8.5}.get(s,10.0)
            for part in parts:
                for edge in ('from','to'):
                    y=part[edge][1]
                    part[edge][1]=round(y*(worktop/16) if y<=16 else worktop+(y-16)*(16-worktop)/8,4)
        parts=cut_hidden(parts)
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

# Semente âmbar. A casca deixa os seis losangos expostos à luz.
parts=[]
box('sap',2,2,2,14,14,14)
for x in (1,12):
    for z in (1,12):
        band('verdigris',x,1,z,3,14,3)
for y in (1,13):
    for u in (1,13):
        band('brass',4,y,u,8,2,2)
        band('brass',u,y,4,2,2,8)
for z in (0,14):
    band('mint',6,6,z,4,4,2)
seed='nexus_rotors/amber_seed'
save('models/item/'+seed+'.json',{'ambientocclusion':False,
    'textures':{k:'mineflux:block/atelier_'+k for k in ('sap','mint','brass','verdigris')}|
               {'particle':'mineflux:block/atelier_sap'},'elements':cut_hidden(parts)})
path=ROOT/'models/item/portal_projection.json'
projection=json.loads(path.read_text())
entry={'predicate':{'mineflux:portal':13},'model':'mineflux:item/'+seed}
if entry not in projection['overrides']:
    assert len(projection['overrides'])==12
    projection['overrides'].append(entry)
    path.write_text(json.dumps(projection,indent=2)+'\n')
