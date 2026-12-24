# Nexus v42 — GeometryAdapter NeoForge 1.21.1
Checkpoint de código isolado, base oficial candidata 0.55 PR83 head
`0f2f593e5c99920244ee2a6b547196b684d25924`. Depende do núcleo novo
`NexusRaizes42` e do contrato `core/world/NexusMigrationJournal`,
`NexusWorldContract` de Nina, não altera nenhuma classe preexistente.
Sem registro de evento ou tick. Não incluir como mapa ativo até validação em CI,
runtime/proteção e aprovação de integração.

## Material canônico fixado
- `mineflux:nexus_v2`, layout 42, 242037 blocos / 110 chunks,
  digest `bda3ce5ad2f4c6dace881702e1d88ae4548e63987bb8bd3d14e5331140254443`.
- O protótipo anterior tinha 208 grass_block, 65 cobertos; eram suscetíveis
  à conversão vanilla por random ticks. Root autorizou substituição no
  compilador original por moss_block. Só o material mudou; nenhum voxel,
  serviço, rota, seed, coordenada ou posição de placa foi movido nessa revisão.
  834 testes puros aprovados. Não usar o digest anterior.
- Auditoria do palette canônico: sem grass_block, água, fluidos, stairs ou
  slabs no estado final. Adapter rejeita água/grass/BE desconhecido; não
  modifica gamerule ou altera silenciosamente o mapa. Folhas persistentes
  usam distância vanilla até logs, computada sobre o plano completo. WallBlock
  real normalizado por `Block.updateFromNeighbourShapes` no mapa read-only
  virtual, sem tick agendado ou escrita; métodos de mundo não previstos
  lançam erro e bloqueiam (não fingem um valor). Registry real deve estar
  disponível. Nenhuma passagem posterior de escrita irrestrita.
- Em `prepare()`, o recurso inteiro passa hash/canon/registry antes de
  qualquer sink de mundo; valida BlockState, outlines, collision, suporte de
  plaques, roles/approaches, LOS dos alvos, service block IDs, gear backing,
  portais e colisão da trajetória da única semente. Exige estados registrados
  e estáveis. `normalizedDigest()` registra as propriedades derivadas pelo
  registry; o journal continua fixado no digest canônico original. Se novas
  mappings/derivações mudarem, a leitura exata falhará sem reparo automático.
  O material estático não implementa os displays/NPCs: reconciliação e
  autorização só entram em serviço READY, em outra unidade.

## API (Nina/Sol)
`Nexus42GeometryAdapter.prepare() -> PlanData` realiza preflight completo
uma vez antes das escritas. `planIdentity(), sectorCount(), chunkAt(index),
sector(index), expectedAt(BlockPos), blockCount(), normalizedDigest(),
inspectionPoints()`. Setores x,z ordenados e células floor-first; signs
por último dentro do setor (backing no mesmo chunk).

Somente uma chamada de leitura/escrita por tick, por um único controller:
1. Nina comprova dimension ID, owner, journal, backups, ledger, identidade
   etc. e reserva. Adapter sozinho não tem permissão para adquirir tickets,
   chamar getChunk síncrono, entrar em fase READY, publicar, gerar entidades,
   expulsar players, tocar arquivo/legacy, salvar disco ou carregar dados.
2. `blankLoaded(level,sector)` false se unloaded, pendência de entidade,
   player/entidade ou conteúdo; só a dimensão nova 0..255, server thread.
3. Após ticket/entidades prontas: `scan(level,sector,ScanCursor.start(),128,true)`.
   Continuar usando `Check.cursor()` apenas no mesmo setor, mesma fase,
   mesmo loaded chunk; se WAIT reinicia para segurança. BUILDABLE aceita ar
   normal e estados/BE exatos, conta todas as 16 seções e todo índice BE
   (inclusive extra fora de plano). Qualquer outro conteúdo retorna FOREIGN/HOLD;
   a verificação exata false deve ocorrer após escrita e no reopen do
   staging INATIVO, sem reparo de decoração/progresso presumido. A eventual
   reabertura ATIVA é outra camada: `scanReopen(..., ReopenEntityPermit)`,
   exclusivamente read-only, permit autentica geração/owner/manifest/UUID
   exatos. Adapter cruza tags/pose/tipos/role e recusa duplicatas locais,
   estrangeiras ou ambíguas; não remover entidades geradas anteriormente.
   Sem permit, não aceitar entidades em estágio/reopen. Requer proteção
   runtime e identity callback real ainda não integrado.
   Player presente em nova dimensão retorna WAIT/reset cursor, nenhuma
   alteração; controller espera a recuperação/evacuação segura, não HOLD
   irreversível por timing de login. Active ServiceBlock true que difere
   exclusivamente por propriedade active pode estar no pulso 12 ticks:
   WAIT-only em REOPEN ativo, nunca escrever reset; controller mantém ticket
   block-ticking temporário, espera expiração vanilla e limita timeout.
   Nenhuma tolerância para alteração arbitrária, ausência de tick -> HOLD. Não expor cursores a client.
4. `apply(level,sector,cursor,128,permit)` exige callback interno de Nina
   revalidando a autoridade do journal para cada posição originalmente AIR.
   `Step.status EXACT` indica SOMENTE lista de células percorrida, ainda
   não prova setor inteiro. `Step.writes` conta bloco e payload BE próprio
   separadamente, máximo 32; custo conservador 10/13 ops por célula, 128
   por chamada, antes de setBlock check loaded/dimension/ocupação novamente.
   Não sobrescreve expected/foreign, não ativa serviço. Oito sinais são
   localizados por Component.translatable, encerados, inicializados apenas
   no mesmo setBlock autorizado AIR→expected. Se crash entre bloco e
   payload, replay retorna HOLD (nunca edita sign preexistente). Flags
   UPDATE_CLIENTS|UPDATE_KNOWN_SHAPE, sem mutação de vizinhos indiscriminada.
5. `scan(..., false)` com cursor inicial, flush real do setor + readback;
   commit no journal por Nina apenas depois da durabilidade. Após todos,
   scan global read-only e verificação das âncoras/identidade, ready pointer
   e guards da nova dimensão. Nenhum serviço ativo só porque o ID existe.
   BE position index (inclusive pending NBT) é conferido antes de materializar
   qualquer BE; esperado AIR com índice de BE, BE fora da lista ou tipo/payload
   não autorizado → HOLD. O orçamento conservador atual permite ~12
   blocos por tick (242k/12/20≈17 min de placement teórico + preflight, scans,
   loads, saves e retry); não prometer tempo de preparação sem benchmark real.

## Teste NeoForge real preparado (NÃO executado neste ambiente)
`tools/fixtures/nexus_rebuild/Nexus42GeometryWitness.java` é fixture
sem hook de produção, apenas overlay descartável da CI oficial.
`prepared(plan)` registra estados reais, contagem (242037, 9509 folhas,
1311 muros, 8 sinais), propriedades e ordem de setor. `verifyLive(level,plan)`
requer world explícito descartável (env MINEFLUX_NEXUS42_GEOMETRY_WORLD para
server.getWorldPath(ROOT) e marker nexus42-geometry-disposable.guard). Chamado
antes da admissão de entidades/NPCs, depois de staging real, incluindo depois
de ticks e restart. Verifica todos os estados exact, contagem de seções/BEs,
update de shape vanilla dos muros, backing/carga NBT dos sinais, 46
BlockHitResults reais com ClipContext.OUTLINE/FakePlayer, colisão dos pés de
NPCs e poses QA e 432 amostras de posição da semente. O fixture pode carregar
chunks da dimensão nova descartável síncronos para a auditoria; o adapter
**não**.

Evidência atual: Java 21 syntax parse passou (*não compile com MC*), 834
regressões geométricas Java puro e análise da paleta. Gradle/JAR/
NeoForge runtime não disponíveis no ambiente deste agente. Sol está
confeccionando gate de estágio/chunk/foreign/legacy/durabilidade e coordena CI.
Pendente: verificação de API/registry/normalização shapes no servidor real,
persistência após ticks+restart, colisão das entidades reais após ativação,
orçamento/performance medidos, aprovação gráfica e multiplayer. Não afirmar
que o novo mapa está jogável ou seguro para substituição até esses gates.
