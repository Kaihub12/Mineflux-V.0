"""Linux-only disposable synthetic fixture. Never an in-game entry point or cold-cutover authority."""
import contextlib, fcntl, hashlib, json, os, select, stat, subprocess, sys, uuid
from pathlib import Path

class Hold(RuntimeError): pass

def must(x, msg):
    if not x: raise Hold(msg)

RD=os.O_RDONLY|os.O_NOFOLLOW|os.O_NOATIME|os.O_NONBLOCK|os.O_CLOEXEC
DIR=RD|os.O_DIRECTORY
MAXFILES, MAXBYTES, MAXEACH, MAXDEPTH = 256, 16<<20, 4<<20, 12
TAG="MF_SYNTHETIC_OFFLINE_FIXTURE_1"
LOCKER="""import os,stat,fcntl,sys
d=int(sys.argv[1])
s=os.open('session.lock',os.O_RDWR|os.O_NOFOLLOW|os.O_NONBLOCK|os.O_CLOEXEC,dir_fd=d)
v=os.fstat(s)
if not stat.S_ISREG(v.st_mode) or v.st_nlink!=1:sys.exit(37)
# Exclusive POSIX range [0, EOF); held in a distinct process so scanner closes cannot unlock it.
fcntl.lockf(s,fcntl.LOCK_EX|fcntl.LOCK_NB)
print(f'{v.st_dev}:{v.st_ino}',flush=True)
sys.stdin.buffer.read(1)
"""
@contextlib.contextmanager
def fd(name, flags, parent=None, mode=0o600):
    x=os.open(name, flags,mode,dir_fd=parent)
    try: yield x
    finally: os.close(x)

def identity(v): return v.st_dev,v.st_ino
def mount(x):
    f=Path('/proc/self/fdinfo')/str(x)
    m=[l.split()[1] for l in f.read_text().splitlines() if l.startswith('mnt_id:')]
    must(len(m)==1,'mount identity unavailable');return int(m[0])
def stamp(v): return (*identity(v),v.st_mode,v.st_nlink,v.st_size,v.st_mtime_ns,v.st_ctime_ns)
def sig(dirfd,name): return os.stat(name,dir_fd=dirfd,follow_symlinks=False)
def digest(rows): return hashlib.sha256(json.dumps(rows,ensure_ascii=True,sort_keys=True,separators=(',',':')).encode()).hexdigest()
def names(d):
    with os.scandir(d) as it:
        a=[]
        for e in it:
            must(len(a)<MAXFILES,'directory entries');a.append(e.name)
        return sorted(a)
def tiny(d,n,limit=256):
    prev=sig(d,n);must(stat.S_ISREG(prev.st_mode) and prev.st_nlink==1,n)
    with fd(n,RD,d) as x:
        s=os.fstat(x);must(stamp(prev)==stamp(s) and mount(x)==mount(d),n)
        must(stat.S_ISREG(s.st_mode) and s.st_nlink==1 and s.st_size<=limit,n)
        b=os.read(x,limit+1);must(len(b)==s.st_size and stamp(os.fstat(x))==stamp(sig(d,n))==stamp(s),n)
        return b
def scan(src,dst=None):
    """FD-relative, no links/mount-device changes; includes empty dirs and complete file bytes."""
    rows=[]; seen=set();signature=[]; size=0; rootdev=os.fstat(src).st_dev; mount_id=mount(src)
    def walk(d,w,p,depth):
        nonlocal size
        must(depth<=MAXDEPTH,'depth')
        must(mount(d)==mount_id,'mounted directory');head=os.fstat(d);ns=names(d);must(len(ns)+len(rows)<=MAXFILES,'entries')
        for name in ns:
            must(len(rows)<MAXFILES,'entries');must(name not in ('','.','..') and '/' not in name and '\0' not in name,'name')
            path=p+'/'+name if p else name
            before=sig(d,name);sid=identity(before)
            must(before.st_dev==rootdev and sid not in seen,'alias/device')
            seen.add(sid);signature.append((path,stamp(before)))
            if stat.S_ISDIR(before.st_mode):
                rows.append([path,'d'])
                if w is not None: os.mkdir(name,0o700,dir_fd=w)
                with fd(name,DIR,d) as r:
                    must(stamp(os.fstat(r))==stamp(before),'directory swapped')
                    if w is None: walk(r,None,path,depth+1)
                    else:
                        with fd(name,DIR,w) as ww:walk(r,ww,path,depth+1)
            else:
                must(stat.S_ISREG(before.st_mode) and before.st_nlink==1,'special/hardlink')
                size+=before.st_size;must(before.st_size<=MAXEACH and size<=MAXBYTES,'bytes')
                with fd(name,RD,d) as r:
                    must(mount(r)==mount_id and stamp(os.fstat(r))==stamp(before),'file swapped or mounted')
                    h=hashlib.sha256(); count=0
                    ctx=fd(name,os.O_WRONLY|os.O_CREAT|os.O_EXCL|os.O_NOFOLLOW,w) if w is not None else contextlib.nullcontext(None)
                    with ctx as out:
                        while True:
                            b=os.read(r,65536)
                            if not b: break
                            count+=len(b);must(count<=before.st_size,'growing file');h.update(b)
                            if out is not None:
                                while b:
                                    k=os.write(out,b);must(k>0,'write');b=b[k:]
                        if out is not None: os.fsync(out)
                    must(count==before.st_size and stamp(os.fstat(r))==stamp(before),'file changed')
                    rows.append([path,'f',count,h.hexdigest()])
            must(stamp(sig(d,name))==stamp(before),'path changed')
        must(names(d)==ns and stamp(os.fstat(d))==stamp(head),'directory changed')
        if w is not None:os.fsync(w)
    signature.append(('',stamp(os.fstat(src))));seen.add(identity(os.fstat(src)));walk(src,dst,'',0)
    return rows,signature,seen

def clone(root,expected,layout,snapshot_uuid,*,test_hook=None):
    """root must be a trusted pre-opened private synthetic workspace descriptor, not a path.
    Fixed siblings origin/scratch; expected is an externally supplied SHA-256 of the inventory.
    No historical world may be passed. No success manifests are written to the source or active map."""
    must(sys.platform=='linux' and layout in (40,41),'scope')
    must(str(uuid.UUID(snapshot_uuid))==snapshot_uuid and len(expected)==64 and all(c in '0123456789abcdef' for c in expected),'identity')
    r=os.fstat(root);must(stat.S_ISDIR(r.st_mode) and r.st_uid==os.getuid() and r.st_mode&0o077==0,'untrusted root')
    must(tiny(root,'fixture.kind')==(TAG+'\n').encode(),'not synthetic')
    with fd('origin',DIR,root) as s, fd('scratch',DIR,root) as t:
        st,tt=os.fstat(s),os.fstat(t)
        must(identity(st)!=identity(tt) and st.st_dev==r.st_dev==tt.st_dev and mount(s)==mount(root)==mount(t),'overlap')
        must(not names(t),'scratch must be empty; refuse overwrite/retry')
        for v in (st,tt):must(v.st_uid==r.st_uid and v.st_mode&0o077==0,'untrusted sibling')
        fcntl.flock(s,fcntl.LOCK_EX|fcntl.LOCK_NB)
        lock=sig(s,'session.lock');must(stat.S_ISREG(lock.st_mode) and lock.st_nlink==1,'lock identity')
        proc=subprocess.Popen([sys.executable,'-c',LOCKER,str(s)],pass_fds=(s,),stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.DEVNULL)
        try:
            must(select.select([proc.stdout],[],[],5)[0],'session lock receipt timeout')
            must(proc.stdout.readline().decode().strip()==f'{lock.st_dev}:{lock.st_ino}' and proc.poll() is None,'session already open or lock unsupported')
            def gates():
                must(tiny(root,'fixture.kind')==(TAG+'\n').encode(),'fixture guard changed')
                with fd('origin',DIR,root) as ss,fd('scratch',DIR,root) as tt2:
                    must(identity(os.fstat(ss))==identity(st) and identity(os.fstat(tt2))==identity(tt) and mount(ss)==mount(s)==mount(tt2)==mount(t),'sibling replaced or remounted')
                must(stamp(sig(s,'session.lock'))==stamp(lock) and proc.poll() is None,'lock lost')
                must(tiny(s,'fixture.identity')==f'{TAG}\n{layout}\n{snapshot_uuid}\n'.encode(),'wrong fixture')
            gates()
            before,seq,ids=scan(s);must(identity(tt) not in ids and digest(before)==expected,'seal mismatch')
            if test_hook:test_hook('sealed',s,t)
            # Non-published scratch only; must remain quarantined if interrupted or rejected.
            os.mkdir('quarantine',0o700,dir_fd=t)
            with fd('quarantine',DIR,t) as out:
                oid=identity(os.fstat(out)); copied,cseq,cids=scan(s,out)
                if test_hook:test_hook('copied',s,t)
                after,aseq,aids=scan(s);dest,dseq,dids=scan(out)
                if test_hook:test_hook('destination-verified',s,t)
                final,fseq,fids=scan(s);dlast,dlseq,dlids=scan(out)
                must(before==copied==after==dest==final==dlast and dseq==dlseq and dids==dlids and seq==cseq==aseq==fseq and ids==cids==aids==fids and not (ids&dids),'clone/source mismatch')
                gates()
                with fd('quarantine',DIR,t) as fresh:
                    must(names(t)==['quarantine'] and identity(os.fstat(fresh))==oid and mount(fresh)==mount(out)==mount(t),'unexpected staging changes')
                return {'schema':TAG,'status':'OFFLINE_SYNTHETIC_CLONE_ONLY','layout':layout,'snapshot_uuid':snapshot_uuid,'inventory_sha256':expected,'entries':len(before),'bytes':sum(x[2] for x in before if x[1]=='f')}
        finally:
            proc.stdin.close();proc.stdout.close()
            try:proc.wait(timeout=5)
            except subprocess.TimeoutExpired:proc.kill();proc.wait();raise Hold('session lock child timeout')
