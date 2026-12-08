# Changelog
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
## 0.5.0 — Flux Cards
- Curador, coleção persistente, 15 cartas, pacotes, filtros, evolução, slots e efeitos combinados por rodada.
## 0.4.1 — Visual Overhaul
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
