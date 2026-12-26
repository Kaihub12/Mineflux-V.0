"""Only a disposable registry-isolation QA fixture. No activation, player/save migration or production code."""
import ast, gzip, hashlib, posixpath, importlib.util, json, os, re, struct, sys
from pathlib import Path
PIN = "e793388e634ee19051118a9435a7b7bf9b00ecb1"
FIXTURE = Path(__file__).resolve().parent
EXPECT = {"minecraft:overworld","minecraft:the_nether","minecraft:the_end",
          "mineflux:nexus_v2","mineflux:mines_v2","mineflux:sanctuary","mineflux:infinity_trial"}
STEM_BLOB = "e32c3a72f2e9a2edec8356a0c3ba0fb30d1bf1ce"
BASE_FILES = {
    "src/main/java/br/com/mineflux/MineFlux.java":"0e66a78d5240be46c54c2a024525cab0b8017dae",
    "build.gradle":"f2718ff94fbbaa45df5d43e3841ed61e206bdee3",
    "src/main/resources/META-INF/neoforge.mods.toml":"9791aba06d89ee1a07a958e3f4fb555864c02cc1",
    "src/main/resources/data/mineflux/dimension_type/hub.json":"414fcc06947dee69a8ab6e568e2327f097348062",
    "src/main/resources/data/mineflux/dimension/infinity_trial.json":"6e52d0d69081282f830b2eb4e6cc50a039837e09",
    "tools/fixtures/nexus42_stage/anvil_oracle.py":"b4ffe33d17e43ecb3d0d77cb67b6695da6c7177b",
    "gradle.properties":"592df97e0113bc1802f1f8d7024213267fc0a518",
}
FLAG = "MINEFLUX_NO_OPEN_REGISTRY_ONLY_QA_V1"
def require(ok, message):
    if not ok: raise ValueError(message)
def blob(b):
    return hashlib.sha1(f"blob {len(b)}\0".encode()+b).hexdigest()
def guard(project):
    r=project.resolve(strict=True)
    require(project.absolute()==r and r.name=="candidate" and r.parent.name.startswith("nexus42-no-open-")
            and not r.parent.is_symlink(),"not disposable candidate")
    stamp=r.parent/"overlay.guard"
    require(stamp.is_file() and not stamp.is_symlink() and stamp.read_text()==FLAG,"overlay guard missing")
    require(not (r/".git").exists(),"refusing actual checkout")
    return r
def install_gate(source):
    # Sponge owns every class in the configured mixin package and its descendants.
    # Keep the directly called public witness outside it; this is only the disposable QA overlay.
    dst=source/"java/br/com/mineflux/noopenqa"
    dst.mkdir()
    (dst/"mixin").mkdir()
    (dst/"NoOpenWitness.java").write_bytes((FIXTURE/"NoOpenWitness.java").read_bytes())
    (dst/"mixin/CreateLevelsGate.java").write_bytes((FIXTURE/"CreateLevelsGate.java").read_bytes())
    (source/"resources/mineflux.noopenqa.mixins.json").write_bytes((FIXTURE/"mixins.json").read_bytes())

def overlay(project):
    r=guard(project)
    for p,d in BASE_FILES.items():
        require(blob((r/p).read_bytes())==d,"PIN drift "+p)
    source=r/"src/main"
    dims=source/"resources/data/mineflux/dimension"
    require({p.name for p in dims.iterdir()}=={"hub.json","mines.json","nexus_v2.json","sanctuary.json","infinity_trial.json"},
            "unexpected base stem set")
    for name in ["hub","mines","nexus_v2","sanctuary"]:
        require(blob((dims/(name+".json")).read_bytes())==STEM_BLOB,"pinned common stem drift "+name)
    # Exact same flat/the_void settings as mine runtime fixtures (semantic identity).
    flat={"type":"mineflux:hub","generator":{"type":"minecraft:flat","settings":
           {"biome":"minecraft:the_void","layers":[],"structure_overrides":[],"features":False,"lakes":False}}}
    require(json.loads((dims/"nexus_v2.json").read_text())==flat,"pilot stem mismatch")
    (dims/"mines_v2.json").write_bytes((dims/"nexus_v2.json").read_bytes())
    (dims/"hub.json").unlink(); (dims/"mines.json").unlink()
    # Explicitly omit gameplay ingress and writers in this temporary fixture ONLY.
    main=source/"java/br/com/mineflux/MineFlux.java"
    s=main.read_text()
    anchor="        HubEvents.register(NeoForge.EVENT_BUS);"
    end="        br.com.mineflux.trial.TrialService.register(NeoForge.EVENT_BUS);"
    require(s.count(anchor)==1 and s.count(end)==1 and s.index(anchor)<s.index(end),"registration drift")
    segment=s[s.index(anchor):s.index(end)+len(end)]
    require("Nexus42StagingRuntime.register" in segment and "MineEvents.register" in segment,"guard drift")
    s=s.replace(segment,"        br.com.mineflux.noopenqa.NoOpenWitness.register(NeoForge.EVENT_BUS);")
    require(s.count("        modBus.addListener(Network::register);")==1,"network registration drift")
    s=s.replace("        modBus.addListener(Network::register);","")
    main.write_text(s)
    install_gate(source)
    with (source/"resources/META-INF/neoforge.mods.toml").open("a") as f:
        f.write('\n[[mixins]]\nconfig="mineflux.noopenqa.mixins.json"\n')
    with (r/"build.gradle").open("a") as f:
        f.write('\nneoForge.runs.create("noOpenRegistryQa") {\n'
                '    server()\n'
                '    gameDirectory = project.file(System.getenv("MINEFLUX_NO_OPEN_GAME"))\n'
                '    programArgument "--nogui"\n'
                '    jvmArgument "-Xmx2G"\n'
                '    jvmArgument "-Dmineflux.noopen.qa=true"\n}\n')
def nbt(project):
    # Reuse the PINNED strict typed NBT decoder. Never parse a personal save.
    s=importlib.util.spec_from_file_location("noopen_nbt",project/"tools/fixtures/nexus42_stage/anvil_oracle.py")
    m=importlib.util.module_from_spec(s)
    s.loader.exec_module(m)
    return m
def enc_string(s):
    return struct.pack(">H",len(s))+s
def encode_node(node):
    t,v=node
    if t==10:
        return b"".join(bytes([x[0]])+enc_string(k)+encode_node(x) for k,x in v.items())+b"\0"
    if t==9:
        return bytes([v[0]])+struct.pack(">i",len(v[1]))+b"".join(encode_node(x) for x in v[1])
    if t==8: return enc_string(v)
    if t in (7,11,12): return struct.pack(">i",len(v)//{7:1,11:4,12:8}[t])+v
    if 1<=t<=6: return v
    raise ValueError("unsupported NBT")
def read_dims(project, world):
    m=nbt(project); raw=m.inflate((world/"level.dat").read_bytes(),1)
    name,root=m.decode(raw)
    require(encode_node(root)==raw[1+len(enc_string(name)):],"NBT typed round-trip failed")
    dimensions=m.compound(m.compound(m.compound(root)[b"Data"])[b"WorldGenSettings"])[b"dimensions"]
    return name,root,m.compound(dimensions)

def inject_persisted(project, world):
    # Only caller-created copy, validated below; add one old valid stem to final worldgen config.
    require(world.name=="world" and world.parent.name=="persisted"
            and world.parent.parent.name.startswith("nexus42-no-open-"),"not disposable persisted case")
    name,root,dims=read_dims(project,world)
    require({k.decode() for k in dims}==EXPECT,"unexpected saved stem set")
    dims[b"mineflux:mines"]=dims[b"mineflux:mines_v2"]
    out=b"\x0a"+enc_string(name)+encode_node(root)
    # A successful decode is mandatory, and actual native boot must report union.
    m=nbt(project); m.decode(out)
    (world/"level.dat").write_bytes(gzip.compress(out,mtime=0))
    require("mineflux:mines" in [k.decode() for k in read_dims(project,world)[2]],"missing persisted injection")

# A conservative parser of the traced pathname family, with explicit cwd/dirfd tracking.
# It is NOT a complete syscall/alias security monitor; any unresolved relevant path holds.
Q=re.compile(r'"(?:[^"\\]|\\.)*"')
FD=re.compile(r"(?:AT_FDCWD|[0-9]+)<(/[^>]*)>,\s*$")
NUMFD=re.compile(r"(?:^|[(, ])(-?\d+),\s*$")
RELEVANT=re.compile(r"(?:^|/)(?:world|dimensions|mineflux|hub|mines|session\.lock|level\.dat)(?:/|$)")
def forbidden_normalized(path,archive_token):
    path=posixpath.normpath(path)
    return (archive_token in path or bool(re.search(r"/dimensions/mineflux/(hub|mines)(?:/|$)",path)))
def resolve_paths(call,cwd):
    # Decode quoted strace pathname strings (including octal escaped names).
    if not call: return []
    syscall=call.split("(",1)[0]
    matches=list(Q.finditer(call))
    if syscall in {"execve","execveat"}:
        matches=matches[:1] # argv text is not a pathname access.
    result=[]
    for m in matches:
        try: p=ast.literal_eval(m.group())
        except (SyntaxError,ValueError): 
            if any(k in m.group() for k in ("hub","mines","world","archive")):raise ValueError("undecodable relevant path")
            continue
        if not p or "\0" in p or p.startswith(("[", "{")): continue
        prior=call[:m.start()]
        fd=FD.search(prior);base=fd.group(1) if fd else cwd
        if not p.startswith("/") and not fd and NUMFD.search(prior):base=None
        # Strings may also be buffers returned by readlink/stat. Conservative normalization.
        if p.startswith("/"):abs_path=posixpath.normpath(p)
        elif base:abs_path=posixpath.normpath(base+"/"+p)
        elif RELEVANT.search(p):raise ValueError("unresolved relevant relative pathname "+p)
        else:continue
        result.append(abs_path)
    # -yy annotated fds can identify an accessed directory without a quoted pathname.
    for p in re.findall(r"\b\d+<(/[^>]*)>",call):
        result.append(posixpath.normpath(p))
    return result
def forbidden_trace(line,archive_token,cwd="/"):
    text=line.split(None,1)
    if len(text)>1 and text[0].isdigit():line=text[1]
    return any(forbidden_normalized(p,archive_token) for p in resolve_paths(line,cwd))
def records(trace):
    pending={}
    with trace.open(errors="replace") as f:
        for raw in f:
            m=re.match(r"^(\d+)\s+(.+)",raw.rstrip("\n"))
            require(m is not None,"trace record lacks process ID")
            pid=int(m.group(1));call=m.group(2)
            if "<unfinished ...>" in call:
                require(pid not in pending,"duplicate unfinished syscall")
                pending[pid]=call.replace("<unfinished ...>","")
                continue
            resume=re.match(r"<\.\.\. \w+ resumed>(.*)",call)
            if resume:
                require(pid in pending,"orphan resumed syscall")
                call=pending.pop(pid)+resume.group(1)
            yield pid,call
        require(not pending,"truncated pending trace")
def succeeded(call):
    m=re.search(r" = (-?\d+)(?:[ <]|$)",call)
    return m is not None and int(m.group(1))>=0
def trace_checks(trace,archive_token,world,project,nonce,java_pid,require_save):
    # First pass obtains child-parent relationship even when child runs before clone resumes.
    parents={}; pids=set();exits=set();java=set()
    first=None
    for pid,call in records(trace):
        if first is None:first=pid
        pids.add(pid)
        m=re.match(r"(?:clone3?|fork|vfork)\(.* = (\d+)(?: |$)",call)
        if m and int(m.group(1))>0:
            parents[int(m.group(1))]=(pid,"CLONE_FS" in call)
        if call.startswith("+++"):exits.add(pid)
        if call.startswith("execve(") and succeeded(call) and Q.search(call):
            if posixpath.basename(ast.literal_eval(Q.search(call).group()))=="java":java.add(pid)
    require(first is not None and java and pids.issubset(exits),"missing Java or incomplete native process/exit trace")
    def ancestry(pid):
        chain=[];seen=set()
        while True:
            require(pid not in seen,"cyclic trace lineage");seen.add(pid);chain.append(pid)
            if pid not in parents:return chain
            pid=parents[pid][0]
    require(all(first in ancestry(pid) for pid in pids),"orphan process outside traced launch")
    if java_pid is not None:require(java_pid in java,"witness PID not traced as Java")
    # Track cwd per process; CLONE_FS threads share the same mutable reference.
    cwd={first:[str(project)]}
    def get(pid,visited=None):
        if pid in cwd:return cwd[pid]
        visited=set() if visited is None else visited
        if pid in visited or pid not in parents:return [None]
        visited.add(pid);p,shared=parents[pid];base=get(p,visited)
        cwd[pid]=base if shared else base[:]
        return cwd[pid]
    session=save=guard_seen=False
    missing_type_worker=None
    for pid,call in records(trace):
        ref=get(pid);paths=resolve_paths(call,ref[0])
        for path in paths:
            require(not forbidden_normalized(path,archive_token),"legacy/archive path accessed: "+path)
        if succeeded(call):
            if call.startswith(("chdir(","fchdir(")):
                require(len(paths)>0,"cannot resolve successful cwd change");ref[0]=paths[0]
            lineage=ancestry(pid)
            worker=next((p for p in lineage if p in java),None)
            if java_pid is None:
                # Missing type rejects before createLevels; lock evidence must originate in a Java JVM, not wrapper.
                if str(world/"session.lock") in paths and worker is not None:
                    require(missing_type_worker in (None,worker),"ambiguous missing-type world worker")
                    missing_type_worker=worker; session=True
            elif java_pid in lineage:
                if str(world/"session.lock") in paths:session=True
                if str(world/"level.dat") in paths:save=True
                if str(world.parent/("NOOPEN-"+nonce)) in paths:guard_seen=True
    require(session and (save or not require_save) and (guard_seen or java_pid is None),
            "trace missing exact world lock/save/nonce evidence")
def events(log, nonce):
    text=log.read_text(errors="replace")
    pattern=r"NOOPEN_QA\|"+re.escape(nonce)+r"\|([A-Z_]+)\|([^\r\n]+)"
    return text, re.findall(pattern,text)
def validate_positive(log, nonce):
    t,e=events(log,nonce)
    require([k for k,_ in e]==["PRE_PID","PRE_CREATE","TYPE_OK","GATE_OK"]+["LOAD"]*7+["STARTED","FORCED_SAVE"],
            "native event/order mismatch "+str(e))
    for k,v in e:
        if k in {"PRE_CREATE","GATE_OK","STARTED"}: require(v.split(",")==sorted(EXPECT),"native registry mismatch")
        if k=="TYPE_OK":require(v=="mineflux:hub:nexus_v2,mines_v2,sanctuary","shared type mismatch")
        if k=="FORCED_SAVE":require(v=="25","forced save witness mismatch")
    require({v for k,v in e if k=="LOAD"}==EXPECT,"loaded set mismatch")
    require("Stopping server" in t and "Saving worlds" in t and "Exception stopping the server" not in t,
            "native shutdown incomplete")
def validate_reject(log, nonce, legacy_key):
    _,e=events(log,nonce)
    require([k for k,_ in e]==["PRE_PID","PRE_CREATE","REGISTRY_REJECT"],"reject did not hit exact pre-create gate")
    for k,v in e[1:]:
        require(v.split(",")==sorted(EXPECT|{legacy_key}),"reject key set mismatch")

def witness_pid(log,nonce):
    _,e=events(log,nonce)
    if not e:return None
    require(e[0][0]=="PRE_PID" and e[0][1].isdigit(),"invalid JVM PID witness")
    return int(e[0][1])
