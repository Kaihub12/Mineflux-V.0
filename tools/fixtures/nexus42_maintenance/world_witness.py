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
        original=inventory(src,omit);shutil.copytree(src,dst)
        assert original==inventory(src,omit)==inventory(dst,omit),'source changed during copy'
        dump(run/'original-all-files.json',original);dump(run/'legacy-before.json',legacy(dst))
    elif op=='compare':
        mode=sys.argv[6];phase=sys.argv[7];assert mode in ('control','freeze') and phase in ('exercise','reopen')
        orig=json.loads((run/'original-all-files.json').read_text())
        assert orig==inventory(src,omit),'ORIGINAL CLOSED FIXTURE CHANGED'
        a=json.loads((run/'legacy-before.json').read_text());b=legacy(dst);diff=delta(a,b)
        dump(run/f'legacy-after-{phase}.json',b);dump(run/f'legacy-raw-diff-{phase}.json',diff)
        if mode=='freeze':
            # Strong byte check only for these proven-unmodified scopes. Do not suppress unknown legacy changes.
            targeted=lambda k:k.startswith('playerdata/mineflux/') or k=='dimensions/mineflux/hub/data/mineflux_hidden_nexus.dat'
            assert not any(targeted(k) for k in diff),'frozen claims/profile changed on disk'
        print('NEXUS42_MAINT_RAW_DIFF',mode,len(diff),'paths (intentional probe preparation and vanilla writes possible); original exact; diff retained')
    else:raise ValueError(op)
