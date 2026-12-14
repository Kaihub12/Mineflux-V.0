"""MineFlux Performance Configurator — Windows x64, Python 3.11+, stdlib only."""
import ctypes as C
import ctypes.wintypes as W
import hashlib, json, os, platform, re, shutil, subprocess, sys, tempfile, tomllib, uuid, zipfile
from datetime import datetime
from pathlib import Path
from urllib.parse import urlencode, urlparse
from urllib.request import Request, urlopen

PROJECTS = {'sodium':'AANobbMI','lithium':'gvQqBUqZ','ferritecore':'uXXizFIs'}
PROFILES = {
    'MÍNIMO': dict(renderDistance=4, simulationDistance=5, maxFps=30, particles=2, renderClouds='false', entityShadows='false', entityDistanceScaling=0.5, mipmapLevels=0, graphicsMode=0, ao='false', biomeBlendRadius=0),
    'MÉDIO': dict(renderDistance=8, simulationDistance=6, maxFps=60, particles=1, renderClouds='false', entityShadows='true', entityDistanceScaling=0.75, mipmapLevels=2, graphicsMode=1, ao='true', biomeBlendRadius=2),
    'MÁXIMO': dict(renderDistance=16, simulationDistance=10, maxFps=120, particles=0, renderClouds='true', entityShadows='true', entityDistanceScaling=1.0, mipmapLevels=4, graphicsMode=1, ao='true', biomeBlendRadius=5),
}
ROOT = Path(os.environ.get('APPDATA', str(Path.home()))) / '.minecraft'
UA = 'MineFluxPerformanceConfigurator/1.0 (local desktop utility)'


def gl_probe():
    # Hidden window and native WGL context, not a DirectX-based estimate.
    u,g,o=C.WinDLL('user32'),C.WinDLL('gdi32'),C.WinDLL(str(Path(os.environ['SystemRoot'])/'System32'/'opengl32.dll'))
    def sig(lib,n,ret,*args):
        f=getattr(lib,n); f.restype=ret; f.argtypes=args; return f
    P=C.c_void_p; I=C.c_int; U=C.c_uint
    class PFD(C.Structure):
        _fields_=[('nSize',W.WORD),('nVersion',W.WORD),('dwFlags',W.DWORD)]+[(x,C.c_ubyte) for x in 'iPixelType cColorBits cRedBits cRedShift cGreenBits cGreenShift cBlueBits cBlueShift cAlphaBits cAlphaShift cAccumBits cAccumRedBits cAccumGreenBits cAccumBlueBits cAccumAlphaBits cDepthBits cStencilBits cAuxBuffers iLayerType bReserved'.split()]+[(x,W.DWORD) for x in ('dwLayerMask','dwVisibleMask','dwDamageMask')]
    win=sig(u,'CreateWindowExW',P,W.DWORD,W.LPCWSTR,W.LPCWSTR,W.DWORD,I,I,I,I,P,P,P,P)(0,'STATIC','MineFlux OpenGL probe',0x80000000,0,0,16,16,None,None,None,None)
    if not win: raise RuntimeError('Não foi possível criar janela WGL')
    dc=sig(u,'GetDC',P,P)(win)
    pfd=PFD(); pfd.nSize=C.sizeof(PFD); pfd.nVersion=1; pfd.dwFlags=0x4|0x20|0x1; pfd.cColorBits=24; pfd.cDepthBits=24
    choose=sig(g,'ChoosePixelFormat',I,P,C.POINTER(PFD)); setpf=sig(g,'SetPixelFormat',I,P,I,C.POINTER(PFD))
    create=sig(o,'wglCreateContext',P,P); current=sig(o,'wglMakeCurrent',I,P,P); delete=sig(o,'wglDeleteContext',I,P)
    getproc=sig(o,'wglGetProcAddress',P,C.c_char_p); gs=sig(o,'glGetString',C.c_char_p,U)
    legacy=None; core=None
    def info(): return {k:(gs(v) or b'').decode('ascii','replace') for k,v in [('version',0x1F02),('renderer',0x1F01),('vendor',0x1F00)]}
    try:
        pf=choose(dc,C.byref(pfd))
        if not pf or not setpf(dc,pf,C.byref(pfd)): raise RuntimeError('Formato de pixel WGL indisponível')
        legacy=create(dc)
        if not legacy or not current(dc,legacy): raise RuntimeError('Contexto WGL indisponível')
        result=info(); result['core']=False
        addr=getproc(b'wglCreateContextAttribsARB')
        if addr and addr not in (1,2,3,C.c_void_p(-1).value):
            make=C.WINFUNCTYPE(P,P,P,C.POINTER(I))(addr)
            for major,minor in [(4,5),(3,2)]:
                attrs=(I*7)(0x2091,major,0x2092,minor,0x9126,1,0)
                core=make(dc,None,attrs)
                if core and current(dc,core):
                    result=info(); result['core']=True; break
                if core: delete(core); core=None
        return result
    finally:
        current(None,None)
        if core: delete(core)
        if legacy: delete(legacy)
        sig(u,'ReleaseDC',I,P,P)(win,dc); sig(u,'DestroyWindow',I,P)(win)


def ps(command):
    script='$ErrorActionPreference="Stop"; [Console]::OutputEncoding=[Text.UTF8Encoding]::new(); '+command
    p=subprocess.run(['powershell.exe','-NoProfile','-NonInteractive','-Command',script],capture_output=True,timeout=25,creationflags=0x08000000)
    if p.returncode: raise RuntimeError(p.stderr.decode('utf-8','replace')[:500])
    return json.loads(p.stdout.decode('utf-8-sig'))


def detect():
    data={}
    try:
        data=ps('''$c=Get-CimInstance Win32_ComputerSystem; $p=@(Get-CimInstance Win32_Processor); $o=Get-CimInstance Win32_OperatingSystem; $v=@(Get-CimInstance Win32_VideoController | Select-Object Name,DriverVersion); $d=@(); try {$d=@(Get-PhysicalDisk -ErrorAction Stop | Select-Object FriendlyName,MediaType)} catch {}; [pscustomobject]@{cpu=($p.Name -join "; "); cores=($p | Measure-Object NumberOfCores -Sum).Sum; ram=[math]::Round($c.TotalPhysicalMemory/1GB,2); os=$o.Caption; arch=$o.OSArchitecture; gpu=$v; disks=$d} | ConvertTo-Json -Depth 5 -Compress''')
    except Exception as e: data['error']=str(e)
    try:
        p=subprocess.run([sys.executable,str(Path(__file__).resolve()),'--gl-probe'],capture_output=True,text=True,timeout=15,creationflags=0x08000000)
        data['gl']=json.loads(p.stdout) if p.returncode==0 else {'error':p.stderr.strip() or 'Falha no teste WGL'}
    except Exception as e: data['gl']={'error':str(e)}
    return data


def gl_version(gl):
    m=re.match(r'\s*(\d+)\.(\d+)',gl.get('version',''))
    return tuple(map(int,m.groups())) if m else (0,0)


def software(gl):
    return any(x in (gl.get('renderer','')+' '+gl.get('vendor','')).lower() for x in ('llvmpipe','softpipe','gdi generic','swiftshader','angle','microsoft basic','software rasterizer','d3d12'))


def auto_profile(h):
    # Conservative; OpenGL alone does not measure GPU speed.
    cpu=h.get('cpu','').lower(); renderer=h['gl'].get('renderer','').lower()
    if h['ram']<7 or h['cores']<4 or any(x in cpu for x in ('celeron','pentium','atom')) or software(h['gl']) or gl_version(h['gl'])<(4,5): return 'MÍNIMO'
    # Sem benchmark de GPU: máximo somente por escolha explícita.
    return 'MÉDIO'


def heap(ram,profile):
    if ram<3.5: return 0
    if ram<5.5: return 1536
    if ram<7.5: return 2048
    if ram<12: return 3072
    if ram<24: return 5120 if profile=='MÁXIMO' else 4096
    return 8192 if profile=='MÁXIMO' else 6144


def edit_options(raw,profile):
    options=PROFILES[profile]; seen=set(); result=[]
    for line in raw.splitlines(keepends=True):
        k,sep,v=line.rstrip('\r\n').partition(':')
        if sep and k in options:
            val=str(options[k]); ending=line[len(line.rstrip('\r\n')):]
            # Cloud value is version-dependent; 1.21.1 uses true/false/fast.
            if k=='renderClouds' and v not in ('true','false','fast'): result.append(line); continue
            if k=='ao' and v not in ('true','false'): result.append(line); continue
            result.append(k+':'+val+ending); seen.add(k)
        else: result.append(line)
    return ''.join(result),sorted(set(options)-seen)


# Keys and types verified in ImpactEffects.java on MineFlux 0.17.0.
MINEFLUX_PROFILES = {
    'MÍNIMO': dict(particleIntensity=0,nexusMotion=False,floatingNumbers=False,nexusMinimap=False,twoHandView=False,cameraEffects=False),
    'MÉDIO': dict(particleIntensity=1,nexusMotion=True,floatingNumbers=True,nexusMinimap=True,twoHandView=True,cameraEffects=False),
    'MÁXIMO': dict(particleIntensity=3,nexusMotion=True,floatingNumbers=True,nexusMinimap=True,twoHandView=True,cameraEffects=False),
}

def edit_mineflux_config(raw,profile):
    """Edit only known, existing top-level scalar settings; preserve other text."""
    current=tomllib.loads(raw)
    wanted=MINEFLUX_PROFILES[profile]
    active={k:v for k,v in wanted.items() if k in current and type(current[k]) is type(v)}
    seen=set(); lines=[]; top=True
    for line in raw.splitlines(keepends=True):
        if line.lstrip().startswith('['): top=False
        m=re.match(r'^([ \t]*)([A-Za-z][A-Za-z0-9_]*)([ \t]*=[ \t]*)(true|false|[0-9]+)([ \t]*(?:#[^\r\n]*)?)(\r?\n)?
    old=old or ''
    # Preserve all other switches; reject unusual quoted/argfile overrides.
    if re.search(r'(?:^|\s)@\S|["\']-Xm[xs]',old): raise ValueError('Argumentos Java especiais: ajuste -Xmx manualmente antes de continuar.')
    old=re.sub(r'(?<!\S)-Xmx\S+','',old)
    def xms(m):
        n=int(m[1]); u=m[2].lower(); amount=n*1024 if u=='g' else n if u=='m' else n/1024 if u=='k' else n/1048576
        return '-Xms256M' if amount>mb else m[0]
    old=re.sub(r'(?<!\S)-Xms(\d+)([gGmMkK]?)(?=\s|$)',xms,old)
    return (old.strip()+' -Xmx'+str(mb)+'M').strip()


def mod_ids(path):
    with zipfile.ZipFile(path) as z:
        for name in ('META-INF/neoforge.mods.toml','META-INF/mods.toml'):
            if name in z.namelist():
                meta=tomllib.loads(z.read(name).decode('utf-8-sig'))
                return {m['modId'] for m in meta.get('mods',[])}
        if 'fabric.mod.json' in z.namelist(): return {json.loads(z.read('fabric.mod.json'))['id']}
    return set()


def get_bytes(url,hosts,limit):
    if urlparse(url).scheme!='https' or urlparse(url).hostname not in hosts: raise ValueError('Endereço de download não autorizado')
    with urlopen(Request(url,headers={'User-Agent':UA}),timeout=40) as r:
        if urlparse(r.geturl()).scheme!='https' or urlparse(r.geturl()).hostname not in hosts: raise ValueError('Redirecionamento não autorizado')
        data=r.read(limit+1)
    if len(data)>limit: raise ValueError('Arquivo excede limite de tamanho')
    return data


def mod_download(mid):
    query=urlencode({'loaders':json.dumps(['neoforge']),'game_versions':json.dumps(['1.21.1'])})
    url='https://api.modrinth.com/v2/project/'+PROJECTS[mid]+'/version?'+query
    versions=json.loads(get_bytes(url,{'api.modrinth.com'},12*1024*1024))
    versions=[v for v in versions if v.get('project_id')==PROJECTS[mid] and v.get('version_type')=='release' and 'neoforge' in v.get('loaders',[]) and '1.21.1' in v.get('game_versions',[])]
    if not versions: raise ValueError('Sem versão estável compatível: '+mid)
    v=max(versions,key=lambda x:x['date_published'])
    if any(d.get('dependency_type')=='required' for d in v.get('dependencies',[])): raise ValueError('Dependência adicional obrigatória em '+mid+'; instale manualmente após revisar.')
    files=[f for f in v['files'] if f['filename'].endswith('.jar') and f.get('primary')]
    if len(files)!=1: raise ValueError('JAR principal ambíguo: '+mid)
    f=files[0]; name=f['filename']
    if Path(name).name!=name or '/' in name or '\\' in name: raise ValueError('Nome de JAR inválido')
    data=get_bytes(f['url'],{'cdn.modrinth.com'},80*1024*1024)
    if hashlib.sha512(data).hexdigest()!=f['hashes']['sha512'] or len(data)!=f['size']: raise ValueError('Hash ou tamanho inválido: '+mid)
    with tempfile.TemporaryDirectory() as d:
        p=Path(d)/name; p.write_bytes(data)
        if mod_ids(p)!={mid}: raise ValueError('Identidade do JAR inesperada: '+mid)
    return name,data,v['version_number']


def digest(b): return hashlib.sha256(b).hexdigest() if b is not None else None

def atomic(path,data):
    if data is None:
        if path.exists(): path.unlink()
        return
    path.parent.mkdir(parents=True,exist_ok=True)
    fd,tmp=tempfile.mkstemp(prefix='.mineflux-',dir=path.parent)
    try:
        with os.fdopen(fd,'wb') as f: f.write(data); f.flush(); os.fsync(f.fileno())
        os.replace(tmp,path)
    finally:
        if os.path.exists(tmp): os.unlink(tmp)


def current_bytes(p): return p.read_bytes() if p.is_file() else None


def transaction(root,changes):
    # Manifest and all originals are persisted before the first target mutation.
    backup=root/'.mineflux-backups'/(datetime.now().strftime('%Y%m%d-%H%M%S')+'-'+uuid.uuid4().hex[:8]); backup.mkdir(parents=True)
    records=[]
    for i,(p,data) in enumerate(changes.items()):
        if p.is_symlink() or p.parent.is_symlink(): raise ValueError('Link simbólico não permitido: '+str(p))
        old=current_bytes(p)
        if old==data: continue
        name=str(i)+'.bak' if old is not None else None
        if name: atomic(backup/name,old)
        records.append({'path':str(p.resolve()),'backup':name,'before':digest(old),'after':digest(data)})
    manifest={'root':str(root.resolve()),'files':records,'state':'pending'}
    mp=backup/'manifest.json'; atomic(mp,json.dumps(manifest,indent=2).encode())
    try:
        for rec in records:
            p=Path(rec['path'])
            if digest(current_bytes(p))!=rec['before']: raise RuntimeError('Arquivo mudou durante operação: '+str(p))
            atomic(p,changes[p])
        manifest['state']='applied'; atomic(mp,json.dumps(manifest,indent=2).encode())
    except Exception:
        # Only revert files still matching the planned new bytes.
        restore(backup,root,allow_pending=True); raise
    return backup


def restore(backup,root,allow_pending=False,force=False,launcher=None):
    mp=backup/'manifest.json'; m=json.loads(mp.read_text('utf-8'))
    if Path(m['root']).resolve()!=root.resolve() or m['state'] not in ('applied','pending'): raise ValueError('Backup inválido ou já restaurado')
    actions=[]
    for r in m['files']:
        p=Path(r['path']); old=(backup/r['backup']).read_bytes() if r['backup'] else None
        if launcher is not None and not (p==launcher or p==root/'options.txt' or p==root/'config'/'mineflux-client.toml' or (p.parent==root/'mods' and p.suffix=='.jar')): raise ValueError('Caminho fora do escopo do backup: '+str(p))
        if p.is_symlink() or p.parent.is_symlink(): raise ValueError('Link simbólico não permitido: '+str(p))
        if digest(old)!=r['before']: raise ValueError('Backup corrompido: '+str(p))
        now=digest(current_bytes(p))
        if now==r['before']: continue
        if now!=r['after'] and not force: raise ValueError('Arquivo foi alterado posteriormente; não sobrescrito: '+str(p))
        actions.append((p,old))
    if force and actions:
        transaction(root,dict(reversed(actions))) # backs up current state before forced restoration
    else:
        for p,old in reversed(actions): atomic(p,old)
    m['state']='restored'; atomic(mp,json.dumps(m,indent=2).encode())


def profile_list(launcher):
    data=json.loads(launcher.read_text('utf-8-sig'))
    return data,{k:v for k,v in data.get('profiles',{}).items() if re.search(r'neoforge[-_]?21\.1(?:\.|$)',str(v.get('lastVersionId','')),re.I)}


def instance_for(profile,launcher):
    return Path(profile.get('gameDir') or str(launcher.parent)).expanduser().resolve()


def build_changes(root,launcher,key,profile,mb,desired):
    launcher_before=launcher.read_bytes()
    data,profiles=profile_list(launcher)
    if key not in profiles or instance_for(profiles[key],launcher)!=root: raise ValueError('Instância/perfil mudou. Selecione novamente.')
    if not (root/'options.txt').is_file() or not (root/'mods').is_dir(): raise ValueError('Abra o jogo uma vez para criar options.txt e mods/.')
    if root.is_symlink() or (root/'mods').is_symlink() or (root/'options.txt').is_symlink(): raise ValueError('Links simbólicos não são suportados.')
    jars={p:mod_ids(p) for p in (root/'mods').glob('*.jar')}
    if not any('mineflux' in ids for ids in jars.values()): raise ValueError('MineFlux não encontrado nos metadados dos JARs desta instância.')
    if any(p.is_symlink() for p in jars): raise ValueError('JARs simbólicos não são suportados.')
    opts=root/'options.txt'; options_before=opts.read_bytes(); new,missing=edit_options(options_before.decode('utf-8'),profile)
    data['profiles'][key]['javaArgs']=java_args(profiles[key].get('javaArgs'),mb)
    changes={opts:new.encode(),launcher:json.dumps(data,ensure_ascii=False,indent=2).encode('utf-8')}
    notes=[]; expected={opts:digest(options_before),launcher:digest(launcher_before)}
    config=root/'config'/'mineflux-client.toml'
    if config.is_file():
        if config.is_symlink() or config.parent.is_symlink(): raise ValueError('Config simbólico não permitido.')
        before=config.read_bytes()
        after,skipped=edit_mineflux_config(before.decode('utf-8'),profile)
        changes[config]=after.encode('utf-8')
        expected[config]=digest(before)
        notes.append('MineFlux: chaves não alteradas: '+(', '.join(skipped) or 'nenhuma'))
    else:
        notes.append('MineFlux: config cliente ainda ausente; use a tela interna após iniciar o jogo.')
    for mid in PROJECTS:
        existing=[p for p,ids in jars.items() if mid in ids]
        if any(jars[p]!={mid} for p in existing): raise ValueError('JAR combinado não pode ser modificado: '+mid)
        target=None; payload=None
        if mid in desired:
            name,payload,ver=mod_download(mid); target=root/'mods'/name
            if target.exists() and target not in existing: raise ValueError('Colisão de arquivo: '+name)
            notes.append(mid+' '+ver)
        for p in existing:
            if p!=target:
                # Retain original bytes in transactional backup, no active duplicate.
                changes[p]=None
                notes.append('Desativar/substituir '+p.name)
        if target: changes[target]=payload
    for p in changes:
        if p not in expected: expected[p]=digest(current_bytes(p))
    return changes,missing,notes,expected


def closed_check():
    # Conservative: abort even if unrelated Java is running.
    p=subprocess.run(['tasklist.exe','/FO','CSV','/NH'],capture_output=True,text=True,errors='replace',creationflags=0x08000000,timeout=15)
    if p.returncode: raise ValueError('Não foi possível verificar processos. Feche o jogo e launcher.')
    if re.search(r'^"(?:javaw?|MinecraftLauncher|Minecraft)\.exe"',p.stdout,re.I|re.M): raise ValueError('Feche Minecraft, Launcher e processos Java antes de continuar.')


def gui():
    import tkinter as tk
    from tkinter import ttk, filedialog, messagebox as msg, simpledialog as ask
    import webbrowser
    w=tk.Tk(); w.title('MineFlux | Configurador de desempenho'); w.geometry('820x670'); w.minsize(650,520)
    state={'h':None,'launcher':None,'key':None,'root':None,'profiles':{}}
    mode=tk.StringVar(value='AUTOMÁTICO'); choice=tk.StringVar(); status=tk.StringVar(value='Detecte o hardware e selecione o perfil do Launcher oficial.')
    head=ttk.Frame(w,padding=12); head.pack(fill='x'); ttk.Label(head,text='MineFlux • Performance',font=('Segoe UI',18,'bold')).pack(anchor='w')
    ttk.Label(head,text='Minecraft Java 1.21.1 / NeoForge • alterações reversíveis').pack(anchor='w')
    box=ttk.Frame(w,padding=12); box.pack(fill='both',expand=True)
    log=tk.Text(box,height=15,wrap='word'); log.pack(fill='both',expand=True)
    def show(s): log.insert('end',s+'\n'); log.see('end'); w.update_idletasks()
    def guard(fn):
        def run():
            try: fn()
            except Exception as e: show('ERRO: '+str(e)); msg.showerror('MineFlux',str(e))
        return run
    def hardware():
        show('Detectando hardware e testando WGL...'); h=detect()
        for key,label in [('cpu','Modelo do processador'),('cores','Quantidade de núcleos físicos'),('ram','RAM física total (GB)'),('os','Sistema operacional'),('arch','Arquitetura do Windows')]:
            if not h.get(key):
                if key=='ram': v=ask.askfloat(label,label,minvalue=1,maxvalue=2048)
                elif key=='cores': v=ask.askinteger(label,label,minvalue=1,maxvalue=256)
                else: v=ask.askstring(label,label)
                if v is None: raise ValueError('Detecção incompleta, cancelada.')
                h[key]=v
        gpu=h.get('gpu') or []
        if isinstance(gpu,dict): gpu=[gpu]
        if not gpu: gpu=[{}]
        for v in gpu:
            for k,label in [('Name','Modelo da GPU'),('DriverVersion','Versão do driver da GPU')]:
                if not v.get(k):
                    val=ask.askstring(label,label+' (ou desconhecido)')
                    if val is None: raise ValueError('Detecção cancelada.')
                    v[k]=val
        h['gpu']=gpu; gl=h['gl']
        if not gl.get('version'):
            ver=ask.askstring('OpenGL','Não foi possível medir. Informe a versão da tela F3/diagnóstico confiável ou desconhecido:')
            if ver is None: raise ValueError('Detecção cancelada.')
            gl['version']=ver; gl['core']=False; gl['manual']=True
        if not gl.get('renderer'):
            gl['renderer']=ask.askstring('Renderizador','Renderizador OpenGL (F3 ou desconhecido):') or 'desconhecido'
        if not h.get('disks'):
            h['disks']=ask.askstring('Armazenamento','HD, SSD ou desconhecido?') or 'desconhecido'
        state['h']=h; show(json.dumps(h,ensure_ascii=False,indent=2)); status.set('Perfil automático: '+auto_profile(h))
    def pick():
        file=filedialog.askopenfilename(title='Selecione launcher_profiles.json do Launcher oficial',initialdir=ROOT,filetypes=[('JSON','*.json')])
        if not file: return
        launcher=Path(file).resolve(); _,profiles=profile_list(launcher)
        if not profiles: raise ValueError('Nenhum perfil NeoForge 21.1.x localizado. Instale NeoForge 1.21.1 primeiro.')
        state.update(launcher=launcher,profiles=profiles,key=None,root=None)
        labels=[f'{v.get("name",k)} | {v["lastVersionId"]} | {k}' for k,v in profiles.items()]
        combo['values']=labels; combo.current(0); select_profile(); show('Launcher: '+str(launcher))
    def select_profile(*_):
        i=combo.current()
        if i<0:return
        key=list(state['profiles'])[i]; root=instance_for(state['profiles'][key],state['launcher']); state.update(key=key,root=root); show('Instância: '+str(root))
    def driver():
        show('Atualize o driver pelo fabricante do PC/GPU; reinicie e detecte novamente. Não use atualizadores genéricos.')
        for name,url in [('Intel','https://www.intel.com/content/www/us/en/download-center/home.html'),('AMD','https://www.amd.com/en/support/download/drivers.html'),('NVIDIA','https://www.nvidia.com/en-us/drivers/')]:
            show(name+': '+url)
    def mesa():
        h=state['h']
        if h and h['gl'].get('core') and gl_version(h['gl'])>=(3,2) and not software(h['gl']): raise ValueError('OpenGL nativo suficiente: Mesa não é recomendado.')
        driver()
        if not msg.askyesno('Último recurso','Você já tentou atualizar o driver, reiniciou e o Minecraft ainda falha por OpenGL? Mesa llvmpipe pode ser extremamente lento. Abrir guia de instalação isolada?'): return
        guide=Path(__file__).with_name('LEIA-ME.md'); os.startfile(str(guide)); webbrowser.open('https://github.com/pal1000/mesa-dist-win/releases')
    def apply():
        h=state['h']; root=state['root']
        if not h or not root: raise ValueError('Detecte o hardware e selecione o perfil primeiro.')
        if '64' not in h['arch'] or C.sizeof(C.c_void_p)!=8: raise ValueError('Requer Windows e Python de 64 bits.')
        gl=h['gl']; v=gl_version(gl); sw=software(gl)
        if not gl.get('core') or v<(3,2):
            driver()
            if not msg.askyesno('OpenGL não confirmado','OpenGL 3.2 Core não foi confirmado. Você já conseguiu iniciar Minecraft 1.21.1 nesta mesma instalação (inclusive com Mesa, se for o caso)? Aplicar sem Sodium?'): return
            sw=True # manual uncertainty always excludes Sodium
        selected=auto_profile(h) if mode.get()=='AUTOMÁTICO' else mode.get()
        if sw: selected='MÍNIMO'
        mb=heap(h['ram'],selected)
        if not mb: raise ValueError('RAM abaixo de 3,5 GB detectados: não há perfil seguro.')
        desired={'lithium','ferritecore'}
        if gl.get('core') and v>=(4,5) and not sw:
            if msg.askyesno('Sodium','OpenGL 4.5+ Core detectado. A GPU/driver consta como compatível na documentação oficial do Sodium e o Minecraft usa essa mesma GPU? Se não souber, escolha Não. Instalar Sodium?'): desired.add('sodium')
        if not msg.askyesno('Confirmar','Feche jogo e Launcher. Os mods de otimização ativos serão substituídos/desativados conforme o perfil, e seus originais guardados. Outros mods e saves não serão alterados.\n\n'+selected+' / -Xmx'+str(mb)+'M / '+', '.join(sorted(desired))+'\nContinuar?'): return
        closed_check(); show('Consultando versões estáveis originais e verificando SHA-512...')
        changes,missing,notes,expected=build_changes(root,state['launcher'],state['key'],selected,mb,desired)
        show('\n'.join(notes)); show('Chaves ausentes ou com formato não reconhecido: '+', '.join(missing)); show('MineFlux: somente chaves cliente confirmadas no código são alteradas; nenhuma configuração de servidor.')
        if not msg.askyesno('Aplicar alterações','Backup será criado antes das alterações. Aplicar agora?'): return
        closed_check()
        if any(digest(current_bytes(p))!=v for p,v in expected.items()): raise ValueError('Arquivos mudaram durante o planejamento. Tente novamente.')
        b=transaction(root,changes); show('Backup: '+str(b)); status.set('Aplicado: '+selected+' / -Xmx'+str(mb)+'M'); msg.showinfo('MineFlux','Configuração aplicada. Abra o jogo e teste. Se falhar, use Restaurar.')
    def undo():
        root=state['root']
        if not root: raise ValueError('Selecione a mesma instância primeiro.')
        directory=filedialog.askdirectory(title='Selecione a pasta do backup',initialdir=root/'.mineflux-backups')
        if not directory:return
        b=Path(directory).resolve()
        if b.parent!=(root/'.mineflux-backups').resolve(): raise ValueError('Selecione um backup desta instância.')
        if not msg.askyesno('Restaurar','Restaurar o backup selecionado? Feche Minecraft e Launcher.'):return
        closed_check()
        try: restore(b,root,launcher=state['launcher'])
        except ValueError as e:
            if not str(e).startswith('Arquivo foi alterado posteriormente'): raise
            if not msg.askyesno('Alterações posteriores',str(e)+'\nRestaurar mesmo assim? As versões atuais dos arquivos serão guardadas em outro backup. Isso pode reverter mudanças posteriores do Launcher e das opções.'): return
            restore(b,root,force=True,launcher=state['launcher'])
        show('Restaurado: '+str(b)); status.set('Backup restaurado')
    def config():
        if not state['root']: raise ValueError('Selecione a instância primeiro.')
        p=state['root']/'config'; show('Pasta de configuração do MineFlux: '+str(p)+' (as configurações de servidor não são alteradas). Nenhum arquivo será enviado automaticamente.')
        if p.is_dir(): os.startfile(str(p))
    row=ttk.Frame(box); row.pack(fill='x',pady=5)
    ttk.Button(row,text='Detectar hardware',command=guard(hardware)).pack(side='left',padx=2)
    ttk.Button(row,text='Escolher Launcher',command=guard(pick)).pack(side='left',padx=2)
    ttk.Button(row,text='Abrir pasta config',command=guard(config)).pack(side='left',padx=2)
    combo=ttk.Combobox(box,textvariable=choice,state='readonly'); combo.pack(fill='x',pady=5); combo.bind('<<ComboboxSelected>>',select_profile)
    row=ttk.Frame(box); row.pack(fill='x',pady=5)
    for p in ['AUTOMÁTICO','MÍNIMO','MÉDIO','MÁXIMO']: ttk.Radiobutton(row,text=p,value=p,variable=mode).pack(side='left',padx=4)
    row=ttk.Frame(box); row.pack(fill='x',pady=5)
    for label,fn in [('Aplicar',apply),('Restaurar',undo),('Drivers',driver),('Mesa (último recurso)',mesa),('Requisitos Sodium',lambda:webbrowser.open('https://github.com/CaffeineMC/sodium#-hardware-compatibility'))]: ttk.Button(row,text=label,command=guard(fn)).pack(side='left',padx=2)
    ttk.Label(box,textvariable=status,wraplength=700).pack(anchor='w',pady=5)
    w.mainloop()

if __name__=='__main__':
    if '--gl-probe' in sys.argv:
        try: print(json.dumps(gl_probe()))
        except Exception as e: print(str(e),file=sys.stderr); sys.exit(1)
    elif sys.platform!='win32': sys.exit('Esta versão é destinada ao Windows x64.')
    else: gui()
,line) if top else None
        if m and m[2] in active:
            value=active[m[2]]
            lines.append(m[1]+m[2]+m[3]+str(value).lower()+m[5]+(m[6] or '')); seen.add(m[2])
        else: lines.append(line)
    updated=''.join(lines)
    expected=dict(current)
    expected.update({k:active[k] for k in seen})
    if tomllib.loads(updated)!=expected: raise ValueError('Config MineFlux: alteração inesperada; operação cancelada.')
    return updated, sorted(set(wanted)-seen)


def java_args(old,mb):
    old=old or ''
    # Preserve all other switches; reject unusual quoted/argfile overrides.
    if re.search(r'(?:^|\s)@\S|["\']-Xm[xs]',old): raise ValueError('Argumentos Java especiais: ajuste -Xmx manualmente antes de continuar.')
    old=re.sub(r'(?<!\S)-Xmx\S+','',old)
    def xms(m):
        n=int(m[1]); u=m[2].lower(); amount=n*1024 if u=='g' else n if u=='m' else n/1024 if u=='k' else n/1048576
        return '-Xms256M' if amount>mb else m[0]
    old=re.sub(r'(?<!\S)-Xms(\d+)([gGmMkK]?)(?=\s|$)',xms,old)
    return (old.strip()+' -Xmx'+str(mb)+'M').strip()


def mod_ids(path):
    with zipfile.ZipFile(path) as z:
        for name in ('META-INF/neoforge.mods.toml','META-INF/mods.toml'):
            if name in z.namelist():
                meta=tomllib.loads(z.read(name).decode('utf-8-sig'))
                return {m['modId'] for m in meta.get('mods',[])}
        if 'fabric.mod.json' in z.namelist(): return {json.loads(z.read('fabric.mod.json'))['id']}
    return set()


def get_bytes(url,hosts,limit):
    if urlparse(url).scheme!='https' or urlparse(url).hostname not in hosts: raise ValueError('Endereço de download não autorizado')
    with urlopen(Request(url,headers={'User-Agent':UA}),timeout=40) as r:
        if urlparse(r.geturl()).scheme!='https' or urlparse(r.geturl()).hostname not in hosts: raise ValueError('Redirecionamento não autorizado')
        data=r.read(limit+1)
    if len(data)>limit: raise ValueError('Arquivo excede limite de tamanho')
    return data


def mod_download(mid):
    query=urlencode({'loaders':json.dumps(['neoforge']),'game_versions':json.dumps(['1.21.1'])})
    url='https://api.modrinth.com/v2/project/'+PROJECTS[mid]+'/version?'+query
    versions=json.loads(get_bytes(url,{'api.modrinth.com'},12*1024*1024))
    versions=[v for v in versions if v.get('project_id')==PROJECTS[mid] and v.get('version_type')=='release' and 'neoforge' in v.get('loaders',[]) and '1.21.1' in v.get('game_versions',[])]
    if not versions: raise ValueError('Sem versão estável compatível: '+mid)
    v=max(versions,key=lambda x:x['date_published'])
    if any(d.get('dependency_type')=='required' for d in v.get('dependencies',[])): raise ValueError('Dependência adicional obrigatória em '+mid+'; instale manualmente após revisar.')
    files=[f for f in v['files'] if f['filename'].endswith('.jar') and f.get('primary')]
    if len(files)!=1: raise ValueError('JAR principal ambíguo: '+mid)
    f=files[0]; name=f['filename']
    if Path(name).name!=name or '/' in name or '\\' in name: raise ValueError('Nome de JAR inválido')
    data=get_bytes(f['url'],{'cdn.modrinth.com'},80*1024*1024)
    if hashlib.sha512(data).hexdigest()!=f['hashes']['sha512'] or len(data)!=f['size']: raise ValueError('Hash ou tamanho inválido: '+mid)
    with tempfile.TemporaryDirectory() as d:
        p=Path(d)/name; p.write_bytes(data)
        if mod_ids(p)!={mid}: raise ValueError('Identidade do JAR inesperada: '+mid)
    return name,data,v['version_number']


def digest(b): return hashlib.sha256(b).hexdigest() if b is not None else None

def atomic(path,data):
    if data is None:
        if path.exists(): path.unlink()
        return
    path.parent.mkdir(parents=True,exist_ok=True)
    fd,tmp=tempfile.mkstemp(prefix='.mineflux-',dir=path.parent)
    try:
        with os.fdopen(fd,'wb') as f: f.write(data); f.flush(); os.fsync(f.fileno())
        os.replace(tmp,path)
    finally:
        if os.path.exists(tmp): os.unlink(tmp)


def current_bytes(p): return p.read_bytes() if p.is_file() else None


def transaction(root,changes):
    # Manifest and all originals are persisted before the first target mutation.
    backup=root/'.mineflux-backups'/(datetime.now().strftime('%Y%m%d-%H%M%S')+'-'+uuid.uuid4().hex[:8]); backup.mkdir(parents=True)
    records=[]
    for i,(p,data) in enumerate(changes.items()):
        if p.is_symlink() or p.parent.is_symlink(): raise ValueError('Link simbólico não permitido: '+str(p))
        old=current_bytes(p)
        if old==data: continue
        name=str(i)+'.bak' if old is not None else None
        if name: atomic(backup/name,old)
        records.append({'path':str(p.resolve()),'backup':name,'before':digest(old),'after':digest(data)})
    manifest={'root':str(root.resolve()),'files':records,'state':'pending'}
    mp=backup/'manifest.json'; atomic(mp,json.dumps(manifest,indent=2).encode())
    try:
        for rec in records:
            p=Path(rec['path'])
            if digest(current_bytes(p))!=rec['before']: raise RuntimeError('Arquivo mudou durante operação: '+str(p))
            atomic(p,changes[p])
        manifest['state']='applied'; atomic(mp,json.dumps(manifest,indent=2).encode())
    except Exception:
        # Only revert files still matching the planned new bytes.
        restore(backup,root,allow_pending=True); raise
    return backup


def restore(backup,root,allow_pending=False,force=False,launcher=None):
    mp=backup/'manifest.json'; m=json.loads(mp.read_text('utf-8'))
    if Path(m['root']).resolve()!=root.resolve() or m['state'] not in ('applied','pending'): raise ValueError('Backup inválido ou já restaurado')
    actions=[]
    for r in m['files']:
        p=Path(r['path']); old=(backup/r['backup']).read_bytes() if r['backup'] else None
        if launcher is not None and not (p==launcher or p==root/'options.txt' or (p.parent==root/'mods' and p.suffix=='.jar')): raise ValueError('Caminho fora do escopo do backup: '+str(p))
        if p.is_symlink() or p.parent.is_symlink(): raise ValueError('Link simbólico não permitido: '+str(p))
        if digest(old)!=r['before']: raise ValueError('Backup corrompido: '+str(p))
        now=digest(current_bytes(p))
        if now==r['before']: continue
        if now!=r['after'] and not force: raise ValueError('Arquivo foi alterado posteriormente; não sobrescrito: '+str(p))
        actions.append((p,old))
    if force and actions:
        transaction(root,dict(reversed(actions))) # backs up current state before forced restoration
    else:
        for p,old in reversed(actions): atomic(p,old)
    m['state']='restored'; atomic(mp,json.dumps(m,indent=2).encode())


def profile_list(launcher):
    data=json.loads(launcher.read_text('utf-8-sig'))
    return data,{k:v for k,v in data.get('profiles',{}).items() if re.search(r'neoforge[-_]?21\.1(?:\.|$)',str(v.get('lastVersionId','')),re.I)}


def instance_for(profile,launcher):
    return Path(profile.get('gameDir') or str(launcher.parent)).expanduser().resolve()


def build_changes(root,launcher,key,profile,mb,desired):
    launcher_before=launcher.read_bytes()
    data,profiles=profile_list(launcher)
    if key not in profiles or instance_for(profiles[key],launcher)!=root: raise ValueError('Instância/perfil mudou. Selecione novamente.')
    if not (root/'options.txt').is_file() or not (root/'mods').is_dir(): raise ValueError('Abra o jogo uma vez para criar options.txt e mods/.')
    if root.is_symlink() or (root/'mods').is_symlink() or (root/'options.txt').is_symlink(): raise ValueError('Links simbólicos não são suportados.')
    jars={p:mod_ids(p) for p in (root/'mods').glob('*.jar')}
    if not any('mineflux' in ids for ids in jars.values()): raise ValueError('MineFlux não encontrado nos metadados dos JARs desta instância.')
    if any(p.is_symlink() for p in jars): raise ValueError('JARs simbólicos não são suportados.')
    opts=root/'options.txt'; options_before=opts.read_bytes(); new,missing=edit_options(options_before.decode('utf-8'),profile)
    data['profiles'][key]['javaArgs']=java_args(profiles[key].get('javaArgs'),mb)
    changes={opts:new.encode(),launcher:json.dumps(data,ensure_ascii=False,indent=2).encode('utf-8')}
    notes=[]; expected={opts:digest(options_before),launcher:digest(launcher_before)}
    for mid in PROJECTS:
        existing=[p for p,ids in jars.items() if mid in ids]
        if any(jars[p]!={mid} for p in existing): raise ValueError('JAR combinado não pode ser modificado: '+mid)
        target=None; payload=None
        if mid in desired:
            name,payload,ver=mod_download(mid); target=root/'mods'/name
            if target.exists() and target not in existing: raise ValueError('Colisão de arquivo: '+name)
            notes.append(mid+' '+ver)
        for p in existing:
            if p!=target:
                # Retain original bytes in transactional backup, no active duplicate.
                changes[p]=None
                notes.append('Desativar/substituir '+p.name)
        if target: changes[target]=payload
    for p in changes:
        if p not in expected: expected[p]=digest(current_bytes(p))
    return changes,missing,notes,expected


def closed_check():
    # Conservative: abort even if unrelated Java is running.
    p=subprocess.run(['tasklist.exe','/FO','CSV','/NH'],capture_output=True,text=True,errors='replace',creationflags=0x08000000,timeout=15)
    if p.returncode: raise ValueError('Não foi possível verificar processos. Feche o jogo e launcher.')
    if re.search(r'^"(?:javaw?|MinecraftLauncher|Minecraft)\.exe"',p.stdout,re.I|re.M): raise ValueError('Feche Minecraft, Launcher e processos Java antes de continuar.')


def gui():
    import tkinter as tk
    from tkinter import ttk, filedialog, messagebox as msg, simpledialog as ask
    import webbrowser
    w=tk.Tk(); w.title('MineFlux | Configurador de desempenho'); w.geometry('820x670'); w.minsize(650,520)
    state={'h':None,'launcher':None,'key':None,'root':None,'profiles':{}}
    mode=tk.StringVar(value='AUTOMÁTICO'); choice=tk.StringVar(); status=tk.StringVar(value='Detecte o hardware e selecione o perfil do Launcher oficial.')
    head=ttk.Frame(w,padding=12); head.pack(fill='x'); ttk.Label(head,text='MineFlux • Performance',font=('Segoe UI',18,'bold')).pack(anchor='w')
    ttk.Label(head,text='Minecraft Java 1.21.1 / NeoForge • alterações reversíveis').pack(anchor='w')
    box=ttk.Frame(w,padding=12); box.pack(fill='both',expand=True)
    log=tk.Text(box,height=15,wrap='word'); log.pack(fill='both',expand=True)
    def show(s): log.insert('end',s+'\n'); log.see('end'); w.update_idletasks()
    def guard(fn):
        def run():
            try: fn()
            except Exception as e: show('ERRO: '+str(e)); msg.showerror('MineFlux',str(e))
        return run
    def hardware():
        show('Detectando hardware e testando WGL...'); h=detect()
        for key,label in [('cpu','Modelo do processador'),('cores','Quantidade de núcleos físicos'),('ram','RAM física total (GB)'),('os','Sistema operacional'),('arch','Arquitetura do Windows')]:
            if not h.get(key):
                if key=='ram': v=ask.askfloat(label,label,minvalue=1,maxvalue=2048)
                elif key=='cores': v=ask.askinteger(label,label,minvalue=1,maxvalue=256)
                else: v=ask.askstring(label,label)
                if v is None: raise ValueError('Detecção incompleta, cancelada.')
                h[key]=v
        gpu=h.get('gpu') or []
        if isinstance(gpu,dict): gpu=[gpu]
        if not gpu: gpu=[{}]
        for v in gpu:
            for k,label in [('Name','Modelo da GPU'),('DriverVersion','Versão do driver da GPU')]:
                if not v.get(k):
                    val=ask.askstring(label,label+' (ou desconhecido)')
                    if val is None: raise ValueError('Detecção cancelada.')
                    v[k]=val
        h['gpu']=gpu; gl=h['gl']
        if not gl.get('version'):
            ver=ask.askstring('OpenGL','Não foi possível medir. Informe a versão da tela F3/diagnóstico confiável ou desconhecido:')
            if ver is None: raise ValueError('Detecção cancelada.')
            gl['version']=ver; gl['core']=False; gl['manual']=True
        if not gl.get('renderer'):
            gl['renderer']=ask.askstring('Renderizador','Renderizador OpenGL (F3 ou desconhecido):') or 'desconhecido'
        if not h.get('disks'):
            h['disks']=ask.askstring('Armazenamento','HD, SSD ou desconhecido?') or 'desconhecido'
        state['h']=h; show(json.dumps(h,ensure_ascii=False,indent=2)); status.set('Perfil automático: '+auto_profile(h))
    def pick():
        file=filedialog.askopenfilename(title='Selecione launcher_profiles.json do Launcher oficial',initialdir=ROOT,filetypes=[('JSON','*.json')])
        if not file: return
        launcher=Path(file).resolve(); _,profiles=profile_list(launcher)
        if not profiles: raise ValueError('Nenhum perfil NeoForge 21.1.x localizado. Instale NeoForge 1.21.1 primeiro.')
        state.update(launcher=launcher,profiles=profiles,key=None,root=None)
        labels=[f'{v.get("name",k)} | {v["lastVersionId"]} | {k}' for k,v in profiles.items()]
        combo['values']=labels; combo.current(0); select_profile(); show('Launcher: '+str(launcher))
    def select_profile(*_):
        i=combo.current()
        if i<0:return
        key=list(state['profiles'])[i]; root=instance_for(state['profiles'][key],state['launcher']); state.update(key=key,root=root); show('Instância: '+str(root))
    def driver():
        show('Atualize o driver pelo fabricante do PC/GPU; reinicie e detecte novamente. Não use atualizadores genéricos.')
        for name,url in [('Intel','https://www.intel.com/content/www/us/en/download-center/home.html'),('AMD','https://www.amd.com/en/support/download/drivers.html'),('NVIDIA','https://www.nvidia.com/en-us/drivers/')]:
            show(name+': '+url)
    def mesa():
        h=state['h']
        if h and h['gl'].get('core') and gl_version(h['gl'])>=(3,2) and not software(h['gl']): raise ValueError('OpenGL nativo suficiente: Mesa não é recomendado.')
        driver()
        if not msg.askyesno('Último recurso','Você já tentou atualizar o driver, reiniciou e o Minecraft ainda falha por OpenGL? Mesa llvmpipe pode ser extremamente lento. Abrir guia de instalação isolada?'): return
        guide=Path(__file__).with_name('LEIA-ME.md'); os.startfile(str(guide)); webbrowser.open('https://github.com/pal1000/mesa-dist-win/releases')
    def apply():
        h=state['h']; root=state['root']
        if not h or not root: raise ValueError('Detecte o hardware e selecione o perfil primeiro.')
        if '64' not in h['arch'] or C.sizeof(C.c_void_p)!=8: raise ValueError('Requer Windows e Python de 64 bits.')
        gl=h['gl']; v=gl_version(gl); sw=software(gl)
        if not gl.get('core') or v<(3,2):
            driver()
            if not msg.askyesno('OpenGL não confirmado','OpenGL 3.2 Core não foi confirmado. Você já conseguiu iniciar Minecraft 1.21.1 nesta mesma instalação (inclusive com Mesa, se for o caso)? Aplicar sem Sodium?'): return
            sw=True # manual uncertainty always excludes Sodium
        selected=auto_profile(h) if mode.get()=='AUTOMÁTICO' else mode.get()
        if sw: selected='MÍNIMO'
        mb=heap(h['ram'],selected)
        if not mb: raise ValueError('RAM abaixo de 3,5 GB detectados: não há perfil seguro.')
        desired={'lithium','ferritecore'}
        if gl.get('core') and v>=(4,5) and not sw:
            if msg.askyesno('Sodium','OpenGL 4.5+ Core detectado. A GPU/driver consta como compatível na documentação oficial do Sodium e o Minecraft usa essa mesma GPU? Se não souber, escolha Não. Instalar Sodium?'): desired.add('sodium')
        if not msg.askyesno('Confirmar','Feche jogo e Launcher. Os mods de otimização ativos serão substituídos/desativados conforme o perfil, e seus originais guardados. Outros mods e saves não serão alterados.\n\n'+selected+' / -Xmx'+str(mb)+'M / '+', '.join(sorted(desired))+'\nContinuar?'): return
        closed_check(); show('Consultando versões estáveis originais e verificando SHA-512...')
        changes,missing,notes,expected=build_changes(root,state['launcher'],state['key'],selected,mb,desired)
        show('\n'.join(notes)); show('Chaves ausentes ou com formato não reconhecido: '+', '.join(missing)); show('MineFlux config: não alterado; envie os arquivos reais para integração.')
        if not msg.askyesno('Aplicar alterações','Backup será criado antes das alterações. Aplicar agora?'): return
        closed_check()
        if any(digest(current_bytes(p))!=v for p,v in expected.items()): raise ValueError('Arquivos mudaram durante o planejamento. Tente novamente.')
        b=transaction(root,changes); show('Backup: '+str(b)); status.set('Aplicado: '+selected+' / -Xmx'+str(mb)+'M'); msg.showinfo('MineFlux','Configuração aplicada. Abra o jogo e teste. Se falhar, use Restaurar.')
    def undo():
        root=state['root']
        if not root: raise ValueError('Selecione a mesma instância primeiro.')
        directory=filedialog.askdirectory(title='Selecione a pasta do backup',initialdir=root/'.mineflux-backups')
        if not directory:return
        b=Path(directory).resolve()
        if b.parent!=(root/'.mineflux-backups').resolve(): raise ValueError('Selecione um backup desta instância.')
        if not msg.askyesno('Restaurar','Restaurar o backup selecionado? Feche Minecraft e Launcher.'):return
        closed_check()
        try: restore(b,root,launcher=state['launcher'])
        except ValueError as e:
            if not str(e).startswith('Arquivo foi alterado posteriormente'): raise
            if not msg.askyesno('Alterações posteriores',str(e)+'\nRestaurar mesmo assim? As versões atuais dos arquivos serão guardadas em outro backup. Isso pode reverter mudanças posteriores do Launcher e das opções.'): return
            restore(b,root,force=True,launcher=state['launcher'])
        show('Restaurado: '+str(b)); status.set('Backup restaurado')
    def config():
        if not state['root']: raise ValueError('Selecione a instância primeiro.')
        p=state['root']/'config'; show('Envie os arquivos do MineFlux da pasta: '+str(p)+' e, se houver, os correspondentes em defaultconfigs e saves/<mundo>/serverconfig. Nenhum arquivo será enviado automaticamente.')
        if p.is_dir(): os.startfile(str(p))
    row=ttk.Frame(box); row.pack(fill='x',pady=5)
    ttk.Button(row,text='Detectar hardware',command=guard(hardware)).pack(side='left',padx=2)
    ttk.Button(row,text='Escolher Launcher',command=guard(pick)).pack(side='left',padx=2)
    ttk.Button(row,text='Abrir pasta config',command=guard(config)).pack(side='left',padx=2)
    combo=ttk.Combobox(box,textvariable=choice,state='readonly'); combo.pack(fill='x',pady=5); combo.bind('<<ComboboxSelected>>',select_profile)
    row=ttk.Frame(box); row.pack(fill='x',pady=5)
    for p in ['AUTOMÁTICO','MÍNIMO','MÉDIO','MÁXIMO']: ttk.Radiobutton(row,text=p,value=p,variable=mode).pack(side='left',padx=4)
    row=ttk.Frame(box); row.pack(fill='x',pady=5)
    for label,fn in [('Aplicar',apply),('Restaurar',undo),('Drivers',driver),('Mesa (último recurso)',mesa),('Requisitos Sodium',lambda:webbrowser.open('https://github.com/CaffeineMC/sodium#-hardware-compatibility'))]: ttk.Button(row,text=label,command=guard(fn)).pack(side='left',padx=2)
    ttk.Label(box,textvariable=status,wraplength=700).pack(anchor='w',pady=5)
    w.mainloop()

if __name__=='__main__':
    if '--gl-probe' in sys.argv:
        try: print(json.dumps(gl_probe()))
        except Exception as e: print(str(e),file=sys.stderr); sys.exit(1)
    elif sys.platform!='win32': sys.exit('Esta versão é destinada ao Windows x64.')
    else: gui()
