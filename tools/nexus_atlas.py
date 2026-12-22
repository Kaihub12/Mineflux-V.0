"""Planta de piso e projeção oblíqua do voxel exportado; sem bibliotecas de imagem externas."""
import struct
import zlib
from pathlib import Path

BG=(15,24,35)
FOCUS={'spawn': ('S','#e5f4ef'), 'curator': ('C','#d2a5ff'),
       'merchant': ('M','#f1bf6b'), 'operator': ('T','#6ddde4')}

def tone(state,custom):
    name=state.split('[',1)[0]
    if name.startswith('mineflux:'):
        h=custom.get(name.split(':',1)[1])
        if h: return tuple(int(h[i:i+2],16) for i in (1,3,5))
    if 'cherry_leaves' in name: return (252,169,199)
    if 'flowering_azalea_leaves' in name: return (135,167,78)
    families=(
        (('sea_lantern','end_rod','ice'),(163,221,234)),
        (('light','glow','lantern','magma','torch','shroom','gold'),(244,184,91)),
        (('purple','amethyst','purpur','chorus','magenta'),(156,115,184)),
        (('prismarine','oxidized','cyan'),(76,139,140)),
        (('copper','terracotta'),(167,119,91)),
        (('grass','leaves','moss','vine'),(110,140,85)),
        (('wood','planks','log','barrel'),(136,104,78)),
        (('calcite','quartz','bone'),(207,211,203)),
        (('blackstone','obsidian','black_concrete'),(64,61,77)),
        (('deepslate','basalt'),(88,96,109)),
        (('tuff','andesite','gravel'),(122,130,132)),
        (('glass',),(134,176,197)))
    return next((rgb for terms,rgb in families if any(t in name for t in terms)),(138,147,152))

def write_png(path,w,h,pixels):
    def chunk(t,b):
        return struct.pack('>I',len(b))+t+b+struct.pack('>I',zlib.crc32(t+b)&0xffffffff)
    stride=3*w
    raw=b''.join(b'\0'+pixels[y*stride:(y+1)*stride] for y in range(h))
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',w,h,8,2,0,0,0))+
                     chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))

def render(world,data,root,name,half,low,high):
    colors={s:tone(s,data.get('materialColors',{})) for s in data['palette']}
    floor=data['floor']; w=2*half+1
    plan=bytearray(bytes(BG)*(w*w))
    for (x,y,z),state in world.items():
        if y!=floor:continue
        i=3*((z+half)*w+x+half);plan[i:i+3]=bytes(colors[state])
    write_png(root/f'planta-{name}.png',w,w,plan)
    # Isométrica ortográfica: mesma câmera e escala para ambos. O cubo representa
    # o voxel ocupado; blocos não cúbicos, transparência e luz do jogo não são simulados.
    iw=8*half+8; ih=4*half+2*(high-low+2)+8
    pix=bytearray(bytes(BG)*(iw*ih))
    def pattern(corners):
        # amostragem no centro do pixel, calculada uma única vez por face
        out=[]
        for y in range(min(v for u,v in corners),max(v for u,v in corners)):
            xs=[]
            for i,(a,b) in enumerate(corners):
                c,d=corners[(i+1)%4]; scan=y+.5
                if min(b,d)<=scan<max(b,d): xs.append(a+(scan-b)*(c-a)/(d-b))
            if xs:
                for x in range(-2,3):
                    if min(xs)<=x+.5<max(xs):out.append(3*(y*iw+x))
        return out
    top,right,left=[pattern(c) for c in [
        [(0,0),(2,1),(0,2),(-2,1)],[(2,1),(0,2),(0,4),(2,3)],
        [(-2,1),(0,2),(0,4),(-2,3)]]]         # acima, +X, +Z
    shading={state:[bytes(int(c*k) for c in rgb) for k in (1,.70,.85)] for state,rgb in colors.items()}
    # Ordenação por profundidade da caixa, não pela ordem de escrita do gerador.
    surface=[]
    for (x,y,z),state in world.items():
        mask=(int((x,y+1,z) not in world)| (int((x+1,y,z) not in world)<<1) |
              (int((x,y,z+1) not in world)<<2))
        if mask:surface.append((x+y+z,x,y,z,state,mask))
    for _,x,y,z,state,mask in sorted(surface):
        u=2*(x-z)+4*half+3; v=x+z+2*half+2*(high-y)+2; i=3*(v*iw+u)
        tones=shading[state]
        for bit,coords in enumerate((top,right,left)):
            if mask&(1<<bit):
                for k in coords: pix[i+k:i+k+3]=tones[bit]
    write_png(root/f'volume-{name}.png',iw,ih,pix)

def plan_svg(root,data,name):
    half=data['half']; width=2*half+1; markers=[]
    for label,x,y,z in data['markers']:
        if label.lower() not in FOCUS:continue
        idx,color=FOCUS[label.lower()]
        markers.append(f'<g transform="translate({x+half+.5} {z+half+.5})"><circle r="4.8" fill="#142031" stroke="{color}" stroke-width="1"/><text y="1.9" fill="{color}" font-family="sans-serif" font-size="5.5" text-anchor="middle" font-weight="bold">{idx}</text></g>')
    assert len(markers)==len(FOCUS),'Âncoras de navegação duplicadas ou ausentes'
    return (f'<svg role="img" aria-label="Piso do HUB; norte no alto" viewBox="0 0 {width} {width}" style="image-rendering:pixelated"><image href="planta-{name}.png" width="{width}" height="{width}"/>'+
            ''.join(markers)+'</svg>')

def spawn_camera(world,data,root,name,yaw=0.0,tilt=15.0,eye=None):
    """Traça o primeiro voxel visível da câmera fixa; não simula o cliente Minecraft."""
    from math import floor, inf, radians, sin, cos, tan
    w,h=512,288
    _,sx,sy,sz=next(m for m in data["markers"] if m[0].lower()=="spawn")
    ex,ey,ez=eye if eye is not None else (sx+.5,sy+1.62,sz+.5)
    # O spawn usa yaw 180 (norte); inclinação fixa revela a silhueta alta sem mover o jogador.
    pitch,heading=radians(tilt),radians(yaw)
    right=(cos(heading),0,sin(heading))
    forward=(sin(heading)*cos(pitch),sin(pitch),-cos(heading)*cos(pitch))
    up=(-sin(heading)*sin(pitch),cos(pitch),cos(heading)*sin(pitch))
    spread=tan(radians(49))
    custom=data.get("materialColors",{})
    palette={s:tone(s,custom) for s in data["palette"]}
    pix=bytearray(bytes((145,207,250) if data.get("daylight",False) else BG)*(w*h))
    for v in range(h):
        dy=(1-(2*v+1)/h)*spread*h/w
        for u in range(w):
            dx=((2*u+1)/w-1)*spread
            direction=tuple(f+dx*r+dy*t for f,r,t in zip(forward,right,up))
            steps=[1 if d>0 else -1 for d in direction]
            delta=[abs(1/d) if d!=0 else inf for d in direction]
            point=[floor(ex),floor(ey),floor(ez)]
            times=[((p+(1 if d>0 else 0))-e)/d if d!=0 else inf
                   for p,d,e in zip(point,direction,(ex,ey,ez))]
            travelled=0
            face=2
            while travelled<=94:
                state=world.get(tuple(point))
                if state:
                    shade=(.78,1.0,.89)[face]*(1-.34*min(1,travelled/94))
                    rgb=palette.get(state,(138,147,152))
                    i=3*(v*w+u)
                    pix[i:i+3]=bytes(int(c*shade) for c in rgb)
                    break
                face=0 if times[0]<times[1] and times[0]<times[2] else 1 if times[1]<times[2] else 2
                travelled=times[face]
                point[face]+=steps[face]
                times[face]+=delta[face]
    write_png(root/f'spawn-{name}.png',w,h,pix)
