"""Compare actual exported geometry and model data. No game capture or concept art."""
import json, base64, struct, html
from pathlib import Path
root=Path("build/nexus-comparison")
def read(name):
    text=(root/name).read_text(encoding="utf-8")
    data=json.JSONDecoder().raw_decode(text.split("const D=",1)[1])[0]
    world={(x,y,z):data["palette"][p] for x,y,z,p in struct.iter_unpack(">hhhH",base64.b64decode(data["voxels"]))}
    return data,world
before,old=read("before.html");after,new=read("after.html")
common=old.keys() & new.keys()
rows=[
    ("Layout",before["version"],after["version"]),
    ("Blocos",len(old),len(new)),
    ("Materiais próprios (posições)",sum(v.startswith("mineflux:") for v in old.values()),sum(v.startswith("mineflux:") for v in new.values())),
    ("Cobre (posições)",sum("copper" in v for v in old.values()),sum("copper" in v for v in new.values())),
]
stats=f"{len(new.keys()-old.keys()):,} posições novas; {len(old.keys()-new.keys()):,} removidas; {sum(old[p]!=new[p] for p in common):,} materiais alterados."
table="".join("<tr>"+"".join(f"<td>{html.escape(str(c))}</td>" for c in row)+"</tr>" for row in rows)
(root/"index.html").write_text(f'''<!doctype html><html lang="pt-BR"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>MineFlux — comparação técnica</title><style>body{{font:15px system-ui;background:#101827;color:#e0eaf4;margin:20px}}a{{color:#80e8ef}}table{{border-collapse:collapse}}td{{padding:8px 22px;border-bottom:1px solid #40516a}}section{{display:grid;grid-template-columns:repeat(auto-fit,minmax(320px,1fr));gap:12px}}iframe{{width:100%;height:70vh;border:1px solid #40516a}}</style><h1>Grand Overhaul — antes e depois</h1><p>Geometria exportada pelo gerador e recursos reais. Não são capturas do Minecraft; cores e iluminação aproximadas.</p><p>{stats}</p><table><tr><th>Métrica</th><th>Antes</th><th>Depois</th></tr>{table}</table><section><div><h2>Antes · <a href="before.html">abrir</a></h2><iframe src="before.html" loading="lazy"></iframe></div><div><h2>Depois · <a href="after.html">abrir</a></h2><iframe src="after.html" loading="lazy"></iframe></div></section></html>''',encoding="utf-8")
print(stats)
