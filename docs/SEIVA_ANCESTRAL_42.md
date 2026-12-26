# Nexus v42 — Seiva Ancestral (slice isolado)
**Status: proposta sobre 4ff0968fe1d39e1ccde0f092e8ac51fc0fa5e0f4.**
Não publicado, sem abertura de save, sem autorização de geração/admissão/ativação.

## O que a geometria expressa
A Árvore da Vida evoca Yggdrasil, com raízes do mundo inferior, tronco que
organiza a praça e sete grupos de copa assimétricos com lóbulos sobrepostos (não são sete mundos/funcionalidades).
Nexus + oito minas podem evocar os nove mundos na narrativa, sem adicionar
nenhuma dimensão, sistema de loot, recompensa ou progressão. As raízes da árvore
já existente descem pela rocha; foi introduzido o veio mineral, contínuo no corpo
de madeira, com depósitos de tuff, basalto e prismarine, cobre oxidado encerado
e nove posições de luz verde, incluindo raízes descendo abaixo do piso; sete frutos
dourados são blocos embutidos nas copas. Somente blocos vanilla, um único seed já
existente, nenhum fluido novo, nenhuma entidade/partícula nova. Não é fluxo animado:
a circulação é sugerida pela composição dos materiais; a animação semente/pulse
original permanece intacta. Uma futura animação de seiva precisa de QA de movimento
reduzido e de desempenho; não afirmamos que existe nessa revisão.

## Segurança e escopo
A fonte modifica apenas células na caixa x10..57, y56..116, z-43..11.
Nenhum registro funcional/catálogo/âncora foi alterado. A ocupação subterrânea
abaixo do piso Y65 e os 110 chunks são idênticos; as mudanças são em materiais e
silhueta própria da árvore, com espaço acima das rotas protegido. Os outros
arquivos de geometria das minas continuam os mesmos bytes. Não use este patch
como reparo de um staging previamente escrito: identidade/digest diferente
deve permanecer bloqueada; somente uma nova cópia descartável com journal
próprio pode executar os gates nativos. Nenhum dado de jogador foi consultado.

## Evidência executada (Java puro e voxel, não cliente Minecraft)
- 243.948 blocos, 85.265 spans, 110 chunks, altitude 41..115.
- Mesmo hash canônico de exterior da caixa, blocos customizados, ocupação abaixo
  do piso e conjunto de chunks de 4ff0968f, atestados por tools/nexus42/test_seiva.py.
- 834 checks de GeometryQA passaram, incluindo 46 LOS, cada ponto/entrada.
- 13.340 células alcançáveis excluindo portais; conjunto completo de 13.380
  células da aproximação coarse é exatamente igual (SHA, e não só contagem).
- 139.680 posições da semente com AABB de .31 em 1440 instantes × 97 idades;
  zero colisão contra voxels. Um único componente de voxels 6-conexo.
- Os sete frutos e nove luzes estão em células do modelo; a rede de seiva tem 235
  células conectadas, 178 superficiais; 26 inlays rasos em musgo de jardim,
  nunca no eixo pavimentado; quatro células vegetais em recantos já ocupados; dois pontos luminosos adicionais no meio do tronco; a tentativa de prolongar costelas com novos voxels respeitou o clearance e não adicionou células; 9 poses permanentes originais não alteradas.
- Câmera proposta a nível dos olhos, opcional (não registrada neste patch):
  pés (13.5,65,21.5), alvo (32.5,85,-15.5); posição está no conjunto alcançável,
  deve passar verificação nativa de piso + colisão + permissão antes de ser
  usada pelo /mf. A vista original arvore continua sendo o detalhe da seiva.
- Renderizações Blender do mesmo snapshot, materiais aproximados e sem
  entidades, fluidos, HUD, animações ou shaders do Minecraft. Não são gameplay.

## Reprodução / próximo gate
```
python3 tools/nexus42/model.py
bash tools/nexus42/test.sh
python3 tools/nexus42/model.py --mesh
blender -b -t 8 --python tools/nexus42/render_seiva_preview.py
```
Exigir Registry real, estados finais de folhas normalizados, vizinhança,
luz, colisão e hit trace, staging e reabertura nativa do novo digest, todos
os checks cumulativos de preservação e ausência de legado aberto. Visual
de usuário e desempenho continuam pendentes. Não liberar uma versão com
mapa apenas porque a geometria pura passou. Nenhum relatório de 4ff0968f
constitui validação desse digest novo.
