"""Isolated diagnostic evidence. Never authorizes a change or normalizes game state."""
import json,struct
WATCH={(-7,-2),(-8,-2),(-5,2),(-20,-14),(0,0),(2,-1)}
CAP_NODES=65536
CAP_BYTES=4*1024*1024
def _name(k):
    try:
        s=k.decode('ascii')
        if s and all(x.isalnum() or x in '_-:.' for x in s): return s
    except UnicodeError: pass
    return '@hex:'+k.hex()
def typed(n):
    """Lossless typed view including compound key bytes, ordered lists, signed zeros and NaNs."""
    nodes=[0];size=[0]
    def walk(q):
        t,v=q;nodes[0]+=1
        if nodes[0]>CAP_NODES:raise ValueError('forensic node cap; evidence incomplete, HOLD')
        if t==10:size[0]+=sum(len(k) for k in v)
        if size[0]>CAP_BYTES:raise ValueError('forensic key cap; evidence incomplete HOLD')
        if t==10: return {'type':10,'fields':{_name(k):walk(x) for k,x in sorted(v.items())}}
        if t==9: return {'type':9,'element_type':v[0],'items':[walk(x) for x in v[1]]}
        size[0]+=len(v)
        if size[0]>CAP_BYTES:raise ValueError('forensic byte cap; evidence incomplete, HOLD')
        d={'type':t,'bytes':v.hex()}
        if 1<=t<=4:d['value']=int.from_bytes(v,'big',signed=True)
        elif t in (5,6):d['value']=repr(struct.unpack('>f' if t==5 else '>d',v)[0])
        elif t==8:d['display']=v.decode('utf-8','backslashreplace')
        return d
    return walk(n)
def changes(a,b,path=''):
    """Per-path actual/expected; never treats a missing value like JSON null."""
    if type(a)!=type(b):return [[path,{'value':a},{'value':b}]]
    if isinstance(a,dict):
        out=[]
        for k in sorted(set(a)|set(b)):
            p=path+'/'+k.replace('~','~0').replace('/','~1')
            if k not in a:out.append([p,{'missing':True},{'value':b[k]}])
            elif k not in b:out.append([p,{'value':a[k]},{'missing':True}])
            else:out.extend(changes(a[k],b[k],p))
        return out
    if isinstance(a,list):
        out=[]
        for i in range(max(len(a),len(b))):
            p=path+'/'+str(i)
            if i>=len(a):out.append([p,{'missing':True},{'value':b[i]}])
            elif i>=len(b):out.append([p,{'value':a[i]},{'missing':True}])
            else:out.extend(changes(a[i],b[i],p))
        return out
    return [] if a==b else [[path,{'value':a},{'value':b}]]
def terrain_fields(c):
    use=(b'block_ticks',b'fluid_ticks',b'Status',b'LastUpdate',b'InhabitedTime')
    return {_name(k):typed(c[k]) for k in use if k in c}
def region_diff(a,b):
    """Exhaustive semantic/LastUpdate digest diff; separately keep complete raw guide & watched tick fields."""
    out={}
    for file in sorted(set(a)|set(b)):
        A=a.get(file,{});B=b.get(file,{})
        if A.get('sha256')==B.get('sha256'):continue
        if not A or not B:out[file]={'exists':[bool(A),bool(B)]};continue
        if 'chunks' not in A or 'chunks' not in B:
            e={k:[A.get(k),B.get(k)] for k in ('kind','semantic_sha256','fields','data_fields','protected') if A.get(k)!=B.get(k)}
            if e:out[file]=e
            continue
        aa=A['chunks'];bb=B['chunks'];cs={}
        for p in sorted(set(aa)|set(bb)):
            x=aa.get(p);y=bb.get(p)
            if x is None or y is None:
                cs[p]={'exists':[x is not None,y is not None],'semantic_sha256':[q['semantic_sha256'] if q is not None else None for q in (x,y)]};continue
            c={}
            if x['semantic_sha256']!=y['semantic_sha256']:c['semantic']=changes(x['sem'],y['sem'])
            if x['last_update']!=y['last_update']:c['LastUpdate']=[x['last_update'],y['last_update']]
            if c:cs[p]=c
        if cs:out[file]=cs
    return out
def report(f0,fp,fa,w0,wp,wa,env):
    peers={'source':w0,'passive':wp,'probe':wa};out={'scope':'disposable focused diagnostic only; no acceptance authority','identity':env,'witnesses':peers,'comparisons':{}}
    for name,x,y,wx,wy in [('source_to_passive',f0,fp,w0,wp),('passive_to_probe',fp,fa,wp,wa)]:
        out['comparisons'][name]={'guide_and_queue_paths':changes({k:v for k,v in wx.items() if k!='records'},{k:v for k,v in wy.items() if k!='records'}),'regions':region_diff(x,y)}
    return out
def capture(raw,key,file_sha,cx,cz,comp,payload):
    """Only called inside the pinned structural parser on this same verified region snapshot."""
    import base64,hashlib
    slot=(cx&31)+32*(cz&31);loc=raw[4*slot:4*slot+4];ts=raw[4096+4*slot:4100+4*slot]
    start=int.from_bytes(loc[:3],'big')*4096;size=int.from_bytes(raw[start:start+4],'big')
    assert len(loc)==len(ts)==4 and loc[3]>0 and size==len(payload)+1 and raw[start+4]==comp
    assert raw[start+5:start+4+size]==payload
    if size>512*1024:raise ValueError('exact compressed record cap; evidence incomplete HOLD')
    e={}
    if '/hub/entities/' in key:
        if len(raw)>128*1024:raise ValueError('whole guide-region cap; forensic incomplete HOLD')
        assert hashlib.sha256(raw).hexdigest()==file_sha,'guide region file identity mismatch'
        e['entire_entity_region_b64']=base64.b64encode(raw).decode('ascii')
    return {**e,'file':key,'file_sha256':file_sha,'chunk':[cx,cz],'slot':slot,'header_location_hex':loc.hex(),'header_timestamp_hex':ts.hex(),'compression':comp,'record_length':size,'payload_sha256':hashlib.sha256(payload).hexdigest(),'record_b64':base64.b64encode(raw[start:start+4+size]).decode('ascii')}
