#!/usr/bin/env python3
"""Checks overlay transformation and invalid-SHA refusal, not Minecraft runtime."""
from pathlib import Path
import os,sys,subprocess,tempfile,unittest,hashlib
ROOT=Path(__file__).resolve().parents[3]
sys.dont_write_bytecode=True
sys.path.insert(0,str(ROOT/'tools/fixtures/trial_direct_upgrade'))
from prepare_overlay import transform,prepare
OLD=Path(sys.argv.pop(1)).resolve()
BASE=OLD.read_text()
WITNESS=ROOT/'tools/fixtures/trial_direct_upgrade/DirectTrialUpgradeWitness.java'
class OverlayTest(unittest.TestCase):
    def test_transform_contract(self):
        patch=transform(BASE)
        self.assertIn('Set.of("1","2","3").contains(phase)',patch)
        self.assertIn('DirectTrialUpgradeWitness.start(server,phase)',patch)
        self.assertLess(patch.index('DirectTrialUpgradeWitness.start(server,phase)'),patch.index('HubManager.ensureBuilt(server)'))
        self.assertEqual(patch.count('DirectTrialUpgradeWitness.playerMatches("owner",owner,3)'),2)
        self.assertIn('DirectTrialUpgradeWitness.capturePlayer("owner",owner,3)',patch)
        self.assertIn('DirectTrialUpgradeWitness.captureCandidatePlayer("owner",owner,3)',patch)
        for who,n in [('owner',1),('peer',2)]:
            self.assertIn(f'{who}=restore(DirectTrialUpgradeWitness.savedLevel(server,{who}Record),{n},{who}Record);',patch)
            self.assertIn(f'DirectTrialUpgradeWitness.restoredLocation("{who}",{who});',patch)
            self.assertIn(f'var {who}Record=DirectTrialUpgradeWitness.readActor("{who}");',patch)
        self.assertNotIn('restore("3".equals(phase)?sanctuary:trial',patch)
        self.assertLess(patch.index('Path.of("fixture-owner-054.nbt")'),patch.rindex('station(owner);view(owner);'))
        self.assertIn('finish("PASSED-"+phase,"3".equals(phase)?"INFINITY_TRIAL_CANDIDATE_REOPEN_OK',patch)
        self.assertIn('DirectTrialUpgradeWitness.monitorSanctuary(sanctuary)',patch)
        for text in ['rank(owner,0);station(owner);send(owner,request(owner,"none"));',
                     'check(sawMark,"positive outcome physically confirmed even for replay");',
                     'check(marks(owner)==3&&marks(peer)==0,"both route marks and no bystander mark");',
                     'NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(p));',
                     'check(TrialService.engaged(owner)&&inTrial(owner),"interrupt active attempt at shutdown");']:
            self.assertEqual(patch.count(text),BASE.count(text))
            self.assertGreater(BASE.count(text),0,text)
        self.assertEqual(transform(BASE),patch)
    def test_both_phases_use_actual_saved_location_and_transport_closes(self):
        source=transform(BASE)
        for who in ['owner','peer']:
            self.assertEqual(source.count(f'DirectTrialUpgradeWitness.captureLocation("{who}",{who});'),2)
            self.assertLess(source.index(f'DirectTrialUpgradeWitness.restoredLocation("{who}",{who});'),source.index('login(owner);login(peer);'))
        for token in ['raw.contains("Dimension",Tag.TAG_STRING)','raw.contains("Pos",Tag.TAG_LIST)',
                      'witness.getString("Dimension").equals(raw.getString("Dimension"))',
                      'witness.get("Pos").equals(raw.get("Pos"))','location(p).equals(read(locationPath']:
            self.assertIn(token,WITNESS.read_text())
        if 'closeFixtureChannel();' in BASE:
            finish=source[source.index('private static void finish('):source.index('public static void run(')]
            self.assertLess(finish.index('DirectTrialUpgradeWitness.finish('),finish.index('closeFixtureChannel();'))
            self.assertLess(finish.index('closeFixtureChannel();'),finish.index('Files.writeString(Path.of(file)'))
    def test_missing_or_ambiguous_fails_closed(self):
        anchor='            sanctuary=server.getLevel(SanctuaryWorld.LEVEL);trial=server.getLevel(TrialWorld.DIMENSION);'
        for bad in [BASE.replace(anchor,'// missing anchor'),BASE.replace(anchor,anchor+'\n'+anchor)]:
            with self.assertRaisesRegex(ValueError,'missing/ambiguous'):
                transform(bad)
    def test_prepare_only_disposable_project_and_old_not_edited(self):
        sha=hashlib.sha256(OLD.read_bytes()).digest()
        with tempfile.TemporaryDirectory(prefix='trial-direct-053-054-') as d:
            p=Path(d)/'seed';pkg=p/'src/main/java/br/com/mineflux/trial';pkg.mkdir(parents=True)
            with self.assertRaisesRegex(ValueError,'guarded disposable'):prepare(OLD,p,WITNESS)
            (p/'overlay.guard').write_text('MINEFLUX_DIRECT_053_054_OVERLAY')
            main=p/'src/main/java/br/com/mineflux/MineFlux.java';main.write_text('        TrialService.register(NeoForge.EVENT_BUS);\n')
            (p/'build.gradle').write_text('// test\n')
            prepare(OLD,p,WITNESS)
            self.assertEqual((pkg/'TrialLifecycleSmoke.java').read_text(),transform(BASE))
            self.assertEqual((pkg/'DirectTrialUpgradeWitness.java').read_bytes(),WITNESS.read_bytes())
            self.assertIn('directtrialversionupgrade',(p/'build.gradle').read_text().lower())
            with self.assertRaises(ValueError):prepare(OLD,p,WITNESS)
        self.assertEqual(hashlib.sha256(OLD.read_bytes()).digest(),sha)
    def test_no_implicit_sha_or_short_commit(self):
        for old in ['', '934d0b41','a'*39,'g'*40]:
            e=os.environ.copy();e['MINEFLUX_053_SHA']=old
            r=subprocess.run(['bash',str(ROOT/'tools/test_trial_v053_upgrade.sh'),str(ROOT)],env=e,text=True,capture_output=True)
            self.assertEqual(r.returncode,2)
            self.assertIn('full official 0.53.0 commit SHA',r.stderr)
if __name__=='__main__':unittest.main(verbosity=2)
