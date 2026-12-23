# MineFlux — Relatório da Correção Total

## Base

- SHA: `b04d70c73cb10f338b4de0a034fe284f78d6619a`
- Base fornecida; worktree destacada, sem commit/push.
- Projeto: Minecraft 1.21.1, NeoForge 21.1, Java 21

## Problemas identificados

- T-01 reclassificado como não reproduzido: o construtor de `ProgressionData` já remove do save ranks diferentes de 1 para nós conhecidos. Os consumidores encontrados na tela e nos cálculos não contam rank zero como adquirido; a alteração extra na contagem/reembolso foi retirada.
- No Nexus legado sem retrato histórico ou com metadados ausentes, o comportamento esperado é recusar a reconstrução automática. Isso não equivale a colocar o mundo inteiro em modo de leitura.
- Mochila cheia abaixo do piso já possui resgate sem encerramento, pagamento ou bônus extra.

## Problemas já corrigidos anteriormente na base

- Migração dos layouts v29–38 e recuperação do Nexus já estão presentes no código da base. Preservar as alterações do jogador, o conteúdo dos baús e os metadados durante a reabertura é critério de aceite, não resultado desta rodada.
- Rank zero de nós conhecidos já era normalizado no construtor de `ProgressionData` na base.
- O resgate físico `RimRescue` exige mochila cheia, rodada ativa, prazo e posição elegível (`core/RimRescue.java:11–23`; aplicação no servidor `mine/MineManager.java:517–541`).
- Atualizador exige confirmação, valida artefato e usa backup/transação.

## Correções desta rodada

- P1: `MineManager.returnToRim` deixou de bloquear o resgate seguro por cooldown ou estado do poder cósmico.
- A função pura foi coberta para READY, SACRIFICE, LIGHT e SHADOW (RimRescueTest); a regra é que o resgate posicional não depende da fase do sacrifício.
- P2: posição nominal do NPC de progressão separada do ponto de chegada da Evolução no patch de referência (`core/HubLayout.java:18`); a mudança não reposiciona automaticamente NPC persistido válido (`hub/HubManager.java:119–144`).
- P2: recompensas secretas passaram a exigir agachamento dentro de uma posição exata; os IDs e valores existentes, inclusive 5.000 FC, foram preservados.
- T-04: raio de descoberta mantido em 1 bloco (reduzido de 3); os valores 2.500, 5.000, 7.500 e 15.000 FC e IDs não mudaram.
- T-05: decisão de cancelar convite extraída para função pura; cobre participante ausente, desconectado/indisponível, rodada ativa e expiração.
- P2: a poda do atualizador conserva as três transações mais recentes, falhas pendentes e transações sem conclusão; não cria lock sem candidato e preserva a reserva estrutural de três backups de sucesso quando disponíveis (UpdateTransactionPruner.java:24–39,59–104).
- T-07: `RoutePace` imprime `N/A` quando a progressão de XP já está satisfeita; a suíte rejeita `NaN` e infinitos na saída.
- T-03: `HubRouteQA` exige distância mínima de quatro blocos entre o NPC de progressão e cada outro NPC/setor.
- Nenhum preço, recompensa, ID ou formato de save foi alterado nesta revisão; a posição nominal do NPC já vinha do patch de referência e foi mantida.

## Arquivos alterados

- `CHANGELOG.md`
- `PROJECT_STATE.md`
- `NEXT_TASK.md`
- `ROADMAP.md`
- `docs/CORRECAO_TOTAL_RELATORIO.md`
- `docs/VALIDACAO_MANUAL.md`
- `src/main/java/br/com/mineflux/core/HiddenNexusDiscovery.java`
- `src/main/java/br/com/mineflux/core/HubLayout.java`
- `src/main/java/br/com/mineflux/core/RimRescue.java`
- `src/main/java/br/com/mineflux/mine/DuoService.java`
- `src/main/java/br/com/mineflux/hub/HubEvents.java`
- `src/main/java/br/com/mineflux/mine/MineManager.java`
- `src/main/java/br/com/mineflux/client/MineFluxUpdater.java`
- `src/main/java/br/com/mineflux/update/UpdateTransactionPruner.java`
- `src/main/java/br/com/mineflux/core/DuoInvites.java`
- `tools/UpdateTransactionPrunerTest.java`
- `tools/DuoCancellationTest.java`
- `tools/RimRescueTest.java`
- `tools/HubRouteQA.java`
- `tools/RoutePace.java`
- `tools/HiddenNexusDiscoveryTest.java`
- `tools/test.sh`
- O diff inclui as alterações listadas pelo `git diff --stat`; `ProgressionData.java` foi restaurado sem delta.

## Execuções nesta revisão

- Java 21: testes focais de resgate, segredo, rotas e poda executados em dados sintéticos. HubRouteQA: 4,472 blocos até o setor mais próximo e 65,192 até o NPC mais próximo.
- T-02: teste puro de elegibilidade e contrato estático dos adaptadores; não equivale a executar o handler NeoForge.
- T-04: 1.000 combinações e extremos de coordenadas; raio/altura não foram ampliados.
- T-06: testes em diretórios descartáveis, incluindo três downloads pendentes e apenas um backup antigo, quatro sucessos, pasta vazia e lock concorrente. Os arquivos de backup de teste não são JARs executáveis.
- T-01: construtor base normaliza ranks de nós conhecidos (`core/ProgressionData.java:11–24`); nenhum delta nessa classe.
- `./gradlew test build`: **NÃO EXECUTADO**. A primeira tentativa não pôde criar o lock do Gradle; a repetição com diretório gravável falhou com `Network is unreachable` ao baixar Gradle 8.14.3. Não chegou à resolução do NeoForge.
- A suíte cumulativa, a inspeção mutacional e a aplicação limpa da versão final têm logs no pacote entregue; não usar os resultados declarados pelo autor do anexo como execução desta rodada.

## Limitações

- Não houve acesso a save pessoal ou mundo real do responsável.
- Não houve cliente gráfico NeoForge, duas contas reais, Mesa3D, captura 720p ou benchmark real nesta execução.
- `MigrationSmoke` — **NÃO EXECUTADO: depende de runtime NeoForge**. É um listener de inicialização do servidor dedicado, não um teste Java autônomo. Exige dimensão Nexus, diretório descartável autorizado e fases de preparação, verificação e reabertura. Evidência: `src/main/java/br/com/mineflux/hub/MigrationSmoke.java:25–28,228–239,269–290`.
- `HubRecoverySmoke` — **NÃO EXECUTADO: depende de runtime NeoForge**. O teste solicita o servidor e a dimensão reais, prepara bloco e baú sentinelas e verifica os dados após reabrir. Evidência: `src/main/java/br/com/mineflux/hub/HubRecoverySmoke.java:22–35,49–66`. O script de testes puros não inicia o servidor dedicado nem aciona esses listeners; resultados históricos não validam a candidata atual.

## Pendências

- Executar migração real v29–38 com blocos sentinela e baús.
- Validar metadado ausente em servidor dedicado com reabertura.
- Validar Manopla, mochila cheia, UI 720p e multiplayer com duas contas reais.
- Executar Gradle e CI externa; validar o JAR. A rodada atual não autoriza commit, push ou publicação.
- Registrar resultados no [roteiro manual](VALIDACAO_MANUAL.md), inclusive se o NPC já persistido continua na posição anterior.

## Riscos de regressão

- Baixo: a suspeita T-01 não se reproduziu e não deixou alteração de contagem na progressão.
- Média: migração deve ser revalidada em cópia após cada revisão do layout.
- Média: comportamento visual/multiplayer da Manopla continua dependente de aceite gráfico.

## Aptidão

- Consulte o relatório externo da rodada e seus logs para a conclusão de revisão técnica. Não houve validação gráfica, multiplayer ou migração real nesta rodada.
