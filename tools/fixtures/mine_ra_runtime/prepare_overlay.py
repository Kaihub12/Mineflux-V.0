#!/usr/bin/env python3
"""Materialize an exact, disposable NeoForge test project. Never edit BASE/OVERLAY."""
import hashlib,json,pathlib,shutil,sys
from pathlib import Path
CORE="src/main/java/br/com/mineflux/core/"
RUNTIME="src/main/java/br/com/mineflux/mine/rebuild/"
MAIN="src/main/java/br/com/mineflux/MineFlux.java"
LEASE=RUNTIME+"MinePilotLease.java"
PLAN=RUNTIME+"MinePilotPlan.java"
WORLD=RUNTIME+"MinePilotWorld.java"
COLLISION=RUNTIME+"MinePilotCollision.java"
OLD=CORE+"mapdraft/MinePilotLayout.java"
NEW=CORE+"mapdraft/MineDepthsDraftLayout.java"
SMOKE="tools/fixtures/mine_pilots/MinePilotRuntimeSmoke.java"
OLD_SCRIPT="tools/test_mine_pilot_runtime.sh"
DIGESTS={
MAIN:"0e66a78d5240be46c54c2a024525cab0b8017dae",
LEASE:"946bdbf76e2ff6cc78d463c552d718fb18bdb4c8",
PLAN:"89f5c09bba8b63586e47cc182e78e49e82d553fe",
WORLD:"390a15fb7465c12667006750f362271329a620ab",
COLLISION:"5c9756216a83929904fa572b58c6feba865328b3",
OLD:"cda83347b05b6dac936bdc6b3de136d5fd176cd0",
CORE+"MineLayout.java":"e887a4b13d1e61ff9c027171bd3e1e297320fe9f",
CORE+"MineDynamics.java":"19993a788728bb8ab5b5781a0cb8b1b2440543ad",
"src/main/java/br/com/mineflux/mine/MineManager.java":"db9782c975b5c50d24997d2eb54ff900a6b61d5a",
SMOKE:"53319f3c3cbbcad6e6f20ed6980879c249be3d01",
OLD_SCRIPT:"d3b999f7a5c5ed9ed60023cc5bd583befafe1dbe",
"build.gradle":"f2718ff94fbbaa45df5d43e3841ed61e206bdee3",
}
# File identities at the input commit; preserve M/G rather than silently replacing its gates.
BASE_COMMIT="bade9a55c2094cd6e631218a58c297f440b3e143"
DIGESTS.update({
 "tools/fixtures/mine_expansion_runtime/ExpansionRuntimeHelpers.inc":"e2560d309a394456e297a767c3561dfb37440ddc",
 "tools/fixtures/mine_expansion_runtime/prepare_overlay.py":"c312829bd351ef2bd492c18c3911c8c8b6d86f49",
 "tools/fixtures/mine_expansion_runtime/test_prepare.py":"fbbf33937bc0d7d5e1c1516341cef9c81caa3bd0",
 "tools/test_mine_expansion_runtime.sh":"3050e3a5bfab7de37d65888a4ca22a1fba70edfc",
})
DIGESTS.update({
 "tools/fixtures/nexus42_legacy/NexusLegacySmoke.java": "f5922a2fd6c9a4ba7cc70fa699d50adce28741ca",
 "tools/fixtures/nexus42_legacy/audit_entities.py": "2dae407030009af0f429e62aed8dfdb3a352cb67",
 "tools/fixtures/nexus42_legacy/prepare_overlay.py": "8d8518666a2b33ab982ce9535ade0b970b3b8a4a",
 "tools/fixtures/nexus42_stage/NexusStagingSmoke.java": "26f9fb2d4f3e46d83d8e6b673762f34be884a037",
 "tools/fixtures/nexus42_stage/anvil_oracle.py": "b4ffe33d17e43ecb3d0d77cb67b6695da6c7177b",
 "tools/fixtures/nexus42_stage/legacy_hashes.py": "c8fa12039f64b8d15fef2c564595d8f46bd3ce6a",
 "tools/fixtures/nexus42_stage/prepare_overlay.py": "72d9d0aaa23da6791ae65f38982844907ff95f42",
 "tools/fixtures/nexus42_stage/test_anvil_oracle.py": "c7775751f980e364b50e19832ee8fc8619d733d1",
 "tools/test_nexus42_stage.sh": "8c31820bf82bfb607a553fbad3f95b85f17db4fe"
})
DRAFT_SHA="cd3e07c80f196ef4de46280d9d72b7ba5c581c454590ec203ec7465379e660e2"
M4="dbfb1beb3821e8e0c0332e8307595ca6e3829cedbf1f04c0296cecbabd12938a"
M5="8db23dc9cd2a3b0a59d216a4f4c18e59c998b81a373757ae29c4e619b86658c9"
def sha(b):return hashlib.sha256(b).hexdigest()
def blob(b):return hashlib.sha1(b"blob "+str(len(b)).encode()+b"\0"+b).hexdigest()
def exact(s,a,b,n=1):
    if s.count(a)!=n:raise ValueError(f"unexpected replacement count {s.count(a)} != {n}: {a[:90]}")
    return s.replace(a,b)
def validate(base,draft,target):
    if target.exists() or target.is_symlink() or target.name!="project" or not target.parent.name.startswith("mineflux-ra-runtime-"):
        raise ValueError("new disposable project only")
    if target.parent.is_symlink() or target.parent.resolve()!=target.parent:
        raise ValueError("physical disposable parent required")
    if target.is_relative_to(base) or target.is_relative_to(draft):
        raise ValueError("no mutation of input tree")
    for p,expected in DIGESTS.items():
        if blob((base/p).read_bytes())!=expected:raise ValueError("base blob mismatch "+p)
    if sha((draft/NEW).read_bytes())!=DRAFT_SHA:raise ValueError("pure draft generator mismatch")
    if (base/"src/main/resources/data/mineflux/dimension/mines_v2.json").exists():
        raise ValueError("registered dimension not permitted in source")
def prepare(base:Path,draft:Path,target:Path):
    base=base.resolve(strict=True);draft=draft.resolve(strict=True)
    # Resolve only an actual physical parent; a redirected parent is not accepted.
    if target.parent.is_symlink() or target.parent.absolute()!=target.parent.resolve(strict=True):
        raise ValueError("symlink parent denied")
    target=target.parent.resolve(strict=True)/target.name
    validate(base,draft,target)
    target.mkdir()
    for name in ("src","gradle","build.gradle","settings.gradle","gradle.properties","gradlew","CHANGELOG.md"):
        p=base/name
        if p.is_dir():shutil.copytree(p,target/name)
        else:shutil.copy2(p,target/name)
    shutil.copy2(draft/NEW,target/NEW)
    (target/"mine-depths-qa-world").mkdir()
    overwritten=[]
    def put(path,s): (target/path).write_text(s,encoding="utf-8");overwritten.append(path)
    # Test copy is deliberately not broadened to arbitrary ids: exactly 4/5.
    s=(base/LEASE).read_text()
    s=exact(s,"if(mineId<0||mineId>1||","if(mineId<4||mineId>5||")
    put(LEASE,s)
    # World/collision original bytes retained; only use the new pure plan and
    # pinned digests in this isolated copy. Old manifest records remain types.
    s=(base/PLAN).read_text()
    s=exact(s,"import br.com.mineflux.core.mapdraft.MinePilotLayout;",
              "import br.com.mineflux.core.mapdraft.MinePilotLayout;\nimport br.com.mineflux.core.mapdraft.MineDepthsDraftLayout;")
    s=exact(s,'private static final String IRON="ed543d543ece0c457bb0e2ecf1750741971c6f2411d9c68e5de2205d3b979617";',
              f'private static final String RADIO="{M4}";')
    s=exact(s,'private static final String CRYSTAL="d4a9058072897f7a5612797ebdc3996e4a5226a1d275d12ffafd7857c08b26be";',
              f'private static final String ABYSS="{M5}";')
    s=exact(s,"MinePilotLayout.build(l.mineId())","MineDepthsDraftLayout.build(l.mineId())")
    s=exact(s,"l.mineId()==0?IRON:CRYSTAL","l.mineId()==4?RADIO:ABYSS")
    s=exact(s,"MinePilotLayout.fill(l.mineId()","MineDepthsDraftLayout.fill(l.mineId()")
    s=exact(s,"MinePilotLayout.oreMask(l.mineId())","MineDepthsDraftLayout.oreMask(l.mineId())")
    put(PLAN,s)
    s=(base/SMOKE).read_text()
    s=exact(s,"import br.com.mineflux.core.mapdraft.MinePilotLayout;",
              "import br.com.mineflux.core.mapdraft.MinePilotLayout;\nimport br.com.mineflux.core.mapdraft.MineDepthsDraftLayout;\nimport net.minecraft.world.phys.AABB;")
    s=exact(s,"MinePilotRuntimeSmoke","MineDepthsRuntimeSmoke")
    s=exact(s,"MINEFLUX_MINE_PILOTS_DEDICATED_OK","MINEFLUX_RA_DEDICATED_OK")
    s=exact(s,"MINEFLUX_PILOT_ENTITY_SEEDED","MINEFLUX_RA_ENTITY_SEEDED")
    s=exact(s,"MINEFLUX_PILOT_QA_PHASE","MINEFLUX_RA_QA_PHASE")
    s=exact(s,"MINEFLUX_PILOTS_DISPOSABLE_42","MINEFLUX_RA_DISPOSABLE_42")
    s=exact(s,"MinePilotLayout.build(id)","MineDepthsDraftLayout.build(id)")
    s=exact(s,"begin(0,","begin(4,",3)
    s=exact(s,"begin(1,","begin(5,",2)
    s=exact(s,"make(0,","make(4,",2)
    # Keep every original denial and add the two lease authority booleans and
    # wrong digest gate BEFORE starting the true build.
    s=exact(s,"        begin(4,1024);",
'''        reserve(lease);
        rejects(()->MinePilotWorld.begin(level,lease,(l,q)->new MinePilotLease.Snapshot(l,q,MinePilotLease.Phase.STAGING,false,true)),"nonexclusive denied");
        rejects(()->MinePilotWorld.begin(level,lease,(l,q)->new MinePilotLease.Snapshot(l,q,MinePilotLease.Phase.STAGING,true,false)),"storage not verified denied");
        var bad=new MinePilotLease(WORLD,lease.nonce(),lease.roundId(),4,1024,Set.of(A,B),"0".repeat(64));
        // This checks the marker boundary, not the digest check inside compile.
        rejects(()->MinePilotWorld.begin(level,bad,AUTH),"reservation marker mismatch denied");
        // Probe the in-memory plan directly on the server thread before any chunks/tickets/writes.
        // A changed marker must not mask a missing or weakened digest check.
        for(int id:new int[]{4,5}){
            var wrong=new MinePilotLease(WORLD,lease.nonce(),lease.roundId(),id,1024,Set.of(A,B),"0".repeat(64));
            boolean rejectedByPlan=false;
            try{MinePilotPlan.compile(level,wrong);}
            catch(IllegalStateException expected){rejectedByPlan="unexpected pilot manifest".equals(expected.getMessage());}
            require(rejectedByPlan,"plan digest gate itself for mine "+id);
        }
        boolean originalIdsDenied=false;
        try{new MinePilotLease(WORLD,new UUID(42,1080),new UUID(42,1081),0,1024,Set.of(A,B),lease.digest());}catch(IllegalArgumentException expected){originalIdsDenied=true;}
        require(originalIdsDenied,"expansion fixture cannot change original pilot allowlist");
        require(lease.markerMatches(level),"marker unchanged after denials");
        job=MinePilotWorld.begin(level,lease,AUTH);
        require(job.geometryWitness().isEmpty(),"no geometry witness while STAGING");''')
    s=exact(s,'            require(level!=null,"fixture dimension missing");',
'''            require(work.getFileName().toString().equals("mine-depths-qa-world")
                &&work.getParent().getFileName().toString().equals("project")
                &&work.getParent().getParent().getFileName().toString().startsWith("mineflux-ra-runtime-")
                &&work.toRealPath().equals(work),"disposable physical path");
            require(level!=null,"fixture dimension missing");''')
    s=exact(s,"    private static void verifyBudget(){",
'''    private static MinePilotWorld observedJob;
    private static int observedTickets;
    private static void verifyBudget(){
        if(observedJob!=job){observedJob=job;observedTickets=0;}
        int currentTickets=job.heldTickets();
        require(currentTickets-observedTickets<=1,"at most one new builder ticket per tick");
        observedTickets=currentTickets;''')
    # All lifecycle and physical negatives remain. Replace only the positive
    # ore-variant test body to add exact-static checks and cycle-one witness.
    start='''                    verifyOre(p);verifyRoutes(p,"full");int i=0;
                    for(var q:p.ore().keySet())if((i++&1)==0)require(level.setBlock(q,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"half mask test");
                    verifyRoutes(p,"half");
                    for(var q:p.ore().keySet())if(!level.getBlockState(q).isAir())require(level.setBlock(q,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"empty mask test");
                    verifyRoutes(p,"empty");'''
    s=exact(s,start,"                    verifyExpansionStates(p);")
    # Strengthen the original route oracle to include EVERY authored useful
    # floor point and the parallel ramp lane, using actual registry shapes.
    s=exact(s,"        feet.addAll(m.exits());feet.addAll(m.rimCandidates());feet.addAll(m.descent());feet.addAll(m.lowerFaces());",
'''        feet.addAll(m.exits());feet.addAll(m.rimCandidates());feet.addAll(m.descent());
        var useful=usefulFeet(p);
        require(useful.size()==(m.mineId()==4?41:67),"exact useful floor count "+useful.size());
        var allReviewed=new ArrayList<>(useful);
        allReviewed.addAll(reviewedRampLips(m.mineId(),m.lowerEntry().feet2()));
        require(allReviewed.size()==(m.mineId()==4?43:69),"exact combined deck count");
        feet.addAll(allReviewed);feet.addAll(m.lowerFaces());
        verifyParallelRamp(p);''')
    s=exact(s,"        for(var f:m.lowerFaces())require(lower.containsKey(f),\"lower face \"+f);",
'''        for(var f:m.lowerFaces())require(lower.containsKey(f),"lower face "+f);
        for(var f:allReviewed)require(lower.containsKey(f),"every useful floor and ramp lip node "+f);
        verifyPassingBays(p,allReviewed);''')
    s=exact(s,"        for(var f:m.lowerFaces()){","        for(var f:allReviewed){")
    s=exact(s,"        require(quick<=20&&entry<=32&&mate<=45,","        require(quick<=12&&entry<=32&&mate<=45,")
    s=exact(s,'+" worstFace="+worstFace+"\\n";','+" worstUseful="+worstFace+" useful="+useful.size()+" totalReviewed="+allReviewed.size()+"\\n";')
    s=exact(s,"b.feet2()<114","b.feet2()<p.manifest().lowerEntry().feet2()")
    s=exact(s,"require(total<=45,", "int[] returns=m.mineId()==4?new int[]{39,33}:new int[]{34,32}; require(total==returns[costs.size()], \"exact hatch route \"+detail);require(total<=45,")
    s=exact(s,"int deep=0;", "require(quick==(m.mineId()==4?8:11)&&entry==27&&mate==(m.mineId()==4?25:29)&&worstFace==37,\"frozen RA routes \"+quick+\"/\"+entry+\"/\"+mate+\"/\"+worstFace); int deep=0;")
    s=exact(s,"if(SEED){","if(isReopen()){startReadback();return;}\n            if(SEED){")
    s=exact(s,"case -10 -> {","case -20 -> { tickReadback(); }\n                case -10 -> {")
    s=exact(s,'catch(IllegalStateException ex){blocked=true;}','catch(IllegalStateException ex){blocked=(reason.equals("duplicate active slot")?"slot already being built":"lease/marker not authorized").equals(ex.getMessage());}')
    s=exact(s,"}catch(IllegalArgumentException expected){originalIdsDenied=true;}",'}catch(IllegalArgumentException expected){originalIdsDenied="invalid pilot lease".equals(expected.getMessage());}')
    s=exact(s,"if(observedJob!=job){","require(MinePilotWorld.CELL_BUDGET==192&&MinePilotWorld.WRITE_BUDGET==32,\"exact staging budgets\");if(observedJob!=job){")
    helper=(Path(__file__).parent/"DepthsRuntimeHelpers.inc").read_text()
    s=exact(s,"    private static void verifyOre(MinePilotPlan p){",helper+"\n    private static void verifyOre(MinePilotPlan p){")
    put(RUNTIME+"MineDepthsRuntimeSmoke.java",s)
    # Register only in the disposable copy, explicitly no source assets or listener installation.
    dim=target/"src/main/resources/data/mineflux/dimension/mines_v2.json"
    dim.write_text(json.dumps({"type":"mineflux:hub","generator":{"type":"minecraft:flat","settings":{"biome":"minecraft:the_void","layers":[],"structure_overrides":[],"features":False,"lakes":False}}}))
    s=(base/MAIN).read_text();needle="GuardianService.register(NeoForge.EVENT_BUS);"
    s=exact(s,needle,needle+"\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.rebuild.MineDepthsRuntimeSmoke::run);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.rebuild.MineDepthsRuntimeSmoke::tick);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.rebuild.MineDepthsRuntimeSmoke::stop);")
    put(MAIN,s)
    s=(base/"build.gradle").read_text()
    s+='''
neoForge.runs.create("mineDepthsRuntimeSmoke") {
    server()
    gameDirectory = project.file("mine-depths-qa-world")
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}
'''
    put("build.gradle",s)
    assert (target/WORLD).read_bytes()==(base/WORLD).read_bytes()
    assert (target/COLLISION).read_bytes()==(base/COLLISION).read_bytes()
    assert (target/OLD).read_bytes()==(base/OLD).read_bytes()
    assert (base/LEASE).read_bytes()!=(target/LEASE).read_bytes()
    report={"base_commit":BASE_COMMIT,"scope":"DISPOSABLE TEST OVERLAY ONLY","old_runtime_world_and_collision_unchanged":True,"input_blob_pins":DIGESTS,"pure_draft_sha256":DRAFT_SHA,
            "output_sha256":{k:sha((target/k).read_bytes()) for k in overwritten+[NEW,WORLD,COLLISION,OLD,dim.relative_to(target).as_posix()]}}
    (target.parent/"overlay-manifest.json").write_text(json.dumps(report,indent=2)+"\n")
    print("RA_DISPOSABLE_OVERLAY_PREPARED",target)
if __name__=="__main__":
    if len(sys.argv)!=4:raise SystemExit("usage: prepare_overlay.py BASE PURE_DRAFT_ROOT NEW_DISPOSABLE_PROJECT")
    prepare(*(Path(x) for x in sys.argv[1:]))
