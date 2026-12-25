"""Offline regression tests: mocked API responses/class bytes, no release/network act."""
import copy, unittest, struct, tempfile
from datetime import datetime, timezone
from release_0551_gate import *

HEAD="1"*40
def run():
    repo={"full_name":REPO,"id":123}
    return dict(id=9,run_attempt=3,head_sha=HEAD,name="build",path=".github/workflows/build.yml",head_branch="main",
                event="push",repository=repo,head_repository=repo,status="completed",conclusion="success",run_started_at="2026-12-25T04:00:00Z")
def jobs():
    def step(n): return dict(name=n,status="completed",conclusion="success")
    def job(n,steps): return dict(name=n,run_id=9,head_sha=HEAD,status="completed",conclusion="success",steps=[step(s) for s in steps])
    return dict(total_count=2,jobs=[job("build",REQUIRED_STEPS),
        job("Migração direta do último release estável 0.48.1",["Reabrir a 0.48.1 original na 0.55 e validar recibo e Nexus"])])
def artifacts():
    return dict(total_count=1,artifacts=[dict(id=22,name=JAR[:-4]+"-"+HEAD,expired=False,size_in_bytes=1000,
        digest="sha256:"+"0"*64,created_at="2026-12-25T05:00:00Z",
        workflow_run=dict(id=9,head_sha=HEAD,head_branch="main",repository_id=123,head_repository_id=123))])
def normal():
    wanted=JAR
    return {"tag_name":"v"+VERSION,"draft":False,"prerelease":False,"assets":[
        dict(name=n,state="uploaded",digest="sha256:"+"0"*64,size=1,
             browser_download_url="https://github.com/"+REPO+"/releases/download/v"+VERSION+"/"+n)
        for n in (wanted,wanted+".sha256")]}
def klass(protocol=42,owner="net/neoforged/neoforge/network/event/RegisterPayloadHandlersEvent",call="registrar",major=65):
    # Minimal artificial class data: exercises parser, does not represent runnable JVM code.
    u2=lambda n:struct.pack(">H",n)
    u4=lambda n:struct.pack(">I",n)
    s=lambda v:b"\x01"+u2(len(v.encode()))+v.encode()
    one=lambda t,i:bytes([t])+u2(i)
    two=lambda t,i,j:bytes([t])+u2(i)+u2(j)
    actualevent="net/neoforged/neoforge/network/event/RegisterPayloadHandlersEvent"
    desc="(Ljava/lang/String;)Lnet/neoforged/neoforge/network/registration/PayloadRegistrar;"
    cp=[s("register"),s("(L"+actualevent+";)V"),s("Code"),s(str(protocol)),one(8,4),s(owner),one(7,6),s(call),s(desc),two(12,8,9),two(10,7,10)]
    code=b"\x2a\x12\x05\xb6\x00\x0b\xb1"
    body=u2(1)+u2(1)+u4(len(code))+code+u2(0)+u2(0)
    return b"\xca\xfe\xba\xbe"+u2(0)+u2(major)+u2(len(cp)+1)+b"".join(cp)+u2(0)+u2(0)+u2(0)+u2(0)+u2(0)+u2(1)+u2(8)+u2(1)+u2(2)+u2(1)+u2(3)+u4(len(body))+body+u2(0)
class Gate(unittest.TestCase):
    def test_run(self):
        successful_run(run(),HEAD,9,3)
        for k,v in [("id",5),("run_attempt",2),("head_sha","2"*40),("event","pull_request"),("head_branch","qa/mf-0551"),("conclusion","failure"),("path",".github/workflows/qa-mf.yml"),("head_repository",{"full_name":"other/repo"})]:
            r=run();r[k]=v
            with self.subTest(k=k),self.assertRaises(ValueError): successful_run(r,HEAD,9,3)
    def test_jobs(self):
        required_jobs(jobs(),9,HEAD)
        for field,bad in [("conclusion","skipped"),("head_sha","0"*40),("run_id",8)]:
            j=jobs();j["jobs"][0][field]=bad
            with self.subTest(field=field),self.assertRaises(ValueError): required_jobs(j,9,HEAD)
        for n in REQUIRED_STEPS:
            j=jobs();j["jobs"][0]["steps"]=[s for s in j["jobs"][0]["steps"] if s["name"]!=n]
            with self.subTest(missing=n),self.assertRaises(ValueError): required_jobs(j,9,HEAD)
        j=jobs();j["jobs"][0]["steps"][-1]["conclusion"]="skipped"
        with self.assertRaises(ValueError): required_jobs(j,9,HEAD)
    def test_artifacts(self):
        self.assertEqual(select_artifact(artifacts(),run(),HEAD)["id"],22)
        for k,v in [("name","qa-only-mineflux-0551-"+HEAD),("expired",True),("created_at","2026-12-25T03:00:00Z"),("digest",None),("size_in_bytes",32*1024*1024+1)]:
            a=artifacts();a["artifacts"][0][k]=v
            with self.subTest(k=k),self.assertRaises((ValueError,TypeError)): select_artifact(a,run(),HEAD)
        a=artifacts();a["artifacts"][0]["workflow_run"]["head_sha"]="3"*40
        with self.assertRaises(ValueError): select_artifact(a,run(),HEAD)
        a=artifacts();a["artifacts"]*=2;a["total_count"]=2
        with self.assertRaises(ValueError): select_artifact(a,run(),HEAD)
    def test_release_fields(self):
        released_asset(normal(),VERSION)
        for k,v in [("draft",True),("prerelease",True),("tag_name","v0.55.0")]:
            r=normal();r[k]=v
            with self.subTest(k=k),self.assertRaises(ValueError): released_asset(r,VERSION)
        r=normal();r["assets"].append(r["assets"][0])
        with self.assertRaises(ValueError): released_asset(r,VERSION)
        r=normal();r["assets"][0]["browser_download_url"]="https://example.com/"
        with self.assertRaises(ValueError): released_asset(r,VERSION)
    def test_protocol(self):
        verify_protocol(klass(42),42);verify_protocol(klass(41),41)
        for k in (klass(41),klass(42,call="other"),klass(42,owner="other"),klass(42,major=61),klass(42)[:-20]):
            with self.assertRaises(ValueError): verify_protocol(k,42)
    def test_manifest(self):
        fields=manifest_fields(b"Manifest-Version: 1.0\r\nMineFlux-Commit: abc\r\n def\r\n\r\nSkip: extra")
        self.assertEqual(fields["MineFlux-Commit"],"abcdef");self.assertNotIn("Skip",fields)
        with self.assertRaises(ValueError):manifest_fields(b"MineFlux-Commit: a\nMineFlux-Commit: b\n")
    def test_actual_zip(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=pathlib.Path(tmp);jar=root/JAR;archive=root/"action.zip";source=root/"src";dest=root/"out.jar"
            manifest=("Manifest-Version: 1.0\r\nImplementation-Version: "+VERSION+"\r\nMineFlux-Commit: "+HEAD+"\r\n\r\n")
            meta='''modLoader="javafml"
loaderVersion="[4,)"
[[mods]]
modId="mineflux"
version="0.55.1"
[[dependencies.mineflux]]
modId="minecraft"
type="required"
side="BOTH"
versionRange="[1.21.1,1.21.2)"
[[dependencies.mineflux]]
modId="neoforge"
type="required"
side="BOTH"
versionRange="[21.1,)"
'''
            with zipfile.ZipFile(jar,"w") as z:
                z.writestr("META-INF/MANIFEST.MF",manifest);z.writestr("META-INF/neoforge.mods.toml",meta)
                for c in HISTORY_CLASSES+MF_CLASSES:z.writestr(PREFIX+c+".class",b"\xca\xfe\xba\xbe\x00\x00\x00\x41")
                z.writestr(PREFIX+"net/Network.class",klass())
                for loc in ("en_us","pt_br"):
                    z.writestr("assets/mineflux/lang/"+loc+".json",json.dumps(dict.fromkeys(MF_LABELS,"valid")))
            with zipfile.ZipFile(archive,"w") as z:z.write(jar,JAR)
            a={"digest":"sha256:"+sha(archive)}
            with zipfile.ZipFile(jar) as z:
                for loc in ("en_us","pt_br"):
                    p="assets/mineflux/lang/"+loc+".json"
                    f=source/"src/main/resources"/p;f.parent.mkdir(parents=True,exist_ok=True);f.write_bytes(z.read(p))
            self.assertEqual(extract(archive,a,dest,HEAD,source),sha(jar))
            self.assertEqual(dest.read_bytes(),jar.read_bytes())
            with self.assertRaises(FileExistsError):extract(archive,a,dest,HEAD,source)
            with self.assertRaises(ValueError):extract(archive,{"digest":"sha256:"+"a"*64},root/"bad.jar",HEAD,source)
            with self.assertRaises(ValueError):validate_jar(jar,VERSION,"2"*40,source)
            f.write_text("{}")
            with self.assertRaises(ValueError):validate_jar(jar,VERSION,HEAD,source)
            other=root/"extra.zip"
            with zipfile.ZipFile(other,"w") as z:z.write(jar,JAR);z.writestr("extra.txt","unexpected")
            with self.assertRaises(ValueError):extract(other,{"digest":"sha256:"+sha(other)},root/"extra.jar",HEAD,source)
if __name__=="__main__": unittest.main()
