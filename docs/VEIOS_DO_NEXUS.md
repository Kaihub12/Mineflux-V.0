# Veios do Nexus: diagnóstico, projeto e validação

## Antes da obra

A 0.20.0 corrigiu a chegada e a sinalização. O relatório geométrico dela versus a 0.19.0 mostrou mudanças somente até 23 blocos acima do piso: o horizonte e o contorno das seis plataformas ainda eram reconhecíveis como o mesmo arranjo. Nas minas, as máquinas mudavam, mas o envelope interno repetia paredes e teto. Isso deixa os cenários parecidos mesmo quando a paleta é diferente.

O HUB é gerado por `HubLayout` → `NexusCandidate`, com terreno em `ArcaneCitadel`, rotas em `NexusConnections`, setores temáticos e sobreposições de material. Ele não depende de um pipeline de biomas vanilla. As oito minas usam `MineLayout`: a caixa de cena é 41 × 41, a altura acima do piso é 37, e o poço jogável é 17 × 17 × 12. O servidor reaplica uma câmara no slot da rodada, não gera relevo novo no mundo do jogador.

## Direção e limites

- **Praça e Fenda:** embasamento recortado, apoios visíveis e espaço para o núcleo respirar; roxo concentrado na máquina, sem novo efeito contínuo.
- **Oficina, Mercado, Arquivo e Evolução:** corte de fundição, cais vazado, prédio apoiado em rocha e terraços. O terminal conserva símbolos e entradas; o piso e as cabeceiras guiam a leitura.
- **Pontes e cavidade:** as dez rotas mantêm seus destinos. Estratos determinísticos e escarpas ligam fundações e rocha, sem restringir os vãos de entrada.
- **Minas:** Ferro tem bancadas de pedreira; Cristal, geoda; Magma, garganta de forja; Glacial, falha de gelo; Radioativa, casamata; Abissal, ruína escalonada; Cósmica, observatório; Fluxo, fratura. Nenhuma é apenas outro material aplicado à mesma seção.
- **Invariantes:** spawn do Nexus em (0,65,23); seis NPCs/serviços; portais em X 70, 82, 94 e 106, Z −11 e +11, Y 65; poço, duas escadas, guarda, saída e pesos de minério. Não há alterações nas recompensas, HUD, economia ou progressão.

## Arquivos por responsabilidade

- Fundações e circulação: `NexusFoundations`, `NexusArchitecture` e `NexusConnections`.
- Geologia: `ArcaneCitadel`, `NexusStrata` e `MineGeology`.
- Seções: `MineSections`, `MineLayout` e `MineSectionsTest`.
- Acabamento, migração e QA: classes de geração e snapshots específicos do layout, mais as ferramentas de teste e preview; nenhum deles exige novo mod ou comando no jogo.

## Como ler as evidências

As pranchas e o preview HTML são extraídos do gerador Java e repetem pontos de vista sobre os mesmos blocos. Cores e iluminação são aproximadas, sem simulação do cliente gráfico. Não use tempo do gerador puro como tempo de carregamento do servidor, nem medidas sintéticas como FPS. Os três níveis de evidência são separados: teste local do núcleo, CI NeoForge com save isolado e inspeção com cliente e cópia de mundo (pendente até realmente executar).

## Medição local do gerador

Com Java 21 na mesma máquina e na mesma sessão, cada teste fez quatro passagens de aquecimento e nove amostras. O cenário processa o gerador do HUB e, separadamente, as oito câmaras com o poço na semente 42. Ele grava num arranjo em memória, sem Minecraft, chunks, rede, iluminação ou salvamento real.

| Medida | 0.20.0 | 0.21.0 |
|---|---:|---:|
| HUB, tempo mediano | 42,07 ms | 53,99 ms |
| HUB, chamadas de escrita do gerador | 517.760 | 635.012 |
| HUB, blocos finais não-ar | 459.709 | 482.881 |
| Oito minas, tempo mediano agregado | 5,96 ms | 8,72 ms |
| Oito minas, chamadas agregadas | 669.059 | 634.356 |
| Oito minas, blocos finais não-ar agregados | 193.574 | 194.937 |
| Maior RSS observado no processo Java de cada execução | 190.420 KiB | 186.464 KiB |

O modelo do HUB ficou cerca de 12 ms mais caro e as oito minas, juntas, cerca de 2,8 ms. A observação de RSS varia com JVM e máquina; não demonstra redução de memória. A contagem de chamadas inclui sobrescritas no modelo, não gravações efetivas em disco. Repita com `bash tools/benchmark_layout.sh 15f940f6276bfae9c499aa6048a48f844b87921b`.

O teste de seções verifica 435 lugares alcançáveis e 3.444 posições mineráveis em cada mina, mantendo as duas escadas, a guarda e a saída. A menor diferença de ocupação entre dois perfis internos foi de 1.022 posições, independentemente da paleta. No modelo do HUB, 17.139 posições continuaram acessíveis, com os seis distritos, oito portais e dez pontes.

## Migração e conferência de forma

A versão do Nexus passa para 33 e a das minas para 8. Quatro retratos verificáveis cobrem Nexus v29, v30, v31 e v32. A atualização só aplica uma troca quando o estado atual ainda corresponde ao anterior esperado; não sobrescreve entidades de bloco. A rotina histórica de v1–28 continua disponível. O snapshot v32 vem da árvore publicada da 0.20.0.

O planejador em memória foi cruzado posição a posição com os quatro mapas: 310.739 diferenças v29→v33, 285.083 v30→v33, 240.964 v31→v33 e 237.548 v32→v33, sem divergência ou emissão duplicada. Comparada com a 0.20.0, a última revisão acrescenta 107.785 posições, retira 84.613 e troca o estado de 45.150. O limite vertical do Nexus não mudou (Y22–124). Isso mede geometria, não escritas reais nem qualidade visual por si só.

A CI inclui três partidas em cada um dos quatro saves descartáveis (criar, migrar, reabrir), verifica os marcadores protegidos e lê no registro do NeoForge todos os estados emitidos pelas oito minas. Até esse teste passar, não integrar na main.
