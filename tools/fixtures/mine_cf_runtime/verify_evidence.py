"""Validate all expected native outcomes. Text alone is not proof the JVM ran."""
from pathlib import Path
import re,sys
IDS=(6,7)
STATES=('full','half','empty','regen')
EXPECTED={(i,s) for i in IDS for s in STATES}
def fail(s): raise ValueError(s)
def validate_marker(text):
    lines=text.splitlines()
    if len(lines)!=9 or not re.fullmatch(r'MINEFLUX_CF_DEDICATED_OK assertions=[1-9][0-9]*',lines[0]):fail('missing header or wrong line count')
    seen=set()
    for line in lines[1:]:
        m=re.fullmatch(r'mine=(6|7) ore=(full|half|empty|regen) quick=(\d+) lower=(\d+) peer=(\d+) return=(\d+) worstUseful=(\d+) useful=(\d+) totalReviewed=(\d+)',line)
        if not m:fail('unrecognized runtime result')
        i=int(m[1]);key=(i,m[2]);quick,entry,peer,rt,worst,gallery,total=map(int,m.groups()[2:])
        if key in seen:fail('duplicated mine/state')
        seen.add(key)
        if (gallery,total)!=( (59,61) if i==6 else (71,73)):fail('wrong deck')
        if (quick,entry,peer,rt,worst)!=((6,27,25,29,30) if i==6 else (6,25,27,34,33)):fail('frozen route distances')
    if seen!=EXPECTED:fail('missing mine/state')
def check(root):
    w=root/'project/mine-cf-qa-world';validate_marker((w/'MINEFLUX_CF_DEDICATED_OK').read_text())
    if (w/'MINEFLUX_CF_REOPEN_OK').read_text()!='MINEFLUX_CF_REOPEN_OK':fail('missing reopen witness')
    if (w/'MINEFLUX_CF_ENTITY_SEEDED').read_text()!='MINEFLUX_CF_ENTITY_SEEDED':fail('missing entity seed')
    if not (w/'world/dimensions/mineflux/mines_v2/entities/r.4.0.mca').stat().st_size:fail('empty entity region')
    vr=(root/'verify.log').read_text();rr=(root/'reopen.log').read_text()
    for i in IDS:
        y=112 if i==6 else 114
        if vr.count(f'CF_DECK_GUARD_NEGATIVES_OK y={y} negatives=6')!=4 or rr.count(f'CF_DECK_GUARD_NEGATIVES_OK y={y} negatives=6')!=1:fail('missing or duplicate original deck control')
        for s in STATES:
            if vr.count(f'CF_HISTORICAL_PIT_PROBE mine={i} ore={s} ')!=1:fail('missing or duplicate physical pit probe')
        if vr.count(f'CF_REAL_MASK_CYCLE1_OK mine={i} slots=3444 static_preserved=true ')!=1:fail('missing or duplicate actual cycle1')
        if rr.count(f'CF_HISTORICAL_PIT_PROBE mine={i} ore=reopen ')!=1 or rr.count(f'CF_REOPEN_CYCLE1_OK mine={i} slots=3444 static_preserved=true deck={61 if i==6 else 73}')!=1:fail('missing or duplicate reopen evidence')
    print('CF_NATIVE_EVIDENCE_COMPLETE mine_ids=6,7 states=8 after_reopen=2')
if __name__=='__main__':check(Path(sys.argv[1]))
