## 0.55.1 — aceite concluído e publicada

**0.55.1 — painel /mf + TESTES (publicada):** menu das oito operações e seis ferramentas administrativas, preservando comandos escritos e permissões originais; roteiro de 80 cenários (31 poses fixas e 49 manuais), autorização no servidor, nonce de confirmação e correlação de solicitações. Protocolo 42; atualizar cliente e servidor juntos. [Guia e critérios](docs/QA_MF_0551.md). CI histórica e migração direta da release oficial 0.55.0 aprovadas. [Release normal 0.55.1](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.55.1), commit `1d2ca5a8d9ed93bb4997da77f9715ba7fe0226d9`; [CI cumulativa 51798034292](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51798034292) (62 etapas e 10 no job direto 0.48.1), [publicação 51806387496](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51806387496). JAR 10.423.553 bytes, SHA-256 `dea6a91a725ecea65a563d792c194a8a7d6332033af6521881234f35d3cc8c7e`, idêntico ao artefato da CI; 1.783 entradas ZIP íntegras. Cliente gráfico, FPS, duas pessoas reais e launcher Windows permanecem pendentes.

Gates cumulativos aprovados e publicação conferida. Não mudar o Nexus nesta release. Preservar regressões de segurança e persistência, inclusive o /mf.

## Próximo gate: reconstrução do mapa, separada da release

As oito minas e os gates cumulativos de staging/histórico passaram na CI dedicada isolada 51821009866. Preservar esses testes como regressões. Próximos gates: A fixture de manutenção/congelamento passou em 16 JVMs (run 51828201422), com pares passivos e relógio tipado. Implementar e revisar o mecanismo real desativado por padrão, admissão/drenagem e revalidação final; provar ativação segura separadamente. As sondas nativas posteriores foram reprovadas: comparação de origem Anvil e residência ([51833268955](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51833268955)) e alinhamento do aquecimento de seis JVMs/12 janelas ([51828209736](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51828209736)). Reexecuções isoladas [51842774850](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51842774850) e [51842555692](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51842555692) exigem prova exata de residência, relógios, estrutura MCA e sequência de preparação; não reduzir controles. Coleta dedicada [51842555692](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51842555692) completa e revisada, sem aceite de desempenho global. Não repetir a campanha de coleta sem mudança relevante; preservar os dados e avaliar só após controles independentes de segurança. Manutenção integral ainda HOLD por divergências do Nexus antigo; diagnóstico focal [51856042850](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51856042850) corrige falha de acesso HTTP anterior, não relaxa preservação nem substitui as 40 JVMs. O diagnóstico focal reproduziu alterações no controle passivo e diferenças de fila antes do armamento ([51856042850](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51856042850)). Não repetir a matriz às cegas. Prototipar arquivo legado fechado com inventário e hashes estritos antes/depois em cópias sintéticas; não substituir os controles reais de admissão, escritores e reabertura por esse teste. [Cópia fria 51863296583](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51863296583) e [diário externo 51869846547](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51869846547) aprovados apenas como primitivas sintéticas Linux; restaurar o próprio diário ainda reverte o estado. Próximo gate nativo: [checklist pré-abertura](https://github.com/Kaihub12/Mineflux-V.0/blob/793475142a0c5ae224b0849ad8118e948204d4c2/docs/QA_NEXUS_NO_LEGACY_OPEN.md), boot e REOPEN em mundo descartável com stems v2 apenas, tipo comum preservado, sem carregar legado nem admitir jogadores. Separadamente: exportador offline, autoridade externa independente e validação pré-login dos dados do dono, membros da dupla e retornos. Não ativar até integridade, aprovação visual e integrações de serviços, rotas e persistência. Preservar saves legados. A direção visual agora proposta é Limiar da Vida, inspirada na atmosfera de Hades, com árvore-mundo Yggdrasil em madeira e minerais e circulação mágica sugerida. Somente conceito 3D, avaliação visual pendente; não é geometria integrada nem movimento testado.

## Gate 0.55.0 — Estalo + Ascensão Suprema (concluído e publicado)

**Gates adicionais da entrega conjunta:** migração direta 0.53→0.55, checkpoint interno 0.54→0.55 e salto real 0.48.1→0.55 em três JVMs NeoForge descartáveis. O último roda em job paralelo no mesmo workflow build, sem `continue-on-error`; a publicação exige sucesso de todos os jobs. Os oráculos semânticos dos recibos são gravados pelas versões históricas antes da atualização (saldo, ID, valor, recursos e progressão), com venda única e reabertura comparadas. Não substituem login, launcher, gráficos ou multiplayer humano. [0.48.1](docs/QA_STABLE_0481_055.md) · [0.54](docs/QA_DIRECT_054_055.md).

Base 0.54 interna exata preservada, pins 0.53/0.54, compilação, migrações e JAR sem mídia verificados. [Release normal 0.55.0](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.55.0), commit `2fc9cb1df19e157e7c2b22434d6eaf9506ba3b29`; [CI cumulativa main 51730223541](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51730223541) (56 etapas no job principal, job de migração direta 0.48.1 e regressões aprovados), [publicação 51740424603](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51740424603). JAR de 10.338.080 bytes, SHA-256 `1a4efcb256248818e56605b384bd496dc64788a59e9c4aa131e16840b57cb010`, CRC, versão e manifesto verificados; idêntico byte a byte ao artefato da CI. Protocolo 41. Cliente gráfico, FPS, duas pessoas reais e launcher Windows ainda não validados. [Critérios](docs/ASCENSAO_055_INTEGRACAO.md). Menu /mf + TESTES em frente independente.

## Onda 0.54 — Estalo

Checkpoint interno 0.54 verificado: commit `c7d00d94da22a7b35e10d2b362019dc84d0c7e47`, tag `qa/mineflux-0.54.0-verified`, CI da branch exata [51651314998](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51651314998) (todas as etapas aprovadas), gate de tag 51665254317. JAR 10.176.978 bytes, 1.681 entradas ZIP únicas, CRC/manifesto/versão conferidos e SHA-256 `ba2a243af49913d51eb384b8a86108564c7bd1be95f6dae55beb2de10c882037`. Sem release pública 0.54; sua entrega foi incluída na release normal 0.55.0 após CI integral. Cliente gráfico, FPS, duas pessoas reais e launcher Windows permanecem pendentes. Estalo e Ascensão publicados juntos na 0.55.0 após CI candidata e main; projeção local opcional independente. [Contrato](docs/ESTALO_054.md).

## Gate 0.53 — Prova Infinita (concluído e publicado)

Consolidar contratos dos três desafios e seis agentes; revisar autorização de entrada, retorno após reinício, proteção de dimensão, persistência, 12 especializações, nenhum crédito duplicado, migração 0.52→0.53 e Prova clássica intocada. CI e JAR verificados para `a87b1b884adf0bd759a5e8d1db161b49d39d87e1`; [release normal](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.53.0). Teste gráfico e humano permanecem pendentes. [Critérios](docs/PROVA_INFINITA_053.md). 0.54 interna validada; Estalo e Ascensão lançados na 0.55 após aprovação dos gates cumulativos.

## Gate 0.52.0 — Guardiões (CI concluída)

Após publicar 0.51, revisar os seis encontros, executar matriz pura, poses/atlas, protocolo/medalhas NBT, fixture dedicada com entidade real, 12 rotas, autorizações, encerramento, persistência, migração 0.51→0.52 e regressões anteriores. Manter fingerprint e proteção do Santuário. CI integral PR/main concluída e JAR oficial verificado; manter todos esses gates como regressões. Candidata enquanto cliente/humanos não validados. 0.53 poderá usar medalhas sem remover a Prova atual. [Contrato](docs/GUARDIOES_052.md).

## Gate 0.51.0 — Santuário (CI concluída)

A integração com 0.50 passou pela CI final e o JAR 0.51 publicado foi conferido. Próxima entrega: 0.52 Guardiões, seguida de 0.53 Prova Infinita. Preservar as verificações da 0.51 como regressões. Exigir suite cumulativa, Gradle/JAR e CompoundTag, quatro sinergias e seis técnicas, world runtime (10 inicializações e 26 raycasts), prova/token/12 variantes testadas no servidor, migrações e NPC. Nenhum usuário precisa rodar comandos para que a bancada automatizada seja validada. Testes gráficos e multiplayer humano permanecem explicitamente pendentes. 0.50 e 0.51 publicadas como candidatas.

## Gate atual — 0.50.0 Sinergias

Validar PR isolada sobre 0.49 integrada. Exigir suite cumulativa, Gradle/JAR exato, servidor NeoForge dedicado para seis técnicas e quatro sinergias, isolamento dos participantes sintéticos, migrações e recuperação de saves e NPC. Não integrar 0.50 antes do JAR oficial 0.49 publicado e da CI própria aprovada. Publicar candidata separada, não sobrescrever 0.49; manter protocolo 36 e validações de cliente humano pendentes. [Contratos](docs/SINERGIAS_050.md).

## Gate atual — entrega conjunta 0.49.0 (R1/R2)

Consolidar a nova planta do Nexus e oito galerias, exercícios sintéticos e reais da Manopla, Gradle/JAR, protocolo 35 e migração segura de saves. Ver [contratos](docs/ENTREGA_CONJUNTA_049.md). A 0.48.1 foi publicada após CI completa; não confundir com aprovação gráfica. Próxima onda em protótipos externos: 0.50 um agente, Santuário quatro.

## Histórico — gate da onda 0.48.1 P0–P3

Executar e conferir as regressões da candidata integrada conforme [REVISAO_PENDENCIAS.md](docs/REVISAO_PENDENCIAS.md). Validação real de cliente, duas contas e launcher continua exigida. Após CI obrigatória integral, publicar somente a candidata 0.48.1; os aceites em jogo real continuam pendentes.

## Prioridade — corrigir e validar Operação Diagnóstico Total

P0: proteger v1–28 e região preexistente sem metadado, preservar alterações, contas e retorno externo antes de build/reconciliação; implementar migração histórica verificável posteriormente. P1: normalizar talento rank zero sem efeitos ou reembolso, recuperação explícita de mochila cheia abaixo do piso sem encerramento/bônus. Revisão cruzada, testes reais isolados e CI cumulativa, JAR da mesma revisão. Não integrar alterações amplas da planta antes da avaliação. Teste gráfico e duas contas reais ainda pendentes; não avançar para 0.49 com bloqueadores. [Relatório](docs/DIAGNOSTICO_TOTAL.md).

Estado desta revisão: a base `b04d70c73cb10f338b4de0a034fe284f78d6619a` é a referência do patch; T-01 não se reproduziu e não há mudança nova na contagem de ranks. Próximas ações: validação NeoForge real em cópia de mundo, migração v29–38 com sentinelas, teste com duas contas e aceite gráfico 720p/movimento reduzido.

Continuação aplicada: teste de descoberta deliberada, separação do NPC da Evolução, independência do resgate em relação à Manopla e limpeza de transações antigas estão no código e são cobertas pela suíte Java pura. Ainda falta validar em servidor/cliente real.

## 0.48.0 · Validar correções da partida

Conferir jogador de nível inicial, zero Joias dentro/fora das minas, dono/observador e a primeira aquisição real. Conferir visual da praça e Doca do Mercado, nicho norte da Ferro, prensas, régua de mochila e percurso, de várias posições. Testar compatibilidade de save e regressões. Preparar auditoria geral das duas etapas de cada uma das oito minas e Nexus, sem alterar o save do responsável.

## 0.48.0 · Atualizador — validar antes do push

Conferir: ausência de download antes de consentimento, recusa, API indisponível, hash faltante/adulterado, versão antiga, instalação ambígua, download incompleto, sequência de substituição e backup/rollback em cópia, compatibilidade com Minecraft 1.21.1 e NeoForge 21.1, launcher Prism reconhecido e fallback manual. Executar suite/Gradle/JAR e CI. Nunca fingir uma reinicialização em ambiente sem cliente gráfico.

## 0.48.0 · Renascimento da Manopla — validar a candidata R5

Rever o vídeo R5 com Manopla original, identidade cinematográfica e efeitos das Joias em contexto espacial; estúdio não é captura do jogo; aguardar aprovação do responsável. Revisar o diff e as seis frentes; executar a suíte completa, validar traduções/modelos/JAR e CI com migração em cópia de save. Conferir J, X, estágio 0/1/3/6, cada joia, preparação/recarga/Estalo, mão ocupada, lateralidade, 720p e movimento reduzido em duas contas. Não promover a estável se houver P0/P1 ou critério obrigatório pendente. Consulte [Legado do Infinito](docs/LEGADO_DO_INFINITO.md). Somente após a integração validada, avançar à 0.49.0; não apagar os roteiros anteriores.

## 0.47.0 · Dupla privada e administração

Seguir o roteiro de [convites e comandos](docs/CONVITES.md), incluindo remetente desconectado, limite da mochila e persistência após reconectar.

## 0.46.0 · Fundição

Executar o roteiro de [Fundição](docs/FUNDICAO.md) com dois clientes. Conferir a regeneração, a venda independente e o retorno solo após desconexão. Registrar FPS com e sem movimento.

## 0.45.0 · Primeiro pulso

Testar uma conta nova em Ferro até a primeira venda. Conferir falha e nova tentativa, marca no chão, mochila cheia e Veia em estabilização. Validar a passagem do nível 40 ao 41 e o HUD em Mesa3D.

## 0.44.0 · Ressonância

Testar a [Ressonância](docs/RESSONANCIA.md) em paredes, teto e piso com duas contas. Checar uma coleta após expansão passiva, troca de ferramenta, mochila cheia, gasto de combo, latência, movimento reduzido e Mesa3D.

## 0.43.0 · Impacto da manopla

Testar o disparo em paredes, chão e teto, com latência, resistência e mochila quase cheia. Conferir canhotos, partículas mínimas, troca de ferramenta e saída durante a carga.

## 0.42.0 · Gestos

Testar no NeoForge com as duas mãos dominantes, com e sem movimento do Nexus. Conferir a transição entre a luva e as ferramentas de duas mãos e o desempenho durante a Dominação Mental.

## 0.41.0 · Dominação Mental

Conferir com duas contas o raio de cinco blocos, alvo esgotado, recarga, troca de ferramenta, cancelamento e Estalo. Medir a sincronização dos golpes com latência.

## 0.40.0 · Ascensão Infinita

Validar duas contas e Mesa3D, visual em primeira pessoa, controles remapeados, recarga ao reconectar, morte e limite de mochila. Medir gravações por onda e conferir a CI antes da integração.

## 0.39.0 · Aurora

Validar as duas mãos e o inventário a 16 e 32 pixels. Medir custo da broca e das poses no Mesa3D. Testar manhã em mundo reaberto, multiplayer, reconexão e brilho das minas. Conferir CI antes de integrar.

## 0.38.0 · Estratos

Antes de integrar, conferir CI, identidade do JAR e migração em cópia. Medir a primeira viagem com dois clientes e comparar o tempo em Magma com o ensaio sem mira dirigida. [Escopo e testes](docs/ESTRATOS.md).

## 0.37.0 · Ritmo da Mineração

Verificar CI e identidade do JAR antes da integração. Em cópia do mundo, testar Fratura I antiga, 99 e 100 coletas manuais por ferramenta, módulo guardado e conjuntos do Mestre das Cartas. Conferir Ritmo após promoção e reforço de Magma, venda, reconexão e troca de idioma. Repetir com dois clientes, escalas de interface diferentes e poços simultâneos. [Roteiro e resultados esperados](docs/RITMO_DA_MINERACAO.md).

## 0.36.0-living.3 · Raízes Vivas

Entre em um mundo de teste, siga a ponte da praça, aproxime-se da árvore a pé e observe o cubo e as raízes. Saia e volte; repetir em movimento reduzido confirma que o cenário permanece legível sem animação. Use cópia de save para verificar a atualização.

## 0.36.0-living.2 · Nexus Vivo (19/12/2026)

Em um mundo descartável, confirme que o Mestre das Cartas abre o Álbum, que o pedestal sorteia cartas, e que os mesmos nomes aparecem no Guia e no HUD. Repita em inglês. Não há migração de layout entre as duas candidatas.

## Próxima tarefa · aceitar 0.36.0-living.1 (19/12/2026)

Abra primeiro um mundo de teste. Do spawn, localize a Árvore da Vida e a Fenda na mesma câmera depois de reduzir a distância. Vá ao Curador, use os pedestais, encontre Ferro e volte à Doca sem usar dica de navegação. Confira o painel e placas com movimento mínimo. Repita numa cópia migrada do Garden 2 e com um segundo cliente, um em cada idioma. Siga [o roteiro](docs/LIVING_NEXUS_QA.md) e registre screenshot ou log se algo falhar.

## 0.35.0-garden.2 · Nexus florido (19/12/2026)

Candidata local sobre a 0.35.0. Layout 36, jardins, circulação e estações físicas. Próximas entregas em ordem de prioridade — validar migração e multiplayer, medir desempenho, testar serviços sem textos e completar interiores, sinalização, santuário e minas. Consulte a [auditoria por área e o roteiro de testes](docs/NEXUS_FLORIDO.md). Use uma cópia do save. A versão 0.35.0-garden.1 foi um protótipo visual substituído por esta candidata.

## Próxima tarefa ativa — aceitar Interface em Foco (2026-12-19)

Use [o roteiro](docs/INTERFACE_035_QA.md) no cliente, em mundo descartável. Comece com Minecraft em inglês e MineFlux sem preferência: veja PT-BR no mod, alterne pelo M, feche e reabra. Vá do Nexus à Ferro e retorne à Doca em 720p com mais de uma escala de GUI, F1, placar e atalhos remapeados. Em servidor de teste, repita com dois clientes usando idiomas diferentes.

## Próxima tarefa ativa — aceitar Pulso da Ferro (2026-12-19)

Siga [o roteiro](docs/PULSO_DA_FERRO_034_QA.md): primeira coleta, saída física com Veia, revelação normal e pulada, venda única, atalho, prazo e movimento reduzido. Faça primeiro em mundo novo, depois numa cópia.

## Próxima tarefa ativa — aceitar Expedição do Nexus (2026-12-19)

Em uma instância NeoForge de teste, siga [o roteiro único](docs/EXPEDICAO_NEXUS_033_QA.md). Compare equipar uma carta com apenas coletá-la; consulte Normal e Amostra sem iniciar por engano; faça uma Ferro, retorne pela saída física, venda uma vez, compare opções e volte para um portal. Em segunda passagem, diminua a janela, remapeie os atalhos e anote o primeiro ponto em que o foco, as placas ou a indicação do Guia não ajudem. Não teste primeiro no save original.

## Próxima tarefa ativa — Briefing da Mina (2026-12-19)

Use [o roteiro de Briefing](docs/BRIEFING_032_QA.md) em mundo descartável. Abra a prévia no Operador e saia sem iniciar. Faça uma Ferro padrão, outra com Amostra e, se a Veia surgir, compare a saída física com o atalho. Quando os dois estados coexistirem, verifique se as dicas e o recibo mostram cada resultado separadamente. Teste a janela reduzida e teclas remapeadas.

## Próxima tarefa ativa — Cartas em Campo (2026-12-19)

Siga [o roteiro de Arcanos](docs/ARCANOS_031_QA.md) em mundo de teste. Compare coletar uma carta e realmente equipar a cópia. Antes de minerar, confira a prévia contra o deck atual, com e sem efeito que dependa da mina ou de uma condição. Na rodada, compare o atalho remapeado, a troca sem custo e a ativação com energia. Venda e confira o fator registrado, sem atribuir à carta uma parte do valor que o recibo não mediu.

## Próxima tarefa ativa — Retome a Expedição (2026-12-19)

Teste [a retomada](docs/RETOMADA_030_QA.md) sem minimapa em mundo descartável. Saia do servidor no meio de Ferro com minério coletado, volte e confirme a chegada ao Nexus sem recibo forçado; use R para revisar e Doca para vender uma vez. Na Galeria, descubra o que falta para a meta sem perder a mina selecionada. Repita com recibo vendido e com mundo recém-criado. Abra a Oficina, o Guia e o Planejador em situações de atualização para conferir que a retomada não toma o foco.

## Próxima tarefa ativa — Sessão sem aperto (2026-12-19)

Em um mundo novo, siga [a primeira sessão completa](docs/SESSAO_029_QA.md) com Tab, Shift+Tab, Enter e Esc. Passe por Ferro, Doca, Oficina e Galeria; compare a saída física com o atalho usando uma Veia. Diminua o tamanho da janela com Guia, recibo, Oficina e Planejador abertos. Confirme o foco seguro quando mudar preço, estado da rodada ou mina. Faça uma segunda passagem com placar lateral e uma terceira em uma cópia de mundo anterior. Anote a primeira ação que exigiu o mouse ou saiu da tela.

## Próxima tarefa ativa — Da Doca à Próxima Mina (2026-12-19)

Pise num portal com venda pendente; confira que o recibo não reabre continuamente. Venda na Doca, abra o Guia, marque a Galeria e chegue à faixa de aproximação da próxima mina. Compare textos quando faltarem FC, nível, ambos ou nenhum. Desbloqueie pelo Operador, confira o saldo e entre pela passagem ou pelo botão separado. Volte com a mina já aberta: não deve pagar de novo. Repita com um recibo de outra mina e com os custos definidos pelo servidor.

## Próxima tarefa ativa — Escolhas da Oficina (2026-12-19)

Em mundo novo, venda a primeira coleta e compare o ganho de espaço da mochila com o custo. Sem gastar, marque a Oficina no Guia, compare o que está equipado com uma alternativa e cancele. No Curador, compare um Arcano e uma build; cancele e confirme o mesmo saldo e equipamento. Aplique uma opção válida, entre em nova rodada e compare o efeito observado. Repita com build antiga em uma cópia e confira a leitura das telas com mouse, teclado e escala de interface pequena.

## Próxima tarefa ativa — Rota de Extração (2026-12-18)

No Ferro, entre sem contrato, minere até sobrar pouco espaço e compare o HUD ao chegar perto do prazo. Depois faça uma Veia e uma Amostra em rodadas separadas; compare a saída física e o atalho, sem confundir o valor da coleta com o bônus da Veia ou o selo da Amostra. Veja se as instruções continuam legíveis com escala pequena, sem depender de cor. Só depois leve uma cópia de mundo anterior.

## Próxima tarefa ativa — validar a primeira expedição (2026-12-18)

Em mundo novo, abra o Guia sem digitar comandos. Encontre Ferro, complete uma rodada e retorne à doca; confira o recibo antes e depois de vender. Repita com a Veia e compare saída física e atalho. No Pavilhão, confira indicação e estado de cada pedestal em uma primeira visita e após reabrir uma escolha pendente. Teste com teclado, escala de interface pequena e uma cópia de mundo antigo.

## Próxima tarefa ativa — aceitar a nova planta do Nexus (2026-12-18)

No cliente, use um mundo novo e depois uma cópia de mundo anterior. Ao chegar, tente encontrar o Curador e os três pedestais sem mapa ou guia. Abra o álbum, visite os expositores, faça uma rodada na Ferro e siga o caminho de volta até a doca de venda. Depois confira o minimapa e retorne à Oficina. Registre a bifurcação em que se perdeu, se houver; confira também saldo, desbloqueios, cartas e presets. No mundo antigo, confira mudanças feitas pelo jogador e baús antes de adotar a versão.

## Próxima tarefa ativa — aceitar o Ritmo do Nexus (2026-12-18)

No cliente, compare duas rodadas da Ferro com o mesmo equipamento e uma visita a cada mina final. Registre FC/min efetivo (incluindo retorno/venda), tempo até Cristal, quanto da mochila enche e por que escolheu a rota. Alterne a Cabeça de Varredura e a Lente com dois presets da mesma broca, e confira aviso e saída da Veia e o selo da Amostra. Antes de aceitar uma migração de jogador, faça cópia do save e confirme saldo, nível, portal já aberto, decks e recibo antigo.

## Próxima tarefa ativa — aceitar Rotas de Ferro no cliente (2026-12-18)

Use um mundo novo para testar a primeira sessão e só depois uma cópia de um mundo anterior. Venda uma rodada de Ferro, confira a diferença entre preço de mochila e condições de Cristal, e repita com saldo insuficiente e suficiente. Teste separadamente a Veia Instável e a Amostra Estratificada; a rodada padrão continua disponível. Compare uma extração com tempo sobrando e outra perto do limite. Guarde dois presets da mesma ferramenta com módulos diferentes e confira a aplicação junto ao Curador.

Percorra Terminal, Mercado e Oficina com shaders desligados e renderização de 4 e 8 chunks. Confira se os sinais se leem antes da bifurcação. Procure a peça da Oficina na chegada de Ferro sem passar pelo poço. Reporte o que reconheceu sem olhar o guia. Não use o save original para esse teste.

## Próxima tarefa ativa — aceitar Veios do Nexus no cliente (2026-12-18)

Numa cópia do mundo, percorra as seis estações do Nexus a partir da praça. Olhe as cabeceiras e os cortes abaixo dos pisos. Entre nas oito minas para comparar as seções, depois confira saídas, escadas e visibilidade com shaders desligados. Faça isso com JAR validado e sem alterar seu mundo original. Registre trechos escuros ou enganosos antes de acrescentar mais luz.

## Próxima tarefa ativa — aceitar a 0.20.0 no cliente (2026-12-18)

Em uma cópia do mundo, entre pelo spawn e faça a volta pela ponte sul e pelos dois pontos de observação. Observe o pulso com os perfis mínimo e completo; confira ida/volta e a identificação dos oito portais. Entre nas minas com som Ambiente normal e baixo; use as duas escadas e saída sem mudar a rota original. Não use o mundo principal antes de validar. O mod continua sem launcher próprio.

Na Abissal, conferir a assinatura grave com o volume Ambiente habilitado.

## Próxima tarefa ativa — aceitar a 0.19.0 no cliente (2026-12-18)

Use uma cópia de um mundo v0.18.0 com Minecraft 1.21.1/NeoForge e o JAR da 0.19.0 validado. Veja a Fenda do spawn e de baixo das pinças, passe pelo mercado, oficina, arquivo, arboreto e galeria, e compare Ferro, Cristal e Cósmica com a prévia de escala. Teste as duas escadas, a saída e retorno a partir dos oito portais, com uma distância de renderização normal e baixa. Olhe de perto as zonas de contraste e confirme inventário/progresso. Preserve o original até validar. Não há launcher a instalar, nem comando de jogo obrigatório.

Na candidata corrigida, confira que estrutura e painéis de risco da Fenda aparecem depois da atualização do mundo. Aguarde a CI dos dois saves antes de usar o JAR.

## Próxima tarefa ativa — aceitar o mapa 0.18.0 (2026-12-18)

Abra uma cópia de um mundo do MineFlux em Minecraft 1.21.1/NeoForge com o JAR validado. Confirme primeiro: spawn → praça → oficina/mercado/arquivo/santuário → cada portal → poço/escadas/saída. Compare uma mina inicial e a mina Fluxo com o reator de referência. Verifique iluminação, nomes projetados, itens/âncoras, acessos e NPCs, também em modo de desempenho baixo. Confira saldo, cartas, receitas e ferramentas em save anterior, antes de usar o original. Não use comandos para o fluxo normal. Não retome o launcher cancelado.

## Próxima tarefa ativa — MineFlux sem launcher próprio (2026-12-14)

Confirmar CI completa, validação do JAR e manutenção das execuções padrão cliente/servidor. Testar o menu Desemp. e restauração em uma cópia de mundo no cliente NeoForge. Retomar prioridades de jogabilidade, estabilidade e Nexus v29. As tarefas históricas de launcher, Java isolado e Mesa automático foram canceladas; não executá-las. Não apagar dados locais, instâncias ou mundos antigos. Não integrar antes de validar.

## Histórico — launcher descontinuado e fase inicial de desempenho

Os registros a seguir são históricos. Instruções de launcher e pré-configurador, links e tarefas associados foram descontinuados; o menu Java permanece. Não são instruções atuais nem tarefas pendentes.

### Validação prioritária — overlays Mesa (2026-12-14)

Confirmar CI completa e JAR. Reabrir launcher na máquina com erro bin/dxil.dll; verificar log de overlays ignorados, cópia do Java, teste WGL e renderer no F3. Outros links externos não devem ser liberados. Preservar JDK original, cache Mesa e saves. Não mesclar antes da validação.

### Validação prioritária — JDK com links (2026-12-14)

Confirmar CI completa e JAR. Reabrir launcher na máquina que apresentou JDK contem links ou juncoes. Verificar cache Mesa reaproveitado, cópia do JDK, quantidade de links materializados, Java isolado e WGL; confirmar renderer no F3. Se houver link externo, registrar caminho e selecionar JDK íntegro. Não mesclar antes de CI/JAR.

### Validação prioritária — extrator LZMA (2026-12-14)

Confirmar CI completa e JAR. Reabrir launcher no Windows 10 que apresentou erro de codec; verificar reutilização do pacote Mesa, download único do 7zr, extração seletiva, preparação do JDK e teste WGL, depois F3. Não mesclar antes de CI/JAR.

### Validação prioritária — fluxo Mesa responsivo (2026-12-14)

Testar CI completa e JAR. No Windows 10, verificar que a janela responde durante download e extração, logs de porcentagem, reaproveitamento do arquivo após falha, tar e 7-Zip, ausência de JDK sem perda do cache, GPU nativa sem download e fallback automático. Confirmar llvmpipe no Minecraft e saves preservados. Não mesclar antes de CI/JAR.

### Validação prioritária — Mesa automático (2026-12-14)

Exigir CI completa e JAR antes do merge. Em Windows 10 x64 com JDK21, testar GPU nativa suficiente (sem download), fallback GDI Generic, consentimento, digest da release, extração 7z pelo tar do Windows, cache, rejeição de arquivo alterado, ausência de Sodium em llvmpipe e F3. Confirmar que não há alterações globais ou perda de saves. Manter alternativa manual se API, tar ou dependências falharem.

### Validação prioritária — WGL e Java (2026-12-14)

Confirmar CI completa e JAR. Em Windows, executar Diagnostico e Mesa isolado com DLLs x64 originais, validar JDK21 detectado e contexto llvmpipe. Se falhar, registrar código e stderr; não ignorar requisitos. Validar F3 antes de declarar integração concluída.

### Validação prioritária — correção do launcher Windows (2026-12-14)

Conferir a CI Native launcher tests e build/JAR do commit corrigido antes de merge. Abrir MINEFLUX.cmd no Windows PowerShell 5.1, verificar interface, diagnóstico e seleção Mesa; testar com cópia de mundo e verificar F3. Nenhum resultado real presumido.

### Próxima validação — launcher sem Python (2026-12-14)

Confirmar CI Windows PowerShell 5.1 e build/JAR. Validar em Windows 10 x64 com JDK 21 e conta licenciada: detecção OpenGL nativo, selecionar Mesa original, copiar Java, confirmar llvmpipe no WGL e no F3, verificar Sodium ausente em Mesa, Lithium/FerriteCore, backup e restauração, importação de uma cópia de mundo. Conferir que atalhos não iniciam Python. Testar no i5-2500. Portar depois o modo autenticado de teste da PR #44 e revisar scripts legados sem excluir ferramentas usadas pela CI.

### Próxima validação — teste NeoForge no launcher (2026-12-14)

Confirmar CI completa, tarefa `runPerformanceTest` e JAR antes de integrar. Testar em Windows com JDK 21, conta Microsoft licenciada e GPU compatível: aplicar perfis, autenticar pelo console DevLogin, iniciar cliente, conferir carregamento dos mods e importar cópia de um mundo. Restaurar backup sem tocar saves. Verificar que runClient e Prism continuam intactos. Reproduzir bloqueio OpenGL 1.1; Mesa isolado ainda não automatizado. Não promover a execução de teste como distribuição do jogo.

### Próxima validação — MineFlux Launcher (2026-12-14)

Verificar CI e JAR antes de integrar. Em Windows x64 com Python 3.11/JDK 21 e conta Microsoft licenciada, testar instalação Prism, primeiro login, resolução dos componentes, Java, download dos mods, jogo e importação de cópia de save, reparo e restauração. Confirmar que GDI Generic/OpenGL 1.1 não altera instalação e que GPU compatível inicia jogo. Não testar em save original. Depois preparar distribuição de JAR verificado por release e atualização remota sem sobrescrever saves, e procedimento Mesa isolado verificável. Não substituir driver nem autenticação.

### Próxima validação — MineFlux Performance (2026-12-14)

Exigir CI completa e validação do JAR antes de merge. Testar menu inicial e M em resoluções pequenas; aplicar e restaurar os quatro perfis; verificar configuração persistida, reinício e integridade de saves. No Celeron 4 GB/HD, testar pré-inicialização com driver oficial, heap conservador e mods opcionais; registrar GPU/OpenGL reais, tempo de inicialização e uso de RAM, sem prometer FPS. Validar Mesa apenas em instalação isolada. Retomar as prioridades anteriores após a verificação.

## Nexus v29 · Núcleo vivo (2026-12-14)

Testar no cliente NeoForge 1.21.1 em uma cópia do save. Entrar no HUB e observar dois ciclos da ponte sul e da base do reator. Conferir profundidade atrás dos pilares, recorte no vidro e iluminação noturna. Alternar `nexusMotion` e confirmar a pose fixa. Verificar a CI do commit e manter a integração manual.

## Revisão de texturas industriais e arcanas (2026-12-14)

Verificar a PR #40 no cliente. Usar a montagem de superfícies para comparar os fechos da fundição, a orientação das tubulações horizontais e o contraste entre os conduítes e a câmara. A amostra não simula a iluminação nem a orientação das faces em jogo. Manter integração manual.

## Materiais do Nexus v28 (2026-12-14)

No cliente NeoForge, verificar o piso da praça de perto e de longe, o cristal visto pela ponte sul e as grelhas na fachada da fundição. Conferir a orientação dos tubos horizontais, que ainda usam a mesma face em todos os lados. Comparar com `docs/materiais_nexus.png` e verificar o log de carregamento dos modelos antes da integração manual.

## Revisão em jogo do Nexus v28 (2026-12-14)

1. Conferir o JAR e a CI do commit da PR antes de qualquer integração manual.
2. Testar em uma cópia do save. Percorrer mercado, ponte sul, praça e oficina a oeste, verificando a leitura do cristal e a entrada da fundição.
3. Inspecionar as laterais das pontes diagonais, as quedas d’água e o relevo visto de baixo. Medir o tempo de geração e os quadros por segundo com a mesma distância de renderização da v27.

## Próxima revisão do Nexus v27 (2026-12-14)

1. Conferir a CI e o JAR da nova PR. Manter a integração manual.
2. Em uma cópia de mundo anterior, chegar pela ponte oeste e pelo atalho. Verificar a orientação, a presença de um único engenheiro e o acesso às duas bancadas, às seis ferramentas e à descoberta ao sul.
3. Ver o cristal do spawn, da oficina e do mercado. Conferir iluminação, vidro, runas, colisões e desempenho. Reabrir a cópia para verificar a persistência.
4. Comparar a silhueta do HUB com a referência e planejar a próxima etapa de relevo, mercado e jardim sem mudar os serviços existentes.

## PR #37 · Próxima verificação do Nexus v26 (2026-12-13)

1. Conferir a CI e a identidade do JAR do último commit da PR. Manter o merge manual.
2. No cliente Minecraft 1.21.1 com NeoForge 21.1.244, entrar em um mundo novo e em uma cópia do save anterior. Observar do ponto de chegada e das cinco pontes. Conferir as duas folgas do cristal, o vidro em ângulo, a faixa ciano e a leitura dos pilares com partículas mínimas e normais.
3. Circular em volta da base, falar com o guia, usar os atalhos e atravessar as dez pontes. Reabrir a cópia e conferir se há blocos de aros antigos, pilares no lugar errado ou serviços duplicados.
4. Comparar os tempos de quadro no centro e na chegada com as configurações habituais. Registrar capturas e repetir o percurso em multiplayer quando disponível. Manter os demais testes da 0.17.0 listados no histórico.

## 0.17.0 — Nexus v25: validação contra fragmentos residuais (2026-12-13)

- O teste geométrico passa a percorrer a arquitetura do reator por adjacência de faces: todos os elementos devem estar ligados ao piso ou ao único cristal suspenso, sem componentes órfãos. O smoke verifica todas as coordenadas removidas do reator v24, não apenas amostras. Validação CI pendente; não substitui inspeção visual no cliente.

## 0.17.0 — Nexus v25: acabamento da contenção (2026-12-13)

- Dez texturas 64×64 RGBA substituídas por aço grafite, juntas discretas, vidro com transparência, núcleo roxo e faixa energética ciano. Vidro mantém ID e usa GlassBlock para suprimir faces adjacentes, sem emitir luz própria. Lábio ciano do anel visível por baixo, quatro lanternas apoiadas em bases baixas.
- Preview inclui opção de ocultar apenas o vidro da câmara para inspeção do núcleo, pois a visualização de voxels usa cores opacas simplificadas. Testes de núcleo, circulação e recursos do primeiro candidato v25 passaram na CI 49181168036; build e migração do candidato final pendentes. Não é reprodução de shaders nem teste visual real.

## 0.17.0 — Nexus v25: reconstrução do reator industrial arcano (2026-12-13)

- Substitui o centro do Nexus por quatro pilares robustos, anel horizontal único ligado às colunas, câmara octogonal de vidro, pedestal escalonado e cristal suspenso de 15 blocos de altura. Praça com piso grafite contínuo e guias discretas. Sem fragmentos, rotores do reator nem 26 displays orbitais; partículas restritas ao eixo de energia. Mantidos cinco acessos e as dimensões gerais, serviços, distritos e regras.
- Migração v25 limpa precisamente o volume acima do piso produzido pelo reator v24 e suas antigas peças, antes de regenerar o HUB. O smoke passa a usar o candidato v24 real como baseline e testa posições removidas, materiais e persistência. O comparativo navegável agora confronta v24 e v25.
- Paleta central diferencia aço, revestimento, energia ciano e núcleo roxo. Texturas estruturais são revisadas em commit de recursos. Sem cobre no mapa. CI do v24 (49176805684) passou incluindo migração v22. CI do v25 pendente; não integrar automaticamente. A referência conceitual não é uma captura do jogo; sombras/reflexos dependem de shaders.

## 0.17.0 — Grand Overhaul: teste real de migração automatizado (2026-12-13)

- CI anterior da empunhadura/tutorial/NPCs (49176184476) passou. O JAR ganha validação binária de assinatura PNG e recursos de blocos.
- Adiciona execução dedicada isolada runMigrationServer: seed grava geometria v22 exportada do commit anterior em um mundo Minecraft, verify reabre o save e chama HubManager.ensureBuilt, reopen confere persistência e ausência de regeneração indevida. Verifica versão, geração, materiais amostrados e sentinela fora da área. Logs e resultados são artefatos da CI.
- Modo de teste exige propriedade JVM específica, variável de fase e arquivo guardião; não existe comando de jogador e não toca o diretório normal do mod. Não equivale a testar o save pessoal, anexos de perfil ou multiplayer real. Execução ainda pendente; não afirmar aprovação antes de logs e resultados.

## 0.17.0 — Grand Overhaul: recibos, álbum e evidência técnica (2026-12-13)

- Recibo e serviços de mercado adaptam escala, botões e áreas de tooltip ao tamanho da janela; estados ainda não sincronizados não provocam acesso nulo. Álbum usa chaves traduzíveis para filtros, ações, nomes, habilidades, raridades, descrições e sombras dos 22 Arcanos, sem modificar IDs ou regras. Busca aceita idioma atual e nomes originais.
- Preview técnico calcula cores médias de PNGs reais dos blocos. CI produz comparação navegável do Nexus v22 (commit 9af1b8f9) com o candidato, incluindo contagens de posições alteradas e dois visualizadores com modelos/texturas reais. Não é captura de jogo, e as artes das cartas continuam com texto em português.
- JAR verifica também recursos dos 22 blocos. Ainda pendentes teste visual em cliente, alinhamento da empunhadura, migração real e revisão dos demais textos localizados fora do álbum. CI do candidato pendente; manter draft até validação.

## 0.17.0 — Grand Overhaul: apresentação em jogo (2026-12-13)

- Plasma, Abissal e Quântico usam RenderHandEvent para desenhar modelo ativo e dois braços da skin em primeira pessoa; vibração local durante ataque. Opção twoHandView retorna ao vanilla. Mão secundária ocupada, invisibilidade ou uso de item preservam caminho padrão. Alinhamento e conforto ainda não testados no cliente.
- Tutorial no tick, seis ticks estáveis, oito segundos e uma exibição por etapa por login. Não inicia sobre menus nem abre changelog automaticamente. Testes puros de transição, expiração e reset. HUD identifica runas e funções de NPCs, localiza frenesi e sombra e ajusta barra ao espaço.
- NPCs com giro mais suave e idle moderado; remove partículas genéricas locais e feixe abissal duplicado. Frenesi respeita configuração de partículas. Botões comuns ajustam rótulos e guia/menu corrigem escala e tradução. Sem alteração de saves, economia, layout v24 ou protocolo.
- CI dos três commits anteriores aprovada (49174244551, 49174434912, 49174672215); JAR e preview técnico existentes. CI deste candidato pendente. Teste visual, migração de save real e auditoria completa de menus ainda pendentes.

## 0.17.0 — Grand Overhaul: Nexus v24 e exploração (2026-12-13)

- Nova camada arquitetônica real: reforços dos quatro pilares do reator, bases e faixas temáticas de oito portais, nervuras e tubulações da oficina, três perfis de cobertura do mercado, frisos no santuário, inlays no jardim e suportes sob pontes. Conserva as estações e a geometria base; não é reconstrução total do mapa.
- Seis runas de lore interativas, uma por distrito: clique normal, texto localizado, som e partículas limitadas pela configuração. Sem comandos, moedas, novos dados persistentes ou protocolo. A circulação e a posição das seis runas são verificadas pelos testes geométricos.
- FluxUi passa a usar moldura comum leve, sem tripla moldura dourada; as telas preservam controles, não equivale a auditoria individual de todos os menus. Migração v24 usa o mecanismo existente. Build, JAR, preview e teste real deste candidato pendentes; não integrar antes de aprovação e concluir o restante do escopo.

## 0.17.0 — Grand Overhaul: arsenal de seis modelos (2026-12-13)

- Substitui os seis modelos ativos e 24 quadros de animação por geometria nova com materiais próprios. Picaretas industrial (pistão e dentes), cristalina (garfos e cristal) e vulcânica (martelo/ponteira e respiros) têm silhuetas distintas. Plasma usa seis seções helicoidais e dentes móveis; Extrator usa quatro emissores e foco arcano; Quântico usa dois rotores dentados e empunhaduras. Preservados predicados, IDs, stats e posições de vitrines.
- Animação discreta de quatro quadros; poses e escala aproximadas. Não é renderizador esquelético nem confirma empunhadura física em primeira pessoa. Build/JAR e comparação no Minecraft pendentes. Arquivos antigos não referenciados permanecem para compatibilidade e validação. Não representa a conclusão de toda a reconstrução.

## 0.17.0 — Grand Overhaul: materiais autorais (2026-12-13)

- Candidato sobre a PR #36 já integrada: 22 blocos decorativos novos registrados, com atlas RGBA 64×64 próprios, modelos, blockstates, itens, loot tables e nomes PT-BR/EN-US. A paleta do Nexus v23 troca o cobre e parte dos materiais vanilla por aço, painéis, condutores, núcleo e frisos próprios, preservando a geometria e as posições das estações. Os cinco blocos antigos permanecem registrados.
- A migração usa o gerador existente; não muda perfis, economia, inventários, cartas, minas ou protocolo. Testes de núcleo verificam ausência de cobre no mapa, materiais registrados e determinismo. A validação de recursos passa a verificar 27 texturas e a estrutura dos novos blocos.
- Texturas são padrões procedurais originais; os blocos são decorativos de geometria cúbica, não tubulações conectáveis nem máquinas funcionais. A transparência do vidro, o acabamento visual, a compilação, o JAR e a migração de save real precisam de confirmação. A arquitetura integral, seis ferramentas, animações, telas, exploração adicional e auditoria de tradução continuam pendentes. Não integrar antes da CI aprovada nem declarar Grand Overhaul concluído.

## 0.17.0 — Nexus v22, materiais e ambientação (2026-12-13)

- Continuação da PR #35, já integrada em ac56db18 após CI 49172662729 aprovada. Mantém a versão do mod 0.17.0, mas usa nova PR porque a #35 está encerrada.
- Quatro modelos de rotores (duas engrenagens e dois anéis) passam a referenciar os atlas de aço, painel, faixa industrial e núcleo existentes do MineFlux, com material separado nas faces superior/inferior. Validação dos modelos de rotores passa a integrar a verificação dos recursos de origem e do JAR. Não cria novos PNGs; reutiliza texturas existentes.
- Santuário ganha estantes e iluminação na nave; jardim de evolução recebe canteiros embutidos fora dos acessos aos altares; pontes ganham corrimãos escuros e acabamento oxidado. Nexus v22 aciona reconstrução em saves anteriores. Sem novos dados econômicos ou alterações de protocolo.
- CI deste candidato e teste visual/migração real pendentes. Ainda faltam reformulação integral dos equipamentos, animação de duas mãos em primeira pessoa, auditoria completa de telas e tradução, atividades novas e evidência visual real.

## 0.17.0 — Correção Nexus e tutorial (2026-12-13)

- Corrige a inconsistência de estações/âncoras que reprovou a CI da primeira entrega. Retira os cinco controles físicos finais e desativa interações de treino; mantém a simulação pura para testes. Nexus v21 limpa os blocos do treino anterior e instala um pequeno espaço de observação. Mantém as estações restantes, economia e perfis.
- Tutorial espera estado sincronizado, evita instruções contraditórias durante transição, aparece por até 200 ticks de jogador, calcula altura a partir do texto, desaparece integralmente e pode ser desativado em contextTutorial. Reinicia ao desconectar. Substitui partículas verdes do mercado por END_ROD.
- Ajusta iluminação dos quatro rotores locais, painéis e pilastras na oficina, contrafortes e lintéis dos portais, coberturas e vitrines do mercado e materiais do anel estático. São alterações reais do gerador, não uma reconstrução integral; aparência e migração em mundo real ainda não testadas.
- CI, JAR e prévia offline deste commit pendentes; não integrar antes de aprovação. A main anterior 82ea72c7 foi integrada apesar de CI reprovada; não repetir.

## 0.17.0 — Gameplay First (primeira entrega, 2026-12-13)

- Remove o botão do laboratório de simulação da tela de mineração e desativa a abertura da tela TrainingScreen por estação. O antigo acesso na praça passa a ser navegação, preservando índices das estações e IDs do protocolo. A arena física e o simulador puro de testes permanecem; a classe de tela sem acesso permanece para revisão posterior.
- Orientações do tutorial passam a aparecer por oito segundos de tempo de jogo a cada mudança de etapa ou mundo, depois ficam reduzidas a um lembrete do guia. Etapas dependem do estado real da mineração; sem recompensas fictícias, alterações de economia ou migração de mapa.
- Base 0.16.2 integrada e aprovada na CI 49170597046. CI desta entrega e teste real pendentes. Próximos itens: reaproveitar a arena física, revisar menus redundantes, materiais dos rotores e arquitetura do Nexus; não confundir esta entrega com a reconstrução visual completa.

## 0.16.2 — Visual Cleanup (candidato, 2026-12-13)

- Base 0.16.1 integrada (CI 49154934404). Nexus v20 remove especificamente as decorações desconectadas v19 (coroas, ilhas ornamentais e arcos suspensos) antes de reconstruir o layout. Preserva destinos, estações e economia. Reduz rotores do reator de 38/32 para 22/18, reduz órbitas e conecta paredes ao telhado da oficina. Validação verifica ausência dos antigos pontos de coroas e cristais celestes; não é auditoria global de conectividade. Backup e teste de mundo real necessários.
- HUD semitransparente com escala máxima .76 em vez de .88, minimapa 56 unidades em vez de 84 e configuração nexusMinimap. Tutorial deslocado para região inferior esquerda, ainda persistente. Nome de NPC exibido ao mirar, rotação lateral restaurada e limitada por quadro, acompanhamento limitado; partículas ambientais menos frequentes. Não altera skins, inventário, protocolo ou progressão.
- Pendências explícitas: refinamento definitivo de equipamentos, auditoria completa PT/EN, tutorial temporário, revisão dos materiais e partículas verdes de origem ainda não confirmada, prévias do gerador e HUD, validação visual do cliente e teste de migração em save real. CI pendente; não realizar merge nem declarar aprovação visual antes das evidências solicitadas.

## 0.16.1 — Visual Polish (candidato, 2026-12-13)

- Base 0.16.0 integrada após CI 49154016400 aprovada. Nenhuma alteração em HubLayout, MineLayout, geradores, blocos do mapa, economia, saves ou protocolo.
- Seis equipamentos ganham geometria volumétrica nova: três picaretas mecânicas com núcleos e três ferramentas horizontais com duas empunhaduras, broca dentada, emissor abissal e rotores duplos. Quatro poses por equipamento, reaproveitando os predicados e limiares existentes; os arquivos antigos permanecem no repositório. Materiais são texturas vanilla, não novos atlas pintados à mão. Pose de duas mãos existente continua limitada à terceira pessoa e mão secundária vazia. Animações de marcha/ação antigas são substituídas por poses cíclicas mais simples; validar visualmente antes de considerar definitivas.
- FluxUi ganha detalhes de moldura; revelação dos Arcanos ganha órbita e verso geométrico, preservando todas as 22 ilustrações e mecânicas. Efeitos de feixes e impactos reforçados, intensidade mínima respeitada na coleta e ajustes de idle de NPCs. Não substitui skins nem ilustrações, não adiciona shaders ou áudio próprios.
- CI, validação do JAR e teste visual pendentes; não integrar sem aprovação. Próxima etapa: validar equipamentos nas mãos, no inventário e vitrines, refinar animações e produzir recursos artísticos definitivos.

## 0.16.0 — Mining Revolution (candidato, 2026-12-13)

- Base 0.15.4 aprovada na CI 49145328238 e integrada. Oito minas ganham paredes arquitetônicas, pilares, vitrais, iluminação emissiva, sinalização de piso e oito desenhos de teto próprios, mantendo poço de 17×17×12, escadas e saídas. Layout de mina v2; câmaras são reconstruídas na entrada, Nexus v17 preservado.
- Oito eventos localizados por quadrante com aviso, duração e recarga: prospecção +15%, ressonância +20%, calor -15%, fissura glacial +30%, pulso radioativo +25%, ruptura abissal +35%, convergência astral +40% e sobrecarga Flux +45% de velocidade. Sem bônus de moedas diretos, sem mudança de economia ou save. Estado existente de rede usado no HUD e previsão cliente; servidor continua autoritativo. Eventos e partículas isolados por câmara.
- HUD recebe cor temática, barra de capacidade e mensagens de evento localizadas PT/EN. Corrige estado hanging aplicado indevidamente a lâmpadas sólidas. CoreTest cobre todos os eventos, limites e iluminação. CI e teste visual no cliente pendentes. Não inclui cavernas secretas, novos objetivos, sons exclusivos ou reconstrução integral do Nexus; próximas etapas após validar esta entrega.

### Big Visual Update — segunda entrega da 0.16.0 (2026-12-13)

- Primeira entrega aprovada na CI 49145903184. Nexus v18 recebe paletas por distrito, veios minerais nas ilhas, condutores e inlays de ponte, rosa dos ventos luminosa e facetas ciano no reator. Geometria de circulação e IDs de serviços preservados; migração de v17 usa mecanismo existente, requer backup e teste de save real.
- Minas v3: oito geometrias de teto em volumes suspensos, quatro esculturas de luz por mina e núcleo cenográfico; poço, circulação e economia intactos. CoreTest verifica faixa vertical, volume e núcleos de luz.
- HUD, menu, oficina, progressão, álbum, guia e recibo adotam acabamento comum FluxUi, molduras metálicas e gradientes, preservando posições e escala dos controles; HUD inclui mapa compacto de quatro quadrantes quando houver espaço.
- FluxAtmosphere adiciona partículas temáticas a minas, quadrantes ativos, reator e NPCs, feedback de ataque nas ferramentas e feixe visual de Plasma/Quantum; impactos minerais com anéis de brilho e números suavizados. Respeita intensidade zero e partículas mínimas, sem entidades novas nem tráfego. NPCs ganham movimentos de repouso por função. Não são shaders, novos modelos de ferramentas ou novas habilidades; não altera dano, economia ou protocolo. CI e avaliação visual pendentes.

### Cinematic direction — terceira entrega da 0.16.0 (2026-12-13)

- Big Visual Update anterior passou na CI 49152979969. A direção artística é a das imagens conceituais do Nexus arcano-tecnológico, não uma promessa de reprodução pixel a pixel. Nexus v19 acrescenta cinco ilhas celestes ornamentais com cristais, oito coroas de portais e arcos suspensos de pontes, mantendo seis distritos, dez pontes e gatilhos existentes; dois novos anéis de partículas/displays no reator dentro do orçamento de 100 elementos. As ilhas elevadas não são destinos jogáveis. Migração exige backup e teste em save real.
- Minas v4: pé-direito ampliado de 11 para 23 blocos, vitrais altos, arcos, anéis e cristais em abóbadas. Poço, escadas, spawn e saída permanecem; salas privadas são reconstruídas na entrada. Cinco texturas próprias de bloco substituídas por PNGs RGBA 64×64 com materiais metálicos e circuitos; validação de CRC e dados de pixels na CI. FluxUI recebe acabamento dourado facetado e HUD ganha mapa esquemático com posição do jogador e seis distritos.
- Não há shader pack, reflexos reais, iluminação volumétrica, reconstrução integral de todos os modelos, oito ilhas-portais independentes ou capturas reais comparadas às referências. Imagens têm efeitos que requerem renderização adicional. CI e playtest desta entrega pendentes; não integrar até build e validação do JAR aprovados. Preservados IDs, protocolo e economia.

## 0.15.4 — Stability Hotfix (2026-12-13)

- Corrige regressão da CI: CoreTest ainda exigia layout 16 apesar de HubLayout.VERSION já ser 17. Mantém o Nexus atual de 257×257 e reator de 42 blocos, sem forçar reconstrução de mundos v17.
- Amplia o teste de migração para todas as versões anteriores (0 a 16), valida a versão atual separadamente das dimensões e verifica rejeição de versões incompatíveis. Nenhuma alteração no gerador, saves ou protocolo.
- CI e inspeção visual do cliente ainda pendentes; próxima fase prevista: 0.16.0 Mining Revolution após estabilidade.

### Complemento de estabilidade — CI e recursos (2026-12-13)

- Execução 49144633604: Arcanos, skins, CoreTest (Nexus v17 e migrações), preview e retry passaram. Build Gradle bloqueado por HTTP 429 do Maven Central para Gson 2.10.1; JAR não produzido.
- Roteamento explícito do grupo Gson no pluginManagement: Maven Central, espelho Google e repo1, por tentativa, apenas após falha HTTP transitória; sem mudar versão ou mascarar erro de compilação. Cache via setup-gradle e testes do roteamento de retry.
- Pré-validação dos modelos e texturas de origem, sem dependência de Gradle, simula normalização; validação independente do JAR permanece obrigatória. Nova regra documental proíbe merge com CI não aprovada. Proteção efetiva da branch depende das configurações do GitHub.
- Novo CI e teste visual no Minecraft pendentes; nenhum lançamento declarado validado até build e JAR aprovados.

## 0.15.3 — Render Assets Hotfix (2026-12-13)

- Corrige causa identificada dos modelos ausentes: o importador produzia rotações arbitrárias de cubos, rejeitadas pelo formato vanilla 1.21.1. O processamento de recursos normaliza todos os modelos e quadros das seis ferramentas aos ângulos permitidos, remove o parent de sprite 2D dos modelos volumétricos e preserva texturas, geometria aproximada, overrides e empunhaduras. A quantização pode alterar detalhes da silhueta e suavidade das animações.
- Seis skins redesenhadas no atlas Steve 128×128 RGBA: faces completas, membros independentes, sobreposições transparentes e identidade por função; geometria e animações dos NPCs preservadas.
- CI valida a presença, as referências, os ângulos e as texturas dos modelos efetivamente empacotados no JAR; testes visuais no Minecraft ainda necessários. Não houve alteração em saves, economia ou protocolo.

## 0.15.2 — Stability & Polish (candidato parcial, 2026-12-12)

- Versão central 0.15.2, build limpo, manifesto com versão e SHA, validação do JAR e artefato identificado por versão/commit; log de origem na inicialização (origens não convencionais podem não expor manifesto).
- Correção responsiva PR27 já integrada à base; auditoria completa, teste visual, seis skins, preview com NPCs e identificação no menu ainda pendentes. CI e playtest não confirmados. Não integrar antes da validação.
- Próxima fase após concluir estabilidade: 0.16.0 — Mining Revolution, diversidade, exploração e diversão nas oito minas.

## UI responsiva — correção em validação (2026-12-11)

- Branch `fix/responsive-ui`: ProgressionScreen, MenuScreen, WorkshopScreen e CardScreen calculam escala pelo espaço disponível, centralizam painéis e aplicam a escala aos controles/renderização. O álbum também converte coordenadas do mouse para manter seleção, filtros, arraste e soltura de cartas coerentes após a escala.
- GuideScreen limita o painel à área útil e limita a largura/altura dos botões de navegação em resoluções reduzidas.
- A escala mínima é limitada a 0,1 para manter o painel dentro da janela; em escalas extremas, a legibilidade e o espaçamento dos controles podem cair. Validar no jogo com GUI Scale e resoluções variadas.
- Outras telas ainda precisam de inventário/auditoria para confirmar se compartilham o problema. Nenhuma alteração de protocolo, save ou gameplay.
- **Validação pendente:** não foi possível executar build/testes: o ambiente não conseguiu resolver `github.com` ao tentar clonar a branch (falha DNS). Os status do commit ainda não retornaram checks. Revisar CI e testar visualmente no Minecraft 1.21.1 antes de integrar.

## V15 — skins dos NPCs (integração em preparação)

2026-12-11 — Pacote de seis skins PNG RGBA 128×128, UV Steve, criado fora do repositório. Nesta branch o modelo usa membros esquerdos com UV independente, chapéu, jaqueta, mangas e calças em camadas externas; preserva animações dos seis papéis. Acessórios genéricos antigos foram substituídos pelas sobreposições para não cobrir a arte nova. O exportador usa o mesmo atlas lógico de 64 unidades e a resolução física de 128 pixels. CI exige os seis PNGs válidos. **Pendência bloqueante: enviar os seis PNGs finais ao diretório textures/entity desta branch antes de integrar.** As texturas existentes não foram substituídas pelo conector. Inspeção no jogo e navegador ainda pendentes; layout v16 e protocolo 23 intactos.

## V15 — Preview Complete (primeira entrega)

2026-12-11 — Visualizador HTML autônomo recebe seis ferramentas e quadros de animação reais via JSON/overrides, PNGs do mod, seis texturas de NPCs e acessórios extraídos de HubNpcModel.java; base humanoide e UV, pose e iluminação aproximados. Inspeção rotativa com zoom e seleção repouso/ação, projeção perspectiva em primeira pessoa no Nexus com WASD, mouse e voo vertical livre (sem colisão física), preserva mapa, portais e Arcanos. Exportador Python sem rede agrega recursos locais, verifica presença dos modelos/PNGs; CI verifica sintaxe do HTML gerado. Não inclui texturas vanilla dos blocos, iluminação/shaders Minecraft, física nem reprodução exata das animações de empunhadura. Teste visual de navegador e fidelidade ainda pendentes. PR21 integrado, CI 48833465036 aprovado. Nenhuma alteração no mod, saves, layout v16 ou protocolo 23. Próxima entrega: materiais/texturas opcionais do jogo, NPCs no mapa, iluminação e teste de navegador.

## CI — recuperação de falhas HTTP (2026-12-11)

V14.2 PR20: execução 48832100375 falhou na resolução de Gson 2.10.1 (HTTP 429 no Maven Central), antes da compilação; execução 48832113040 do mesmo commit aprovada e PR integrado. CI passa a usar cache Gradle, push apenas em main e pull_request, concorrência por ref e até três tentativas para HTTP 429/502/503/504 com intervalo crescente de 30/60s. Erros de compilação não são repetidos nem mascarados. Teste do script com Gradle simulado cobre recuperação, falha definitiva, limite e sucesso. Não altera dependências, versões, repositórios de dependência ou gameplay. Validação do novo workflow pendente; V15 Preview Complete segue próxima.

## V14.2 — Training & Tutorial

2026-12-11 — V14.2 Training & Tutorial: arena física na praça (layout v16), 35 blocos-alvo protegidos em painel 7×5 e cinco controles de ferramenta, nível, Arcano, modo e reset, identificados por placas (51 estações, 56 âncoras, 14 placas). Sessões isoladas por UUID no servidor, descartadas ao sair da arena ou desconectar; alcance e intervalo de cliques validados, nenhuma quebra física, entrega de item, XP, moeda ou mutação de perfil. Interação com botão de uso, gesto de mão e partículas nos alvos atingidos; não fornece ferramenta real ou animações completas de mineração, não altera visual de alvo esgotado de forma persistente. O laboratório 2D permite até três cartas; arena física permite uma. Sacrifício Cósmico agora usa estados reais (10s de bloqueio, Luz/Sombra e 30s de efeito) e fator de coleta; Despertar registra 25s de tempo virtual, não há relógio de rodada real. Dicas contextuais de primeira mineração/venda/reinvestimento calculadas do recibo sincronizado, ocultadas após nível 2 ou tier 1 e na arena. Sem alteração no protocolo 23. Migração do layout v15, geometria e testes de núcleo adicionados. V14.1 PR19 integrado à main, CI 48827774277 aprovado. V14.2 CI e validação real pendentes; efeitos 3D de poderes são aproximados por tabuleiro, animações específicas, leitura visual e multiplayer requerem playtest. Próxima V15 Preview Complete.

Validar CI e inspecionar arena e dicas no cliente; próxima fase V15 Preview Complete: carregar os modelos e texturas reais disponíveis, navegação e inspeção de ferramentas/NPCs e validação do HTML. Manter limitações de treino 3D e playtest explícitas.

## V14 — Training & Tutorial (primeira entrega)

2026-12-11 — V14 Training & Tutorial (primeira entrega): laboratório local acessível pelo Guia e por estação na praça (-3,64,23), sem reconstrução do layout v15, 46 estações e 51 âncoras com placa. Tabuleiro 7×5 selecionável, seis ferramentas em níveis 1–5, 22 cartas em até três espaços, energia/recarga reais via ActivePowers, atributos e fatores via MiningAttributes/CardAlbum, seleção de alvo, mineração, poderes, reposição, reset e valor virtual. Tutorial em seis passos com ações de mineração/ativação. Não envia pacotes de treino, não usa Profile, inventário, mundo, XP ou recibos reais. Efeitos 2D aproximados; Sacrifício Cósmico e Despertar demonstram custo/recarga, não reproduzem duração, Luz/Sombra, efeitos de tempo ou câmara 3D; não simula todos os módulos/talentos. Área física de treino 3D e tutorial contextual em exploração continuam pendentes. CoreTest cobre isolamento, reset, limites, catálogo, padrões e recargas; CI e teste cliente pendentes. V13.2 integrada à main (5cf0af2), CI 48826618205 aprovado. Protocolo 23 preservado.

Validar CI; concluir treino 3D seguro e tutorial contextual, mantendo laboratório sem recompensas. Inspeção cliente, saves e multiplayer pendentes.

## V13 — Interactive Nexus (segunda entrega)

2026-12-11 — V13 Interactive Nexus (segunda entrega): quatro telas específicas de venda, melhoria de mochila, consulta de recibos e saldo/pontos; álbum e talentos continuam com interfaces próprias. Seleção contextual da ferramenta ou Arcano exibido (agachar ao clicar no Arcano), bancada de módulos abre módulos se houver equipamento possuído. Pacote S2C StationFocus usa índice de estação estável; protocolo passa de 22 a 23 (cliente e servidor devem atualizar juntos). Transações continuam usando ações existentes, sem compra automática; requisitos, saldo, revisões e restrições do Curador preservados. Oito placas TextDisplay traduzíveis e reconciliadas com UUID determinístico (50 âncoras no total), sem incrementar layout v15 ou reconstruir o mapa. Gestos de atendimento diferenciados no swing existente dos NPCs. CoreTest cobre índices, quantidade de placas e identidade; teste visual e de pacotes reais permanece pendente. Primeira entrega PR17 integrada à main, CI 48810669258 aprovado. Segunda entrega aguarda CI. Próxima fase: V14 Training & Tutorial, sem recompensas econômicas para treino. Pendências de cliente, save, desempenho e multiplayer continuam registradas.

Validar CI da segunda entrega e confirmar telas/placas no cliente. Iniciar V14 Training & Tutorial com simulação isolada, sem mutar perfil, economia ou inventário permanente; tutorial guiado pelo jogo. Não considerar testes reais concluídos.

## V13 — Interactive Nexus (primeira entrega)

2026-12-11 — V13 Interactive Nexus (primeira entrega): 45 estações em coordenadas compartilhadas (6 balcões de mercado, 2 bancadas, 6 ferramentas, 22 Arcanos, 8 portais, 1 navegação). Reutiliza telas de venda/recibo/mochila, saldo, álbum e talentos; oficinas autorizadas por proximidade das bancadas/vitrines, sem remover validação de requisitos e custo. Vitrines de Arcanos consultam cópias, raridade, habilidade e equipadas, agachar abre álbum; portais informam nível, desbloqueio ou acesso, sem compra automática. HUD contextual e marcadores no preview. Validação geométrica e testes de alcance/identidade adicionados. Layout v15 e protocolo 22 preservados; sem mutação de perfil no clique, sem economia paralela. V12 PR16 integrado à main, CI 48807586062 aprovado. V13 CI e teste real pendentes; balcões venda/mochila/recibos usam a mesma tela existente; lojas de cartas continuam exigindo Curador. Treinamento/tutorial, interfaces específicas por serviço, inspeção visual de alcance, save e multiplayer continuam pendentes.

Validar CI da V13, depois refinar seleção específica de ferramenta/carta e interfaces dos balcões; V14 Training & Tutorial permanece próxima fase. Não considerar testes reais concluídos.

## V12 — Visual Overhaul (segunda entrega)

2026-12-11 — V12 Visual Overhaul (segunda entrega, layout v15): duas estruturas móveis completas do reator e duas engrenagens com dentes/raios/eixos em modelos ItemDisplay locais, rotação rígida, uma armação fixa preservada, opção de congelar animação sem ocultar rotores. Migração limpa as antigas duas argolas e engrenagens antes de reconstruir. Empunhadura CROSSBOW_HOLD em terceira pessoa para Plasma, Extrator Abissal e Fragmentador Quântico, apenas com mão secundária vazia; feixe visual local do Extrator durante mineração ativa e alvo próximo (sem dano extra). Rochas/musgo/raízes junto às seis cascatas contidas, copas nas jardineiras; água continua canalizada por segurança. Preview incorpora JSON real dos oito portais e quatro rotores, renderiza cuboides e atlas animado; cores metálicas, UV e orientação aproximadas, não é o renderer do Minecraft. Primeira entrega passou CI 48801493982. Segunda entrega aguarda CI e inspeção real; alinhamento de mãos em primeira pessoa, água natural livre e fluidez/colisões/migração real ainda pendentes. Preservados IDs, economia, progressão e gatilhos.

Validar CI, inspecionar modelos e empunhaduras no cliente. V13 Interactive Nexus será a próxima etapa após revisão da V12. Manter testes de save em cópia e desempenho pendentes; não declarar playtest concluído.

## V12 — Visual Overhaul (primeira entrega)

2026-12-11 — V12 Visual Overhaul (primeira entrega, layout v14): 22 vitrines em ordem de Marselha com as artes reais do catálogo, nomes/raridades e identidade de entidade por geração (42 âncoras). Cores derivadas do catálogo. Oito portais com campo curvo em profundidade e bordas sólidas temáticas, preservados gatilhos e folhas animadas. Seis silhuetas NPC com acessórios distintos, sons vanilla específicos por distrito. Preview inclui galeria das 22 artes originais; a vista 3D dos portais ainda aproxima os novos volumes. Sem alteração na economia, IDs ou protocolo. Migração v13 reconstrói geometria para atualizar cores e entidades; backup e teste real necessários. Rotação integral dos anéis/engrenagens, empunhadura duas mãos e refinamento natural de água/vegetação ainda pendentes. CI pendente.

Finalizar V12: modelos rotativos integrais do reator/oficina e empunhaduras, visual de água e vegetação, testar no cliente. Depois V13 Interactive Nexus. V11 integrada à main em e07fb0b.

## V11 — Technical Foundation

2026-12-11 — Nexus V11 Technical Foundation (candidato): dimensão HUB com céu aberto, skylight e crepúsculo fixo (layout v13 preservado, sem regeneração obrigatória dos saves v13). Plano de escrita agrupado por chunk, parse completo antes de mutar, evita setBlock quando estado igual e mantém segunda passada de formas, registra tempo/escritas. Geração continua síncrona; distribuição entre ticks e medição real de TPS ficam pendentes para não romper fluxo de viagem e rodadas. NexusMaintenance centraliza migrações, 20 âncoras estáveis (6 NPCs, 6 vitrines, 8 portais), UUID por geração, filtragem de legados ao carregar e reconciliação próxima a jogadores a cada 40 ticks; flags legadas deixam de impedir reparo. Controle de partículas respeita intensidade zero e teto de 20 por ciclo de portais, animações locais opcionais no clientconfig, histerese de distância 56/72, menu de atalhos em duas colunas. CoreTest cobre migrações 0/10/11/12, versão atual, identidades e orçamento; não substitui testes com chunks reais, saves, cliente ou multiplayer. Backup antes de atualizar mundos; nenhuma mudança de moedas, perfis, decks ou protocolos. CI pendente.

Ordem revisada: V12 Visual Overhaul; V13 Interactive Nexus; V14 Training & Tutorial; V15 Preview Complete; V16 Automated QA; V17 First Playtest. Validar CI e testar carregamento/reparo de âncoras e migração em cópia antes de ampliar o escopo. As pendências históricas de build Entity.swinging já foram resolvidas; CI da main 48795589375 aprovado.

## Nexus Reborn V8–V10 — Evolução, ambientação e arquitetura viva

2026-12-11 — Nexus Reborn V8–V10 (candidato, layout v13): Santuário da Evolução reconstruído com árvore cristalina, cinco altares dos caminhos reais (Extração, Utilidade, Poder, Economia, Tecnologia), leitura individual de nós e abertura da tela autoritativa existente por interação; atalho EVOLUTION anexado sem renumerar os cinco anteriores. Ambientação com seis cascatas canalizadas de água contida sob o piso, iluminação de pontes, jardineiras, partículas de água e de evolução. Arquitetura viva: dois anéis energéticos móveis sobre o reator estático, dentes luminosos orbitando as duas engrenagens fixas da oficina, pistão decorativo e cristais orbitais da árvore. 92 displays locais não persistentes com limite de distância; NexusMotion contém trajetórias puras exportadas no HTML para animação WebGL e esquema Canvas sem WebGL. Não equivale a shaders, rotação integral das estruturas de blocos ou playtest. Migração v11/v12 limpa a árvore provisória, sem alterar dados de progressão; testes geométricos dos cinco altares, seis atalhos, cascatas e trajetórias acrescentados. CI, teste de cliente, save real e multiplayer pendentes.

Próxima prioridade: validar CI e preview, V11 integração funcional (treinamento, serviços e navegação), V12 playtest, migração e multiplayer. Não publicar como validado no cliente sem teste real.

## Nexus — Portais animados e prévia web

2026-12-11 — Portais animados: oito folhas 256×2048 (8 quadros de 256×256), .mcmeta com 3 ticks por quadro e interpolação; gerador reproduzível. HTML CI incorpora PNGs reais e coordenadas de MineLayout, galeria Canvas 2D sem WebGL, seleção de oito portais, pausa e câmera individual 3D. WebGL mostra campo oval animado; Canvas frontal usa blocos reais e partículas aproximadas de MineEvents. Não emula renderizador Minecraft, iluminação ou colisões. Validação Java das dimensões e metadados e checagem de sintaxe JS; teste visual no cliente pendente. Sem alterações nos IDs, gatilhos ou layout.

Prioridade: conferir preview animado, depois Santuário da Evolução e ambientação.

## Nexus Reborn V5–V7 — distritos e portais

2026-12-11 — Nexus Reborn V5–V7 (candidato): Oficina Arcana, Mercado do Fluxo e Galeria Dimensional passam a módulos dedicados no gerador real (layout v12). Oficina preserva seis suportes de item frame e Engenheiro, inclui fornalhas, tubulações, tanques, chaminés, engrenagens e guindaste estáticos. Mercado preserva Mercador e descobertas, com seis barracas e pavilhão aberto. Galeria preserva as 40 posições de gatilho e os IDs das minas; substitui a projeção retangular pixelada por oito modelos com abertura oval segmentada, textura de gradiente de 256×256 e partículas orbitais com orçamento limitado. Molduras temáticas são blocos reais, energia é ItemDisplay sem colisão; preview estrutural não renderiza entidades. Migração v11 remove os três edifícios provisórios antes de reconstruir; main mantida até validação. CI e teste de cliente/save ainda pendentes; modelos não são shaders ou portais com visão real da outra dimensão.

Próxima etapa: validar o CI, inspecionar portais no cliente, evoluir Santuário da Evolução (V8), ambientação e animações. Não confundir geometria com playtest.

## Nexus Reborn V4 — integração candidata

2026-12-11 — Nexus Reborn V4: integração em branch de validação. Importados os módulos Java exatos da V4 (fundações, 10 pontes, reator de 42 blocos, Santuário dos 22 Arcanos e distritos provisórios), adaptados ao pacote core. HubLayout v11 (257×257) passa a gerar a mesma geometria usada no preview/servidor desta branch. IDs de papéis, setores, minas, cartas e recompensas preservados. Atualizadas coordenadas dos seis NPCs, cinco atalhos, oito gatilhos e projeções dos portais, seis suportes de equipamentos, parede interativa de três escolhas e quatro segredos com os mesmos índices de resgate. Limpeza do volume legado somente durante migração da dimensão HUB; login em posição obstruída retorna ao spawn. CoreTest valida o novo layout e os serviços; exportador CI reutiliza HubLayout. PR em validação: compilação/CI, teste de save com backup, cliente, multiplayer, projeções, iluminação/sky e desempenho pendentes; não ativar na main antes da validação. Geometria e colisões reais não equivalem a teste manual.

Prioridade: CI do PR, inspeção do preview e teste de migração em cópia de mundo. V5 Oficina somente sobre os módulos desta branch após confirmar integração; não usar protótipo externo como fonte independente.

## Nexus Reborn — visualizador estrutural

Nexus Reborn — fase 1, visualizador estrutural (2026-12-10). O exportador `tools/NexusPreview.java` usa diretamente `HubLayout.build(Sink)` e resolve a última escrita de cada coordenada, descartando ar. `tools/preview_nexus.sh` gera `build/nexus-preview/index.html` autocontido, com WebGL, planta superior, corte por altura, órbita, zoom e marcadores de spawn/NPCs/portais. CI publica `nexus-preview`. Testa geração determinística, limites e piso dos pontos de serviço. Não altera mundo, versão de layout, coordenadas de serviços ou protocolo. Blocos são cubos de cor aproximada, sem modelos/entidades/texturas, regras físicas ou iluminação real. Validação visual no navegador e cliente Minecraft pendente; nova arquitetura de ilhas ainda não iniciada.

Próxima entrega: validar a prévia do layout existente, congelar coordenadas funcionais e criar módulos de fundação/ilhas e pontes, com teste de acessibilidade e geração segura antes de ativar no jogo.

## Validação final do candidato Arcana

- Conferir CI do último commit; executar cliente com duas câmaras, seleção por Shift+B, todos os 22 efeitos, animação, pacote, save antigo, saída antecipada e purificação.
- Rever economia por mina com tempos reais e ajustar fatores. Não marcar playtest como feito sem execução.

## Arcana Luz e Sombra — etapa 4

Etapa 4 (candidato, 2026-12-10): animação de revelação por pacote dedicado, giro da arte e inversão em Sombra, aura Cósmica e feedback sonoro. Sombra permanece pendente se rodada terminar antes de 30s; purificação não cósmica resolve. Limites de venda 24x e mochila 3x por cartas nas novas rodadas, recibos já congelados inalterados; chances máximas de eco 50%, transmutação 25% e detonação 35%. Mago e Imperador têm passivas distintas adicionais. ArcanaSim modela 10 mil aquisições e coleta fixa; não substitui playtest ou simulação integral. Protocolo 22. CI das etapas 1–2 aprovado; etapas 3–4 pendentes. Referência: https://tarotfarm.com.br/arcanos-maiores-tarot/ e https://tarotfarm.com.br/significados-das-78-cartas-do-tarot/.

## Arcana Luz e Sombra — etapa 3

Etapa 3: 11 poderes ativos distintos para Épica–Cósmica, 11 passivas sem ativação, alternância Shift+B com recarga independente. Novas bênçãos temporárias com teto de coleta 3x antes da mochila; pacto com fase negativa, transmutação limitada, segunda oportunidade uma vez, purificação não cósmica. Feedback sonoro/partículas na aquisição, destaque de Sombra e descrições do álbum. Mantidos multiplicadores de venda legados e IDs, protocolo 21. Referência simbólica TarotFarm; numeração de Marselha preservada no projeto. CI e playtest pendentes; animação cinematográfica de cartas e balanceamento real ainda não validados.

## Arcana Luz e Sombra — etapa 2

Arcana Luz e Sombra — etapa 2 (candidato, 2026-12-10). TarotFarm é referência simbólica, não mecânica de obtenção. Mantidos pacotes e compras existentes. Compra ou escolha validada sorteia 97% Luz/3% Sombra no servidor; sombra pendente por ID persistida no álbum, FIFO uma por rodada, mesmo sem equipar, sem rerrolar ao trocar presets. A sombra bloqueia o bônus da carta nessa rodada (exceto poder Cósmico) e aplica penalidade por 30s. Enforcado usa a manifestação já decidida, sem novo sorteio; Roda alterna velocidade e coleta a cada 30s. Protocolo 20. Implementação inicial das 22 sombras; passivas em Luz restantes e habilidades especiais adicionais precisam revisão de balanceamento, tradução e testes. Fonte simbólica: https://tarotfarm.com.br/arcanos-maiores-tarot/ e https://tarotfarm.com.br/significados-das-78-cartas-do-tarot/. CI da etapa 1 aprovado (48626066301); etapa 2 ainda não validada.

## Arcana Luz e Sombra — pendências

- Validar CI e playtest do Sacrifício Cósmico, incluindo relog, fim de rodada, mochila cheia e isolamento.
- Validar seleção de cartas no álbum, persistência das Sombras, restauração de saves e balanceamento; não criar drop de cartas na mina.
- Completar passivas e habilidades por raridade, HUD, animações, proteções e simulação econômica.

## Próxima etapa após o candidato 0.15.1

- Validar CI, inspecionar HUB e álbum no cliente quando disponível e migrar mundo de teste com backup.
- Completar a ambientação dos distritos e a identidade dos oito portais.
- 0.15.2: feedback de efeitos, traduções, simulação de builds com multiplicadores preservados e prévias de atributos.
- Não declarar playtest ou compatibilidade real sem execução.

## Histórico — 0.15.0 Arcana Revolution

- [x] Incorporar as 22 texturas aprovadas (128×176) no caminho de recursos do álbum.
- Validar catálogo, projeções, UI, tradução e teste de economia, incluindo 12× e efeitos acumulados.
- Validar CoreTest e Gradle/CI; testar migração de save e cliente quando disponíveis. Não marcar a release pronta até confirmar os recursos.
- [x] Atualizar mod_version para 0.15.0 após incorporar as artes. Gerar JAR após CI aprovado.
- Próxima versão após Arcana Revolution: 0.15.1 Nexus Reborn. Mastery & Contracts permanece planejada para etapa posterior.

## Próxima etapa — 0.15.x Mastery & Contracts

Planejar objetivos de maestria e contratos usando resultados confirmados pelo servidor. Distinguir progresso por mineração aceita de quebras derivadas, permitir objetivos simultâneos sem duplicar recompensas e persistir resgates idempotentes. Definir limites econômicos, requisitos visíveis no HUB e testes de reconexão antes de implementar. Validações manuais pendentes da v0.13/v0.14 continuam registradas, mas não bloqueiam esta etapa sem risco crítico.

## Correção do build e CI — 2026-12-10

Corrigido o uso de `Entity.swinging` nas animações, com guarda de tipo para `LivingEntity`. `CoreTest` e `gradlew.bat build` passaram com JDK 21. A workflow também roda em `pull_request`; ainda falta exigir o check `build` pela proteção da branch no GitHub. README curto e histórico no CHANGELOG.

## Entrega recente — v0.13.0 Advanced Arsenal

Seis projetos são comprados uma vez e podem ser instalados por ferramenta em cabeça, núcleo e soquete. As escolhas alteram crítico/área, velocidade/venda e prospecção/recarga. Perfil antigo recebe configurações vazias; os módulos são capturados na entrada e valor de venda permanece no recibo. Presets existentes continuam selecionando ferramentas sem apagar módulos. Protocolo 16. `CoreTest` passou e os idiomas têm 385 chaves correspondentes. O build Gradle segue bloqueado por referências preexistentes a `Entity.swinging` em `GearAnimation.java` e `QuantumAnimation.java`; validação visual/multiplayer e migração de save continuam pendentes.

## Entrega anterior — v0.12.0 Flux Builds

O álbum permite guardar até três presets de ferramenta + deck. Aplicação valida posse, requisitos, cartas e slots no servidor, sem comprar itens ou alterar cópias. Codec opcional preserva saves anteriores; protocolo 15. `CoreTest` passou (573.983 posições, 12.157 caminháveis). Build Gradle bloqueado por `Entity.swinging` em `GearAnimation.java` e `QuantumAnimation.java`.

## Entrega anterior — v0.11.0 Exponential Growth

Evoluções de mochila e ferramentas seguem `ceil(P0 × 1,65^n)`, preservando custos iniciais e preços-base de venda. `tools/EconomySim.java` registra o modelo de renda inicial e as primeiras compras em 10.000 cenários; `CoreTest` passou. Build local bloqueado por referências a `Entity.swinging` em `GearAnimation.java` e `QuantumAnimation.java`.

## Entrega anterior — v0.10.11 Skill Tree

Reorganizada a árvore existente em cinco ramos visuais (Extração, Poder, Tecnologia, Economia e Utilidade), com oito nós conectados por ramo, progresso visível e painel de detalhes. IDs, pontos, efeitos, validação server-authoritative, saves e protocolo preservados. Conferência gráfica no Minecraft e migração de save anterior pendentes.

## Pendências manuais — v0.13.0

Congelar novas funcionalidades até validar a versão existente. Fazer checklist em cliente e servidor:

- [x] Reexecutar CoreTest e build Gradle com JDK 21; ambos passaram.
- [ ] Entrar no HUB, iniciar uma rodada, minerar e encerrar pelo fluxo normal.
- [ ] Vender o recibo e conferir saldo, itens e tentativa de venda repetida.
- [ ] Comprar/equipar ferramenta, cartas e módulos; confirmar persistência após relogar.
- [ ] Abrir uma cópia de save anterior e verificar perfil, progressão e recibos.
- [ ] Testar dois jogadores em câmaras simultâneas e validar isolamento.
- [ ] Fazer playtest com 3–5 pessoas e registrar tempos/observações antes de ampliar o escopo da v0.15.

Não há fontes GameTest/JUnit nem saves de mundo de teste no repositório; `gradle test` é `NO-SOURCE`. As verificações manuais requerem cliente gráfico, save anterior e participantes, indisponíveis nesta sessão. Permanecem pendentes e não bloqueiam as próximas sprints, salvo descoberta de risco crítico.

## Entrega anterior — v0.10.10 Quantum Shredder V2

Atualizados os cinco meshes/texturas e implementadas poses runtime para movimento, mineração/canalização e impacto. O Fragmentador V2 usa oito poses por clip. Clips equip/unequip não têm gatilho; testes/build ficam para GitHub Actions e inspeção visual no jogo continua pendente.

## Entrega anterior — v0.10.9 Pickaxe Awakening

Maestria persistente por picareta: contar quebras manuais, unidades aceitas e valor-base coletado. Confirmar a evolução na Oficina; a compra paga segue disponível. Validar progresso em jogo, isolamento de jogador/câmara e leitura de save anterior.

## Entrega anterior — v0.10.8 Great Rebalance

Constantes em `core/Balance.java`, simulador `tools/BalanceSim.java`. Validar em jogo: ritmo de quebra, XP até o nível 18, HUD e efeito de Golpe Reforçado e Estilhaço Cristalino, compra de mochila e save anterior. Próximos módulos propostos: 0.10.9 evolução espontânea das picaretas (condição de blocos, minérios e fluxcoins, confirmação e animação) e 0.10.10 árvore em skill tree (referência: cinco ramos Extração, Poder, Tecnologia, Economia e Utilidade com painel de nó), antes da v0.11.0.

## Entrega recente — v0.10.7 Mining Frenzy & Card Inventory

Álbum virtual de cartas com arraste, Shift+clique, filtros, prévia e revisão server-authoritative; consulta preserva a build congelada da expedição. Frenesi carregado por mineração manual aceita, ativação G, bônus de velocidade visível, partículas, som, cooldown e upgrade de progressão. CoreTest e build Gradle passaram com JDK 21. Validação gráfica, multiplayer real e migração em save real anterior continuam pendentes.

# Histórico — proposta v0.11.0 Exponential Growth

1. Medir a renda por rodada e por minuto com os preços atuais e comparar precisão, volume e valor sob o mesmo tempo, nível e investimento.
2. Simular as primeiras compras a partir de Ferro com a Picareta de Serviço. Testar a hipótese de até três rodadas para a primeira melhoria e registrar os coeficientes antes de alterar preços.
3. Usar o fluxo existente de recibo e saturação da economia. Cobrir 12× para 2× · 2× · 3×, extremos de cópias e níveis, mochila cheia, fator congelado, reconexão e venda repetida.
4. Antes da publicação, conferir C/G e HUD com dois clientes conectados e reabrir uma cópia de save anterior, mantendo os fatores e recibos congelados.

## Histórico — preparação da Sondagem Industrial em 0.10.5

## 0.10.5 em desenvolvimento — Sondagem Industrial

Confirmar com dois clientes gráficos em câmaras separadas o atalho V, o HUD de cargas e os avisos da barra de ação. O teste automatizado no servidor já cobriu minério encontrado, busca vazia, ausência de carga, ferramenta fora da mão principal, isolamento entre câmaras e venda única de cada recibo. Na sessão gráfica, conferir também a volta ao HUB e a tela do recibo.

# Próxima tarefa proposta — 0.10.5 Mining Abilities

Definir ativações das ferramentas usando a reserva de cargas da rodada. Reutilizar a validação de origem, distinguir gasto de coleta e verificar isolamento entre câmaras. Validar em jogo combo, HUD e consumo por crítico antes de ampliar as habilidades. Não alterar economia, recibos ou os efeitos visuais já introduzidos em 0.10.4.

## Histórico — 0.10.4 Visual Collection

Emitir fragmentos 3D locais de Flux a partir da coleta confirmada, atraí-los ao jogador e distinguir quatro raridades por cor, som e rótulo. Modelar os oito portais na forma clássica do Nether, com moldura e interior animado personalizados por mina, sem substituir gatilhos existentes; incluir projetos Blockbench editáveis e texturas embutidas. Preservar a coleta virtual e não gerar drops econômicos físicos.

## Histórico — 0.10.3 Mining Combos

Projetar a janela de combo em ticks do servidor. Usar a origem manual e a coleta aceita para avançar a sequência. Testar expiração, expansões e término da rodada. Validar também em jogo a integridade após golpe parcial, regeneração e troca de mina.

## Histórico — 0.10.2 Mineral Resistance & Critical Hits

Definir resistência por mineral e resolução de críticos sobre os atributos congelados da rodada. Testar golpes manuais e derivados, limites da mochila e feedback do resultado autorizado.

## Histórico — 0.10.1 Mining Feedback

Consumir o resultado confirmado no servidor para sincronizar impacto visual e sonoro. Distinguir golpe manual de coleta derivada, limitar partículas de expansões e conferir a correspondência entre efeito, posição e quantidade aceita. Validar ambas as mãos, mochila cheia, reconexão e duas câmaras simultâneas.

## Planejamento anterior — 0.10.0 Mining Core

Na validação do Mining Core, conferir o HUD violeta nas escalas de interface do cliente.

Primeira entrega proposta de Mining Revolution, sobre a v0.9.10. O objetivo é tornar cada golpe legível e distinguir a quebra inicial das coletas derivadas.

1. Reproduzir uma rodada de Ferro com a ferramenta de serviço e uma ferramenta 3D. Registrar o comportamento do golpe em primeira pessoa, alternando a mão principal.
2. Em MineEvents e GearMining, identificar a quebra manual já autorizada, a coleta aceita e as expansões. Definir no núcleo o gatilho de crítico e a janela do combo em ticks do servidor, com valores configuráveis. Somente uma quebra manual válida com coleta aceita avança a sequência.
3. Sinalizar impacto, crítico e expiração do combo no cliente a partir do resultado confirmado. Limitar o feedback dos blocos secundários. Liquidar qualquer recurso adicional pela mochila e pelo recibo existentes.
4. Cobrir golpe comum, crítico determinístico, sequência dentro e fora da janela, mochila cheia, fim de rodada e reconexão. Confirmar que uma cadeia não gera críticos recursivos e uma quebra rejeitada não concede bônus.
5. Executar testes do núcleo e Gradle com JDK 21. Em cliente e servidor, medir a sequência com duas pessoas em câmaras distintas, conferir o recibo após a venda e retestar Parede de Fluxo, NPCs e golpe em ambas as mãos. Registrar o que foi de fato executado.

A entrega deve preservar o save da v0.9.10, o deck congelado e os valores de venda por unidade. Curvas econômicas, conjuntos, módulos e ascensão pertencem às etapas seguintes.

## Arquivo da proposta anterior

### Antiga proposta de prestígio para 0.10.0 (substituída)

Antes do prestígio, conferir o golpe em ambas as mãos e a Parede com dois jogadores, incluindo reconexão durante o sorteio.

## Objetivo
Implementar uma camada de prestígio separada da progressão normal, respeitando os saves e a economia da v0.9.10.

## Escopo
- Definir requisitos, reset confirmado pela interface e recompensas permanentes de prestígio.
- Persistir moeda, árvore e bônus de prestígio com migração compatível dos perfis existentes.
- Validar compras no servidor, integrar HUD/menus e impedir exploração por repetição de reset.
- Simular custos/recompensas e testar saves antigos, servidor dedicado e compatibilidade de recibos.
- Atualizar os cinco documentos, executar testes/build/servidor e gerar JAR versionado.

Nenhum sistema de prestígio foi implementado na v0.9.10.

Antes de publicar R1/R2: exigir CI de reabertura em três versões, teste em Windows/armazenamento modesto, custo em rajada, validação da venda e checar a rota de descoberta do mapa aprovado. Não ativar o Nexus nem migrar mundo por esse patch.
