#!/usr/bin/env python3
"""Fail-closed overlay contract; no Gradle/runtime or production changes."""
import tempfile,unittest,sys,shutil
from pathlib import Path
import prepare_overlay as p
BASE=Path(sys.argv.pop(1)).resolve();DRAFT=Path(sys.argv.pop(1)).resolve()
class PatchContract(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory(prefix="mineflux-cf-runtime-test-")
        self.root=Path(self.tmp.name);self.base=self.root/"base";self.draft=self.root/"draft"
        self.base.mkdir();self.draft.mkdir()
        for rel in p.DIGESTS:
            dest=self.base/rel;dest.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(BASE/rel,dest)
        dest=self.draft/p.NEW;dest.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(p.draft_source(DRAFT),dest)
        self.parent=self.root/"mineflux-cf-runtime-fresh";self.parent.mkdir()
        self.target=self.parent/"project"
    def tearDown(self):self.tmp.cleanup()
    def refusal(self,msg):
        with self.assertRaisesRegex(ValueError,msg):p.validate(self.base,self.draft,self.target)
        self.assertFalse(self.target.exists())
    def test_valid_inputs(self):
        p.validate(self.base,self.draft,self.target);self.assertFalse(self.target.exists())
    def test_mutated_base(self):
        with (self.base/p.LEASE).open("ab") as f:f.write(b"\nchanged")
        self.refusal("base blob mismatch")
    def test_mutated_draft(self):
        with (self.draft/p.NEW).open("ab") as f:f.write(b"\nchanged")
        self.refusal("pure draft generator mismatch")
    def test_existing_dimension(self):
        d=self.base/"src/main/resources/data/mineflux/dimension/mines_v2.json";d.parent.mkdir(parents=True);d.write_text("{}")
        self.refusal("registered dimension")
    def test_existing_target(self):
        self.target.mkdir()
        with self.assertRaisesRegex(ValueError,"new disposable"):p.validate(self.base,self.draft,self.target)
        self.assertEqual(list(self.target.iterdir()),[])
    def test_wrong_target_name(self):
        self.target=self.parent/"existing-world"
        self.refusal("new disposable")
    def test_source_tree_destination(self):
        parent=self.base/"mineflux-cf-runtime-danger";parent.mkdir()
        self.target=parent/"project"
        self.refusal("no mutation")
    def test_symlink_parent(self):
        link=self.root/"mineflux-cf-runtime-link"
        link.symlink_to(self.parent,target_is_directory=True)
        with self.assertRaisesRegex(ValueError,"symlink parent"):
            p.prepare(self.base,self.draft,link/"project")
        self.assertFalse(self.target.exists())
    def test_duplicate_replacement(self):
        with self.assertRaisesRegex(ValueError,"unexpected replacement count"):p.exact("aa","a","b")
if __name__=="__main__":unittest.main()
