# Estado do MineFlux 0.5.0

M1 a M5 implementados. O HUB, as minas, as rodadas privadas, a mochila virtual e a venda por recibo permanecem. A Engenheira abre a oficina para adquirir, comparar, equipar e evoluir as seis ferramentas. A seleção entra em vigor na próxima rodada. A Picareta de Serviço continua disponível sem custo.

Cada ferramenta tem um modelo voxel, textura original, raridade, requisitos e cinco níveis. Fortuna, área, cadeia e duplicação alimentam a mochila existente. As quebras adicionais usam a mesma autorização da quebra normal e só alcançam a paleta gerada no poço do jogador. O recibo guarda a ferramenta, o nível e os multiplicadores aplicáveis à rodada.

## Verificação

- `bash tools/test.sh` passou com JDK 21. Inclui catálogo, progressão, chances, geometria de área e cadeia, limites da mochila, multiplicação e recibos.
- O Gradle 8.14.3 parou em `createMinecraftArtifacts`. O Maven do NeoForge retornou HTTP 403 para `neoform-runtime:2.0.31`.
- Compilação do mod, inspeção dos modelos no Minecraft, conexão dedicada e testes em jogo pendentes.

## M5

Quinze cartas, sete raridades, loja do Curador, pacotes, evolução e composição de decks implementados. A v0.5.0 usa protocolo 5. Os testes de núcleo incluem venda a 12×, revisão obsoleta, pacote, evolução, mochila e congelamento do recibo. O teste integrado em Minecraft continua pendente devido ao HTTP 403 ao resolver NeoForm Runtime.

## Governança e Estado Atual (2026-12-08)

- Criado [AGENTS.md](AGENTS.md) na raiz do projeto (`mineflux/`) com as regras permanentes de desenvolvimento, comunicação em português brasileiro, atualização obrigatória da documentação de continuidade e independência de comandos no chat do Minecraft.
- **Estado v0.7.0 Playable Alpha**: M1 a M7 implementados no código (`mod_version=0.7.0`, protocolo de rede `5`).
  - **M6**: `MiningRound.baseValue`, `FluxCard.byId`, `Hud` com largura dinâmica, decomposição `Mina × Equip. × Cartas`, total cumulativo (`2 × 2 × 3 = 12×`), bônus de deck localizado e aviso de recibo pendente no HUB; `RoundScreen` com fórmula `Base $ × Total×`, status do recibo, exibição de `Picareta de Serviço` quando sem ferramenta evolutiva e tooltip com subtotal por minério.
  - **M7**: modelo 3D próprio de NPC (`HubNpcModel` + `HubNpcRenderer`, camada `mineflux:hub_npc`) com visor, ombreiras, unidade dorsal Flux animada e acompanhamento de cabeça para jogadores próximos; bordas por raridade e sons em `CardScreen`; partículas e sons adicionais no núcleo do HUB, entrada/desbloqueio de minas, explosão/cadeia e conversão da Alquimia; proteção de blocos do HUB contra quebra/colocação fora do criativo e fallback em `ProfileStore` quando `ATOMIC_MOVE` não é suportado.
- **Verificações executadas após as alterações finais (JDK 21.0.13.1+2)**:
  - `CoreTest.java`: passou (`OK: 63504 posições, 3404 caminháveis`), incluindo testes de `FluxCard.byId` e composição `2 × 2 × 3 = 12` entre mina, equipamento e cartas.
  - `gradlew.bat build`: `BUILD SUCCESSFUL`, gerando `build/libs/mineflux-0.7.0.jar`.
  - `gradlew.bat runServer`: servidor dedicado Minecraft 1.21.1 + NeoForge 21.1.244 inicializou sem erros do mod até `Done`.
  - Validação de JSON/idiomas (`120` chaves idênticas em `pt_br.json` e `en_us.json`), inspeção do JAR e teste headless de `HubNpcModel.createBodyLayer().bakeRoot()` + `new HubNpcModel(...)` passaram.
- **Limitação conhecida no ambiente**: `gradlew.bat runClient` interrompeu na abertura do display (`EARLYDISPLAY`) porque o driver/sessão Windows atual não possui suporte OpenGL 3.2+ (`GLFW error: [0x10006] WGL: The driver does not appear to support OpenGL`), deixando os testes visuais e interativos dentro do cliente Minecraft com GPU pendentes.

## Revalidação da fonte RAR (2026-12-08)

- A fonte `MineFlux-0.7.0-fontes.rar` passou novamente por `gradlew.bat build` com Temurin JDK 21.0.13.1+2: `BUILD SUCCESSFUL` (27 s, 4 tarefas executadas).
- O Gradle informou `test NO-SOURCE`; os testes de núcleo e a validação visual no cliente não foram executados nesta revalidação. A validação visual continua pendente em uma sessão com OpenGL 3.2+.
- Retomada de `gradlew.bat runClient` nesta sessão confirmou a pendência: `EARLYDISPLAY` falhou em WGL ao tentar OpenGL 4.6 até 3.2 (`The driver does not appear to support OpenGL`).
