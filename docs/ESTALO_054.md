# O Estalo — 0.54.0 · contrato e critérios de aceite

**Estado:** Checkpoint interno 0.54 verificado: commit `c7d00d94da22a7b35e10d2b362019dc84d0c7e47`, tag `qa/mineflux-0.54.0-verified`, CI da branch exata [51651314998](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51651314998) (todas as etapas aprovadas), gate de tag 51665254317. JAR 10.176.978 bytes, 1.681 entradas ZIP únicas, CRC/manifesto/versão conferidos e SHA-256 `ba2a243af49913d51eb384b8a86108564c7bd1be95f6dae55beb2de10c882037`. Sem release pública 0.54; distribuição conjunta exclusivamente na 0.55 após CI integral. Cliente gráfico, FPS, duas pessoas reais e launcher Windows permanecem pendentes.

## Jogabilidade e identidade

A Manopla original mantém geometria, estágios, encaixes, exigência legítima de seis Joias, comandos e as técnicas isoladas. Estalo (ação 8) conserva alcance, conjunto de alvos, cooldown, capacidade e ordem do servidor. A preparação articula os dedos e os encaixes; contato no tick 18 e recuperação até o 32. Canais da máscara efetiva confirmada (não apenas seis Joias instaladas) iluminam a luva, sem onda de cinzas antecipada ou efeito que copie o Tempo.

## Autoridade e apresentação

- A seleção original é preservada (raio máximo 5, 172 candidatos e até 6 tentativas por tick). A remoção e a coleção real permanecem no servidor.
- Só os pares síncronos de `MiningResultEvent` DERIVED com quantidade aceita positiva e retorno verdadeiro de remoção no mesmo lote/ator/rodada/mundo/posição entram no recibo visual.
- O protocolo 40 destina `Start`, lotes e fim/cancelamento somente ao dono. Limite de 31 payloads e 1.720 bytes por cast; 172 posições únicas e até 54 células de efeitos transitórios no cliente. Identidade de conexão e mundo/jogador capturada; dados obsoletos, repetidos, fora de ordem ou válidos para outra vida não iniciam sessão.
- O efeito de preparação não prova remoção. A desintegração é exclusiva às células confirmadas. A Manopla física, gesto de observadores e VFX dos demais poderes continuam disponíveis; sem som inventado, tela tremendo, recursos extras ou câmera alterada. Menor movimento mantém pose estática e não reproduz cinzas atrasadas.
- Bolsa enchendo/rodada expirada/cancelamento existente interrompe a sessão visual. A alternativa de manter feedback já confirmado por breves ticks requer avaliação gráfica; não pode reexecutar mineração, duplicar recibos nem criar efeito fantasma.

## Onda e validação

| Frente | Responsável | Estado |
|---|---|---|
| Contrato de confirmação e geometria | Rio | núcleo/testes puros, renderização cliente isolada |
| Pose e contato das falanges | Íris | recalibração do Estalo, ativos originais intocados, revisão do rig |
| Observador server-side de recibos | Atlas | adaptador isolado, teste com borda simulada |
| Protocolo e ciclo de vida | Sol | codec/ledger/envelope puros; gate real de persistência |
| Ascensão 0.55 independente | Nina | trabalho separado, não integrar aqui |
| RH/QA | Vega | revisão adversarial, regressões e solicitação de retrabalho |
| Integração e release | Coordenador | exclusivamente após gates acumulados |

Puros integrados: SnapPresentationTest 686.577; SnapFieldTest 1.245.953; SnapProtocolTest 18.626. Adaptador usa código real e stubs explícitos da fronteira Minecraft, não servidor NeoForge. Revisão geométrica usa caixas originais, não apenas distância entre centros. Testes antigos não devem ser suprimidos; testes históricos permanecem cumulativos.

**Gates de CI aprovados:** build Gradle, JAR, execução NeoForge do Estalo com atores sintéticos, técnicas/sinergias, Santuário/Guardiões/Prova e migrações históricas inclusive 0.53→0.54, idiomas e recursos. Aceite visual 1ª/3ª, FPS e multiplayer humano ainda pendentes. Não alterar saves pessoais.
