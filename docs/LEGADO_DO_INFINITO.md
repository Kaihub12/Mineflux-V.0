## Pós-Legado — painel /mf 0.55.1 (publicada)

**0.55.1 — painel /mf + TESTES (publicada):** menu das oito operações e seis ferramentas administrativas, preservando comandos escritos e permissões originais; roteiro de 80 cenários (31 poses fixas e 49 manuais), autorização no servidor, nonce de confirmação e correlação de solicitações. Protocolo 42; atualizar cliente e servidor juntos. [Guia e critérios](QA_MF_0551.md). CI histórica e migração direta da release oficial 0.55.0 aprovadas. [Release normal 0.55.1](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.55.1), commit `1d2ca5a8d9ed93bb4997da77f9715ba7fe0226d9`; [CI cumulativa 51798034292](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51798034292) (62 etapas e 10 no job direto 0.48.1), [publicação 51806387496](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51806387496). JAR 10.423.553 bytes, SHA-256 `dea6a91a725ecea65a563d792c194a8a7d6332033af6521881234f35d3cc8c7e`, idêntico ao artefato da CI; 1.783 entradas ZIP íntegras. Cliente gráfico, FPS, duas pessoas reais e launcher Windows permanecem pendentes.

Frente independente do novo mapa. [Registro de QA e contratos](QA_MF_0551.md). Preserva todos os checkpoints e critérios de migração históricos; usa JAR oficial 0.55.0 para prova direta. CI da candidata, main e JAR público verificados.

## Execução 0.55 — integrada e publicada em 25/12/2026

**Compatibilidade cumulativa adicional:** auditoria mostrou que a fonte do snapshot v39 é a própria 0.48.1 mais README; a nova prova executa servidor histórico e candidato no mesmo mundo descartável. Oráculos históricos revisados por RH também na 0.54 interna evitam falsa aprovação quando a candidata reinterpreta valores. [Salto estável](QA_STABLE_0481_055.md) · [Migração interna](QA_DIRECT_054_055.md).

[Escopo, agentes, provas e critérios](ASCENSAO_055_INTEGRACAO.md). CI e artefato da 0.54 interna verificados; sem publicação separada ou captura gráfica. [Release normal 0.55.0](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.55.0), commit `2fc9cb1df19e157e7c2b22434d6eaf9506ba3b29`; [CI cumulativa main 51730223541](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51730223541) (56 etapas no job principal, job de migração direta 0.48.1 e regressões aprovados), [publicação 51740424603](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51740424603). JAR de 10.338.080 bytes, SHA-256 `1a4efcb256248818e56605b384bd496dc64788a59e9c4aa131e16840b57cb010`, CRC, versão e manifesto verificados; idêntico byte a byte ao artefato da CI. Protocolo 41. Cliente gráfico, FPS, duas pessoas reais e launcher Windows ainda não validados.

## Execução 0.54 — 24/12/2026 (checkpoint interno validado)

Checkpoint interno 0.54 verificado: commit `c7d00d94da22a7b35e10d2b362019dc84d0c7e47`, tag `qa/mineflux-0.54.0-verified`, CI da branch exata [51651314998](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51651314998) (todas as etapas aprovadas), gate de tag 51665254317. JAR 10.176.978 bytes, 1.681 entradas ZIP únicas, CRC/manifesto/versão conferidos e SHA-256 `ba2a243af49913d51eb384b8a86108564c7bd1be95f6dae55beb2de10c882037`. Sem release pública 0.54; sua entrega foi incluída na release normal 0.55.0 após CI integral. Cliente gráfico, FPS, duas pessoas reais e launcher Windows permanecem pendentes.

[Contrato completo](ESTALO_054.md). A equipe preparou núcleo, adaptador servidor, codec/ledger e coreografia específica; RH exigiu revisão de reposição de jogador, contato das falanges e autorização real de coleta. Não confundir verificações sintéticas com a execução NeoForge/cliente. 0.55 publicada junto com Estalo, sem distribuição pública separada da 0.54.

## Execução 0.53 — 23/12/2026

Seis agentes Astra 6.2 Ultra: inspeções independentes concluídas, proposta Meridiano Partido/Travessia da Confluência escolhida. Onda B entregue, revisão cruzada de retorno, drops e avisos de pressão; [contratos, responsabilidades e critérios](PROVA_INFINITA_053.md). Prova clássica preservada e nova recompensa separada. Gates puros e CI cumulativa do servidor aprovados (run 51641501861, commit `a87b1b884adf0bd759a5e8d1db161b49d39d87e1`). [Release normal](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.53.0), SHA-256 `43108778a702111555d9008ddf0a8f7368f6271c2e8cf72fb9d230f65a9f4ff3`, JAR/manifesto verificados; promoveu metadados sem substituir o asset. Sem teste gráfico/humano ou launcher. Não validar gameplay por render.

## Execução 0.52 — 23/12/2026

Seis agentes Astra 6.2 Ultra divididos em arquitetura, mecânicas, arte, terreno, segurança e crítica independente. [Guardiões: contratos, resultados e gates](GUARDIOES_052.md). Preserva mapa, registro do Santuário e Prova Infinita existente; medalha separada e idempotente. CI final de servidor e regressões aprovada (main 51470766780); [release 0.52](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.52.0), JAR do commit `904d8ff7122ee0b62f7a868dc2150222c8a5df53` SHA-256 `30bcc6250933e32b844e2dcb228e87a457111d57d4c91174720e8cf3a166f03c` conferido. Gráficos/FPS e humanos ainda pendentes.

## Execução 0.51 — 23/12/2026

Nina criou distrito separado e geração incremental sem sobrescrita. Íris desenvolveu estados 3D, Sol criou interações/12 estilos legítimos, Vega desafiou persistência/segurança, o coordenador integrou após corrigir reserva/retomada assíncrona e validou a CI final. [Contrato e gates do Santuário](SANTUARIO_EXECUCAO_051.md). CI main 51451959381 concluída, incluindo persistência, recuperação e as 12 variantes em servidor dedicado. JAR público `fb6d80c927ea9378ee01889fa5aeadd923486a4b`, SHA-256 `b8058e4bc3b616b9610908f420732b393179de660d8e0e4af4e0f5090e39186f`, conferido. [Release](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.51.0). Protótipo e servidor sintético não são gameplay humano.

## Execução 0.50 — 23/12/2026

0.49 integrada na main `6f3483f4e082601f77690abdac3d73707568a880`, CI integral aprovada com atores sintéticos. Rio, único agente, implementou 4 sessões e revisou 35 combinações; suite Java e 1.629 pares de tradução aprovados. [Matriz, limites e teste dedicado](SINERGIAS_050.md). Candidata 0.50.0 protocolo 36 publicada após testes NeoForge em servidor dedicado. Santuário foi entregue na 0.51, separadamente.

## Atualização de execução — 23/12, entrega conjunta R1/R2/0.49

0.48.1 publicada após a CI completa do SHA `4ab26068`. R1/R2 e 0.49 serão lançadas juntas, conforme nova ordem. [Contrato da onda](ENTREGA_CONJUNTA_049.md). A 0.50 tem um agente dedicado; 0.51 terá três agentes de criação e um crítico independente. Protótipos dessas próximas versões ficam isolados e não integram o JAR 0.49.

## Gate de estabilidade — Operação Diagnóstico Total

A auditoria de 22/12/2026 interrompe a promoção da 0.48 e início da 0.49 até mitigação dos P0/P1 e critérios aplicáveis. As propostas de reconstrução ampla do Nexus/minas necessitam aprovação; toda a expansão e sistemas anteriores permanecem. Ver [diagnóstico](DIAGNOSTICO_TOTAL.md). O teste gráfico real e multiplayer ainda não foram demonstrados.

# Legado do Infinito · caderno de integração

Este é o checkpoint técnico da expansão. O [roadmap oficial](../ROADMAP.md) governa o escopo; [Ascensão](ASCENSAO.md) descreve as mecânicas anteriores. O documento não é um anúncio de release.

## Retomar daqui

**Base auditada:** 0.47.0 (protocolo 32); plano aprovado em `8a410167e184777172c48b7d92cc9a2ebf95ff22`. **Estado atual:** 0.48.1 e 0.49–0.52 publicadas; 0.53 publicada como release normal, 0.54 interna validada; 0.55 release normal publicada, contendo Estalo e Ascensão. Aceites gráficos e duas contas humanas continuam pendentes. Antes de retomar, compare `origin/main`, PR/candidata e registros de CI: não abra outra implementação da mesma onda.

| Versão | Critério que distingue a entrega | Dependência |
|---|---|---|
| 0.48 · Renascimento | A evolução muda a forma, não só a cor; juntas, engastes e gestos se leem no jogo. | Projeção e progressão já existentes |
| 0.49 · Seis Joias | Cada pedra muda uma decisão na mina; efeito, limite e especialização demonstráveis. | Autoridade/feedback testados em 0.48 |
| 0.50 · Sinergias | Registrar avaliação das 15 duplas e 20 trios; testar decisões, custos, combinações nomeadas e interação com estoque/tempo. | Seis poderes aceitos |
| 0.51 · Santuário | Distrito acessível por jogo normal, com seis câmaras, altar, arena e árvore, sem substituir edifícios de jogadores. | Contratos de progressão estáveis |
| 0.52 · Guardiões | Seis encontros físicos, com fases, telegráficos e recompensas controladas pelo servidor. | Distrito e serviço de progressão |
| 0.53 · Prova | Arena, objetivos distintos e avanço seguros; restaurar jogador e estado ao sair/reconectar. | Infraestrutura dos encontros |
| 0.54 · Estalo | Gesto, luz, carga, onda e desintegração acompanham a atuação real do servidor. | Gestos, efeitos e limites testados |
| 0.55 · Ascensão | Testar o ciclo integrado do endgame e fronteiras com Nexus, ferramentas, Arcanos, economia e duplas. | Etapas anteriores aceitas |

## Fronteiras da arquitetura

- **Autoridade:** `InfinityService` e a rodada controlam desbloqueio, seleção, alvo, capacidade, recarga e recompensa. Renderizar, abrir J ou observar outra pessoa não concede item, experiência, minério, habilidade ou propriedade.
- **Progressão estável:** o identificador NBT é `mineflux_infinity_v1`. A ordem dos bits é Poder, Espaço, Realidade, **Alma, Tempo, Mente**. O estágio é o número de desbloqueios **consecutivos**. No máximo três selecionadas; o Estalo continua uma ação distinta.
- **Apresentação:** o mesmo estágio alimenta leitura visual em repouso, gesto e prévia. Os modelos são projeções; não criam um segundo item equipável. Habilidade prevista não deve aparecer como bem-sucedida antes da confirmação do servidor.
- **Observadores:** só precisam de estado cosmético compacto. Proibido divulgar inventário, contagens privadas ou seleção via transmissão global; propagar mudanças aos observadores pertinentes, não a cada quadro. Revalidar no rastreamento, trocar de mundo e ao sair. Opção de reduzir movimento não altera poder nem progresso.
- **Identidade dos recursos:** a Manopla reserva os modelos 0–27, as máquinas usam 28–33 e as faíscas 34–39. Cobrir o atlas, os limites de cubos/UV, pivôs e caminho de itens reais no JAR final. Não reutilizar IDs de outro sistema.
- **Fora do escopo da 0.48:** novos poderes, rebalanceamento econômico, guarda física de Joias ou migração destrutiva. A apresentação de ferramentas de duas mãos, mão ocupada, invisibilidade/espectador, lateralidade e acesso pelos controles normais continuam válidos.

## Portões de aceite da 0.48

1. Verificar repouso e ação nos estágios 0–6, distinguindo engastes vazios e conquistados sem depender apenas da cor. Conferir quatro dedos articulados, polegar, compressão do gesto de combo e fim da animação; nenhum loop permanente de brilho ou som.
2. J, mão em primeira pessoa, terceira pessoa, HUD e som devem narrar o mesmo evento confirmado. Cobrir 0, 1, 3 e 6 desbloqueios, mão ocupada, ferramenta de duas mãos, canhoto, opção reduzida e papéis de dono/observador.
3. Em servidor dedicado com dois clientes: visibilidade só para jogadores pertinentes; entrar/sair do alcance, reconectar, trocar de dimensão, cancelar e tentar de novo. Conferir o que o outro **vê**, separado do efeito que o servidor **aplica**.
4. Validar fontes e JAR, suíte de núcleo, Gradle em Java 21, idioma PT/EN, migrações v29–v38 em cópias. Preservar os testes de segurança dos saves e do limite de seleção. Registrar as medidas efetivamente obtidas (não converter contagem de cubos em FPS).
5. Verificar funcionamento por J/X em cliente real, legibilidade em 720p, foto de inspeção se disponível e desempenho de base/candidata em condições equivalentes. Roteiro escrito, modelo de estúdio e prévia digital **não são** teste visual do jogo.
6. Corrigir P0/P1 e P2 que quebrem estes critérios; registrar P3. Revisão por pessoa/agente independente. Não publicar como estável quando um critério aplicável não foi atendido.

## Sequência de integração e publicação

O coordenador é o único integrador. Releia o roadmap, confira a base, consolide o plano, delimite arquivos e submeta a candidata por PR. O workflow `build` publica um artefato **antes** de terminar as migrações: a existência do arquivo não prova que o run passou. Exigir resultados finais de `build` e `Documentacao obrigatoria` do candidato correto. Revalidar o SHA em `main` após integrar. Conferir JAR único: versão no nome, TOML e manifesto, `MineFlux-Commit`, integridade do arquivo, paridade dos recursos e ausência de fontes/logs no download. Ao publicar, verificar que o asset público baixa sem autenticação, separando a candidata da estável. Manter atualizados README, ROADMAP, PROJECT_STATE, NEXT_TASK e CHANGELOG, sem apagar histórico.

## Diário da operação

| Frente (onda A → B) | Resultado da auditoria / responsabilidade | Situação |
|---|---|---|
| Atlas · arquitetura | Progressão privada não deve ser a fonte visual de personagens remotos; contrato de dados no servidor. | Diagnóstico; implementação e commit a registrar |
| Nina · mecânicas/UX | Não ampliar a seleção ou antecipar a 0.49 para vender a mudança visual. | HUD/estado e gestos em `ArsenalMotion`; aceite em jogo pendente |
| Sol · arte | Modelo nativo, estágio e juntas precisam de leitura em movimento e em repouso. | Assets nativos; revisão independente da geometria executada |
| Rio · desempenho | Orçar apresentação por distância, cadência e opção reduzida. | Medições técnicas; sem FPS confirmado |
| Íris · regressão | Exercitar seleção, rastreamento e fronteiras de persistência/dupla. | Testes e sessão real separados |
| Vega · crítica/integração auxiliar | CI de migração roda após upload do artefato. Manter fingerprint, guardas de geometria/material e histórico. | Ferramentas de validação e este checkpoint |

**Próxima ação:** registrar os arquivos de cada frente e o SHA da candidata, execução dos testes e revisão cruzada. Registrar publicações e links somente após verificados no GitHub. A expansão não tem aceite cumulativo nesta etapa.

### Checkpoint de recursos da candidata

- Sol: gerador `tools/infinity_model.py`, modelos `infinity_gauntlet*.json`, textura `infinity.png`. Nina: poses e estado legível em `ArsenalMotion`/HUD. Vega: contrato `tools/validate_gauntlet.py`, verificação de release e este caderno. Etapa B sem commit individual; vincular o SHA efetivamente integrado no fechamento.
- Candidata em desenvolvimento: `python3 tools/validate_gauntlet.py --source` passou nos 40 modelos. Completa no estágio 6: 154 cubos estáticos (limite histórico 198); corpo articulado: 108 (limite 152, **sem incluir os dedos**). A contagem não mede FPS. O empacotamento real é conferido na CI por `validate_release.py`, usando o mesmo contrato sobre os bytes do JAR.
- Na verificação local, seis mutações em memória (engaste duplicado, pedra fora do berço, eixo inválido, placa ausente, ID reutilizado e cor de faísca incorreta) foram rejeitadas. Um ZIP de ensaio com apenas os recursos passou no mesmo leitor: **não é um build Gradle**, nem validação de cliente. Conferir CI, migração, runtime gráfico, duas contas e release oficial antes de encerrar a operação.

- Revisão cruzada: Nina reproduziu a troca de duas falanges (IDs 15 e 26) que o primeiro teste não rejeitou. Agora os 12 segmentos precisam cobrir os pivôs físicos do respectivo dedo, o polegar a base e a ponta, e as duas mandíbulas da Abissal os lados corretos. Teste de permutação dos 13 componentes da mão: 78 trocas indevidas rejeitadas; troca das mandíbulas também rejeitada. O PNG sem cor ou truncado é rejeitado na leitura dos pixels. Essas verificações não substituem inspeção no cliente.

### Onda C/D e preparação da candidata 0.48.0 (22/12/2026)

- Atlas: `InfinityNet`, `Network`, `InfinityService`, `MineEvents`, `ClientSetup`, `GauntletLayer`, `GauntletAppearance`. Estado cosmético por UUID/dimensão e rastreamento, protocolo 33, descarte de mundo e observador, visibilidade e gesto. Corrigido reflexo da malha; removido jato de END_ROD redundante fora da cota local.
- Nina: `InfinityScreen`, `MineRoundHud`, `Articulated`, `ArsenalMotion`, `GauntletReadout`, idiomas. Recuperados foco, grau/prestígio, leiaute compacto, espelho canhoto e referência fraca ao nível.
- Sol: gerador, atlas e geometria 0–14; 15–39 preservados byte a byte; revisou ancoragem de terceira pessoa. Prévia por geometria real não é captura do jogo.
- Rio: `GemTrace`, `GemTraceBudget`, `GauntletWrist`, teste de justiça e simetria; limite 24 por tick, suprimido no mínimo/reduzido. Revisou o menu e propôs correções de leiaute e foco.
- Íris: `tools/test.sh`, testes de leitura, aparência, rig e integração do orçamento. Revisou autoridade, escopo e ciclo de vida do cache; reexecutou a suíte após correções.
- Vega: validação dos recursos na origem e JAR, rejeição de PNG truncado/monocromático e permutações indevidas de peças; revisão das condições de CI e documentação.
- Coordenador: integração dos diffs em branch candidata, documentação de continuidade e gate de recursos na CI. Suíte completa `tools/test.sh` aprovada no Java 21; validadores Arcana, idiomas (1.496 pares), seis skins, 39 texturas de bloco, render, Manopla, atelier e brasões aprovados na origem. Nenhum P0/P1 ou P2 conhecido permaneceu após revisão cruzada. Execução local padrão do Gradle esbarrou na resolução do plugin ModDev pelo ambiente; nova tentativa por repositório oficial e CI pendentes. Não há teste gráfico, FPS ou sessão real de dois clientes. A 0.48.0 não é uma release estável ainda. Preserve a versão anterior e valide a CI da candidata antes de integrar.

### R2 · Retorno à força da armadura original (22/12/2026)

A R1 foi recusada pelo responsável: preferiu a 0.47 e considerou os gestos e efeitos básicos. Mantivemos a candidatura 0.48, sem subir numeração ou publicar a R1.

- Sol reviu a própria direção artística: placas de bronze e ouro envelhecido, sulcos e aço contrastante, seis pedras facetadas, cristal central proeminente e coroamento assimétrico. A geometria estática final ficou em 187 cubos contra 198 na 0.47; sete estágios e IDs das máquinas/faíscas preservados.
- Nina refez os gestos pela fase de preparação, impacto e recuperação e integrou vitrine hexagonal 3D com seis encaixes selecionáveis, texto rolável, acessibilidade e estado confirmado. A seleção/recarga permanecem autoritativas e localizadas.
- Rio implementou assinaturas distintas de energia: frente expansiva, passagem orbital, fissuras, fios de retorno, relógio que reverte e ramificações de comando. Desbloqueio usa evento confirmado, não simula concessão. Teto de fitas geométricas além da cota limitada de traços locais; respeita modo mínimo e reduzido. Assinaturas são do dono; não anunciar que jogadores remotos veem todos os VFX.
- Atlas validou a serialização real de rede (990 amostras de aparência, 98 de estado privado e 11 tipos de ação) e servidor NeoForge isolado R1: migração v34→v39, três inicializações, 345.448 posições comparadas. A migração R1 não atesta todos os layouts nem a R2. Xorg não conseguiu abrir display no ambiente, portanto não há FPS nem captura em jogo.
- Íris testou matrizes das poses, 41 seleções, continuidade no ápice, 2.603 dimensões lógicas de UI e NBT sintético via codec real (11 perfis). Corrigiu-se salto visual de Alma/Espaço; o teste não equivale a duas contas conectadas.
- Vega comparou o modelo 0.47 / R1 / R2 em estúdio: metal visível na faixa do bracelete 3,1%→69,9%; evolução de contorno 14,5% frontal e 13,3% em ¾; seis Joias distinguíveis, contraste mediano filete/cavidade 8,77:1 em amostra R2 preliminar. Validou mutações, visibilidade das Joias e revisão de seis movimentos do rig real. Métricas de estúdio, não do cliente.
- O coordenador revê a candidata, preserva 0.47 e todos os planos, gera vídeo dos assets e gestos reais e aguarda aprovação visual da R2. Ainda não houve PR remoto nem validação CI; não há release estável.

### R3 · Preservar a Manopla original (22/12/2026)

O responsável rejeitou também a R2 e reiterou preferência pela 0.47. A direção artística agora é preservar o desenho original, incluindo ouro, gemas, silhueta e os sete estados de progressão. A renovação deve vir do movimento articulado, da energia ancorada e do feedback em ação. Nenhuma das candidatas rejeitadas será publicada. O vídeo comparativo deve ser entregue para aprovação visual; estúdio não equivale a captura do jogo.

- Atlas restaurou os 40 JSONs e o atlas exatamente como na base, incluindo máquinas/faíscas; regeneração isolada coincide byte a byte. O validador protege a paleta, o contorno e os encaixes. Três casos negativos (pedra deslocada, silhueta e UV) foram corretamente rejeitados.
- Nina: articulações e coreografia. Rio: assinaturas de energia e cotas. Sol: renderização cliente. Íris: QA/build. Vega: prévia fiel a assets/Java. Coordenador: integração e documentação.

- Nina separou o torque das falanges e o gesto de punho de cada pedra, com continuidade nas seleções. O Estalo aproxima fisicamente as almofadas do médio/polegar durante a carga e separa na soltura (distância entre centros 1,24→8,71 px do modelo, não FPS). O Tempo tem pausa e retorno. Testes de coreografia, rig e 810 quadros de regressão executados.
- Atlas também corrigiu a máscara confirmada em InfinityService: o atraso da onda, o Trace e o gesto usam os poderes efetivamente aceitos, não os já gastos. Verificação focada de 68 cenários: 19 anteriormente divergiam, nenhum após a correção. Não mudou a recarga nem a economia.
- Sol corrigiu projeção da energia para fora da gema original e a escala não uniforme entre primeira/terceira pessoa; reflexo curto em observadores próximos (8 blocos), animação de áudio por tick do cliente para não depender de FPS.
- Revisão cruzada: Nina/Atlas/Íris encontraram a âncora duplicada, a dessincronia com poderes gastos e a perda potencial de som quando dependia de render. Corrigidos antes da validação final; nenhum aceite gráfico/multiplayer real foi declarado.

- Rio reviu as sete assinaturas após crítica da primeira amostra de estúdio: fonte ligada ao engaste, coroa de impacto de Poder, portais conectados de Espaço, facetas de Realidade com nervura, rastro de retorno de Alma, relógio detido/revertido no Tempo, ramos de Mente e onda do Estalo. Preservada a cota máxima de 24 fitas, nenhuma assinatura no modo mínimo/reduzido; nenhum efeito concede benefício. Teste de orçamento e profundidade em Java 21.
- Diagnóstico reprodutível adicional: `python3 tools/validate_glove_mesh.py` executa métodos de emissão de vértices extraídos da fonte com stubs mínimos; 1.404 amostras de brilho da faceta e 1.272 amostras de fita verificadas, ambas as mãos e 4/8 vértices por fita. Não equivale a teste real do pipeline do Minecraft.

### R4 · Dar escala às Joias (22/12/2026)

O responsável reconheceu melhoria na R3, mas ainda não aprovou as animações de poderes. Preservar o modelo original e o avanço de rig; substituir a apresentação de linhas no punho por energia no espaço do jogo. A ação deve ter forma, peso, progressão temporal e leitura junto ao ambiente, sem prometer efeitos físicos que os poderes ainda não executam.

- Rio: campos Poder, Espaço, Realidade, Estalo; Nina: Alma, Tempo, Mente. Contrato determinístico PowerField (sprites em unidades de bloco, transparência, limites e fase), sem regras do jogo.
- Sol: renderer e atlas transparente, Atlas: confirmação e integração espacial, Íris: limites/QA/build, Vega: prévia fiel em cenário de mina. Coordenador integra, verifica e documenta; esperar aceite antes de publicação.

- Revisão independente A/B: até 96 sprites por campo, 24 no baixo e supressão em movimento reduzido. Rio verificou 4.749.120 amostras nos quatro efeitos; Nina e Rio revisaram os campos um do outro. No Tempo, pausa t12–16 e retorno pela trajetória. Poder/Estalo usam a mesma profundidade dos picos que o coordenador alinha à face confirmada.
- Atlas usa os pacotes existentes: View confirma gesto; Trace retardado localiza a face real de Poder/Estalo dentro da mesma rodada e janela de 2 ticks. Outras Joias seguem a direção do jogador sem presumir alvo. Campo local temporário, referencial aproximado do pulso; observadores mantêm pose/reflexo da R3. 27 verificações isoladas em Java/stubs do coordenador (`tools/validate_cast_field.py`), não teste de cliente ou latência em rede.
- Sol: atlas RGBA único com quatro perfis de material, quads translúcidos com teste de profundidade e orçamento 96/24 compartilhado com traços de mineração. Sem câmera artificial, luz dinâmica, entidades ou pós-processamento. A malha de fitas no punho fica reservada ao encaixe da Joia; o campo espacial é dos poderes confirmados.

### R5 · Identidade cinematográfica (22/12/2026)

O responsável rejeitou a R4: os poderes ainda pareciam genéricos e pouco evocavam os filmes. Manter modelo original e as melhorias de sincronização/gestos. A aparência deve tornar reconhecível cada Joia mesmo sem o nome ou a cor. Referências primárias: [Disney, recap do MCU](https://www.disney.co.uk/movies/avengers-infinity-war/marvel-cinematic-universe), [Wētā FX, Guerra Infinita](https://www.wetafx.co.nz/films/filmography/avengers-infinity-war) e [A Call to Action](https://www-ext.wetafx.co.nz/articles/a-call-to-action). Aether, Tesseract e Olho de Agamotto são referências narrativas; materiais do MineFlux são autorais, não assets retirados dos filmes. Alma tem interpretação visual própria sem alegar manifestação cinematográfica isolada.

- Poder: pressão e eletricidade concentrada; Espaço: abertura azul profunda; Realidade: fluido e fragmentação; Tempo: círculo arcano e regressão; Mente: raio focal e ecos; Alma: passagem e energia espectral; Estalo: convergência e cinzas cosméticas. Não introduzir mudança de bloco, entidade ou benefício de gameplay apenas para representar o efeito.
- R5 tenta combinar materiais originais com planos fixos no espaço (portais/runas/fraturas) e motes. Rio (A), Nina (B), Sol (materiais/renderer), Atlas (eventos reais), Íris (QA/build) e Vega (prévia) compartilham contrato.

- Referência complementar de produção: [ILM, Doctor Strange](https://www.ilm.com/vfx/dr-strange/) descreve a reconstrução reversa de Hong Kong; [D23, origens de Wanda e Visão](https://d23.com/wanda-maximoff-and-visions-mcu-origins-explained/) contextualiza a consciência ligada à Joia da Mente.

- Atlas diferencia recibos reais de extração, sem inventar alvos: Realidade acrescenta o drop raro e então emite traço; Alma consome carga válida (a recarga da ferramenta depende de condição própria); Mente usa eco de ferramenta em bloco minerável exposto e só emite marca no sucesso de destruição. R5 renderiza o Éter no bloco confirmado, essência âmbar de retorno ao pulso, e marca/feixe dourado apenas quando eco e alvo/rodada confirmados coincidem. Ausência de eco correto mantém apenas a marca. Não há novas entidades ou mudança de regra de extração. Teste puro StoneReceiptTest cobre trajetórias, limites e associação exata.

- Sol implementou 12 materiais no atlas RGBA e planos fixos de mundo para portal, runa e fratura, feixes contínuos com recorte de proximidade e uma cota compartilhada; gerador autoral e validador. R5 não copia texturas ou imagens de cinema. Após revisão visual, Rio reduziu emaranhado do Éter e reforçou cinzas; Nina engrossou a bainha do feixe da Mente e retirou silhuetas humanas de Mente. Atlas/Sol corrigiram normal da face do Poder em ângulos oblíquos, sem orientar portais/runas a blocos inexistentes. 50 verificações isoladas do coordenador incluem seis faces e rotação da câmera.

### Atualizador 0.48 · pedido adicional antes da integração (22/12/2026)

Responsável autorizou o envio da R5 e pediu incluir atualização pelo Minecraft: ao abrir, detectar release oficial, perguntar se deseja atualizar, após Sim baixar e validar, fechar o jogo e substituir o JAR. Sem download ou troca antes do consentimento. A substituição não deve tocar saves nem o servidor remoto, a versão anterior precisa ficar recuperável, e não se deve rodar o JAR baixado diretamente. Para reabertura, usar somente launcher/instância reconhecidos sem recuperar/repassar argumentos de autenticação; caso contrário explicar a necessidade de reabrir manualmente. Referências primárias: [GitHub Releases API](https://docs.github.com/en/rest/releases/releases#get-the-latest-release) e [Prism Launcher CLI](https://prismlauncher.org/wiki/getting-started/command-line-interface/).

- Atlas: feed e download restritos ao repo; Nina: integridade e metadados do artefato; Rio: transação após saída e reabertura segura; Sol: fluxo de confirmação no menu; Íris: QA/build e Vega: revisão da segurança/launcher. Coordenador integra após verificação.

- Limites operacionais: a API pública de Releases/latest apontava para v0.34.0 na consulta de 22/12; um cliente 0.48 não faz downgrade. Push e artefato do Actions não tornam uma release atualizável. Instalar manualmente a primeira versão que inclui o atualizador; versões futuras devem ter Release pública estável, asset oficial no nome `mineflux-X.Y.Z.jar` e digest SHA-256. Quando NeoForge/Minecraft em execução não são o baseline 21.1.244/1.21.1 validado, a atualização é suprimida.

- Revisão cruzada: Iris/Vega detectaram espera do helper na thread gráfica e baseline de NeoForge ambígua. Sol/Rio moveram validações pesadas e preparação para worker, gate explícito READY→COMMIT (1 byte) apenas enquanto a mesma tela ainda é segura; abort/EOF não instalam. Baseline verificado via ModList; oferta recebida fora do menu aguarda retorno. Detectada falha anterior pelo estado limitado da transação. Prism só com executável ancestral e raiz/instância verificadas; não se lê commandLine de Java.
- Testes de instalação em processos Java descartáveis: original permanece enquanto o pai está aberto, troca após saída/commit, backup idêntico; abort, EOF, hash errado, downgrade, destino incorreto, symlink e stage externo preservam original. Guardados backup e helper fora de mods; incoming removido após sucesso. Não houve prova de launcher/cliente Windows real.

### Correções após partida real do responsável (22/12/2026)

O responsável observou, em screenshots do Minecraft, Manopla vazia equipada no nível 13, transporte e máquinas suspensos e desproporcionais. A causa da Manopla foi regra explícita de renderização em estágio zero dentro da mina. Reunir proprietário/observador numa mesma guarda de progresso; nenhuma luva vestida antes da primeira Joia legítima. Preservar menu, poder real, experiência e dados.

As geometrias antigas do pórtico da praça e das prensas estavam respectivamente 2,8 e 1,445 blocos acima do piso, sem interseção com voxels em 480 fases; o diagnóstico foi incoerência de apresentação e suporte, não corrupção confirmada de save. Corrigir com modelos compactos e vinculados à arquitetura existente: talha única no cais de recebimento do Mercado sob viga real, máquina no nicho norte da Ferro atrás da guarda. Não alterar geometria de bloco, hitboxes, caminhos nem mapa do jogador.

- Atlas: trava local/remota, seis suítes de gesto e progressão; Sol: NexusTransport, Nina: IronFoundry, Rio: encaixe espacial e confronto com layout, Iris: testes/build, Vega: comparação visual. Coordenador integra a renderização, culling/ambiente e documentação.
- O responsável também questionou a qualidade da divisão das minas em duas etapas. A auditoria geral deve examinar fluxo, função, progressão, mapa e UX antes de qualquer remodelagem ampla; correções aqui não equivalem ao diagnóstico total ou reconstrução de todas as minas.

- Rio/Íris confrontaram as novas malhas com voxels reais: testes de alinhamento orientado, ausência de penetração, caminho de contato até o suporte, circulação e visibilidade dos 12 segmentos (480 fases). Mancal e matrizes receberam correção após revisão cruzada. O renderer confere apoio físico carregado antes de desenhar cada cena, evitando mostrar decoração sem suporte em mundos personalizados/parcialmente carregados.
- Regressões de caminho/mercado/8 minas preservadas. Achado separado para a auditoria total: NexusJourneyTest aponta uma marca em V no piso (59,64,16) voltada ao norte, contrária à volta até a doca. Não alterar blocos no meio desta correção; planejar correção de sinalização com migração própria.
