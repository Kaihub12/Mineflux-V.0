"""MineFlux QA only: local external admission journal. Never opens a Minecraft save."""
import contextlib, fcntl, hashlib, json, os, secrets, sqlite3, stat, time, uuid
from pathlib import Path

SCOPE = "synthetic:nexus-cold-v2"
MARK = ".synthetic-authority-fixture-v1"
WITNESS = ".authority-provisioned"
ROOTS = ("source", "candidate", "plan", "backup")
STOP = RuntimeError

def need(ok, msg="HOLD"):
    if not ok:
        raise STOP(msg)

def canonical(obj):
    return json.dumps(obj, sort_keys=True, separators=(",", ":"), allow_nan=False)

def regular(p):
    s = p.lstat()
    need(stat.S_ISREG(s.st_mode) and s.st_nlink == 1, "HOLD: not an independent file")
    return s

def directory(p):
    need(stat.S_ISDIR(p.lstat().st_mode), "HOLD: not a directory")

def syncdir(p):
    fd = os.open(p, os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW)
    try: os.fsync(fd)
    finally: os.close(fd)

def filebytes(p, limit):
    s = regular(p)
    fd = os.open(p, os.O_NOFOLLOW | os.O_RDONLY | os.O_NONBLOCK)
    with os.fdopen(fd, "rb") as f:
        o = os.fstat(f.fileno())
        need((s.st_dev,s.st_ino,s.st_size)==(o.st_dev,o.st_ino,o.st_size) and o.st_size<=limit)
        b = f.read(limit + 1)
        n = os.fstat(f.fileno())
        need(len(b)==o.st_size and (n.st_ctime_ns,n.st_mtime_ns,n.st_nlink)==(o.st_ctime_ns,o.st_mtime_ns,1))
        return b

def digest(p):
    """Sealed synthetic flat tree only; nested dirs, special files, links, huge input => HOLD."""
    directory(p)
    xs = sorted(p.iterdir(),key=lambda x:x.name)
    need(0 < len(xs) <= 16)
    h = hashlib.sha256()
    for x in xs:
        k = x.name.encode(); b = filebytes(x, 65536)
        h.update(len(k).to_bytes(4,"big")+k+len(b).to_bytes(8,"big")+b)
    need(set(xs)==set(p.iterdir()))
    return h.hexdigest()

def newfile(p, contents):
    fd = os.open(p, os.O_CREAT|os.O_EXCL|os.O_WRONLY|os.O_NOFOLLOW, 0o600)
    with os.fdopen(fd,"wb") as f:
        f.write(contents); f.flush(); os.fsync(f.fileno())

class Authority:
    def __init__(self,root):
        self.root=Path(root).absolute()
        need(self.root.resolve()==self.root)
        directory(self.root)
        need(filebytes(self.root/MARK,128)==b"synthetic only; no Minecraft data\n")
        for x in ROOTS: directory(self.root/x)
        self.dir=self.root/"authority"
        self.db=self.dir/"journal.sqlite3"

    @classmethod
    def bootstrap(cls,root,world):
        a=cls(root); need(str(uuid.UUID(world))==world)
        # Trusted one-time provisioning only. Either remnant prevents implicit re-initialization.
        need(not os.path.lexists(a.dir) and not os.path.lexists(a.root/WITNESS))
        aid=str(uuid.uuid4()); newfile(a.root/WITNESS,aid.encode()); syncdir(a.root)
        os.mkdir(a.dir,0o700); syncdir(a.root)
        newfile(a.db,b""); syncdir(a.dir)
        with a._open() as c:
            c.execute("BEGIN EXCLUSIVE")
            c.execute("CREATE TABLE meta(id TEXT PRIMARY KEY, world TEXT NOT NULL, high INTEGER NOT NULL)")
            c.execute("INSERT INTO meta VALUES(?,?,?)",(aid,world,time.time_ns()))
            c.execute("CREATE TABLE grants(epoch INTEGER PRIMARY KEY, request TEXT UNIQUE NOT NULL, grant TEXT UNIQUE NOT NULL)")
            c.execute("CREATE TABLE events(seq INTEGER PRIMARY KEY, epoch INTEGER NOT NULL REFERENCES grants(epoch), state TEXT NOT NULL, UNIQUE(epoch,state))")
            c.execute("COMMIT"); syncdir(a.dir)
        return a

    @contextlib.contextmanager
    def _open(self):
        directory(self.dir)
        fd=os.open(self.dir,os.O_NOFOLLOW|os.O_DIRECTORY|os.O_RDONLY)
        try:
            fcntl.flock(fd,fcntl.LOCK_EX|fcntl.LOCK_NB)
            regular(self.db)
            for ext in ("-journal","-wal","-shm"):
                p=Path(str(self.db)+ext)
                if os.path.lexists(p): regular(p)
            uri=self.db.as_uri()+"?mode=rw"
            c=sqlite3.connect(uri,uri=True,timeout=0,isolation_level=None)
            try:
                c.execute("PRAGMA foreign_keys=ON")
                need(c.execute("PRAGMA journal_mode").fetchone()[0]=="delete")
                c.execute("PRAGMA synchronous=EXTRA")
                need(c.execute("PRAGMA synchronous").fetchone()==(3,))
                need(c.execute("PRAGMA quick_check").fetchall()==[("ok",)])
                yield c
            finally: c.close() # uncommitted transactions roll back; close before releasing lock
        finally: os.close(fd)

    def _identity(self,c):
        rows=c.execute("SELECT id,world,high FROM meta").fetchall()
        need(len(rows)==1 and filebytes(self.root/WITNESS,100).decode()==rows[0][0],"HOLD: authority identity")
        return rows[0]

    def observe(self): return tuple(digest(self.root/x) for x in ROOTS[:3])

    @staticmethod
    def _last(c):
        return c.execute("SELECT g.grant,e.state FROM events e JOIN grants g USING(epoch) ORDER BY seq DESC LIMIT 1").fetchone()

    def status(self,world):
        with self._open() as c:
            aid,w,_=self._identity(c); need(w==world)
            row=self._last(c)
            return {"authority":aid,"state":row[1] if row else "EMPTY","epoch":json.loads(row[0])["epoch"] if row else 0}

    def recover_issue(self,world,request_id,expected_epoch,source,candidate,plan,scope):
        """Administrative read of the original ISSUED response, not a new permit/ACK."""
        need(type(expected_epoch) is int and str(uuid.UUID(request_id))==request_id)
        with self._open() as c:
            aid,w,_=self._identity(c); row=self._last(c)
            need(row and row[1]=="ISSUED" and w==world,"HOLD: not an issued request")
            g=json.loads(row[0])
            need((g["authority"],g["world"],g["request"],g["epoch"],g["source"],g["candidate"],g["plan"],g["scope"])==
                 (aid,w,request_id,expected_epoch+1,source,candidate,plan,scope),"HOLD: mismatched recovery")
            return g

    def issue(self,world,source_digest,candidate_digest,plan_digest,scope,ttl,*,expected_epoch,request_id,_fault=lambda stage:None):
        need(str(uuid.UUID(request_id))==request_id)
        need(type(expected_epoch) is int and expected_epoch>=0 and type(ttl) is int and 0<ttl<=86400 and scope==SCOPE)
        with self._open() as c:
            c.execute("BEGIN IMMEDIATE")
            aid,w,ht=self._identity(c); need(world==w)
            row=self._last(c)
            need(not row or row[1] in ("REVOKED","EXPIRED"),"HOLD: outstanding or admitted")
            need(self.observe()==(source_digest,candidate_digest,plan_digest),"HOLD: sealed inputs")
            need(source_digest!=candidate_digest,"HOLD: identical source and candidate")
            now=time.time_ns(); need(now>=ht,"HOLD: clock regressed")
            previous=0 if not row else json.loads(row[0])["epoch"]
            need(expected_epoch==previous,"HOLD: issuance CAS")
            epoch=previous+1
            g=dict(request=request_id,authority=aid,world=w,source=source_digest,candidate=candidate_digest,plan=plan_digest,scope=scope,epoch=epoch,nonce=secrets.token_hex(24),expires=now+ttl*1_000_000_000)
            c.execute("INSERT INTO grants VALUES(?,?,?)",(epoch,request_id,canonical(g)))
            c.execute("INSERT INTO events(epoch,state) VALUES(?,'ISSUED')",(epoch,))
            c.execute("UPDATE meta SET high=?",(now,))
            _fault("before_commit"); c.execute("COMMIT"); syncdir(self.dir); _fault("after_sync")
            return g

    def step(self,g,verb,observed_source,observed_candidate,observed_plan,*,_fault=lambda stage:None):
        rules={"intent":("ISSUED","INTENT"),"commit":("INTENT","COMMITTED"),"ack":("COMMITTED","ACK"),"admit":("ACK","ADMITTED"),"revoke":("ISSUED","REVOKED")}
        need(verb in rules)
        before,after=rules[verb]
        with self._open() as c:
            c.execute("BEGIN IMMEDIATE")
            aid,w,ht=self._identity(c); row=self._last(c)
            need(row and canonical(g)==row[0] and (g["authority"],g["world"],g["scope"])==(aid,w,SCOPE) and row[1]==before,"HOLD: CAS")
            inputs=(observed_source,observed_candidate,observed_plan)
            need(inputs==(g["source"],g["candidate"],g["plan"]) and self.observe()==inputs,"HOLD: sealed inputs")
            now=time.time_ns()
            need(now>=ht,"HOLD: clock regressed")
            expired=now>=g["expires"]
            if expired: after="EXPIRED" if before=="ISSUED" else "UNCERTAIN_EXPIRED"
            c.execute("UPDATE meta SET high=?",(now,))
            c.execute("INSERT INTO events(epoch,state) VALUES(?,?)",(g["epoch"],after))
            _fault("before_commit"); c.execute("COMMIT"); syncdir(self.dir); _fault("after_sync")
            need(not expired,"HOLD: expiry")
            return after
