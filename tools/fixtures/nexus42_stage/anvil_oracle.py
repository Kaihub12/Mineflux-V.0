"""Strict independent NBT/Anvil semantic comparison, no Minecraft or third-party libs.
Only decoded serialization equivalence and monotonic terrain LastUpdate are accepted.
Unknown tags are preserved by typed digest; unsupported/invalid storage fails closed.
"""
import hashlib, json, struct, zlib, uuid
from pathlib import Path

MAX_NBT = 32 * 1024 * 1024
MAX_FILE = 128 * 1024 * 1024
MAX_TICK_ADVANCE = 500_000  # phase fixture <= 100000 server ticks; across 5 stage JVMs
MAX_NODES = 2_000_000

def require(ok, msg):
    if not ok: raise ValueError(msg)

def sha(b): return hashlib.sha256(b).hexdigest()
def jsha(o): return sha(json.dumps(o, sort_keys=True, separators=(',', ':'), ensure_ascii=True).encode())
def lname(b): return b.decode('utf-8', 'backslashreplace')
def iv(n):
    require(n[0] in (1,2,3,4), 'integer field type')
    return int.from_bytes(n[1], 'big', signed=True)

def compound(n):
    require(n[0] == 10, 'expected compound'); return n[1]
def lst(n, typ=None):
    require(n[0] == 9 and (typ is None or n[1][0] == typ or not n[1][1]), 'expected list element type'); return n[1][1]
def field(c, key, typ=None):
    n=c[key];require(typ is None or n[0]==typ,'unexpected NBT field type: '+lname(key));return n

class Reader:
    def __init__(self, data): self.data=memoryview(data);self.p=0;self.nodes=0
    def get(self,n):
        require(0<=n<=MAX_NBT and self.p+n<=len(self.data),'truncated/excess NBT');r=bytes(self.data[self.p:self.p+n]);self.p+=n;return r
    def u8(self):return self.get(1)[0]
    def i32(self):return int.from_bytes(self.get(4),'big',signed=True)
    def utf(self): return self.get(int.from_bytes(self.get(2),'big')) # preserve Java modified UTF-8 bytes exactly
    def node(self,t,d=0):
        self.nodes+=1;require(d<=96 and self.nodes<=MAX_NODES,'NBT budget')
        if 1<=t<=6:return (t,self.get({1:1,2:2,3:4,4:8,5:4,6:8}[t]))
        if t in (7,11,12):return (t,self.get(self.i32()*{7:1,11:4,12:8}[t]))
        if t==8:return (t,self.utf())
        if t==9:
            et=self.u8();n=self.i32();require(0<=n<=MAX_NODES and (1<=et<=12 or et==0 and n==0),'invalid list');return(t,(et,[self.node(et,d+1) for _ in range(n)]))
        if t==10:
            out={}
            while (et:=self.u8())!=0:
                key=self.utf();require(key not in out,'duplicate NBT compound key');out[key]=self.node(et,d+1)
            return(t,out)
        raise ValueError('unsupported NBT type '+str(t))

def decode(data):
    require(len(data)<=MAX_NBT,'NBT size budget');r=Reader(data);require(r.u8()==10,'root NBT not compound');name=r.utf();node=r.node(10);require(r.p==len(data),'trailing NBT bytes');return name,node

def inflate(data, comp):
    if comp==3:
        require(len(data)<=MAX_NBT,'raw NBT budget');return data
    require(comp in (1,2),'unsupported/external/LZ4 region compression '+str(comp))
    z=zlib.decompressobj(31 if comp==1 else 15);out=z.decompress(data,MAX_NBT+1)
    require(len(out)<=MAX_NBT and z.eof and not z.unused_data and not z.unconsumed_tail,'truncated/concatenated/oversized compressed NBT');return out

def digest(n):
    t,v=n;h=hashlib.sha256(bytes((t,)))
    if t==10:
        for k,x in sorted(v.items()):h.update(struct.pack('>I',len(k)));h.update(k);h.update(bytes.fromhex(digest(x)))
    elif t==9:
        et,a=v;h.update(bytes((et,)));h.update(struct.pack('>I',len(a)))
        for x in a:h.update(bytes.fromhex(digest(x)))
    else:h.update(struct.pack('>I',len(v)));h.update(v)
    return h.hexdigest()

def fields(c, exclude=()):
    out={}
    for k,v in sorted(c.items()):
        if k in exclude:continue
        name=lname(k);require(name not in out,'ambiguous decoded NBT tag name');out[name]=digest(v)
    return out

def read_dat(p):
    require(p.stat().st_size<=MAX_FILE,'dat size budget');b=p.read_bytes()
    n=decode(inflate(b,1 if b.startswith(b'\x1f\x8b') else 3));return n

def palette_cells(tag, size, minbits, palette_type):
    c=compound(tag);pal=lst(field(c,b'palette',9),palette_type);require(0<len(pal)<=size,'palette length')
    require(all(x[0]==palette_type for x in pal),'palette type')
    hashes=[bytes.fromhex(digest(x)) for x in pal];n=len(pal);bits=max(minbits,(n-1).bit_length());per=64//bits
    data=field(c,b'data',12)[1] if b'data' in c else b''
    if n==1:require(not data,'unexpected storage for singleton');idx=[0]*size
    else:
        require(len(data)==8*((size+per-1)//per),'unexpected padded palette storage length')
        arr=struct.unpack('>'+('Q'*(len(data)//8)),data);mask=(1<<bits)-1
        idx=[(arr[i//per]>>((i%per)*bits))&mask for i in range(size)];require(max(idx)<n,'palette index outside table')
    h=hashlib.sha256()
    for i in idx:h.update(hashes[i])
    return {'cells':size,'sha256':h.hexdigest(),'other':fields(c,(b'palette',b'data'))},pal,idx

def position(c):return tuple(iv(field(c,k,3)) for k in (b'x',b'y',b'z'))
def entity_uuid(c):
    raw=field(c,b'UUID',11)[1];require(len(raw)==16,'entity UUID shape');return str(uuid.UUID(bytes=raw))
def nested_nonce(n):
    if n[0]==10:
        c=n[1]
        own=[str(uuid.UUID(bytes=x[1])) for k,x in c.items() if k==b'qa_legacy42_opaque' and x[0]==11 and len(x[1])==16]
        return own+[v for x in c.values() for v in nested_nonce(x)]
    if n[0]==9:return [v for x in n[1][1] for v in nested_nonce(x)]
    return []

def entity_map(n):
    out={};details={}
    for e in lst(n,10):
        c=compound(e);u=entity_uuid(c);require(u not in out,'duplicate entity UUID '+u)
        tags=[];canon=dict(c)
        if b'Tags' in c:
            raw=[x[1] for x in lst(c[b'Tags'],8)];require(len(set(raw))==len(raw),'duplicate entity tag')
            tags=sorted(lname(x) for x in raw);canon[b'Tags']=(9,(8,[(8,x) for x in sorted(raw)]))
        out[u]=digest((10,canon));details[u]={'tags':tags,'nonce':nested_nonce(e)}
    return out,details

def be_map(n):
    out={};details={}
    for e in lst(n,10):
        c=compound(e);p=','.join(map(str,position(c)));require(p not in out,'duplicate block entity '+p)
        out[p]=digest(e);d={'id':lname(c.get(b'id',(8,b''))[1]),'nonce':nested_nonce(e),'items':[]}
        if b'Items' in c:
            for item in lst(c[b'Items'],10):
                a=compound(item);d['items'].append({'id':lname(a.get(b'id',(8,b''))[1]),'count':iv(a.get(b'count',a.get(b'Count',(3,b'\0\0\0\0'))))})
        details[p]=d
    return out,details

# Explicit known physical witness blocks; full chunk cells are independently hashed as well.
WITNESS_POSITIONS={'hub':{(0,64,0):'minecraft:emerald_block',(36,63,-9):'minecraft:lapis_block'},'mines':{(-500,100,-500):'minecraft:gold_block'}}

def terrain(c,cx,cz,dimension):
    require(iv(field(c,b'xPos',3))==cx and iv(field(c,b'zPos',3))==cz,'terrain chunk/slot coordinate mismatch')
    update=iv(field(c,b'LastUpdate',4)) if b'LastUpdate'in c else None
    sem={'fields':fields(c,(b'LastUpdate',b'sections',b'block_entities')),'sections':{},'block_entities':{}}
    details={'witness_blocks':{},'block_entities':{}}
    for sn in lst(field(c,b'sections',9),10):
        s=compound(sn);y=iv(field(s,b'Y',1));key=str(y);require(key not in sem['sections'],'duplicate section Y')
        v={'fields':fields(s,(b'block_states',b'biomes'))}
        if b'block_states' in s:
            v['blocks'],pal,idx=palette_cells(s[b'block_states'],4096,4,10)
            for p in WITNESS_POSITIONS.get(dimension,{}):
                x,yy,z=p
                if x//16==cx and z//16==cz and yy//16==y:
                    st=compound(pal[idx[(yy&15)*256+(z&15)*16+(x&15)]]);details['witness_blocks'][','.join(map(str,p))]=lname(field(st,b'Name',8)[1])
        if b'biomes' in s:v['biomes']=palette_cells(s[b'biomes'],64,1,8)[0]
        sem['sections'][key]=v
    if b'block_entities' in c:sem['block_entities'],details['block_entities']=be_map(c[b'block_entities'])
    sem['block_entities_present']=b'block_entities' in c
    return sem,details,update

def decode_chunk(b,comp,cx,cz,kind,dimension):
    name,n=decode(inflate(b,comp));c=compound(n);detail={};last=None
    if kind=='region':sem,detail,last=terrain(c,cx,cz,dimension)
    elif kind=='entities':
        pos=field(c,b'Position',11)[1];require(len(pos)==8 and struct.unpack('>ii',pos)==(cx,cz),'entity chunk Position mismatch')
        arr,detail=entity_map(field(c,b'Entities',9));sem={'fields':fields(c,(b'Entities',)),'entities':arr}
    else:sem={'fields':fields(c)} # POI and any other supported region kind: preserve every field
    sem['rootName']=name.hex();return {'sem':sem,'semantic_sha256':jsha(sem),'last_update':last,'payload_sha256':sha(b),'details':detail}

def region(p,kind,dimension):
    require(p.stat().st_size<=MAX_FILE,'region file exceeds bounded fixture limit');b=p.read_bytes()
    rx,rz=map(int,p.name[2:-4].split('.'));chunks={};occupied=set()
    # The closed vanilla seed leaves named, zero-byte region files. They are
    # present paths with zero slots, not missing files or partial headers.
    if not b:
        require(p.name==f'r.{rx}.{rz}.mca','invalid empty Anvil region filename')
        return chunks
    require(len(b)>=8192,'short Anvil header')
    for slot in range(1024):
        pos=int.from_bytes(b[4*slot:4*slot+4],'big');off,count=pos>>8,pos&255
        if pos==0:continue
        require(off>=2 and count>0 and (off+count)*4096<=len(b),'invalid Anvil location/extent')
        sectors=set(range(off,off+count));require(not occupied&sectors,'overlapping Anvil sectors');occupied|=sectors
        start=off*4096;size=int.from_bytes(b[start:start+4],'big');require(2<=size<=count*4096-4,'invalid Anvil payload size')
        comp=b[start+4];require(not(comp&128),'external Anvil storage unsupported')
        x,z=rx*32+(slot&31),rz*32+(slot>>5);key=f'{x},{z}'
        rec=decode_chunk(b[start+5:start+4+size],comp,x,z,kind,dimension)
        rec['compression']=comp;rec['header_timestamp']=int.from_bytes(b[4096+4*slot:4100+4*slot],'big');chunks[key]=rec
    return chunks

def file_raw(p):
    with p.open('rb') as f:return {'sha256':hashlib.file_digest(f,'sha256').hexdigest(),'size':p.stat().st_size}

RAID_PATHS=frozenset(('dimensions/mineflux/hub/data/raids.dat','dimensions/mineflux/mines/data/raids.dat'))

def idle_raid_witness(name,c):
    # Only the exact 1.21.1 empty-raid schema is eligible; unknown data is
    # still handled by the original strict typed whole-file comparison.
    if name or set(c)!={b'DataVersion',b'data'} or c[b'DataVersion'][0]!=3 or iv(c[b'DataVersion'])!=3955 or c[b'data'][0]!=10:return None
    d=compound(c[b'data'])
    if set(d)!={b'Tick',b'NextAvailableID',b'Raids'} or d[b'Tick'][0]!=3 or d[b'NextAvailableID'][0]!=3 or iv(d[b'NextAvailableID'])<0:return None
    raids=d[b'Raids']
    if raids[0]!=9 or raids[1][0] not in (0,10) or raids[1][1]:return None
    # Typed digest retains empty-list element type, counter ID, and DataVersion;
    # there are no other bytes semantically except the one validated Tick.
    stable=dict(c);stable[b'data']=(10,{k:v for k,v in d.items() if k!=b'Tick'})
    return {'tick':iv(d[b'Tick']),'rest':digest((10,stable))}

def snapshot_file(p,rel):
    o=file_raw(p);parts=rel.split('/');o['kind']='opaque';o['protected']=rel.startswith('playerdata/mineflux/') or p.name.startswith('mineflux_') and p.suffix=='.dat'
    if p.suffix=='.mca':
        require(p.name.startswith('r.') and parts[-2] in ('region','entities','poi'),'unexpected region pathname');o['kind']=parts[-2];o['chunks']=region(p,parts[-2],parts[2]);
    elif p.suffix=='.dat':
        name,n=read_dat(p);c=compound(n);o.update(kind='dat',semantic_sha256=digest(n),root_name=name.hex(),fields=fields(c),data_fields=fields(compound(c[b'data'])) if b'data' in c and c[b'data'][0]==10 else {})
        if rel in RAID_PATHS:o['idle_raid']=idle_raid_witness(name,c)
    return o

def map_delta(a,b,limit=24):
    return [k for k in sorted(set(a)|set(b)) if a.get(k)!=b.get(k)][:limit]

def compare_file(before,after):
    if before['sha256']==after['sha256']:return 'byte_exact',[]
    if before['kind']!=after['kind']:return 'kind_changed',[before['kind'],after['kind']]
    if before['protected']:return 'protected_byte_change',[{'semantic_equal':before.get('semantic_sha256')==after.get('semantic_sha256'),'fields':map_delta(before.get('fields',{}),after.get('fields',{})),'data_fields':map_delta(before.get('data_fields',{}),after.get('data_fields',{}))}]
    if before['kind']=='dat':
        if before['semantic_sha256']==after['semantic_sha256'] and before['root_name']==after['root_name']:return 'serialization_only',[]
        return 'semantic_change',[{'fields':map_delta(before['fields'],after['fields']),'data_fields':map_delta(before['data_fields'],after['data_fields'])}]
    if 'chunks' not in before:return 'opaque_byte_change',[]
    old,new=before['chunks'],after['chunks'];d=[];metadata=[];bad=False
    if not old and not new and (before['size']==0 or after['size']==0):
        # Differing bytes at the *same existing path*: only fresh allocation
        # of the canonical empty location+timestamp header may equal a stub.
        # A truncated former file, nonzero debris or extra sectors may not.
        if before['size']==0 and after['size']==8192 and after['sha256']==sha(bytes(8192)):
            return 'serialization_only',[{'empty_header_initialized':True}]
        return 'semantic_change',[{'unexpected_empty_region_representation':True}]
    if set(old)!=set(new):bad=True;d.append({'added_chunks':sorted(set(new)-set(old))[:32],'removed_chunks':sorted(set(old)-set(new))[:32]})
    for key in sorted(set(old)&set(new)):
        a,b=old[key],new[key]
        if a['semantic_sha256']!=b['semantic_sha256']:
            bad=True;keys=map_delta(a['sem'],b['sem']);event={'chunk':key,'changed_top':keys,'fields':map_delta(a['sem'].get('fields',{}),b['sem'].get('fields',{}))}
            for group in ('sections','block_entities','entities'):
                if group in keys:
                    aa,bb=a['sem'].get(group,{}),b['sem'].get(group,{});changed=map_delta(aa,bb);event[group]=changed
                    if group=='sections':event['section_fields']={q:map_delta(aa.get(q,{}),bb.get(q,{})) for q in changed[:12]}
            if len(d)<64:d.append(event)
        av,bv=a['last_update'],b['last_update']
        if av!=bv:
            ok=before['kind']=='region' and type(av) is int and type(bv) is int and 0<=av<=bv and bv-av<=MAX_TICK_ADVANCE
            if not ok:bad=True
            entry={'chunk':key,'LastUpdate_before':av,'LastUpdate_after':bv,'allowed':ok}
            if len(metadata)<64:metadata.append(entry)
        if a['payload_sha256']!=b['payload_sha256'] and a['semantic_sha256']==b['semantic_sha256'] and av==bv and len(metadata)<64:
            metadata.append({'chunk':key,'compression_before':a['compression'],'compression_after':b['compression'],'decoded_semantics_exact':True})
    if bad:return 'semantic_change',(d+metadata)[:128]
    if any('LastUpdate_before'in x for x in metadata):return 'serialization_or_LastUpdate_only',metadata
    return 'serialization_only',metadata
