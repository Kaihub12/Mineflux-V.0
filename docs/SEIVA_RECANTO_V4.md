# Nexus 42 — Seiva Ancestral + Recanto da Nascente, candidata V4 congelada
Base oficial de QA: 4ff0968fe1d39e1ccde0f092e8ac51fc0fa5e0f4.
Digest canônico atual: 1e03b9d6914bbade14b7e8d1d7ad46a6403a036af646b93689323dab9935740f.
244.208 voxels / 84.947 spans / 110 chunks / 1.352 walls / oito placas.
**Não publicado, não ativado, não instalado em save de jogador.** A validação
nativa das versões anteriores não prova este novo digest.

## Decisões e revisão crítica
- Três troncos laterais arqueados emergem da antiga massa de raízes e se unem
  à copa bifurcada, com sete grupos multilobados e dois ramos mais longos.
  Abertura entre os troncos preserva uma única semente orbitante; a escultura
  passa por fora do envelope anular. Antes, o render parecia um poste com
  três bolas; esta revisão reforça a silhueta arqueada e as camadas de copa.
- Rede ornamental de mineral/madeira nos troncos, raízes inferiores e galhos;
  323 células de caminho concebido, 259 superficiais, 10 fontes de luz,
  sete frutos estáticos, 26 inlays de raiz rasos em jardim, 22 novas células
  de vegetação agrupada, quatro células de recantos existentes retocadas.
  Não é seiva animada nem novos poderes. A identidade da árvore e a resposta
  visual da semente original permanecem. Menos brilho e tons vanilla, nenhuma
  entidade nova, nenhum loot e nenhuma dimensão nova.
- A primeira tentativa V4 produziu três bordas de queda em duas células de
  topo de raiz. Corrigimos explicitamente com mureta mineral de 1,5 blocos;
  o teste de queda conservador voltou a passar. Não ocultar achado/retrabalho.
- Recanto substitui apenas o anexo decorativo de teto plano no blueprint
  virgem. Caminho aberto, dois terraços curvos, jardim com três árvores e dois
  insets minerais **sólidos**, não água real. Aprovada a direção como candidata
  geométrica, não arte final. Cinco escadas de tijolos de pedra vanilla secas,
  bottom/north/straight em x −63..−59, y65, z−60 substituem o degrau inteiro.
  Pose templo tem mesmos pés/ID e mira a nascente mineral. Caminho de entrada
  e centro antigo preservados. O Pavilhão de Cartas ativo não foi tocado.
- Não inventar que a estética foi aprovada pelo jogador ou que o mapa está
  totalmente vivo. Animação nova de seiva, visual em Minecraft e FPS pendentes.

## Testes pure / scope
- GeometryQA 834/834, 13.394 alcançáveis sem portais; 13.434 no modelo coarse.
  Em comparação com Recanto + V3 foram suprimidas 74 células de escalada/
  circulação incidental e adicionadas 31, todas dentro da influência dos dois
  recortes; conjunto de caminhada FORA dos recortes é bit-idêntico. Não
  confundir as perdas locais de topo de raízes e degraus com perda de rota:
  nenhum destino funcional/LOS/portal/QA foi perdido nos 834 checks.
- Um único componente 6-conexo; 139.680 AABBs de semente testados sem clipping;
  1.601 amostras de linha de visão, 75 células do eixo e centro/entrada Recanto.
- Digest de cada estado fora das caixas autorizadas é idêntico à baseline
  4ff/V3, incluindo estações customizadas; ocupação abaixo Y65 e conjunto dos
  110 chunks idênticos. Minas não foram editadas. O gerador reproduz recurso
  gzip byte a byte. Nova escada é validada no modelo como estado; o testemunho
  de servidor exige .5 de altura no sul, 1.0 no norte e headroom de 1.95 em
  cada uma das cinco faixas. Essa prova nativa **ainda precisa executar**.
- Imagens produzidas dos próprios voxels, cores e shape de escadas aproximados,
  iluminação de maquete, sem Minecraft, sem entidades, HUD ou animações.

## Próximos gates
1. Rodar registry, normalização de folhas/muretas/escadas, perfil real de
   colisão e hit trace, staging em mundo descartável, persistência e REOPEN
   deste digest exato (inclusive queda e órbita reais).
2. CI e integração de serviços de admissão segura e proteção integral de saves.
3. Revisão visual real e eventual aprovação do usuário. Não publicar map release
   estável só porque a geometria pura passou. V3 e Recanto intermediário seguem
   separados para comparação; nunca aplicar revisão a staging já materializado.
