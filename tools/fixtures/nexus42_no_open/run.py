#!/usr/bin/env python3
"""Bounded dedicated registry QA; no arguments, no existing world paths."""
import json, os, pathlib, re, shutil, subprocess, sys, tarfile, tempfile, uuid
from fixture import *
REPO=pathlib.Path(__file__).resolve().parents[3]
def run(args, *, env=None,cwd=None,log,timeout=900):
    with log.open("xb") as f:
        p=subprocess.Popen(args,cwd=cwd,env=env,stdin=subprocess.DEVNULL,
            stdout=f,stderr=subprocess.STDOUT,start_new_session=True)
        try:return p.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            import signal
            os.killpg(p.pid,signal.SIGKILL);p.wait();raise
def manifest(archive):
    data={}
    for p in sorted(archive.rglob("*")):
        require(not p.is_symlink(),"unexpected alias")
        if p.is_file():data[str(p.relative_to(archive))]=hashlib.sha256(p.read_bytes()).hexdigest()
        elif p.is_dir():data[str(p.relative_to(archive))+"/"]="dir"
        else:raise ValueError("unknown path")
    return data
def case(project,root,name,archive_token,positive=False,legacy=None,missing_type=False):
    game=root/name;game.mkdir(exist_ok=True);world=game/"world"
    require(not game.is_symlink(),"game path alias")
    nonce=uuid.uuid4().hex;(game/("NOOPEN-"+nonce)).write_text(FLAG)
    (game/"eula.txt").write_text("eula=true\n")
    (game/"server.properties").write_text(
        "level-name=world\nlevel-seed=4217\nlevel-type=minecraft:flat\n"
        "server-ip=127.0.0.1\nserver-port=0\nonline-mode=true\nwhite-list=true\nenforce-whitelist=true\n"
        "enable-rcon=false\nenable-query=false\ngenerate-structures=false\n"
        "view-distance=3\nsimulation-distance=3\nmax-tick-time=180000\n")
    env=os.environ.copy();env.update(MINEFLUX_NO_OPEN_NONCE=nonce,MINEFLUX_NO_OPEN_ROOT=str(world),
        MINEFLUX_NO_OPEN_GAME=str(game),GRADLE_USER_HOME=str(root/"gradle-home"))
    trace=root/(name+"-"+nonce+".strace");log=root/(name+"-"+nonce+".log")
    rc=run(["strace","-f","-q","-yy","-s","4096","-e","trace=%file,%process,fchdir","-o",str(trace),
        "bash","gradlew","--no-daemon","--console=plain","runNoOpenRegistryQa"],
        env=env,cwd=project,log=log,timeout=900)
    require(trace.is_file() and trace.stat().st_size>0,"no native trace")
    require(not re.search(r"(?im)^strace:.*(?:ptrace|detached|failed|error)",log.read_text(errors="replace")),"native tracer error")
    java_pid=witness_pid(log,nonce)
    trace_checks(trace,archive_token,world,project,nonce,java_pid,positive)
    for stem in ("hub","mines"):
        require(not os.path.lexists(world/"dimensions/mineflux"/stem),"legacy tree created")
    if positive:
        require(rc==0,"native positive failed")
        validate_positive(log,nonce)
        require((world/"level.dat").is_file(),"save not persisted")
        require(set(k.decode() for k in read_dims(project,world)[2])==EXPECT,"saved stem set drift")
    elif legacy:validate_reject(log,nonce,legacy)
    elif missing_type:
        t,e=events(log,nonce)
        require(not e and bool(re.search(r"(?im)^.*(?:Unknown|Missing|Unbound|not found|Failed).*"
            r"(?:dimension_type|dimension type)[^\r\n]*mineflux:hub[^\r\n]*$",t))
            and "Failed to load registries" in t,"missing-type native decode not proven")
    else:raise ValueError("missing expectation")
    print("CASE_OK",name,nonce,rc,flush=True)
    return {"case":name,"nonce":nonce,"rc":rc,"log":log.name,"trace":trace.name}
def main():
    require(len(sys.argv)==1 and os.getuid()!=0,"nonroot, no argument QA only")
    for tool in ("git","java","strace"):require(shutil.which(tool),"missing tool "+tool)
    subprocess.run(["git","cat-file","-e",PIN+"^{commit}"],cwd=REPO,check=True)
    root=pathlib.Path(tempfile.mkdtemp(prefix="nexus42-no-open-")).resolve()
    print("EVIDENCE_ROOT",root,flush=True);(root/"overlay.guard").write_text(FLAG)
    # Prove ptrace and rejection of a relative legacy path via child syscall.
    d=root/"canary/dimensions/mineflux/hub";d.mkdir(parents=True);(d/"sensor.dat").write_text("canary")
    t=root/"canary.strace"
    cmd=[sys.executable,"-c",
        "import os; fd=os.open('dimensions/mineflux',os.O_RDONLY); os.stat('hub/sensor.dat',dir_fd=fd); os.close(fd)"]
    require(run(["strace","-f","-q","-yy","-s","4096","-e","trace=%file,%process,fchdir","-o",str(t)]+cmd,
        cwd=root/"canary",log=root/"canary.log",timeout=15)==0,"ptrace unavailable: runtime NOT RUN")
    require(any(forbidden_trace(x,"NEVER_MATCH") for x in t.read_text().splitlines()),"canary undetected")
    project=root/"candidate";project.mkdir()
    with (root/"source.tar").open("xb") as f:
        subprocess.run(["git","archive","--format=tar",PIN],cwd=REPO,stdout=f,check=True)
    with tarfile.open(root/"source.tar") as tar:
        require(all(m.isfile() or m.isdir() for m in tar.getmembers()),"nonregular source tree")
        tar.extractall(project,filter="data")
    overlay(project)
    token="cold-archive-"+uuid.uuid4().hex;archive=root/token
    for stem in ("hub","mines"):
        d=archive/"dimensions/mineflux"/stem;d.mkdir(parents=True)
        (d/"synthetic.dat").write_text("cold "+stem)
    before=manifest(archive);archive.chmod(0)
    data=[]
    try:
        require(not os.access(archive,os.R_OK|os.X_OK),"archive guard ineffective")
        try:
            (archive/"dimensions/mineflux/hub/synthetic.dat").read_bytes()
        except PermissionError:pass
        else:raise ValueError("archive read unexpectedly permitted")
        game=root/"fresh";game.mkdir()
        env=os.environ.copy();env.update(GRADLE_USER_HOME=str(root/"gradle-home"),MINEFLUX_NO_OPEN_GAME=str(game))
        require(run(["bash","gradlew","--no-daemon","--console=plain","classes"],env=env,
            cwd=project,log=root/"compile.log",timeout=1200)==0,"NeoForge compile failed")
        data.append(case(project,root,"fresh",token,positive=True))
        # New nonce, JVM, exactly the same saved world.
        (game/("NOOPEN-"+data[-1]["nonce"])).unlink()
        data.append(case(project,root,"fresh",token,positive=True))
        d=root/"persisted";d.mkdir();shutil.copytree(game/"world",d/"world")
        inject_persisted(project,d/"world")
        data.append(case(project,root,"persisted",token,legacy="mineflux:mines"))
        d=root/"pack/world/datapacks/legacy_reintroduced"
        (d/"data/mineflux/dimension").mkdir(parents=True)
        (d/"pack.mcmeta").write_text('{"pack":{"pack_format":48,"description":"synthetic old stem"}}')
        (d/"data/mineflux/dimension/hub.json").write_bytes(
            (project/"src/main/resources/data/mineflux/dimension/nexus_v2.json").read_bytes())
        data.append(case(project,root,"pack",token,legacy="mineflux:hub"))
        typ=project/"src/main/resources/data/mineflux/dimension_type/hub.json"
        require(blob(typ.read_bytes())==BASE_FILES[
            "src/main/resources/data/mineflux/dimension_type/hub.json"],"shared type drift")
        typ.unlink()
        env["MINEFLUX_NO_OPEN_GAME"]=str(root/"missingtype")
        require(run(["bash","gradlew","--no-daemon","--console=plain","processResources","--rerun-tasks"],env=env,
            cwd=project,log=root/"missingtype-resources.log",timeout=240)==0,"type negative processResources failed")
        require(not (project/"build/resources/main/data/mineflux/dimension_type/hub.json").exists(),"stale shared type in generated resources")
        data.append(case(project,root,"missingtype",token,missing_type=True))
    finally:
        archive.chmod(0o700)
        require(manifest(archive)==before,"cold synthetic archive changed")
        (root/"report.json").write_text(json.dumps({"pin":PIN,"cases":data,"archive_unchanged":True,
            "scope":"same UID mode 000 synthetic sentinel; no production ingress/migration/geometry",
            "pass":len(data)==5},indent=2))
    require(len(data)==5,"incomplete campaign")
    print("NOOPEN_REGISTRY_ONLY_PASS (NOT ACTIVATION)",root)
if __name__=="__main__":main()
