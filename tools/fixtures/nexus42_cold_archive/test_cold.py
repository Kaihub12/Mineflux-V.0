import fcntl, io, hashlib, json, os, stat, struct, subprocess, sys, tempfile, unittest, uuid
from pathlib import Path
import cold as C
U='12345678-1234-4234-a234-123456789abc'

def put(path,value):
    path.parent.mkdir(parents=True,exist_ok=True); path.write_bytes(value)
def fixture(root,layout):
    root.chmod(0o700); (root/'origin').mkdir(0o700); (root/'scratch').mkdir(0o700)
    put(root/'fixture.kind',(C.TAG+'\n').encode())
    s=root/'origin'; put(s/'session.lock','☃'.encode());put(s/'fixture.identity',f'{C.TAG}\n{layout}\n{U}\n'.encode())
    put(s/'level.dat',b'synthetic-level-not-an-nbt-world');put(s/'playerdata'/(U+'.dat'),bytes(range(253)))
    for dim in ['hub','mines']:
        for typ in ['region','entities','poi']:
            # Deliberately opaque test bytes, never call these actual MCA or player saves.
            put(s/'dimensions'/'mineflux'/dim/typ/'r.-1.0.mca',('synthetic-'+dim+typ).encode())
    (s/'empty').mkdir()
    return s
def independent(root):
    paths=sorted(root.rglob('*'),key=lambda p:p.relative_to(root).parts)
    rows=[]
    for p in paths:
        n=p.relative_to(root).as_posix()
        if p.is_dir():rows.append([n,'d'])
        else:
            b=p.read_bytes();rows.append([n,'f',len(b),hashlib.sha256(b).hexdigest()])
    return hashlib.sha256(json.dumps(rows,ensure_ascii=True,sort_keys=True,separators=(',',':')).encode()).hexdigest()
def seal(root):
    with C.fd('origin',C.DIR,root) as r:
        return C.digest(C.scan(r)[0])
class Test(unittest.TestCase):
 def case(self,mode='',layout=40):
    with tempfile.TemporaryDirectory(prefix='mf-cold-synthetic-') as p:
        root=Path(p);s=fixture(root,layout);t=root/'scratch';kid=None
        with C.fd(root,C.DIR) as rd:
          before=independent(s);self.assertEqual(before,seal(rd))
          if mode=='wrongroot':root.chmod(0o755)
          if mode=='missinglock':(s/'session.lock').unlink()
          if mode=='locksymlink':(s/'session.lock').unlink();(s/'session.lock').symlink_to('level.dat')
          if mode=='sessionbusy':
            kid=subprocess.Popen([sys.executable,'-c',"import fcntl,sys,time;f=open(sys.argv[1],'rb+');fcntl.lockf(f,fcntl.LOCK_EX|fcntl.LOCK_NB);print('ready',flush=True);sys.stdin.read(1)",str(s/'session.lock')],stdin=subprocess.PIPE,stdout=subprocess.PIPE)
            self.assertEqual(kid.stdout.readline(),b'ready\n')
          if mode=='sourcechanged':put(s/'level.dat',b'other')
          if mode=='wronglayout':layout=41 if layout==40 else 40
          if mode=='wronguuid':uid=str(uuid.uuid4())
          else:uid=U
          if mode=='symlink':(s/'alias').symlink_to('level.dat')
          if mode=='hardlink':os.link(s/'level.dat',s/'alias')
          if mode=='externalhardlink':os.link(s/'level.dat',root/'external')
          if mode=='scratchlink':t.rmdir();t.symlink_to(s)
          if mode=='origlink':s.rename(root/'real');s.symlink_to(root/'real')
          if mode=='used':put(t/'quarantine'/'keep',b'prior unfinished; do not overwrite')
          if mode=='fifo':os.mkfifo(s/'fifo')
          if mode=='unsafe':(root/'fixture.kind').write_bytes(b'not-a-fixture')
          if mode=='oversize':put(s/'large',bytes(C.MAXEACH+1))
          if mode=='nfiles':
            for i in range(C.MAXFILES):put(s/str(i),b'')
          if mode=='totalsize':
            for i in range(5):put(s/('large'+str(i)),bytes(C.MAXEACH))
          if mode=='depth':
            a=s
            for _ in range(C.MAXDEPTH+1):a=a/'d';a.mkdir()
          def hook(when,ss,tt):
            if when=='sealed' and mode=='mutate':put(s/'level.dat',b'changed within operation')
            if when=='sealed' and mode=='lockreplace':(s/'session.lock').rename(s/'moved.lock');put(s/'session.lock','☃'.encode())
            if when=='copied' and mode=='swapsrc':s.rename(root/'old');s.mkdir(0o700)
            if when=='copied' and mode=='swapdest':(t/'quarantine').rename(t/'remains');(t/'quarantine').mkdir()
            if when=='copied' and mode=='corruptcopy':put(t/'quarantine'/'level.dat',b'tampered')
            if when=='copied' and mode=='extrasrc':put(s/'rogue',b'z')
            if when=='destination-verified' and mode=='latedest':put(t/'quarantine'/'level.dat',b'late destination mutation')
            if when=='destination-verified' and mode=='lateguard':put(root/'fixture.kind',b'revoked')
            if when=='destination-verified' and mode=='latesource':put(s/'dimensions'/'mineflux'/'hub'/'region'/'r.-1.0.mca',b'late change')
            if when=='destination-verified' and mode=='latesubdir':(s/'empty').rename(s/'other-empty')
            if when=='copied' and mode=='interrupt':raise RuntimeError('injected before verification')
          try:
            if mode:
              with self.assertRaises((C.Hold,OSError,ValueError,RuntimeError)):C.clone(rd,before,layout,uid,test_hook=hook)
              if mode=='used':self.assertEqual((t/'quarantine'/'keep').read_bytes(),b'prior unfinished; do not overwrite')
              if mode=='interrupt':
                with self.assertRaises(C.Hold):C.clone(rd,before,layout,uid)
            else:
              rec=C.clone(rd,before,layout,uid)
              self.assertEqual(before,seal(rd));self.assertEqual(rec['inventory_sha256'],before)
              with C.fd('origin',C.DIR,rd) as so,C.fd(t/'quarantine',C.DIR) as dd:
                sr,_,si=C.scan(so);dr,_,di=C.scan(dd)
                self.assertEqual(sr,dr);self.assertFalse(si&di)
              for f in (t/'quarantine').rglob('*'):
                if f.is_file():self.assertNotEqual(f.stat().st_ino,(s/f.relative_to(t/'quarantine')).stat().st_ino)
              with self.assertRaises(C.Hold):C.clone(rd,before,layout,uid)
          finally:
            if kid:kid.stdin.close();kid.stdout.close();kid.wait(timeout=3)
 def test_synthetic_positive_fixtures(self):
    for layout in [40,41]:
      with self.subTest(layout=layout):self.case(layout=layout)
 def test_refusals(self):
    for mode in ['wrongroot','missinglock','locksymlink','sessionbusy','sourcechanged','wronglayout','wronguuid','symlink','hardlink','externalhardlink','scratchlink','origlink','used','fifo','unsafe','oversize','totalsize','nfiles','depth','mutate','lockreplace','swapsrc','swapdest','corruptcopy','extrasrc','latedest','lateguard','latesource','latesubdir','interrupt']:
      with self.subTest(mode=mode):self.case(mode)
if __name__=='__main__':unittest.main()
