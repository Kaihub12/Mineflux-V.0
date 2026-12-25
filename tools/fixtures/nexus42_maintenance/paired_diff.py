#!/usr/bin/env python3
"""Report overlap/exclusive raw diffs; intentionally no classification as 'vanilla'."""
import json,sys
from pathlib import Path
report={}
a,b=Path(sys.argv[1]),Path(sys.argv[2])
for phase in ('exercise','reopen'):
    control=json.loads((a/f'legacy-raw-diff-{phase}.json').read_text())
    freeze=json.loads((b/f'legacy-raw-diff-{phase}.json').read_text())
    report[phase]={"common_changed_paths":sorted(set(control)&set(freeze)),
        "only_control_changed_paths":sorted(set(control)-set(freeze)),
        "only_freeze_changed_paths":sorted(set(freeze)-set(control)),
        "same_after_hash":[p for p in sorted(set(control)&set(freeze)) if control[p]["after"]==freeze[p]["after"]],
        "interpretation":"Raw diff, cause not attributed. Includes intentional probe setup and possibly vanilla IO."}
with Path(sys.argv[3]).open('x') as f:json.dump(report,f,indent=2)
