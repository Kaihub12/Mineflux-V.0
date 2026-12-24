#!/usr/bin/env python3
"""Authored MineFlux 0.52 guardian cuboids and material atlases.
Run from source root: python3 tools/guardian_visual_052.py [--verify]
Not a client or gameplay test. Each atlas is packed without cross-box UV overlap.
"""
import hashlib, math, random, sys
from pathlib import Path
from PIL import Image, ImageDraw

ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/"src/main/java/br/com/mineflux/client/guardian"
TEX=ROOT/"src/main/resources/assets/mineflux/textures/entity/guardian"
SIZE=128

# Coordinates in model units (16 = 1 block): floor is y=24,
# forward is -Z. Every cuboid is integral-sized; dimensions measured against the .9×2.6 hitbox.
# p(name, pivot, geometry): all geometry local to the pivot; material index maps to a per-stone palette.
def p(name,x,y,z,*boxes): return (name,(x,y,z),boxes)
def b(x,y,z,w,h,d,m): return (x,y,z,w,h,d,m)
G={
"power":[
p("feet",0,22,0,b(-6,-1,-4,5,3,8,0),b(1,-1,-4,5,3,8,0),b(-5,-2,-4,3,2,5,2),b(2,-2,-4,3,2,5,2)),
p("legs",0,16,0,b(-6,-1,-3,5,6,6,1),b(1,-1,-3,5,6,6,1),b(-5,1,-4,3,3,1,3),b(2,1,-4,3,3,1,3),b(-4,-4,-3,8,3,6,2)),
p("body",0,5,0,b(-5,-10,-2,10,17,5,0),b(-4,-11,-4,8,4,1,1),b(-3,-7,-4,6,5,1,3),b(-3,-1,-4,6,3,1,2),b(-2,-10,3,4,15,1,2),b(-4,5,-2,8,2,5,1)),
p("head",0,-10,0,b(-3,-4,-4,6,5,7,0),b(-2,-5,-2,4,1,4,1),b(-3,-3,-5,6,2,1,2),b(-2,-3,-6,4,1,1,3)),
p("left",3,-3,0,b(0,-10,-3,4,12,6,1),b(0,-13,-2,3,3,5,0),b(1,2,-3,3,5,6,0),b(0,7,-4,4,6,7,2),b(1,7,-5,3,4,1,3),b(1,11,-5,3,1,1,3),b(2,-11,-3,2,1,5,2)),
p("right",-3,-3,0,b(-4,-10,-3,4,12,6,1),b(-3,-13,-2,3,3,5,0),b(-4,2,-3,3,5,6,0),b(-4,7,-4,4,6,7,2),b(-4,7,-5,3,4,1,3),b(-4,11,-5,3,1,1,3),b(-4,-11,-3,2,1,5,2)),
p("crest",0,-5,3,b(-3,-3,0,6,3,2,1),b(-2,-6,1,4,3,1,3))
],
"space":[
p("feet",0,22,0,b(-6,-1,-4,4,3,8,0),b(2,-1,-4,4,3,8,0)),
p("legs",0,12,0,b(-5,0,-2,3,10,4,1),b(2,0,-2,3,10,4,1),b(-4,3,-3,2,5,1,3),b(2,3,-3,2,5,1,3)),
p("base",0,9,0,b(-6,-2,-3,12,4,6,0),b(-4,-4,-2,8,2,4,1),b(-2,-2,-4,4,2,1,3)),
p("left",4,4,0,b(0,-14,-3,2,14,6,1),b(-2,-17,-3,4,3,6,0),b(0,-11,-4,2,7,1,3),b(-4,-11,-2,4,2,4,2)),
p("right",-4,4,0,b(-2,-14,-3,2,14,6,1),b(-2,-17,-3,4,3,6,0),b(-2,-11,-4,2,7,1,3),b(0,-11,-2,4,2,4,2)),
p("crown",0,-13,0,b(-6,-3,-2,12,3,4,0),b(-4,-4,-2,8,1,4,2),b(-3,-2,-3,6,1,1,3)),
p("heart",0,1,2,b(-1,-7,-2,2,3,2,3),b(-2,-4,-2,4,3,3,2),b(-1,-1,-2,2,1,2,3),b(-1,-3,-3,2,2,1,3))
],
"reality":[
p("feet",0,22,0,b(-6,-1,-4,12,3,8,0),b(-5,-3,-3,10,2,6,2)),
p("legs",0,12,0,b(-2,-1,-3,4,8,6,1),b(-4,5,-2,8,2,4,0),b(-5,7,-2,10,2,4,1),b(-1,1,-4,2,3,1,3)),
p("spine",0,0,0,b(-2,-10,-2,4,22,5,0),b(-1,-7,3,2,13,1,2),b(-1,-6,-5,2,11,2,3),b(-1,7,-3,2,3,1,2)),
p("left",2,-6,-1,b(-1,-6,-3,4,8,3,1),b(1,-9,-1,3,3,3,0),b(-1,2,-3,4,5,3,0),b(0,7,-2,3,3,3,2),b(0,-4,-4,3,1,1,3),b(0,2,-4,3,1,1,3)),
p("right",-2,-1,-1,b(-3,-6,-3,4,7,3,1),b(-4,-8,-1,3,2,3,0),b(-3,1,-3,4,6,3,0),b(-2,7,-2,3,5,3,2),b(-3,-4,-4,3,1,1,3),b(-3,4,-4,3,1,1,3)),
p("press",0,7,-3,b(-5,-1,-1,10,2,2,2),b(-4,1,-1,8,2,2,3),b(-3,3,-1,6,1,1,2)),
p("head",0,-11,0,b(-2,-4,-2,4,4,4,2),b(-1,-6,-1,2,2,2,3),b(-4,-3,1,2,2,3,0),b(2,-4,1,2,3,3,0))
],
"soul":[
p("feet",0,22,0,b(-2,-1,-5,4,3,4,2),b(-6,-1,1,4,3,4,0),b(2,-1,1,4,3,4,0)),
p("legs",0,10,0,b(-1,1,-4,2,10,3,0),b(-4,4,1,2,7,3,0),b(2,4,1,2,7,3,0),b(-3,1,-2,6,3,5,1),b(-4,6,0,8,2,3,2)),
p("spine",0,1,1,b(-1,-5,-1,2,16,3,0),b(-2,7,-2,4,2,4,1),b(-4,-5,-1,3,2,3,2),b(1,-5,-1,3,2,3,2),b(-5,-10,-1,2,5,2,1),b(3,-10,-1,2,5,2,1),b(-4,-14,-1,2,4,2,0),b(2,-14,-1,2,4,2,0)),
p("left",3,-9,0,b(-1,-3,-2,3,3,4,1),b(0,0,-1,2,5,3,0),b(-1,5,-3,4,5,5,2),b(0,6,-4,2,3,1,3),b(0,10,-2,2,2,3,0)),
p("right",-3,-3,0,b(-2,-3,-2,3,3,4,1),b(-2,0,-1,2,5,3,0),b(-3,5,-3,4,5,5,2),b(-2,6,-4,2,3,1,3),b(-2,10,-2,2,2,3,0)),
p("head",0,-12,1,b(-2,-2,-1,4,2,3,2),b(-1,-5,-1,2,3,2,3),b(-3,-3,0,1,3,1,1),b(2,-3,0,1,3,1,1)),
p("heart",0,-3,-1,b(-1,-2,-1,2,4,2,2),b(-1,-1,-2,2,2,1,3))
],
"time":[
p("feet",0,22,0,b(-5,-1,-4,4,3,8,0),b(1,-1,-4,4,3,8,0)),
p("legs",0,12,0,b(-4,0,-2,3,10,4,1),b(1,0,-2,3,10,4,1)),
p("lower",0,12,0,b(-6,-2,-4,12,4,8,0),b(-4,-4,-2,8,2,4,2),b(-3,0,-5,6,1,1,3)),
p("left",4,0,0,b(0,-6,-2,2,12,4,1),b(-1,-9,-3,3,3,6,0),b(-1,6,-3,3,3,6,0),b(0,-5,-3,2,9,1,2)),
p("right",-4,0,0,b(-2,-6,-2,2,12,4,1),b(-2,-9,-3,3,3,6,0),b(-2,6,-3,3,3,6,0),b(-2,-5,-3,2,9,1,2)),
p("crown",0,-12,0,b(-6,0,-4,12,3,8,0),b(-4,-3,-3,8,3,6,2),b(-2,-5,-2,4,2,4,1),b(-3,0,-5,6,2,1,3)),
p("pendulum",0,-9,-1,b(-1,0,-1,2,12,2,1),b(-3,10,-2,6,4,4,2),b(-2,11,-3,4,2,1,3),b(-1,13,-1,2,2,2,0)),
p("seal",0,6,-4,b(-3,-2,0,6,4,1,1),b(-1,-1,-1,2,2,1,3))
],
"mind":[
p("feet",0,22,0,b(-2,-1,-4,4,3,3,0),b(-5,-1,0,3,3,4,0),b(2,-1,0,3,3,4,0)),
p("legs",0,11,0,b(-1,2,-3,2,9,3,1),b(-3,5,1,2,6,3,1),b(1,5,1,2,6,3,1),b(-4,0,-2,8,3,5,0),b(-2,-2,-3,4,2,6,2)),
p("body",0,2,0,b(-2,-5,-2,4,14,5,0),b(-1,-6,-3,2,5,1,2),b(-1,-5,-4,2,3,1,3)),
p("left",3,-1,0,b(-1,-3,-2,4,4,4,1),b(1,1,-1,2,4,3,0),b(0,5,-3,3,2,4,2),b(1,7,-2,1,3,2,3)),
p("right",-3,-1,0,b(-3,-3,-2,4,4,4,1),b(-3,1,-1,2,4,3,0),b(-3,5,-3,3,2,4,2),b(-2,7,-2,1,3,2,3)),
p("head",0,-6,0,b(-5,-3,-1,10,3,3,1),b(-3,-2,-3,6,4,2,2),b(-1,-1,-4,2,2,1,3)),
p("visorLeft",4,-9,0,b(0,-7,-1,2,7,3,2),b(0,-5,-2,2,3,1,3),b(0,-8,0,2,1,1,0)),
p("visorRight",-4,-9,0,b(-2,-7,-1,2,7,3,2),b(-2,-5,-2,2,3,1,3),b(-2,-8,0,2,1,1,0)),
p("visor",0,-9,-1,b(-1,-8,-1,2,8,2,2),b(-1,-6,-2,2,4,1,3))
]
}
PALETTES={
"power":("#38343a","#665463","#aa79d9","#e2cafa"),
"space":("#29363d","#506575","#91c2d2","#b3e9ff"),
"reality":("#42333a","#a24e45","#c8b6a4","#f48b69"),
"soul":("#433629","#85634b","#b78b57","#ffe0a3"),
"time":("#313d3c","#536c67","#cec19a","#a0e6a9"),
"mind":("#3b3c37","#746b4d","#d3c7a6","#f3d96e")
}
def rgb(v):return tuple(bytes.fromhex(v[1:]))
def color(c,k):
    return tuple(max(0,min(255,int(v*k))) for v in c)+(255,)
def paint_box(im,u,v,w,h,d,mat,pal,seed):
    # Mojang cuboid atlas: north/west/east/south faces in strip, up/down above.
    rng=random.Random(seed)
    c=rgb(pal[mat])
    face_rects=[(u+d,v,w,d,1.08),(u+d+w,v,w,d,.73),(u,v+d,d,h,.8),
                (u+d,v+d,w,h,1.0),(u+d+w,v+d,d,h,.94),(u+2*d+w,v+d,w,h,.86)]
    for a,b,fw,fh,k in face_rects:
        for i in range(fw):
            for j in range(fh):
                # Thin engraved edges + material-specific inlays. No random speckles on gem faces.
                edge=(i==0 or i==fw-1 or j==0 or j==fh-1) and min(fw,fh)>=3
                shade=k*(.86 if edge else (1.14 if j==1 and fh>=5 else 1))
                if mat<3:shade*=.96+.08*rng.random()
                if mat==1 and fw>=4 and fh>=5 and j in {fh//2,fh//2+1}:shade*=.82
                if mat==2 and fw>=4 and fh>=4 and i==1:shade*=1.12
                if mat==3 and min(fw,fh)>=3 and i==fw//2:shade=1.15*k
                im.putpixel((a+i,b+j),color(c,shade))

# Per-cube exact texture packing with one pixel guard border.
def pack(parts):
    ordered=sorted(((i,j,box) for i,(_,_,bs) in enumerate(parts) for j,box in enumerate(bs)),
              key=lambda t:(-(t[2][4]+t[2][5]),-2*(t[2][3]+t[2][5])))
    shelves=[]; locations={}; next_y=1
    for i,j,box in ordered:
        _,_,_,w,h,d,_=box
        bw=2*(w+d)+2;bh=h+d+2
        for row in shelves:
            if row[0]+bw<=SIZE and row[2]>=bh:
                loc=(row[0],row[1]);row[0]+=bw;break
        else:
            if next_y+bh>SIZE:raise RuntimeError("UV atlas exhausted")
            loc=(1,next_y);shelves.append([1+bw,next_y,bh]);next_y+=bh
        locations[(i,j)]=loc
    # Verify non-overlap of all occupied face rectangles.
    used=set()
    for (i,j),(u,v) in locations.items():
        _,_,_,w,h,d,_=parts[i][2][j]
        region={(x,y) for x in range(u,u+2*(w+d)) for y in range(v,v+h+d)}
        assert not used&region and max(x for x,y in region)<SIZE and max(y for x,y in region)<SIZE
        used|=region
    return locations

def generate():
    source="""package br.com.mineflux.client.guardian;
// Generated from tools/guardian_visual_052.py. Rigs are measured in model units.
public final class GuardianGeometry {
    private GuardianGeometry() {}
    public static final int ATLAS=128;
    public static final String[] NAMES={"power","space","reality","soul","time","mind"};
    public record Box(int u,int v,int x,int y,int z,int w,int h,int d,int material) {}
    public record Part(String name,int x,int y,int z,Box[] boxes) {}
    public static Part[] parts(int gem) { return DATA[gem>=0&&gem<DATA.length?gem:0]; }
    private static final Part[][] DATA={
"""
    atlas={}
    for name,parts in G.items():
        loc=pack(parts);im=Image.new("RGBA",(SIZE,SIZE),(0,0,0,0))
        source+="        new Part[]{ // "+name+"\n"
        for i,(part,pivot,boxes) in enumerate(parts):
            source+='            new Part("'+part+'",'+",".join(map(str,pivot))+",new Box[]{\n"
            for j,box in enumerate(boxes):
                u,v=loc[i,j]
                source+="                new Box("+",".join(map(str,(u,v,*box)))+"),\n"
                paint_box(im,u,v,*box[3:6],box[6],PALETTES[name],int(hashlib.sha256(f"{name}:{i}:{j}".encode()).hexdigest()[:8],16))
            source+="            }),\n"
        source+="        },\n"
        atlas[name]=im
        assert sum(len(x[2]) for x in parts)<=48
    source+="    };\n}\n"
    return source,atlas

def main():
    import io
    source,atlas=generate()
    if "--verify" in sys.argv:
        assert (SRC/"GuardianGeometry.java").read_text()==source
        for name,im in atlas.items():
            with Image.open(TEX/(name+".png")) as actual:
                assert actual.size==(SIZE,SIZE) and actual.convert("RGBA").tobytes()==im.tobytes()
                assert sum(1 for x in actual.convert("RGBA").getdata() if x[3])>600
        print("GUARDIAN_ASSETS_OK 6 unique deterministic 128x128 atlases, UVs disjoint, max 48 cuboids")
    else:
        SRC.mkdir(parents=True,exist_ok=True);TEX.mkdir(parents=True,exist_ok=True)
        (SRC/"GuardianGeometry.java").write_text(source)
        for name,im in atlas.items():im.save(TEX/(name+".png"),optimize=True)
if __name__=="__main__":main()

