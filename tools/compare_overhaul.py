"""Compara a geometria exportada pelo gerador, não capturas de jogo."""
import base64
import html
import json
from itertools import groupby
import struct
from pathlib import Path

root=Path("build/nexus-comparison")

def read(name):
    text=(root/name).read_text(encoding="utf-8")
    data=json.JSONDecoder().raw_decode(text.split("const D=",1)[1])[0]
    world={(x,y,z):data["palette"][p] for x,y,z,p in struct.iter_unpack(">hhhH",base64.b64decode(data["voxels"]))}
    assert len(world)==data["count"]>0,f"Geometria incompleta: {name}"
    return data,world

before,old=read("before.html")
after,new=read("after.html")
assert before["version"]==32 and after["version"]==33,"Comparação exige v32 publicada e v33 candidata."
assert before["commit"]=="212f663cd4cd22451efde41c57f28b50c68ce857","O antes não é a publicação de referência."
floor=after["floor"]
assert before["floor"]==floor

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
    f'<h3>{title}</h3><section><figure>{orthogonal(old,axis)}<figcaption>v32</figcaption></figure>'
    f'<figure>{orthogonal(new,axis)}<figcaption>v33</figcaption></figure></section>'
    for axis,title in (("floor",f"Planta no piso (Y={floor})"),("x0","Corte longitudinal (X=0)"),("z0","Corte transversal (Z=0)"))
)

rows=[
    ("Layout",before["version"],after["version"]),
    ("Blocos não ar",len(old),len(new)),
    ("Altura ocupada (Y)",height(old),height(new)),
    ("Estados de bloco distintos",len(before["palette"]),len(after["palette"])),
    ("Marcadores exportados",len(before["markers"]),len(after["markers"])),
    ("Materiais próprios (posições)",sum(v.startswith("mineflux:") for v in old.values()),sum(v.startswith("mineflux:") for v in new.values())),
]
stats=f"{len(added):,} posições novas; {len(removed):,} removidas; {len(replaced):,} com material ou estado alterado."
table="".join("<tr>"+"".join(f"<td>{html.escape(str(c))}</td>" for c in row)+"</tr>" for row in rows)
(root/"index.html").write_text(f'''<!doctype html><html lang="pt-BR"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>MineFlux — comparação técnica</title><style>body{{font:15px system-ui;background:#101827;color:#e0eaf4;margin:20px}}a{{color:#80e8ef}}table{{border-collapse:collapse}}td,th{{padding:8px 19px;border-bottom:1px solid #40516a;text-align:left}}section{{display:grid;grid-template-columns:repeat(auto-fit,minmax(320px,1fr));gap:12px}}iframe{{width:100%;height:70vh;border:1px solid #40516a}}figure{{margin:0 0 10px}}</style>
<h1>Nexus v32 → v33</h1><p>Geometria exportada pelo gerador e recursos reais. Não são capturas do Minecraft; cores e iluminação aproximadas. Os números descrevem os blocos, não medem a experiência no cliente.</p>
<p>{stats}</p><table><thead><tr><th>Métrica</th><th>Publicado (v32)</th><th>Candidato (v33)</th></tr></thead><tbody>{table}</tbody></table>
<h2>O que mudou por altura</h2><table><thead><tr><th>Faixa relativa ao piso</th><th>Novos</th><th>Removidos</th><th>Material ou estado alterado</th></tr></thead><tbody>{geometry_table}</tbody></table>
<h2>Planta e cortes do gerador</h2><p>Escala e limites iguais nos dois lados. Cinza: rocha e blocos comuns; azul: materiais MineFlux; lilás: vidro e cristais; dourado: luzes.</p>{sections}
<h2>Compare no mesmo ponto</h2><ol><li>No spawn (0,65,23), fixe o olhar no reator e veja se sua forma se distingue antes de entrar na praça.</li><li>Na entrada de cada setor, compare o caminho, seu marco e o contraste com os setores vizinhos.</li><li>Na galeria, confira a leitura e o ponto de interação dos oito portais. No cliente, repita com a mesma distância de renderização dos dois lados.</li></ol>
<section><div><h2>Antes · <a href="before.html">abrir</a></h2><iframe title="Nexus v32" src="before.html" loading="lazy"></iframe></div><div><h2>Depois · <a href="after.html">abrir</a></h2><iframe title="Nexus v33" src="after.html" loading="lazy"></iframe></div></section></html>''',encoding="utf-8")
print(stats)
print("Diferenças por faixa acima/abaixo do piso (adições, remoções e trocas):",geometry_rows)
