# Radioativa / Abissal: gate NeoForge em cópia descartável

Proposta **sem ativação** para QA em Minecraft 1.21.1, Java 21. Apenas este diretório e `tools/test_mine_ra_runtime.sh` são adicionados. Não sobrescreve o gerador, fontes da aplicação, workflows, saves, fixtures dos pilotos ou arquivos da M/G. A cópia V2 sob `pure/` é entrada de teste, não um source-set de produção.

**Base de comparação:** `bade9a55c2094cd6e631218a58c297f440b3e143`. Os 25 blobs exigidos são idênticos aos do commit, incluindo fixtures M/G e dos estágios anteriores. O SHA-256 do ZIP pure V2 de origem é `e9084e37e5cdfc799dcc44a5557fb9b2e1ef7a6b86a8c5e7ab163afb00f3a1c6`; o fonte puro extraído é `cd3e07c80f196ef4de46280d9d72b7ba5c581c454590ec203ec7465379e660e2`.

### Execução após aplicar apenas as adições à base
```bash
BASE="$PWD"; F=tools/fixtures/mine_ra_runtime
python3 -B "$F/test_prepare.py" "$BASE" "$F/pure"
python3 -B "$F/verify_offline.py" "$BASE"
bash tools/test_mine_ra_runtime.sh "$BASE"
```
O runner dedicado cria um diretório novo em `TMPDIR`; cada rodada deve usar seu próprio diretório. Requer dependências oficiais do Gradle/NeoForge disponíveis. Os limites/guarda de identidade falham fechados. As três JVMs (`seed → verify → reopen`) compartilham **só** o save isolado da rodada. A terceira JVM lê as duas câmaras já salvas: proprietário, forma/estáticos e 3.444 blocos do ciclo 1, sem criar builder nem regenerar terreno.

### Critérios de aprovação

| Mina | Cota | Deck total (galeria + duas pontas) | Rotas (rápida/etapa II/par) | Retornos por escotilha | Pior pé |
| --- | ---: | ---: | --- | --- | ---: |
| 4 Radioativa | 58 | 43 = 41+2 | 8 / 27 / 25 | 39 / 33 | 37 |
| 5 Abissal | 55 | 69 = 67+2 | 11 / 27 / 29 | 34 / 32 | 37 |

Nos três estados (cheio/meio/vazio), conferir cada pé autorado, o exterior não autorado inteiro, os cantos e as duas faixas da rampa (196/483 pares de volumes varridos). Expor um minério de apoio no poço **não** cria um novo pé autorado. A meia máscara determinística remove exatamente 1.722 posições, incluindo os dois blocos de corpo sobre o apoio histórico sentinela. Toda coordenada + estado ordenados dos ciclos 0/1 devem bater com o preenchimento histórico; as mutações e o preenchimento de QA não são a regeneração comercial do jogo. A invariância de escopo deve incluir as fases antigas, staging e M/G. Não chamar corpos AABB de dois clientes reais.

**Validado localmente:** 9 testes de criação/recusa, parse Java 21 dos 5 arquivos gerados, 5.488 asserções offline (incluindo a geometria congelada, 12 recusações por mensagem exata, 7 sementes por mina) e bash -n. A fronteira local não forneceu a distribuição Gradle 8.14.3: `Network is unreachable` no wrapper antes da compilação NeoForge. Portanto compilação contra os tipos reais, prova das 3 JVMs, resultados nativos e saves de QA só valem depois de CI verde e evidência do SHA exato. Sem alegação de FPS, render, jogabilidade ou multiplayer humano.
