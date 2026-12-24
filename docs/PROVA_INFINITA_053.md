# Prova Infinita 0.53 — Meridiano Partido / Travessia da Confluência

**Estado: release normal publicada.** Implementação dos seis agentes, testes puros, Gradle, NeoForge dedicado e CI cumulativa concluídos. Cliente gráfico e multiplayer humano pendentes. A Prova clássica da mina Flux (ação 9, 30 coletas/90 s, prestígio) permanece intacta. A nova travessia é voluntária, exige as seis Joias, não exige medalhas 0.52, e oferece desafios próprios sem recompensas econômicas. Nenhum save pessoal é usado.

## Contrato de experiência

1. **Cartografia** — ler o terreno e escolher uma das duas rotas (x7/z16 ou x23/z16), chegar à âncora x15/z23. A via escolhida determina a entrada energizada no Tear.
2. **Tear** — quatro placas físicas e uma rede visível; rotear energia para dois destinos, sem dissipador; confirmar em x15/z41. Uma solução válida altera o abrigo disponível na próxima fase; erro permite revisão, e esperar sozinho não resolve.
3. **Êxodo** — guiar um eco cenográfico até dois pontos de abrigo ligados à escolha anterior e cruzar a saída junto dele. A pressão é anunciada por forma e posição com janela suficiente, não dano real; falha não remove itens. Sem salto obrigatório.

12 estilos equipados legítimos oferecem uma intervenção opcional por tentativa; rota neutra sempre viável. A confirmação dos selos A/B é idempotente e separada do prestígio/XP/FC/inventário. O relógio, estado e recompensas são autoridade do servidor. Não há payload de vitória.

## Arquitetura e equipe

- Atlas: sessão/autoridade, cross-dimension, saída/cancelamento/reentrada, bloqueios de rodada ou Guardião ativo; API de rede privada. Proteger modo de jogo/retorno externo; protocolo 39.
- Rio: core puro de três fases, board e intervenções, matriz 2 rotas × 2 abrigos × 13 estilos (inclui neutro).
- Nina: dimensão `mineflux:infinity_trial`, 32×64, journal próprio incremental, limite de 128 operações/32 escritas por tick e no máximo um ticket; não alterar geometria do Santuário. Mapa legível por piso, forma e posição.
- Íris: apresentação 3D do estado servidor, sinais/eco/energia e pressão, movimento reduzido, uma camada HUD compacta; sem partículas no mínimo, sem entidades de apresentação, sem captura fictícia.
- Sol: registro persistente independente, codecs/NBT real, lifecycle server-side, dois atores sintéticos, retorno e replay.
- Vega: revisão cruzada, driver independente, migração real 0.52→0.53 em mundo descartável, sentinelas e regressões.
- Coordenador: contratos, integração, rede/UI/idiomas, testes, revisão de conflitos, docs, CI e JAR. Nenhuma versão estável antes de validar critérios aplicáveis.

## Aceite (servidor automatizado aprovado; cliente/humanos pendentes)

- Core: todas as combinações de rotas/estilos neutros e assistidos, solução por ação real, estados fora de fase recusados, tempo e cancelamento, repetição sem prêmio adicional.
- Geometria: BFS/colisão/visada, caminho alcançável sem salto, entradas/saída com chão seguro, digest e proteção de intervenção externa; retomada interrompida sem reconstruir COMPLETE.
- Servidor: dois FakePlayer independentes, concorrência, autorização, ação física, morte/logout/retorno, reabertura e entrada com seis Joias; comparação de progresso/inventário/moedas/XP/medalhas e prova clássica. Não confundir com humanos.
- Cliente: pistas legíveis sem cor/partículas/áudio, HUD 320×180 PT/EN, reduzido sem movimentos desnecessários, nenhuma renderização fora da dimensão/sessão. Mostrar capturas reais se houver; FPS e teste humano não inventados.
- Cumulativo: Gradle/JAR, traduções/assets, 0.52 Guardiões e migração Santuário, todos os gates anteriores. JAR oficial verificado por SHA-256 e manifesto; release normal após gates automatizados; aceite gráfico/humano identificado como pendente.

## Resultados e revisão de 23/12/2026

- Rio: implementação das três fases e 12 intervenções, 395.252 assertivas Java 21, 768 avaliações de redes, 100 percursos em BFS sobre as células reais a cinco ticks por bloco (48 intervenções, zero resets forçados).
- Nina: 6.856 blocos, 1.667 células de circulação, 1.430 apoios 2×2, 14 alvos, oito chunks; segmentos A 12/5/15, B 12/9/15. Digest `19be6419cea2bcf26ed387da03d1de9944e4f9e0e8bc753a7efc64890ad3bbde`. Revisão artística acrescentou arcos segmentados, astrolábio vertical e marquises sem tocar circulação ou alvos (Y≤67 preservado). Reabertura verifica estrutura sem apagar drops vanilla de jogadores; terreno virgem/incompleto continua fechado contra entidades e blocos estrangeiros. O mapa do Santuário permanece intacto.
- Íris: renderização limitada a estado privado; 7.078.317 amostras/asserções, 37.694 superfícies únicas e máximo de 548/376 quadriláteros (4.384/3.008 vértices incluindo o verso). Não são medidas de FPS. Aviso de pressão tem prioridade sobre saída, pistas continuam sem partículas.
- Sol: codec NBT (120 verificações previstas) e lifecycle de dois atores sintéticos, roteamento físico, replay, morte/reentrada, reabertura gzip; percurso de pré-validação A/B sem resets. Testes do servidor dedicado concluídos na CI, sem humano.
- Vega: revisão independente, 512 configurações do circuito (10 válidas), 28 vitórias a cinco/oito ticks por bloco, 24 intervenções, 91 controles negativos, quatro resets, 4.081 células, 106.274 assertivas. Encontrou risco de drop vanilla impedir reabertura após restart, corrigido na verificação COMPLETE; revisão e correção da fixture de servidor concluídas na CI.
- Atlas: leitura/estado/retorno e proteção de dimensão, correção de primeira construção (aviso READY/HELD apenas a quem solicitou e nenhuma entrada automática posterior), payload privado/replay/cancelamento. Prova clássica de mineração intocada.
- Coordenador: suíte cumulativa Java e testes puros locais, integrações de UI/idiomas, fixtures e gates de CI adicionados. Gradle local não obteve distribuição (rede JVM indisponível); CI oficial compilou NeoForge e executou os gates. Não houve gameplay gráfico, FPS ou teste de duas pessoas.

## Publicação verificada — 24/12/2026

PR #82 (run 51630747892) e main (run 51641501861) passaram todas as 50 etapas. Foram corrigidas as fixtures de transporte FakePlayer e residência FULL de chunks sem reduzir o percurso ou tocar na produção. Main `a87b1b884adf0bd759a5e8d1db161b49d39d87e1`; [release normal](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.53.0) com JAR 10.122.983 bytes/1.653 entradas ZIP, SHA-256 `43108778a702111555d9008ddf0a8f7368f6271c2e8cf72fb9d230f65a9f4ff3` e manifesto vinculados ao commit. Promoção de metadados run 51650881651, sem troca de assets; `releases/latest` conferido. Não são testes de cliente gráfico, FPS, duas contas humanas ou launcher Windows.
