"""Run: python -B verify.py ; child processes exercise local synthetic fixtures only."""
import contextlib, json, os, select, shutil, signal, subprocess, sys, tempfile, time, unittest, uuid
from pathlib import Path
from unittest.mock import patch
from authority import Authority, MARK, ROOTS, SCOPE, digest
HERE=Path(__file__).resolve()
WORKER=[sys.executable,"-B",str(HERE),"--worker"]
def worker(q):
    a=Authority(q["root"]); op=q["op"]
    if op=="status": return a.status(q["world"])
    if op=="bootstrap": Authority.bootstrap(q["root"],q["world"]); return "ok"
    def reached(stage):
        if stage==q.get("crash"):
            print("READY",flush=True); os.kill(os.getpid(),signal.SIGSTOP)
    if op=="issue":
        f=patch("authority.syncdir",side_effect=OSError("synthetic fsync failure")) if q.get("fail_sync") else contextlib.nullcontext()
        with f: return a.issue(q["world"],*a.observe(),SCOPE,q["ttl"],expected_epoch=q["expected_epoch"],request_id=q["request_id"],_fault=reached)
    if op=="recover":return a.recover_issue(q["world"],q["request_id"],q["expected_epoch"],*q["inputs"],SCOPE)
    if op=="lock":
        with a._open(): reached("locked")
        return
    if op=="step":
        f=patch("authority.syncdir",side_effect=OSError("synthetic fsync failure")) if q.get("fail_sync") else contextlib.nullcontext()
        t=patch("authority.time.time_ns",return_value=1) if q.get("clock_regress") else contextlib.nullcontext()
        with f,t: return a.step(q["grant"],q["verb"],*q["inputs"],_fault=reached)
    raise ValueError("unknown operation")
def execute(q):
    res=subprocess.run(WORKER+[json.dumps(q)],capture_output=True,text=True,timeout=10)
    return res.returncode,json.loads(res.stdout)
def ok(q):
    rc,out=execute(q); assert rc==0,out; return out
def hold(q):
    rc,out=execute(q); assert rc==3,out; return out
def live(q): return subprocess.Popen(WORKER+[json.dumps(q)],stdout=subprocess.PIPE,stderr=subprocess.PIPE,text=True)
def stopped(q):
    p=live(q)
    try:
        assert select.select([p.stdout],[],[],6)[0] and p.stdout.readline().strip()=="READY"
        return p
    except BaseException:
        p.kill();p.communicate(timeout=6);raise
def kill(p):
    p.kill();p.communicate(timeout=6);assert p.returncode==-signal.SIGKILL
class Fixture:
    def __init__(self,root):
        self.root=Path(root);self.w=str(uuid.uuid4());(self.root/MARK).write_bytes(b"synthetic only; no Minecraft data\n")
        for name in ROOTS:
            (self.root/name).mkdir()
            (self.root/name/"fixture.txt").write_text(name)
        self.q={"root":str(root),"world":self.w,"request_id":str(uuid.uuid4())}
        ok(self.q|{"op":"bootstrap"})
        self.inputs=list(Authority(root).observe())
    def issue(self,epoch=0,ttl=60):
        return ok(self.q|{"op":"issue","expected_epoch":epoch,"ttl":ttl,"request_id":str(uuid.uuid4())})
    def state(self):return ok(self.q|{"op":"status"})["state"]
    def step(self,g,verb,**kw):
        return self.q|{"op":"step","grant":g,"verb":verb,"inputs":self.inputs}|kw
class Tests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory(); self.addCleanup(self.tmp.cleanup); self.f=Fixture(self.tmp.name)
    def test_issue_crash_and_receipt_recovery(self):
        f=self.f; issue=f.q|{"op":"issue","expected_epoch":0,"ttl":60}
        recover=f.q|{"op":"recover","expected_epoch":0,"inputs":f.inputs}
        kill(stopped(issue|{"crash":"before_commit"}));self.assertEqual(f.state(),"EMPTY");hold(recover)
        kill(stopped(issue|{"crash":"after_sync"}));self.assertEqual(f.state(),"ISSUED")
        hold(issue);hold(recover|{"request_id":str(uuid.uuid4())});hold(recover|{"expected_epoch":1})
        hold(recover|{"inputs":list(reversed(f.inputs))})
        g=ok(recover);self.assertEqual(ok(recover),g);ok(f.step(g,"revoke"));hold(recover)
        hold(issue|{"expected_epoch":1})
        r2=str(uuid.uuid4());hold(issue|{"request_id":r2,"expected_epoch":1,"fail_sync":True})
        g=ok(recover|{"request_id":r2,"expected_epoch":1});ok(f.step(g,"intent"))
        hold(recover|{"request_id":r2,"expected_epoch":1})
    def test_sequence_foreign_grant_and_no_rollback(self):
        f=self.f;g=f.issue()
        for key in g:
            bad=g|{key:False if key in ("epoch","expires") else "wrong"}
            hold(f.step(bad,"intent"))
        hold(f.step(g|{"unbound":1},"intent"));hold(f.step(g,"rollback"))
        for verb,s in zip(("intent","commit","ack","admit"),("INTENT","COMMITTED","ACK","ADMITTED")):
            self.assertEqual(ok(f.step(g,verb)),s);hold(f.step(g,verb))
        for verb in ("revoke","intent","commit","ack","admit"):hold(f.step(g,verb))
        hold(f.q|{"op":"issue","ttl":60,"expected_epoch":1});self.assertEqual(f.state(),"ADMITTED")
    def test_old_epoch_stale_after_new_issue(self):
        f=self.f;g=f.issue();ok(f.step(g,"revoke"))
        hold(f.q|{"op":"issue","ttl":60,"expected_epoch":0})
        n=f.issue(1);self.assertNotEqual(n["nonce"],g["nonce"]);self.assertEqual(n["epoch"],2)
        hold(f.step(g,"intent"));self.assertEqual(ok(f.step(n,"intent")),"INTENT")
    def test_changed_sealed_roots_and_new_file(self):
        f=self.f;g=f.issue()
        for phase in ("intent","commit","ack","admit"):
            for name in ("source","candidate","plan"):
                p=f.root/name/"new";p.write_text("unexpected")
                hold(f.step(g,phase));p.unlink()
            ok(f.step(g,phase))
    def test_crash_before_and_after_commit_all_stages(self):
        f=self.f;g=f.issue();prior="ISSUED"
        for verb,state in zip(("intent","commit","ack","admit"),("INTENT","COMMITTED","ACK","ADMITTED")):
            kill(stopped(f.step(g,verb,crash="before_commit")))
            self.assertEqual(f.state(),prior)
            kill(stopped(f.step(g,verb,crash="after_sync")))
            self.assertEqual(f.state(),state);hold(f.step(g,verb));prior=state
    def test_content_restore_is_not_authority_restore(self):
        f=self.f;g=f.issue()
        for n in ROOTS[:3]:shutil.copytree(f.root/n,f.root/"backup"/n)
        for verb in ("intent","commit","ack","admit"):ok(f.step(g,verb))
        for n in ROOTS[:3]:
            shutil.rmtree(f.root/n);shutil.copytree(f.root/"backup"/n,f.root/n)
        self.assertEqual(f.state(),"ADMITTED");hold(f.step(g,"intent"))
    def test_busy_lock_and_concurrent_writers(self):
        f=self.f;g=f.issue()
        p=stopped(f.q|{"op":"lock","crash":"locked"})
        try: hold(f.step(g,"intent")); hold(f.q|{"op":"status"})
        finally: kill(p)
        ps=[live(f.step(g,"intent")) for _ in range(4)]
        for p in ps:p.communicate(timeout=8)
        self.assertEqual(sorted(p.returncode for p in ps),[0,3,3,3])
    def test_actual_expiry_and_time_regression(self):
        f=self.f;g=f.issue(ttl=1)
        hold(f.step(g,"intent",clock_regress=True)); self.assertEqual(f.state(),"ISSUED")
        time.sleep(1.05);hold(f.step(g,"intent"));self.assertEqual(f.state(),"EXPIRED")
        g=f.issue(epoch=1,ttl=1);ok(f.step(g,"intent"));time.sleep(1.05)
        hold(f.step(g,"commit"));self.assertEqual(f.state(),"UNCERTAIN_EXPIRED")
        hold(f.q|{"op":"issue","ttl":60,"expected_epoch":2})
    def test_directory_sync_exception_returns_no_receipt(self):
        f=self.f;g=f.issue()
        hold(f.step(g,"intent",fail_sync=True));self.assertEqual(f.state(),"INTENT")
        hold(f.step(g,"intent"))
    def test_deleted_corrupt_database_does_not_recreate(self):
        f=self.f;g=f.issue();p=f.root/"authority"/"journal.sqlite3";p.write_bytes(b"not a sqlite database")
        hold(f.step(g,"intent"));hold(f.q|{"op":"status"})
        p.unlink();hold(f.q|{"op":"status"});self.assertFalse(p.exists())
        (f.root/"authority").rmdir();hold(f.q|{"op":"bootstrap"})
    def test_fixture_aliases(self):
        f=self.f;g=f.issue()
        for symlink in (False,True):
            p=f.root/"candidate"/"alias";src=f.root/"source"/"fixture.txt"
            if symlink:p.symlink_to(src)
            else:os.link(src,p)
            hold(f.step(g,"intent"));p.unlink()
        self.assertEqual(f.state(),"ISSUED")
if __name__=="__main__":
    if sys.argv[1:2]==["--worker"]:
        try: print(json.dumps(worker(json.loads(sys.argv[2]))))
        except (RuntimeError,ValueError,TypeError,KeyError,OSError,__import__("sqlite3").Error) as e:
            print(json.dumps({"hold":type(e).__name__,"reason":str(e)}));sys.exit(3)
    else: unittest.main(verbosity=2)
