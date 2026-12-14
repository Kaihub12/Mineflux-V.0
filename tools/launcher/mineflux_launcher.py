"""MineFlux Launcher — interface própria, motor Prism oficial e autenticação Microsoft."""
import json, os, re, shutil, subprocess, sys, tempfile, threading, queue, zipfile, webbrowser
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(PROJECT / "tools" / "performance"))
import mineflux_configurador as perf

DATA = Path(os.environ.get("LOCALAPPDATA", str(Path.home()))) / "MineFlux"
PRISM = DATA / "prism"
INSTANCE = PRISM / "instances" / "MineFlux"
GAME = INSTANCE / "minecraft"
DEV_TEST = DATA / "dev-test"
MC = "1.21.1"
MODS = set(perf.PROJECTS)
GITHUB = "https://github.com/Kaihub12/Mineflux-V.0"
PROFILES = ("AUTOMÁTICO", "MÍNIMO", "MÉDIO", "MÁXIMO")

def properties():
    data={}
    for line in (PROJECT / "gradle.properties").read_text("utf-8").splitlines():
        k,sep,v=line.partition("=")
        if sep: data[k.strip()]=v.strip()
    if not re.fullmatch(r"21\.1\.\d+",data.get("neo_version","")):
        raise ValueError("Versão NeoForge inesperada.")
    if not re.fullmatch(r"\d+\.\d+\.\d+(?:[-.][A-Za-z0-9.-]+)?",data.get("mod_version","")):
        raise ValueError("Versão MineFlux inválida.")
    return data

def pack(neo):
    return {"formatVersion":1,"components":[
        {"uid":"net.minecraft","version":MC,"important":True},
        {"uid":"net.neoforged","version":neo}]}

def set_cfg(raw, mb):
    # Preserve every unrelated Prism setting, including authentication settings.
    values={"OverrideMemory":"true","MinMemAlloc":"512" if mb>=2048 else "256","MaxMemAlloc":str(mb)}
    lines=[]
    for line in raw.splitlines():
        key,sep,_=line.partition("=")
        if sep and key in values: continue
        lines.append(line)
    return "\n".join(lines+[k+"="+v for k,v in values.items()])+"\n"

def safe_path(p,root):
    p=Path(p); root=Path(root)
    if not p.resolve().is_relative_to(root.resolve()): raise ValueError("Caminho fora da instalação: "+str(p))
    # Reject junctions/symlinks, including parents.
    for x in (p,*p.parents):
        if x.is_symlink() or (hasattr(x,"is_junction") and x.is_junction()):
            raise ValueError("Link/junção não permitido: "+str(x))
        if x.exists() and getattr(x.stat(follow_symlinks=False),"st_file_attributes",0)&0x400:
            raise ValueError("Ponto de reanálise não permitido: "+str(x))
    return p

def find_prism():
    candidates=[]
    found=shutil.which("prismlauncher.exe")
    if found: candidates.append(Path(found))
    for base in ("LOCALAPPDATA","ProgramFiles","ProgramFiles(x86)"):
        if os.environ.get(base):
            p=Path(os.environ[base])
            candidates += [p/"Programs"/"PrismLauncher"/"prismlauncher.exe",p/"PrismLauncher"/"prismlauncher.exe"]
    return next((p for p in candidates if p.is_file()),None)

def closed():
    perf.closed_check()
    p=subprocess.run(["tasklist.exe","/FO","CSV","/NH"],capture_output=True,text=True,errors="replace",timeout=15,creationflags=0x08000000)
    if p.returncode or re.search(r'^"prismlauncher\.exe"',p.stdout,re.I|re.M):
        raise ValueError("Feche o Prism Launcher e o Minecraft antes de alterar a instalação.")

def choose(h, requested, sodium=False):
    if not h.get("ram") or not h.get("cores") or "64" not in str(h.get("arch","")):
        raise ValueError("Hardware incompleto. É necessário confirmar RAM, núcleos e Windows 64 bits.")
    gl=h.get("gl",{})
    if not gl.get("core") or perf.gl_version(gl)<(3,2):
        raise ValueError("OpenGL 3.2 Core não confirmado. Atualize o driver; Mesa isolado é experimental. Nenhuma alteração aplicada.")
    software=perf.software(gl)
    selected=perf.auto_profile(h) if requested=="AUTOMÁTICO" else requested
    if selected not in perf.PROFILES: raise ValueError("Perfil inválido")
    if software: selected="MÍNIMO"
    mb=perf.heap(h["ram"],selected)
    if not mb: raise ValueError("Memória insuficiente para perfil seguro.")
    desired={"lithium","ferritecore"}
    if sodium and not software and perf.gl_version(gl)>=(4,5): desired.add("sodium")
    return selected,mb,desired

def build_jar(log, rebuild=False):
    ver=properties()["mod_version"]
    dest=PROJECT/"build"/"libs"/("mineflux-"+ver+".jar")
    if rebuild or not dest.is_file():
        log("Compilando MineFlux localmente (JDK 21 necessário)...")
        flags=["cmd.exe","/d","/c","gradlew.bat","--no-daemon","--max-workers=2","jar"]
        with subprocess.Popen(flags,cwd=PROJECT,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors="replace") as proc:
            for line in proc.stdout: log(line.rstrip())
            if proc.wait(): raise RuntimeError("Build falhou; a instalação anterior foi preservada.")
    if not dest.is_file() or perf.mod_ids(dest)!={"mineflux"}:
        raise ValueError("JAR MineFlux ausente ou identidade inválida.")
    with zipfile.ZipFile(dest) as z:
        manifest=z.read("META-INF/MANIFEST.MF").decode("utf-8","replace")
        if "Implementation-Version: "+ver not in manifest.splitlines():
            raise ValueError("Versão interna do JAR não corresponde ao projeto.")
    return dest

def plan(instance, jar, profile, mb, desired, download=perf.mod_download):
    if not desired <= MODS: raise ValueError("Mod não permitido")
    game=instance/"minecraft"; mods=game/"mods"
    cfg=instance/"instance.cfg"; pk=instance/"mmc-pack.json"
    neo=properties()["neo_version"]
    if instance.exists() and not (cfg.is_file() and pk.is_file()):
        # Re-creation after a complete rollback is allowed only for our own
        # recorded installation; never adopt an arbitrary existing directory.
        manifests=list((instance/".mineflux-backups").glob("*/manifest.json"))
        owned=False
        for mpath in manifests:
            safe_path(mpath,instance)
            try:
                m=json.loads(mpath.read_text("utf-8"))
                if m.get("root")==str(instance.resolve()) and m.get("state")=="restored" and any(
                    r.get("path")==str(cfg.resolve()) and r.get("before") is None for r in m.get("files",[])):
                    owned=True
            except (ValueError,OSError): pass
        if cfg.exists() or pk.exists() or not owned:
            raise ValueError("Instância parcial ou desconhecida. Inspecione antes de continuar.")
    if pk.exists():
        old=json.loads(pk.read_text("utf-8"))
        components={c["uid"]:c["version"] for c in old["components"] if "version" in c}
        if components.get("net.minecraft")!=MC or components.get("net.neoforged")!=neo:
            raise ValueError("Versão da instância diverge; atualize o loader pelo Prism antes de prosseguir.")
    changes={}
    if not pk.exists(): changes[pk]=json.dumps(pack(neo),indent=2).encode()
    raw=cfg.read_text("utf-8") if cfg.exists() else "name=MineFlux\nInstanceType=OneSix\n"
    changes[cfg]=set_cfg(raw,mb).encode()
    # Never touch the existing world directories.
    opt=game/"options.txt"
    if opt.is_file():
        new,_=perf.edit_options(opt.read_bytes().decode("utf-8"),profile)
    else:
        new="".join(k+":"+str(v).lower()+"\n" for k,v in perf.PROFILES[profile].items())
    changes[opt]=new.encode()
    config=game/"config"/"mineflux-client.toml"
    if config.is_file():
        new,_=perf.edit_mineflux_config(config.read_bytes().decode("utf-8"),profile)
    else:
        new="".join(k+" = "+str(v).lower()+"\n" for k,v in perf.MINEFLUX_PROFILES[profile].items())
    changes[config]=new.encode()
    desired_payloads={"mineflux":(jar.name,jar.read_bytes())}
    for mid in sorted(desired):
        name,data,_=download(mid)
        desired_payloads[mid]=(name,data)
    for p in mods.glob("*.jar"):
        safe_path(p,instance)
        ids=perf.mod_ids(p)
        if ids & (MODS|{"mineflux"}):
            if len(ids)!=1: raise ValueError("JAR combinado não alterado: "+p.name)
            mid=next(iter(ids))
            target=desired_payloads.get(mid)
            if target is None or target[0]!=p.name: changes[p]=None
    for mid,(name,data) in desired_payloads.items():
        if Path(name).name!=name or not name.endswith(".jar"): raise ValueError("Nome de JAR inválido.")
        target=mods/name
        if target.exists() and perf.mod_ids(target)!={mid}: raise ValueError("Colisão de JAR: "+name)
        changes[target]=data
    for p in changes: safe_path(p,instance)
    return changes

def plan_dev_test(root,profile,desired,download=perf.mod_download):
    """Prepare an isolated authenticated test client; never copy MineFlux's JAR over its source set."""
    if profile not in perf.PROFILES or not desired<=MODS:
        raise ValueError("Perfil ou mod de teste inválido.")
    safe_path(root,root)
    mods=safe_path(root/"mods",root)
    opt=safe_path(root/"options.txt",root)
    config=safe_path(root/"config"/"mineflux-client.toml",root)
    changes={}
    if opt.exists():
        new,_=perf.edit_options(opt.read_bytes().decode("utf-8"),profile)
    else:
        new="".join(k+":"+str(v).lower()+"\n" for k,v in perf.PROFILES[profile].items())
    changes[opt]=new.encode()
    if config.exists():
        new,_=perf.edit_mineflux_config(config.read_bytes().decode("utf-8"),profile)
    else:
        new="".join(k+" = "+str(v).lower()+"\n" for k,v in perf.MINEFLUX_PROFILES[profile].items())
    changes[config]=new.encode()
    payloads={}
    for mid in sorted(desired):
        name,data,_=download(mid)
        if Path(name).name!=name or not name.endswith(".jar"):
            raise ValueError("Nome de JAR inválido.")
        payloads[mid]=(name,data)
    for p in mods.glob("*.jar"):
        safe_path(p,root)
        ids=perf.mod_ids(p)
        if "mineflux" in ids:
            raise ValueError("Remova o JAR MineFlux da pasta de teste: o Gradle carrega o código-fonte diretamente.")
        if ids & MODS:
            if len(ids)!=1: raise ValueError("JAR combinado não alterado: "+p.name)
            target=payloads.get(next(iter(ids)))
            if target is None or target[0]!=p.name: changes[p]=None
    for mid,(name,data) in payloads.items():
        target=safe_path(mods/name,root)
        if target.exists() and perf.mod_ids(target)!={mid}:
            raise ValueError("Colisão de JAR: "+name)
        changes[target]=data
    return changes

def dev_test_command(root,mb):
    if not isinstance(mb,int) or not 1024<=mb<=8192:
        raise ValueError("Heap de teste inválido.")
    env=os.environ.copy()
    env["MINEFLUX_DEV_TEST_DIR"]=str(root.resolve())
    env["MINEFLUX_DEV_TEST_HEAP"]=str(mb)
    # Keep the existing Gradle client configuration untouched.
    return ["cmd.exe","/d","/c","gradlew.bat","--no-daemon","--max-workers=2","runPerformanceTest"],env

def run_dev_test(root,mb):
    args,env=dev_test_command(root,mb)
    # Dedicated terminal keeps official DevLogin device codes and credentials
    # out of the MineFlux UI log; no identity or auth parameters are passed.
    proc=subprocess.Popen(args,cwd=PROJECT,env=env,creationflags=subprocess.CREATE_NEW_CONSOLE)
    if proc.wait(): raise RuntimeError("Teste NeoForge falhou. Verifique o log local do cliente.")

def restore_latest(instance,dev=False):
    backups=instance/".mineflux-backups"
    for b in sorted(backups.glob("*"),reverse=True):
        mp=b/"manifest.json"
        if not mp.is_file(): continue
        m=json.loads(mp.read_text("utf-8"))
        if m.get("state")!="applied": continue
        for rec in m["files"]:
            p=safe_path(Path(rec["path"]),instance)
            game=instance if dev else instance/"minecraft"
            allowed=(game/"options.txt",game/"config"/"mineflux-client.toml")
            if not dev: allowed+=(instance/"instance.cfg",instance/"mmc-pack.json")
            if p not in allowed and not (p.parent==game/"mods" and p.suffix==".jar"):
                raise ValueError("Backup contém caminho não autorizado.")
            if rec["backup"] and not re.fullmatch(r"\d+\.bak",rec["backup"]): raise ValueError("Backup inválido.")
        perf.restore(b,instance)
        return b
    raise ValueError("Nenhum backup aplicado disponível.")

def copy_world(src, instance, dev=False):
    src=Path(src).resolve()
    safe_path(src,src)
    if not (src/"level.dat").is_file(): raise ValueError("Selecione a pasta de um mundo com level.dat.")
    dest=(instance if dev else instance/"minecraft")/"saves"/src.name
    safe_path(dest,instance)
    if dest.exists(): raise ValueError("Já existe mundo com esse nome. Não será sobrescrito.")
    for x in src.rglob("*"):
        safe_path(x,src)
    dest.parent.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(dir=dest.parent) as d:
        staged=Path(d)/"world"
        shutil.copytree(src,staged)
        if dest.exists(): raise ValueError("Mundo de destino já existe.")
        staged.rename(dest)
    return dest

def start_prism(exe,launch=True):
    PRISM.mkdir(parents=True,exist_ok=True)
    args=[str(exe),"--dir",str(PRISM)]
    if launch: args += ["--launch","MineFlux"]
    return subprocess.Popen(args)

def gui():
    import tkinter as tk
    from tkinter import ttk,messagebox as msg,filedialog
    w=tk.Tk(); w.title("MineFlux Launcher"); w.geometry("880x650"); w.minsize(680,580)
    w.configure(bg="#101827")
    style=ttk.Style(w); style.theme_use("clam")
    style.configure("TButton",padding=8)
    style.configure("Play.TButton",background="#26C7C2",foreground="#0A1524",font=("Segoe UI",15,"bold"),padding=12)
    tk.Label(w,text="MINEFLUX",font=("Segoe UI",28,"bold"),fg="#55E8E4",bg="#101827").pack(anchor="w",padx=24,pady=(18,0))
    tk.Label(w,text="LAUNCHER  /  Minecraft Java 1.21.1 + NeoForge",fg="#A8B7CC",bg="#101827",font=("Segoe UI",11)).pack(anchor="w",padx=26,pady=(0,14))
    row=ttk.Frame(w); row.pack(fill="x",padx=24)
    mode=tk.StringVar(value="AUTOMÁTICO")
    ttk.Label(row,text="Perfil:").pack(side="left")
    ttk.Combobox(row,textvariable=mode,values=PROFILES,state="readonly",width=18).pack(side="left",padx=8)
    sodium=tk.BooleanVar(value=False)
    ttk.Checkbutton(row,text="GPU/driver compatíveis com Sodium (confirmado)",variable=sodium).pack(side="left")
    log=tk.Text(w,bg="#0A1220",fg="#C8D7EC",insertbackground="white",relief="flat",wrap="word",font=("Consolas",10),height=13)
    log.pack(fill="both",expand=True,padx=24,pady=14)
    events=queue.Queue(); busy=False
    buttons=[]
    def emit(text): events.put(("log",str(text)))
    def worker(fn):
        nonlocal busy
        if busy:return
        busy=True
        for b in buttons:b.configure(state="disabled")
        def run():
            try: fn()
            except Exception as e: events.put(("error",str(e)))
            finally: events.put(("done",""))
        threading.Thread(target=run,daemon=True).start()
    def pump():
        nonlocal busy
        while True:
            try: kind,text=events.get_nowait()
            except queue.Empty: break
            if kind in ("log","error"):
                log.insert("end",("ERRO: " if kind=="error" else "")+text+"\n");log.see("end")
            if kind=="error": msg.showerror("MineFlux",text)
            if kind=="done":
                busy=False
                for b in buttons:b.configure(state="normal")
        w.after(100,pump)
    def install_prism():
        if find_prism():
            msg.showinfo("MineFlux","Prism já instalado."); return
        if not msg.askyesno("Instalar motor","Instalar Prism Launcher oficial pelo winget? O login Microsoft será feito nele."):return
        def run():
            exe=shutil.which("winget.exe")
            if not exe: raise ValueError("winget ausente. Baixe em https://prismlauncher.org/download/windows/")
            subprocess.run([exe,"install","--exact","--id","PrismLauncher.PrismLauncher"],check=True)
            emit("Prism instalado. Se não for localizado, reabra o launcher.")
        worker(run)
    def play(rebuild=False):
        exe=find_prism()
        if not exe: msg.showerror("MineFlux","Instale o motor Prism pelo botão abaixo.");return
        requested=mode.get(); confirmed=sodium.get()
        if not msg.askyesno("MineFlux","Feche Minecraft e Prism. Preparar/atualizar a instalação com backup e iniciar usando sua conta Microsoft?"):return
        def run():
            closed()
            emit("Detectando hardware e OpenGL...")
            h=perf.detect(); emit(json.dumps(h,ensure_ascii=False,indent=2))
            profile,mb,mods=choose(h,requested,confirmed)
            emit(profile+" / "+str(mb)+" MiB / "+", ".join(sorted(mods)))
            jar=build_jar(emit,rebuild)
            emit("Baixando mods compatíveis e verificando integridade...")
            changes=plan(INSTANCE,jar,profile,mb,mods)
            closed()
            INSTANCE.mkdir(parents=True,exist_ok=True)
            backup=perf.transaction(INSTANCE,changes)
            emit("Backup: "+str(backup))
            emit("Abrindo Prism. No primeiro acesso, adicione sua conta Microsoft com Minecraft Java e conclua a configuração de Java.")
            start_prism(exe)
        worker(run)
    def test_mod():
        requested=mode.get(); confirmed=sodium.get()
        if not msg.askyesno("Teste local do mod","Executar o cliente de desenvolvimento NeoForge em uma instância separada? Use uma conta Microsoft licenciada no DevLogin. Este modo é destinado a testes, não à distribuição do jogo."):
            return
        def run():
            closed()
            emit("Detectando hardware para o teste NeoForge...")
            h=perf.detect(); emit(json.dumps(h,ensure_ascii=False,indent=2))
            profile,mb,mods=choose(h,requested,confirmed)
            emit(profile+" / "+str(mb)+" MiB / "+", ".join(sorted(mods)))
            changes=plan_dev_test(DEV_TEST,profile,mods)
            closed()
            DEV_TEST.mkdir(parents=True,exist_ok=True)
            backup=perf.transaction(DEV_TEST,changes)
            emit("Backup de teste: "+str(backup))
            emit("Abrindo console Gradle/DevLogin. Feche o cliente ao concluir o teste.")
            run_dev_test(DEV_TEST,mb)
            emit("Teste encerrado.")
        worker(run)
    def restore_dev():
        if msg.askyesno("Restaurar teste","Restaurar o último backup do ambiente de teste sem tocar nos mundos?"):
            def run():
                closed();emit("Restaurado: "+str(restore_latest(DEV_TEST,dev=True)))
            worker(run)
    def account():
        exe=find_prism()
        if not exe: msg.showerror("MineFlux","Instale o Prism primeiro.");return
        start_prism(exe,False)
    def diagnostic():
        worker(lambda:emit(json.dumps(perf.detect(),ensure_ascii=False,indent=2)))
    def restore():
        if msg.askyesno("Restaurar","Restaurar último backup sem tocar nos saves? Feche jogo e Prism."):
            def run():
                closed();emit("Restaurado: "+str(restore_latest(INSTANCE)))
            worker(run)
    def import_world(dev=False):
        target=DEV_TEST if dev else INSTANCE
        if not dev and not (INSTANCE/"instance.cfg").is_file():
            msg.showerror("MineFlux","Prepare a instalação primeiro.");return
        folder=filedialog.askdirectory(title="Escolha um mundo antigo (pasta contendo level.dat)",initialdir=str(PROJECT/"run"/"saves"))
        if folder and msg.askyesno("Copiar mundo","Copiar o mundo para o ambiente "+("de teste" if dev else "Prism")+"? A origem não será alterada."):
            def run():
                closed();emit("Mundo copiado: "+str(copy_world(folder,target,dev=dev)))
            worker(run)
    def add(parent,label,command,**kw):
        b=ttk.Button(parent,text=label,command=command,**kw);b.pack(side="left",padx=3,fill="x",expand=True);buttons.append(b)
    action=ttk.Frame(w); action.pack(fill="x",padx=24,pady=4)
    add(action,"JOGAR",play,style="Play.TButton");add(action,"Atualizar / reparar",lambda:play(True));add(action,"Diagnóstico",diagnostic)
    more=ttk.Frame(w);more.pack(fill="x",padx=24,pady=5)
    add(more,"Instalar Prism",install_prism);add(more,"Conta Microsoft",account);add(more,"Importar mundo",import_world);add(more,"Restaurar",restore)
    devrow=ttk.Frame(w);devrow.pack(fill="x",padx=24,pady=5)
    add(devrow,"Testar mod (NeoForge)",test_mod)
    add(devrow,"Restaurar teste",restore_dev)
    add(devrow,"Importar save de teste",lambda:import_world(True))
    add(devrow,"Pasta do teste",lambda:(DEV_TEST.mkdir(parents=True,exist_ok=True),os.startfile(str(DEV_TEST))))
    footer=ttk.Frame(w);footer.pack(fill="x",padx=24,pady=(4,14))
    add(footer,"Pasta MineFlux",lambda:(DATA.mkdir(parents=True,exist_ok=True),os.startfile(str(DATA))))
    add(footer,"Drivers / Mesa",lambda:webbrowser.open("https://github.com/pal1000/mesa-dist-win"))
    add(footer,"Projeto",lambda:webbrowser.open(GITHUB))
    emit("Instância: "+str(INSTANCE));emit("Teste isolado: "+str(DEV_TEST));emit("Use uma conta Microsoft com licença Java. Nenhum token é solicitado ou armazenado por este aplicativo.")
    def on_close():
        if busy: msg.showinfo("MineFlux","Aguarde a operação atual terminar antes de fechar.")
        else:w.destroy()
    w.protocol("WM_DELETE_WINDOW",on_close);pump();w.mainloop()

if __name__=="__main__":
    if sys.platform!="win32" or sys.version_info<(3,11): sys.exit("Requer Windows x64 e Python 3.11+.")
    gui()
