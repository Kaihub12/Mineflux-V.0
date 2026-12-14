## Nexus v29 · Núcleo vivo (2026-12-14)

FluxReactor constrói a máquina fixa e fornece o volume antigo para a migração. LivingCore emite quadriláteros coloridos sem dependências do Minecraft. CoreRenderer consome essa malha apenas na dimensão do HUB, com verificação de distância e campo de visão. NexusPreview exporta os mesmos vértices em ponto fixo com precisão de 1/256 de bloco.

## V15 — skins dos NPCs (integração em preparação)

2026-12-11 — Pacote de seis skins PNG RGBA 128×128, UV Steve, criado fora do repositório. Nesta branch o modelo usa membros esquerdos com UV independente, chapéu, jaqueta, mangas e calças em camadas externas; preserva animações dos seis papéis. Acessórios genéricos antigos foram substituídos pelas sobreposições para não cobrir a arte nova. O exportador usa o mesmo atlas lógico de 64 unidades e a resolução física de 128 pixels. CI exige os seis PNGs válidos. **Pendência bloqueante: enviar os seis PNGs finais ao diretório textures/entity desta branch antes de integrar.** As texturas existentes não foram substituídas pelo conector. Inspeção no jogo e navegador ainda pendentes; layout v16 e protocolo 23 intactos.

## V15 — Preview Complete (primeira entrega)

2026-12-11 — Visualizador HTML autônomo recebe seis ferramentas e quadros de animação reais via JSON/overrides, PNGs do mod, seis texturas de NPCs e acessórios extraídos de HubNpcModel.java; base humanoide e UV, pose e iluminação aproximados. Inspeção rotativa com zoom e seleção repouso/ação, projeção perspectiva em primeira pessoa no Nexus com WASD, mouse e voo vertical livre (sem colisão física), preserva mapa, portais e Arcanos. Exportador Python sem rede agrega recursos locais, verifica presença dos modelos/PNGs; CI verifica sintaxe do HTML gerado. Não inclui texturas vanilla dos blocos, iluminação/shaders Minecraft, física nem reprodução exata das animações de empunhadura. Teste visual de navegador e fidelidade ainda pendentes. PR21 integrado, CI 48833465036 aprovado. Nenhuma alteração no mod, saves, layout v16 ou protocolo 23. Próxima entrega: materiais/texturas opcionais do jogo, NPCs no mapa, iluminação e teste de navegador.

## CI — recuperação de falhas HTTP (2026-12-11)

V14.2 PR20: execução 48832100375 falhou na resolução de Gson 2.10.1 (HTTP 429 no Maven Central), antes da compilação; execução 48832113040 do mesmo commit aprovada e PR integrado. CI passa a usar cache Gradle, push apenas em main e pull_request, concorrência por ref e até três tentativas para HTTP 429/502/503/504 com intervalo crescente de 30/60s. Erros de compilação não são repetidos nem mascarados. Teste do script com Gradle simulado cobre recuperação, falha definitiva, limite e sucesso. Não altera dependências, versões, repositórios de dependência ou gameplay. Validação do novo workflow pendente; V15 Preview Complete segue próxima.

## V14.2 — Training & Tutorial

2026-12-11 — V14.2 Training & Tutorial: arena física na praça (layout v16), 35 blocos-alvo protegidos em painel 7×5 e cinco controles de ferramenta, nível, Arcano, modo e reset, identificados por placas (51 estações, 56 âncoras, 14 placas). Sessões isoladas por UUID no servidor, descartadas ao sair da arena ou desconectar; alcance e intervalo de cliques validados, nenhuma quebra física, entrega de item, XP, moeda ou mutação de perfil. Interação com botão de uso, gesto de mão e partículas nos alvos atingidos; não fornece ferramenta real ou animações completas de mineração, não altera visual de alvo esgotado de forma persistente. O laboratório 2D permite até três cartas; arena física permite uma. Sacrifício Cósmico agora usa estados reais (10s de bloqueio, Luz/Sombra e 30s de efeito) e fator de coleta; Despertar registra 25s de tempo virtual, não há relógio de rodada real. Dicas contextuais de primeira mineração/venda/reinvestimento calculadas do recibo sincronizado, ocultadas após nível 2 ou tier 1 e na arena. Sem alteração no protocolo 23. Migração do layout v15, geometria e testes de núcleo adicionados. V14.1 PR19 integrado à main, CI 48827774277 aprovado. V14.2 CI e validação real pendentes; efeitos 3D de poderes são aproximados por tabuleiro, animações específicas, leitura visual e multiplayer requerem playtest. Próxima V15 Preview Complete.

## V14 — Training & Tutorial (primeira entrega)

2026-12-11 — V14 Training & Tutorial (primeira entrega): laboratório local acessível pelo Guia e por estação na praça (-3,64,23), sem reconstrução do layout v15, 46 estações e 51 âncoras com placa. Tabuleiro 7×5 selecionável, seis ferramentas em níveis 1–5, 22 cartas em até três espaços, energia/recarga reais via ActivePowers, atributos e fatores via MiningAttributes/CardAlbum, seleção de alvo, mineração, poderes, reposição, reset e valor virtual. Tutorial em seis passos com ações de mineração/ativação. Não envia pacotes de treino, não usa Profile, inventário, mundo, XP ou recibos reais. Efeitos 2D aproximados; Sacrifício Cósmico e Despertar demonstram custo/recarga, não reproduzem duração, Luz/Sombra, efeitos de tempo ou câmara 3D; não simula todos os módulos/talentos. Área física de treino 3D e tutorial contextual em exploração continuam pendentes. CoreTest cobre isolamento, reset, limites, catálogo, padrões e recargas; CI e teste cliente pendentes. V13.2 integrada à main (5cf0af2), CI 48826618205 aprovado. Protocolo 23 preservado.

## V13 — Interactive Nexus (segunda entrega)

2026-12-11 — V13 Interactive Nexus (segunda entrega): quatro telas específicas de venda, melhoria de mochila, consulta de recibos e saldo/pontos; álbum e talentos continuam com interfaces próprias. Seleção contextual da ferramenta ou Arcano exibido (agachar ao clicar no Arcano), bancada de módulos abre módulos se houver equipamento possuído. Pacote S2C StationFocus usa índice de estação estável; protocolo passa de 22 a 23 (cliente e servidor devem atualizar juntos). Transações continuam usando ações existentes, sem compra automática; requisitos, saldo, revisões e restrições do Curador preservados. Oito placas TextDisplay traduzíveis e reconciliadas com UUID determinístico (50 âncoras no total), sem incrementar layout v15 ou reconstruir o mapa. Gestos de atendimento diferenciados no swing existente dos NPCs. CoreTest cobre índices, quantidade de placas e identidade; teste visual e de pacotes reais permanece pendente. Primeira entrega PR17 integrada à main, CI 48810669258 aprovado. Segunda entrega aguarda CI. Próxima fase: V14 Training & Tutorial, sem recompensas econômicas para treino. Pendências de cliente, save, desempenho e multiplayer continuam registradas.

## V13 — Interactive Nexus (primeira entrega)

2026-12-11 — V13 Interactive Nexus (primeira entrega): 45 estações em coordenadas compartilhadas (6 balcões de mercado, 2 bancadas, 6 ferramentas, 22 Arcanos, 8 portais, 1 navegação). Reutiliza telas de venda/recibo/mochila, saldo, álbum e talentos; oficinas autorizadas por proximidade das bancadas/vitrines, sem remover validação de requisitos e custo. Vitrines de Arcanos consultam cópias, raridade, habilidade e equipadas, agachar abre álbum; portais informam nível, desbloqueio ou acesso, sem compra automática. HUD contextual e marcadores no preview. Validação geométrica e testes de alcance/identidade adicionados. Layout v15 e protocolo 22 preservados; sem mutação de perfil no clique, sem economia paralela. V12 PR16 integrado à main, CI 48807586062 aprovado. V13 CI e teste real pendentes; balcões venda/mochila/recibos usam a mesma tela existente; lojas de cartas continuam exigindo Curador. Treinamento/tutorial, interfaces específicas por serviço, inspeção visual de alcance, save e multiplayer continuam pendentes.

## V12 — Visual Overhaul (segunda entrega)

2026-12-11 — V12 Visual Overhaul (segunda entrega, layout v15): duas estruturas móveis completas do reator e duas engrenagens com dentes/raios/eixos em modelos ItemDisplay locais, rotação rígida, uma armação fixa preservada, opção de congelar animação sem ocultar rotores. Migração limpa as antigas duas argolas e engrenagens antes de reconstruir. Empunhadura CROSSBOW_HOLD em terceira pessoa para Plasma, Extrator Abissal e Fragmentador Quântico, apenas com mão secundária vazia; feixe visual local do Extrator durante mineração ativa e alvo próximo (sem dano extra). Rochas/musgo/raízes junto às seis cascatas contidas, copas nas jardineiras; água continua canalizada por segurança. Preview incorpora JSON real dos oito portais e quatro rotores, renderiza cuboides e atlas animado; cores metálicas, UV e orientação aproximadas, não é o renderer do Minecraft. Primeira entrega passou CI 48801493982. Segunda entrega aguarda CI e inspeção real; alinhamento de mãos em primeira pessoa, água natural livre e fluidez/colisões/migração real ainda pendentes. Preservados IDs, economia, progressão e gatilhos.

## V12 — Visual Overhaul (primeira entrega)

2026-12-11 — V12 Visual Overhaul (primeira entrega, layout v14): 22 vitrines em ordem de Marselha com as artes reais do catálogo, nomes/raridades e identidade de entidade por geração (42 âncoras). Cores derivadas do catálogo. Oito portais com campo curvo em profundidade e bordas sólidas temáticas, preservados gatilhos e folhas animadas. Seis silhuetas NPC com acessórios distintos, sons vanilla específicos por distrito. Preview inclui galeria das 22 artes originais; a vista 3D dos portais ainda aproxima os novos volumes. Sem alteração na economia, IDs ou protocolo. Migração v13 reconstrói geometria para atualizar cores e entidades; backup e teste real necessários. Rotação integral dos anéis/engrenagens, empunhadura duas mãos e refinamento natural de água/vegetação ainda pendentes. CI pendente.

## V11 — Technical Foundation

2026-12-11 — Nexus V11 Technical Foundation (candidato): dimensão HUB com céu aberto, skylight e crepúsculo fixo (layout v13 preservado, sem regeneração obrigatória dos saves v13). Plano de escrita agrupado por chunk, parse completo antes de mutar, evita setBlock quando estado igual e mantém segunda passada de formas, registra tempo/escritas. Geração continua síncrona; distribuição entre ticks e medição real de TPS ficam pendentes para não romper fluxo de viagem e rodadas. NexusMaintenance centraliza migrações, 20 âncoras estáveis (6 NPCs, 6 vitrines, 8 portais), UUID por geração, filtragem de legados ao carregar e reconciliação próxima a jogadores a cada 40 ticks; flags legadas deixam de impedir reparo. Controle de partículas respeita intensidade zero e teto de 20 por ciclo de portais, animações locais opcionais no clientconfig, histerese de distância 56/72, menu de atalhos em duas colunas. CoreTest cobre migrações 0/10/11/12, versão atual, identidades e orçamento; não substitui testes com chunks reais, saves, cliente ou multiplayer. Backup antes de atualizar mundos; nenhuma mudança de moedas, perfis, decks ou protocolos. CI pendente.

## Nexus Reborn V8–V10 — Evolução, ambientação e arquitetura viva

2026-12-11 — Nexus Reborn V8–V10 (candidato, layout v13): Santuário da Evolução reconstruído com árvore cristalina, cinco altares dos caminhos reais (Extração, Utilidade, Poder, Economia, Tecnologia), leitura individual de nós e abertura da tela autoritativa existente por interação; atalho EVOLUTION anexado sem renumerar os cinco anteriores. Ambientação com seis cascatas canalizadas de água contida sob o piso, iluminação de pontes, jardineiras, partículas de água e de evolução. Arquitetura viva: dois anéis energéticos móveis sobre o reator estático, dentes luminosos orbitando as duas engrenagens fixas da oficina, pistão decorativo e cristais orbitais da árvore. 92 displays locais não persistentes com limite de distância; NexusMotion contém trajetórias puras exportadas no HTML para animação WebGL e esquema Canvas sem WebGL. Não equivale a shaders, rotação integral das estruturas de blocos ou playtest. Migração v11/v12 limpa a árvore provisória, sem alterar dados de progressão; testes geométricos dos cinco altares, seis atalhos, cascatas e trajetórias acrescentados. CI, teste de cliente, save real e multiplayer pendentes.

## Nexus — Portais animados e prévia web

2026-12-11 — Portais animados: oito folhas 256×2048 (8 quadros de 256×256), .mcmeta com 3 ticks por quadro e interpolação; gerador reproduzível. HTML CI incorpora PNGs reais e coordenadas de MineLayout, galeria Canvas 2D sem WebGL, seleção de oito portais, pausa e câmera individual 3D. WebGL mostra campo oval animado; Canvas frontal usa blocos reais e partículas aproximadas de MineEvents. Não emula renderizador Minecraft, iluminação ou colisões. Validação Java das dimensões e metadados e checagem de sintaxe JS; teste visual no cliente pendente. Sem alterações nos IDs, gatilhos ou layout.

## Nexus Reborn V5–V7 — distritos e portais

2026-12-11 — Nexus Reborn V5–V7 (candidato): Oficina Arcana, Mercado do Fluxo e Galeria Dimensional passam a módulos dedicados no gerador real (layout v12). Oficina preserva seis suportes de item frame e Engenheiro, inclui fornalhas, tubulações, tanques, chaminés, engrenagens e guindaste estáticos. Mercado preserva Mercador e descobertas, com seis barracas e pavilhão aberto. Galeria preserva as 40 posições de gatilho e os IDs das minas; substitui a projeção retangular pixelada por oito modelos com abertura oval segmentada, textura de gradiente de 256×256 e partículas orbitais com orçamento limitado. Molduras temáticas são blocos reais, energia é ItemDisplay sem colisão; preview estrutural não renderiza entidades. Migração v11 remove os três edifícios provisórios antes de reconstruir; main mantida até validação. CI e teste de cliente/save ainda pendentes; modelos não são shaders ou portais com visão real da outra dimensão.

## Nexus Reborn V4 — integração candidata

2026-12-11 — Nexus Reborn V4: integração em branch de validação. Importados os módulos Java exatos da V4 (fundações, 10 pontes, reator de 42 blocos, Santuário dos 22 Arcanos e distritos provisórios), adaptados ao pacote core. HubLayout v11 (257×257) passa a gerar a mesma geometria usada no preview/servidor desta branch. IDs de papéis, setores, minas, cartas e recompensas preservados. Atualizadas coordenadas dos seis NPCs, cinco atalhos, oito gatilhos e projeções dos portais, seis suportes de equipamentos, parede interativa de três escolhas e quatro segredos com os mesmos índices de resgate. Limpeza do volume legado somente durante migração da dimensão HUB; login em posição obstruída retorna ao spawn. CoreTest valida o novo layout e os serviços; exportador CI reutiliza HubLayout. PR em validação: compilação/CI, teste de save com backup, cliente, multiplayer, projeções, iluminação/sky e desempenho pendentes; não ativar na main antes da validação. Geometria e colisões reais não equivalem a teste manual.

## Nexus Reborn — visualizador estrutural

Nexus Reborn — fase 1, visualizador estrutural (2026-12-10). O exportador `tools/NexusPreview.java` usa diretamente `HubLayout.build(Sink)` e resolve a última escrita de cada coordenada, descartando ar. `tools/preview_nexus.sh` gera `build/nexus-preview/index.html` autocontido, com WebGL, planta superior, corte por altura, órbita, zoom e marcadores de spawn/NPCs/portais. CI publica `nexus-preview`. Testa geração determinística, limites e piso dos pontos de serviço. Não altera mundo, versão de layout, coordenadas de serviços ou protocolo. Blocos são cubos de cor aproximada, sem modelos/entidades/texturas, regras físicas ou iluminação real. Validação visual no navegador e cliente Minecraft pendente; nova arquitetura de ilhas ainda não iniciada.

## Arcana Luz e Sombra — etapa 4

Etapa 4 (candidato, 2026-12-10): animação de revelação por pacote dedicado, giro da arte e inversão em Sombra, aura Cósmica e feedback sonoro. Sombra permanece pendente se rodada terminar antes de 30s; purificação não cósmica resolve. Limites de venda 24x e mochila 3x por cartas nas novas rodadas, recibos já congelados inalterados; chances máximas de eco 50%, transmutação 25% e detonação 35%. Mago e Imperador têm passivas distintas adicionais. ArcanaSim modela 10 mil aquisições e coleta fixa; não substitui playtest ou simulação integral. Protocolo 22. CI das etapas 1–2 aprovado; etapas 3–4 pendentes. Referência: https://tarotfarm.com.br/arcanos-maiores-tarot/ e https://tarotfarm.com.br/significados-das-78-cartas-do-tarot/.

## Arcana Luz e Sombra — etapa 3

Etapa 3 (candidato, 2026-12-10): 11 poderes ativos distintos para Épica–Cósmica, 11 passivas sem ativação, alternância Shift+B com recargas independentes, bênçãos temporárias e coleta limitada pela mochila. Feedback de revelação com partículas/som e HUD. Multiplicadores de venda legados preservados. Protocolo 21; validação CI, cliente, multiplayer e economia pendentes.

## Arcana Luz e Sombra — etapa 2

Arcana Luz e Sombra — etapa 2 (candidato, 2026-12-10). TarotFarm é referência simbólica, não mecânica de obtenção. Mantidos pacotes e compras existentes. Compra ou escolha validada sorteia 97% Luz/3% Sombra no servidor; sombra pendente por ID persistida no álbum, FIFO uma por rodada, mesmo sem equipar, sem rerrolar ao trocar presets. A sombra bloqueia o bônus da carta nessa rodada (exceto poder Cósmico) e aplica penalidade por 30s. Enforcado usa a manifestação já decidida, sem novo sorteio; Roda alterna velocidade e coleta a cada 30s. Protocolo 20. Implementação inicial das 22 sombras; passivas em Luz restantes e habilidades especiais adicionais precisam revisão de balanceamento, tradução e testes. Fonte simbólica: https://tarotfarm.com.br/arcanos-maiores-tarot/ e https://tarotfarm.com.br/significados-das-78-cartas-do-tarot/. CI da etapa 1 aprovado (48626066301); etapa 2 ainda não validada.

# Arquitetura

| Pacote | Responsabilidade |
|---|---|
| `core` | Mapas do HUB e das minas, economia e regras puras de rodadas. Testes em `tools/CoreTest.java`. |
| `hub`, `entity` | Geração e persistência do HUB, NPCs, viagens e troca de modo de jogo. |
| `mine`, `item` | Câmaras privadas, regeneração, configuração, coleta virtual e Picareta de Serviço. |
| `player` | Perfil imutável e persistência atômica em `playerdata/mineflux/<uuid>.dat`. |
| `registry`, `net`, `client` | Registros NeoForge, protocolo 19, HUD, menus e teclas. |

O servidor valida entrada, propriedade da câmara, posição, prazo e capacidade. Os drops do poço atualizam a mochila no perfil. O inventário comum fica fora da transação. A venda verifica o ID do recibo e grava o crédito e a baixa juntos. A câmara é um slot temporário na dimensão `mineflux:mines`; o poço é preparado novamente ao alocar um slot. Depois de um reinício, o login fecha uma rodada interrompida sem reatribuir o poço antigo.

Perfis antigos são carregados pelo attachment `mineflux:profile` como base para a migração. O arquivo por jogador passa a ser a fonte de dados após a primeira gravação. Faça backup do mundo inteiro, incluindo o subdiretório `playerdata/mineflux`. Preserve a ordem de `Role`, `Sector` e `Mine` por compatibilidade de rede e saves. Edite os assets gerados em `tools/gen_assets.py`.

## Equipamentos

`Gear` define o catálogo e as curvas por nível. `GearLoadout` mantém os níveis por ID textual e a seleção. O servidor valida saldo, proximidade da Engenheira, requisitos e nível esperado. Compra, evolução e débito são gravados no mesmo perfil. Saves da v0.3.0 começam com catálogo vazio e mantêm o progresso da mochila.

`Arsenal` guarda projetos de módulos globais e encaixes por ferramenta (`HEAD`, `CORE`, `SOCKET`). A compra do projeto é única; a instalação é validada pelo servidor e pode ser reutilizada entre ferramentas possuídas. O `MiningAttributes` imutável captura os módulos na entrada junto do deck. O bônus de venda compõe o multiplicador de equipamento da rodada, permanecendo no recibo; perfil legado decodifica com projetos/encaixes vazios.

`MineManager` fixa a ferramenta e o nível na entrada e empresta um item vinculado ao UUID da rodada. `EvolvingTool` monta os atributos de velocidade no componente de ferramenta do NeoForge/Minecraft. Fortuna usa o encantamento vanilla. `GearMining` calcula candidatos de área ou cadeia, verifica geometria e paleta do poço e encaminha cada quebra ao mesmo GameMode utilizado no centro. As quebras adicionais passam por `MineEvents` e não disparam outra expansão. `MiningRound.collect` aplica o limite da mochila mesmo para recursos adicionais.

Desde a v0.14, cada `Chamber` possui `MineDynamics` temporário, sem persistência no perfil. O ID da rodada determina o setor inicial; regenerar o poço preserva relógio e setor. `MineEvents` aplica os fatores de quebra somente a alvos mineráveis dessa câmara, e `MineState` sincroniza fase, setor e tempo restante para o HUD. As regras só são ativas em Cristal e Magma.

Na v0.4.0, o protocolo 4 adicionou a oficina e sincroniza a identidade da ferramenta no recibo. Os fatores de venda passam por `Economy.totalMultiplier`, inclusive a combinação de mochila e ferramenta. Desde M5, o sistema pode resolver um novo fator de cartas na entrada e congelá-lo com os outros, sem consultar a coleção no momento da venda. O produto de 2×, 2× e 3× é 12×.

`tools/gen_gear.py` contém a arte e a geração da geometria de cada ferramenta. O catálogo visual em `docs/preview_equipamentos.png` mostra a geometria em dois ângulos.

## Fontes da v0.4.1

Os seis arquivos em `models/blockbench/` incluem os cubos, seus pivôs, UVs por face e as texturas incorporadas. Os JSON Java em `models/item` usam UVs normalizados a 16. O atlas-base tem 64×64 pixels. O segundo atlas contém quatro quadros de 64×64 em faixa vertical com metadados do Minecraft. A propriedade visual de cliente `mineflux:rotor` alterna quatro poses das lâminas da Broca de Plasma.

## Flux Cards

FluxCard define raridade, peso e curva de evolução. CardAlbum é um valor imutável do perfil e inclui três presets opcionais de `FluxBuilds`; perfis antigos recebem três slots vazios. O Curador valida localização, saldo, cópias livres e revisões. Aplicar preset verifica ferramenta liberada, cartas possuídas e capacidade do deck, sem fazer compras. Coleção e débito são gravados na mesma operação. Na entrada, Chamber retém o deck e MiningRound persiste os fatores de venda. `Economy.totalMultiplier` compõe os fatores sem teto artificial abaixo de `Double.MAX_VALUE`; o pagamento final satura no limite de `long`. Recibos antigos usam fator de cartas 1. As expansões espaciais compartilham o conjunto de posições e a proteção contra recursão da mineração de equipamento.

A chance combinada de um efeito aleatório é 1 − 1/produto dos fatores. Capacidade máxima de 100.000 recursos, raio planar máximo de 3, cadeia de até 32 blocos e atração de até 8 minérios por quebra inicial. O núcleo instável usa quebras individuais autorizadas pelo servidor.


O Sacrifício Cósmico mantém estado transitório em ActivePowers por câmara, estende a rodada uma única vez na Luz e aplica rendimento antes da capacidade. O estado não é restaurado após desconexão, que encerra a rodada. Tarot Farm ainda pendente.
