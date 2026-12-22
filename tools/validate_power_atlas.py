#!/usr/bin/env python3
"""Verify 12 distinguishable 64×64 material masks actually shipped to the renderer (stdlib)."""
from pathlib import Path
import argparse, itertools, struct, zlib, zipfile

asset='assets/mineflux/textures/effect/power_field.png'
names='glow spark mist shard lightning portal aether rune specter psych fracture ash'.split()

def need(ok, reason):
    if not ok: raise ValueError('Power atlas: '+reason)

def pixels(data):
    need(data.startswith(b'\x89PNG\r\n\x1a\n'), 'not PNG')
    p=8; raw=bytearray(); spec=None; end=False
    while p+12<=len(data):
        n,=struct.unpack_from('>I',data,p); k=data[p+4:p+8]; v=data[p+8:p+8+n]
        need(len(v)==n and p+12+n<=len(data),'truncated chunk')
        need(zlib.crc32(k+v)&0xffffffff==struct.unpack_from('>I',data,p+8+n)[0], 'chunk checksum')
        if k==b'IHDR': spec=struct.unpack('>IIBBBBB',v)
        elif k==b'IDAT': raw.extend(v)
        p+=n+12
        if k==b'IEND': end=True; break
    need(end and p==len(data) and spec==(768,64,8,6,0,0,0), 'expected noninterlaced 12×64 RGBA sheet')
    raw=zlib.decompress(raw); stride=768*4; sz=stride+1
    need(len(raw)==64*sz,'invalid pixel count')
    last=bytearray(stride); masks=[[] for _ in names]
    for y in range(64):
        f=raw[y*sz]; row=bytearray(raw[y*sz+1:y*sz+sz]); need(f<=4,'bad row filter')
        for i in range(stride):
            a=row[i-4] if i>=4 else 0;b=last[i];c=last[i-4] if i>=4 else 0
            if f==4:
                v=a+b-c; ds=(abs(v-a),abs(v-b),abs(v-c)); bias=(a,b,c)[ds.index(min(ds))]
            else: bias=(0,a,b,(a+b)//2)[f]
            row[i]=(row[i]+bias)&255
        for x in range(768): masks[x//64].append(row[x*4+3])
        last=row
    return masks

def check(data):
    sig=[]
    for name,m in zip(names,pixels(data)):
        edge=[m[y*64+x] for y in range(64) for x in range(64) if x in (0,63) or y in (0,63)]
        need(max(edge)<=25, name+' exceeds the shader-safe gutter')
        need(max(m)>=128 and sum(v>=32 for v in m)>=20,name+' invisible or too few pixels')
        # Normalize the alpha mask first: a recolor or a brightness-only variant must fail.
        h=max(m);sig.append({i for i,v in enumerate(m) if v>=h*.40})
    for a,b in itertools.combinations(range(12),2):
        iou=len(sig[a]&sig[b])/len(sig[a]|sig[b])
        need(iou<.93, f'{names[a]} ≈ {names[b]} (mask intersection/union {iou:.3f})')
    print('Power atlas: 12 distinct alpha silhouettes, safe gutters, 768×64 RGBA.')
if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('--jar');opt=parser.parse_args()
    if opt.jar:
        with zipfile.ZipFile(opt.jar) as z:check(z.read(asset))
    else:check((Path(__file__).resolve().parents[1]/'src/main/resources'/asset).read_bytes())
