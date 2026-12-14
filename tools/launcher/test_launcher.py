import sys, tempfile, unittest, zipfile
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent))
import mineflux_launcher as m

class LauncherTests(unittest.TestCase):
    def test_pack(self):
        p=m.pack("21.1.244")
        self.assertEqual({c["uid"]:c["version"] for c in p["components"]},{"net.minecraft":"1.21.1","net.neoforged":"21.1.244"})
    def test_cfg(self):
        raw="name=MineFlux\nMaxMemAlloc=6000\nOverrideMemory=false\nOther=abc\n"
        result=m.set_cfg(raw,1536)
        self.assertIn("Other=abc\n",result)
        self.assertEqual(result.count("MaxMemAlloc="),1)
        self.assertIn("MaxMemAlloc=1536\n",result)
    def test_profiles(self):
        h={"arch":"64 bits","cores":4,"ram":7.89,"cpu":"i5","gl":{"core":True,"version":"4.6","renderer":"NVIDIA"}}
        self.assertEqual(m.choose(h,"AUTOMÁTICO",True),("MÉDIO",3072,{"sodium","lithium","ferritecore"}))
        h["gl"]["version"]="3.3"
        self.assertEqual(m.choose(h,"AUTOMÁTICO",True),("MÍNIMO",3072,{"lithium","ferritecore"}))
        h["gl"].update(version="1.1",core=False)
        with self.assertRaises(ValueError):m.choose(h,"AUTOMÁTICO",True)
    def test_world_copy(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)
            src=root/"old";src.mkdir();(src/"level.dat").write_bytes(b"world")
            instance=root/"instance";instance.mkdir()
            dst=m.copy_world(src,instance)
            self.assertEqual((dst/"level.dat").read_bytes(),b"world")
            self.assertTrue((src/"level.dat").exists())
            with self.assertRaises(ValueError):m.copy_world(src,instance)
    def test_plan_and_restore(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);jar=root/"mineflux-test.jar"
            with zipfile.ZipFile(jar,"w") as z:z.writestr("META-INF/neoforge.mods.toml",'[[mods]]\nmodId="mineflux"\n')
            instance=root/"instance"
            changes=m.plan(instance,jar,"MÍNIMO",1536,set())
            instance.mkdir()
            m.perf.transaction(instance,changes)
            self.assertTrue((instance/"minecraft"/"mods"/jar.name).is_file())
            world=instance/"minecraft"/"saves"/"x";world.mkdir(parents=True);(world/"level.dat").write_bytes(b"keep")
            m.restore_latest(instance)
            self.assertEqual((world/"level.dat").read_bytes(),b"keep")
            self.assertFalse((instance/"minecraft"/"mods"/jar.name).exists())
    def test_no_path_escape(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)
            with self.assertRaises(ValueError):m.safe_path(root/".."/"outside",root)


    def test_dev_command(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)/"test with spaces"
            args,env=m.dev_test_command(root,1536)
            self.assertEqual(args[-1],"runPerformanceTest")
            self.assertEqual(env["MINEFLUX_DEV_TEST_DIR"],str(root.resolve()))
            self.assertEqual(env["MINEFLUX_DEV_TEST_HEAP"],"1536")
            with self.assertRaises(ValueError):m.dev_test_command(root,99999)
    def test_dev_plan_and_restore(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)/"test"
            root.mkdir()
            world=root/"saves"/"old"
            world.mkdir(parents=True);(world/"level.dat").write_bytes(b"keep")
            changes=m.plan_dev_test(root,"MÍNIMO",set())
            self.assertTrue(all(p not in world.parents and p!=world for p in changes))
            self.assertNotIn(root/"instance.cfg",changes)
            m.perf.transaction(root,changes)
            self.assertTrue((root/"options.txt").is_file())
            m.restore_latest(root,dev=True)
            self.assertFalse((root/"options.txt").exists())
            self.assertEqual((world/"level.dat").read_bytes(),b"keep")
    def test_dev_import(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);src=root/"old";src.mkdir();(src/"level.dat").write_bytes(b"world")
            dst=m.copy_world(src,root/"dev",dev=True)
            self.assertEqual(dst,root/"dev"/"saves"/"old")
            self.assertEqual((src/"level.dat").read_bytes(),b"world")
            with self.assertRaises(ValueError):m.copy_world(src,root/"dev",dev=True)
    def test_dev_duplicate_mineflux(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);mods=root/"mods";mods.mkdir()
            with zipfile.ZipFile(mods/"mineflux.jar","w") as z:z.writestr("META-INF/neoforge.mods.toml",'[[mods]]\nmodId="mineflux"\n')
            with self.assertRaises(ValueError):m.plan_dev_test(root,"MÍNIMO",set())

if __name__=="__main__":unittest.main()
