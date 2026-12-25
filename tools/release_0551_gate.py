"""Fail-closed release verification for MineFlux 0.55.1 (no network or writes except extraction).
The caller authenticates GitHub and obtains fresh API responses. No JAR code is executed.
"""
import hashlib
import json
import pathlib
import re
import struct
import sys
import tomllib
import zipfile
from datetime import datetime

REPO = "Kaihub12/Mineflux-V.0"
VERSION = "0.55.1"
JAR = "mineflux-" + VERSION + ".jar"
SHA = re.compile(r"[0-9a-f]{40}")
DIGEST = re.compile(r"sha256:[0-9a-f]{64}")
REQUIRED_STEPS = (
    "Validar catálogo TESTES, ângulos, painel e correlação de pedidos",
    "Validar gate de publicação e integridade /mf (testes unitários)",
    "Build Gradle (retry apenas para falhas HTTP temporárias)",
    "Validar JAR final",
    "Testar TESTES real, cancelamento correlacionado, posição e isolamento",
    "Testar paridade dos oito comandos /mf, autorização e confirmação",
    "Reabrir diretamente a 0.53 oficial na candidata",
    "Reabrir checkpoint interno 0.54 na versão conjunta 0.55",
    "Reabrir diretamente a 0.55.0 oficial na 0.55.1",
    "Testar migrações diretas v29–v39 em saves isolados (três inicializações cada)",
    "Proteger Nexus legado e região sem metadados em servidor dedicado",
    "Testar reparo do NPC antigo em servidor dedicado",
    "Confirmar SHA do JAR exercitado na migração direta",
)
MF_CLASSES = ("client/AdminScreen", "client/TestsScreen", "client/TestsLayout", "core/qa/QaViews",
              "core/qa/AdminPolicy", "core/qa/AdminRequestIdentity", "core/qa/TestPolicy",
              "net/AdminNet", "net/TestNet", "mine/AdminService", "mine/MineCommands", "qa/TestService")
HISTORY_CLASSES = ("core/SnapWire", "ascension/AscensionService",
                   "guardian/GuardianEntity", "trial/TrialService",
                   "client/hologram/GauntletProjectionRenderer")
MF_LABELS = ("qa.mineflux.ui.tab", "qa.mineflux.ui.status.cancelling",
             "admin.mineflux.panel.status.unknown", "admin.mineflux.panel.status.review_required")
PREFIX = "br/com/mineflux/"
def require(condition, message):
    if not condition:
        raise ValueError(message)

def read_json(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)

def sha(path):
    with open(path, "rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()

def timestamp(s):
    return datetime.fromisoformat(s.replace("Z", "+00:00"))

def successful_run(r, head, run_id, attempt, repo=REPO):
    require(r["id"] == run_id and r["run_attempt"] == attempt, "workflow id/attempt")
    require(r["head_sha"] == head and SHA.fullmatch(head), "head mismatch")
    require(r["name"] == "build" and r["path"] == ".github/workflows/build.yml", "wrong workflow")
    require(r["head_branch"] == "main" and r["event"] == "push", "not main push")
    require(r["repository"]["full_name"] == repo and r["head_repository"]["full_name"] == repo, "foreign repository")
    require(r["status"] == "completed" and r["conclusion"] == "success", "build unsuccessful")

def required_jobs(payload, run_id, head):
    jobs = payload["jobs"]
    require(payload["total_count"] == len(jobs), "truncated jobs")
    def get(name):
        found = [j for j in jobs if j["name"] == name]
        require(len(found) == 1, "missing/duplicate job: " + name)
        j = found[0]
        require(j["run_id"] == run_id and j["head_sha"] == head and j["status"] == "completed"
                and j["conclusion"] == "success", "job not successful: " + name)
        return j
    build = get("build")
    stable = get("Migração direta do último release estável 0.48.1")
    def passed_step(j, name):
        steps = [s for s in j["steps"] if s["name"] == name]
        require(len(steps) == 1 and steps[0]["status"] == "completed" and
                steps[0]["conclusion"] == "success", "step missing/skipped/failed: " + name)
    for name in REQUIRED_STEPS:
        passed_step(build, name)
    passed_step(stable, "Reabrir a 0.48.1 original na 0.55 e validar recibo e Nexus")

def select_artifact(data, r, head):
    require(data["total_count"] == len(data["artifacts"]), "truncated artifacts")
    name = JAR[:-4] + "-" + head
    found = [a for a in data["artifacts"] if a["name"] == name]
    require(len(found) == 1, "missing/duplicate artifact")
    a = found[0]
    require(type(a["id"]) is int and a["id"] > 0 and a["expired"] is False, "expired artifact")
    require(0 < a["size_in_bytes"] <= 32*1024*1024 and DIGEST.fullmatch(a["digest"]), "missing artifact bytes/digest")
    require(timestamp(a["created_at"]) >= timestamp(r["run_started_at"]), "artifact predates run attempt")
    w = a["workflow_run"]
    require(w["id"] == r["id"] and w["head_sha"] == head and w["head_branch"] == "main" and
            w["repository_id"] == r["repository"]["id"] == w["head_repository_id"], "artifact run origin")
    return a

class ClassReader:
    def __init__(self, data):
        self.data, self.i = data, 0
    def take(self, n):
        require(0 <= n <= len(self.data)-self.i, "class truncated")
        b = self.data[self.i:self.i+n]; self.i += n; return b
    def num(self, n): return int.from_bytes(self.take(n), "big")

def verify_protocol(data, expected):
    r = ClassReader(data)
    require(r.take(4) == b"\xca\xfe\xba\xbe" and r.num(2) == 0 and r.num(2) == 65, "not Java21 class")
    cp = [None] * r.num(2)
    i=1
    while i < len(cp):
        t=r.num(1)
        if t==1: cp[i]=(t,r.take(r.num(2)))
        elif t in (3,4): cp[i]=(t,r.take(4))
        elif t in (5,6): cp[i]=(t,r.take(8)); i+=1
        elif t in (7,8,16,19,20): cp[i]=(t,r.num(2))
        elif t in (9,10,11,12,17,18): cp[i]=(t,r.num(2),r.num(2))
        elif t==15: cp[i]=(t,r.num(1),r.num(2))
        else: raise ValueError("unknown class constant")
        i+=1
    def get(i,t):
        require(0<i<len(cp) and cp[i] and cp[i][0]==t, "invalid constant pool type")
        return cp[i][1:]
    def utf(i): return get(i,1)[0]
    def attrs(read_code=False):
        out=[]
        for _ in range(r.num(2)):
            n=utf(r.num(2));v=r.take(r.num(4))
            if read_code and n==b"Code":
                c=ClassReader(v);c.take(4);out.append(c.take(c.num(4)))
        return out
    r.take(6);r.take(2*r.num(2))
    for _ in range(r.num(2)):
        r.take(6);attrs()
    found=[]
    event=b"net/neoforged/neoforge/network/event/RegisterPayloadHandlersEvent"
    registrar=b"net/neoforged/neoforge/network/registration/PayloadRegistrar"
    desc=b"(L"+event+b";)V"
    for _ in range(r.num(2)):
        access=r.num(2);name=utf(r.num(2));dtype=utf(r.num(2))
        match=name==b"register" and dtype==desc
        code=attrs(match)
        if match:
            require(access & 8 and len(code)==1,"bad register method")
            found.append(code[0])
    require(len(found)==1,"missing/duplicate register")
    c=ClassReader(found[0])
    # Actual published method starts by event.registrar("42"), not by merely
    # containing the string somewhere in the constant pool.
    require(c.num(1)==0x2a,"register no longer starts with event")
    op=c.num(1);require(op in (0x12,0x13),"expected constant load")
    s=get(c.num(1 if op==0x12 else 2),8)[0]
    require(utf(s)==str(expected).encode(),"wrong compiled protocol")
    require(c.num(1)==0xb6,"expected registrar call")
    owner,nt=get(c.num(2),10);name,dtype=get(nt,12)
    require(utf(get(owner,7)[0])==event and utf(name)==b"registrar"
            and utf(dtype)==b"(Ljava/lang/String;)L"+registrar+b";","wrong registrar target")

def manifest_fields(data):
    lines = data.decode("utf-8").replace("\r\n", "\n").splitlines()
    main={}
    for line in lines:
        if not line: break
        if line.startswith(" "):
            require(bool(main), "bad manifest continuation")
            main[last]+=line[1:]
        else:
            key,val=line.split(": ",1)
            require(key not in main, "duplicate manifest attribute")
            main[key]=val;last=key
    return main

def validate_jar(path, version, head, source=None):
    require(version in ("0.55.0", VERSION) and SHA.fullmatch(head),"invalid version or head")
    require(0<path.stat().st_size<=32*1024*1024,"invalid JAR size")
    with zipfile.ZipFile(path) as j:
        names=j.namelist()
        require(len(names)==len(set(names)) and j.testzip() is None, "duplicate/invalid JAR")
        fields=manifest_fields(j.read("META-INF/MANIFEST.MF"))
        require(fields["Implementation-Version"]==version and fields["MineFlux-Commit"]==head,"JAR identity")
        meta=tomllib.loads(j.read("META-INF/neoforge.mods.toml").decode())
        mods=meta["mods"]; require(meta["modLoader"]=="javafml" and meta["loaderVersion"]=="[4,)" and
              len(mods)==1 and mods[0]["modId"]=="mineflux" and mods[0]["version"]==version,"mod metadata")
        deps=meta["dependencies"]["mineflux"]
        for dep,wanted in (("minecraft","[1.21.1,1.21.2)"),("neoforge","[21.1,)")):
            d=[x for x in deps if x["modId"]==dep]
            require(len(d)==1 and d[0]["type"]=="required" and d[0]["side"]=="BOTH"
                    and d[0]["versionRange"]==wanted,"dependency metadata "+dep)
        for c in HISTORY_CLASSES + (MF_CLASSES if version==VERSION else ()):
            entry=PREFIX+c+".class"
            require(entry in names and j.read(entry)[:8]==b"\xca\xfe\xba\xbe\x00\x00\x00\x41","missing/non-Java21 class "+entry)
        verify_protocol(j.read(PREFIX+"net/Network.class"),42 if version==VERSION else 41)
        for loc in ("pt_br", "en_us"):
            p="assets/mineflux/lang/"+loc+".json";raw=j.read(p);labels=json.loads(raw)
            if version==VERSION:
                require(all(isinstance(labels.get(k),str) and labels[k] for k in MF_LABELS),"missing /mf labels "+loc)
                if source is not None:
                    require(raw==(source/"src/main/resources"/p).read_bytes(),"JAR/source locale differs")
        require(not any(re.search(r"\.(zip|7z|rar|mp4|mov|m4v|webm|mkv|avi|mp3|aac|wav|flac|jpe?g)$",n,re.I) for n in names),"unapproved media")
    return sha(path)

def extract(arch,a,out,head,source):
    require("sha256:"+sha(arch)==a["digest"],"artifact ZIP digest mismatch")
    with zipfile.ZipFile(arch) as z:
        require(z.namelist()==[JAR] and z.getinfo(JAR).file_size<=32*1024*1024 and z.testzip() is None,"unexpected artifact archive")
        with out.open("xb") as f:f.write(z.read(JAR))
    return validate_jar(out,VERSION,head,source)

def released_asset(r, version):
    wanted="mineflux-"+version+".jar"
    require(r["tag_name"]=="v"+version and r["draft"] is False and r["prerelease"] is False,"not a normal release")
    assets={x["name"]:x for x in r["assets"]}
    require(len(assets)==len(r["assets"]) and set(assets)=={wanted,wanted+".sha256"},"release asset names")
    for a in assets.values():
        require(a["state"]=="uploaded" and DIGEST.fullmatch(a["digest"]) and
                a["browser_download_url"]=="https://github.com/"+REPO+"/releases/download/v"+version+"/"+a["name"],
                "release asset metadata")
    return assets

def verify_release_files(r, version, head, folder):
    a=released_asset(r,version);n="mineflux-"+version+".jar"
    jar,companion=folder/n,folder/(n+".sha256")
    require(all((folder/k).stat().st_size==v["size"] and "sha256:"+sha(folder/k)==v["digest"] for k,v in a.items()),"release bytes mismatch")
    h=validate_jar(jar,version,head)
    require(companion.read_text().strip()==h+"  "+n,"release checksum companion")
    print(h)

def main(args):
    mode=args[0]
    if mode=="select":
        r=read_json(args[1]);head=args[4];successful_run(r,head,int(args[5]),int(args[6]))
        required_jobs(read_json(args[2]),int(args[5]),head)
        print(json.dumps(select_artifact(read_json(args[3]),r,head)))
    elif mode=="extract":
        print(extract(pathlib.Path(args[1]),read_json(args[2]),pathlib.Path(args[3]),args[4],pathlib.Path(args[5])))
    elif mode=="release":
        verify_release_files(read_json(args[1]),args[2],args[3],pathlib.Path(args[4]))
    else:raise ValueError("unsupported gate mode")
if __name__=="__main__": main(sys.argv[1:])
