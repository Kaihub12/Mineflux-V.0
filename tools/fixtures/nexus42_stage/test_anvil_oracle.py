"""Synthetic adversarial parser/oracle tests. No Minecraft or user saves."""
import gzip,struct,tempfile,zlib,uuid,json,shutil
from pathlib import Path
from anvil_oracle import snapshot_file,compare_file,decode,require
from legacy_hashes import ROOTS,inventory,compare,backup,CLOCK_CHAIN,clock_context,prove_raid
from anvil_oracle import RAID_PATHS
C=0

def check(b,msg):
    global C
    if not b:raise AssertionError(msg)
    C+=1

def u(s):b=s.encode() if isinstance(s,str) else s;return struct.pack('>H',len(b))+b
def I(x):return (3,struct.pack('>i',x))
def L(x):return (4,struct.pack('>q',x))
def B(x):return (1,struct.pack('>b',x))
def S(x):return (8,x.encode())
def IA(raw):return (11,raw)
def LA(raw):return (12,raw)
def COMP(**x):return(10,{k.encode():v for k,v in x.items()})
def LIST(t,*v):return(9,(t,list(v)))
def enc(n):
    t,v=n
    if t==10:return b''.join(bytes([a[0]])+u(k)+enc(a) for k,a in v.items())+b'\0'
    if t==9:return bytes([v[0]])+struct.pack('>i',len(v[1]))+b''.join(enc(a) for a in v[1])
    if t==8:return u(v)
    if t in (7,11,12):return struct.pack('>i',len(v)//{7:1,11:4,12:8}[t])+v
    return v

def nbt(n):return b'\x0a\x00\x00'+enc(n)
U=uuid.UUID('a0000000-1111-2222-3333-444444444444').bytes
N=uuid.UUID('b0000000-1111-2222-3333-444444444444').bytes

def terrain(time=40, block='minecraft:diamond_block', swap=False, count=7,inhabited=0,biome='minecraft:the_void', unknown='keep'):
    names=['minecraft:stone',block];indices=[1]+[0]*4095
    if swap:names.reverse();indices=[1-i for i in indices]
    raw=bytearray()
    for i in range(0,4096,16):raw+=struct.pack('>Q',sum(indices[i+j]<<(4*j) for j in range(16)))
    section=COMP(Y=B(4),block_states=COMP(palette=LIST(10,*[COMP(Name=S(x)) for x in names]),data=LA(bytes(raw))),biomes=COMP(palette=LIST(8,S(biome))))
    chest=COMP(id=S('minecraft:chest'),x=I(1),y=I(64),z=I(0),Items=LIST(10,COMP(Slot=B(0),id=S('minecraft:diamond'),count=I(count))),NeoForgeData=COMP(qa_legacy42_opaque=IA(N)))
    return nbt(COMP(DataVersion=I(3955),xPos=I(0),zPos=I(0),LastUpdate=L(time),InhabitedTime=L(inhabited),Status=S('minecraft:full'),sections=LIST(10,section),block_entities=LIST(10,chest),Unknown=S(unknown)))

def entity(tags=('mineflux_anchor_npc_0','keep'),custom='data',uid=U):
    return nbt(COMP(DataVersion=I(3955),Position=IA(struct.pack('>ii',0,0)),Entities=LIST(10,COMP(UUID=IA(uid),id=S('minecraft:armor_stand'),Tags=LIST(8,*[S(t) for t in tags]),NeoForgeData=COMP(q=S(custom),qa_legacy42_opaque=IA(N))))))

def mca(p,raw,clock=1,comp=2,level=9,slot=0):
    payload=zlib.compress(raw,level) if comp==2 else gzip.compress(raw,mtime=0) if comp==1 else raw
    body=struct.pack('>I',len(payload)+1)+bytes([comp])+payload;ns=(len(body)+4095)//4096
    head=bytearray(8192);head[slot*4:slot*4+4]=struct.pack('>I',512+ns);head[4096+slot*4:4100+slot*4]=struct.pack('>I',clock)
    p.write_bytes(head+body+b'\0'*(ns*4096-len(body)))

def fails(fn,msg):
    try:fn()
    except ValueError:check(True,msg)
    else:raise AssertionError(msg)

with tempfile.TemporaryDirectory() as d:
    p=Path(d)/'r.0.0.mca';rel='dimensions/mineflux/hub/region/r.0.0.mca';erel='dimensions/mineflux/hub/entities/r.0.0.mca';mca(p,terrain())
    old=snapshot_file(p,rel)
    mca(p,terrain(),clock=2,comp=1);new=snapshot_file(p,rel);check(compare_file(old,new)[0]=='serialization_only','header/compression only')
    mca(p,terrain(swap=True));check(compare_file(old,snapshot_file(p,rel))[0]=='serialization_only','palette reordering exact actual cells')
    mca(p,terrain(time=41));check(compare_file(old,snapshot_file(p,rel))[0]=='serialization_or_LastUpdate_only','bounded monotonic LastUpdate only')
    for desc,t in [('block',terrain(block='minecraft:gold_block')),('chest',terrain(count=8)),('inhabited',terrain(inhabited=1)),('biome',terrain(biome='minecraft:plains')),('unknown NBT',terrain(unknown='lost')),('time backwards',terrain(time=39)),('time unbounded',terrain(time=500041))]:
        mca(p,t);check(compare_file(old,snapshot_file(p,rel))[0]=='semantic_change',desc+' change rejected')
    p.write_bytes(bytes(8192));check(compare_file(old,snapshot_file(p,rel))[0]=='semantic_change','chunk removal rejected')
    mca(p,terrain(),slot=1);fails(lambda:snapshot_file(p,rel),'chunk coordinate substitution rejected')
    mca(p,terrain(),comp=3);check(compare_file(old,snapshot_file(p,rel))[0]=='serialization_only','raw equivalent compression')
    mca(p,terrain(),comp=4);fails(lambda:snapshot_file(p,rel),'LZ4 unsupported fails closed')
    mca(p,entity());a=snapshot_file(p,erel);mca(p,entity(tags=('keep','mineflux_anchor_npc_0')),clock=2)
    check(compare_file(a,snapshot_file(p,erel))[0]=='serialization_only','unordered entity tags, same UUID/data')
    for desc,b in [('entity tag',entity(tags=('other',))),('entity unknown',entity(custom='mutated')),('entity UUID',entity(uid=N))]:
        mca(p,b);check(compare_file(a,snapshot_file(p,erel))[0]=='semantic_change',desc+' change rejected')
    q=Path(d)/'mineflux_hidden_nexus.dat';raw=nbt(COMP(data=COMP(claims=COMP(a=I(1)))));q.write_bytes(gzip.compress(raw,mtime=0));oldp=snapshot_file(q,'dimensions/mineflux/hub/data/mineflux_hidden_nexus.dat');q.write_bytes(gzip.compress(raw,mtime=1));newp=snapshot_file(q,'dimensions/mineflux/hub/data/mineflux_hidden_nexus.dat');check(compare_file(oldp,newp)[0]=='protected_byte_change','claims raw bytes strict even semantic equal')
    q=Path(d)/'qa.dat';q.write_bytes(gzip.compress(raw,mtime=0));oldp=snapshot_file(q,'playerdata/mineflux/qa.dat');q.write_bytes(gzip.compress(raw,mtime=1));check(compare_file(oldp,snapshot_file(q,'playerdata/mineflux/qa.dat'))[0]=='protected_byte_change','player profile raw strict')
    q=Path(d)/'raids.dat';q.write_bytes(gzip.compress(nbt(COMP(data=COMP(Tick=I(0)))),mtime=0));oldp=snapshot_file(q,'dimensions/mineflux/hub/data/raids.dat');q.write_bytes(gzip.compress(nbt(COMP(data=COMP(Tick=I(1)))),mtime=1));check(compare_file(oldp,snapshot_file(q,'dimensions/mineflux/hub/data/raids.dat'))[0]=='semantic_change','unknown saveddata tick not blanket allowed')
    fails(lambda:decode(raw+b'\0'),'trailing NBT invalid')

with tempfile.TemporaryDirectory() as d:
    root=Path(d);w=root/'world';rel='dimensions/mineflux/mines/entities/r.-1.0.mca';stub=w/rel
    for name in ROOTS:(w/name).mkdir(parents=True)
    stub.parent.mkdir();stub.write_bytes(b'')
    # Enough ordinary members for the real inventory guard; no real saves.
    for i in range(10):(w/ROOTS[2]/f'{i}.bin').write_bytes(bytes([i]))
    (w/ROOTS[0]/'mineflux_hidden_nexus.dat').write_bytes(nbt(COMP()))
    orig=inventory(w,True);empty=orig[rel]
    check(empty['kind']=='entities' and empty['chunks']=={} and empty['size']==0 and
          empty['sha256']=='e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855','raw identity of zero-byte stage seed')
    check(compare_file(empty,snapshot_file(stub,rel))[0]=='byte_exact','unchanged placeholder')
    (root/'stage-legacy-oracle-v2.json').write_text(json.dumps({'format':2,'files':orig}))
    consent=str(uuid.uuid4());copy=root/'.mineflux-nexus42-backups'/('world-'+consent)
    shutil.copytree(w,copy);backup(root,w,consent,'backup')
    (copy/rel).write_bytes(bytes(8192));fails(lambda:backup(root,w,consent,'verify-backup'),'physical backup must keep original zero bytes')
    stub.write_bytes(bytes(8192));head=snapshot_file(stub,rel);compare(root,w,'allocated')
    check(compare_file(empty,head)[0]=='serialization_only','only canonical empty header initialization')
    check(compare_file(head,empty)[0]=='semantic_change','truncating an allocated empty header not exempt')
    for data in (bytes(8192)+b'x',bytes(8191)+b'x',bytes(12288)):
        stub.write_bytes(data);check(compare_file(empty,snapshot_file(stub,rel))[0]=='semantic_change','noncanonical empty padding/metadata not exempt')
    for n in (1,4095,4096,8191):
        stub.write_bytes(bytes(n));fails(lambda:snapshot_file(stub,rel),'nonzero truncated header rejected')
    stub.write_bytes(bytes(8191));fails(lambda:compare(root,w,'short'),'malformed snapshots fail actual comparison')
    stub.unlink();fails(lambda:compare(root,w,'missing'),'placeholder path removal is not equality')
    other=stub.with_name('r.0.0.mca');other.write_bytes(b'');fails(lambda:compare(root,w,'renamed'),'zero-byte path substitution rejected')
    stub.write_bytes(b'');fails(lambda:compare(root,w,'added'),'additional zero-byte path rejected')
    for kind,raw in [('region',terrain()),('entities',entity())]:
        path=root/'r.0.0.mca';r=f'dimensions/mineflux/mines/{kind}/{path.name}'
        path.write_bytes(b'');z=snapshot_file(path,r);mca(path,raw);live=snapshot_file(path,r)
        check(compare_file(z,live)[0]=='semantic_change' and compare_file(live,z)[0]=='semantic_change',kind+' real slot addition/removal rejected')
    bad=stub.with_name('r.bad.0.mca');bad.write_bytes(b'');fails(lambda:snapshot_file(bad,rel),'empty file cannot bypass region coordinate parsing')
# End-to-end reporter and physical backup test using independent cloned saves.
def raidraw(t,typ=I,rid=3,items=(),element=0,version=3955,extra=False):
    data=COMP(Tick=typ(t),Raids=LIST(element,*items),NextAvailableID=I(rid))
    if extra:data[1][b'Other']=S('do not normalize')
    return nbt(COMP(DataVersion=I(version),data=data))
with tempfile.TemporaryDirectory() as d:
    base=Path(d);w=base/'world';nonce=str(uuid.uuid4());paths=sorted(RAID_PATHS)
    for name in ROOTS:(w/name).mkdir(parents=True)
    for i in range(10):(w/ROOTS[2]/f'{i}.bin').write_bytes(bytes([i]))
    (w/ROOTS[0]/'mineflux_hidden_nexus.dat').write_bytes(nbt(COMP()))
    sector=w/ROOTS[1]/'region'/'r.0.0.mca';sector.parent.mkdir();sector.write_bytes(b'')
    starts=dict(zip(paths,[41,95]))
    def writeclock(world,plus):
        for path in paths:
            f=world/path;f.parent.mkdir(parents=True,exist_ok=True);f.write_bytes(gzip.compress(raidraw(starts[path]+plus),mtime=0))
    writeclock(w,0);orig=inventory(w,True)
    def fixture(label):
        p=base/('nexus42-stage-'+label)/'nexus42-stage-world';p.mkdir(parents=True);shutil.copytree(w,p/'world')
        (p/'stage-legacy-oracle-v2.json').write_text(json.dumps({'format':2,'files':orig}));(p/'stage.guard').write_text(nonce+'\n')
        return p
    def markers(p,ph,t):
        (p/('STAGE-'+ph)).write_text(f'NEXUS42_STAGE_OK phase={ph} nonce={nonce}\n');(p/('STAGE-TICKS-'+ph)).write_text(str(t))
    def report(p,ph,control=None):
        f=p/f'stage-legacy-diff-{ph}.json';f.unlink(missing_ok=True)
        compare(p,p/'world',ph,control);return json.loads(f.read_text())
    ctl=fixture('control-real');main=fixture('candidate');cr=ctl/'stage-legacy-diff-control.json'
    for p,phase in [(ctl,'control'),(main,'denied')]:markers(p,phase,2);writeclock(p/'world',2)
    c=report(ctl,'control');check(set(c['raid_clocks'])==set(paths) and not c['failures'],'both real-shaped literal paths require independent proof')
    fails(lambda:report(main,'denied'),'denial never calibrates itself')
    other=fixture('control-wrong');othercr=other/cr.name
    othercr.write_text(json.dumps(dict(c,clock_nonce=str(uuid.uuid4()))));fails(lambda:report(main,'denied',othercr),'control file from another run rejected')
    othercr.write_text(json.dumps(dict(c,failures=['other protected path'])));fails(lambda:report(main,'denied',othercr),'failing control not authoritative')
    othercr.write_text(json.dumps(dict(c,raid_clocks={paths[0]:c['raid_clocks'][paths[0]]})));fails(lambda:report(main,'denied',othercr),'missing exact path proof rejected')
    for prop,bad in [('sha256_after','0'*64),('sha256_before','0'*64),('elapsed',3),('start',12),('rest','x')]:
        cd=json.loads(cr.read_text());cd['raid_clocks'][paths[0]][prop]=bad;othercr.write_text(json.dumps(cd));fails(lambda:report(main,'denied',othercr),'control mismatch '+prop)
    # A changed clock without a well-typed, inert vanilla schema cannot pass, even if
    # copied verbatim into both arms. Identical backups must still be byte-identical.
    f=ctl/'world'/paths[0]
    for desc,raw in [('reversed',raidraw(starts[paths[0]]-2)),('stalled',raidraw(starts[paths[0]])),('too fast',raidraw(starts[paths[0]]+3)),
        ('wrong type',raidraw(43,typ=L)),('ID changed',raidraw(43,rid=4)),('active raids',raidraw(43,element=10,items=(COMP(Id=I(4)),))),
        ('wrong empty element',raidraw(43,element=8)),('changed empty element',raidraw(43,element=10)),('wrong version',raidraw(43,version=3954)),('extension',raidraw(43,extra=True))]:
        f.write_bytes(gzip.compress(raw,mtime=0));fails(lambda:report(ctl,'control'),'clock gate rejects '+desc)
    writeclock(ctl/'world',2);c=report(ctl,'control')
    denied=report(main,'denied',cr);check(all(x['matched_control'] for x in denied['raid_clocks'].values()),'matching independent control and denied before/after bytes')
    # Later branch paths cannot borrow ticks from foreign/tampered clones.
    ts={'denied':2,'tampered':3,'partial':40,'resume':74,'foreign':11,'reopen':4}
    for ph in ('partial','foreign','tampered','resume','reopen'):
        markers(main,ph,ts[ph]);elapsed=sum(ts[k] for k in CLOCK_CHAIN[ph]);writeclock(main/'world',elapsed)
        r=report(main,ph);check(all(x['elapsed']==elapsed for x in r['raid_clocks'].values()),'only actual ancestors counted for '+ph)
    markers(main,'reopen',100001);fails(lambda:report(main,'reopen'),'excess runtime evidence rejected')
    markers(main,'reopen',4);(main/'STAGE-resume').write_text('wrong JVM');fails(lambda:report(main,'reopen'),'phase UUID must belong to this world')
    # A replay with lost prior clock state is not byte-exact success.
    markers(main,'resume',ts['resume']);writeclock(main/'world',0);fails(lambda:report(main,'reopen'),'reset to seed rejected even when raw bytes match')
    fake='dimensions/mineflux/hub/data/not_raids.dat';fp=base/'not_raids.dat';fp.write_bytes(raidraw(41));old=snapshot_file(fp,fake);fp.write_bytes(raidraw(43));new=snapshot_file(fp,fake)
    check(not old.get('idle_raid') and compare_file(old,new)[0]=='semantic_change','no path wildcard')
    consent=str(uuid.uuid4());copy=main/'.mineflux-nexus42-backups'/('world-'+consent);shutil.copytree(main/'world',copy);backup(main,main/'world',consent,'backup')
    writeclock(copy,2);fails(lambda:backup(main,main/'world',consent,'verify-backup'),'even proven clock-only delta rejected for physical backup')
print('NEXUS42_ANVIL_ORACLE_SYNTHETIC_PASS',C,'assertions; actual CI files still required')
