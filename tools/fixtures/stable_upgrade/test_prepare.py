"""Static map discriminants, setup/guards only. No real server acceptance claim."""
import base64,gzip,hashlib,subprocess,sys,tempfile,unittest
from pathlib import Path
sys.dont_write_bytecode=True
from prepare import prepare
QA=Path(__file__).resolve().parent
OLD_MAIN=Path(sys.argv.pop(1)).resolve()
ROOT=Path(sys.argv.pop(1)).resolve()
CANDIDATE=ROOT/'src/main/java/br/com/mineflux/MineFlux.java'
class Setup(unittest.TestCase):
    def test_exact_old_and_current_bootstrap(self):
        for name,src in [('seed',OLD_MAIN),('upgrade',CANDIDATE)]:
            old=src.read_bytes()
            with tempfile.TemporaryDirectory(prefix='stable-direct-0481-055-') as d:
                project=Path(d)/name;main=project/'src/main/java/br/com/mineflux/MineFlux.java'
                (main.parent/'mine').mkdir(parents=True)
                main.write_bytes(old);(project/'build.gradle').write_text('// disposable')
                (project/'overlay.guard').write_text('MINEFLUX_STABLE_0481_055_OVERLAY')
                prepare(project,QA/'StableUpgradeSmoke.java')
                self.assertEqual(main.read_text().replace('\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.StableUpgradeSmoke::run);',''),old.decode().replace('\r\n','\n'))
                self.assertIn('stableVersionUpgrade',(project/'build.gradle').read_text())
                self.assertEqual((main.parent/'mine/StableUpgradeSmoke.java').read_bytes(),(QA/'StableUpgradeSmoke.java').read_bytes())
            self.assertEqual(src.read_bytes(),old)
    def test_required_stable_tag_fail_closed(self):
        with tempfile.TemporaryDirectory(prefix='stable-pin-missing-') as d:
            p=Path(d);(p/'gradle.properties').write_text('mod_version=0.55.0\n')
            r=subprocess.run(['bash',str(QA.parents[1]/'test_stable_v0481_upgrade.sh'),d],capture_output=True,text=True)
            self.assertEqual(r.returncode,2,r.stderr);self.assertIn('verified historical stable',r.stderr)
            self.assertFalse((p/'build').exists())
    def test_map_witness_discriminants(self):
        def grid(v,sha):
            p=ROOT/f'src/main/resources/mineflux/maps/nexus-v{v}.b64'
            raw=gzip.decompress(base64.b64decode(p.read_bytes()))
            self.assertEqual(hashlib.sha256(raw).hexdigest(),sha)
            k=len(raw)-257*257*128
            return raw[:k].decode().splitlines()[1:-1],raw[k:]
        a,ab=grid(39,'bdb26382a3c1d34bfe99617a6372853f04ce1dce7b4da2b6d66bd1633ac43ac5')
        b,bb=grid(40,'02e1ab7945a438ab88f1d3e7dfe66a8b6b1d4b9cdfa1ff57e289a0c62639a15d')
        for (x,y,z),old,new in [
            ((25,64,-7),'minecraft:deepslate_tiles','minecraft:tuff_bricks'),
            ((27,64,-3),'minecraft:ochre_froglight','mineflux:flux_garden_stone'),
            ((26,64,0),'minecraft:deepslate_tiles','minecraft:stripped_dark_oak_wood[axis=z]'),
            ((124,120,124),'minecraft:air','minecraft:air')]:
            i=(y*257+z+128)*257+x+128
            self.assertEqual(a[0 if ab[i]==255 else ab[i]],old);self.assertEqual(b[0 if bb[i]==255 else bb[i]],new)
    def test_receipt_oracle_frozen_in_old_process(self):
        fixture=(QA/'StableUpgradeSmoke.java').read_text()
        seed=fixture[fixture.index('private static void seedReceipt()'):fixture.index('private static void upgradeReceipt()')]
        upgrade=fixture[fixture.index('private static void upgradeReceipt()'):fixture.index('public static void run(')]
        self.assertIn('freezeHistoricSemantics(post,Profile.of(peer));',seed)
        self.assertNotIn('freezeHistoricSemantics(',upgrade)
        self.assertIn('Profile.CODEC.encodeStart(NbtOps.INSTANCE,p).getOrThrow().copy()',fixture)
        for field in ('roundId','coins','payout','used','resources','experience','activeGear','tier','sold','canonical'):
            self.assertIn('"'+field+'"',fixture)
        self.assertIn('Math.addExact(oldPending.getLong("coins"),historicPay)',upgrade)
        first=upgrade.index('MineManager.sell(p,historicId);')
        self.assertLess(upgrade.index('semanticMatch(profile,reopen()?oldSold:oldPending'),first)
        self.assertLess(upgrade.index('semanticMatch(Profile.of(peer),oldPeer,"historical peer")'),first)
        self.assertEqual(upgrade.count('MineManager.sell(p,historicId);'),2)
        self.assertIn('semanticMatch(Profile.of(p),oldSold,"owner after sale")',upgrade)
        self.assertIn('semanticMatch(Profile.of(p),oldSold,"owner after replay")',upgrade)
        self.assertIn('semanticMatch(Profile.of(peer),oldPeer,"peer after replay")',upgrade)
        self.assertIn('Files.readAllBytes(profile(OWNER))',upgrade)
if __name__=='__main__':unittest.main(verbosity=2)
