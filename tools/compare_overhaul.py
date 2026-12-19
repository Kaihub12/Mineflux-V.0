"""Compara a geometria exportada pelo gerador, não capturas de jogo."""
import base64
import html
import json
from itertools import groupby
import struct
from pathlib import Path
import math
from nexus_atlas import render,plan_svg,spawn_camera

root=Path("build/nexus-comparison")

def read(name):
    text=(root/name).read_text(encoding="utf-8")
    data=json.JSONDecoder().raw_decode(text.split("const D=",1)[1])[0]
    world={(x,y,z):data["palette"][p] for x,y,z,p in struct.iter_unpack(">hhhH",base64.b64decode(data["voxels"]))}
    assert len(world)==data["count"]>0,f"Geometria incompleta: {name}"
    return data,world

before,old=read("before.html")
after,new=read("after.html")
assert before["version"]==36 and after["version"]==38,"Comparação exige Garden 2 v36 e candidata v38."
assert before["commit"]=="86871b4b905da488b9ad07c49709b7d0ecc40819","O antes não é a publicação de referência."
floor=after["floor"]
assert before["floor"]==floor
spawn_camera(old,before,root,"antes")
spawn_camera(new,after,root,"depois")
spawn_camera(old,before,root,"arvore-antes",33,10)
spawn_camera(new,after,root,"arvore-depois",33,10)
for world,data,name in ((old,before,"antes"),(new,after,"depois")):
    spawn_camera(world,data,root,"aproximacao-"+name,37,18,(8.5,66.62,16.5))

common=old.keys() & new.keys()
added=new.keys()-old.keys()
removed=old.keys()-new.keys()
replaced={p for p in common if old[p]!=new[p]}
bands=((-64,-1),(0,7),(8,14),(15,23),(24,31),(32,63),(64,255))
geometry_rows=[
    (f"{lo:+} a {hi:+}",*(sum(floor+lo<=y<=floor+hi for _,y,_ in cells) for cells in (added,removed,replaced)))
    for lo,hi in bands
]
assert sum(a for _,a,_,_ in geometry_rows)==len(added)
assert sum(r for _,_,r,_ in geometry_rows)==len(removed)
assert sum(c for _,_,_,c in geometry_rows)==len(replaced)
geometry_table="".join(f"<tr><td>{n}</td><td>{a:,}</td><td>{r:,}</td><td>{c:,}</td></tr>" for n,a,r,c in geometry_rows)

def height(world):
    lo=min(p[1] for p in world)
    hi=max(p[1] for p in world)
    return f"{lo}–{hi}"

# Vistas ortogonais em escala idêntica, sem inventar blocos ou simular iluminação.
# Materiais recebem cor por família só para manter leitura em tamanho pequeno.
def colour(state):
    if state is None:
        return None
    word=state.split("[",1)[0]
    if word.startswith("mineflux:"):
        return "#a9d6e4"
    if "glass" in word or "amethyst" in word or "purpur" in word:
        return "#c596dc"
    if any(k in word for k in ("lantern","light","glow","candle","torch")):
        return "#efc37a"
    if any(k in word for k in ("deepslate","blackstone","basalt","obsidian","bedrock")):
        return "#546175"
    return "#8a969e"

half=after["half"]
assert before["half"]==half
low=min(before["minY"],after["minY"])
high=max(before["maxY"],after["maxY"])
width=half*2+1
for output,world,data in (("antes",old,before),("depois",new,after)):
    render(world,data,root,output,half,low,high)
# Mesmo tamanho de recorte nas duas datas, centrado na coleção em cada planta.
# Inclui o curador; a coordenada e os 22 expositores são do respectivo exportador.
card_cuts=[]
for data in (before,after):
    points=[(e["x"],e["z"]) for e in data["exhibits"]]
    assert len(points)==len(set(points))==22,"Coleção de cartas incompleta"
    points.extend((x,z) for name,x,_,z in data["markers"] if name=="CURATOR")
    cx=(min(x for x,z in points)+max(x for x,z in points))//2
    cz=(min(z for x,z in points)+max(z for x,z in points))//2
    card_cuts.append((cx,cz,max(max(abs(x-cx),abs(z-cz)) for x,z in points)+5))
card_half=max(cut[2] for cut in card_cuts)
for output,world,data,(cx,cz,_) in zip(("antes","depois"),(old,new),(before,after),card_cuts):
    crop={(x-cx,y,z-cz):state for (x,y,z),state in world.items()
          if max(abs(x-cx),abs(z-cz))<=card_half and floor-3<=y}
    render(crop,data,root,"cartas-"+output,card_half,floor-3,high)
def distance(data):
    m={name:(x,z) for name,x,_,z in data["markers"]}
    return round(math.dist(m["Spawn"],m["CURATOR"]),1)


def orthogonal(world,plane):
    if plane=="floor":
        rows=[[world.get((x,floor,z)) for x in range(-half,half+1)] for z in range(-half,half+1)]
    elif plane=="x0":
        rows=[[world.get((0,y,z)) for z in range(-half,half+1)] for y in range(high,low-1,-1)]
    else:
        rows=[[world.get((x,y,0)) for x in range(-half,half+1)] for y in range(high,low-1,-1)]
    shapes=[]
    for h,row in enumerate(rows):
        x=0
        for fill,run in groupby(map(colour,row)):
            length=sum(1 for _ in run)
            if fill:
                shapes.append(f'<rect x="{x}" y="{h}" width="{length}" height="1" fill="{fill}"/>')
            x+=length
    return (f'<svg viewBox="0 0 {width} {len(rows)}" preserveAspectRatio="xMidYMid meet"'
            ' style="width:100%;background:#111924;shape-rendering:crispEdges" role="img"'
            ' aria-label="Geometria extraída: cinza rocha, azul materiais MineFlux, lilás vidro, dourado luz">'
            +''.join(shapes)+'</svg>')

sections="".join(
    f'<h3>{title}</h3><section><figure>{orthogonal(old,axis)}<figcaption>v36</figcaption></figure>'
    f'<figure>{orthogonal(new,axis)}<figcaption>v38</figcaption></figure></section>'
    for axis,title in (("floor",f"Planta no piso (Y={floor})"),("x0","Corte longitudinal (X=0)"),("z0","Corte transversal (Z=0)"))
)

rows=[
    ("Layout",before["version"],after["version"]),
    ("Blocos não ar",len(old),len(new)),
    ("Spawn → Curador (blocos em linha reta no plano, não distância caminhável)",distance(before),distance(after)),
    ("Altura ocupada (Y)",height(old),height(new)),
    ("Estados de bloco distintos",len(before["palette"]),len(after["palette"])),
    ("Marcadores exportados",len(before["markers"]),len(after["markers"])),
    ("Materiais próprios (posições)",sum(v.startswith("mineflux:") for v in old.values()),sum(v.startswith("mineflux:") for v in new.values())),
]
stats=f"{len(added):,} posições novas; {len(removed):,} removidas; {len(replaced):,} com material ou estado alterado."
table="".join("<tr>"+"".join(f"<td>{html.escape(str(c))}</td>" for c in row)+"</tr>" for row in rows)
(root/"index.html").write_text(f'''<!doctype html><html lang="pt-BR"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>MineFlux — comparação técnica</title><style>body{{font:15px system-ui;background:#101827;color:#e0eaf4;margin:20px}}a{{color:#80e8ef}}table{{border-collapse:collapse}}td,th{{padding:8px 19px;border-bottom:1px solid #40516a;text-align:left}}section{{display:grid;grid-template-columns:repeat(auto-fit,minmax(320px,1fr));gap:12px}}iframe{{width:100%;height:70vh;border:1px solid #40516a}}figure{{margin:0 0 10px}}figure img,figure svg{{width:100%;height:auto}}</style>
<h1>Nexus v36 → v38</h1><p>Geometria exportada pelo gerador e recursos reais. Não são capturas do Minecraft; cores e iluminação aproximadas. Os números descrevem os blocos, não medem a experiência no cliente.</p>
<p>{stats}</p><table><thead><tr><th>Métrica</th><th>Garden 2 (v36)</th><th>Candidato (v38)</th></tr></thead><tbody>{table}</tbody></table>
<h2>O que mudou por altura</h2><table><thead><tr><th>Faixa relativa ao piso</th><th>Novos</th><th>Removidos</th><th>Material ou estado alterado</th></tr></thead><tbody>{geometry_table}</tbody></table>
<h2>Planta e cortes do gerador</h2><p>Escala e limites iguais nos dois lados. Cinza: rocha e blocos comuns; azul: materiais MineFlux; lilás: vidro e cristais; dourado: luzes.</p>{sections}
<h2>Chegada, cartas e retorno</h2><p>Piso real na altura Y={floor}, na mesma escala, norte para cima. S = spawn · C = Curador · M = Mercado (comerciante) · T = Terminal (operador). As letras marcam coordenadas do código, não personagens visíveis através dos blocos.</p>
<section><figure>{plan_svg(root,before,"antes")}<figcaption>Piso · Garden 2</figcaption></figure><figure>{plan_svg(root,after,"depois")}<figcaption>Piso · candidata</figcaption></figure></section>
<h2>Chegada na mesma câmera</h2><p>Prévia de voxels do gerador, não screenshot do jogo. Spawn com câmera ao norte e 15° acima da linha do horizonte; mesma posição e lente. Sem entidades, transparência ou iluminação do Minecraft.</p>
<section><figure><img alt="Voxels visíveis do spawn na Garden 2" src="spawn-antes.png"><figcaption>Garden 2</figcaption></figure><figure><img alt="Voxels visíveis do spawn na candidata" src="spawn-depois.png"><figcaption>Living Nexus</figcaption></figure></section>
<h2>Giro na direção da árvore</h2><p>Mesmo spawn, 33° a leste do norte e 10° acima do horizonte. A órbita continua na prévia interativa; estas imagens mostram só os blocos estáticos.</p>
<section><figure><img alt="Voxels na direção da árvore antes" src="spawn-arvore-antes.png"><figcaption>Garden 2</figcaption></figure><figure><img alt="Voxels na direção da árvore depois" src="spawn-arvore-depois.png"><figcaption>Living Nexus</figcaption></figure></section>
<h2>Aproximação pela praça</h2><p>Mesmo ponto (X=8,5; Y=66,62; Z=16,5), olhando para a borda leste.</p>
<section><figure><img src="spawn-aproximacao-antes.png" alt="Aproximação Garden 2"><figcaption>Garden 2</figcaption></figure><figure><img src="spawn-aproximacao-depois.png" alt="Aproximação Living Nexus"><figcaption>Living Nexus</figcaption></figure></section>
<h2>Silhueta no mesmo ângulo</h2><p>Vista oblíqua dos voxels exteriores. Cores aproximadas e cubos opacos; não simula texturas, hitboxes, mobs, iluminação ou a câmera do Minecraft.</p>
<section><figure><img alt="Silhueta da versão publicada" src="volume-antes.png"><figcaption>Garden 2</figcaption></figure><figure><img alt="Silhueta da candidata" src="volume-depois.png"><figcaption>Candidata</figcaption></figure></section>
<h2>De perto: o lugar das cartas</h2><p>Recorte da coleção a partir de Y={floor-3}, mesmo tamanho e escala. A câmera acompanha a posição de cada coleção. Mostra suportes físicos, não os sprites das cartas nem o NPC.</p>
<section><figure><img style="image-rendering:pixelated" alt="Construção antiga da coleção" src="volume-cartas-antes.png"><figcaption>Antes · Arquivo</figcaption></figure><figure><img style="image-rendering:pixelated" alt="Recorte do pavilhão aberto das cartas" src="volume-cartas-depois.png"><figcaption>Depois · pavilhão</figcaption></figure></section>
<h2>Conferência no cliente</h2><ol><li>Ao aparecer, localize o Curador sem contornar a Fenda. Compare com o marcador no mapa.</li><li>Clique no personagem e nos três suportes; confirme que as cartas ficam visíveis e selecionáveis do piso.</li><li>Vá ao Terminal e volte ao Mercado usando a rota de carga. Confira a leitura antes da bifurcação em 4 e 8 chunks.</li></ol>
<section><div><h2>Antes · <a href="before.html">abrir</a></h2><iframe title="Nexus v36" src="before.html" loading="lazy"></iframe></div><div><h2>Depois · <a href="after.html">abrir</a></h2><iframe title="Nexus v38" src="after.html" loading="lazy"></iframe></div></section></html>''',encoding="utf-8")
print(stats)
print("Diferenças por faixa acima/abaixo do piso (adições, remoções e trocas):",geometry_rows)
