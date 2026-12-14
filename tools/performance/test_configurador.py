import unittest, tempfile, json
from pathlib import Path
from mineflux_configurador import *

class Tests(unittest.TestCase):
    def test_heap(self):
        self.assertEqual(heap(4,'MÁXIMO'),1536)
        self.assertEqual(heap(8,'MÉDIO'),3072)
        self.assertEqual(heap(16,'MÁXIMO'),5120)
        self.assertEqual(heap(2,'MÍNIMO'),0)
    def test_auto(self):
        h={'ram':4,'cores':2,'cpu':'Celeron','gl':{'version':'4.6','renderer':'Intel HD','core':True}}
        self.assertEqual(auto_profile(h),'MÍNIMO')
        h.update(ram=16,cores=6,cpu='Ryzen',gl={'version':'4.6','renderer':'Radeon RX 7600','core':True})
        self.assertEqual(auto_profile(h),'MÉDIO')
        h['gl']['renderer']='llvmpipe'; self.assertEqual(auto_profile(h),'MÍNIMO')
    def test_options(self):
        out,missing=edit_options('renderDistance:12\r\nunknown:value\r\nrenderClouds:weird\r\n','MÍNIMO')
        self.assertEqual(out,'renderDistance:4\r\nunknown:value\r\nrenderClouds:weird\r\n'); self.assertIn('renderClouds',missing)
    def test_mineflux_config(self):
        raw='particleIntensity = 2 # efeito\r\nnexusMotion=true\r\ncontextTutorial=true\r\n[other]\r\nnexusMotion=true\r\n'
        out,skipped=edit_mineflux_config(raw,'MÍNIMO')
        self.assertEqual(out,'particleIntensity = 0 # efeito\r\nnexusMotion=false\r\ncontextTutorial=true\r\n[other]\r\nnexusMotion=true\r\n')
        self.assertIn('nexusMinimap',skipped)
    def test_mineflux_config_invalid(self):
        with self.assertRaises(ValueError): edit_mineflux_config('particleIntensity = [','MÍNIMO')
    def test_java_args(self):
        self.assertEqual(java_args('-Xmx4G -Xms2G -XX:+UseG1GC',1536),'-Xms256M -XX:+UseG1GC -Xmx1536M')
        self.assertEqual(java_args(None,1536),'-Xmx1536M')
    def test_backup(self):
        with tempfile.TemporaryDirectory() as d:
            r=Path(d); a=r/'a'; b=r/'b'; c=r/'c'; a.write_bytes(b'old'); c.write_bytes(b'oldc')
            backup=transaction(r,{a:b'new',b:b'created',c:None})
            self.assertEqual(a.read_bytes(),b'new'); self.assertFalse(c.exists())
            restore(backup,r); self.assertEqual(a.read_bytes(),b'old'); self.assertFalse(b.exists()); self.assertEqual(c.read_bytes(),b'oldc')
    def test_conflict(self):
        with tempfile.TemporaryDirectory() as d:
            r=Path(d); a=r/'a'; a.write_bytes(b'old'); backup=transaction(r,{a:b'new'}); a.write_bytes(b'other')
            with self.assertRaises(ValueError): restore(backup,r)
            self.assertEqual(a.read_bytes(),b'other'); restore(backup,r,force=True); self.assertEqual(a.read_bytes(),b'old')
            self.assertEqual(len(list((r/'.mineflux-backups').iterdir())),2)
    def test_profile(self):
        with tempfile.TemporaryDirectory() as d:
            r=Path(d); p=r/'launcher_profiles.json'; p.write_text(json.dumps({'profiles':{'a':{'lastVersionId':'neoforge-21.1.200'},'b':{'lastVersionId':'1.21.1'}}}))
            _,profiles=profile_list(p); self.assertEqual(list(profiles),['a']); self.assertEqual(instance_for(profiles['a'],p),r)
    def test_mod_ids(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'test.jar'
            with zipfile.ZipFile(p,'w') as z: z.writestr('META-INF/neoforge.mods.toml','[[mods]]\nmodId="mineflux"\n')
            self.assertEqual(mod_ids(p),{'mineflux'})
if __name__=='__main__': unittest.main()
