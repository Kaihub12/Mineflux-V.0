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
        dump(run/'original-all-files.json',original);dump(run/'legacy-before.json',legacy(dst))
    elif op=='compare':
        mode=sys.argv[6];phase=sys.argv[7];assert mode in ('control','freeze') and phase in ('exercise','reopen')
        orig=json.loads((run/'original-all-files.json').read_text())
        assert orig==inventory(src,omit),'ORIGINAL CLOSED FIXTURE CHANGED'
        candidate_base=json.loads((run/'candidate-before.json').read_text())
        assert candidate_base==candidate_inventory(src,orig),'source candidate witness changed'
        # First retain the exact raw after-inventory for diagnosis. Unknown/change is HOLD, never auto-waived as vanilla.
        after_all=inventory(dst,omit)
        dump(run/f'candidate-files-after-{phase}.json',{'files':{k:v for k,v in after_all.items() if k.startswith(CANDIDATES)},'roots':{p:(dst/p).is_dir() for p in CANDIDATES}})
        after=candidate_inventory(dst,after_all)
        assert candidate_base==after,'unrequested candidate metadata newly created, removed or changed; compare raw witness before/after'
        a=json.loads((run/'legacy-before.json').read_text());b=legacy(dst);diff=delta(a,b)
        dump(run/f'legacy-after-{phase}.json',b);dump(run/f'legacy-raw-diff-{phase}.json',diff)
        if mode=='freeze':
            # Strong byte check only for these proven-unmodified scopes. Do not suppress unknown legacy changes.
            targeted=lambda k:k.startswith('playerdata/mineflux/') or k=='dimensions/mineflux/hub/data/mineflux_hidden_nexus.dat'
            assert not any(targeted(k) for k in diff),'frozen claims/profile changed on disk'
        print('NEXUS42_MAINT_RAW_DIFF',mode,len(diff),'paths (intentional probe preparation and vanilla writes possible); original exact; diff retained')
    else:raise ValueError(op)
