# MineFlux 0.13.0 — Advanced Arsenal

MineFlux é um mod de mineração e progressão para **Minecraft 1.21.1**, **NeoForge 21.1** e **Java 21**. O jogador parte do Nexus, entra em uma das oito minas, minera durante uma rodada e reinveste os ganhos em equipamentos, cartas e melhorias.

## Recursos

- Oito minas com câmaras privadas e progressão por nível e Fluxcoins.
- Mochila virtual e recibos: recursos da rodada não viram drops nem itens vendáveis no inventário comum.
- Seis ferramentas evolutivas, arsenal modular, cartas colecionáveis, presets e árvore de habilidades.
- Poderes ativos, combos, frenesi, sinergias e um HUB com oficinas, comércio e portais.
- As ações normais acontecem por menus, HUD, atalhos, NPCs, portais e itens — não exigem comandos no chat.

## Instalação e jogo

Use Minecraft 1.21.1 com NeoForge 21.1 no cliente e no servidor, com a mesma versão do mod em ambos. Coloque o JAR do MineFlux na pasta `mods` de cada instalação.

Atalhos padrão (podem ser reconfigurados em **Opções → Controles → MineFlux**):

| Tecla | Ação |
| --- | --- |
| `M` | Menu do MineFlux |
| `H` | Voltar ao Nexus |
| `R` | Mochila da rodada ou resultados |
| `C` | Álbum de cartas |
| `G` | Ativar Frenesi |
| `V` / `B` | Poder da ferramenta / da carta |

No Nexus, use o Operador ou um portal para iniciar uma rodada. Minere recursos aceitos pela mochila e retorne ao HUB para vender o recibo e acessar melhorias.

## Compilar e testar

Requer JDK 21. No Windows:

```bat
gradlew.bat build
gradlew.bat runClient
gradlew.bat runServer
```

No Linux/macOS, use `./gradlew` com os mesmos argumentos. Após um build bem-sucedido, o JAR fica em `build/libs/`. Os testes do núcleo podem ser executados com `bash tools/test.sh` (incluindo Git Bash no Windows).

**Estado conhecido:** `CoreTest` passou na v0.13.0. O build Gradle local está bloqueado por referências preexistentes a `Entity.swinging` em `GearAnimation.java` e `QuantumAnimation.java`; a validação visual no cliente, multiplayer real e migração de save anterior continuam pendentes. Consulte [PROJECT_STATE.md](PROJECT_STATE.md) para os detalhes atualizados.

## Documentação

- [Arquitetura](ARCHITECTURE.md)
- [Design do jogo](GAME_DESIGN.md) e [design da economia](ECONOMY_DESIGN.md)
- [Plano de implementação](IMPLEMENTATION_PLAN.md) e [roadmap](ROADMAP.md)
- [Próxima tarefa](NEXT_TASK.md), [estado do projeto](PROJECT_STATE.md) e [histórico de versões](CHANGELOG.md)
