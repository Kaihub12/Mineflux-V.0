## Publicada — 0.55.1: Painel /mf e TESTES

**0.55.1 — painel /mf + TESTES (publicada):** menu das oito operações e seis ferramentas administrativas, preservando comandos escritos e permissões originais; roteiro de 80 cenários (31 poses fixas e 49 manuais), autorização no servidor, nonce de confirmação e correlação de solicitações. Protocolo 42; atualizar cliente e servidor juntos. [Guia e critérios](docs/QA_MF_0551.md). CI histórica e migração direta da release oficial 0.55.0 aprovadas. [Release normal 0.55.1](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.55.1), commit `1d2ca5a8d9ed93bb4997da77f9715ba7fe0226d9`; [CI cumulativa 51798034292](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51798034292) (62 etapas e 10 no job direto 0.48.1), [publicação 51806387496](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51806387496). JAR 10.423.553 bytes, SHA-256 `dea6a91a725ecea65a563d792c194a8a7d6332033af6521881234f35d3cc8c7e`, idêntico ao artefato da CI; 1.783 entradas ZIP íntegras. Cliente gráfico, FPS, duas pessoas reais e launcher Windows permanecem pendentes.

- UI e backend das operações existentes, com confirmação de alvo/argumentos e nonce autoritativo; uma resposta indeterminada exige STATUS antes de nova mutação.
- Roteiro de 80 pontos com objetivo, ângulo e validação de sessão, piso, colisões e permissão; não abre mundos nem concede progresso.
- Códigos de vistoria, tradução PT-BR/EN-US e compatibilidade de protocolos explícita; preserva conteúdo e saves da 0.55.0. CI cumulativa e validação do JAR aprovadas.

## Publicada — 0.55.0: O Estalo + Ascensão Suprema

- Pactos e defesas adaptativas, provas independentes, poses e sinais privados.
- Titã e Manopla no altar, projeção pessoal opcional local.
- Correções de lease, recepção de estado e legibilidade.
- [Release normal 0.55.0](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.55.0), commit `2fc9cb1df19e157e7c2b22434d6eaf9506ba3b29`; [CI cumulativa main 51730223541](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51730223541) (56 etapas no job principal, job de migração direta 0.48.1 e regressões aprovados), [publicação 51740424603](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51740424603). JAR de 10.338.080 bytes, SHA-256 `1a4efcb256248818e56605b384bd496dc64788a59e9c4aa131e16840b57cb010`, CRC, versão e manifesto verificados; idêntico byte a byte ao artefato da CI. Protocolo 41. Cliente gráfico, FPS, duas pessoas reais e launcher Windows ainda não validados.

## 0.54.0 — O Estalo (checkpoint interno verificado, incluído na 0.55.0)

- Articulação do Estalo no modelo original, sincronizada ao contato de tick 18.
- Efeitos privados por recibos de coleta DERIVED e remoção real, com limites e cancelamento; sem alteração de alcance, cooldown ou recompensa.
- Protocolo 40, redução de movimento e preservação das técnicas individuais. Checkpoint interno 0.54 verificado: commit `c7d00d94da22a7b35e10d2b362019dc84d0c7e47`, tag `qa/mineflux-0.54.0-verified`, CI da branch exata [51651314998](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51651314998) (todas as etapas aprovadas), gate de tag 51665254317. JAR 10.176.978 bytes, 1.681 entradas ZIP únicas, CRC/manifesto/versão conferidos e SHA-256 `ba2a243af49913d51eb384b8a86108564c7bd1be95f6dae55beb2de10c882037`. Sem release pública 0.54; sua entrega foi incluída na release normal 0.55.0 após CI integral. Cliente gráfico, FPS, duas pessoas reais e launcher Windows permanecem pendentes.

## Publicada — 0.53.0: Prova Infinita

- Meridiano Partido: ambiente próprio, escolha de rota, puzzle de energia e êxodo com eco.
- Especializações opcionais e selos de travessia separados da Prova clássica; nenhuma recompensa econômica adicional.
- Protocolo 39; Gradle, JAR, 50 etapas da CI cumulativa main e servidor dedicado aprovados. Validações gráficas, humanas e launcher pendentes. [Contrato](docs/PROVA_INFINITA_053.md). [Release normal](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.53.0).

## Candidata publicada — 0.52.0: Guardiões do Infinito

- Seis guardiões físicos e opcionais, com dois estilos e dois estágios de prova por Joia, usados por jogadores com especialização legítima.
- Arena existente e digest do Santuário preservados, entidade temporária não salvável, sessão exclusiva e entrada voluntária; nenhum dano ao visitante, loot ou alteração do terreno.
- Medalha idempotente por Joia em registro separado, exibida no painel; nenhum FC, XP ou recurso. Modelos articulados próprios e avisos legíveis.
- Protocolo 38. CI main 51470766780 aprovada (Gradle/JAR, servidor/transição 0.51 e regressões cumulativas), JAR publicado e conferido. Cliente gráfico e multiplayer humano não validados.

## Candidata publicada — 0.51.0: Santuário Cósmico

- Distrito próprio acessado via Nexus, 21.219 blocos em geração incremental protegida; seis câmaras, 24 superfícies, altar e arena. Nenhuma sobrescrita de Nexus antigo.
- 12 especializações legítimas, testemunho, inscrição, treino e prova por Joia; escolha exclusiva com confirmação e persistência separada. As variantes modificam as técnicas individuais, preservam as sinergias da 0.50.
- 48 modelos, quatro fases confirmadas pelo servidor, bancada revisada e efeitos limitados para PCs modestos.
- Novo protocolo 37. CI e JAR oficiais verificados; sem teste gráfico, FPS ou multiplayer humano.

## Em validação — 0.50.0: Sinergias do Infinito

- Colapso Cósmico (Poder + Espaço): marca uma veia e rompe somente rocha comum entre extrações confirmadas.
- Paradoxo Temporal (Realidade + Tempo): retorno seguro após coleta, sem recuperar itens ou tempo de rodada, com um refino futuro.
- Legião Espectral (Alma + Mente): marcação, consentimento da dupla, revezamento e até três pulsos de energia.
- Ruptura do Universo (Poder + Espaço + Realidade): travessia deliberada, escolha de retorno ou colheita, falha limitada e refino 1:1.
- Servidor define alvos e sessões, revalida terreno, alcance, empréstimo e participante; cancelamento preserva recarga. 31 demais combinações mantêm X tradicional. Protocolo 36.
- Suite Java e traduções passaram; compilação, fixture NeoForge, migrações cumulativas e JAR da revisão pendentes. Sem cliente humano, FPS ou launcher validados.

## Em desenvolvimento — 0.49.0: Domínio das Seis Joias, jornada e frentes de lavra

- R1: navegação de distritos por footprint, mapa consultável, atalhos remapeados e leitura explícita dos requisitos de talentos.
- Nexus: versões 40 (legados, deltas conservadores) e 41 (mundo comprovadamente novo, passarela estrutural). Mundos novos: no distribuidor leste, siga o piso até a Árvore; a passarela continua pelos oito mostruários até a Galeria. Em Nexus já visitado, a doca e a alameda recebem correções; a passarela não é construída sobre o save antigo.
- R2: oito galerias de extração distintas sob a triagem, retornos sinalizados, minérios e regras anteriores preservados nos testes geométricos.
- Manopla: seis técnicas especiais com uma Joia preparada de patente 2 ou maior, ativáveis por Z remapeável ou J. Compartilham recarga e limites das ações anteriores; sem reversão de inventário, duplicação ou acesso a salas alheias.
- Apresentação: Manopla original e efeito Tempo mantidos; recibos espaciais e sons confirmados, respeitando movimento reduzido.
- A versão ainda exige Gradle, CI, validação da geometria e migrações finais. Cliente gráfico real, FPS, duas contas humanas e launcher não foram validados. Protocolo 35 exige atualizar clientes e servidor juntos. [Critérios](docs/ENTREGA_CONJUNTA_049.md).

## Candidata 0.48.1 — Onda de pendências P0–P3 (23/12/2026)

- P0: fixtures de migração 29–38 agora abrangem sentinelas de adição, substituição, remoção e 27 posições do baú; recuperação cobre metadado explicitamente zerado, arquivos e links, e reabertura.
- P1: teste de cancelamento bilateral e resgate de duas mochilas; poda não conta JAR de backup truncado como reserva e consulta release antes da limpeza.
- P2: NPC de progressão persistido é reconciliado na posição nominal somente se identidade e destino forem seguros; não reescreve o terreno.
- P2/P3: direção da mina sem minimapa, instruções de Veia sem duplicação, revelação estática para movimento reduzido, menu Desempenho sem sobreposição na geometria testada e guia com tecla remapeada.
- Resultados e limites em docs/REVISAO_PENDENCIAS.md; candidata sujeita aos gates de CI; não é versão estável.

## Candidata 0.48.0 — Operação Diagnóstico Total (22/12/2026)

- T-01 reclassificado como não reproduzido: o construtor de `ProgressionData` já remove ranks inválidos dos nós conhecidos; nenhum consumidor alcançável identificado contou rank zero.
- T-04: descoberta secreta exige agachamento e posição deliberada; raio reduzido de 3 para 1 bloco. Sem playtest, não ampliar para raio 2.
- Migração do Nexus v29–38 e bloqueio de reconstrução com metadados ausentes já constam no código da base. Migração e recuperação nesta rodada: **NÃO EXECUTADO: depende de runtime NeoForge**. Preservação de blocos e baús na candidata ainda não foi confirmada.
- Resgate de mochila cheio não depende mais de estado de poder cósmico.
- NPC de progressão separado do ponto de chegada da Evolução.
- Descoberta de recompensas secretas exige agachar dentro da área exata; o valor de 5.000 FC da descoberta existente foi preservado.
- Convites de dupla são cancelados quando o participante sai ou fica indisponível.
- Atualizador poda transações antigas concluídas, sem criar lock quando não houver candidato; preserva pendências e pelo menos três backups de sucessos conhecidos quando disponíveis.

- Seis auditorias e revisão cruzada: Nexus, minas, progressão, arte/UX, engenharia e inspeção independente. Reproduzidos dois caminhos de perda de blocos e saída física inacessível na mochila cheia; a hipótese de rank zero foi posteriormente reclassificada como não reproduzida.
- Corrigir os P0/P1 antes de promover a candidata; conservar metadados e dados válidos, manter grandes alterações de mapa somente como propostas. Mover a distribuição do JAR de CI para depois dos testes de migração e recuperação. [Relatório](docs/DIAGNOSTICO_TOTAL.md).
- Capturas do cliente, validação do atualizador no launcher e multiplayer real ainda pendentes. O roadmap Legado do Infinito não foi descartado.

## 0.48.0 · Correções de apresentação após teste do responsável

- Não equipar visualmente a Manopla em estágio zero, inclusive em minas e observadores. A vitrine J e aquisição real permanecem.
- Substituir o transporte decorativo suspenso da praça por uma talha compacta vinculada à viga real da Doca do Mercado; reposicionar e reduzir a Fundição da Ferro em nicho da parede, com régua preservada. Culling acompanha as novas posições e usa luz local.
- Correções de visual, sem alteração de save, economia ou regras do mundo. Auditoria mais abrangente do mapa continua pendente.

## 0.48.0 · Atualizador do MineFlux (candidata em integração)

- Detecta releases oficiais no menu inicial e apresenta confirmação explícita; o download só começa depois de Sim.
- Validação de tamanho, SHA-256 e metadados do mod, staging separado e substituição apenas após o processo do Minecraft sair, com backup.
- Reabertura segura pelo launcher reconhecido ou instrução para reabrir manualmente; não atualiza automaticamente o servidor nem os saves.

## 0.48.0 · Renascimento da Manopla (R5 em integração)

- Direção das Joias reformulada com referências cinematográficas verificáveis; materiais e planos orientados específicos, não apenas variações de cor.
- Liga os efeitos de Realidade/Alma/Mente aos recibos de extração confirmados; ajusta a orientação da fratura de Poder à face verdadeira.
- Preserva o modelo original da Manopla e as regras atuais; a candidata ainda aguarda validação.

## 0.48.0 · Renascimento da Manopla (R4 em integração)

- Preserva modelo original e articulações da R3, reformula a apresentação dos poderes em campos de energia tridimensionais com carga, impulso e dissipação.
- Candidatura local, ainda não publicada.

## 0.48.0 · Renascimento da Manopla (candidata R3 em integração)

- Direção artística corrigida após rejeição da R2: restaurar o modelo e textura originais da 0.47, conservando sete etapas e encaixes físicos.
- Falanges articuladas independentemente, gestos específicos das seis Joias e contato físico no Estalo; energia ligada aos engastes reais, áudio sincronizado por tick e reflexo próximo para observadores.
- Corrigido atraso de impacto quando uma combinação inclui poderes já gastos, preservando recarga e custo.
- Candidata ainda em desenvolvimento, não anunciada como release.

## 0.48.0 · Renascimento da Manopla (candidata R2)

- R2 substitui R1 rejeitada: sete estágios com armadura de bronze, ouro e aço escuro, seis engastes, cristal central maior e silhueta evolutiva.
- Coreografias com preparação, ataque e recuperação e assinaturas 3D distintas por Joia; vitrine hexagonal responsiva de inspeção. Mantém as regras econômicas e de mineração.
- Melhorias de leitura no painel J, gesto confirmado, feedback de preparação e HUD contextual de recarga; opção de movimento reduzido.
- Projeção cosmética articulada em terceira pessoa com snapshot mínimo por jogador rastreado; protocolo 33, cliente/servidor devem ser atualizados juntos.
- Cota de traços da Manopla por tick, novos testes de leitura, estado, rig, distribuição de partículas e validador dos 40 modelos.
- Progressão, poderes existentes e recursos anteriores permanecem; CI, migração e aceite visual/multiplayer ainda pendentes nesta candidatura.

## 0.47.0 · Dupla privada e administração

Convites por nome no Guia e em K com aceite, recusa, cancelamento e expiração. Comandos administrativos para nível, XP, mochila, arsenal, saldo, minas, joias e consulta.

## 0.46.0 · Fundição

Entrada opcional de dois jogadores nas oito minas, proteção contra dano entre jogadores, régua de mochila em Ferro, prensas, transporte do Nexus, picareta tridimensional e fragmentos.

## 0.45.0 · Primeiro pulso

Indicador de tempo para o primeiro cristal e comparação de capacidade e preço na dica de melhoria. As duplas ficam bloqueadas até o nível 41, inclusive em perfis antigos. Nenhum equipamento é removido.

## 0.44.0 · Ressonância

Pulso inicial, Choque térmico, Colapso gravitacional, Prisma e Erupção de pressão. Adicionamos marcador 3D, eco do parceiro, fragmentos, recuo do canhão e traduções PT/EN. Protocolo 31.

## 0.43.0 · Impacto da manopla

Poder e Estalo têm carga e disparo antes da onda. A Mente lança as projeções da mão. Coletas manuais sem joias, com Alma ou Realidade geram trilhas de retorno. Protocolo 30.

## 0.42.0 · Gestos

Adicionamos dedos articulados, gestos por joia, rotor de plasma e mandíbulas móveis. A rede passa ao protocolo 29.

## 0.41.0 · Dominação Mental

Substitui a indicação de coordenadas por Dominação Mental. Níveis 1 a 5 invocam uma a cinco projeções. Inclui gesto de dois dedos, fios e faíscas douradas e seleção do arsenal adquirido.

## 0.40.0 · Ascensão Infinita

Adiciona Ascensão Infinita, seis selos de minério, cinco níveis por joia, menu 3D, 41 seleções, Estalo e prestígio. Ondas limitadas a seis alvos por tick. Registro do canhão e demais ferramentas preservado.

## 0.39.0 · Aurora

Integra 875 cubos, seis atlas e oito amostras por ferramenta. Clareia 33 arquivos de texturas de bloco, muda o horário fixo do Nexus e centraliza a câmera da prévia. Sem troca de IDs ou alterações na economia.

## 0.38.0 · Estratos

Acrescenta 350 posições ao Nexus, semente local, relevos cenográficos nas oito minas, 13 texturas de serviço, acessórios, luzes e verificação de maestria simulada. Mantém protocolo e custos. [Escopo e testes](docs/ESTRATOS.md).

## 0.37.0 · Ritmo da Mineração

- Nova aba Ritmo em Talentos com taxas de XP e coleta, histórico da conexão e previsão de níveis.
- Corrigido o arredondamento que dava nove alvos ao serviço com Fratura I e criava corrente sem Extrator. A trilha Poder agora exige equipamento especializado. Os percentuais dão chance de até dois alvos adicionais.
- Varredura exige 100 quebras manuais com coleta por ferramenta. Oficina e conjuntos salvos respeitam a regra. Propriedade e maestria anteriores são preservadas.
- Vulcânica com corte progressivo de cinco a nove alvos, até 13 com bônus. A Torre e Os Enamorados somam até quatro alvos à respectiva ferramenta. Detonação passiva alcança as seis faces. Corte, corrente, detonação e atração dividem o teto de 18 vizinhos únicos.
- Treino, Álbum e prévias atualizados em PT-BR e inglês. XP por unidade, preços, metas de nível, recibos e protocolo 26 preservados.

## 0.36.0-living.3 · Raízes Vivas

- Raízes cruzam juntas das lajotas, entram na rocha e descem da borda. Bacia rasa contida e folhas esparsas sob a copa.
- Um único cubo desce à chegada e o pulso se move da árvore pelo piso. Sem efeitos em loop por permanência.
- Layout 38, migração conservadora com instantâneo do layout 37.

## 0.36.0-living.2 · Nexus Vivo (19/12/2026)

- Troca de jargões e nomes vagos em PT-BR: Mestre das Cartas, Pavilhão das Cartas, Baralho, Conjuntos salvos e Preparação da Mina.
- Chaves identificam o portal; suportes identificam a ferramenta. Inglês, IDs, regras e layout preservados.

## 0.36.0-living.1 · The Living Nexus (19/12/2026)

- Árvore da Vida na chegada, silhuetas por distrito, portais com amostras de campo e novos detalhes de serviço.
- Um único cubo âmbar na árvore nova; ambiente local usa os limites e a opção de movimento reduzido.
- Placas de história com formas distintas. Preservados textos e gatilhos de estações, preços, progressão, minas e protocolo.
- Migração do Nexus para layout 37, com máscara exata do Garden 2 (36). Comparação na mesma câmera a partir do gerador.

## 0.35.0-garden.2 · Nexus florido (19/12/2026)

Candidata local sobre a 0.35.0. Layout 36, jardins, circulação e estações físicas. Próximas entregas em ordem de prioridade — validar migração e multiplayer, medir desempenho, testar serviços sem textos e completar interiores, sinalização, santuário e minas. Consulte a [auditoria por área e o roteiro de testes](docs/NEXUS_FLORIDO.md). Use uma cópia do save. A versão 0.35.0-garden.1 foi um protótipo visual substituído por esta candidata.

## 0.35.0 — Interface em Foco (2026-12-19)

- PT-BR como padrão do MineFlux; menu M alterna para inglês com preferência local independente do Minecraft.
- Mina: cronômetro e mochila no topo, extração prioritária e poderes/recarga apenas quando úteis, sem Frenesi duplicado.
- Nexus: cartão único de navegação com minimapa e régua de XP quando couber; interação contextual única. Árvore de talentos e maestria da Oficina mais legíveis.
- Nomes de cartas, avisos de treino e revelações traduzíveis; separador numérico segue o idioma do mod nas telas revisadas.
- Sem mudanças de mapa, economia, formato de save ou protocolo 26.

## 0.34.0 — Pulso da Ferro (2026-12-19)

- Resposta curta à primeira coleta aceita em cada rodada da Ferro.
- Pistas discretas no pórtico e guindaste para o jogador com bônus pendente da Veia.
- O Mercador oferece Ver achado: testemunho opcional, pulável, resultado imediato com movimento reduzido. A cena não vende nem muda a recompensa.
- Sem mudanças de blocos, economia, formato do perfil ou protocolo 26.

## 0.33.0 — Expedição do Nexus (2026-12-19)

- O Guia abre com um resumo da etapa atual, mantendo acessíveis a rota detalhada e as abas Mina, Cartas e Notas.
- O briefing da Ferro facilita voltar à escolha sem atrapalhar a seleção. O HUD usa os atalhos configurados para consultar o recibo e a saída.
- Depois da venda, o recibo distingue comparar melhorias, voltar à mina e planejar o próximo acesso.
- Consolida 0.25–0.32: primeira expedição, escolhas de extração, ferramentas e Arcanos, pós-venda, interface compacta, retomada e briefing. A planta aberta da 0.24.0 permanece.
- O [roteiro cumulativo](docs/EXPEDICAO_NEXUS_033_QA.md) cobre instalação e aceite. Sem alteração de geometria, economia, saves ou protocolo.

## 0.32.0 — Briefing da Mina (2026-12-19)

- Guia e Operador deixam claro como iniciar a Amostra sem confundi-la com a ida padrão ou com uma oferta de Veia. Consultar a opção não inicia nem gasta.
- A borda e o HUD indicam a ação pertinente ao estado do desafio. A próxima faixa da Amostra é uma sugestão; a ordem não é obrigatória.
- Saída e recibo distinguem coleta base, selo da Amostra e bônus físico da Veia. Um objetivo não substitui o outro.
- Mapa, recompensas, formato dos saves e protocolo 26 permanecem iguais.

## 0.31.0 — Cartas em Campo (2026-12-19)

- O Guia apresenta os Arcanos da expedição e os atalhos configurados. Pavilhão e Álbum distinguem coleção, cópia equipada, prévia para a próxima rodada e efeito sujeito a condição.
- Na mina, o HUD usa o poder indicado pelo servidor para a rodada atual. Alternar um poder dá retorno explícito sem ativá-lo nem gastar energia.
- O recibo mostra o fator registrado da venda e distingue aquilo que não foi medido por carta. Preços atuais não reconstroem valores históricos.
- Sem mudança de cartas, probabilidades, resgate, nível, geometria, save ou protocolo.

## 0.30.0 — Retome a Expedição (2026-12-19)

- M e o Guia retomam a etapa pelo estado recebido, sem criar um objetivo persistente. O HUD de ajuda pode orientar também sem minimapa, respeitando as preferências do jogador.
- O Operador mostra a próxima meta sem trocar uma seleção manual. Pontos de orientação da Doca e Galeria distinguem os impedimentos e a ação disponível sem alterar a planta.
- Abrir o recibo a partir da Doca permite voltar ao balcão. O envio de venda não presume sucesso e o valor histórico continua separado da próxima mochila.
- Reconexão sincroniza sem abrir o recibo. Uma abertura em espera não sobrevive a troca de ID ou fase nem toma o foco de outra tarefa. Nenhuma venda, compra ou entrada passa a ser automática.

## 0.29.0 — Sessão sem aperto (2026-12-19)

- Guia e menu M paginam conteúdo e destinos em janela pequena; a tecla de página não aciona o destino. O foco continua visível também sem distinguir a cor.
- O minimapa prioriza o nome e o símbolo do destino e libera espaço para o placar; durante a extração, a orientação vem antes dos detalhes.
- O Operador separa seleção, desbloqueio e entrada. Ao sair da cotação, o foco retorna à seleção, não ao botão que inicia rodada.
- Recibo e comparação da Oficina mantêm resumo, custos e detalhes acessíveis em painéis compactos, sem alterar as regras de venda, compra ou equipamento.
- O verificador de localização impede chaves duplicadas, ausentes ou argumentos incompatíveis entre PT-BR e inglês. Continua no protocolo 26.

## 0.28.0 — Da Doca à Próxima Mina (2026-12-19)

- O recibo e o Operador distinguem mina aberta, desbloqueio disponível e falta de nível ou saldo. O custo mostrado vem do servidor, e vender, desbloquear e entrar continuam ações separadas.
- A Doca dá acesso ao planejamento depois da venda. A Galeria indica a aproximação da próxima mina sem empurrar o jogador pelo portal. Ainda é possível escolher outra mina ou repetir uma rodada.
- Portais explicam o impedimento sem insistir no mesmo aviso a cada passagem de tick. Preços, níveis, recibos e saves mantidos.

## 0.27.0 — Escolhas da Oficina (2026-12-19)

- Depois da venda, o Guia pode marcar Oficina, Curador ou Galeria de Portais no mapa, sem comprar, equipar ou transportar o jogador.
- O recibo compara o espaço da mochila com e sem a melhoria, usando os atributos e o baralho previstos para a próxima rodada, e mostra custo ou saldo faltante.
- A Oficina compara a ferramenta e seus módulos antes da compra ou evolução. O Curador apresenta o impacto de cartas e builds sem aplicá-las na prévia. Efeitos condicionais não contam como ganho garantido.
- Protocolo 26: use a mesma versão no cliente e no servidor. Sem alteração de saldos, receitas, custos, geometria ou formato dos saves.

## 0.26.0 — Rota de Extração (2026-12-18)

- O HUD avisa quando o tempo de rodada está curto, a mochila efetiva lotou ou a Veia já pode render bônus. Distingue o progresso da Amostra do prêmio da Veia. A margem de 12 segundos é um aviso, não uma estimativa de trajeto.
- A orientação usa a câmara atual e o alvo da rodada, incluindo a saída física. H, Guia e recibo oferecem opções de saída antes de encerrar; voltar à mina não encerra nem vende. O pedido manual fica vinculado à rodada mostrada.
- A Veia e a Amostra dão retorno sobre qual ação falta, sem prometer valores ou esconder a coleta base. Geometria, pagamentos e formato do save mantidos.
- O protocolo passa a 25; no multiplayer, atualize cliente e servidor juntos.

## 0.25.0 — Primeira Expedição (2026-12-18)

- O Guia mostra a próxima parada conforme a dimensão e o estado da rodada; o minimapa diferencia ida ao Ferro de retorno à doca com traço e marca próprios.
- Os pedestais indicam onde abrir o pacote, quando aguardar a revelação e qual opção está em foco. O envio de ação usa a mesma regra do servidor.
- O recibo informa o valor exato da venda e vincula a ação ao recibo mostrado. Ir à Doca não vende. O fim da rodada pela tecla explicita a diferença da saída física para o bônus da Veia.
- Conserva a planta do Nexus e das oito minas e adiciona regressões de primeira sessão, perfil sintético e economia sem alterar os valores.

## 0.24.0 — Nexus de Portas Abertas (2026-12-18)

- Recria a planta do Nexus: praça de chegada, setores de uso e percurso de serviço se conectam sem repetir a malha antiga de pontes.
- Abre um pavilhão para o Curador, três pedestais de revelação e expositores livres para os 22 Arcanos.
- Cria a doca de triagem do Mercado, com caminho próprio de venda ao voltar da mina. Atualiza a orientação do retorno e o minimapa.
- Adiciona migração conservadora para o Nexus v35 e validações de circulação, alcance e preservação de alterações no mundo. Não mexe no layout das oito minas.

## 0.23.0 — Ritmo do Nexus (2026-12-18)

- Melhora o ganho de XP por unidade sem mexer nos limiares nem no XP salvo. Na Magma, o extra de conclusão é proporcional ao tempo válido e não pode ser repetido fechando cedo.
- Ajusta valores padrão de acesso a Abissal, Cósmica e Fluxo; o Fluxo passa de 2,75× para 3× no fator padrão. Não sobrescreve valores de servidor já salvos.
- Suaviza o limite das combinações extremas de venda sem remover a multiplicação até 18×. A Roda da Fortuna volta a ganhar efeito com evolução e duplicatas, limitada a 45% na janela aplicável.
- Faz a Cabeça de Varredura sozinha cortar em linha; uma área preexistente continua quadrada. Inclui a mesma regra no núcleo do treino.
- Antecipa o alerta na Ferro; mantém duração e cadência do pulso, e usa ticks reais no prazo para aceitar a Veia.
- Acrescenta bateria comparativa com as mesmas sementes, incluindo checagem da geometria do Nexus e das oito salas/poços.

## 0.22.0 — Rotas de Ferro (2026-12-18)

- Separa o próximo passo após a venda de Ferro em ações de mochila e portal de Cristal, usando saldo, custos e nível já sincronizados.
- Introduz a decisão opcional da Veia Instável na Ferro: extração física para o bônus, sem retirar o minério da coleta padrão.
- Introduz a Amostra Estratificada, uma visita a três faixas do poço com reconhecimento no recibo e sem prêmio monetário.
- Acrescenta marcas físicas nas cabeceiras entre Terminal, Mercado e Oficina e liga Oficina e Ferro com o Ramal Interrompido.
- Presets novos guardam módulos; presets antigos permanecem legíveis e não modificam módulos ao aplicar.
- Mantém migração diferencial do Nexus, agora v34, e testes isolados de v29 a v33. Não inclui alteração de launcher ou de saves pessoais.

## 0.21.0 — Veios do Nexus (2026-12-18)

- Integra as seis áreas do Nexus à rocha com fundações distintas, cortes, contrafortes e cabeceiras para as dez pontes.
- Cria escarpas e estratos que atravessam a caverna; nas minas, mantém a rocha cênica atrás da guarda e a boca central visível.
- Substitui a seção comum das minas por pedreira em bancada, geoda, garganta de forja, geleira fraturada, casamata, ruína abissal, observatório e fenda geológica. Preserva poço, escadas, saída, guarda, mineração e progressão.
- Revê acabamento, luz e narrativa ambiental sem adicionar entidades, comportamento de NPC, shaders ou processamento por tick.
- Mantém migrações versionadas e validações no mundo de teste descartável.

## 0.20.0 — Travessia (2026-12-18)

- Redesenha a transição da ponte sul para a praça e abre dois pontos laterais de observação, sem mover o spawn.
- Adiciona uma onda violeta ascendente na malha da Fenda. Respeita distância e intensidade dos efeitos; não usa novas entidades, câmera forçada ou tremor.
- Distingue ida e volta na ponte leste, com trilhos, glifos replicados nas soleiras e oito símbolos visuais nos portais.
- Muda o enquadramento de chegada nas oito minas para dar leitura à máquina, à geoda, à forja, à geleira, aos silos, à ruína, à lente e à fenda original sem ampliar a caixa.
- Substitui os dois sons genéricos e a rajada genérica da entrada por uma assinatura por mina, no canal Ambiente, e pela identificação da mina.
- Atualiza Nexus v32/minas v7. Mantém migrações diretas de v29, v30 e v31, com três inicializações isoladas por origem. A CI verifica IDs/propriedades do conjunto de blocos das oito câmaras no NeoForge sem escrever nas minas.

- Reutiliza o grave de bloco musical na Abissal, compatível com o mapeamento 1.21.1.

## 0.19.0 — A Fenda (2026-12-18)

- Troca o reator simétrico por duas pinças estruturais assimétricas e uma fenda violeta inclinada de 19 blocos, sem reaproveitar a leitura de um anel suspenso. Os cinco acessos permanecem.
- Reprojeta a chegada e o terminal com oito portais de silhuetas altas, pórtico e salão, mantendo os gatilhos, entidades e conexões.
- Reforça o horizonte com pórtico de montagem, guindaste de carga, vitral de ampulheta e arboreto elevado, sem alterar âncoras dos distritos.
- Todas as minas ganham palcos de 41 × 41 e 37 blocos de altura: máquina de escavação, geodo, forja, geleira rompida, silos de contenção, ruínas abissais, observatório e fenda original. Mantém o poço de 17 × 17, dois acessos de escada, saídas e minérios.
- Atualiza Nexus v31 e minas v6. Compara snapshots distintos v29/v30 na migração direta, guarda a rota histórica para instalações anteriores e não muda inventário, saldo ou progressão.

- Corrige prefixo duplicado nos blocos próprios da Fenda, detectado na primeira migração da CI. Valida identificadores emitidos pelo Nexus e pelas minas.

## 0.18.0 — Nexus Reforjado (2026-12-18)

- Reconstrói a praça do reator com quatro torres estruturais, um aro de contenção, núcleo suspenso mais compacto e balizas âmbar.
- Recria a oficina em linha de montagem, o mercado como cais de carga, o arquivo arcano e o santuário de evolução. Mantém NPCs, vitrines, segredos e interações.
- Redesenha os oito portais com molduras distintas, identificação e marcações de retorno sem alterar seus gatilhos.
- Substitui a arquitetura das oito minas por pátio de escavação, catedral geódica, fundição, estação congelada, laboratório, escavação de arcos, observatório e reator original. Conserva as duas escadas, o poço de 17 × 17, a saída, os minérios, os tempos e o desbloqueio.
- Corrige o identificador do minério de quartzo na mina Cósmica para o bloco vanilla, sem mudar a distribuição.
- O Nexus passa do layout 29 para o 30 e as minas do 4 para o 5. A atualização do Nexus v29 compara blocos por posição e não sobrescreve entidades de bloco nem construções reconhecidas como diferentes.
- Mantém jogador, inventário, economia e progressão separados do layout e preserva o fluxo de geração das câmaras por rodada.

## 0.17.0 — Descontinuação do MineFlux Launcher (2026-12-14)

- Removidos launcher próprio, configurador externo de pré-inicialização, automação Mesa/Java/Prism/mods e workflows/testes exclusivos; removida tarefa `performanceTest` do launcher. O mod Java, menu Desemp., cliente e servidor NeoForge, migração de saves e CI principal permanecem. Nenhum mundo ou arquivo local foi apagado. Histórico mantido. CI/JAR e teste real pendentes.

## 0.17.0 — Correção de overlays gráficos do JDK (candidato, 2026-12-14)

- Ignora dxil.dll e demais overlays gráficos antigos conhecidos no bin ao preparar cópia isolada do Java, inclusive links quebrados. Mantém verificação de links e usa somente o novo Mesa verificado, sem modificar o JDK original. Teste de regressão adicionado; CI e execução real pendentes.

## 0.17.0 — JDK isolado com links internos (candidato, 2026-12-14)

- Substitui rejeição indiscriminada de links por cópia segura de destinos internos do JDK. Resolve aliases do diretório raiz, impede links externos e ciclos, preserva JDK original e cache Mesa. Testes de junções Windows adicionados; validação real pendente.

## 0.17.0 — Extrator LZMA portátil (candidato, 2026-12-14)

- Corrige erro LZMA codec is unsupported do tar do Windows 10 usando download automático do 7zr oficial 26.03 com SHA-256 fixado. Extrai DLLs x64 sem exigir instalação global. Mantém pacote Mesa verificado e adiciona teste de extração LZMA na CI. Validação real pendente.

## 0.17.0 — Correção do Mesa automático (candidato, 2026-12-14)

- Retira download, diagnóstico, extração e preparação da thread da janela; mostra progresso e resultados. Baixa para disco, valida e preserva pacote, extrai DLLs automaticamente via tar ou 7-Zip instalado e prepara Java isolado. Fallback automático configurável, sem seleção manual de DLLs. CI e teste real pendentes.

## 0.17.0 — Mesa3D sob demanda (candidato, 2026-12-14)

- Integra fallback Mesa ao launcher sem Python: download versionado e verificado da release original, extração seletiva x64, cache, teste WGL e preparação de Java isolado. GPU nativa permanece preferida; confirmação do usuário antes do download; opção manual preservada. Não inclui binários no JAR. CI e teste real pendentes.

## 0.17.0 — Correção WGL e Java (2026-12-14)

- Corrige captura de saída/código WGL, explicita P/Invoke Unicode, adiciona compilação C# à CI e testa Mesa original antes da cópia. Busca JDK21 x64 automaticamente e aceita pasta bin ou raiz. CI e teste real pendentes.

## 0.17.0 — Correção do launcher Windows (2026-12-14)

- Corrigida corrupção do script PowerShell que impedia a abertura: removidas duplicações, restaurada verificação do manifesto por linha e mantidas seleção Mesa e entrada sem Python. CI Windows e teste real pendentes.

## 0.17.0 — Launcher Windows sem Python (candidato, 2026-12-14)

- Atalhos do jogador passam a PowerShell/WinForms; diagnóstico WGL em C# isolado. Perfis, heap, downloads com verificação, build local, backups e importação de mundos; autenticação continua Prism.
- Opção experimental Mesa: cópia exclusiva do JDK21, DLLs x64 locais confiáveis e teste llvmpipe, sem tocar drivers do Windows. Sem redistribuição de DLLs. Configurações do MineFlux via tela Java. Python legado não é acionado pelo jogador; modo de teste da PR #44 preservado no frontend legado. CI Windows e teste real pendentes.

## 0.17.0 — Launcher: teste NeoForge (candidato, 2026-12-14)

- Adiciona `runPerformanceTest` autenticado via DevLogin, com heap e pasta de teste independentes, sem alterar o `runClient` convencional nem o modo Prism. Interface permite testar o código-fonte com perfis e mods elegíveis, restaurar e importar cópias dos mundos. Console Gradle separado. Nenhuma alteração de autenticação ou mecânicas. CI e teste real pendentes.

## 0.17.0 — MineFlux Launcher (candidato, 2026-12-14)

- Nova entrada `MINEFLUX.cmd`, interface Windows com JOGAR, atualizar/reparar código local, diagnóstico, quatro perfis, instalação do motor Prism, conta Microsoft, importação de mundo e restauração. Instância dedicada fora do checkout. O Prism instala dependências e mantém autenticação oficial; não distribui cliente alterado.
- Integra detecção OpenGL/heap e mods opcionais existentes, backup e validação do JAR local. Sem alteração de mecânicas, layout ou versão. Atualização remota de releases, Mesa automático e testes reais pendentes; CI Python e JAR exigidos antes de merge.

## 0.17.0 — MineFlux Performance (candidato, 2026-12-14)

- Tela cliente no menu inicial e M com quatro perfis, RAM física, threads, renderer/OpenGL e heap ativo. Mínimo reduz partículas, números flutuantes, animações Nexus, minimapa e empunhadura especial; mantém mecânicas e tutorial. Backup/restauração de valores locais; não toca saves nem configurações de servidor.
- Configurador de pré-inicialização incorporado em `tools/performance/`, com WGL, heap, mods elegíveis, configuração cliente real quando presente e backups. Mesa manual e isolado; nenhum driver substituído. Máximo automático desativado por falta de benchmark confiável. CI e teste real pendentes; não integrar antes de validação.

## Nexus v29 · Núcleo vivo (2026-12-14)

Substituímos o cristal de 641 blocos por uma gema animada sem colisão. A migração dos layouts 27 e 28 limpa a forma antiga e atualiza o polo inferior. A estrutura de contenção permanece. O brilho da gema é visual e não ilumina os blocos ao redor como as antigas lanternas internas.

## Revisão de texturas industriais e arcanas (2026-12-14)

Revisados 30 PNGs do Nexus, incluindo variantes. O cristal, as runas e a luminária compartilham um losango fendido. A oficina recebeu engrenagens com dentes chanfrados, tubos com abraçadeiras e carcaças com cantos recortados.

## Materiais do Nexus v28 (2026-12-14)

Redesenhamos 22 texturas e acrescentamos 12 variantes. O vidro da câmara perdeu a borda contínua, o cobre distingue os tubos dos conduítes ciano e a oficina ganhou grelhas esparsas. O layout permanece na v28 e a troca de recursos dispensa reconstrução do HUB.

## 0.17.0 · Nexus v28 (2026-12-14)

- Acrescentamos escarpas estratificadas, cabos nas dez pontes e coberturas com lanternins no mercado.
- A fundição ganhou um coletor de vapor e uma passarela na face sul. O cristal recebeu facetas em vidro azul e ciano, mantendo um anel e quatro pilares.
- A migração automática da v27 acrescenta 113.862 blocos e troca 392 materiais, sem remover posições ocupadas no mapa gerado. Construções manuais nas áreas do novo relevo podem ser sobrescritas.

## 0.17.0 · Nexus v27 (2026-12-14)

- O cristal cresceu de 9 para 17 blocos de altura. Quatro pilares com runas emolduram o núcleo e sustentam um único anel. A praça ganhou um emblema de picareta.
- A oficina agora recebe o jogador pelo lado da ponte do Nexus. O interior inclui três fornos com vidro, chaminés, prensa e ponte rolante. As bancadas e vitrines mantêm seus pontos de interação.
- A pedreira cenográfica e o guindaste ocupam o espaço abaixo e acima da ponte para o mercado. A galeria dos oito portais ganhou arcos interligados e o santuário ganhou uma ampulheta em mosaico.
- A migração limpa o reator da v26 e a oficina anterior. Economia, progressão, cartas e protocolo permanecem iguais.

## 0.17.0 · Nexus v26 · Reator do Fluxo (2026-12-13)

- A máquina passa de 42 para 22 blocos de altura. Quatro pilares com contrafortes sustentam um anel. A câmara tem vidro nos cantos e quatro faces abertas para o cristal suspenso de nove blocos.
- A praça ganhou cinco faixas niveladas com as pontes. Saíram as bases de lanternas e as faíscas espalhadas no ponto de chegada. Os pulsos ficam nos vãos do núcleo. A oficina e o jardim conservam suas animações.
- Corrigida a compilação do vidro com `TransparentBlock` no Minecraft 1.21.1. O ID foi mantido. A prévia inclui transparência, enquadramento do reator e vista frontal sem WebGL.
- A migração automática distingue os reatores até a v24 e o da v25. A versão do mod, os serviços, a economia, as cartas, a progressão e o protocolo permanecem iguais.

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

> Datas em `AAAA-MM-DD`, no fuso America/Sao_Paulo (UTC−03:00 em dezembro de 2026). Datas acrescentadas refletem o registro de implementação no histórico Git, não publicação de release. Para 0.4.1 e 0.5.0, 2026-12-08 é o primeiro registro encontrado no repositório (commit `ce0106f`), não a data original de criação. A 0.10.11 já consta no histórico em 2026-12-10 (commit `58fcacf`). A 0.15.1, quando presente, tem data de início do candidato, não de lançamento. Consulte o histórico do Git para os horários e commits completos.

## Arcana Luz e Sombra — etapa 2 (candidato) — 2026-12-10

Arcana Luz e Sombra — etapa 2 (candidato, 2026-12-10). TarotFarm é referência simbólica, não mecânica de obtenção. Mantidos pacotes e compras existentes. Compra ou escolha validada sorteia 97% Luz/3% Sombra no servidor; sombra pendente por ID persistida no álbum, FIFO uma por rodada, mesmo sem equipar, sem rerrolar ao trocar presets. A sombra bloqueia o bônus da carta nessa rodada (exceto poder Cósmico) e aplica penalidade por 30s. Enforcado usa a manifestação já decidida, sem novo sorteio; Roda alterna velocidade e coleta a cada 30s. Protocolo 20. Implementação inicial das 22 sombras; passivas em Luz restantes e habilidades especiais adicionais precisam revisão de balanceamento, tradução e testes. Fonte simbólica: https://tarotfarm.com.br/arcanos-maiores-tarot/ e https://tarotfarm.com.br/significados-das-78-cartas-do-tarot/. CI da etapa 1 aprovado (48626066301); etapa 2 ainda não validada.

## Arcana Luz e Sombra — etapa 1 (candidato) — 2026-12-10

Candidato Arcana Luz e Sombra — etapa 1 (2026-12-10): Enforcado (TIME) torna-se a única Cósmica, Mundo Mítica e Imperador Rara, sem alterar IDs/ordinais. Cartas até Rara não oferecem poder manual (Enamorados mantém cadeia passiva). O Enforcado usa B, 40 EN, uma vez por rodada, 10 s sem minerar; sorteio de 97% Luz (30 s de suspensão do cronômetro e coleta 3x) ou 3% Sombra (30 s de coleta 0,5x). Sua antiga extensão passiva é substituída por rendimento de +25% no nível 1, teto +40%, fora da manifestação. A mochila continua limitando a coleta. Protocolo 19. O sorteio desta etapa é na ativação, não na coleta: Tarot Farm, manifestações dos outros 21 Arcanos, animações e balanceamento integral ainda pendentes. CI, cliente e saves reais não validados nesta sessão.

## 0.15.1 — Nexus Reborn (candidato) — 2026-12-10

- Layout v10: arcos de distrito, trilhas de cor, halo do reator e cobertura do Santuário, preservando os acessos existentes.
- Álbum paginado com miniaturas maiores e prévia de arte, probabilidade exata de inclusão entre três cartas, correções de arraste e verificações locais de compra.
- Testes de probabilidade e geometria adicionados. CI e validações reais do candidato pendentes.

## 0.15.0 — Arcana Revolution — 2026-12-10

- Catálogo de 22 Arcanos com 15 IDs legados preservados; sete novos efeitos limitados e deck congelado por rodada.
- Álbum em ordem de Tarot, coleção não descoberta, probabilidade da primeira oferta, descrições e 22 mapeamentos de projeção.
- HUD recebe custo de energia real; protocolo 18. Novos testes de catálogo, efeitos e compatibilidade de IDs.
- 22 texturas aprovadas de 128×176 incorporadas ao Git, hashes verificados; tradução completa, validação visual, migração em mundo real e validações em cliente ainda pendentes. Integrado à main com CI aprovado e artefato gerado.

## 0.14.0 — Dynamic Mines — 2026-12-10

- Cristal agora alterna quatro setores por câmara em ciclos de 60 s: aviso de 4 s e ressonância de 12 s, com +20% de velocidade de quebra no setor ativo.
- Magma inicia um aviso no segundo 36 de cada ciclo; a zona quente dura 12 s após 4 s de aviso e aplica -15% de velocidade de quebra.
- Zona e ciclo são derivados do ID da rodada e ficam isolados por câmara; a regeneração do poço preserva a fase. As outras minas não recebem efeitos.
- HUD, avisos PT-BR/EN-US, som e partículas comunicam fases e setores. O protocolo de rede foi atualizado para 17.
- Sem alterações em drops, preços, capacidade, duração, recibos ou formato de saves. `CoreTest` e `gradlew.bat build` passaram com JDK 21; `gradle test` permanece `NO-SOURCE`. PT-BR/EN-US têm 400 chaves idênticas. Cliente gráfico, multiplayer, save anterior e playtest seguem pendentes.

## 0.13.0 — Advanced Arsenal — 2026-12-10

- Adicionados seis projetos permanentes: cabeça de precisão ou área; núcleo de velocidade ou venda; soquete de prospecção ou recarga.
- Projetos custam 900/1.800/3.600 FC por categoria, são comprados uma vez e instalados por ferramenta na Oficina.
- Bônus são capturados por rodada; fator de venda modular entra no recibo. Saves antigos recebem arsenal vazio e presets existentes preservam as configurações.
- Protocolo de rede atualizado para 16. Adicionadas traduções PT-BR/EN e testes puros de instalação, efeitos, persistência de configuração e recibo congelado.
- `CoreTest` passou com JDK 21 (`573.983 posições, 12.157 caminháveis`); PT-BR/EN-US têm 385 chaves idênticas.
- Corrigidas as animações para consultar `LivingEntity.swinging` após guarda de tipo. `CoreTest` e `gradlew.bat build` passaram com JDK 21; `gradle test` permanece `NO-SOURCE`. Validação visual/multiplayer e migração de save pendentes.
- Workflow de CI passa a executar também em pull requests. A exigência do check para merge depende da proteção de branch no GitHub.
- Auditoria da sprint confirmou que não há fontes GameTest/JUnit ou saves de teste no repositório; cliente, multiplayer, migração de save e playtest seguem sem validação.
- README reorganizado como guia conciso de apresentação, instalação, controles e desenvolvimento; histórico detalhado mantido neste changelog.

## 0.12.0 — Flux Builds — 2026-12-10

- Adicionados três slots de preset no álbum para salvar combinação atual de ferramenta selecionada e deck.
- Ações de salvar, aplicar e apagar são validadas pelo servidor, com controle de revisão, HUB e proximidade do Curador.
- Aplicar exige ferramenta possuída/liberada, cartas ainda possuídas e espaços disponíveis; não compra itens nem altera cópias.
- Presets persistidos no codec opcional de `CardAlbum`; saves antigos recebem slots vazios. Protocolo de rede atualizado para 15.
- CoreTest recebeu casos para revisão stale, seleção, posse, duplicação, limites de slots e preservação nos fluxos do álbum; passou com 573.983 posições e 12.157 caminháveis.
- Build Gradle executado com JDK 21, mas bloqueado por referências preexistentes a `Entity.swinging` em `GearAnimation.java` e `QuantumAnimation.java`. Inspeção gráfica, multiplayer e migração de save pendentes.

## 0.11.0 — Exponential Growth — 2026-12-10

- Evoluções repetidas da mochila e das ferramentas agora custam `ceil(P0 × 1,65^n)`, alinhadas à curva exponencial existente na árvore. O primeiro custo permanece 250 FC para mochila e preço-base do equipamento para ferramenta.
- Adicionado `tools/EconomySim.java`: modelo reproduzível da mina de Ferro, drops ponderados, capacidade, recibos, XP/recompensas e acessibilidade das primeiras compras em 10.000 cenários.
- Modelo assumido: 45 tentativas de bloco por minuto a velocidade 1,0 e 0,60 para a ferramenta de serviço. Recibo médio de 206,36 FC/rodada; não é medição em jogo.
- Preservados preços-base de venda, 12×, fatores congelados, saturação e venda única. Sem migração de save ou alteração de protocolo.
- JDK 21 portátil verificado; `CoreTest` passou. Build Gradle executado, mas falhou em arquivos não alterados (`GearAnimation.java` e `QuantumAnimation.java`) por referências a `Entity.swinging`. Inspeção gráfica, multiplayer real e save anterior ainda aguardam validação.

## 0.10.11 — Skill Tree — 2026-12-10

- Reorganizada a tela da árvore em cinco ramos: Extração, Poder, Tecnologia, Economia e Utilidade.
- Cada ramo apresenta oito nós conectados em sequência, estado visual, progresso e painel com efeito, nível requerido, custo, pré-requisito e desbloqueio.
- Corrigidas descrições localizadas da árvore que divergiam dos valores efetivos do catálogo; os efeitos mecânicos não mudaram.
- Preservados IDs e efeitos dos nós, pontos, sinergias, compras e redefinição validadas no servidor, saves e protocolo.
- JDK 21/build/testes não disponíveis nesta sessão: o Java ativo é 8 e o NeoForge requer Java 17 ou superior. A inspeção gráfica no Minecraft e a abertura de save anterior continuam pendentes.
- Próxima etapa proposta: v0.11.0 Exponential Growth.

## 0.10.10 — Quantum Shredder V2 — 2026-12-10

- Atualizados os cinco equipamentos com novos meshes/texturas Blockbench; mantido o Fragmentador Quântico V2 de 275 cubos.
- Os clips `idle`, `mining` e `charged` foram convertidos em oito poses cada, selecionadas por predicate de item. O cliente usa o modo `mining` durante a quebra válida e `charged` após `QUANTUM_PULSE`.
- A conversão para item vanilla aproxima o núcleo multi-eixo pelo eixo dominante; o BBModel completo permanece como fonte editável.
- Incluídos os BBModels e JSONs de animação editáveis em `models/blockbench/`, conversores em `tools/` e prévias em `docs/`. Os cinco modelos usam poses runtime para idle, movimento, mineração/canalização e impacto; equip/unequip ainda não têm gatilho.
- Nenhum save, recibo, protocolo, preço, atributo, multiplicador ou regra server-authoritative foi alterado.
- Verificação: build/testes não executados localmente a pedido do usuário; ficam para GitHub Actions. Inspeção gráfica no Minecraft permanece pendente.
- Próximo módulo proposto: v0.10.11 Skill Tree.

## 0.10.9 — Pickaxe Awakening — 2026-12-10

- Adicionada maestria persistente por ferramenta: blocos quebrados manualmente, unidades aceitas pela mochila e valor-base em Fluxcoins.
- A Oficina exibe os requisitos do próximo nível e pede confirmação; o servidor revalida nível e metas antes de evoluir. Partículas e som confirmam a evolução. A evolução paga original permanece.
- Metas progressivas por nível: blocos 100/350/800/1600, unidades 80/280/650/1300 e valor-base 1.000/4.000/12.000/30.000 Fluxcoins.
- Dados novos usam campos opcionais; perfis anteriores mantêm saldo, equipamento, cartas, recibos e fatores. Protocolo atualizado para 14.
- Verificação: CoreTest passou (`OK: 573983 posições, 12157 caminháveis`); build Gradle 8.14.3/NeoForge 21.1.244 passou com JDK 21 e gerou `mineflux-0.10.9.jar`. A tarefa Gradle `test` é `NO-SOURCE`; JSONs PT/EN têm 332 chaves correspondentes. Validação gráfica e leitura de save real anterior pendentes.
- Próximo módulo proposto após esta atualização: v0.10.11 Skill Tree.

## 0.10.8 — Great Rebalance — 2026-12-10

- Quebra mais lenta: fator global 0,60 nas minas (cliente e servidor), teto de 1,75× para a aceleração acumulada e Frenesi de +75% para +40%. Velocidades das picaretas reduzidas (ex.: Plasma 2,10 → 1,50; Industrial 1,35 → 1,00).
- XP por unidade passou de `5 + 4 × mina` para `2 + 2 × mina`; curva de nível `120 + 60n + 30n²`; recompensa de nível `100 + 60n + 15n²`. Simulação aponta o nível 18 em ~5 h (antes ~1 h).
- Cartas: Sobrecarga 5 → 4, Toque de Midas 1,75 → 1,5, Fluxo Infinito 10 → 6; ganho por nível de carta de 25% para 15%. A composição 2 × 2 × 3 = 12× no nível 1 foi preservada.
- Árvore e melhorias: bônus de velocidade e venda reduzidos; mochila com +48 por melhoria (antes +24), nós de capacidade 32/48 e +96 por tier (antes +64).
- Removidos os poderes que revelavam minério (Sondagem Industrial e Ressonância Cristalina). Novos: Golpe Reforçado (Industrial) e Estilhaço Cristalino (Cristalina). A sinergia Ressonância Cristalina não mudou. Protocolo 13.
- Verificação: CoreTest passou com JDK 21; `tools/BalanceSim.java` adicionado. O build Gradle/NeoForge e a validação em jogo não foram executados neste ambiente (sem acesso ao Maven do NeoForge): é preciso compilar e testar o cliente e o servidor. A calibração é de modelo, não de medição.

## Documentação — consistência 0.10.x — 2026-12-10

- Registros de 0.10.6 e da Sondagem da 0.10.5 com títulos próprios; roteiro reorganizado para incluir 0.10.6 e 0.10.7 na sequência Mining Revolution.
- Próxima versão atualizada para 0.11.0 Exponential Growth em PROJECT_STATE; referências a Prestige marcadas como substituídas. Nenhum código alterado.

## 0.10.7 — Mining Frenzy & Card Inventory — 2026-12-09

- Refeito o álbum como inventário virtual compacto: espaços de deck, coleção em grade, arraste/troca, Shift+clique, pilhas e contagem de cópias, filtros, busca, tooltip e prévia de fator/sinergia. Atalho C reconfigurável; leitura durante expedições e edição bloqueada até o retorno.
- Movimentações e remoções validadas no servidor por revisão, cópias disponíveis, espaços desbloqueados e estado da expedição. Codec persistente das cartas preservado; nenhum item de carta é criado no inventário vanilla.
- Frenesi carregado por golpe manual confirmado, com limite, combo, duração, cooldown, melhoria progressiva, velocidade real de mineração, partículas no equipamento, som e medidor HUD. Atalho G reconfigurável; ataques derivados não recarregam.
- Protocolo atualizado para 12. CoreTest e build Gradle/NeoForge 21.1.244 executados com JDK 21. Validação visual e multiplayer real pendentes.
- Próximo marco: v0.11.0 — Exponential Growth.

## 0.10.6 — Portal Gallery Scale (HUB v9 — Galeria ampliada) — 2026-12-09

- Nexus ampliado de 101×101 para 145×145 blocos.
- Oito portais reunidos em uma fileira com molduras de 11×12, aberturas maiores e displays 3D em escala ampliada.
- Gatilhos e plataformas alinhados às novas posições; corredor norte limpo de pilares que bloqueavam o acesso.
- A versão do layout subiu para 9, removendo estruturas antigas e remapeando NPCs, vitrines e projeções sem mudar perfis, minas ou recibos.
- CoreTest JDK 21 passou: 573.983 posições e 12.157 caminháveis. Build Gradle 8.14.3 passou em cópia isolada com JDK 21 e NeoForge 21.1.244; a tarefa `test` é `NO-SOURCE`. Inspeção gráfica pendente.

## 0.10.5 — Active Powers — 2026-12-09

- Poderes para as seis ferramentas evolutivas e para Fratura Sísmica, Efeito Dominó, Singularidade e Núcleo Instável.
- Energia recuperada em quebras manuais aceitas no combo, recargas independentes com bônus do Nexus e atalhos configuráveis V e B.
- Estado sincronizado no HUD pelo protocolo 11. Poderes de corte aproveitam a coleta e as proteções das câmaras existentes.

## 0.10.5 — Sondagem Industrial (registro de desenvolvimento, consolidado em 0.10.5) — 2026-12-09

Implementada a Sondagem da Picareta Industrial, com atalho, indicação do custo no HUD e resultado privado. Um aviso orienta a segurar a ferramenta da rodada na mão principal antes de gastar uma carga. Testes do núcleo verificam a preservação da sequência e o isolamento das cargas entre rodadas. O teste de servidor confirmou os avisos, o isolamento da sondagem em duas câmaras e a venda única de cada recibo no HUB.

## 0.10.4 — Visual Collection — 2026-12-09

Coletas confirmadas fragmentam visualmente o recurso aceito e atraem as partículas ao jogador. O tamanho do efeito acompanha a quantidade aceita, tem limite por evento e expansões usam intensidade reduzida. Quatro faixas de valor base recebem cores, sons e rótulos de raridade localizados. Os efeitos não criam `ItemEntity` nem drops econômicos físicos; mochila, recibo, preços, multiplicadores e saves permanecem no fluxo existente. Nenhuma mudança de protocolo ou formato de save.

Iteração visual da mesma entrega: os oito portais ganharam armações voxel 3D autorais com paletas e silhuetas próprias. Fragmentos 3D de Flux agora giram e convergem ao jogador como displays locais sem colisão. O marcador de montagem foi adicionado de forma compatível ao SavedData do HUB; os gatilhos de portal, perfis, economia e modelos existentes permanecem.

Os doze projetos editáveis do Blockbench agora incorporam os PNGs e abrem sem referências externas de textura. Adicionada a textura de brilho dos portais que faltava.

Após feedback visual, os portais foram refeitos como portais clássicos do Nether: moldura retangular de obsidiana e campo roxo pixelado central. A geometria futurista e as cores temáticas da superfície foram retiradas.

Personalização restaurada conforme esclarecimento: a forma de portal vanilla foi mantida, enquanto a moldura e o padrão/cor do campo interno voltaram a refletir o tema próprio de cada mina.

O campo interno de cada portal agora anima no Minecraft por uma folha de 12 quadros e metadados `.mcmeta`; o projeto Java do Blockbench continua exibindo seu quadro estático inicial.

## 0.10.3 — Combo System — 2026-12-09

Cada quebra manual com coleta aceita soma um passo ao combo. A janela padrão é de 60 ticks do servidor (`comboWindowTicks`). A cada cinco passos, a rodada concede uma carga, até três. Para gastar uma carga e garantir um crítico de integridade, mine um minério especial agachado com a ferramenta da rodada. A pausa encerra a sequência e conserva as cargas até o fim da rodada. Quebras derivadas e golpes parciais não avançam o contador.

## 0.10.2 — Mineral Resistance — 2026-12-09

Nos poços privados, diamante de ardósia, esmeralda de ardósia e detritos ancestrais têm 4, 6 e 8 pontos de integridade. Cada tentativa completa de quebra aplica potência. A picareta de serviço aplica 1 ponto e tem 5% de crítico. Equipamentos evolutivos aplicam 2 a 4 pontos e têm 7% a 15% de crítico conforme o nível. O crítico dobra o dano de integridade. Área e cadeia aplicam potência sem sortear críticos. A coleta ocorre pela quebra final habitual.

## 0.10.1 — Mining Feedback — 2026-12-09

Impactos usam a quantidade aceita na coleta e os fragmentos do recurso aceito de maior valor base. Diamante, esmeralda, fragmento de eco e detrito ancestral recebem brilho e som de descoberta. O envio é privado e limitado a 16 blocos, com intervalos separados para golpes, expansões e descobertas. Quatro controles independentes no cliente.

## 0.10.0 — Mining Core — 2026-12-09

Na entrada da câmara, MiningAttributes captura equipamento, progressão, sinergia e deck. MiningRound guarda os fatores do recibo no formato existente. Cada coleta aceita emite MiningResultEvent no servidor com origem manual ou derivada e quantidade efetiva. Potência, críticos e custo de energia têm valores neutros.

## 2026-12-09 — Replanejamento estratégico (documentação)

Atualização visual do HUD de jogo com cristal pixelado, coordenadas, progresso e dados da rodada.

Definida a sequência de Mining Revolution até 1.0.0 Release, com Mining Core como primeira tarefa. A proposta anterior de prestígio foi arquivada. A versão publicada continua em 0.9.10.

## 0.9.10 — Alpha Fix — 2026-12-09

O golpe das ferramentas usa a animação nativa em primeira pessoa. Cada nicho apresenta nome, raridade e efeito. O servidor confere a mira, o alcance e a revisão antes de aceitar a escolha. Restaurados os eventos truncados do HUB e o clique direto nos NPCs.

## 0.9.9 — Parede de Fluxo — 2026-12-08

- **Aviso: corrigir e validar o movimento da picareta ao quebrar minério e a apresentação e escolha das três cartas no sorteio da Parede de Fluxo.**
- A parede do Arquivo revela três cartas diferentes que flutuam diante do jogador. Escolha uma com o botão direito. A carta entra no deck automaticamente se houver vaga ou vai para a coleção.
- O pacote disponível é consumido primeiro. Sem pacote, o sorteio custa 225 Fluxcoins. Opções pendentes são salvas para evitar perda ou novo sorteio ao reconectar.
- Os teleportes deixam o jogador ao alcance dos NPCs. NPCs respondem ao clique com gesto e som. O atalho da praça chega dentro da área identificada como Praça.
- A picareta evolutiva fica mais recuada e tem movimento de descida e retorno em primeira pessoa.

## 0.9.8 — Praça aberta, tutorial e Patch Notes — 2026-12-08
- Reator suspenso e iluminação no piso liberam a travessia da Praça Central entre os distritos.
- Oito portais com partículas orbitais por tema, visíveis a curta distância. O Operador separa a descrição do botão e bloqueia o botão quando o nível é insuficiente.
- Patch Notes abrem no início do cliente e ficam disponíveis no menu do Guia junto do tutorial. O histórico usa este changelog desde a versão 0.1.0.
- Corrigidas as traduções dos nomes e das descrições das sinergias em português e inglês.
- Ajustes desta rodada de feedback: HUD compacto, molduras fixadas na parede, resultados e progressão sem as sobreposições relatadas, seleção da oficina sem tooltip invasivo e golpe das ferramentas evolutivas mais curto em primeira pessoa.

## Correção de sequência de versões — 2026-12-08
- A próxima versão após 0.9.7 é 0.10.0 — Prestige System. A referência a 0.10.1 foi substituída; nenhum sistema de prestígio foi implementado.

## 0.9.7 — Nexus Expansion Complete — 2026-12-08
- Integração de oito minas, portais e câmaras; perfil antigo preserva ordinais 0–2 e amplia leitura de rodadas até 7.
- Quatro descobertas premiadas com claims persistentes por UUID no SavedData `mineflux_hidden_nexus`; recompensa não repetível.
- Rebuild limpa o disco circular inteiro antes de reconstruir, evitando sobras visuais em atualizações; NPCs/vitrines seguem removidos antes do respawn. Testes do núcleo cobrem câmaras, acessibilidade, economia e rebuild determinístico.

## 0.9.6 — Hidden Nexus — 2026-12-08
- Adicionadas quatro salas temáticas e rotas de acesso seguras no Nexus; cada descoberta dá recompensa única persistente.
- Cartas secretas e desafios multi-etapas não entraram; documentados como pendências.

## 0.9.5 — Portal Network — 2026-12-08
- Cinco arcos visuais e destinos acrescentados preservando os três portais antigos; menu de seleção reorganizado para oito minas em grade.

## 0.9.4 — Mine Expansion — 2026-12-08
- Adicionadas minas Glacial, Radioativa, Abissal, Cósmica e Fluxo com câmaras temáticas, recursos/preços novos e requisitos progressivos de nível.
- Perfil antigo mantém ordinal, recibo e unlock mask. Configuração server expõe tempos, reset, custo e multiplicador por enum.

## 0.9.3 — Nexus Immersion — 2026-12-08
- Partículas e som por distrito limitados por proximidade; intensidade e áudio configuráveis no arquivo serverconfig.
# Changelog
## 0.9.2 — Nexus Districts — 2026-12-08
- Oficina com linha de fornalhas, pistões, bancadas e seis vitrines em molduras fixas invulneráveis que exibem os modelos 3D dos equipamentos existentes.
- Mercado com depósitos de minérios, trilhos/esteiras decorativos e máquinas de processamento; arquivo com cristais roxos, pedestais e quinze vitrines visuais de cartas.
- Portais de Ferro, Cristal e Magma com paletas distintas; praça com rosa dos ventos; estação própria da Mentora; três alcovas futuras cenográficas.
- Mantidas planta 101×101, reator, coordenadas/funções de NPCs, portais, setores e teletransportes. Layout passou a `VERSION=4`; displays são identificados e limpos antes de respawn para evitar duplicatas. Sem minas, habilidades, economia ou prestígio novos.
- `CoreTest` passou (`219829 posições, 5397 caminháveis`), incluindo acessibilidade e reconstrução determinística. `gradlew.bat build`: `BUILD SUCCESSFUL` (task Gradle `test` sem fonte). `gradlew.bat runServer`: MineFlux 0.9.2 chegou a `Done (11.019s)`. A validação de cliente/mundo com jogador continua pendente por OpenGL/WGL.
- Próxima tarefa: v0.9.3 — Nexus Immersion.

## 0.9.1 — Nexus Architecture — 2026-12-08
- HUB regenerável reconstruído em salão circular subterrâneo de 101×101, com parede/abóbada em degraus, 12 contrafortes, passarelas, corrimãos, canais luminosos e três alcovas reservadas.
- Reator central monumental com 18 blocos de altura, anéis de cobre/metal, cristais ciano/roxos e núcleo iluminado. Usa blocos vanilla.
- Coordenadas de seis NPCs, cinco setores, spawn e três portais mantidas; áreas de acesso reservadas para evitar obstrução. Sem minas, habilidades ou economia novas.
- `HubLayout.VERSION` atualizado para 3; reconstrução limpa o mapa anterior e elimina NPCs antigos antes do respawn, mantendo perfil e dados de progressão.
- Teste geométrico/acessibilidade `CoreTest`: passou (`219891 posições, 3001 caminháveis`). `gradlew.bat build`: `BUILD SUCCESSFUL` (6 s; Gradle `test` sem fonte). JAR `mineflux-0.9.1.jar` gerado e conferido (metadado 0.9.1, `pt_br` presente).

## Auditoria v0.8.0 — Nexus Expansion — 2026-12-08
- Auditoria somente leitura de código, histórico GitHub, estruturas, assets e geração do mapa. Histórico consultado: cinco commits, sem tag/commit v0.8.0; HEAD contém v0.9.0.
- Classificação: HUB Nexus expandido (ausente); arquitetura industrial detalhada (parcial); reator monumental (ausente); oficinas/setores personalizados (parcial); minas adicionais (ausente); portais atuais às três minas (implementado, sem expansão); áreas secretas (ausente); setores desbloqueáveis (ausente); NPC/progressão v0.9 no HUB atual (implementado, integração Nexus pendente).
- Evidências e arquivos: `HubLayout.java`, `MineLayout.java`, `HubManager.java`, `HubNpc.java`, `ProgressionService.java`, `ProgressionScreen.java` e assets industriais em `src/main/resources/assets/mineflux/`; tabela completa em `PROJECT_STATE.md`.
- Pendências registradas para fechar antes da v0.10.1. Nenhum código, asset ou número de versão foi alterado; nenhuma compilação/teste foi executado nesta auditoria documental.

## 0.9.0 — Advanced Progression — 2026-12-08
- **Sistema de níveis e XP**: XP a partir de recursos aceitos na mochila, curva crescente, recompensa de fluxcoins e pontos por nível, barra personalizada no HUD, aviso, partículas e som ao subir de nível. O perfil antigo migra por campos opcionais e começa no nível 1.
- **Árvore de habilidades**: interface própria de painel grafite e detalhes ciano/dourados, cinco caminhos conectados e 40 nós com nível requerido, pré-requisito, custo e efeito. Combinação entre especializações e redefinição paga validadas pelo servidor; acesso via M e Mentora de Fluxo 3D no HUB.
- **Melhorias permanentes**: oito categorias progressivas — mochila, tempo de rodada, velocidade, fortuna, venda, chance rara, limite de deck e recarga — com prévia e preços crescentes.
- **Desbloqueios**: minas, equipamentos e novas raridades de cartas passam a usar requisitos de nível. O álbum continua aceitando até 12 espaços e preserva cartas já possuídas em saves antigos.
- **Sinergias**: Ressonância Cristalina, Erupção, Hiperdrive, Colapso Abissal e Ruptura Dimensional combinam equipamento, carta e caminho de habilidade. Efeitos reais no saque, velocidade, duração, venda, área e cadeia têm cooldown, partículas, som e indicação no HUD/árvore.
- **Economia**: fatores de venda continuam multiplicativos (`2 × 2 × 3 = 12×`), com fatores adicionais de progressão e sinergia. Abreviações K/M/B/T/Qa/Qi e notação científica, saturação de moeda/XP/saque persistidos e simulação de 100 níveis com compras progressivas.
- Protocolo de rede atualizado para `6`; versão do mod para `0.9.0`; HUB para versão `2` com novo NPC. README e documentos de continuidade atualizados. Nenhuma funcionalidade normal depende de comandos no chat.
- **Verificações reais**: `tools/gen_assets.py` passou; `bash tools/test.sh` passou (`63504 posições, 3404 caminháveis`); `gradlew.bat build` passou (`BUILD SUCCESSFUL`, Gradle `test` sem fonte); `gradlew.bat runServer` carregou o mod e chegou a `Done (13.667s)`; idiomas JSON válidos com 261 chaves idênticas.
- **Limitações**: sem inspeção visual em cliente por falha WGL/OpenGL 3.2+ deste ambiente; sessão multiplayer e migração em saves reais continuam pendentes. Próxima versão: v0.10.0 Prestige System.

## 0.7.0 — Playable Alpha — 2026-12-08
- **M6 (Multiplicadores, HUD e Telas Finais)**:
  - `MiningRound.baseValue` para cálculo do valor base dos minérios coletados e `FluxCard.byId` para busca segura por ID.
  - `Hud` com largura dinâmica, decomposição `Mina × Equip. × Cartas`, total cumulativo, exibição localizada do bônus ativo de cartas e indicador de recibo pendente no HUB (`[R]`).
  - `RoundScreen` atualizado com decomposição completa dos três multiplicadores, total cumulativo, fórmula `Base $ × Total×`, status do recibo, identificação de `Picareta de Serviço` quando sem ferramenta evolutiva e tooltip com subtotal por item.
- **M7 (Modelo de NPC, Efeitos e Estabilidade)**:
  - Novo modelo 3D próprio `HubNpcModel` (camada `mineflux:hub_npc`) registrado em `ClientSetup` e usado em `HubNpcRenderer`, adicionando visor, fones/antena, ombreiras e unidade dorsal Flux animada às 5 skins de NPCs.
  - `HubNpc` acompanha suavemente com a cabeça jogadores próximos.
  - Partículas e sons adicionais para núcleo central do HUB (`HubEvents`), entrada e desbloqueio de minas (`MineManager`), explosão/cadeia (`GearMining`), conversão da Alquimia (`MineEvents`) e virada/revelação de cartas (`CardScreen`).
  - `CardScreen` aprimorado com molduras/títulos por raridade, rótulos claros de nível máximo/deck máximo, mensagem para deck vazio em sinergias e pesquisa segura de IDs.
  - Proteção contra quebra/colocação de blocos no HUB fora do modo criativo (`HubEvents`) e fallback em `ProfileStore` para sistemas sem `ATOMIC_MOVE`.
  - Novos testes em `CoreTest.java` cobrindo `FluxCard.byId` e composição multiplicativa `2 × 2 × 3 = 12×`.
  - Compilação Gradle (`build/libs/mineflux-0.7.0.jar`) e inicialização em servidor dedicado (`runServer`) validadas com JDK 21.
## Documentação e Regras — 2026-12-08
- Criado `AGENTS.md` na raiz do projeto (`mineflux/`) com regras permanentes de idioma, continuidade documental, estabilidade, veracidade e ausência de dependência de comandos no chat do Minecraft.
- Atualizados `README.md`, `PROJECT_STATE.md`, `ROADMAP.md`, `NEXT_TASK.md` e `CHANGELOG.md` mantendo o histórico anterior e registrando a divergência observada entre os metadados `0.7.0` (`gradle.properties`, `neoforge.mods.toml`) e a base implementada `0.5.0` (M1–M5), além da ausência de JDK 21/`bash` no `PATH` local.
## 0.5.0 — Flux Cards — 2026-12-08
- Curador, coleção persistente, 15 cartas, pacotes, filtros, evolução, slots e efeitos combinados por rodada.
## 0.4.1 — Visual Overhaul — 2026-12-08
- Seis montagens voxel editáveis no Blockbench, atlas por face, energia animada e rotor de plasma em quatro poses.
## 0.4.0 — 2026-12-08
- Oficina com seis ferramentas voxel, compra, seleção, cinco níveis e comparação de atributos.
- Corte rápido, Fortuna, mineração em área, broca de alta rotação, cadeia de minérios e duplicação por chance.
- Integração com mochila, recibos e economia multiplicativa. Protocolo 4 e migração opcional do progresso dos equipamentos.
## 0.3.0 — 2026-12-08
- Rodadas em câmaras individuais com cronômetro, mochila virtual, resgate e resultados.
- Venda por recibo, melhorias de capacidade e multiplicador, configuração por mundo e atalho R.
- Perfil gravado atomicamente com migração de saves anteriores. A versão do protocolo passou para 3.
## 0.2.0 — 2026-12-08
- Novos: `core/MineLayout`, pacotes `mine` e `item`, `dimension/mines.json`, textura da picareta.
- Alterados: HubManager (`place`, `rememberReturn`), HubEvents (modos de jogo), Profile (`unlocked`),
  Network (protocolo 2, `MineState`), ServerActions, HUD, MenuScreen, idiomas, testes.
- Saves da 0.1.0 continuam compatíveis (campo novo opcional).
## 0.1.0 — 2026-12-08
- Projeto NeoForge (ModDevGradle 2.0.148, NeoForge 21.1.244, Gradle 8.14.3) e workflow de build.
- HUB industrial, NPCs, menus, HUD, atalhos, perfil persistente, venda de recursos.
- Testes do núcleo e gerador de assets.

**QA (sem nova release):** protege perfil e cópia anterior contra arquivos truncados, falha de troca e repetição de operações; preserva carteira/recibo e bloqueia o ator afetado em vez de repagar ou zerar. Procedimento: [PROFILE_HOLD](docs/PROFILE_HOLD.md).
