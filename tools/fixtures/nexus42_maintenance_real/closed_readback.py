#!/usr/bin/env python3
"""Independent closed disk proof, using the pinned strict historical NBT decoder.
No raw-path waiver: exact typed raid clock and no-gameplay peer required.
Unknown/unclassified deltas are HOLD; never normalize them away.
"""
import sys,os,json,hashlib,uuid,fcntl,types,base64,re
from pathlib import Path
from contextlib import ExitStack,contextmanager
assert __debug__ and os.environ.get('PYTHONOPTIMIZE','0')=='0'
HERE=Path(__file__).resolve().parent; pins=json.loads((HERE/'pins.json').read_text())
def sha(b):return hashlib.sha256(b).hexdigest()
prior=Path(os.environ['MINEFLUX_REAL_PRIOR']);raw=prior.read_bytes();assert sha(raw)==pins['prior_file_sha256']
# Reuse previously reviewed inventory/virgin/copy predicates. Only import the definitions,
# not old fixture argument parsing, marker names or PASS semantics.
needle=b'\nop=sys.argv[1];';assert raw.count(needle)==1
p=types.ModuleType('prior_closed_helpers');exec(compile(raw.split(needle)[0],str(prior),'exec'),p.__dict__)
api=p.oracle_api()
structural_api=p.oracle_api()
assert sha(Path(os.environ['MINEFLUX_MAINT_ORACLE']).read_bytes())==pins['oracle_sha256']
OMIT=('world/session.lock',)
MODES=('admission-before','busy','plan','control','hold')
RAID={'world/data/raids.dat'}|{f'world/dimensions/mineflux/{d}/data/raids.dat' for d in ('hub','mines','nexus_v2','sanctuary','infinity_trial')}
def load(path):return json.loads(path.read_text())
def dump(path,v):
 with path.open('x') as f:json.dump(v,f,indent=2,sort_keys=True)
def world(d):return d/'nexus42-maint-world'
def run_dir(d):
 assert d.is_dir() and not d.is_symlink() and d.name.startswith('nexus42-maint-') and world(d).is_dir() and not world(d).is_symlink()
 return d.resolve(strict=True)
@contextmanager
def locks(*roots):
 with ExitStack() as stack:
    seen=set()
    for root in roots:
        f=root/'world/session.lock';assert f.is_file() and not f.is_symlink() and f.resolve() not in seen
        seen.add(f.resolve());h=stack.enter_context(f.open('r+b'));fcntl.lockf(h,fcntl.LOCK_EX|fcntl.LOCK_NB)
    yield
def time_of(w,inv):
 f=w/'world/level.dat';assert sha(f.read_bytes())==inv['world/level.dat']
 name,node=api.read_dat(f);assert name==b''
 t=api.iv(api.field(api.compound(api.field(api.compound(node),b'Data',10)),b'Time',4));assert t>=0
 return t
def canonical(x):assert str(uuid.UUID(x))==x;return x
def guard(d,layout,mode,side):
 assert layout in ('40','41') and mode in MODES and side in ('probe','passive')
 x=(world(d)/'real-maint.guard').read_text().splitlines()
 assert len(x)==4 and x[1:]==[layout,mode,side];return canonical(x[0])
def witness(d,layout,mode,side):
 x=(world(d)/'REAL-MAINT-WITNESS').read_text().splitlines();nonce=guard(d,layout,mode,side)
 assert len(x)==7 and x[:3]==[nonce,mode,side]
 g=int(x[3]);assert g>0 and str(g)==x[3]
 guide=canonical(x[4]);assert guide==str(uuid.UUID(bytes=hashlib.md5(f'mineflux:hub:{g}:mineflux_anchor_npc_0'.encode()).digest(),version=3))
 xyz=None if x[5]=='-' else tuple(map(int,x[5].split(' ')));dev=x[6]
 if mode in ('hold','control'):
    assert xyz is not None and len(xyz)==3 and all(abs(v)<4096 for v in xyz) and re.fullmatch(r'mineflux:[a-z0-9_]+',dev)
 else:assert xyz is None and dev=='-'
 return {'nonce':nonce,'generation':g,'guide':guide,'xyz':xyz,'device':dev}
def native(d,layout,mode,side,phase):
 assert phase in ('exercise','reopen')
 n=guard(d,layout,mode,side);w=world(d)
 assert (w/f'REAL-MAINT-PASS-{phase}').read_text()==f'NEXUS42_REAL_MAINT_PASS {layout} {mode} {side} {phase} {n}\n'
 x=(w/f'REAL-MAINT-CLOCK-{phase}').read_text().splitlines();assert len(x)==9 and x[:5]==[n,mode,side,phase,layout]
 assert all(re.fullmatch(r'0|[1-9][0-9]{0,18}',v) for v in x[5:8]) and re.fullmatch(r'-1|0|[1-9][0-9]{0,5}',x[8])
 ticks,start,end,arm=map(int,x[5:]);assert 0<=ticks<=1600 and 0<=start<=end and ticks==end-start
 if phase=='reopen':assert ticks==160 and arm==0
 elif mode in ('admission-before','busy'):assert ticks==0 and arm==-1
 elif mode=='plan':assert ticks==160 and arm==160
 elif mode=='hold':assert ticks==180 and arm==160
 else:assert ticks==180 and arm==-1
 return {'nonce':n,'ticks':ticks,'start':start,'end':end,'arm':arm,'phase':phase,'mode':mode,'side':side}
def raid(w,k,inv):
 f=w/k;raw=f.read_bytes();assert len(raw)<=4096 and sha(raw)==inv[k]
 name,n=api.decode(api.inflate(raw,1 if raw.startswith(b'\x1f\x8b') else 3));q=api.idle_raid_witness(name,api.compound(n))
 assert q is not None and q['tick']>=0,'not exact typed empty RaidManager NBT'
 return dict(q,sha256=inv[k],base64=base64.b64encode(raw).decode('ascii'))
def raid_records(w,inv):
 out={}
 for k in sorted(RAID & inv.keys()):
    f=w/k;entry={'sha256':inv[k],'size':f.stat().st_size}
    if entry['size']<=4096:
        raw=f.read_bytes();assert sha(raw)==inv[k]
        entry['base64']=base64.b64encode(raw).decode('ascii')
        try:entry['typed']=raid(w,k,inv)
        except Exception as exc:entry['parse_error']=str(exc)
    out[k]=entry
 return out
def protected(k):return k.startswith('world/playerdata/') or k.startswith('world/dimensions/mineflux/') and Path(k).name.startswith('mineflux_') and not k.endswith('.mca')
def scoped(k):return k.startswith(('world/dimensions/mineflux/','world/playerdata/','world/data/'))
# Prior native OPEN/flush proof: staging CI 51812607586, artifact 17860539827
# (native 8329/12288, close pads; Java Nexus42RegionExtent blob 213a7afc...). This is
# NOT evidence that an unknown closed file has the same shape. Only independently
# observed complete EOF-exact payload + all directory/typed constraints can qualify.
SECTOR=4096;HEADER=8192
def region_evidence(path,key,want_sha):
    """Inspect actual bytes/identity in a locked disposable world. Return evidence/raw, never write padding."""
    report={'path':key,'file_sha256_expected':want_sha}
    raw=b''
    try:
        import stat
        before=path.stat(follow_symlinks=False)
        assert stat.S_ISREG(before.st_mode) and before.st_size<=api.MAX_FILE,'unsafe region identity or size'
        raw=path.read_bytes();after=path.stat(follow_symlinks=False)
        def token(st):return (st.st_dev,st.st_ino,st.st_size,st.st_mtime_ns,st.st_ctime_ns)
        report.update(file_bytes=len(raw),file_sha256=sha(raw),header_sha256=sha(raw[:HEADER]),identity_before=list(token(before)),identity_after=list(token(after)))
        assert token(before)==token(after) and len(raw)==before.st_size and report['file_sha256']==want_sha,'region bytes/identity differ from closed inventory'
        m=re.fullmatch(r'r\.(-?\d+)\.(-?\d+)\.mca',path.name);assert m,'noncanonical region filename'
        rx,rz=map(int,m.groups());assert path.name==f'r.{rx}.{rz}.mca'
        kind=path.parent.name;dimension=path.parent.parent.name
        assert kind in ('region','entities','poi'),'unsupported region kind'
        if not raw:
            report['classification']='exact_empty_stub';return report,raw
        assert len(raw)>=HEADER,'short Anvil header'
        slots=[]
        for slot in range(1024):
            h=int.from_bytes(raw[4*slot:4*slot+4],'big')
            if not h:continue
            off,count=h>>8,h&255;start=off*SECTOR;end=(off+count)*SECTOR
            slots.append({'slot':slot,'cx':rx*32+(slot&31),'cz':rz*32+(slot>>5),'offset':off,'sectors':count,'start':start,'reserved_end':end})
        slots.sort(key=lambda v:v['start']);report['occupied_slots']=len(slots)
        tail=[v for v in slots if v['reserved_end']>len(raw)]
        if tail or len(raw)%SECTOR:
            # Bounded metadata: 8 KiB Anvil header, plus each problematic slot's exact prefix/payload if small.
            report['header_base64']=base64.b64encode(raw[:HEADER]).decode()
            report['crossing_slots']=tail
        assert len(tail)<=1,'multiple extents cross EOF'
        prev=HEADER
        for v in slots:
            start,end,off,count=v['start'],v['reserved_end'],v['offset'],v['sectors']
            report['checked_slot']=v
            assert off>=2 and count>0 and start>=prev,'invalid/overlapping Anvil location'
            v['available_prefix_hex']=raw[start:min(start+5,len(raw))].hex() if start<len(raw) else ''
            assert start+5<=len(raw),'missing chunk payload prefix'
            length=int.from_bytes(raw[start:start+4],'big');comp=raw[start+4];payload_end=start+4+length
            v.update(prefix_hex=raw[start:start+5].hex(),length=length,compression=comp,payload_end=payload_end)
            assert 2<=length<=count*SECTOR-4 and payload_end<=len(raw),'payload outside allocated extent or EOF'
            assert comp in (1,2,3),'unsupported/external compression'
            if end>len(raw):
                data=raw[start+5:payload_end]
                v.update(payload_sha256=sha(data),actual_payload_bytes=len(data),missing_padding=end-len(raw))
                if len(data)<=65536:v['payload_base64']=base64.b64encode(data).decode()
                # This is narrower than previous Java open-region reader: EXACT EOF at
                # payload boundary, minimum allocation count, partial FINAL sector only.
                assert v is slots[-1] and end==((len(raw)+SECTOR-1)//SECTOR)*SECTOR and (length+4+SECTOR-1)//SECTOR==count and 0<end-len(raw)<SECTOR and payload_end==len(raw),'not canonical EOF-exact final padding-only extent'
                if comp==1:assert len(data)>=18 and data[:4]==b'\x1f\x8b\x08\x00','unsupported native gzip header'
                nbt_bytes=structural_api.inflate(data,comp)
                assert len(nbt_bytes)<=16_777_216,'native tail NBT budget'
                nbt_name,nbt=structural_api.decode(nbt_bytes)
                root=structural_api.compound(nbt)
                assert not nbt_name and structural_api.iv(structural_api.field(root,b'DataVersion',3))==3955,'not exact Minecraft 1.21.1 root schema'
                decoded=structural_api.decode_chunk(data,comp,v['cx'],v['cz'],kind,dimension)
                v['typed_semantic_sha256']=decoded['semantic_sha256'];v['data_version']=3955
                v['typed_nbt']='complete typed NBT, strict native coordinates' if kind in ('region','entities') else 'complete typed POI NBT; coordinates not inferred'
            prev=end
        report.pop('checked_slot',None)
        if tail:
            report['classification']='proven_complete_payload_missing_final_padding_only'
            report['padding_bytes_for_strict_in_memory_decoder']=tail[0]['reserved_end']-len(raw)
        else:
            assert len(raw)%SECTOR==0,'nonaligned EOF not explained by final occupied payload'
            report['classification']='all_extents_physically_complete'
        return report,raw
    except Exception as exc:
        report.update(classification='HOLD_unverified_extent',error=str(exc) or type(exc).__name__)
        if raw:
            report.setdefault('header_base64',base64.b64encode(raw[:HEADER]).decode())
        return report,raw
def region_records(w,inv):
    return {k:region_evidence(w/k,k,inv[k])[0] for k in sorted(inv) if scoped(k) and not k.startswith(p.CANDIDATES) and k.endswith('.mca')}
def content(w,inv,expected,mode,side):
 """Typed hashed terrain/entity/POI. Normalize exactly one expected target cell and one guide generation only.
 All raw diffs retained, and normalization is coupled with independently verified identity, position, tag and generation."""
 originalTerrain,originalEntities,originalRegion=api.terrain,api.entity_map,api.region
 target=expected['xyz'];target_name=expected['device'];guide=expected['guide'];gen=expected['generation'];seen={'device':[],'guide':[]}
 key=['']
 def terrain(c,cx,cz,dimension):
    sem,details,last=originalTerrain(c,cx,cz,dimension)
    if target is not None and dimension=='hub' and (cx,cz)==(target[0]//16,target[2]//16):
        x,y,z=target
        for sn in api.lst(api.field(c,b'sections',9),10):
            sec=api.compound(sn);sy=api.iv(api.field(sec,b'Y',1))
            if sy!=y//16:continue
            blocks,pal,idx=api.palette_cells(api.field(sec,b'block_states',10),4096,4,10)
            cell=(y&15)*256+(z&15)*16+(x&15);tag=pal[idx[cell]];state=api.compound(tag)
            name=api.lname(api.field(state,b'Name',8)[1]);props=api.compound(api.field(state,b'Properties',10));active=api.field(props,b'active',8)[1]
            assert name==target_name and active in (b'false',b'true'),'incorrect service identity/state'
            wanted=(side=='probe' and mode=='hold')
            assert (active==b'true')==wanted,'unexpected persisted ACTIVE'
            # Validate there is no duplicate pending target callback in the actual terrain chunk.
            ticks=api.lst(api.field(c,b'block_ticks',9),10) if b'block_ticks' in c else []
            for t in ticks:
                a=api.compound(t);xyz=tuple(api.iv(api.field(a,k,3)) for k in (b'x',b'y',b'z'))
                assert xyz!=target,'unexpected persisted service schedule'
            norm=dict(state);norm[b'Properties']=(10,dict(props));norm[b'Properties'][1][b'active']=(8,b'false')
            seen['device'].append({'pos':target,'name':name,'active':active.decode(),'stable':api.digest((10,norm)),'file':key[0]})
            h=hashlib.sha256();hs=[bytes.fromhex(api.digest(v)) for v in pal]
            for i,k in enumerate(idx):h.update(bytes.fromhex(api.digest((10,norm))) if i==cell else hs[k])
            sem['sections'][str(sy)]['blocks']['sha256']=h.hexdigest()
    return sem,details,last
 def entities(n):
    arr,details=originalEntities(n)
    for tag in api.lst(n,10):
        c=api.compound(tag);u=api.entity_uuid(c)
        if u!=guide:continue
        assert key[0].startswith('world/dimensions/mineflux/hub/entities/')
        assert api.lname(api.field(c,b'id',8)[1])=='mineflux:hub_npc' and api.iv(api.field(c,b'Role',3))==0,'not the authored guide entity/type/role'
        actual=api.iv(api.field(c,b'HubGeneration',3));assert actual==gen+(1 if side=='probe' and mode=='hold' else 0)
        tags=details[u]['tags'];assert 'mineflux_anchor_npc_0' in tags
        assert expected['history_nonce'] in details[u]['nonce'],'opaque witness missing'
        norm=dict(c);norm[b'HubGeneration']=(3,gen.to_bytes(4,'big',signed=True))
        stable,_=originalEntities((9,(10,[(10,norm)])))
        seen['guide'].append({'uuid':u,'generation':actual,'stable':stable[u],'file':key[0],'tags':tags})
        if mode=='control':arr.pop(u,None) # verified target only, control expected absent
        else:arr[u]=stable[u]
    return arr,details
 # The pinned decoder retains all its structural, type, payload, overlap and
 # trailing-data assertions. Only synthesize the *proven* missing padding in a
 # read-only in-memory path facade; file_raw continues to hash actual disk bytes.
 class SnapshotBytes:
    def __init__(self,path,b):self.name=path.name;self.b=b
    def stat(self):return types.SimpleNamespace(st_size=len(self.b))
    def read_bytes(self):return self.b
 def strict_region(path,kind,dimension):
    evidence,raw=region_evidence(path,key[0],inv[key[0]])
    assert evidence['classification']!='HOLD_unverified_extent',f"{key[0]}: {evidence.get('error')}"
    count=evidence.get('padding_bytes_for_strict_in_memory_decoder',0)
    assert 0<=count<SECTOR and len(raw)+count<=api.MAX_FILE
    return originalRegion(SnapshotBytes(path,raw+bytes(count)),kind,dimension)
 api.terrain,api.entity_map,api.region=terrain,entities,strict_region
 try:
    files={}
    for k in sorted(inv):
        if not scoped(k) or k.startswith(p.CANDIDATES) or k in RAID:continue
        key[0]=k;files[k]=api.snapshot_file(w/k,k.removeprefix('world/'))
    expect_guide=0 if side=='probe' and mode=='control' else 1
    assert len(seen['guide'])==expect_guide,'guide missing/duplicated'
    assert len(seen['device'])==(1 if target is not None else 0),'service target missing/duplicated'
    return files,seen
 finally:api.terrain,api.entity_map,api.region=originalTerrain,originalEntities,originalRegion
def compare_typed(a,b):
 result=[]
 for k in sorted(set(a)|set(b)):
    if k not in a or k not in b:
        result.append({'file':k,'classification':'added' if k not in a else 'removed'});continue
    cls,d=api.compare_file(a[k],b[k])
    if cls not in ('byte_exact','serialization_only','serialization_or_LastUpdate_only'):
        result.append({'file':k,'classification':cls,'details':d})
 return result
def original_check(src,d,layout):
 p.verified(src,layout)
 orig=p.inventory(src,OMIT);assert orig==load(d/'original-all-files.json'),'ORIGINAL CLOSED HISTORICAL FIXTURE CHANGED'
 anchor=load(d.parent/f'origin-{layout}.json');assert orig==anchor and raid_records(src,orig)==load(d.parent/f'origin-raids-{layout}.json'),'immutable historical anchor changed across modes'
 return orig
def record(src,d,layout,mode,side,phase):
 d=run_dir(d);w=world(d)
 with locks(src,w):
    orig=original_check(src,d,layout);after=p.inventory(w,OMIT)
    x=native(d,layout,mode,side,phase);y=witness(d,layout,mode,side)
    extents=region_records(w,after)
    report={'clock':x,'witness':y,'history':(src/'disposable.guard').read_text(),'raw':p.delta(orig,after),'files':after,'raids':raid_records(w,after),'anvil_extents':extents}
    dump(d/f'real-disk-{phase}.json',report)
    assert all(r['classification']!='HOLD_unverified_extent' for r in extents.values()),'unverified closed Anvil extent; see exact path and header forensic'
    assert time_of(w,after)==x['end'],'closed disk Time differs from native clock'
def goal(a,b,layout,mode,phase):
 a,b=run_dir(a),run_dir(b);assert a.parent==b.parent and a!=b
 x=load(a/f'real-disk-{phase}.json');c=native(a,layout,mode,'probe',phase);z=witness(a,layout,mode,'probe');assert x['clock']==c and x['witness']['nonce']==z['nonce']
 n=guard(b,layout,mode,'passive');assert n!=c['nonce']
 xyz=' '.join(map(str,z['xyz'])) if z['xyz'] else '-'
 with (world(b)/f'REAL-MAINT-GOAL-{phase}').open('x') as f:f.write('\n'.join(map(str,[n,mode,phase,layout,c['nonce'],c['ticks'],c['arm'],xyz,z['device']]))+'\n')
def compare(src,a,b,layout,mode,phase):
 a,b=run_dir(a),run_dir(b);assert a.parent==b.parent and a!=b
 A,B=world(a),world(b)
 with locks(src,A,B):
    orig=original_check(src,a,layout);assert orig==original_check(src,b,layout)
    aa,bb=p.inventory(A,OMIT),p.inventory(B,OMIT);x,y=native(a,layout,mode,'probe',phase),native(b,layout,mode,'passive',phase)
    rec_a,rec_b=load(a/f'real-disk-{phase}.json'),load(b/f'real-disk-{phase}.json')
    assert rec_a['files']==aa and rec_b['files']==bb and rec_a['clock']==x and rec_b['clock']==y
    h=(src/'disposable.guard').read_text();assert rec_a['history']==rec_b['history']==h and (A/'disposable.guard').read_text()==(B/'disposable.guard').read_text()==h
    wa,wb=witness(a,layout,mode,'probe'),witness(b,layout,mode,'passive')
    assert {k:v for k,v in wa.items() if k!='nonce'}=={k:v for k,v in wb.items() if k!='nonce'}
    assert x['nonce']!=y['nonce'] and [x[k] for k in ('ticks','start','end','arm')]==[y[k] for k in ('ticks','start','end','arm')]
    xyz=' '.join(map(str,wa['xyz'])) if wa['xyz'] else '-'
    assert (B/f'REAL-MAINT-GOAL-{phase}').read_text().splitlines()==list(map(str,[y['nonce'],mode,phase,layout,x['nonce'],x['ticks'],x['arm'],xyz,wa['device']]))
    start=time_of(src,orig)
    if phase=='reopen':
        first=native(a,layout,mode,'probe','exercise');other=native(b,layout,mode,'passive','exercise')
        assert first==load(a/'real-disk-exercise.json')['clock'] and other==load(b/'real-disk-exercise.json')['clock']
        assert first['phase']==other['phase']=='exercise' and first['start']==other['start']==start and first['end']==other['end']==x['start']
    else:assert x['start']==start
    assert time_of(A,aa)==time_of(B,bb)==x['end']
    before=p.candidate_inventory(src,orig);ca=p.candidate_inventory(A,aa);cb=p.candidate_inventory(B,bb)
    assert set(before)==set(ca)==set(cb) and ca==cb
    for k in p.delta(before,ca):assert k=='world/dimensions/mineflux/nexus_v2/data/raids.dat','unknown candidate metadata change'
    elapsed=x['end']-start;clocks={};problems=[]
    # Before any strict typed assertions retain the raw bounded bytes for the only allowed clock scopes.
    forensic={}
    for k in sorted(RAID):
        items={}
        for label,w,inv in (('original',src,orig),('probe',A,aa),('passive',B,bb)):
            if k not in inv:continue
            f=w/k;entry={'sha256':inv[k],'size':f.stat().st_size}
            if f.stat().st_size<=4096:
                raw=f.read_bytes();assert sha(raw)==inv[k];entry['base64']=base64.b64encode(raw).decode('ascii')
                try:entry['typed']=raid(w,k,inv)
                except Exception as exc:entry['parse_error']=str(exc)
            items[label]=entry
        if items:forensic[k]=items
    dump(a/f'real-raid-forensic-{phase}.json',{'elapsed':elapsed,'clock':x,'peer':y,'raids':forensic})
    for k in sorted(set(orig)|set(aa)|set(bb)):
        if not scoped(k):continue
        o,m,n=orig.get(k),aa.get(k),bb.get(k)
        if o==m==n:continue
        if k in RAID:
            assert o and m and n and m==n and elapsed>0,'missing/mismatched/zero tick raid drift'
            u,v,z=raid(src,k,orig),raid(A,k,aa),raid(B,k,bb)
            assert u['rest']==v['rest']==z['rest'] and v['tick']==z['tick']==u['tick']+elapsed,'unproven typed RaidManager clock'
            clocks[k]={'before':u,'probe':v,'passive':z,'elapsed':elapsed}
        elif protected(k):problems.append({'file':k,'classification':'protected bytes changed','before':o,'probe':m,'passive':n})
    ea,eb,e0=region_records(A,aa),region_records(B,bb),region_records(src,orig)
    assert ea==rec_a['anvil_extents'] and eb==rec_b['anvil_extents'] and e0==load(a.parent/f'origin-anvil-{layout}.json'),'closed Anvil extent witness changed'
    assert all(r['classification']!='HOLD_unverified_extent' for group in (e0,ea,eb) for r in group.values()),'unverified closed Anvil extent'
    # Every loaded target gets an independent typed witness even if its raw bytes happen to match.
    expected=dict(wa,history_nonce=h.splitlines()[2])
    # Source baseline and no-gameplay sibling are normalized by the same exact target rules as the probe;
    # the guide generation/digest witness is additionally compared directly below.
    f0,w0=content(src,orig,expected,mode,'source')
    fp,wp=content(B,bb,expected,mode,'passive')
    fa,w1=content(A,aa,expected,mode,'probe')
    assert w0['guide'][0]['stable']==wp['guide'][0]['stable'],'no-gameplay guide drift'
    if w1['guide']:assert wp['guide'][0]['stable']==w1['guide'][0]['stable'],'unexpected guide payload change'
    if wa['xyz']:assert w0['device'][0]['stable']==wp['device'][0]['stable']==w1['device'][0]['stable'],'unexpected device payload change'
    problems.extend(dict(q,comparison='origin_to_passive') for q in compare_typed(f0,fp))
    problems.extend(dict(q,comparison='passive_to_probe') for q in compare_typed(fp,fa))
    report={'phase':phase,'mode':mode,'layout':layout,'history':h,'elapsed':elapsed,'native_probe':x,'native_peer':y,
        'target':expected,'typed_targets':{'original':w0,'passive':wp,'probe':w1},'raid_proofs':clocks,'anvil_tail_proofs':{name:{k:v for k,v in d.items() if v['classification']=='proven_complete_payload_missing_final_padding_only'} for name,d in (('origin',e0),('probe',ea),('passive',eb))},'failures':problems,
        'raw_origin_to_probe':p.delta(orig,aa),'raw_origin_to_passive':p.delta(orig,bb)}
    dump(a/f'real-preservation-{phase}.json',report)
    assert not problems,'unclassified scoped legacy semantic/protected change'
    print('NEXUS42_REAL_MAINT_CLOSED_TYPED_PASS',layout,mode,phase,'no-gameplay peer exact outside witnessed target changes')
if __name__=='__main__':
 op=sys.argv[1];args=sys.argv[2:]
 if op in ('anchor','check-original'):
    src,out,layout=args;src=Path(src).resolve(strict=True);out=Path(out).resolve(strict=True);p.verified(src,layout)
    assert not src.is_relative_to(out) and not out.is_relative_to(src)
    with locks(src):
        v=p.inventory(src,OMIT)
        if op=='anchor':
            extents=region_records(src,v)
            dump(out/f'origin-{layout}.json',v);dump(out/f'origin-raids-{layout}.json',raid_records(src,v))
            dump(out/f'origin-anvil-{layout}.json',extents)
            assert all(r['classification']!='HOLD_unverified_extent' for r in extents.values()),'unverified historical closed Anvil origin; exact path/header retained; no probe launched'
        else:assert load(out/f'origin-{layout}.json')==v,'HISTORICAL SOURCE TRULY CHANGED; abort all modes'
 elif op=='record':
    src,d,layout,mode,side,phase=args;record(Path(src).resolve(),Path(d),layout,mode,side,phase)
 elif op=='goal':
    a,b,layout,mode,phase=args;goal(Path(a),Path(b),layout,mode,phase)
 elif op=='compare':
    src,a,b,layout,mode,phase=args;compare(Path(src).resolve(),Path(a),Path(b),layout,mode,phase)
 else:raise ValueError(op)
