import tempfile, unittest
from pathlib import Path
from fixture import *
class Tests(unittest.TestCase):
    def test_generated_witness_outside_mixin_owner(self):
        with tempfile.TemporaryDirectory() as tmp:
            src=Path(tmp)
            (src/"java/br/com/mineflux").mkdir(parents=True)
            (src/"resources").mkdir()
            install_gate(src)
            cfg=json.loads((src/"resources/mineflux.noopenqa.mixins.json").read_text())
            owner=cfg["package"]
            self.assertEqual(cfg["mixins"],["CreateLevelsGate"])
            self.assertIs(cfg["required"],True)
            self.assertEqual(cfg["injectors"]["defaultRequire"],1)
            witness="br.com.mineflux.noopenqa.NoOpenWitness"
            self.assertFalse(witness.startswith(owner+"."),"fixture's ordinary class is owned by Mixin")
            def generated(fqcn):
                file=src/"java"/(fqcn.replace(".","/")+".java")
                body=file.read_text()
                self.assertRegex(body,r"(?m)^package "+re.escape(fqcn.rpartition(".")[0])+r";$")
                return body
            hook=generated(owner+".CreateLevelsGate")
            self.assertIn("import "+witness+";",hook)
            self.assertIn("NoOpenWitness.beforeLevels(",hook)
            self.assertRegex(generated(witness),r"public static void beforeLevels\(")

    def test_real_aborted_first_boot_is_not_success(self):
        # Exact, reduced strace excerpt from run 51870880368 (artifact 17882091269,
        # full ZIP sha256 9307a71de395bcc79ec6cdb42cdad0949237413767bac2771b9558c72aa643e0).
        # The only nonce operations were stats. The JVM never reached PRE_PID;
        # neither world lock nor level.dat was observed. A report parser must not certify this.
        tr=FIXTURE/"fresh_51870880368.trace.txt"
        base=Path("/home/runner/work/_temp/nexus42-no-open-ygbroaak")
        for pid in [None,2907]:
            with self.subTest(pid=pid), self.assertRaisesRegex(ValueError,"missing exact world lock/save/nonce evidence"):
                trace_checks(tr,"cold-unused-for-excerpt",base/"fresh/world",base/"candidate",
                             "25643ec2ca4d4ad08fc7877bad7007d9",pid,True)

    def test_path_cases(self):
        for l in ['openat(AT_FDCWD, "/tmp/x/world/dimensions/mineflux/hub/region/r.0.0.mca", O_RDONLY) = -1 ENOENT',
                  'statx(33</tmp/world/dimensions/mineflux/mines>, "data",...)= -1 EACCES',
                  'openat(14</tmp/world/dimensions/mineflux>, "hub/sensor.dat", O_RDONLY) = 42',
                  'openat(AT_FDCWD, "mineflux/mines", O_RDONLY)=1',
                  'openat(AT_FDCWD, "/tmp/cold-123/synthetic", O_RDWR)=1',
                  'openat(77</tmp/s/world/dimensions/mineflux>, "mines_v2/../mines/data", O_RDONLY)=9',
                  'openat(77</tmp/s/world/dimensions>, "./mineflux/../mineflux/hub/", O_RDONLY)=9',
                  'openat(AT_FDCWD,"/tmp/s/world/dimensions/mineflux/./hub/data",O_RDONLY)=9',
                  'statx(39</tmp/s/world/dimensions>, "mineflux//hub/data",...)=9']:
            self.assertTrue(forbidden_trace(l,"cold-123","/tmp/world/dimensions"),l)
        for l in ['openat(AT_FDCWD,"/tmp/world/dimensions/mineflux/mines_v2/region/a",O_RDONLY)=1',
                  'newfstatat(77</tmp/s/candidate/src/main/java/br/com/mineflux>, "hub", ...)=1']:
            self.assertFalse(forbidden_trace(l,"cold-123"),l)
    def test_trace_exact_world(self):
        with tempfile.TemporaryDirectory() as tmp:
            p=Path(tmp)/"trace";p.write_text("")
            args=(p,"cold-x",Path("/here/game/world"),Path("/here/candidate"),"abc",99,True)
            with self.assertRaises(ValueError):trace_checks(*args)
            good=('99 execve("/opt/java",["x"],...) = 0\n'
                '99 chdir("/here/game") = 0\n'
                '99 openat(AT_FDCWD,"world/session.lock", O_CREAT) = 3\n'
                '99 openat(AT_FDCWD,"world/level.dat", O_CREAT) = 4\n'
                '99 openat(AT_FDCWD,"NOOPEN-abc", O_RDONLY) = 5\n'
                '99 +++ exited with 0 +++\n')
            p.write_text(good);trace_checks(*args)
            for bad in [good.replace('world/session.lock','/other/session.lock'),good.replace('NOOPEN-abc','NOOPEN-xyz'),
                        good.replace('99 +++ exited with 0 +++\n',''),
                        good.replace('99 +++','99 statx(7</here/game/world/dimensions>, "mineflux/hub", ...) = -1 ENOENT\n99 +++')]:
                p.write_text(bad)
                with self.assertRaises(ValueError):trace_checks(*args)
    def test_trace_clone_cwd(self):
        with tempfile.TemporaryDirectory() as tmp:
            p=Path(tmp)/"trace"
            p.write_text('99 execve("/opt/java",["x"],...) = 0\n99 clone(child_stack=NULL, flags=CLONE_FS|CLONE_VM) <unfinished ...>\n'
                         '100 chdir("/here/game") = 0\n99 <... clone resumed>) = 100\n'
                         '99 openat(AT_FDCWD,"world/session.lock", O_CREAT) = 3\n100 openat(AT_FDCWD,"world/level.dat", O_CREAT) = 4\n'
                         '100 openat(AT_FDCWD,"NOOPEN-abc", O_RDONLY) = 5\n100 +++ exited with 0 +++\n99 +++ exited with 0 +++\n')
            trace_checks(p,"cold-x",Path("/here/game/world"),Path("/start"),"abc",99,True)
    def test_worker_lineage_not_spoofed(self):
        with tempfile.TemporaryDirectory() as tmp:
            p=Path(tmp)/"trace"
            legitimate=('1 execve("/usr/bin/bash",["x"],...) = 0\n1 clone(flags=SIGCHLD) = 99\n'
                '99 execve("/opt/java",["x"],...) = 0\n'
                '99 openat(AT_FDCWD,"/here/game/world/session.lock", O_CREAT) = 3\n'
                '99 openat(AT_FDCWD,"/here/game/world/level.dat", O_CREAT) = 4\n'
                '99 openat(AT_FDCWD,"/here/game/NOOPEN-abc", O_RDONLY) = 5\n'
                '99 +++ exited with 0 +++\n1 +++ exited with 0 +++\n')
            args=(p,"cold-x",Path("/here/game/world"),Path("/here/candidate"),"abc",99,True)
            p.write_text(legitimate);trace_checks(*args)
            for bad in [legitimate.replace("99 openat", "5 openat").replace("99 +++", "5 +++ exited with 0 +++\n99 +++"),
                        legitimate.replace("99 openat","1 openat")]:
                p.write_text(bad)
                with self.assertRaises(ValueError):trace_checks(*args)
            p.write_text(legitimate);trace_checks(p,"cold-x",Path("/here/game/world"),Path("/here/candidate"),"abc",None,False)
            p.write_text(legitimate.replace("99 openat","1 openat"))
            with self.assertRaises(ValueError):trace_checks(p,"cold-x",Path("/here/game/world"),Path("/here/candidate"),"abc",None,False)
    def test_reject(self):
        with tempfile.TemporaryDirectory() as tmp:
            p=Path(tmp)/"log";n="2"*32;names=",".join(sorted(EXPECT|{"mineflux:mines"}))
            p.write_text(f"NOOPEN_QA|{n}|PRE_PID|99\nNOOPEN_QA|{n}|PRE_CREATE|{names}\nNOOPEN_QA|{n}|REGISTRY_REJECT|{names}\n")
            validate_reject(p,n,"mineflux:mines")
            with self.assertRaises(ValueError):validate_reject(p,n,"mineflux:hub")
            p.write_text(p.read_text()+f"NOOPEN_QA|{n}|LOAD|minecraft:overworld\n")
            with self.assertRaises(ValueError):validate_reject(p,n,"mineflux:mines")
    def test_positive_missing_or_false_payload(self):
        with tempfile.TemporaryDirectory() as tmp:
            p=Path(tmp)/"log";n="0"*32;names=",".join(sorted(EXPECT))
            good="".join(f"NOOPEN_QA|{n}|{k}|{v}\n" for k,v in [
                ("PRE_PID","99"),("PRE_CREATE",names),("TYPE_OK","mineflux:hub:nexus_v2,mines_v2,sanctuary"),("GATE_OK",names),
                *[("LOAD",k) for k in sorted(EXPECT)],("STARTED",names),("FORCED_SAVE","25")])+"Stopping server\nSaving worlds\n"
            p.write_text(good);validate_positive(p,n)
            for bad in [good.replace(f"NOOPEN_QA|{n}|LOAD|minecraft:overworld\n",""),
                        good.replace("|FORCED_SAVE|25","|FORCED_SAVE|0"),
                        good.replace("|TYPE_OK|mineflux:hub:nexus_v2,mines_v2,sanctuary","|TYPE_OK|other"),
                        good.replace("|GATE_OK|"+names,"|GATE_OK|"+names+",minecraft:overworld")]:
                p.write_text(bad)
                with self.assertRaises(ValueError):validate_positive(p,n)
    def test_guard(self):
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaises(ValueError):guard(Path(tmp))
if __name__=="__main__":unittest.main()
