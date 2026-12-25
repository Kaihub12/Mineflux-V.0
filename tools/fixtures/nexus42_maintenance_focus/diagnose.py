"""Offline construction of a temporary trace-enabled harness from the exact reviewed QA base.
Only synthetic fixtures; strict candidate/historical/Oracle pins and preservation comparisons remain.
"""
from pathlib import Path
import tempfile,sys,shutil,hashlib,subprocess,os,json
assert __debug__
H=Path(__file__).resolve().parent
BASE=H.parent/'nexus42_maintenance_real'
OLD='a1beb0fce0ca5bfc154d15fa4c61008d4de6851c'
FILES=('run.py','closed_readback.py','MaintenanceNativeProbe.java','pins.json','synthetic_test.py','README.md')
def once(s,old,new):
    if s.count(old)!=1:raise ValueError('frozen anchor not unique: '+old[:70])
    return s.replace(old,new,1)
def build(base,out,verify=True):
    out.mkdir();root=Path(subprocess.check_output(['git','-C',str(BASE),'rev-parse','--show-toplevel'],text=True).strip()) if verify else None
    for name in FILES:
        b=(base/name).read_bytes()
        if verify:assert b==subprocess.check_output(['git','-C',str(root),'show',OLD+':tools/fixtures/nexus42_maintenance_real/'+name])
        (out/name).write_bytes(b)
    shutil.copyfile(H/'trace.py',out/'trace_v3.py')
    f=out/'closed_readback.py';s=f.read_text()
    s=once(s,'import sys,os,json','import trace_v3 as ft\nimport sys,os,json')
    capctx=""" seen['observed']={'guide':[],'queues':{},'records':{}}
 key=[''];rawregion=[None];cursor=[None];olddecode=api.decode_chunk
 def tracing_decode(payload,comp,cx,cz,kind,dimension):
    cursor[0]=(cx,cz,comp,payload)
    try:return olddecode(payload,comp,cx,cz,kind,dimension)
    finally:cursor[0]=None
 def capture_current():
    cx,cz,comp,b=cursor[0];k=key[0];capture_key=k+':'+str(cx)+','+str(cz)
    if capture_key not in seen['observed']['records']:
        seen['observed']['records'][capture_key]=ft.capture(rawregion[0],k,inv[k],cx,cz,comp,b)
    return capture_key"""
    s=once(s," key=['']",capctx)
    s=once(s,"    return originalRegion(SnapshotBytes", "    rawregion[0]=raw\n    return originalRegion(SnapshotBytes")
    s=once(s," api.terrain,api.entity_map,api.region=terrain", " api.decode_chunk=tracing_decode\n api.terrain,api.entity_map,api.region=terrain")
    s=once(s," finally:api.terrain,api.entity_map,api.region=originalTerrain", " finally:\n    api.decode_chunk=olddecode\n    api.terrain,api.entity_map,api.region=originalTerrain")
    s=once(s,'    if target is not None and dimension',"""    if dimension=='hub' and (cx,cz) in ft.WATCH:
        q=str(cx)+','+str(cz)
        assert q not in seen['observed']['queues'],'duplicate watched terrain chunk'
        seen['observed']['queues'][q]={'record_key':capture_current(),'fields':ft.terrain_fields(c)}
    if target is not None and dimension""")
    s=once(s,"        seen['guide'].append(", """        seen['observed']['guide'].append({'record_key':capture_current(),'file':key[0],'uuid':u,'opaque_nonces':details[u]['nonce'],'raw_actual_fields':ft.typed(tag),'comparison_digest':stable[u]})
        seen['guide'].append(""")
    anchor="    assert w0['guide'][0]['stable']==wp['guide'][0]['stable'],'no-gameplay guide drift'"
    s=once(s,anchor,"""    focus={'history':h,'layout':layout,'mode':mode,'phase':phase,'source_time':start,'probe':x,'passive':y,'elapsed':elapsed,'guide_uuid':expected['guide']}
    dump(a/f'real-focused-forensic-{phase}.json',ft.report(f0,fp,fa,w0['observed'],wp['observed'],w1['observed'],focus))
"""+anchor)
    f.write_text(s)
    f=out/'MaintenanceNativeProbe.java';s=f.read_text();oldsha=hashlib.sha256(f.read_bytes()).hexdigest()
    s=once(s,'    private static void tick(ServerTickEvent.Post e){',(H/'native.snippet').read_text()+'\n    private static void tick(ServerTickEvent.Post e){')
    s=once(s,'            if(reopen){\n                check(Files.readString','            forensicTick("init");\n            if(reopen){\n                check(Files.readString')
    s=once(s,'                explicitArm();armAt=0;','                explicitArm();armAt=0;forensicTick("after-reopen-arm");')
    s=once(s,'            String problem=residencyProblem();','            if(ticks==1||ticks==20||ticks==60||ticks==120||ticks==159||ticks==160)forensicTick("tick");\n            String problem=residencyProblem();')
    s=once(s,'        done=true;','        done=true;forensicTick("before-unpin");')
    s=once(s,'        virginCandidates();\n        long end=', '        forensicTick("after-save");virginCandidates();\n        long end=')
    f.write_text(s)
    a=out/'pins.json';p=json.loads(a.read_text());assert p['probe_sha256']==oldsha
    p['probe_sha256']=hashlib.sha256(f.read_bytes()).hexdigest();a.write_text(json.dumps(p,indent=2)+'\n')
    f=out/'run.py';s=f.read_text();anchor="    run_py(HERE/'closed_readback.py','check-original',src,OUT,layout)\n    status='PASS'"
    # The workflow reads this response in a separate step; no tokens reach the native harness.
    s=once(s,"""h={'Accept':'application/vnd.github+json'}
if os.environ.get('GH_TOKEN'):h['Authorization']='Bearer '+os.environ['GH_TOKEN']
with urllib.request.urlopen(urllib.request.Request('https://api.github.com/repos/Kaihub12/Mineflux-V.0/releases/tags/v0.55.0',headers=h),timeout=60) as response:
 r=json.load(response)""","""with (OUT.parent/'focus-v3-release-0550.json').open('rb') as response:
 r=json.load(response)""")
    s=once(s,anchor,"    if (layout,mode) not in (('40','admission-before'),('41','plan')):continue\n"+anchor)
    s=once(s,"assert len(results)==10 and all(r['status']=='PASS' for r in results),results","assert [(r['layout'],r['mode']) for r in results]==[('40','admission-before'),('41','plan')]\nprint('FOCUSED_DIAGNOSTIC_EVIDENCE_ONLY (never matrix acceptance)',results,flush=True)\nassert all(r['status']=='PASS' for r in results),results")
    s=once(s,"print('NEXUS42_REAL_MAINT_MATRIX_PASS 40 JVMs, 5 modes x 2 layouts x 2 sides x 2 phases. Scoped QA only. NO ACTIVATION.')","print('Both selected diagnostics completed; NOT a full test result.')")
    f.write_text(s)
    # Require the real comparison to fail AND to preserve useful per-field evidence on the existing guide mutation negative.
    f=out/'synthetic_test.py';s=f.read_text()
    s=once(s,"extra=fail=='guide-extra' and probe","extra=(fail=='guide-extra' and probe or fail=='guide-peer-only' and not probe or fail=='guide-both')")
    s=once(s,"      result=call(runner,'compare',",'''      if fail=='goal-tick':
        goal=b/'nexus42-maint-world'/f'REAL-MAINT-GOAL-{phase}'
        g=goal.read_text().splitlines();g[5]=str(int(g[5])+1);write(goal,chr(10).join(g)+chr(10))
      result=call(runner,'compare',''')
    s=once(s,"for mode in ('plan','hold','control','busy','admission-before'):test(mode)",'''for mode in ('plan','hold','control','busy','admission-before'):test(mode)
for err in ('guide-peer-only','guide-both','goal-tick'):test('plan',err)''')
    anchor="      if fail:assert not result,problem;return"
    s=once(s,anchor,"""      if fail in ('guide-peer-only','guide-both'):
        proof=json.loads((a/f'real-focused-forensic-{phase}.json').read_text())
        assert any('/unrelated' in r[0] for r in proof['comparisons']['source_to_passive']['guide_and_queue_paths'])
        if fail=='guide-both':assert not proof['comparisons']['passive_to_probe']['guide_and_queue_paths']
      if fail=='guide-extra':
        proof=json.loads((a/f'real-focused-forensic-{phase}.json').read_text())
        import base64,closed_readback as cg
        pv=proof['witnesses']['probe'];target=pv['guide'][0];rec=pv['records'][target['record_key']]
        entity_file=base64.b64decode(rec['entire_entity_region_b64'],validate=True)
        assert hashlib.sha256(entity_file).hexdigest()==rec['file_sha256']
        rr=base64.b64decode(rec['record_b64'],validate=True);slot=rec['slot'];off=int.from_bytes(entity_file[4*slot:4*slot+3],'big')*4096
        assert entity_file[off:off+len(rr)]==rr and hashlib.sha256(rr[5:]).hexdigest()==rec['payload_sha256']
        root=cg.api.compound(cg.api.decode(cg.api.inflate(rr[5:],rr[4]))[1])
        actual=[cg.api.compound(e) for e in cg.api.lst(root[b'Entities'],10) if cg.api.entity_uuid(cg.api.compound(e))==guide]
        assert len(actual)==1 and cg.api.iv(actual[0][b'unrelated'])==123
        rows=proof['comparisons']['passive_to_probe']['guide_and_queue_paths']
        assert any('/unrelated' in q[0] and q[1]=={'missing':True} and q[2]['value']['value']==123 for q in rows)
"""+anchor);f.write_text(s)
def main():
    subprocess.run([sys.executable,str(H/'test_trace.py')],check=True)
    if len(sys.argv)!=5:raise SystemExit('requires four dedicated checkout/output paths, as original runner')
    with tempfile.TemporaryDirectory(prefix='mf-diag-v3-disposable-') as td:
        q=Path(td)/'trace';build(BASE,q)
        subprocess.run([sys.executable,str(q/'run.py'),*sys.argv[1:]],check=True)
if __name__=='__main__':main()
