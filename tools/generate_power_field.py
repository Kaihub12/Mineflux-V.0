#!/usr/bin/env python3
"""Rebuild the eight original R5 materials alongside the four preserved R4 alpha profiles.
Usage: python tools/generate_power_field.py [--check] [--base path_to_R4_or_R5_atlas].
Developer tool only: numpy and Pillow, no runtime dependencies, film pixels or fonts.
"""
import argparse
from pathlib import Path
import random
import math
import numpy as np
from PIL import Image, ImageDraw
T=64
SS=4
N=T*SS
DEFAULT=Path(__file__).resolve().parents[1]/'src/main/resources/assets/mineflux/textures/effect/power_field.png'
bins=(np.arange(N)+.5)*2/N-1
X,Y=np.meshgrid(bins,bins)
R=np.hypot(X,Y)
A=np.arctan2(Y,X)
TAU=2*math.pi
def clamp(v): return np.clip(v,0,1)
def smooth(v):
    v=clamp(v);return v*v*(3-2*v)
def band(distance,width,edge=.012): return smooth((width+edge-distance)/edge)
def dot(x,y,r,edge=.018): return band(np.hypot(X-x,Y-y),r,edge)
def ring(x,y,r,w): return band(np.abs(np.hypot(X-x,Y-y)-r),w)
def line(p,q):
    a,b=p;c,d=q
    t=clamp(((X-a)*(c-a)+(Y-b)*(d-b))/max(1e-10,(c-a)**2+(d-b)**2))
    return np.hypot(X-a-t*(c-a),Y-b-t*(d-b))
def lines(points):
    return np.minimum.reduce([line(p,q) for p,q in zip(points,points[1:])])
def polar(r,a): return (r*math.cos(a),r*math.sin(a))
def polygon(points):
    m=Image.new('L',(N,N)); ImageDraw.Draw(m).polygon([((x+1)*N/2,(y+1)*N/2) for x,y in points],fill=255)
    return np.asarray(m)/255.
def ellipse(cx,cy,rx,ry): return np.hypot((X-cx)/rx,(Y-cy)/ry)
class Canvas:
    def __init__(self): self.a=np.zeros_like(R);self.p=np.zeros((N,N,3))
    def put(self,mask,color):
        a=clamp(mask); self.p=self.p*(1-a[:,:,None])+np.asarray(color)[None,None,:]*a[:,:,None];self.a=self.a*(1-a)+a
    def edge(self,dist,w,dim,bright):
        self.put(.58*np.exp(-(dist/(3*w))**2),dim)
        self.put(band(dist,w),bright)
    def finish(self):
        p=np.divide(self.p,np.maximum(1e-9,self.a[:,:,None]))
        # Guard texels eliminate cross-talk even under linear filtering.
        a=self.a*smooth((.955-np.maximum(abs(X),abs(Y)))/.06)
        rgba=np.rint(np.dstack([np.clip(p,0,255),a*255])).astype('uint8')
        out=Image.fromarray(rgba).resize((T,T),Image.Resampling.LANCZOS)
        out.paste((0,0,0,0),(0,0,T,1));out.paste((0,0,0,0),(0,T-1,T,T))
        out.paste((0,0,0,0),(0,0,1,T));out.paste((0,0,0,0),(T-1,0,T,T))
        return out

def lightning():
    g=Canvas()
    paths=[[(-.93,.31),(-.72,.29),(-.62,.15),(-.39,.18),(-.35,.02),(-.14,.06),(.02,-.14),(.07,-.045),(.28,-.12),(.36,-.28),(.49,-.19),(.66,-.34),(.72,-.26),(.92,-.37)],
           [(-.61,.16),(-.68,-.02),(-.82,-.04),(-.86,-.18)],[(-.35,.03),(-.41,-.17),(-.34,-.16),(-.38,-.35),(-.49,-.39)],
           [(-.15,.06),(-.1,.27),(.04,.23),(.16,.43),(.26,.39),(.36,.52)],[(.28,-.12),(.34,.03),(.53,.01),(.58,.13),(.81,.09)],
           [(.52,-.22),(.55,-.45),(.65,-.46),(.69,-.61)], [(-.73,.28),(-.64,.42),(-.50,.40),(-.40,.52)]]
    d=lines(paths[0]);g.put(.55*np.exp(-(d/.14)**2),(105,38,215))
    for i,p in enumerate(paths[1:]):
        db=lines(p);g.edge(db,.008+(i%2)*.003,(126,53,242),(208,152,255))
    g.edge(d,.026,(166,77,255),(231,205,255));g.put(band(d,.012),(255,252,255))
    return g.finish()

def portal():
    g=Canvas()
    noise=np.sin(5*A+.5)+.66*np.sin(9*A-1.2)+.39*np.cos(17*A+.9)+.18*np.sin(35*A-1.)
    rim=.76+.040*noise;d=R-rim
    swirl=np.cos(3*A+8.5*R+1.1*np.sin(5*A-5*R))
    nebula=(.5+.5*swirl)**5*np.exp(-((R-.55)/.31)**2)
    g.put(.43*np.exp(-((d-.01)/.095)**2),(42,136,255))
    g.put(.91*smooth((-d+.008)/.026),(9,17,44)) # a dark *mouth*, not a transparent neon hoop.
    g.put(.77*nebula*clamp(-d*28),(30,69,121))
    g.put(.44*np.exp(-((R-(rim-.09-.019*np.sin(11*A)))/.035)**2),(53,137,224))
    rng=random.Random(563)
    for i in range(35):
        rr=.69*math.sqrt(rng.random());x,y=polar(rr,rng.random()*TAU)
        g.put((.3+.5*rng.random())*dot(x,y,.002+.008*rng.random()),(174,215,245))
    g.put(.85*np.exp(-(d/.05)**2),(52,156,255))
    g.put((.68+.32*np.sin(6*A+.5)**2)*band(abs(d),.016),(194,237,255))
    for threshold,off,k in [(.15,-.046,7),(.4,.046,5),(.76,.073,11)]:
        mask=clamp((np.sin(k*A+off*36)+.2-threshold)*2.5)
        g.put(mask*band(abs(d-off-.011*np.cos(23*A)),.008),(218,247,255))
    return g.finish()

def aether():
    g=Canvas(); rng=random.Random(116)
    # Weighted ribbons intersect and fold back; displaced specular crests give dark viscous material.
    for amp,phi,w,offset,skew in [(.21,2.1,.079,-.17,.09),(.19,-.7,.071,.09,-.16),(.17,.7,.151,.0,-.13),(.28,1.1,.029,.13,.15),(.11,3.5,.031,-.16,-.02)]:
        taper=np.sqrt(clamp(1-(X/.96)**2)); center=offset+skew*X+amp*np.sin(3.5*X+phi)+.036*np.sin(9*X+phi*2)
        wid=(w*(.7+.3*np.cos(5*X+phi))+.003)*taper
        z=(Y-center)/np.maximum(wid,.001)
        mask=smooth((1.12-abs(z))/.19)*smooth((.95-abs(X))/.08)
        g.put(.97*mask,(54,6,18));g.put(mask*np.exp(-((z+.24)/.67)**2),(154,19,43))
        g.put(.53*mask*np.exp(-((z-.04-.17*np.sin(14*X+phi))/.16)**2),(213,47,64))
        g.put(.84*mask*np.exp(-((z-.65)/.22)**2),(67,7,32))
        g.put(.95*mask*np.exp(-((z+.46)/.25)**2),(246,107,124))
        g.put(.75*mask*np.exp(-((z+.55)/.14)**2)*(.55+.45*np.cos(7*X+phi)**2),(255,210,196))
    for i in range(9):
        flank=(-1 if i%2==0 else 1); q=i/8
        xx=X+.065*np.sin(5*X+i)
        yy=flank*(.12+.19*q)*np.sin((3.2+q*2)*xx+i*.47)+.075*np.sin(7*xx+i*.51)
        fade=smooth((.88-abs(X))/.33)*(.55+.45*np.sin(4*X+i)**2)
        g.put(.71*fade*band(abs(Y-yy),.007+.005*(i%3)),(192+6*i,48+6*i,66+6*i))
    for _ in range(16):
        x=rng.uniform(-.88,.87);y=rng.choice([-1,1])*rng.uniform(.2,.43)
        r=rng.uniform(.012,.035);g.put(dot(x,y,r),(165,28,52));g.put(dot(x-.25*r,y-.4*r,r*.4),(255,139,146))
    return g.finish()

def rune():
    g=Canvas(); d=abs(R-.776)
    g.put(.55*np.exp(-(d/.08)**2),(26,156,68))
    g.put(band(d,.021),(194,255,177))
    g.put(band(abs(R-.705),.009),(119,224,121));g.put(band(abs(R-.56),.013),(135,250,132))
    g.put(band(abs(R-.355),.012)*smooth((np.cos(4*A+.2)+.29)*8),(223,255,179))
    for i in range(12):
        a=TAU*i/12.; span=.075; j=i%3
        p=[polar(.60,a-span),polar(.675,a-.035),polar(.622+.014*j,a+.01),polar(.657,a+span)]
        g.put(band(lines(p),.011),(210,255,183)); g.put(dot(*polar(.695,a),.015),(247,255,197))
    for k in (0,1):
        p=[polar(.52,(j*TAU/3)+k*math.pi/3+.08) for j in range(3)]
        g.put(band(lines(p+[p[0]]),.013),(139+75*k,244,147+35*k))
    g.put(band(abs(R-.205),.011),(245,255,191))
    for i in range(24):
        a=TAU*i/24+.035;g.put(band(line(polar(.79,a),polar(.846 if i%3==0 else .817,a)),.009),(168,246,154))
    return g.finish()

# Fragment helpers for developer tool.
def contour(start,segments):
    """Cubic silhouette authored in normalized tile coordinates (never film pixels)."""
    p=np.asarray(start);result=[start]
    for c1,c2,p1 in segments:
        a=np.asarray(c1);b=np.asarray(c2);q=np.asarray(p1)
        for t in np.linspace(.05,1,20):
            result.append((1-t)**3*p+3*(1-t)**2*t*a+3*(1-t)*t*t*b+t**3*q)
        p=q
    return polygon(result)

def specter():
    g=Canvas()
    # In profile, gently leaning forward. Cranium, nose, chin, neck, clavicles, and shoulder meet
    # one continuous volume. Relaxed hands stay down; the hip and legs dissolve before the feet.
    body=contour((-.15,-.62),[
        ((-.17,-.78),(.005,-.85),(.105,-.744)),((.137,-.712),(.123,-.655),(.138,-.631)),
        ((.14,-.60),(.193,-.567),(.182,-.545)),((.17,-.533),(.148,-.536),(.145,-.521)),
        ((.136,-.506),(.157,-.50),(.142,-.492)),((.125,-.484),(.145,-.455),(.109,-.451)),
        ((.08,-.446),(.059,-.459),(.064,-.423)),((.064,-.38),(.155,-.37),(.204,-.338)),
        ((.27,-.309),(.305,-.248),(.308,-.17)),((.316,-.078),(.351,.016),(.348,.098)),
        ((.353,.165),(.389,.22),(.37,.327)),((.365,.368),(.365,.421),(.337,.425)),
        ((.310,.42),(.313,.337),(.296,.318)),((.289,.272),(.294,.199),(.269,.151)),
        ((.231,.063),(.219,.005),(.203,-.066)),((.184,.064),(.170,.144),(.192,.285)),
        ((.205,.415),(.160,.663),(.129,.828)),((.092,.808),(.079,.546),(.028,.473)),
        ((.014,.605),(-.013,.794),(-.071,.856)),((-.086,.760),(-.144,.59),(-.137,.439)),
        ((-.196,.284),(-.196,.079),(-.198,-.042)),((-.234,.025),(-.257,.155),(-.293,.235)),
        ((-.286,.318),(-.303,.408),(-.337,.448)),((-.39,.435),(-.354,.347),(-.364,.293)),
        ((-.359,.207),(-.323,.073),(-.318,-.027)),((-.311,-.141),(-.331,-.296),(-.262,-.333)),
        ((-.210,-.371),(-.134,-.375),(-.118,-.419)),((-.108,-.475),(-.168,-.540),(-.15,-.62))])
    varying=.5+.5*np.sin(20*Y+5*X+2*np.sin(16*X-3*Y))
    haze=.48+.28*np.sin(6.2*X-5*Y+1.9*np.cos(7*Y+2.6*X))+.17*np.sin(10*X+8*Y)
    body*=smooth((.87-Y+.095*np.sin(29*X+4*Y))/.52)
    # An offset double exposure separates from the solid subject, crossed by three levels of smoky matter.
    shifted=np.roll(np.roll(body,-10,axis=1),-3,axis=0)
    g.put(.22*shifted*(.25+.75*haze),(201,119,67))
    g.put(body*(.24+.38*haze),(196,128,74))
    left=np.roll(body,-6,axis=1);rim=clamp(body-left)
    g.put(rim*(.47+.41*varying),(255,221,157))
    right=clamp(body-np.roll(body,4,axis=1))
    g.put(.40*right*(.35+.65*haze),(251,189,105))
    def shading(cx,cy,rx,ry):return np.exp(-ellipse(cx,cy,rx,ry)**2)
    g.put(body*(.34*shading(-.04,-.70,.12,.10)+.38*shading(.095,-.57,.088,.12)+.19*shading(.14,-.2,.12,.25)),(255,222,158))
    # Quiet anatomical planes; no neon stick-figure outline or flat disk for a face.
    for path,weight in [([(-.244,-.293),(-.159,-.337),(-.062,-.323),(.048,-.352)],.46),
                         ([(.098,-.623),(.078,-.604),(.119,-.588)],.36),
                         ([(.11,-.529),(.064,-.507),(.012,-.471)],.26),
                         ([(.053,-.431),(-.001,-.37),(-.027,-.31)],.31),
                         ([(-.206,-.222),(-.175,-.118),(-.204,-.032)],.25)]:
        g.put(weight*body*np.exp(-(lines(path)/.022)**2),(255,215,146))
    for i in range(13):
        q=(i-6)/6; track=.21*q+.098*np.sin(4.8*Y+i*.76)+.034*np.sin(12*Y+i*.62)
        v=.42 if i%4==0 else .25
        g.put(v*np.exp(-((X-track)/(.009+.008*(i%3)))**2)*smooth((Y+.13+(i%4)*.045)/.29)*smooth((.91-Y)/(.28+(i%4)*.07)),(248,176,98))
    return g.finish()

def psych():
    g=Canvas()
    taper=smooth((.94-abs(X))/.37);height=.009+.032*(1-abs(X))**2
    g.put(.45*np.exp(-(Y/(height*4))**2)*taper,(255,181,25))
    g.put(band(abs(Y),height)*taper,(255,224,93));g.put(band(abs(Y),height*.33)*taper,(255,255,224))
    for i in [-1,1]:
        d=lines([(-.77,i*.018),(-.43,i*.085),(-.17,i*.073),(.04,i*.012),(.38,i*.055),(.78,i*.012)])
        g.put(.7*band(d,.008),(255,210,78))
    g.put(.86*band(abs(X+.14)+.19*abs(Y),.031)*smooth((.20-abs(Y))/.16),(255,246,164))
    return g.finish()
def fracture():
    g=Canvas();rng=random.Random(9182)
    # A plane of crystal mid-fracture. Outer contour breaks into elongated fragments; its
    # asymmetric impact center sends stress lines out to multiple metallic cleavage planes.
    outer=[(-.76,-.12),(-.60,-.40),(-.32,-.74),(.08,-.56),(.32,-.70),(.76,-.34),(.75,.03),(.37,.48),(.16,.48),(-.31,.64),(-.56,.29)]
    center=(-.12,.035)
    inner=[(-.445,-.07),(-.33,-.22),(-.14,-.28),(.055,-.189),(.24,-.175),(.31,-.021),(.28,.16),(.159,.276),(-.007,.347),(-.267,.27),(-.389,.125)]
    n=len(outer)
    # Dark recesses, not a cartoon outline. Tonal bands shift between each inner and outer face.
    grain=.43*np.sin(84*X+13*Y+2*np.sin(14*Y))+.31*np.cos(48*Y-9*X)+.26*np.sin(86*X-31*Y)
    def shard(pts,shift,value,inner_face):
        pts=[(x+shift[0],y+shift[1]) for x,y in pts];m=polygon(pts)
        cool=(int(value*.89),int(value*.86),int(value))
        g.put(m*.98,cool)
        q=clamp(.24+.15*X-.23*Y+.09*grain)*m
        g.put(q,(208,204,224))
        # Mineral striations are interrupted by each fracture; facets have depth and shear.
        stripe=.5+.5*np.sin(24*X-19*Y+value*.21+1.15*np.sin(5*Y))
        g.put(.18*(stripe**4)*m,(227,217,244))
        e=lines(pts[:3] if inner_face else pts[-2:]);g.put(.66*np.exp(-(e/.014)**2)*m,(242,227,250))
        g.put(.51*np.exp(-(line(pts[-1],pts[0])/.023)**2)*m,(47,43,63))
        if not inner_face:
            k=rng.random()*.36+.24;a=pts[0];b=pts[1];end=pts[2]
            origin=(a[0]+(b[0]-a[0])*k,a[1]+(b[1]-a[1])*k)
            mp=((origin[0]*.62+end[0]*.38)-.013,(origin[1]*.55+end[1]*.45)+.019)
            g.put(.48*np.exp(-(lines([origin,mp,((mp[0]+end[0])*.5,(mp[1]+end[1])*.5)])/.010)**2)*m,(53,49,68))
    for i in range(n):
        j=(i+1)%n
        a=(outer[i][0]+outer[j][0])*.5;b=(outer[i][1]+outer[j][1])*.5
        shift=.065+rng.random()*.25;offset=(a*shift,b*shift)
        if i!=7:
            outer_pts=[inner[i],outer[i],outer[j],inner[j]]
            if i%3==0:
                # Broken-off triangular point, not an intact disk painted with dark lines.
                mid=(outer[i][0]*.58+outer[j][0]*.42,outer[i][1]*.58+outer[j][1]*.42)
                outer_pts=[inner[i],outer[i],mid,inner[j]]
            shard(outer_pts,offset,rng.randrange(78,179),False)
        p=(center[0]*.91+.09*inner[i][0],center[1]*.91+.09*inner[i][1])
        shard([p,inner[i],inner[j]],(a*.014,b*.016),rng.randrange(120,204),True)
    for x,y,r in [(.76,.30,.09),(-.74,.42,.07),(-.37,.75,.088),(.41,-.76,.062),(-.79,-.43,.046),(.79,.20,.029)]:
        pts=[(x-r,y+r*.4),(x+r*.25,y-r),(x+r*.88,y-r*.7),(x,y+r)]
        shard(pts,(0,0),rng.randrange(112,195),True)
    return g.finish()
def ash():
    g=Canvas(); rng=random.Random(301)
    # Three large flakes survive medium-distance minification; small grit gives them scale.
    for i,(x,y,r) in enumerate([(-.20,-.10,.24),(.28,.18,.175),(-.47,.17,.106),(.13,-.32,.069),
            (.48,.0,.065),(-.65,-.22,.048),(.03,.25,.05),(.61,.22,.042),(-.46,-.38,.044),(.18,.44,.034)]):
        a=rng.random()*TAU
        pts=[(x+math.cos(a+j*TAU/5)*r*scale,y+math.sin(a+j*TAU/5)*r*scale*.69) for j,scale in enumerate([1.0,.66,.94,.60,.97])]
        m=polygon(pts);g.put(m,(118+i%4*10,114+i%4*10,112+i%4*10))
        g.put(polygon([pts[0],pts[1],(x+.1*r,y+.1*r),pts[-1]]),(174,164,160))
        g.put(.8*band(line(pts[1],pts[2]),.009)*m,(230,220,214))
    return g.finish()

def main():
    ap=argparse.ArgumentParser(description=__doc__);ap.add_argument('--base',type=Path,default=DEFAULT);ap.add_argument('--out',type=Path,default=DEFAULT);ap.add_argument('--check',action='store_true');args=ap.parse_args()
    base=Image.open(args.base).convert('RGBA')
    if base.height!=T or base.width not in (4*T,12*T):ap.error('legacy prefix missing or wrong tile size')
    out=Image.new('RGBA',(12*T,T));out.paste(base.crop((0,0,4*T,T)))
    for i,f in enumerate((lightning,portal,aether,rune,specter,psych,fracture,ash),4):out.paste(f(),(T*i,0))
    if args.check:
        actual=Image.open(args.out).convert('RGBA')
        if out.size!=actual.size or out.tobytes()!=actual.tobytes():raise SystemExit('atlas pixels differ; run generator')
        print('Power field atlas OK: 12 x 64px, generated tiles match.')
    else:out.save(args.out,optimize=True)
if __name__=='__main__':main()
