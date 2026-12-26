# Revisão candidata V4 congelada — Seiva + Recanto

Digest atual 1e03b9d6914bbade14b7e8d1d7ad46a6403a036af646b93689323dab9935740f, 244.208 células, 84.947 spans, 110 chunks. Ver SEIVA_RECANTO_V4.md. Registros abaixo são históricos e não provam este digest.

# Candidata Recanto + Seiva V3

Novo digest 8352a95acc45cc387ccfb9bc18d14ca450c8a071e3fcc36d898d3a7478b1b3d6, 242.519 células e 110 chunks. Ver RECANTO_NASCENTE_42.md. A revisão da árvore descrita logo abaixo é o ponto de partida, não o digest atual.

# Candidata visual Seiva Ancestral / Limiar da Vida — revisão proposta

A revisão de arte **ainda não é integrada, nem é um teste de Minecraft**.
Gera 243.948 células, 85.265 spans, mesmos 110 chunks e altitude máxima 115.
Digest canônico: `34b3038ee54e131b5fd8922710d798364a2255adf4f80dba2df8fd9b1fb0d4f9`.
Abaixo, os registros originais de 4ff0968f permanecem históricos; precisamente
por ser um digest novo, **não reaproveitar resultados nativos de geração, ticks,
salvamento ou REOPEN como aceite**. Veja `SEIVA_ANCESTRAL_42.md` para os gates.

---

# Nexus Raízes da Fenda — layout 42 (protótipo isolado)

Estado: **candidato para avaliação, não integrado, não gameplay**.
Base dos contratos: núcleo do MineFlux 1.21.1 / NeoForge / Java 21, main consultada
no SHA 1eb14dfdd2e5f9917a1e41b2f1b0f6ad46882878 (as âncoras foram extraídas da
base Java pura já compilada). Preserva as coordenadas e identidades existentes; não
executa geradores antigos, não lê e não escreve saves. A versão 42 é uma nova
geometria destinada exclusivamente à dimensão nova `mineflux:nexus_v2`.

## Arquivos
- `NexusRaizes42.java`: API estática pura, manifesto das rotas, pontos de visão de
  QA, oito placas com chave de localização e leitor RLE autenticado. Estados
  canônicos ordenados X,Z,Y, sem AIR nem operação de limpeza. O hash é calculado
  sobre UTF-8 `x y z estado\n`. Limite de parsing 360k blocos/160k runs; nenhuma
  saída do sink antes da validação do hash. O runtime não necessita Python.
- `nexus_raizes_42.rle.gz`: snapshot determinístico de **242.037 blocos**, 110
  chunks, 85.446 spans, bounds [-113,41,-98] a [114,103,68]; SHA256 canônico
  bda3ce5ad2f4c6dace881702e1d88ae4548e63987bb8bd3d14e5331140254443.
  `chunks()` usa a codificação de ChunkPos.asLong (X low / Z high).
- `tools/nexus42/model.py`, `plan.json`: fonte de autoria e compilador
  determinístico. As originais `anchors.tsv` e `contracts.tsv` foram extraídas
  de APIs puras do jogo pelos Java `DumpAnchors` / `Extract`. Não são
  coordenadas de jogadores nem dados de saves.
- `tools/nexus42/GeometryQA.java` e `test.sh`: regressões puras. O teste utiliza
  catálogo real (Role, Sector, NexusStations, ArcanaPavilion, Gear, NexusLore,
  EvolutionSanctuary, MineLayout, NexusDevices e NexusMaintenance).
- `render.py` e `boards.py`: exportador de preview a partir dos voxels
  finais; não é uma segunda maquete nem render de Minecraft. Modelos de blocos,
  transparência, texturas e iluminação reais do jogo não são simulados. Entidades
  e efeitos animados (incluindo a semente orbitante) não são desenhados.
  As duas imagens PNG foram fornecidas à parte.
- Revisão RH: os testes de LOS detectaram 2 bloqueios de oficina e 8 de portais.
  Retirado o lábio frontal de 3 blocos Y67 em forge/módulos, suporte Y66 mantido.
  Oito sinais passaram ao pilar oposto, deixando o gate interativo livre.
  Os 46 raios de consulta (olhos 1,62 m, centro do alvo) agora passam na
  aproximação conservadora de voxels cheios. Todos os backings de placas passam.
  Hit Result real e voxel shapes do Minecraft ainda não validados.
- Revisão runtime: 208 blocos de grama autorados foram substituídos por musgo
  (aprovação explícita, zero alteração geométrica), evitando decay de grama sob
  raízes/estruturas por random tick. Regenerado hash e repetidos 834 checks.

## Reprodução
Java 21, em checkout completo após aplicar APENAS os arquivos novos:
```bash
bash tools/nexus42/test.sh
python3 tools/nexus42/model.py             # regenera RLE/manifesto a partir da fonte
python3 tools/nexus42/model.py --mesh      # + numpy/mesh para previews
blender -b -t 8 --python tools/nexus42/render.py
python3 tools/nexus42/boards.py            # + numpy e pillow
```
A geometria de runtime não altera a dimensão, roteamento, persistência ou
geração ativos; o responsável pela integração deve confirmar a compatibilidade
dos IDs/final digest no staging, não aplicar a um mundo carregado.

## Evidência (offline, não gameplay)
- 834 verificações Java 21 aprovadas. 13.340 células de caminhada com degrau
  unitário e altura livre de 2 blocos, excluindo gatilhos de portais (não zonas
  secretas). Todos os approaches do catálogo, destinos de serviços e oito
  entradas alcançáveis a partir do spawn; saídas perigosas detectadas: 0 nessa
  simplificação. Os 9 pontos de QA evitam portais e descobertas secretas.
- 124 âncoras originais enumeradas, mais 6 setores, 61 modelos de serviço (o
  número é verificável pelo catálogo), selos e seus aventais, IDs/ordem de todas
  as descobertas e cartas preservados. Sem item novo, saldo, NPC extra ou altar
  com recompensa. Dispositivos/selos são as únicas exceções à paleta vanilla.
- RH independente decodificou a revisão anterior (242.043 voxels) em **um único componente
  6-conexo**, nenhum bloco isolado. Varredura AABB da semente raio .31 em 1440
  poses da órbita / 96 idades de chegada: zero interseção (teste geométrico).
- Geometria dos 8 portais tem vão livre, gatilhos do jogo continuam idênticos.
  As placas guardam chaves PT/EN existentes. O preenchimento de texto e o
  enceramento precisam ocorrer por inicialização autenticada e única de
  staging, não durante recuperação arbitrária.

## Bloqueios antes de ativação
Compatibilidade real de states (incluindo walls, wall signs, folhas persistentes
e estados de dispositivos) com Registry 1.21.1, updates de vizinho e fluidos;
colisões de shapes, entidades/NPCs/item frames, displays de portais e cartas;
testes do gerador através do servidor NeoForge; política de journal (SHA e 110
chunks), staging, roteamento e proteção para a dimensão nova; atualizar HUD/rotas,
cliente NexusLiving/NexusGarden etc atualmente ligados a HubManager.HUB; testes
de reconciliação e save legado byte-a-byte, multiplayer e FPS reais; aprovação
visual do usuário. Não alegar que o v42 já roda no jogo.
