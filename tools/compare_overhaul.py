"""Compara a geometria exportada pelo gerador, não capturas de jogo."""
import base64
import html
import json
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
assert before["version"]==31 and after["version"]==32,"Comparação exige v31 publicada e v32 candidata."
assert before["commit"]=="47646c94be26c3ee89b61b411226f6c744b91130","O antes não é a publicação de referência."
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
(root/"index.html").write_text(f'''<!doctype html><html lang="pt-BR"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>MineFlux — comparação técnica</title><style>body{{font:15px system-ui;background:#101827;color:#e0eaf4;margin:20px}}a{{color:#80e8ef}}table{{border-collapse:collapse}}td,th{{padding:8px 19px;border-bottom:1px solid #40516a;text-align:left}}section{{display:grid;grid-template-columns:repeat(auto-fit,minmax(320px,1fr));gap:12px}}iframe{{width:100%;height:70vh;border:1px solid #40516a}}</style>
<h1>Nexus v31 → v32</h1><p>Geometria exportada pelo gerador e recursos reais. Não são capturas do Minecraft; cores e iluminação aproximadas. Os números descrevem os blocos, não medem a experiência no cliente.</p>
<p>{stats}</p><table><thead><tr><th>Métrica</th><th>Publicado (v31)</th><th>Candidato (v32)</th></tr></thead><tbody>{table}</tbody></table>
<h2>O que mudou por altura</h2><table><thead><tr><th>Faixa relativa ao piso</th><th>Novos</th><th>Removidos</th><th>Material ou estado alterado</th></tr></thead><tbody>{geometry_table}</tbody></table>
<h2>Compare no mesmo ponto</h2><ol><li>No spawn (0,65,23), fixe o olhar no reator e veja se sua forma se distingue antes de entrar na praça.</li><li>Na entrada de cada setor, compare o caminho, seu marco e o contraste com os setores vizinhos.</li><li>Na galeria, confira a leitura e o ponto de interação dos oito portais. No cliente, repita com a mesma distância de renderização dos dois lados.</li></ol>
<section><div><h2>Antes · <a href="before.html">abrir</a></h2><iframe title="Nexus v31" src="before.html" loading="lazy"></iframe></div><div><h2>Depois · <a href="after.html">abrir</a></h2><iframe title="Nexus v32" src="after.html" loading="lazy"></iframe></div></section></html>''',encoding="utf-8")
print(stats)
print("Diferenças por faixa acima/abaixo do piso (adições, remoções e trocas):",geometry_rows)
