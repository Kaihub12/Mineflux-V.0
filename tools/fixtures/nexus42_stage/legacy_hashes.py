#!/usr/bin/env python3
"""Disposable QA witness: raw exact backup, independent typed NBT/Anvil content,
strict MineFlux file bytes, bounded per-path diagnostics and positive seed checks."""
from pathlib import Path
from collections import Counter
import hashlib,json,sys,uuid,re
from anvil_oracle import (require,read_dat,compound,digest,iv,field,file_raw,
    snapshot_file,compare_file,WITNESS_POSITIONS)
ROOTS=('dimensions/mineflux/hub','dimensions/mineflux/mines','playerdata/mineflux')
ACCEPT={'byte_exact','serialization_only','serialization_or_LastUpdate_only'}

def dump_new(path,obj):
    with path.open('x') as f:json.dump(obj,f,sort_keys=True,separators=(',',':'))

def inventory(w,full):
    files={}
    for name in ROOTS:
        d=w/name;require(d.is_dir() and not d.is_symlink(),'missing/unsafe legacy tree '+name)
        for f in sorted(d.rglob('*')):
            require(not f.is_symlink(),'symlink in fixture '+str(f))
            if f.is_file():
                rel=f.relative_to(w).as_posix()
                try:files[rel]=snapshot_file(f,rel) if full else file_raw(f)
                except Exception as e:
                    if not full:raise ValueError(f'{rel}: {e}') from e
                    files[rel]=dict(file_raw(f),kind='unverifiable',parse_error=str(e)[:1024])
    require(len(files)>10 and any(f.endswith('mineflux_hidden_nexus.dat') for f in files) and any(f.endswith('.mca') for f in files),'incomplete real old fixture')
    return files

def preexisting_seed(p,w,files):
    """Check independent server seed witnesses against actual closed-world disk."""
    nonce=(p/'disposable.guard').read_text().splitlines()[2];uuid.UUID(nonce)
    inv=compound(read_dat(p/'legacy-world-invariant.nbt')[1]);hub='dimensions/mineflux/hub'
    meta=compound(field(compound(read_dat(w/hub/'data/mineflux_hub.dat')[1]),b'data',10));claims=compound(field(compound(read_dat(w/hub/'data/mineflux_hidden_nexus.dat')[1]),b'data',10))
    for key in (b'version',b'generation'):require(iv(field(meta,key,3))==iv(field(inv,key,3)),'legacy layout/generation witness')
    require(digest((10,claims))==digest(field(inv,b'claims',10)),'old actual discovery claim map matches independent seed witness')
    # Exact full profile NBT of each real seed actor before any candidate command.
    # A post-history clone can contain a legitimate sold receipt, so its established
    # original baseline (not seed actor checkpoint) remains authoritative.
    if (p/'REVIEWED_PR83_SEED_ONLY').exists():
        for actor in ('owner','active'):
            actor_nbt=compound(read_dat(p/f'invariant-{actor}-old.nbt')[1]);u=uuid.UUID(bytes=field(actor_nbt,b'uuid',11)[1]);actual=read_dat(w/'playerdata/mineflux'/f'{u}.dat')[1]
            require(digest(actual)==digest(field(actor_nbt,b'profile',10)),'stored profile differs from actual old seed actor '+actor)
    # Live server's original managed UUID/tag/nonce witness versus independent typed entity region decode.
    before=json.loads((p/'legacy-anchor-disk-witness.json').read_text());tags=Counter();nonces=0;entities={};witness={};chests={}
    for path,f in files.items():
        if f['kind']=='entities' and path.startswith(hub+'/'):
            for c in f['chunks'].values():
                for u,d in c['details'].items():
                    require(u not in entities,'duplicate actual old hub entity '+u);entities[u]=d
                    nonces+=d['nonce'].count(nonce)
                    tags.update(t for t in d['tags'] if re.fullmatch(r'mineflux_anchor_(?:npc|gear|portal|arcana|sign)_[0-9]+',t))
        if f['kind']=='region':
            dim=path.split('/')[2]
            for c in f['chunks'].values():
                for pos,state in c['details']['witness_blocks'].items():witness[(dim,pos)]=state
                for pos,d in c['details']['block_entities'].items():chests[(dim,pos)]=d
    guide=str(uuid.UUID(bytes=hashlib.md5(b'mineflux:hub:1:mineflux_anchor_npc_0').digest(),version=3))
    foreign='98414200-4b71-4a99-a259-000000000042'
    require(dict(tags)==before['tags'] and nonces==before['nonceCount'] and guide in entities and foreign in entities,'actual old managed/foreign entity identity differs from seed disk witness')
    require(nonce in entities[guide]['nonce'] and nonce in entities[foreign]['nonce'],'old guide/foreign opaque data absent')
    for dim,points in WITNESS_POSITIONS.items():
        for xyz,expected in points.items():require(witness.get((dim,','.join(map(str,xyz))))==expected,'durable old authored/custom block witness '+str(xyz))
    for dim,pos,count in [('hub','1,64,0',7),('hub','190,100,190',11),('mines','1038,65,0',13)]:
        c=chests.get((dim,pos));require(c is not None and c['id']=='minecraft:chest' and nonce in c['nonce'] and {'id':'minecraft:diamond','count':count} in c['items'],'durable old container/opaque/item witness '+dim+':'+pos)
    print('NEXUS42_STAGE_SEED_SEMANTIC_WITNESS_OK',len(tags),'anchors',len(witness),'custom blocks',3,'chests')

def compare(p,w,phase):
    old=json.loads((p/'stage-legacy-oracle-v2.json').read_text());require(old['format']==2,'oracle format');old=old['files'];new=inventory(w,True)
    report={'phase':phase,'old_count':len(old),'new_count':len(new),'changes':[],'failures':[]}
    for path in sorted(set(old)|set(new)):
        if path not in old or path not in new:
            report['failures'].append({'path':path,'classification':'added' if path not in old else 'removed','before':old.get(path,{}).get('sha256'),'after':new.get(path,{}).get('sha256')});continue
        a,b=old[path],new[path]
        if 'parse_error' in a or 'parse_error' in b:classification,details='unverifiable',[{'before_error':a.get('parse_error'),'after_error':b.get('parse_error')}]
        else:classification,details=compare_file(a,b)
        if classification=='byte_exact':continue
        r={'path':path,'classification':classification,'sha256_before':a['sha256'],'sha256_after':b['sha256'],'size_before':a['size'],'size_after':b['size'],'details':details}
        report['changes'].append(r)
        if classification not in ACCEPT:report['failures'].append(r)
    report['byte_exact']=len(old)-len([x for x in report['changes'] if x['path'] in old])-len([x for x in report['failures'] if x['classification']=='removed'])
    dump_new(p/f'stage-legacy-diff-{phase}.json',report)
    # Exact paths plus full raw hashes; bounded diagnostics in stdout and full per-file (bounded per-chunk) details in JSON artifact.
    for r in (report['changes']+ [x for x in report['failures'] if x['classification'] in ('added','removed')])[:64]:
        print('NEXUS42_STAGE_LEGACY_DIFF',json.dumps(r,sort_keys=True,separators=(',',':'))[:6000])
    require(not report['failures'],f"{len(report['failures'])} substantive/unclassified legacy file changes; see stage-legacy-diff-{phase}.json")
    print('NEXUS42_STAGE_LEGACY_SEMANTICS_OK',phase,'files',len(old),'byte_exact',report['byte_exact'],'serialization/time-only',len(report['changes']))

def backup(p,w,consent,mode):
    uuid.UUID(consent);b=p/'.mineflux-nexus42-backups'/f'world-{consent}';require(b.is_dir() and not b.is_symlink(),'expected independent backup snapshot')
    actual=inventory(b,False);guard=p/'stage-legacy-backup-physical.json'
    if mode=='backup':
        source=inventory(w,False);require(actual==source,'independent physical legacy backup bytes do not equal source at consent');dump_new(guard,{'consent':consent,'files':actual})
    else:
        expected=json.loads(guard.read_text());require(expected['consent']==consent and actual==expected['files'],'legacy backup copy bytes changed after consent')
    print('NEXUS42_STAGE_BACKUP_LEGACY_PHYSICAL_OK',mode,len(actual))

def main():
    p=Path(sys.argv[1]).resolve(strict=True);require(p.name=='nexus42-stage-world' and p.parent.name.startswith('nexus42-stage-'),'not a disposable fixture');uuid.UUID((p/'stage.guard').read_text().strip());w=p/'world';mode=sys.argv[2]
    if mode=='seed':
        files=inventory(w,True);bad={k:v for k,v in files.items() if 'parse_error' in v};require(not bad,'unverifiable real seed: '+json.dumps(bad)[:6000]);preexisting_seed(p,w,files);dump_new(p/'stage-legacy-oracle-v2.json',{'format':2,'files':files});dump_new(p/'stage-legacy-bytes.json',{k:{'sha256':v['sha256'],'size':v['size']} for k,v in files.items()});print('NEXUS42_STAGE_LEGACY_BASELINE_OK',len(files))
    elif mode=='compare':
        phase=sys.argv[3];require(re.fullmatch('[a-z-]+',phase),'invalid phase label');compare(p,w,phase)
    elif mode in ('backup','verify-backup'):backup(p,w,sys.argv[3],mode)
    else:raise ValueError('unknown oracle mode')
if __name__=='__main__':main()
