#!/usr/bin/env python3
"""Guard closed historical fixture; report all raw legacy changes, no relabeling of vanilla writes."""
from pathlib import Path
if not __debug__: raise RuntimeError("QA refuses Python optimized assertions")
import hashlib,fcntl,sys,shutil,json,re,uuid
def inventory(root,omit=()):
    out={}
    for p in sorted(root.rglob('*')):
        assert not p.is_symlink(),f'symlink {p}'
        if p.is_dir():continue
        assert p.is_file(),f'not regular: {p}'
        key=p.relative_to(root).as_posix()
        if key in omit:continue
        h=hashlib.sha256()
        with p.open('rb') as f:
            for b in iter(lambda:f.read(1<<20),b''):h.update(b)
        out[key]=h.hexdigest()
    return out
def dump(p,v):
    with p.open('x') as f:json.dump(v,f,indent=2,sort_keys=True)
CANDIDATES=tuple('world/dimensions/mineflux/'+d+'/' for d in ('nexus_v2','mines_v2'))
KNOWN_METADATA={'data/neoforge_data_attachments.dat','data/raids.dat'}
def staging_marker(name):
    return name.startswith(('mineflux_nexus42','mineflux_nexus_v2','mineflux-pilot-','mineflux_pilot','mineflux_active_generation')) or name=='nexus42-backup.manifest'
def candidate_inventory(root,all_files):
    # Registered virgin dimension directories may exist. Only pre-existing exact engine metadata is allowed.
    out={}
    for prefix in CANDIDATES:
        d=root/prefix
        if not d.exists(): continue
        assert d.is_dir() and not d.is_symlink(),f'non-directory candidate storage {d}'
        out['@directory:'+prefix]='present'  # detect newly registered storage roots, even if empty
        for p in d.rglob('*'):
            assert not p.is_symlink(),f'symlink candidate storage {p}'
            rel=p.relative_to(d).as_posix()
            if p.is_dir():
                assert rel in ('data','region','poi','entities'),f'unknown candidate directory {rel}'
            else:
                key=prefix+rel
                assert p.is_file() and rel in KNOWN_METADATA and key in all_files,f'unrequested candidate storage {key}'
                out[key]=all_files[key]
    # Directory absence, including a broken symlink, must not be inferred from exists() alone:
    # inventory() rejects symlinks first. Marker directories as well as regular files are prohibited.
    for p in (root/'world').rglob('*'):
        assert not staging_marker(p.name),f'unrequested staging marker {p}'
    return out
def verified(src,layout):
    assert src.name=='nexus-42-legacy-world' and src.parent.name.startswith('nexus42-legacy-')
    assert not src.is_symlink() and not any(p.is_symlink() for p in src.rglob('*'))
    guard=(src/'disposable.guard').read_text().splitlines()
    assert len(guard)==3 and guard[0]=='2fc9cb1df19e157e7c2b22434d6eaf9506ba3b29' and guard[1]==layout and str(uuid.UUID(guard[2]))==guard[2]
    assert (src/'legacy-service-mode').read_text()=='ACTIVE'
    for phase in ('seed','verify','reopen'):
        assert (src/f'PASSED-{phase}').read_text()==f'NEXUS42_LEGACY_OK layout={layout} phase={phase} old={guard[0]} nonce={guard[2]}\n'
    for rel in ('world/level.dat','world/session.lock','world/dimensions/mineflux/hub/data/mineflux_hidden_nexus.dat'):
        assert (src/rel).is_file()
    return src/'world/session.lock'
def legacy(root):
    ret={}
    for prefix in ('dimensions/mineflux/hub','dimensions/mineflux/mines','playerdata','data'):
        d=root/'world'/prefix
        if d.exists():ret.update({prefix+'/'+k:v for k,v in inventory(d).items()})
    return ret
def delta(a,b):
    return {k:{'before':a.get(k),'after':b.get(k)} for k in sorted(set(a)|set(b)) if a.get(k)!=b.get(k)}
import base64,os,types
RAIDS=frozenset(p+'data/raids.dat' for p in CANDIDATES)
# Only this historical path has empirical drift. A pre-existing mines_v2 raft never inherits it.
CHANGE_ELIGIBLE='world/dimensions/mineflux/nexus_v2/data/raids.dat'
ORACLE_SHA='0cc93f8cbdeee467db2b6d0df8c616223a641060d0127cc635a3aa0023bc3f6d'
def oracle_api():
    # Execute precisely the already-reviewed staging decoder, no path-based or cached-bytecode imports.
    p=Path(os.environ['MINEFLUX_MAINT_ORACLE'])
    assert p.is_file() and not p.is_symlink()
    b=p.read_bytes(); assert hashlib.sha256(b).hexdigest()==ORACLE_SHA,'unverified typed NBT oracle'
    mod=types.ModuleType('strict_staging_nbt');exec(compile(b,str(p),'exec'),mod.__dict__);return mod
def clock_record(root,inv):
    api=oracle_api()
    result={'raids':{}}
    for key in sorted(RAIDS & inv.keys()):
        p=root/key; size=p.stat().st_size
        info={'size':size,'sha256':inv[key]}
        result['raids'][key]=info
        try:
            assert size<=4096,'raw empty raid exceeds capture budget'
            raw=p.read_bytes();assert hashlib.sha256(raw).hexdigest()==inv[key]
            info['base64']=base64.b64encode(raw).decode('ascii')
            name,node=api.decode(api.inflate(raw,1 if raw.startswith(b'\x1f\x8b') else 3))
            info['idle']=api.idle_raid_witness(name,api.compound(node))
        except (AssertionError,ValueError,OSError,KeyError) as e:info['error']=str(e) or type(e).__name__
    try:
        l=root/'world/level.dat'
        assert hashlib.sha256(l.read_bytes()).hexdigest()==inv['world/level.dat']
        name,node=api.read_dat(l)
        assert name==b''
        data=api.compound(api.field(api.compound(node),b'Data',10))
        result['world_time']=api.iv(api.field(data,b'Time',4))
    except (AssertionError,ValueError,OSError,KeyError) as e:result['world_time_error']=str(e) or type(e).__name__
    return result
def native_clock(world,layout,mode,phase):
    lines=(world/'maint.guard').read_text().splitlines()
    assert len(lines)==3 and lines[1:]==[layout,mode] and str(uuid.UUID(lines[0]))==lines[0]
    nonce=lines[0]
    marker,label=('MAINT-PASS','NEXUS42_MAINT_PASS') if phase=='exercise' else ('MAINT-REOPEN','NEXUS42_MAINT_REOPEN')
    assert (world/marker).read_text()==f'{label} layout={layout} mode={mode} nonce={nonce}\n'
    vals=(world/('MAINT-CLOCK-'+phase)).read_text().splitlines()
    assert len(vals)==7 and vals[:4]==[nonce,layout,mode,phase]
    assert all(re.fullmatch(r'0|[1-9][0-9]{0,18}',val) for val in vals[4:])
    ticks,start,end=map(int,vals[4:]);assert 1<=ticks<=1600 and end-start==ticks
    return {'nonce':nonce,'mode':mode,'layout':layout,'phase':phase,'ticks':ticks,'start':start,'end':end}
def checked_peer(peer,run):
    assert peer.is_dir() and not peer.is_symlink() and peer.resolve().parent==run.parent and peer.name.startswith('nexus42-maint-') and peer.resolve()!=run
    return peer.resolve()
def prove_pair(base,obs,passive,after,passive_after,active_clock,idle_clock):
    assert after==passive_after,'active and no-command candidate inventories differ'
    assert set(base)==set(after),'candidate root/key membership changed'
    assert obs['world_time']==passive['world_time']==active_clock['end']==idle_clock['end']
    assert active_clock['time_before']==idle_clock['time_before'] and active_clock['ticks']==idle_clock['ticks']
    changed=delta(base,after); proof={}
    for k,hashes in changed.items():
        assert k==CHANGE_ELIGIBLE,'candidate change outside independently witnessed path: '+k
        a=active_clock['base']['raids'][k]; b=obs['raids'][k]; c=passive['raids'][k]
        assert a['sha256']==hashes['before'] and b['sha256']==c['sha256']==hashes['after']
        assert all('error' not in z and z.get('idle') for z in (a,b,c)), 'not canonical empty raid NBT'
        x,y,z=[v['idle'] for v in (a,b,c)]
        assert x['tick']>=0 and x['rest']==y['rest']==z['rest'] and y['tick']==z['tick']
        assert y['tick']-x['tick']==active_clock['ticks'],'typed raid Tick delta not equal native tick count'
        proof[k]={'from':x['tick'],'to':y['tick'],'rest':x['rest'],'ticks':active_clock['ticks'],'before':hashes['before'],'after':hashes['after']}
    return proof

op=sys.argv[1];src=Path(sys.argv[2]).resolve(strict=True);dst=Path(sys.argv[3]);layout=sys.argv[4];run=Path(sys.argv[5]).resolve(strict=True)
assert run.name.startswith('nexus42-maint-') and dst.parent.resolve()==run and dst.name=='nexus42-maint-world'
assert layout in ('40','41') and not dst.is_symlink()
assert not dst.resolve().is_relative_to(src) and not src.is_relative_to(dst.resolve()),'source/destination overlap'
lock=verified(src,layout);omit=('world/session.lock',)
# POSIX advisory lock matches local Java FileChannel exclusive locks. CI uses POSIX regular files.
with lock.open('r+b') as lf:
    fcntl.lockf(lf,fcntl.LOCK_EX|fcntl.LOCK_NB)
    if op=='copy':
        assert len(sys.argv)==6 and not dst.exists()
        original=inventory(src,omit)
        candidate_base=candidate_inventory(src,original)
        shutil.copytree(src,dst)
        cloned=inventory(dst,omit)
        assert original==inventory(src,omit)==cloned,'source changed during copy'
        assert candidate_base==candidate_inventory(dst,cloned),'unexpected candidate metadata in clone'
        dump(run/'candidate-before.json',candidate_base)
        dump(run/'clock-before.json',clock_record(src,original))
        dump(run/'original-all-files.json',original);dump(run/'legacy-before.json',legacy(dst))
    elif op=='record':
        mode,phase=sys.argv[6:8];assert len(sys.argv)==8 and mode in ('control','freeze','passive') and phase in ('exercise','reopen')
        orig=json.loads((run/'original-all-files.json').read_text())
        assert orig==inventory(src,omit),'ORIGINAL CLOSED FIXTURE CHANGED'
        after_all=inventory(dst,omit)
        report={'mode':mode,'phase':phase,'layout':layout,'history':(src/'disposable.guard').read_text(),
                'files':{k:v for k,v in after_all.items() if k.startswith(CANDIDATES)},
                'roots':{p:(dst/p).is_dir() for p in CANDIDATES},'typed':clock_record(dst,after_all)}
        dump(run/f'candidate-files-after-{phase}.json',report)
        after=candidate_inventory(dst,after_all)
        dump(run/f'candidate-native-{phase}.json',{'inventory':after,'clock':native_clock(dst,layout,mode,phase)})
    elif op=='compare':
        mode,phase=sys.argv[6:8];assert len(sys.argv)==9 and mode in ('control','freeze') and phase in ('exercise','reopen')
        peer=checked_peer(Path(sys.argv[8]),run)
        orig=json.loads((run/'original-all-files.json').read_text())
        assert orig==inventory(src,omit)==json.loads((peer/'original-all-files.json').read_text()),'ORIGINAL CLOSED FIXTURE OR PEER BASE CHANGED'
        before=json.loads((run/'candidate-before.json').read_text())
        assert before==json.loads((peer/'candidate-before.json').read_text())==candidate_inventory(src,orig)
        typed=json.loads((run/'clock-before.json').read_text())
        assert typed==json.loads((peer/'clock-before.json').read_text())==clock_record(src,orig)
        history=(src/'disposable.guard').read_text()
        elapsed=0; prior_end=typed['world_time']; evidence=[]
        for ph in (('exercise',) if phase=='exercise' else ('exercise','reopen')):
            obs=[]; clocks=[]; inventories=[]
            for d,m in ((run,mode),(peer,'passive')):
                w=d/'nexus42-maint-world'
                assert (w/'disposable.guard').read_text()==history
                r=json.loads((d/f'candidate-files-after-{ph}.json').read_text())
                n=json.loads((d/f'candidate-native-{ph}.json').read_text())
                assert [r['mode'],r['phase'],r['layout'],r['history']]==[m,ph,layout,history]
                t=native_clock(w,layout,m,ph);assert n['clock']==t
                assert t['start']==prior_end and r['typed']['world_time']==t['end']
                obs.append(r['typed']);clocks.append(t);inventories.append(n['inventory'])
            x,y=clocks
            assert x['nonce']!=y['nonce'] and (peer/'nexus42-maint-world'/('MAINT-GOAL-'+ph)).read_text().splitlines()==[y['nonce'],ph,x['nonce'],str(x['ticks'])]
            assert (x['start'],x['ticks'],x['end'])==(y['start'],y['ticks'],y['end'])
            p=prove_pair(before,obs[0],obs[1],*inventories,{'time_before':prior_end,'end':x['end'],'ticks':x['ticks'],'base':typed},{'time_before':prior_end,'end':y['end'],'ticks':y['ticks']})
            elapsed+=x['ticks'];prior_end=x['end']
            evidence.append({'phase':ph,'probe_clock':x,'passive_clock':y,'checked_raid_changes':p})
            before=inventories[0];typed=obs[0]
        # Defend recorded after-hashes against intervening/late writes in either closed sibling.
        for d,obs0 in ((run,obs[0]),(peer,obs[1])):
            w=d/'nexus42-maint-world';current=inventory(w,omit)
            assert before==candidate_inventory(w,current) and clock_record(w,current)==obs0
        dump(run/f'clock-proof-{phase}.json',{'history':history,'elapsed':elapsed,'checked_phases':evidence})
        a=json.loads((run/'legacy-before.json').read_text());b=legacy(dst);diff=delta(a,b)
        dump(run/f'legacy-after-{phase}.json',b);dump(run/f'legacy-raw-diff-{phase}.json',diff)
        if mode=='freeze':
            targeted=lambda k:k.startswith('playerdata/mineflux/') or k=='dimensions/mineflux/hub/data/mineflux_hidden_nexus.dat'
            assert not any(targeted(k) for k in diff),'frozen claims/profile changed on disk'
        print('NEXUS42_MAINT_RAW_DIFF',mode,len(diff),'paths; original exact; passive candidate comparison recorded')
    else:raise ValueError(op)
