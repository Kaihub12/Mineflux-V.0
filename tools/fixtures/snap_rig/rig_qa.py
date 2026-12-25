#!/usr/bin/env python3
"""MineFlux Estalo 0.54: actual Java Draw matrices × original JSON element OBBs.

Units are model pixels, vanilla item translation by (-8,-8,-8). Rz/y/x pivots
are evaluated in Java exactly where ArsenalMotion invokes the draw interface.
No hand drawing or synthetic geometry. CPU only, no NeoForge/OpenGL/gameplay.
"""
import sys,json,math,itertools,tarfile,subprocess,hashlib,pathlib
import numpy as np
D=pathlib.Path(__file__).resolve().parent
ROOT=pathlib.Path(sys.argv[1]);TAR=pathlib.Path(sys.argv[2])
MODELS=ROOT/'src/main/resources/assets/mineflux/models/item'
CORE=ROOT/'src/main/java/br/com/mineflux/core'
NAMES=['ArsenalMotion.java','Infinity.java','GauntletReadout.java']
FROZEN_BASELINE={
    'ArsenalMotion.java':'efa75f7bbe80e239b2268eef7051bc3d49adcd8dbb4bca111178fa9f0523d6dd',
    'GauntletReadout.java':'e1c58bebb4bf76bebb4453c62d7acab0987fb223137d9223be5ad10594f642a8',
    'Infinity.java':'3b38edaffcf6f09bb1d9021f4a6783bf1950de9ae9a6c2f85fd816d97d7497ce',
    'infinity_gauntlet_10.json':'ce58e93060a56543ea806c313a57c417b50257765c46de58c28a77166fc76021',
    'infinity_gauntlet_11.json':'0300f11a9baecac5afbdeefb14677cf3635904fee0c1df77de990aace9f19205',
    'infinity_gauntlet_12.json':'9fe613f0ec2231d842c096ac9c252de6cf06a70ce9cce997296eb0825f2f02f2',
    'infinity_gauntlet_13.json':'36803a996437e9f6353e1f4dee5efae63d016e930b5dc83807de4bfdb6eac171',
    'infinity_gauntlet_14.json':'f238d6d6f45ab634cf17c1057d453a5fcbcd0a541a1be8dee8c46af41537bce0',
    'infinity_gauntlet_15.json':'460bf7e88e4c9b66ced96e39d6c9bffe5033a85eeccc826ce7672003b5995d65',
    'infinity_gauntlet_16.json':'aa160b56288766538db82ee20af70158ba0aae6d1328871236a8bd99d04e7728',
    'infinity_gauntlet_17.json':'07f79029d370719fe41b728e2fd04e40afee96f7a651cf4d049fc4b12bbbab7b',
    'infinity_gauntlet_18.json':'f7b924c89dcd7b196048a1c3d7e2e3518ac4dec1ef343faf234cebc1781056be',
    'infinity_gauntlet_19.json':'3d49d3a1ab65e33be5a45179815f4e867b742381015bb42e259e5b0437d103dd',
    'infinity_gauntlet_20.json':'7191a11b95e87debe1a86d5bbda7b785c74f295b65410b09cac5621182579da6',
    'infinity_gauntlet_21.json':'13127c15a177a8553653b1c3cab31e48e9854c2e289d5580466c4a175acbbfa6',
    'infinity_gauntlet_22.json':'7cce07db51f52d607a431fe7b04e1377a828df7388555207779af1872c382ead',
    'infinity_gauntlet_23.json':'7f9343721b42306f421aa627026e224d523261a7396de99ab6a73fd97e9b7631',
    'infinity_gauntlet_24.json':'9fc37f780862e8e1e5430a1555a2b1978e5ee6f147e8076b61613cc942640e68',
    'infinity_gauntlet_25.json':'2ead7385f1dc9b791f90e77f275926d5b50acf5c69397ae5515f81de6ca10c88',
    'infinity_gauntlet_26.json':'149204d6bb748d20d5257803a8f5c99cd3659f93526ef7e20c60fd13949ef461',
    'infinity_gauntlet_27.json':'751a1e5421714261bd94219d97c1526876bb4e79bba9da217756cd36d7d26def',
    'infinity_gauntlet_28.json':'681cfce71ed091d7bbffb7611f557273c192ecd4a897db2ee8407aeab761b438',
    'infinity_gauntlet_29.json':'a8ba4ab05e72041f850cee55ab5d0e8eaa14df0a35d8ab82d5ce089cc333eca0',
    'infinity_gauntlet_30.json':'fd9007c45c316a19daf464b4aabd4a3f9cc3995330b13759efa7798ac36b4e6f',
    'infinity_gauntlet_31.json':'c6d5ab268f447b079578528dd19f7b49c5de1f2e50aae194594ab371d4001ddd',
    'infinity_gauntlet_32.json':'90106de39a6cafbb4f12f01a6fff0199e9113d271732aa23d70799e4750286e0',
    'infinity_gauntlet_33.json':'936eb15b7b7c8fe20dddc9b1d7e341cc67964259c9cd5ab2454191a2156cc827',
    'infinity_gauntlet_34.json':'cfc88ec2a8ded6aa579ca98e4d665956b7b7e9553c1be30eeda7a352cd970c99',
    'infinity_gauntlet_35.json':'8a5eb2a79516c299afb6884f6b3c3d907ebdecd91b64b6b9ded553d5b0c5ee3c',
    'infinity_gauntlet_36.json':'bc23ff2fff91021ec8dcccfb6b1bcadfbe92f4d34242e6d98138095e3e2111ca',
    'infinity_gauntlet_37.json':'cc0bd437e87f3700e343b4379b1fe13bb96922f32d83322d7e691f9ac39a8b8f',
    'infinity_gauntlet_38.json':'6ef128b2ae87f815efedfca5431544f2b642e4a1cdc42a141595d5ce0a727934',
    'infinity_gauntlet_39.json':'d3fecce5975c2f424941b0206a07496dd255e791905b8e5cee758462f31e9fee',
    'infinity_gauntlet_8.json':'1a43191358b3027b54e14a7321bb846fbb97c8a59299122f871e497e792c8133',
    'infinity_gauntlet_9.json':'7d861ad365651bf146156dd4d07866b272061321a52ebd8a2608aea229f23e8a',
}
FROZEN_DIGEST="frames=910224 valid combinations=41 SHA256=a6aaf2841a98549cca367aa70ced0516772af895dd69839b506cf1f1db234331"
JAVAC=['java','-m','jdk.compiler/com.sun.tools.javac.Main','-Xlint:all','-Werror']
def run(*args):
    subprocess.run(list(map(str,args)),check=True)
def compile_sources(old):
    build=D/('initial-classes' if old else 'current-classes');build.mkdir(exist_ok=True)
    if old:
        src=D/'baseline-src';src.mkdir(exist_ok=True)
        with tarfile.open(TAR) as tar:
            for n in NAMES:
                m=[m for m in tar.getmembers() if m.name.endswith('/src/main/java/br/com/mineflux/core/'+n)]
                assert len(m)==1
                b=tar.extractfile(m[0]).read()
                assert hashlib.sha256(b).hexdigest()==FROZEN_BASELINE[n],f'wrong baseline source: {n}'
                (src/n).write_bytes(b)
            for n in range(8,40):
                f='infinity_gauntlet_'+str(n)+'.json'
                m=[m for m in tar.getmembers() if m.name.endswith('/src/main/resources/assets/mineflux/models/item/'+f)]
                assert len(m)==1,f
                b=tar.extractfile(m[0]).read()
                assert hashlib.sha256(b).hexdigest()==FROZEN_BASELINE[f],f'wrong baseline model: {f}'
                assert b==(MODELS/f).read_bytes(),f'changed original model: {f}'
    else:src=CORE
    inputs=[src/n for n in NAMES]
    if not old:inputs.append(src/'SnapChoreography.java')
    run(*JAVAC,'-d',build,*inputs,D/'RigDump.java')
    return build
def transforms():
    old=compile_sources(True);new=compile_sources(False)
    def digest(p):return subprocess.check_output(['java','-Xmx128m','-cp',str(p),'RigDump','digest'],text=True).strip()
    a,b=digest(old),digest(new);print('OLD',a,flush=True);print('NEW',b,flush=True);
    assert a==FROZEN_DIGEST,'unexpected historical digest or test loop changed'
    assert a==b,'non-ALL byte-equivalence (baseline must match exactly)'
    run('java','-Xmx128m','-cp',new,'RigDump','controls')
    csv=D/'poses.csv';run('java','-Xmx128m','-cp',new,'RigDump','geometry',csv)
    run('java','-Xmx128m','-cp',old,'RigDump','idle',D/'native-idle.csv')
    return csv
def rot(axis,ang):
    a=math.radians(ang);c,s=math.cos(a),math.sin(a)
    i='xyz'.index(axis);R=np.eye(3);j,k=(i+1)%3,(i+2)%3
    R[j,j]=R[k,k]=c;R[k,j]=s;R[j,k]=-s
    return R
def load_parts():
    rows=[]
    for id in range(14,28):
        j=json.loads((MODELS/f'infinity_gauntlet_{id}.json').read_text())
        for i,e in enumerate(j['elements']):
            a,b=np.array(e['from'])-8,np.array(e['to'])-8
            q=(a+b)/2;half=(b-a)/2;r=np.eye(3)
            if 'rotation' in e:
                p=e['rotation'];assert not p.get('rescale',False)
                r=rot(p['axis'],p['angle']);pivot=np.array(p['origin'])-8;q=pivot+r@(q-pivot)
            rows.append((id,i,q,half,r))
    return rows
def obb(rows,csv):
    data=np.loadtxt(csv,delimiter=',',skiprows=1).reshape((-1,14,15))
    # fixed part14 + all digits 15..27: no missing part or reassigned ID.
    assert np.all(data[:,:,2]==np.arange(14,28)[None,:])
    clocks=data[:,0,:2]
    mat=data[:,:,3:].reshape((-1,14,3,4))
    ids=np.array([r[0]-14 for r in rows]);selected=np.take(mat,ids,axis=1);R=selected[:,:,:,:3];T=selected[:,:,:,3]
    center=np.einsum('fnij,nj->fni',R,np.stack([r[2] for r in rows]))+T
    axes=np.einsum('fnij,njk->fnik',R,np.stack([r[4] for r in rows]))
    half=np.stack([r[3] for r in rows])
    return clocks,center,axes,half
def pair_sat(center,R,half,pairs,batch=96):
    '''All 15 normalized axes; max signed separating distance per pair/frame.
    Positive: nonintersecting lower bound on Euclidean gap; negative: min overlap on separating axes.'''
    out=np.empty((center.shape[0],len(pairs)),dtype=np.float32)
    for i in range(0,len(pairs),batch):
        p=np.array(pairs[i:i+batch]);a,b=p[:,0],p[:,1]
        U,V=R[:,a,:,:],R[:,b,:,:];A,B=half[a],half[b];delta=center[:,b]-center[:,a]
        # Columns are unit local axes. Dot product matrix from local orientation.
        W=np.einsum('fpji,fpjk->fpik',U,V);AW=np.abs(W)
        t=np.einsum('fpji,fpj->fpi',U,delta)
        s=np.abs(t)-A[None,:, :]-np.einsum('fpij,pj->fpi',AW,B)
        best=np.max(s,axis=-1)
        q=np.einsum('fpji,fpj->fpi',V,delta)
        s=np.abs(q)-B[None,:,:]-np.einsum('fpij,pi->fpj',AW,A)
        best=np.maximum(best,np.max(s,axis=-1))
        for j,k in itertools.product(range(3),repeat=2):
            axis=np.cross(U[:,:,:,j],V[:,:,:,k])
            length=np.linalg.norm(axis,axis=-1)
            ok=length>1e-7
            norm=axis/np.where(ok,length,1)[:,:,None]
            da=np.abs(np.einsum('fpji,fpj->fpi',U,norm))
            db=np.abs(np.einsum('fpji,fpj->fpi',V,norm))
            sep=np.abs(np.einsum('fpj,fpj->fp',delta,norm))-np.einsum('fpi,pi->fp',da,A)-np.einsum('fpi,pi->fp',db,B)
            best=np.maximum(best,np.where(ok,sep,-np.inf))
        out[:,i:i+len(p)]=best
    return out
SIGNS=np.array(list(itertools.product([-1,1],repeat=3)))
EDGES=[(i,j) for i,j in itertools.combinations(range(8),2) if np.sum(SIGNS[i]!=SIGNS[j])==1]
def segment_gap(p1,q1,p2,q2):
    # Ericson segment/segment closest points, including near parallel ends.
    d1=q1-p1;d2=q2-p2;r=p1-p2;a=np.dot(d1,d1);e=np.dot(d2,d2);f=np.dot(d2,r)
    if a<=1e-12 and e<=1e-12:return np.linalg.norm(r)
    if a<=1e-12:s=0;t=np.clip(f/e,0,1)
    else:
        c=np.dot(d1,r)
        if e<=1e-12:t=0;s=np.clip(-c/a,0,1)
        else:
            b=np.dot(d1,d2);den=a*e-b*b;s=np.clip((b*f-c*e)/den,0,1) if abs(den)>1e-12 else 0
            t=(b*s+f)/e
            if t<0:t=0;s=np.clip(-c/a,0,1)
            elif t>1:t=1;s=np.clip((b-c)/a,0,1)
    return np.linalg.norm(p1+d1*s-p2-d2*t)
def euclid(c1,c2,r1,r2,h1,h2):
    u=(SIGNS*h1)@r1.T+c1;v=(SIGNS*h2)@r2.T+c2
    def pointbox(points,c,r,h):
        a=(points-c)@r;outside=np.maximum(np.abs(a)-h,0)
        return np.min(np.linalg.norm(outside,axis=1))
    return min(pointbox(u,c2,r2,h2),pointbox(v,c1,r1,h1),min(segment_gap(u[i],u[j],v[k],v[l]) for i,j in EDGES for k,l in EDGES))
def test():
    csv=transforms() if '--geometry-only' not in sys.argv else D/'poses.csv';rows=load_parts();clocks,C,R,H=obb(rows,csv)
    def digit(id):return (id-15)//3 if id<27 else 4
    move=[i for i,r in enumerate(rows) if r[0]>=15];fixed=[i for i,r in enumerate(rows) if r[0]==14]
    moving=[(i,j) for i,j in itertools.combinations(move,2) if digit(rows[i][0])!=digit(rows[j][0])]
    # All fixed-to-digit pairs, explicitly exempt only proximal/root attachment pieces from FAIL.
    fixpairs=[(i,j) for i in fixed for j in move]
    def excluded(j):id,num,*_=rows[j];return id in (15,18,21,24) or (id==27 and num==0)
    restricted=[(i,j) for i,j in fixpairs if not excluded(j)]
    print(f'frames={len(clocks)}, inter-digit pairs={len(moving)}, fixed strict pairs={len(restricted)}, intentional root/proximal pairs exempt={len(fixpairs)-len(restricted)}',flush=True)
    def label(i):return str(rows[i][:2])
    def evaluate(name,ps,centers,axes):
        sums=pair_sat(centers,axes,H,ps);where=np.unravel_index(sums.argmin(),sums.shape);minval=float(sums[where])
        pair=ps[where[1]];print(name,'min SAT',minval,'time/clock',clocks[where[0]],'parts',tuple(label(i) for i in pair),flush=True)
        return minval,sums
    # Focus on model collision; world arm mirrors a rigid geometry exactly. Verify reflected case numerically separately.
    good1,mat1=evaluate('inter-digit RIGHT',moving,C,R)
    # A specific, native thumb/hinge contact exists in the original idle asset.
    # Preserve only that one pair's original per-clock overlap during fades.
    # No blanket exemption for thumb/palm, no relaxed active contact.
    find=lambda part,num:next(i for i,r in enumerate(rows) if r[:2]==(part,num))
    hinge,thumbroot,thumbtip=find(14,109),find(27,0),find(27,1)
    native_pair=(hinge,thumbtip)
    assert native_pair in restricted
    strict=[p for p in restricted if p!=native_pair]
    good2,mat2=evaluate('non-root vs palm (excluding single native pair)',strict,C,R)
    nclocks,NC,NR,NH=obb(rows,D/'native-idle.csv')
    assert np.array_equal(clocks,nclocks) and np.array_equal(H,NH)
    native=pair_sat(NC,NR,H,[native_pair])[:,0]
    current=pair_sat(C,R,H,[native_pair])[:,0]
    fade=(clocks[:,0]<=2+1e-9)|(clocks[:,0]>=30-1e-9)
    # Only actual native overlap, no added depth beyond numerical roundoff.
    allowed=np.where(fade,np.minimum(native,0),0)
    extra=current-allowed
    active=float(current[~fade].min())
    culprit=int(np.argmin(extra))
    root_attach=pair_sat(C,R,H,[(hinge,thumbroot)])[:,0]
    print('native pair (14,109)x(27,1): idle min',float(native.min()),'fade min',float(current[fade].min()),'active min',active,'min margin vs baseline',float(extra[culprit]),'t/clock',clocks[culprit],flush=True)
    print('thumb root attachment max signed SAT',float(root_attach.max()),flush=True)
    # Baseline idle relative transforms at t=0 and t=32 match ALL rest contact.
    end=(np.isclose(clocks[:,0],0,atol=1e-10)|np.isclose(clocks[:,0],32,atol=1e-10))
    def relative_parts(file):
        m=np.loadtxt(file,delimiter=',',skiprows=1).reshape((-1,14,15))[end,:,3:].reshape((-1,14,3,4))
        r=m[:,:,0:3,:3];v=m[:,:,:,3];inv=r[:,0].transpose(0,2,1)
        return np.einsum('fij,fpjk->fpik',inv,r), np.einsum('fij,fpj->fpi',inv,v-v[:,0,None,:])
    cr,ct=relative_parts(csv);nr,nt=relative_parts(D/'native-idle.csv')
    assert np.allclose(cr,nr,atol=2e-6) and np.allclose(ct,nt,atol=2e-6),'native rest articulation differs at t=0/32'
    print('native rest relative transforms identical at',int(end.sum()),'clock endpoint samples',flush=True)
    # Avoid doubling all frames: select exact pose and representative motion incl small sub-tick contact.
    sel=np.where((np.abs(clocks[:,1]-100)<1e-9)&np.isin(np.round(clocks[:,0],2),[0.,4.,8.,10.,14.,17.95,18.,18.05,18.25,19.5,24.,28.,32.]))[0]
    M=np.diag([-1.,1.,1.]);MC=C[sel]@M.T;MR=np.einsum('ij,fnjk->fnik',M,R[sel])
    assert np.allclose(pair_sat(MC,MR,H,moving),mat1[sel],atol=1e-5),'mirrored difference'
    assert np.allclose(pair_sat(MC,MR,H,strict),mat2[sel],atol=1e-5),'mirrored difference palm'
    # Determine actual terminal nail/pad, not arbitrary points.
    a=next(i for i,r in enumerate(rows) if r[:2]==(23,4))
    b=next(i for i,r in enumerate(rows) if r[:2]==(27,1))
    gap={}
    for t in [10,17.95,18,18.05,18.25,19.5]:
        i=np.where((np.abs(clocks[:,0]-t)<1e-8)&(clocks[:,1]==100))[0][0]
        gap[t]=euclid(C[i,a],C[i,b],R[i,a],R[i,b],H[a],H[b]);print('nail-pad exact Euclidean',t,gap[t],flush=True)
    minvalid=-.0001  # roundoff only; no allowed mesh penetration.
    print('MIRROR parity checked at',len(sel),'pose samples')
    fails=[]
    if good1<minvalid:fails.append('interdigit penetration')
    if good2<minvalid:fails.append('non-root fixed-palm penetration')
    if float(extra.min())<minvalid:fails.append('native hinge pair exceeds original idle overlap or intersects during active phase')
    if float(root_attach.max())>-.15:fails.append('thumb root disconnects from metacarpus')
    if not np.allclose(pair_sat(MC,MR,H,[native_pair])[:,0],current[sel],atol=1e-5):fails.append('native pair mirror mismatch')
    if gap[18]>.1:fails.append('exact contact gap exceeds 0.10 pixel')
    if gap[19.5]<=gap[18]+2.5:fails.append('insufficient physical release gap')
    if not gap[17.95]<=.1 or not gap[17.95]-.02<=gap[18]<gap[18.05]<gap[18.25]<gap[19.5]:fails.append('nonmonotonic release/contact')
    assert not fails,', '.join(fails)
    print('PASS all CPU geometry and equivalence gates; only original root/proximal joins and bounded same-clock native (14,109)x(27,1) fades; no gameplay')
if __name__=='__main__':test()
