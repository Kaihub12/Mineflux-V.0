# Estado do MineFlux 0.5.0

M1 a M5 implementados. O HUB, as minas, as rodadas privadas, a mochila virtual e a venda por recibo permanecem. A Engenheira abre a oficina para adquirir, comparar, equipar e evoluir as seis ferramentas. A seleção entra em vigor na próxima rodada. A Picareta de Serviço continua disponível sem custo.

Cada ferramenta tem um modelo voxel, textura original, raridade, requisitos e cinco níveis. Fortuna, área, cadeia e duplicação alimentam a mochila existente. As quebras adicionais usam a mesma autorização da quebra normal e só alcançam a paleta gerada no poço do jogador. O recibo guarda a ferramenta, o nível e os multiplicadores aplicáveis à rodada.

## Verificação

- `bash tools/test.sh` passou com JDK 21. Inclui catálogo, progressão, chances, geometria de área e cadeia, limites da mochila, multiplicação e recibos.
- O Gradle 8.14.3 parou em `createMinecraftArtifacts`. O Maven do NeoForge retornou HTTP 403 para `neoform-runtime:2.0.31`.
- Compilação do mod, inspeção dos modelos no Minecraft, conexão dedicada e testes em jogo pendentes.

## M5

Quinze cartas, sete raridades, loja do Curador, pacotes, evolução e composição de decks implementados. A v0.5.0 usa protocolo 5. Os testes de núcleo incluem venda a 12×, revisão obsoleta, pacote, evolução, mochila e congelamento do recibo. O teste integrado em Minecraft continua pendente devido ao HTTP 403 ao resolver NeoForm Runtime.
