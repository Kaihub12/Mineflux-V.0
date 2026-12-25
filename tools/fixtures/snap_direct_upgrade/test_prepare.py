"""Static setup/anchor checks. Not a real NeoForge test."""
import subprocess
import tempfile
from pathlib import Path
import shutil
import hashlib
import unittest
import sys
sys.dont_write_bytecode=True
from prepare import prepare

QA=Path(__file__).resolve().parent
OLD=Path(sys.argv.pop(1)).resolve()
CANDIDATE=Path(sys.argv.pop(1)).resolve()

def setup_copy(src,proj,seed):
    p=proj/'src/main/java/br/com/mineflux'
    (p/'mine').mkdir(parents=True)
    shutil.copyfile(src/'build.gradle',proj/'build.gradle')
    for name in ('MineFlux.java','net/InfinityNet.java','net/SnapNet.java'):
        (p/name).parent.mkdir(parents=True,exist_ok=True)
        shutil.copyfile(src/'src/main/java/br/com/mineflux'/name,p/name)
    if seed:
        shutil.copyfile(src/'tools/fixtures/estalo/SnapWaveSmoke.java',p/'mine/SnapWaveSmoke.java')

class SetupTest(unittest.TestCase):
    def test_historical_fixture_setup_and_conservation(self):
        oracle=OLD/'tools/fixtures/estalo/SnapWaveSmoke.java'
        historical=oracle.read_text()
        digest=hashlib.sha256(oracle.read_bytes()).digest()
        with tempfile.TemporaryDirectory(prefix='snap-direct-054-055-') as d:
            s=Path(d)/'snap-wave-historical/project';u=Path(d)/'upgrade'
            setup_copy(OLD,s,True);setup_copy(CANDIDATE,u,False)
            w=s/'snap-wave-world';w.mkdir()
            (w/'disposable.guard').write_text('MINEFLUX_SNAP_QA_ONLY')
            (w/'direct-upgrade.guard').write_text('test-guard-not-a-runtime-pin')
            subprocess.run([sys.executable,str(OLD/'tools/fixtures/estalo/prepare_snap_fixture.py'),str(s)],check=True)
            prepare(s,u,QA)
            actual=(s/'src/main/java/br/com/mineflux/mine/SnapWaveSmoke.java').read_text()
            self.assertEqual(actual.replace('\n            SnapUpgradeSeed.capture(server,actor,peer,center,nearFull.keySet());',''),historical)
            for p,name in ((s,'SnapUpgradeSeed'),(u,'SnapUpgradeCandidate')):
                self.assertIn('public final class '+name,(p/'src/main/java/br/com/mineflux/mine'/f'{name}.java').read_text())
                main=(p/'src/main/java/br/com/mineflux/MineFlux.java').read_text()
                self.assertIn(name+'::start',main);self.assertIn(name+'::tick',main)
            self.assertNotIn('SnapUpgradeCandidate',(s/'src/main/java/br/com/mineflux/MineFlux.java').read_text())
        self.assertEqual(hashlib.sha256(oracle.read_bytes()).digest(),digest)
    def test_no_pin(self):
        with tempfile.TemporaryDirectory(prefix='snap-pin-missing-') as d:
            r=subprocess.run(['bash',str(QA.parents[1]/'test_snap_v054_upgrade.sh'),d],capture_output=True,text=True)
            self.assertEqual(r.returncode,2)
            self.assertIn('Missing verified',r.stderr)
    def test_internal_pin_only_and_ancestry(self):
        # This is a disposable synthetic Git repo, not a source/release pin.
        with tempfile.TemporaryDirectory(prefix='snap-test-tag-') as d:
            root=Path(d)
            def git(*args):
                return subprocess.check_output(['git','-C',d,'-c','user.name=QA','-c','user.email=qa@example.invalid',*args],text=True).strip()
            git('init','-q')
            (root/'gradle.properties').write_text('mod_version=0.55.0\n')
            git('add','gradle.properties');git('commit','-qm','synthetic candidate')
            commit=git('rev-parse','HEAD')
            unrelated=git('commit-tree',git('rev-parse','HEAD^{tree}'),'-m','synthetic unrelated')
            (root/'tools').mkdir()
            pin=root/'tools/qa_054_release_sha';pin.write_text(commit+'\n')
            # A public release-shaped tag is expressly not a fallback.
            git('tag','v0.54.0',commit)
            gate=QA.parents[1]/'test_snap_v054_upgrade.sh'
            def check_refusal(expected):
                r=subprocess.run(['bash',str(gate),d],capture_output=True,text=True)
                self.assertEqual(r.returncode,2,r.stderr)
                self.assertIn(expected,r.stderr)
                self.assertFalse((root/'build').exists())
            check_refusal('Verified internal 0.54 tag missing')
            git('tag','qa/mineflux-0.54.0-verified',unrelated)
            check_refusal('Verified internal 0.54 tag missing')
            pin.write_text(unrelated+'\n')
            check_refusal('not descended from the verified 0.54 checkpoint')

    def test_receipt_oracle_uses_old_meaning_not_candidate_decoder(self):
        witness=(QA/'SnapUpgradeWitness.java').read_text()
        candidate=(QA/'SnapUpgradeCandidate.java').read_text()
        capture=witness[witness.index('static void captureOld('):witness.index('static void checkMinedWorld(')]
        self.assertIn('freezeHistoricSemantics(post,afterPeer);',capture)
        self.assertIn('SnapUpgradeWorlds.seed()&&old.round().pending()',witness)
        self.assertNotIn('freezeHistoricSemantics(',candidate)
        self.assertIn('Profile.CODEC.encodeStart(NbtOps.INSTANCE,p).getOrThrow().copy()',witness)
        for field in ('roundId','coins','payout','used','resources','experience','activeGear','tier','sold','canonical'):
            self.assertIn('"'+field+'"',witness)
        self.assertIn('Math.addExact(oldPending.getLong("coins"),historicPay)',candidate)
        first=candidate.index('MineManager.sell(owner,historicId);')
        self.assertLess(candidate.index('semanticMatch(prior,reopened?oldSold:oldPending'),first)
        self.assertLess(candidate.index('semanticMatch(peerPrior,oldPeer,"historical peer")'),first)
        self.assertEqual(candidate.count('MineManager.sell(owner,historicId);'),2)
        self.assertIn('semanticMatch(Profile.of(owner),oldSold,"owner after sale")',candidate)
        self.assertIn('semanticMatch(Profile.of(owner),oldSold,"owner after replay")',candidate)
        self.assertIn('semanticMatch(Profile.of(peer),oldPeer,"peer after replay")',candidate)
        self.assertIn('Files.readAllBytes(SnapUpgradeWitness.profile(owner))',candidate)
if __name__=='__main__': unittest.main(verbosity=2)
