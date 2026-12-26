## 0.55.1 — painel /mf e roteiro visual (release normal publicada)

**0.55.1 — painel /mf + TESTES (publicada):** menu das oito operações e seis ferramentas administrativas, preservando comandos escritos e permissões originais; roteiro de 80 cenários (31 poses fixas e 49 manuais), autorização no servidor, nonce de confirmação e correlação de solicitações. Protocolo 42; atualizar cliente e servidor juntos. [Guia e critérios](docs/QA_MF_0551.md). CI histórica e migração direta da release oficial 0.55.0 aprovadas. [Release normal 0.55.1](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.55.1), commit `1d2ca5a8d9ed93bb4997da77f9715ba7fe0226d9`; [CI cumulativa 51798034292](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51798034292) (62 etapas e 10 no job direto 0.48.1), [publicação 51806387496](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51806387496). JAR 10.423.553 bytes, SHA-256 `dea6a91a725ecea65a563d792c194a8a7d6332033af6521881234f35d3cc8c7e`, idêntico ao artefato da CI; 1.783 entradas ZIP íntegras. Cliente gráfico, FPS, duas pessoas reais e launcher Windows permanecem pendentes.

Nina: backend; Íris: catálogo; Sol: fixtures; Atlas: GUI e integração; Vega: revisão independente; Rio: auditoria dos gates cumulativos. CI isolada 51673522611 aprovada. Gate direto 0.55.0 → 0.55.1 aprovado com JAR histórico oficial e JAR exato; preservar como regressão. Gráficos, FPS e pessoas reais ainda pendentes.

## 25/12 — estado das frentes pós-0.55

Painel /mf 0.55.1 publicado e conferido. Nexus 42 segue em QA isolada com staging e histórico v40/v41 aprovados, sem ativação. Em 25/12/2026, [QA isolada 51812607586](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51812607586), commit `bade9a55c2094cd6e631218a58c297f440b3e143`, passou nos cinco jobs, incluindo Ferro/Cristal, Magma/Glacial, staging e histórico. A fixture Magma/Glacial conferiu 770.341 assertivas no servidor dedicado, 3.444 células do minério por mina, máscaras cheia/parcial/vazia, rotas e colisões nativas, isolamento e reabertura. Artefato de logs 17859301624, SHA-256 `e2820d72f21c0cfd115c085550bebf04ca55deca863a9db2045bdf5689522c2c`, conferido. [QA cumulativa das oito minas 51821009866](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51821009866), commit `4ff0968fe1d39e1ccde0f092e8ac51fc0fa5e0f4`, sete jobs integralmente aprovados. Radioativa/Abissal: 752.377 asserções e reabertura em terceira JVM (188.281); Cósmica/Fluxo: 873.698 asserções e reabertura. Todos preservam 3.444 posições por mina, rotas e estáticos. Artefatos RA 17861628823 SHA-256 `b704b56c8406f6f9e45102a552c268a2a8003a9524a66b0e70e6c2e678034d82`, CF 17861329430 SHA-256 `fae41de9bebf3aa34704ee04f42ae91b0bee8a4bc3bbb4d361095b18b08e2772`, staging 17864556349 SHA-256 `be4843ec1319a6e38eef0090edda485bb67b8a465ca8f5fd323ceeeccc27512b` verificados. Revisão visual do Nexus e integração de ativação/persistência ainda pendentes; [Manutenção isolada 51828201422](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51828201422), commit `4a2cc9996eb75a4a3b1dab3f80bb4e564887a148`: 16 JVMs de manutenção mais 6 de histórico, controle/congelamento e reabertura, 8 provas pareadas de relógio nativo; artefato 17865681588 SHA-256 `beefd08d5fd4ab3a7b172345739dcb9387c7472031f6fb0fb9eb848e4519384d` conferido. Guards instrumentados impediram callback atrasado e alteração de claims/perfis, sem nova geração; apenas alteração do Tick de raids.dat demonstrada nesse experimento com pares passivos. Diferenças brutas nos arquivos legados não foram generalizadas como benignas. Ainda não é proteção global nem consentimento persistente. **Gates seguintes, 25/12 às 17h:** a candidata de manutenção real compilou e foi auditada em [51831498840](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51831498840), sem ativar. [Prova nativa 51833268955](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51833268955) registrou 34/40 marcadores nativos, mas foi reprovada em oito comparações de origem Anvil e dois pares por residência incompleta; não prova preservação integral. A [reexecução isolada 51842774850](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51842774850) usa preparação em ticks fixos e exige evidência do formato exato de cada arquivo antes de interpretar padding final, sem escrever no MCA. [Campanha 51828209736](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51828209736) completou seis JVMs e 12 janelas de JFR, mas falhou na igualdade de aquecimento, antes de qualquer conclusão comparativa. A [reexecução 51842555692](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51842555692) fixa a preparação antes das mesmas janelas medidas e mantém todos os vetos. **Atualização às 19h15:** [51842555692](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51842555692) completou a coleta dedicada controlada: seis JVMs AB/BA/AB, 12 janelas de 6.000 ticks, 72.000 ticks e 3.456.000 leituras. Artefato 17876205917 (SHA-256 `a6e8b3f1389d5805fcca0e62bbcc9c10320459cfdc8f7bd96734756bebcb705c`), 133/133 arquivos conferidos, JFRs revisados independentemente. Protocolo de coleta aprovado; a própria campanha declara `performanceGate: not evaluated`. Não há conclusão de desempenho geral, memória retida, FPS ou uso por jogadores. A manutenção [51842774850](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51842774850) registrou 40 marcadores nativos, mas reprovou 16 comparações de preservação. O diagnóstico focal [51849733564](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51849733564) foi interrompido por HTTP 403 de limite de API antes de qualquer execução nativa. A [nova coleta focal 51856042850](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51856042850), commit `f7814f78528db30bd609f5956cce179319b147d1`, corrige somente a leitura de metadados de release em etapa de QA com token restrito, sem relaxar o teste integral de 40 JVMs. **20h13:** a coleta focal [51856042850](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51856042850) completou oito execuções nativas; três de quatro comparações continuaram bloqueadas. Artefato 17876501239 SHA-256 `46f8fc86ed16ad398470028876219c48d4ee9fba4b922000c8a772b69653dd82` (75 arquivos). Mesmo o controle passivo com tickets de residência gera um protochunk antigo e altera filas de folhas; no layout 41, atributos do guia são materializados e as duas filas já diferem antes do armamento. Não atribuir toda a divergência ao mod nem presumir que seja benigna. Preservar o veto integral. Investigar o arquivo legado fechado, isolado de qualquer servidor gravável, separadamente dos testes de escritores. **21h19:** [cópia fria sintética 51863296583](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51863296583) aprovou dois casos positivos, 30 recusas e revisão independente, apenas Linux. [Diário externo sintético 51869846547](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51869846547), commit `793475142a0c5ae224b0849ad8118e948204d4c2`, aprovou 11 testes de processos e revisão separada, incluindo resposta de emissão perdida, CAS, interrupções e restauração dos dados. O controle demonstra que restaurar o próprio diário retrocede o estado; não há âncora independente, nem ponteiro Java integrado, nem prova de durabilidade elétrica. [Checklist de rotas pré-abertura](https://github.com/Kaihub12/Mineflux-V.0/blob/793475142a0c5ae224b0849ad8118e948204d4c2/docs/QA_NEXUS_NO_LEGACY_OPEN.md): a fixture atual depende de HUB antigo aberto; as minas v2 são registradas temporariamente, e login vanilla pode cair no overworld se o destino persistido não existir. Próximo gate: boot/reabertura sintéticos sem stems legados, mantendo tipo compartilhado e bloqueio de admissão. Nenhum save pessoal alterado; não houve teste gráfico, FPS, launcher nem multiplayer humano.

## 0.55.0 — Estalo + Ascensão Suprema (release normal publicada)

**Migração complementar validada em servidor dedicado:** Rio e Vega revisaram e reforçaram as duas provas 0.48.1→0.55 e 0.54 interna→0.55; quatro testes estáticos por gate passaram. Oráculo independente da versão de origem congela recibo, saldo, recursos, XP/equipamento, perfil canônico e peer; candidata compara antes/depois de venda única, replay e reinício, sem fingir login real. CI cumulativa da PR e da main aprovada, inclusive as três migrações diretas e o job independente de 0.48.1. [0.48.1](docs/QA_STABLE_0481_055.md) · [0.54](docs/QA_DIRECT_054_055.md).

Nina: núcleo/lease/jornada; Íris: poses; Atlas: projetor; Rio: migração; Sol: regressões de rede; Vega: revisão independente; coordenação consolidou e protegeu o conteúdo local. Suite pura, geometria e tradução, CI NeoForge e JAR aprovados. [Release normal 0.55.0](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.55.0), commit `2fc9cb1df19e157e7c2b22434d6eaf9506ba3b29`; [CI cumulativa main 51730223541](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51730223541) (56 etapas no job principal, job de migração direta 0.48.1 e regressões aprovados), [publicação 51740424603](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51740424603). JAR de 10.338.080 bytes, SHA-256 `1a4efcb256248818e56605b384bd496dc64788a59e9c4aa131e16840b57cb010`, CRC, versão e manifesto verificados; idêntico byte a byte ao artefato da CI. Protocolo 41. Cliente gráfico, FPS, duas pessoas reais e launcher Windows ainda não validados. [Provas e pendências](docs/ASCENSAO_055_INTEGRACAO.md).

## 0.54.0 — O Estalo (checkpoint interno validado; sem publicação)

Frentes de pose (Íris), domínio/render (Rio), servidor (Atlas), rede (Sol), 0.55 independente (Nina) e revisão RH (Vega). Local: 686.577 + 1.245.953 + 18.626 verificações de núcleo/field/codec, teste do adaptador com stubs. Checkpoint interno 0.54 verificado: commit `c7d00d94da22a7b35e10d2b362019dc84d0c7e47`, tag `qa/mineflux-0.54.0-verified`, CI da branch exata [51651314998](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51651314998) (todas as etapas aprovadas), gate de tag 51665254317. JAR 10.176.978 bytes, 1.681 entradas ZIP únicas, CRC/manifesto/versão conferidos e SHA-256 `ba2a243af49913d51eb384b8a86108564c7bd1be95f6dae55beb2de10c882037`. Sem release pública 0.54; sua entrega foi incluída na release normal 0.55.0 após CI integral. Cliente gráfico, FPS, duas pessoas reais e launcher Windows permanecem pendentes. [Contrato](docs/ESTALO_054.md).

## 0.53.0 — Prova Infinita (release normal publicada)

Ondas A/B seis agentes concluídas, revisão C/D em andamento: Atlas sessão/rede e segurança de dimensão, Rio mecânica, Nina terreno, Íris apresentação, Sol NBT/lifecycle e Vega validação independente. Testes puros: 100 percursos/395.252 verificações de Rio, 28 vitórias/106.274 verificações independentes, 7.078.317 verificações de apresentação; PR #82 e CI cumulativa main `a87b1b884adf0bd759a5e8d1db161b49d39d87e1` aprovadas (run 51641501861, 50 etapas), incluindo retorno, lifecycle, duas rotas, reabertura 0.52→0.53, históricos v29–v39, recuperação do Nexus e NPC. [Release normal](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.53.0), SHA-256 `43108778a702111555d9008ddf0a8f7368f6271c2e8cf72fb9d230f65a9f4ff3`, 10.122.983 bytes, 1.653 entradas ZIP, manifesto conferido; promoção de metadados verificada sem alterar os assets (run 51650881651). Cliente gráfico, FPS, duas pessoas reais e launcher Windows não testados. [Contrato](docs/PROVA_INFINITA_053.md).

## 0.52.0 — Guardiões do Infinito (candidata publicada)

Atlas (sessão/entidade), Rio (12 rotas e 173.940 verificações Java incluindo invariantes por tick), Íris (seis rigs), Nina (geometria e validação server-side), Sol (persistência e fixture), Vega (24 percursos e 36 controles independentes, revisão crítica). Root consolidou contratos, protocolo 38, UI/medalhas, idiomas e gates. A CI da PR #80 aprovada e merge da 0.51 `fb6d80c927ea9378ee01889fa5aeadd923486a4b` confirmado; JAR oficial 0.51 publicado e conferido. PR #81 e CI cumulativa main `904d8ff7122ee0b62f7a868dc2150222c8a5df53` aprovadas (run 51470766780). Seis guardiões, doze estilos, lifecycle, migração 0.51→0.52 e regressões anteriores passaram. [Release pública](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.52.0), SHA-256 `30bcc6250933e32b844e2dcb228e87a457111d57d4c91174720e8cf3a166f03c`, JAR/manifesto/ZIP conferidos. Cliente gráfico, FPS e humanos pendentes. Não editar saves pessoais. [Mecânicas e critérios](docs/GUARDIOES_052.md).

## 0.51.0 — Santuário Cósmico (candidata publicada)

Nina: geometria 21.219 posições, 4.897 pisos conectados, dimensão nova, preparação por ticks, recuperação segura. Íris: 48 modelos com quatro fases e 299 checks de apresentação; Sol: 12 estilos, testemunhas, altar, provas, NBT independente, 28.584 checks + 113 variantes e relógio. Vega: 7.461 checks e fixture dedicada de 10 inicializações/26 raycasts aprovada no head 1b8136b; as 12 especializações reais também passaram após corrigir a persistência assíncrona da reserva. PR #80 e CI cumulativa main `fb6d80c927ea9378ee01889fa5aeadd923486a4b` aprovadas (run 51451959381); [candidata pública](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.51.0) e JAR SHA-256 `b8058e4bc3b616b9610908f420732b393179de660d8e0e4af4e0f5090e39186f` conferidos, manifesto e ZIP íntegros. Sem editar saves pessoais. Cliente gráfico, FPS e duas pessoas reais não validados. Protocolo 37. [Contrato](docs/SANTUARIO_EXECUCAO_051.md).

## 0.50.0 — Sinergias do Infinito (candidata publicada)

PR #79 e CI cumulativa da main `a347b49f4ea188e22be58457cde97df0e165eaea`: Gradle/JAR, seis técnicas, quatro sinergias (115 verificações em servidor com atores sintéticos), migrações, recuperação e NPCs aprovados. Rio implementou quatro sinergias e avaliou 35 combinações. [Candidata 0.50.0 publicada](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.50.0), JAR SHA-256 `6bca31f8325b192058dd456fc5ead8b77b8714a9c0f219cf8b8a71b8eec61f6a` conferido. Protocolo 36; cliente gráfico, duas contas humanas e launcher Windows pendentes.

## 0.49.0 — Entrega conjunta R1/R2 (candidata publicada)

CI cumulativa integral aprovada na PR #78 e na main `6f3483f4e082601f77690abdac3d73707568a880`: seis técnicas em servidor dedicado com dois atores sintéticos, Gradle/JAR, migrações v29–39, recuperação v40/v41 e NPC. [Candidata 0.49.0 publicada](https://github.com/Kaihub12/Mineflux-V.0/releases/tag/v0.49.0), JAR SHA-256 `a47777cadf7cf21d6926fde5315ed9492093ac66f45fa08228eb7625b3d01db1`. Cliente gráfico, duas pessoas reais e launcher Windows ainda pendentes. A 0.48.1 permanece disponível.

## 0.48.1 — Onda P0–P3 (publicada) — 23/12/2026

Revisão adicional do patch 4eb0e1 final, sem alterar saves pessoais nem publicar. As seis frentes cobrem proteção de migração/recuperação, dupla/resgate, atualizador, NPC persistido e apresentação. Ver [resultados e gates](docs/REVISAO_PENDENCIAS.md). O Legado do Infinito continua condicionado ao aceite.

## Operação Diagnóstico Total — 22/12/2026

A main 0.47 e PR #76 (0.48 R5) foram auditados em seis frentes. Foram confirmados dois P0 de sobrescrita no Nexus legado v1–28/ausência de metadado, dois P1 de talento de rank zero e saída física condicional da mina. A candidata recebe correções locais e regressões; não declarar publicação estável nem migração de mapas antigos integralmente solucionada. CI, JAR e cliente real permanecem gates; o mapa pessoal não foi acessado. [Diagnóstico e proposta em fases](docs/DIAGNOSTICO_TOTAL.md).

## Correção aplicada nesta rodada

Base registrada: `b04d70c73cb10f338b4de0a034fe284f78d6619a`. O construtor de ProgressionData já normaliza ranks inválidos de nós conhecidos na base; T-01 não foi reproduzido e não há delta de ProgressionData nesta rodada. O reembolso conservador e o resgate de mochila já existiam na base. As proteções P0 de migração e recuperação constam no código; os dois testes em servidor desta rodada têm status **NÃO EXECUTADO: depende de runtime NeoForge**. [Evidência e critérios de reabertura](docs/CORRECAO_TOTAL_RELATORIO.md#limitações).

Continuação da estabilização: o resgate da mina deixou de verificar um poder cósmico bloqueado; o NPC de progressão foi afastado do ponto de chegada da Evolução; descoberta secreta passou a exigir agachamento em posição precisa; convites privados cancelam participantes desconectados; o atualizador limita transações antigas. A suíte local e a validação gráfica são registradas separadamente no relatório; o NPC persistido não foi verificado no jogo. O atualizador não cria lock sem candidatos e protege os backups.

### Pendências de validação da candidata pelo responsável

O [roteiro de aceite manual](docs/VALIDACAO_MANUAL.md) registra como verificar a **mesma candidata** em instâncias descartáveis: migração v29–38 e recuperação após reabertura; convite, desconexão e resgate com duas contas; menu, NPC, placas e segredo a 720p com movimento reduzido; falhas, restauração e poda do atualizador; Gradle, CI e JAR. Os campos de resultado estão pendentes: não equivalem a um teste realizado, autorização de publicação ou validação do save pessoal.

## 0.48.0 · Correções após teste do responsável (candidata)

Capturas no jogo revelaram Manopla vazia equipada antes da primeira Joia, transporte na praça sem apoios visuais e máquinas da Ferro fora de escala/contexto. Corrigir essas regressões separadamente da futura auditoria total do mapa. Nenhuma alteração do save ou das regras de progressão. CI deve ser executada novamente sobre a candidata corrigida antes da main.

## 0.48.0 · Atualização pelo menu inicial (candidata em integração)

Pedido adicional antes do push: detectar release recente ao abrir Minecraft; perguntar antes de baixar, verificar integridade, fechar e substituir a instalação local sem tocar em mundos. Reabertura automática apenas por launcher e instância reconhecidos, sem reaproveitar tokens. Validação da candidata ainda pendente.

## 0.48.0 · Renascimento da Manopla (R5 em integração)

R4 foi rejeitada por identidade pouco fiel às Joias. R5 usa referências cinematográficas como direção de materiais, composição e ação, com a Manopla original e os sistemas reais preservados. Planos de portal/runa/fratura e feixes texturizados, recibos reais específicos e refinamento de leitura móvel. Testes da candidata exata, vídeo e aceite pendentes. Não pressupor fidelidade de mecânicas futuras nem captura gráfica. Sem publicação.

## 0.48.0 · Renascimento da Manopla (R4 em integração)

O visual original restaurado na R3 permanece; a animação dos poderes precisa de reformulação. R4 trabalha efeitos espaciais de carga, movimento, impacto e dissipação; sem mutações do mundo, mudança de poderes ou alteração de saves. Sem alteração remota. Validação e prévia pendentes.

## 0.48.0 · Renascimento da Manopla (candidata R3 em integração)

Decisão visual do responsável: preservar fielmente a Manopla da 0.47. R1 e R2 rejeitadas, sem publicação. R3 restaura os modelos e atlas originais; seis coreografias articuladas independentes, efeitos ligados à gema original, feedback por tick e correção de sincronização de combinação parcialmente gasta. Validação da candidata, vídeo para aceite, CI e publicação ainda pendentes.

## 0.48.0 · Renascimento da Manopla (candidata R2)

Base: 8a410167e184777172c48b7d92cc9a2ebf95ff22 (0.47.0). Protocolo 33; layout, NBT mineflux_infinity_v1, identidade de itens, poderes, custos e economia preservados. R1 rejeitada pelo responsável. R2: novo metal contrastante, braçal e cristal central, sete estágios, vitrine hexagonal, gestos distintos, encaixe confirmado e assinaturas de energia locais com teto; observadores veem o rig, não todas as fitas do dono. Testes de núcleo e recursos foram aprovados localmente; build e JAR R2 em validação. Migração real isolada v34→v39 passou com a R1, não substitui CI R2 das v29–v38. Captura em jogo, teste de duas contas e medição Mesa3D/FPS pendentes. [Critérios e diário](docs/LEGADO_DO_INFINITO.md).

## 0.47.0 · Dupla privada e administração

Protocolo 32. Propostas temporárias por UUID e acesso revalidado antes da entrada. Administração por /mf exige permissão 2. Falta exercício real dos comandos e da sessão com dois clientes.

## 0.46.0 · Fundição

Duplas compartilham coordenada, resistência, dinâmica e reset. Recibos individuais. O cliente renderiza as máquinas e a nova picareta de serviço. Protocolo 31. A simulação não substitui o teste em rede.

## 0.45.0 · Primeiro pulso

Nos níveis 1 a 4, o primeiro pulso de Ferro é automático na terceira coleta elegível. Nos níveis 5 a 40 o pulso é manual. Duplas exigem nível 41. O progresso da descoberta fica na rodada. Protocolo 31 e saves mantidos. A validação encontrou uma chave de tradução duplicada. As novas dicas usam agora o prefixo firstcrystal.

## 0.44.0 · Ressonância

Reações por material e dupla adquirida com alvo individual, onda limitada e projeção local. Mantém a ferramenta da rodada e o save. Suíte local passou. Falta teste gráfico e multiplayer.

## 0.43.0 · Impacto da manopla

O servidor agenda ondas de seis alvos por tick após a carga. GemTrace usa a face atingida e eventos de quebra. A origem na mão é aproximada. Falta conferir em jogo.

## 0.42.0 · Gestos

A luva tem sete estados visuais e o servidor confirma a combinação usada. A broca e a abissal têm movimentos independentes em primeira pessoa e nas projeções. Falta validar no cliente gráfico.

## 0.41.0 · Dominação Mental

Base 93aa1d6, protocolo 28. A Joia da Mente agora invoca ecos por 200 ticks. Remove o rastreamento de minério. Dados persistentes e níveis mantidos. Pendente conferir o gesto e a trajetória em cliente real.

## 0.40.0 · Ascensão Infinita

Base 2d921b8, protocolo 27. Luva em dados persistentes separados com seis etapas e seleção de até três poderes. As seis ferramentas seguem ativas. Prova em Flux, sem mapa extra. O teste do núcleo cobre níveis, seleções e espaços adicionais. Conferência em jogo pendente.

## 0.39.0 · Aurora

Base c5748ab. Layout 39, salas 10 e protocolo 26 mantidos. A 0.38.0 ainda apontava para equipamentos antigos. Os modelos ativos agora vêm dos seis projetos em models/aurora. Falta teste no cliente Windows e no Mesa3D.

## 0.38.0 · Estratos

Nexus 39, salas privadas 10, rede 26. Candidata local sobre f67911f. O primeiro arranjo tocava a margem dos letreiros. A luminária foi elevada e o cobre vanilla foi retirado. Aceite em cliente e CI pendentes. [Escopo e testes](docs/ESTRATOS.md).

## 0.37.0 · Ritmo da Mineração

Candidata sobre `6c7c8c9` (0.36.0-living.3). Layout 38 e protocolo 26. O erro estava no arredondamento do raio e da corrente a partir de zero. `MiningAttributes` agora resolve os bônus sobre fontes reais, e `MiningPattern.Passive` limita os vizinhos distintos. O servidor exige uma ferramenta especializada na compra de Poder. A Varredura usa a maestria existente da ferramenta na Oficina, no Curador e ao entrar na câmara. Dados legados continuam no perfil.

O painel Ritmo compara a XP sincronizada com a da entrada da mesma rodada e usa a duração do recibo. A janela de cinco rodadas é local e descartada ao desconectar. No cenário de Ferro a 45 tentativas/min de referência, a Fratura antiga elevava a taxa de 63,2 para 346,4 XP/min. [Método e limites](docs/RITMO_DA_MINERACAO.md).

Verificação local com JDK 21, `tools/test.sh`, `CutPace 256`, comparação `living-nexus` com 64 amostras, validadores de recursos e traduções, Gradle e validação do JAR. O ambiente tinha só o JRE e a primeira conexão direta do wrapper foi recusada. Um JDK isolado e o proxy do ambiente resolveram a compilação sem alteração no wrapper. A matriz histórica de alvo único, as oito minas e as verificações de persistência permaneceram estáveis. O Gradle ainda emite avisos de APIs obsoletas.

Pendentes na preparação da candidata, a CI remota do commit, os testes de migração de servidor, o cliente gráfico e o multiplayer. As simulações não medem o tempo de jogadores em sessão real.

## 0.36.0-living.3 · Raízes Vivas

A candidata 0.36.0-living.3 registra o layout 37 exato antes de migrar para 38. A geometria muda só na praça da árvore. Reação local, sem blocos atualizados por proximidade, pacotes extras, inimigos ou recompensa. Preserva economia e interiores de minas. Aceite visual e FPS pendentes.

## 0.36.0-living.2 · Nexus Vivo (19/12/2026)

Revisão só de textos em PT-BR: NPCs, setores, estações, chaves, suportes, Guias, HUD e telas. Nenhum ID, protocolo, economia ou geometria alterado. Layout permanece 37. Nomes antigos gravados em displays de versões anteriores não são reescritos.

## 0.36.0-living.1 · The Living Nexus (19/12/2026)

Base Garden 2 exata: `86871b4b905da488b9ad07c49709b7d0ecc40819`, PR #72. Layout 37, com máscara 36 extraída do commit de origem e validada no JAR. Comparação do mundo tem golden exato para o HUB, conserva hash completo das oito minas e mantém iguais simulações e arquivos de economia, progressão e perfil. As migrações são ensaiadas apenas em mundos descartáveis.

A primeira passagem muda os marcos do Nexus e a leitura de estações/portais. Não altera minério, regras, equipamentos possuídos, disposição interna dos poços ou protocolo. Prévia por geometria, não captura do cliente. Aceite visual, multiplayer e FPS não são substituídos por testes headless.

## 0.35.0-garden.2 · Nexus florido (19/12/2026)

Candidata local sobre a 0.35.0. Layout 36, jardins, circulação e estações físicas. Próximas entregas em ordem de prioridade — validar migração e multiplayer, medir desempenho, testar serviços sem textos e completar interiores, sinalização, santuário e minas. Consulte a [auditoria por área e o roteiro de testes](docs/NEXUS_FLORIDO.md). Use uma cópia do save. A versão 0.35.0-garden.1 foi um protótipo visual substituído por esta candidata.

## 0.35.0 — Interface em Foco (2026-12-19)

A preferência PT-BR/EN é persistida no cliente, independente do mundo, do servidor e de `options.txt`. O catálogo local complementa as chaves MineFlux dos Components do cliente, sem reescrever a linguagem global. Os avisos de carta no treino, pavilhão e revelação usam chaves traduzíveis; nomes antigos gravados em displays já existentes não são reescritos por esta atualização.

O HUD é contextual: a mina prioriza nome, tempo, mochila e saída; depois cabe estado útil e poderes. O Nexus agrupa setor, rota, saldo/recibo, mini-mapa e progresso conforme espaço e preferências; só uma interação aparece junto da mira. Talentos e Oficina destacam o item selecionado e reduzem texto de maestria quando não existe próxima evolução. Nada muda no mapa, nos preços, em saves ou no protocolo 26. [Aceite visual/multiplayer](docs/INTERFACE_035_QA.md) permanece separado da compilação, validação do JAR e testes headless.

## 0.34.0 — Pulso da Ferro (2026-12-19)

Protótipo Ferro–Doca. Usa a transição de mochila em estado recebido do servidor e o bônus de saída gravado no recibo. Efeito e tela são locais. Os marcos da Doca reutilizam o pórtico e o guindaste sem colocar blocos. Sem mudar probabilidade, loot, pagamentos, XP, protocolo ou saves. A animação respeita a opção de movimento do Nexus. Sem teste gráfico confirmado; veja [aceite](docs/PULSO_DA_FERRO_034_QA.md).

## 0.33.0 — Expedição do Nexus (2026-12-19)

Última etapa cumulativa sobre a 0.24.0. Une cartão/equipamento, briefing e entrada, extração, venda e reinvestimento numa sequência que se pode retomar sem comando. O resumo e os lembretes são orientação, não autorização de compra, ativação, acesso ou viagem. O recibo preserva valores históricos; mapa, economia, dados persistentes e protocolo 26 não mudam nesta etapa.

O [roteiro único](docs/EXPEDICAO_NEXUS_033_QA.md) distingue ensaio automatizado e migrações de partida real. A compilação NeoForge e as inicializações de saves isolados são gates de CI. Renderização, escala, latência e navegação efetiva por teclado ainda dependem do cliente gráfico. Nenhum PC ou save pessoal foi acessado.

## 0.32.0 — Briefing da Mina (2026-12-19)

Oitava etapa cumulativa. Compara a rodada comum com a adesão à Amostra e explica a oportunidade da Veia separadamente. A Amostra registra o selo ao completar as três faixas com minério aceito; não é pagamento ou condição física de saída. A Veia concede bônus somente com as condições da saída física e prazo. Ambas podem ocorrer na mesma Ferro. O fluxo normal permanece disponível.

O [roteiro de teste](docs/BRIEFING_032_QA.md) diferencia casos de núcleo de teste gráfico. Sem alteração no mapa, perfil ou economia. As mudanças não utilizam save pessoal.

## 0.31.0 — Cartas em Campo (2026-12-19)

Sétima etapa cumulativa. A revelação, a comparação, o Guia, a orientação dentro da mina e o recibo comunicam etapas distintas: item na coleção, cópia no deck, efeito de base, condição/ativação e estimativa. A troca de poder existente ganhou retorno localizado em vez de parecer ativação silenciosa. O recibo conserva total do servidor, fatores e bônus físico registrado e não inventa atribuição de FC por Arcano.

O cenário automatizado e os limites estão no [roteiro de Arcanos](docs/ARCANOS_031_QA.md). Sem alteração de economia, mapa, regras de deck, dados persistentes ou protocolo. Os testes puros não substituem renderização, teclas, latência e leitura no cliente NeoForge. Nenhum save pessoal foi acessado.

## 0.30.0 — Retome a Expedição (2026-12-19)

Sexta etapa cumulativa. A retomada usa o estado existente (dimensão, rodada, recibo e acesso às minas) para explicar o próximo passo. Reconectar com rodada interrompida continua encerrando e levando ao Nexus pelo caminho existente, sem bônus físico; agora sincroniza sem abrir o recibo. As aberturas adiadas são vinculadas a ID e fase. O fluxo mantém sugestão, navegação, venda e entrada como operações distintas.

Não há protocolo, economia, terreno ou codec novo. [Roteiro e regressão de retomada](docs/RETOMADA_030_QA.md). A compilação NeoForge e as inicializações sintéticas são verificadas em CI; login, foco e leitura em Minecraft gráfico precisam de aceite real. Nenhum save pessoal foi utilizado.

## 0.29.0 — Sessão sem aperto (2026-12-19)

Quinta etapa cumulativa. Ajusta os pontos de entrada da sessão para janela pequena e teclado: caminhos no Guia, objetivo ativo no HUD, decisão de extração, venda, comparação na Oficina e próxima mina. A seleção de mina é independente de desbloquear ou entrar; o foco retorna a um controle seguro após confirmação. O HUD mantém texto e símbolo antes do mapa quando falta altura. Sem mudança no mapa, regras econômicas, saves ou protocolo.

Os modelos de layout, foco e os modelos de domínio podem ser testados sem cliente gráfico; veja [limites e roteiro de aceite](docs/SESSAO_029_QA.md). A impressão visual e a navegação real no cliente continuam pendentes. Gradle local não baixou a distribuição; a compilação NeoForge e o teste de migrações dependem da CI. Nenhum save pessoal foi lido ou editado.

## 0.28.0 — Da Doca à Próxima Mina (2026-12-19)

Quarta etapa cumulativa. A volta da mina não termina na venda: o recibo propõe uma próxima mina, a Galeria e o Operador traduzem os requisitos, e o caminho pode ser marcado com uma escolha no Guia. O modelo de acesso distingue a recomendação da autorização: abrir uma mina e iniciar uma rodada são ações separadas, e uma venda pendente bloqueia a entrada. As regras de custos, nível e desbloqueio vêm do servidor.

A primeira CI detectou um tipo inferido estreito demais na legenda do minimapa. A correção declara Component, sem mudar o comportamento. Sem mudança de geometria, preços ou formato de save. Veja [o roteiro de aceite e as regressões](docs/PROXIMA_MINA_028_QA.md). Testes de núcleo e servidor não substituem o aceite gráfico da primeira sessão. Nenhum save pessoal foi lido ou editado.

## 0.27.0 — Escolhas da Oficina (2026-12-19)

Terceira etapa cumulativa, após Rota de Extração. A comparação de ferramentas explicita quando avalia só a ferramenta e os módulos. No Curador a prévia de preset usa a validação do servidor e não salva, gasta nem equipa por si. Os valores de mochila da próxima rodada não substituem os que constam em um recibo histórico. Não são estimativas de mineração por minuto. O protocolo 26 transporta prévias sem mudar o formato dos dados persistentes. Consulte o [roteiro de investimento](docs/INVESTIMENTO_027_QA.md) e a [orientação após a venda](docs/PREPARACAO_NO_NEXUS.md).

A primeira CI detectou uma variável duplicada ao preparar os ícones da Oficina. O nome foi corrigido sem alterar a regra de comparação. O gate checa código, geo/economia anteriores, pacote e migrações. Legibilidade, navegação, controles e diferenças percebidas em partida continuam dependentes de inspeção no cliente NeoForge gráfico. Nenhum save pessoal foi lido ou editado.

## 0.26.0 — Rota de Extração (2026-12-18)

Segunda etapa cumulativa, sobre a 0.25.0. A interface usa capacidade real, relógio de rodada e situação da Veia informada pelo servidor. A situação no HUD e as coordenadas da câmara são dados transitórios: o novo protocolo 25 exige versões iguais no cliente e no servidor, mas não modifica o formato do mundo ou do perfil. A tela de saída distingue conservar a coleta de extrair pela saída física; só esta pode conceder o bônus da Veia estabilizada. A Amostra oferece um selo, não um bônus. [Roteiro e limites da validação](docs/EXTRACAO_026_QA.md).

A margem de aviso de 12 segundos não calcula caminho nem garante retorno a tempo. Os testes de núcleo e servidor não substituem uma partida no cliente NeoForge gráfico. Não foi usado um save pessoal.

## 0.25.0 — Primeira Expedição (2026-12-18)

Base: MineFlux 0.24.0, Nexus v35. Etapa de clareza na primeira sessão: Guia, mapa, revelação das Cartas, recibo e venda, navegação por teclado e verificação de compatibilidade. O gate compara o Nexus e os oito poços com a árvore da 0.24.0, a matriz de economia com as mesmas sementes, e o perfil sintético pela CI. [Aceite da primeira expedição](docs/PRIMEIRA_EXPEDICAO_QA.md). O trabalho foi feito na fonte e em fixtures; não envolve save pessoal. Os testes no cliente gráfico e a percepção do jogador continuam separados dos testes de núcleo e de servidor.

## 0.24.0 — Nexus de Portas Abertas (2026-12-18)

Base: 0.23.0, Nexus v34. O pedido foi reorganizar o mapa, não sobrepor decoração. Seis frentes: planta e acessos, pavilhão das Cartas, doca e percurso de retorno, orientação visual e prévia, minimapa e jornada, migração e QA. O Nexus v35 reorganiza a chegada, a posição dos serviços e a circulação. As minas, os saldos, os IDs de progressão, o conteúdo do álbum e os presets não são redefinidos.

No modelo de caminhada dos blocos, chegada→Arquivo caiu de 168 para 48 passos, e retorno→Mercador caiu de 168 para 80. Os oito layouts de mina e a matriz de equilíbrio conferem com a 0.23.0 (64 amostras por cenário). Não são medidas de tempo ou de percepção no jogo.

A migração usa o snapshot do gerador v34 e faz mudanças por posição; os casos de divergência e blocos com entidade são validados separadamente. Nenhum save pessoal foi lido ou editado. As imagens de comparação, quando geradas, vêm do layout e não são capturas do cliente. O [roteiro de aceite](docs/NEXUS_024_ACEITE.md) separa testes automatizados de inspeção no jogo.

## 0.23.0 — Ritmo do Nexus (2026-12-18)

Base: árvore da 0.22.0. Seis frentes: economia tardia, XP, Arcanos, ferramentas, duração do aviso na Ferro e matriz comparativa. Mantidos os IDs, níveis antigos, portais já abertos, saldos, coleções, presets, mapa Nexus v34 e layout de mina v9. Não foi lido um save pessoal.

Os novos custos e multiplicador descritos em [ECONOMY_DESIGN](ECONOMY_DESIGN.md) são padrões; configurações já gravadas continuam obedecidas. Os ajustes de XP e ferramentas são regras de jogabilidade novas; recibos antigos não são recalculados. [Hipóteses de teste e aceite](docs/EQUILIBRIO.md). Cliente e tempos reais de partida não foram medidos.

## 0.22.0 — Rotas de Ferro (2026-12-18)

Base: 0.21.0, commit `7c1081c`. Implementação em seis frentes após a pesquisa de referências: orientação pós-venda, Veia Instável na Ferro, leitura das cabeceiras do Nexus, módulos nos presets, Ramal Interrompido e Amostra Estratificada.

O snapshot v33 é do gerador publicado, não de um save pessoal. A migração v34 só troca locais alterados que ainda correspondam ao estado anterior e poupa entidades de bloco, como baús. Rotas, poços, escadas, saldo e desbloqueios antigos não são substituídos.

A projeção saiu de 482.881 para 482.947 blocos não ar: 66 posições novas, 53 trocas, nenhuma remoção. O modelo geométrico mantém 17.139 posições caminháveis. O perfil e o pacote guardam o bônus efetivamente creditado, e o protocolo cliente/servidor foi atualizado para 24.

Gate de integração: testes de núcleo e geometria, comparação exportada, build NeoForge, JAR e migrações diretas de v29 a v33. A percepção da navegação, a legibilidade da interface e a diversão do piloto ainda precisam de cliente real.

A primeira CI detectou um erro na fixture de rede: ela usava os códigos antigos de adesão ao contrato. A fixture agora deriva os estados válidos da própria lógica de estratos e ainda exige round-trip do bônus, selo e coleta. As migrações devem ser repetidas no novo commit.

## 0.21.0 — Veios do Nexus (2026-12-18)

Base visual: 0.20.0, PR #56. Local de trabalho: apenas geradores e ferramentas do repositório, sem leitura de saves pessoais. O Nexus usava seis plataformas com contorno circular e pontes repetidas; as oito minas tinham marcos próprios, mas quase a mesma seção atrás deles. Esta rodada verificou cada etapa na ordem: auditoria, arquitetura, geologia, seções das minas, acabamento e QA.

Foram preservados spawn, serviços, NPCs, entradas, saídas, guardas e os dois acessos de escada. Os geradores continuam separados da lógica de progressão, cartas, economia, HUD e saves de jogador. [Diagnóstico, arquivos e evidências](docs/VEIOS_DO_NEXUS.md).

## 0.20.0 — Travessia (2026-12-18)

Base: `47646c9`. O pedido foi avançar além da 0.19.0. Nesta etapa, a prioridade é o enquadramento e o feedback ao chegar, não a altura. Há duas vistas laterais na chegada do Nexus, orientação no terminal, pulso restrito à proximidade e cenografia de entrada nas oito minas. A identificação e o som são pontuais, sem repetição em cada regeneração do poço. A planta de jogo, permissões, equipamento, progressão e saves do jogador não foram alterados.

Migrações isoladas mantêm três snapshots publicados, conforme origem. A geometria comparativa é uma projeção dos blocos reais e não comprova iluminação, áudio ou desempenho no cliente. NeoForge em CI valida os estados emitidos pelas oito minas na migração v31.

A suíte CoreTest, as simulações ArcanaSim, as 87 verificações dos distritos, as rotas e os identificadores dos blocos passaram no Java 21 local. Também foram comparados o enquadramento de chegada e os deltas dos snapshots. Gradle completo indisponível localmente por falha no download da distribuição; execução NeoForge e verificação do JAR dependem do CI. Não houve execução no cliente.

A primeira CI da 0.20.0 detectou um nome de som que não existe no mapeamento do Minecraft 1.21.1. A Abissal agora reutiliza o grave de bloco musical já empregado pelo mod. A revisão corrigida deve repetir compilação, JAR e migrações.

## 0.19.0 — A Fenda (2026-12-18)

Base: `9c448ab`. Lucca avaliou a 0.18.0 como conservadora. Nesta entrega, o alvo não é trocar a paleta: são formas e diferenças de altura reconhecíveis. A praça mantém a implantação, mas as pinças e o mineral inclinado substituem o anel; os portais e os quatro distritos alcançam o horizonte do salão; a caixa visual das minas ganha mais 6 blocos de cada lado e mais 14 de altura. A borda com vidro conserva a circulação jogável original.

Os layouts v29 e v30 são identificados antes de qualquer comparação, com snapshots verificados no build e migração direta isolada por versão de origem. A área cenográfica maior das minas é reescrita só no slot de arena quando uma rodada começa. Sem mudança em mundos externos, APIs de jogo, launcher ou progressão.

O Nexus passou de 424.515 a 459.094 blocos não ar, com máximo de Y100 → Y124. São 46.095 posições alteradas entre adições, remoções e trocas de material; acima de 31 blocos do piso há 22.467 novas posições não ar. A topologia confirma 17.364 posições acessíveis, seis NPCs, dez pontes e oito portais. CoreTest, ArcanaSim, 87 checagens de distrito, oito rotas das minas, preview comparativo e validação dos recursos de origem passaram no Java 21. Os planos v29/v30 foram comparados integralmente com a diferença exportada; persistência e JAR dependem da CI NeoForge. Cliente não executado.

A primeira CI compilou e validou o JAR, mas o servidor rejeitou IDs com dois prefixos no novo reator. Preservar nomes completos dos blocos próprios corrige a escrita sem mover nenhuma construção; a suíte passa a verificar IDs de saída e exige os dois materiais da Fenda. A integração permanece condicionada a CI completa na revisão corrigida.

## 0.18.0 — Nexus Reforjado (2026-12-18)

Base: `36432d8`. O objetivo desta entrega é refazer o mapa sem descaracterizar o estilo de blocos, substituir a progressão ou reverter ao launcher. O Nexus mantém sua implantação e os pontos de serviço; a arquitetura interna e as oito minas receberam novas formas e materiais. Os perfis e sistemas de jogo não foram alterados. As imagens de inspeção derivam da geometria exportada; não reproduzem iluminação, texturas completas, entidades ou movimento no Minecraft aberto.

O exportador determinístico comparou 437.352 → 424.515 blocos no Nexus: 6.097 posições novas, 18.934 removidas e 10.676 com troca de material. Os oito gatilhos e as posições de serviço foram preservados. Nexus v30 usa um retrato verificável do v29 para aplicar apenas diferenças em células ainda compatíveis com o antigo; a v5 das minas é gerada por rodada. A política histórica de v1–28 permanece. O ensaio dedicado é sobre um save sintético preparado no servidor; não substitui o teste no save do usuário.

Validação local: CoreTest, ArcanaSim, 57 checagens dos distritos, oito percursos de mina, prévias e validação dos recursos de origem passaram no Java 21. O modelo geométrico encontrou 17.429 posições caminháveis. A compilação Gradle local foi bloqueada na obtenção da distribuição; a compilação NeoForge, o JAR e o smoke de três inicializações do servidor exigem validação do commit no CI. Cliente Minecraft não executado.

## 0.17.0 — descontinuação do launcher (2026-12-14)

Base `3fff562`. Por decisão do usuário após falhas sucessivas com Java e overlays Mesa, removidos launcher Windows, frontend Python, configurador externo, extrator, gerenciamento automático de Mesa/Java/Prism/mods, testes e workflows exclusivos dessas ferramentas e execução Gradle `performanceTest` criada para o launcher. Preservados `runClient`, servidor, migrationServer, build/JAR, testes do mod, ferramentas de desenvolvimento não relacionadas e todo código Java de desempenho (PerformanceProfiles, PerformanceScreen, ImpactEffects e integração do menu), recursos, mapas, progressão e saves. Nenhuma alteração em dados locais ou drivers. Mesa pode ser usado separadamente pelo jogador, sem integração automática. CI e validação real pendentes. Não integrar antes de build/JAR aprovados.

## Histórico — launcher descontinuado e fase inicial de desempenho

Os registros a seguir são históricos. Instruções de launcher e pré-configurador, links e tarefas associados foram descontinuados; o menu Java permanece. Não são instruções atuais nem tarefas pendentes.

### Correção de overlays Mesa no JDK (2026-12-14)

Base `e0039b8` após PR #51. Usuário relatou falha na resolução de bin/dxil.dll no JDK Adoptium. O perappdeploy original Mesa cria links para DLLs gráficas, inclusive dxil.dll; hipótese de link residual, não confirmada por inspeção do PC. A cópia isolada ignora nomes gráficos conhecidos somente no bin do JDK antes de tentar resolvê-los, preservando o JDK original. Usa bundle Mesa desktop OpenGL verificado e exige llvmpipe com Core 3.2 ou superior. Outros links externos/ciclos continuam bloqueados. Teste de regressão inclui junção dxil quebrada e overlays antigos. CI e teste real pendentes.

### Correção JDK com links (2026-12-14)

Base `708da96` após PR #50. Usuário confirmou extração e progresso até o teste OpenGL Mesa, mas a cópia do JDK bloqueou qualquer reparse point. Nova resolução física via GetFinalPathNameByHandleW, materialização de links internos sem copiar junções, rejeição de destino externo e ciclo, limites de profundidade, arquivos e bytes. Remove somente cópia parcial em caso de falha; preserva JDK original, Mesa e saves. Testes Windows com junções reais adicionados. CI e execução real pendentes.

### Correção LZMA no Windows 10 (2026-12-14)

Usuário confirmou download Mesa 25.3.3 até 100%, mas tar.exe retornou LZMA codec is unsupported e não havia 7-Zip instalado. PR #50 passa a usar 7zr.exe portátil oficial 26.03, com SHA-256 publicado fixado no script, cache local em tools/7zip e verificação antes de executar. Extrai apenas as duas entradas DLL x64, valida presença e tamanho; preserva arquivo Mesa. Sem instalação global, privilégios ou Python. CI Windows inclui teste de extração LZMA com arquivos fictícios e rejeição de executável adulterado. Teste real e CI ainda não confirmados.

### Mesa automático — correção de responsividade (2026-12-14)

Usuário relatou travamento da interface e falha no fluxo automático. PR #50 agora usa Start-Job para operações demoradas e Timer WinForms para receber resultados, logs e porcentagem, bloqueando ações concorrentes e fechamento durante operação. Download streaming com limites, SHA256 e arquivo persistente; extração imediata seletiva pelo tar ou 7-Zip instalado. Extração ocorre antes da descoberta do JDK, cache reaproveitado. GPU nativa preferida; fallback automático configurável, teste WGL obrigatório; Prism iniciado pelo processo principal. Se tar/7-Zip ou JDK ausentes, erro explícito e pacote preservado. Não altera drivers, saves ou autenticação. Testes de integridade e fallback simulados adicionados. Não houve execução Windows, download real ou teste F3 neste ambiente; CI/JAR pendentes.

### Mesa automático (candidato, 2026-12-14)

Base `d0fb805` após PR #49. Download sob demanda no frontend PowerShell, versão selecionada 25.3.3 MSVC, API original pal1000/mesa-dist-win com digest SHA256 obrigatório e tamanho limitado. Windows tar extrai apenas duas entradas x64; cache local verifica hashes e teste WGL precede utilização. OpenGL nativo suficiente evita download; fallback exige consentimento, JDK21 e confirmação llvmpipe. Mesa manual preservado; Sodium excluído em software. Não altera sistema, saves nem autenticação. O digest e pacote ainda precisam ser verificados em execução real; tar Windows pode não suportar 7z. CI/JAR e F3 pendentes.

### Correção WGL e descoberta Java (2026-12-14)

Base `5ce80ec` após PR #48. Usuário abriu a interface, mas encontrou erro WGL vazio e JDK inválido. Candidato troca Start-Process por ProcessStartInfo com leitura assíncrona dos dois fluxos, timeout e código de saída explícito. P/Invoke usa entrypoints Unicode exatos e carregamento isolado 0x1100, como na sondagem Mesa anterior. C# compilado em teste CI; não se presume êxito gráfico. Descoberta/normalização do JDK21 e teste Mesa antes de copiar. Preserva bloqueio em OpenGL insuficiente, autenticação, saves e entrada sem Python. CI e execução real pendentes.

### Correção do launcher Windows (2026-12-14)

Base `3454009` após PR #47. Erro de sintaxe reproduzido pelo usuário: substituições de texto interpretaram caracteres especiais de substituição e duplicaram partes do PowerShell. Reconstruído a partir do script íntegro `cb89492`, reaplicando alterações literalmente, validação do manifesto por linha, persistência da seleção Mesa e política de execução restrita ao subprocesso de diagnóstico. Um único ShowDialog principal. Sem alteração em mundos, autenticação ou mod. PowerShell indisponível no ambiente local; CI Windows e build/JAR pendentes.

### Launcher nativo Windows — candidato (2026-12-14)

Base `fb1c97b`. Migração dos dois atalhos do jogador para PowerShell/WinForms, C# P/Invoke WGL em subprocesso, perfis/heap, downloads Modrinth com SHA512 e metadados, build JAR local, backups e importação por cópia. Mesa x64: usuário seleciona DLLs originais, copia JDK21 separado, usa `.local` e testa WGL llvmpipe antes de selecionar Java no Prism. Não distribui DLLs fornecidas nem altera sistema. WGL separado não prova seleção do renderer no Minecraft; confirmação F3 necessária. Configurações específicas MineFlux são aplicadas na tela Java M → Desemp.; TOML não editado pelo novo launcher. Python legado permanece em tools/CI, sem dependência do jogador. A PR #44 já está na main; o modo de teste permanece no frontend legado, sem migração ao launcher nativo. CI Windows e JAR, GUI, instalação e teste real pendentes. Não integrar sem verificação.

### Launcher — teste NeoForge (candidato, 2026-12-14)

Base main `fb1c97b` após integração da PR #43. Nova execução `runPerformanceTest` com `devLogin = true`, diretório e heap dedicados, sem mudar `runClient` existente. UI usa detecção WGL, download dos mods elegíveis, backup transacional e importação de cópias em `%LOCALAPPDATA%/MineFlux/dev-test`. O mod é carregado do código-fonte; JAR MineFlux duplicado bloqueia início. O console Gradle/DevLogin é separado da UI para não capturar credenciais. Prism preservado. OpenGL 1.1 bloqueia execução; Mesa manual. Desenvolvimento autorizado, não distribuição do Minecraft sem licença. Testes unitários adicionados; execução real, CI, JAR e compatibilidade conjunta dos mods pendentes.

### MineFlux Launcher — candidato (2026-12-14)

Base main `95dc0e1` após PR #42. Nova UI Windows independente dos perfis do Launcher oficial, usa CLI documentada do Prism, instância separada, componentes Minecraft 1.21.1/NeoForge definidos no projeto, heap com chaves confirmadas, mods via configurador existente, backup transacional, importação por cópia sem sobrescrever mundo. Autenticação delegada ao Prism sem interceptar credenciais. Build local do JAR e verificação de versão/ID, reparo via recompilação; atualização automática remota de artefatos não implementada. Diagnóstico GDI Generic/OpenGL 1.1 bloqueia lançamento; Mesa permanece manual e não testado. Testes Python adicionados à CI, sem resultado confirmado. UI/Prism/Java/downloads e jogo real pendentes. Não mesclar sem CI e JAR.

### MineFlux Performance — candidato (2026-12-14)

Base 0.17.0 / Nexus v29. `PerformanceProfiles` e `PerformanceScreen` usam as opções reais do Minecraft e `ImpactEffects.SPEC`; preservam tutorial, sons, progressão, mapa e servidor. Backup das opções e TOML existente, snapshot de valores e restauração via APIs. A ferramenta Windows em `tools/performance/` preserva o configurador anterior, adiciona integração com TOML existente, detecção WGL, escolha de heap e mods, backups separados. Automático conservador; máximo manual. OpenGL não mede velocidade da GPU; CPU/driver podem não ser totalmente identificados na tela nativa. Mesa permanece manual. CI, JAR, UI, GPU/driver, downloads e Celeron 4 GB ainda não validados neste candidato.

## Nexus v29 · Núcleo vivo (2026-12-14)

A geometria de LivingCore usa o relógio do HUB e o tempo parcial de renderização. O cliente desenha a malha após as entidades de bloco e antes do vidro. Nenhuma entidade é persistida. A prévia exporta 120 quadros do mesmo gerador. A pose fixa preserva a gema quando o movimento está desligado.

CoreTest encontrou o polo fora da faixa de material e um filamento abaixo da base. A correção reserva o centro em Y=68 e ajusta a origem do filamento. A primeira comparação usou uma exportação anterior à correção do polo e divergiu no servidor. Os arquivos de comparação foram gerados novamente. CoreTest e ArcanaSim passaram com 17.114 posições acessíveis. A aparência no cliente e o desempenho com shaders seguem pendentes.

O servidor NeoForge confirmou todos os 642 pontos na migração v28 → v29 e na reabertura sem nova geração. As prévias 2D e WebGL alternam quadros e repetem a pose em seis segundos.

## Revisão de texturas industriais e arcanas (2026-12-14)

Segunda revisão da PR #40. A primeira amostra repetia o símbolo do núcleo nos conduítes e carcaças. Agora os trechos de energia usam linhas contínuas e as carcaças distinguem chapas, grelhas e fechos. A montagem usa posições ilustrativas. O cliente escolhe variantes por posição. O layout v28 e os pesos 4/1/1 permanecem iguais.
CoreTest, ArcanaSim e validação de 39 PNGs passaram. A exportação preservou os 437.993 blocos do Nexus v28.


## Materiais do Nexus v28 (2026-12-14)

Base `07f374a` após a integração da #39. Os modelos ponderados usam proporção 4/1/1 para reduzir a repetição sem alterar IDs ou saves. O validador antigo só aceitava um modelo por bloco. Agora verifica variantes, transparência e a correspondência dos recursos no JAR. CoreTest, ArcanaSim, exportação da prévia e validação dos 39 PNGs passaram. A prévia WebGL usa a cor média do modelo principal e não mostra os detalhes das variantes.

## Nexus v28 · Relevo e travessias (2026-12-14)

Base `bd14863` após integração da #38. O gerador cria a superfície rochosa antes dos distritos e acrescenta cabos e fachadas após os edifícios. A casca acompanha a altura dos vizinhos para reduzir o volume gerado. A prévia passou de 324.131 para 437.993 blocos.

No servidor isolado NeoForge 21.1.244, a migração v27 → v28 e a reabertura passaram nos 114.254 pontos alterados. A geração permaneceu em 2 na reabertura e o bloco sentinela fora da obra foi preservado.

O primeiro traçado das pontes secundárias partia da origem e bloqueava o acesso em (-16, -23). O cálculo agora usa a origem de cada trecho. O teste da crista verifica a superfície em uma faixa de alturas porque a montanha é oca. CoreTest confirmou 17.114 posições alcançáveis, seis distritos, oito portais e dez pontes. ArcanaSim e validadores dos recursos passaram. Falta medir desempenho e conferir a iluminação no cliente.

## Nexus v27 · Primeira etapa da reconstrução (2026-12-14)

A PR #37 foi integrada à main. A nova etapa parte de `6b2eb5a`. O HUB mantém a ilha oeste e posiciona a entrada principal da oficina no eixo da ponte. O atalho leva a (-74, 66, 0), olhando para oeste. O engenheiro fica em (-82, 66, -2), ao lado da bancada de módulos. O NPC anterior usa a verificação de geração já existente.

A primeira base dos pilares bloqueou uma radial e o primeiro ponto do engenheiro ficou além do alcance da bancada. Os dois casos foram corrigidos e cobertos por testes. A limpeza da oficina respeita os vãos do projeto anterior. A comparação de 18 geometrias históricas das v11 a v25 produziu os mesmos 324.131 blocos da geração limpa. A v26 foi testada em servidor isolado, com 39.158 coordenadas alteradas. O modelo de circulação alcançou 17.035 posições, seis distritos, dez pontes e oito portais.

As prévias mostram o gerador. Permanecem pendentes a inspeção no cliente, a medição de desempenho, a conferência dos NPCs em uma cópia do save pessoal e a revisão do restante do mapa.

## PR #37 · Nexus v26 · 0.17.0 (2026-12-13)

O centro usa um anel fixo acima do cristal, quatro apoios e janelas de contenção. O teto do HUB continua em piso +42. A máquina termina em +22 e o cristal ocupa +7 a +15. No raio de 21 blocos a partir do piso, a contagem de blocos que emitem luz caiu de 2.454 na v24 para 25 na v26. O vidro de contenção da v26 é translúcido e sem emissão.

A [CI da v25](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/49181400232) falhou porque os mapeamentos usados pelo projeto não incluem `GlassBlock`. A v26 registra `mineflux:flux_core_glass` com `TransparentBlock`, a mesma classe usada pelo vidro vanilla.

- A compilação local com JDK 21, os testes do núcleo e os validadores de recursos passaram. O modelo de circulação alcançou 17.254 posições, cinco saídas, dez pontes e oito portais. A prévia passou em Chromium com e sem WebGL.
- A comparação geométrica das v11 a v25 com uma geração nova produziu os mesmos 294.202 blocos. As revisões da v25 usam o mesmo número de layout. A limpeza inclui as bases e lanternas da última revisão e respeita os espaços livres fora do desenho.
- Dois servidores locais isolados passaram pelas três fases de gravação, migração e reabertura. O teste comparou 9.404 posições alteradas da v24 para a v26 e 13.907 da v25 para a v26. Em ambos, a geração permaneceu em 2 após reabrir e o bloco de controle externo foi preservado. A CI usa a v24 como origem padrão. Os avisos de configuração do mundo plano e de autenticação da Mojang ocorreram no servidor de teste offline.
- A revisão no cliente real, a cópia do save pessoal e o multiplayer seguem pendentes. A PR continua aberta para revisão manual.

## 0.17.0 — Nexus v25: validação contra fragmentos residuais (2026-12-13)

- O teste geométrico passa a percorrer a arquitetura do reator por adjacência de faces: todos os elementos devem estar ligados ao piso ou ao único cristal suspenso, sem componentes órfãos. O smoke verifica todas as coordenadas removidas do reator v24, não apenas amostras. Validação CI pendente; não substitui inspeção visual no cliente.

## 0.17.0 — Nexus v25: acabamento da contenção (2026-12-13)

- Dez texturas 64×64 RGBA substituídas por aço grafite, juntas discretas, vidro com transparência, núcleo roxo e faixa energética ciano. Vidro mantém ID e usa GlassBlock para suprimir faces adjacentes, sem emitir luz própria. Lábio ciano do anel visível por baixo, quatro lanternas apoiadas em bases baixas.
- Preview inclui opção de ocultar apenas o vidro da câmara para inspeção do núcleo, pois a visualização de voxels usa cores opacas simplificadas. Testes de núcleo, circulação e recursos do primeiro candidato v25 passaram na CI 49181168036; build e migração do candidato final pendentes. Não é reprodução de shaders nem teste visual real.

## 0.17.0 — Nexus v25: reconstrução do reator industrial arcano (2026-12-13)

- Substitui o centro do Nexus por quatro pilares robustos, anel horizontal único ligado às colunas, câmara octogonal de vidro, pedestal escalonado e cristal suspenso de 15 blocos de altura. Praça com piso grafite contínuo e guias discretas. Sem fragmentos, rotores do reator nem 26 displays orbitais; partículas restritas ao eixo de energia. Mantidos cinco acessos e as dimensões gerais, serviços, distritos e regras.
- Migração v25 limpa precisamente o volume acima do piso produzido pelo reator v24 e suas antigas peças, antes de regenerar o HUB. O smoke passa a usar o candidato v24 real como baseline e testa posições removidas, materiais e persistência. O comparativo navegável agora confronta v24 e v25.
- Paleta central diferencia aço, revestimento, energia ciano e núcleo roxo. Texturas estruturais são revisadas em commit de recursos. Sem cobre no mapa. CI do v24 (49176805684) passou incluindo migração v22. CI do v25 pendente; não integrar automaticamente. A referência conceitual não é uma captura do jogo; sombras/reflexos dependem de shaders.

## 0.17.0 — Grand Overhaul: teste real de migração automatizado (2026-12-13)

- CI anterior da empunhadura/tutorial/NPCs (49176184476) passou. O JAR ganha validação binária de assinatura PNG e recursos de blocos.
- Adiciona execução dedicada isolada runMigrationServer: seed grava geometria v22 exportada do commit anterior em um mundo Minecraft, verify reabre o save e chama HubManager.ensureBuilt, reopen confere persistência e ausência de regeneração indevida. Verifica versão, geração, materiais amostrados e sentinela fora da área. Logs e resultados são artefatos da CI.
- Modo de teste exige propriedade JVM específica, variável de fase e arquivo guardião; não existe comando de jogador e não toca o diretório normal do mod. Não equivale a testar o save pessoal, anexos de perfil ou multiplayer real. Execução ainda pendente; não afirmar aprovação antes de logs e resultados.

## 0.17.0 — Grand Overhaul: recibos, álbum e evidência técnica (2026-12-13)

- Recibo e serviços de mercado adaptam escala, botões e áreas de tooltip ao tamanho da janela; estados ainda não sincronizados não provocam acesso nulo. Álbum usa chaves traduzíveis para filtros, ações, nomes, habilidades, raridades, descrições e sombras dos 22 Arcanos, sem modificar IDs ou regras. Busca aceita idioma atual e nomes originais.
- Preview técnico calcula cores médias de PNGs reais dos blocos. CI produz comparação navegável do Nexus v22 (commit 9af1b8f9) com o candidato, incluindo contagens de posições alteradas e dois visualizadores com modelos/texturas reais. Não é captura de jogo, e as artes das cartas continuam com texto em português.
- JAR verifica também recursos dos 22 blocos. Ainda pendentes teste visual em cliente, alinhamento da empunhadura, migração real e revisão dos demais textos localizados fora do álbum. CI do candidato pendente; manter draft até validação.

## 0.17.0 — Grand Overhaul: apresentação em jogo (2026-12-13)

- Plasma, Abissal e Quântico usam RenderHandEvent para desenhar modelo ativo e dois braços da skin em primeira pessoa; vibração local durante ataque. Opção twoHandView retorna ao vanilla. Mão secundária ocupada, invisibilidade ou uso de item preservam caminho padrão. Alinhamento e conforto ainda não testados no cliente.
- Tutorial no tick, seis ticks estáveis, oito segundos e uma exibição por etapa por login. Não inicia sobre menus nem abre changelog automaticamente. Testes puros de transição, expiração e reset. HUD identifica runas e funções de NPCs, localiza frenesi e sombra e ajusta barra ao espaço.
- NPCs com giro mais suave e idle moderado; remove partículas genéricas locais e feixe abissal duplicado. Frenesi respeita configuração de partículas. Botões comuns ajustam rótulos e guia/menu corrigem escala e tradução. Sem alteração de saves, economia, layout v24 ou protocolo.
- CI dos três commits anteriores aprovada (49174244551, 49174434912, 49174672215); JAR e preview técnico existentes. CI deste candidato pendente. Teste visual, migração de save real e auditoria completa de menus ainda pendentes.

## 0.17.0 — Grand Overhaul: Nexus v24 e exploração (2026-12-13)

- Nova camada arquitetônica real: reforços dos quatro pilares do reator, bases e faixas temáticas de oito portais, nervuras e tubulações da oficina, três perfis de cobertura do mercado, frisos no santuário, inlays no jardim e suportes sob pontes. Conserva as estações e a geometria base; não é reconstrução total do mapa.
- Seis runas de lore interativas, uma por distrito: clique normal, texto localizado, som e partículas limitadas pela configuração. Sem comandos, moedas, novos dados persistentes ou protocolo. A circulação e a posição das seis runas são verificadas pelos testes geométricos.
- FluxUi passa a usar moldura comum leve, sem tripla moldura dourada; as telas preservam controles, não equivale a auditoria individual de todos os menus. Migração v24 usa o mecanismo existente. Build, JAR, preview e teste real deste candidato pendentes; não integrar antes de aprovação e concluir o restante do escopo.

## 0.17.0 — Grand Overhaul: arsenal de seis modelos (2026-12-13)

- Substitui os seis modelos ativos e 24 quadros de animação por geometria nova com materiais próprios. Picaretas industrial (pistão e dentes), cristalina (garfos e cristal) e vulcânica (martelo/ponteira e respiros) têm silhuetas distintas. Plasma usa seis seções helicoidais e dentes móveis; Extrator usa quatro emissores e foco arcano; Quântico usa dois rotores dentados e empunhaduras. Preservados predicados, IDs, stats e posições de vitrines.
- Animação discreta de quatro quadros; poses e escala aproximadas. Não é renderizador esquelético nem confirma empunhadura física em primeira pessoa. Build/JAR e comparação no Minecraft pendentes. Arquivos antigos não referenciados permanecem para compatibilidade e validação. Não representa a conclusão de toda a reconstrução.

## 0.17.0 — Grand Overhaul: materiais autorais (2026-12-13)

- Candidato sobre a PR #36 já integrada: 22 blocos decorativos novos registrados, com atlas RGBA 64×64 próprios, modelos, blockstates, itens, loot tables e nomes PT-BR/EN-US. A paleta do Nexus v23 troca o cobre e parte dos materiais vanilla por aço, painéis, condutores, núcleo e frisos próprios, preservando a geometria e as posições das estações. Os cinco blocos antigos permanecem registrados.
- A migração usa o gerador existente; não muda perfis, economia, inventários, cartas, minas ou protocolo. Testes de núcleo verificam ausência de cobre no mapa, materiais registrados e determinismo. A validação de recursos passa a verificar 27 texturas e a estrutura dos novos blocos.
- Texturas são padrões procedurais originais; os blocos são decorativos de geometria cúbica, não tubulações conectáveis nem máquinas funcionais. A transparência do vidro, o acabamento visual, a compilação, o JAR e a migração de save real precisam de confirmação. A arquitetura integral, seis ferramentas, animações, telas, exploração adicional e auditoria de tradução continuam pendentes. Não integrar antes da CI aprovada nem declarar Grand Overhaul concluído.

## 0.17.0 — Nexus v22, materiais e ambientação (2026-12-13)

- Continuação da PR #35, já integrada em ac56db18 após CI 49172662729 aprovada. Mantém a versão do mod 0.17.0, mas usa nova PR porque a #35 está encerrada.
- Quatro modelos de rotores (duas engrenagens e dois anéis) passam a referenciar os atlas de aço, painel, faixa industrial e núcleo existentes do MineFlux, com material separado nas faces superior/inferior. Validação dos modelos de rotores passa a integrar a verificação dos recursos de origem e do JAR. Não cria novos PNGs; reutiliza texturas existentes.
- Santuário ganha estantes e iluminação na nave; jardim de evolução recebe canteiros embutidos fora dos acessos aos altares; pontes ganham corrimãos escuros e acabamento oxidado. Nexus v22 aciona reconstrução em saves anteriores. Sem novos dados econômicos ou alterações de protocolo.
- CI deste candidato e teste visual/migração real pendentes. Ainda faltam reformulação integral dos equipamentos, animação de duas mãos em primeira pessoa, auditoria completa de telas e tradução, atividades novas e evidência visual real.

## 0.17.0 — Correção Nexus e tutorial (2026-12-13)

- Corrige a inconsistência de estações/âncoras que reprovou a CI da primeira entrega. Retira os cinco controles físicos finais e desativa interações de treino; mantém a simulação pura para testes. Nexus v21 limpa os blocos do treino anterior e instala um pequeno espaço de observação. Mantém as estações restantes, economia e perfis.
- Tutorial espera estado sincronizado, evita instruções contraditórias durante transição, aparece por até 200 ticks de jogador, calcula altura a partir do texto, desaparece integralmente e pode ser desativado em contextTutorial. Reinicia ao desconectar. Substitui partículas verdes do mercado por END_ROD.
- Ajusta iluminação dos quatro rotores locais, painéis e pilastras na oficina, contrafortes e lintéis dos portais, coberturas e vitrines do mercado e materiais do anel estático. São alterações reais do gerador, não uma reconstrução integral; aparência e migração em mundo real ainda não testadas.
- CI, JAR e prévia offline deste commit pendentes; não integrar antes de aprovação. A main anterior 82ea72c7 foi integrada apesar de CI reprovada; não repetir.

## 0.17.0 — Gameplay First (primeira entrega, 2026-12-13)

- Remove o botão do laboratório de simulação da tela de mineração e desativa a abertura da tela TrainingScreen por estação. O antigo acesso na praça passa a ser navegação, preservando índices das estações e IDs do protocolo. A arena física e o simulador puro de testes permanecem; a classe de tela sem acesso permanece para revisão posterior.
- Orientações do tutorial passam a aparecer por oito segundos de tempo de jogo a cada mudança de etapa ou mundo, depois ficam reduzidas a um lembrete do guia. Etapas dependem do estado real da mineração; sem recompensas fictícias, alterações de economia ou migração de mapa.
- Base 0.16.2 integrada e aprovada na CI 49170597046. CI desta entrega e teste real pendentes. Próximos itens: reaproveitar a arena física, revisar menus redundantes, materiais dos rotores e arquitetura do Nexus; não confundir esta entrega com a reconstrução visual completa.

## 0.16.2 — Visual Cleanup (candidato, 2026-12-13)

- Base 0.16.1 integrada (CI 49154934404). Nexus v20 remove especificamente as decorações desconectadas v19 (coroas, ilhas ornamentais e arcos suspensos) antes de reconstruir o layout. Preserva destinos, estações e economia. Reduz rotores do reator de 38/32 para 22/18, reduz órbitas e conecta paredes ao telhado da oficina. Validação verifica ausência dos antigos pontos de coroas e cristais celestes; não é auditoria global de conectividade. Backup e teste de mundo real necessários.
- HUD semitransparente com escala máxima .76 em vez de .88, minimapa 56 unidades em vez de 84 e configuração nexusMinimap. Tutorial deslocado para região inferior esquerda, ainda persistente. Nome de NPC exibido ao mirar, rotação lateral restaurada e limitada por quadro, acompanhamento limitado; partículas ambientais menos frequentes. Não altera skins, inventário, protocolo ou progressão.
- Pendências explícitas: refinamento definitivo de equipamentos, auditoria completa PT/EN, tutorial temporário, revisão dos materiais e partículas verdes de origem ainda não confirmada, prévias do gerador e HUD, validação visual do cliente e teste de migração em save real. CI pendente; não realizar merge nem declarar aprovação visual antes das evidências solicitadas.

## 0.16.1 — Visual Polish (candidato, 2026-12-13)

- Base 0.16.0 integrada após CI 49154016400 aprovada. Nenhuma alteração em HubLayout, MineLayout, geradores, blocos do mapa, economia, saves ou protocolo.
- Seis equipamentos ganham geometria volumétrica nova: três picaretas mecânicas com núcleos e três ferramentas horizontais com duas empunhaduras, broca dentada, emissor abissal e rotores duplos. Quatro poses por equipamento, reaproveitando os predicados e limiares existentes; os arquivos antigos permanecem no repositório. Materiais são texturas vanilla, não novos atlas pintados à mão. Pose de duas mãos existente continua limitada à terceira pessoa e mão secundária vazia. Animações de marcha/ação antigas são substituídas por poses cíclicas mais simples; validar visualmente antes de considerar definitivas.
- FluxUi ganha detalhes de moldura; revelação dos Arcanos ganha órbita e verso geométrico, preservando todas as 22 ilustrações e mecânicas. Efeitos de feixes e impactos reforçados, intensidade mínima respeitada na coleta e ajustes de idle de NPCs. Não substitui skins nem ilustrações, não adiciona shaders ou áudio próprios.
- CI, validação do JAR e teste visual pendentes; não integrar sem aprovação. Próxima etapa: validar equipamentos nas mãos, no inventário e vitrines, refinar animações e produzir recursos artísticos definitivos.

## 0.16.0 — Mining Revolution (candidato, 2026-12-13)

- Base 0.15.4 aprovada na CI 49145328238 e integrada. Oito minas ganham paredes arquitetônicas, pilares, vitrais, iluminação emissiva, sinalização de piso e oito desenhos de teto próprios, mantendo poço de 17×17×12, escadas e saídas. Layout de mina v2; câmaras são reconstruídas na entrada, Nexus v17 preservado.
- Oito eventos localizados por quadrante com aviso, duração e recarga: prospecção +15%, ressonância +20%, calor -15%, fissura glacial +30%, pulso radioativo +25%, ruptura abissal +35%, convergência astral +40% e sobrecarga Flux +45% de velocidade. Sem bônus de moedas diretos, sem mudança de economia ou save. Estado existente de rede usado no HUD e previsão cliente; servidor continua autoritativo. Eventos e partículas isolados por câmara.
- HUD recebe cor temática, barra de capacidade e mensagens de evento localizadas PT/EN. Corrige estado hanging aplicado indevidamente a lâmpadas sólidas. CoreTest cobre todos os eventos, limites e iluminação. CI e teste visual no cliente pendentes. Não inclui cavernas secretas, novos objetivos, sons exclusivos ou reconstrução integral do Nexus; próximas etapas após validar esta entrega.

### Big Visual Update — segunda entrega da 0.16.0 (2026-12-13)

- Primeira entrega aprovada na CI 49145903184. Nexus v18 recebe paletas por distrito, veios minerais nas ilhas, condutores e inlays de ponte, rosa dos ventos luminosa e facetas ciano no reator. Geometria de circulação e IDs de serviços preservados; migração de v17 usa mecanismo existente, requer backup e teste de save real.
- Minas v3: oito geometrias de teto em volumes suspensos, quatro esculturas de luz por mina e núcleo cenográfico; poço, circulação e economia intactos. CoreTest verifica faixa vertical, volume e núcleos de luz.
- HUD, menu, oficina, progressão, álbum, guia e recibo adotam acabamento comum FluxUi, molduras metálicas e gradientes, preservando posições e escala dos controles; HUD inclui mapa compacto de quatro quadrantes quando houver espaço.
- FluxAtmosphere adiciona partículas temáticas a minas, quadrantes ativos, reator e NPCs, feedback de ataque nas ferramentas e feixe visual de Plasma/Quantum; impactos minerais com anéis de brilho e números suavizados. Respeita intensidade zero e partículas mínimas, sem entidades novas nem tráfego. NPCs ganham movimentos de repouso por função. Não são shaders, novos modelos de ferramentas ou novas habilidades; não altera dano, economia ou protocolo. CI e avaliação visual pendentes.

### Cinematic direction — terceira entrega da 0.16.0 (2026-12-13)

- Big Visual Update anterior passou na CI 49152979969. A direção artística é a das imagens conceituais do Nexus arcano-tecnológico, não uma promessa de reprodução pixel a pixel. Nexus v19 acrescenta cinco ilhas celestes ornamentais com cristais, oito coroas de portais e arcos suspensos de pontes, mantendo seis distritos, dez pontes e gatilhos existentes; dois novos anéis de partículas/displays no reator dentro do orçamento de 100 elementos. As ilhas elevadas não são destinos jogáveis. Migração exige backup e teste em save real.
- Minas v4: pé-direito ampliado de 11 para 23 blocos, vitrais altos, arcos, anéis e cristais em abóbadas. Poço, escadas, spawn e saída permanecem; salas privadas são reconstruídas na entrada. Cinco texturas próprias de bloco substituídas por PNGs RGBA 64×64 com materiais metálicos e circuitos; validação de CRC e dados de pixels na CI. FluxUI recebe acabamento dourado facetado e HUD ganha mapa esquemático com posição do jogador e seis distritos.
- Não há shader pack, reflexos reais, iluminação volumétrica, reconstrução integral de todos os modelos, oito ilhas-portais independentes ou capturas reais comparadas às referências. Imagens têm efeitos que requerem renderização adicional. CI e playtest desta entrega pendentes; não integrar até build e validação do JAR aprovados. Preservados IDs, protocolo e economia.

## 0.15.4 — Stability Hotfix (2026-12-13)

- Corrige regressão da CI: CoreTest ainda exigia layout 16 apesar de HubLayout.VERSION já ser 17. Mantém o Nexus atual de 257×257 e reator de 42 blocos, sem forçar reconstrução de mundos v17.
- Amplia o teste de migração para todas as versões anteriores (0 a 16), valida a versão atual separadamente das dimensões e verifica rejeição de versões incompatíveis. Nenhuma alteração no gerador, saves ou protocolo.
- CI e inspeção visual do cliente ainda pendentes; próxima fase prevista: 0.16.0 Mining Revolution após estabilidade.

### Complemento de estabilidade — CI e recursos (2026-12-13)

- Execução 49144633604: Arcanos, skins, CoreTest (Nexus v17 e migrações), preview e retry passaram. Build Gradle bloqueado por HTTP 429 do Maven Central para Gson 2.10.1; JAR não produzido.
- Roteamento explícito do grupo Gson no pluginManagement: Maven Central, espelho Google e repo1, por tentativa, apenas após falha HTTP transitória; sem mudar versão ou mascarar erro de compilação. Cache via setup-gradle e testes do roteamento de retry.
- Pré-validação dos modelos e texturas de origem, sem dependência de Gradle, simula normalização; validação independente do JAR permanece obrigatória. Nova regra documental proíbe merge com CI não aprovada. Proteção efetiva da branch depende das configurações do GitHub.
- Novo CI e teste visual no Minecraft pendentes; nenhum lançamento declarado validado até build e JAR aprovados.

## 0.15.3 — Render Assets Hotfix (2026-12-13)

- Corrige causa identificada dos modelos ausentes: o importador produzia rotações arbitrárias de cubos, rejeitadas pelo formato vanilla 1.21.1. O processamento de recursos normaliza todos os modelos e quadros das seis ferramentas aos ângulos permitidos, remove o parent de sprite 2D dos modelos volumétricos e preserva texturas, geometria aproximada, overrides e empunhaduras. A quantização pode alterar detalhes da silhueta e suavidade das animações.
- Seis skins redesenhadas no atlas Steve 128×128 RGBA: faces completas, membros independentes, sobreposições transparentes e identidade por função; geometria e animações dos NPCs preservadas.
- CI valida a presença, as referências, os ângulos e as texturas dos modelos efetivamente empacotados no JAR; testes visuais no Minecraft ainda necessários. Não houve alteração em saves, economia ou protocolo.

## 0.15.2 — Stability & Polish (candidato parcial, 2026-12-12)

- Versão central 0.15.2, build limpo, manifesto com versão e SHA, validação do JAR e artefato identificado por versão/commit; log de origem na inicialização (origens não convencionais podem não expor manifesto).
- Correção responsiva PR27 já integrada à base; auditoria completa, teste visual, seis skins, preview com NPCs e identificação no menu ainda pendentes. CI e playtest não confirmados. Não integrar antes da validação.
- Próxima fase após concluir estabilidade: 0.16.0 — Mining Revolution, diversidade, exploração e diversão nas oito minas.

## UI responsiva — correção em validação (2026-12-11)

- Branch `fix/responsive-ui`: ProgressionScreen, MenuScreen, WorkshopScreen e CardScreen calculam escala pelo espaço disponível, centralizam painéis e aplicam a escala aos controles/renderização. O álbum também converte coordenadas do mouse para manter seleção, filtros, arraste e soltura de cartas coerentes após a escala.
- GuideScreen limita o painel à área útil e limita a largura/altura dos botões de navegação em resoluções reduzidas.
- A escala mínima é limitada a 0,1 para manter o painel dentro da janela; em escalas extremas, a legibilidade e o espaçamento dos controles podem cair. Validar no jogo com GUI Scale e resoluções variadas.
- Outras telas ainda precisam de inventário/auditoria para confirmar se compartilham o problema. Nenhuma alteração de protocolo, save ou gameplay.
- **Validação pendente:** não foi possível executar build/testes: o ambiente não conseguiu resolver `github.com` ao tentar clonar a branch (falha DNS). Os status do commit ainda não retornaram checks. Revisar CI e testar visualmente no Minecraft 1.21.1 antes de integrar.

## V15 — skins dos NPCs (integração em preparação)

2026-12-11 — Pacote de seis skins PNG RGBA 128×128, UV Steve, criado fora do repositório. Nesta branch o modelo usa membros esquerdos com UV independente, chapéu, jaqueta, mangas e calças em camadas externas; preserva animações dos seis papéis. Acessórios genéricos antigos foram substituídos pelas sobreposições para não cobrir a arte nova. O exportador usa o mesmo atlas lógico de 64 unidades e a resolução física de 128 pixels. CI exige os seis PNGs válidos. **Pendência bloqueante: enviar os seis PNGs finais ao diretório textures/entity desta branch antes de integrar.** As texturas existentes não foram substituídas pelo conector. Inspeção no jogo e navegador ainda pendentes; layout v16 e protocolo 23 intactos.

## V15 — Preview Complete (primeira entrega)

2026-12-11 — Visualizador HTML autônomo recebe seis ferramentas e quadros de animação reais via JSON/overrides, PNGs do mod, seis texturas de NPCs e acessórios extraídos de HubNpcModel.java; base humanoide e UV, pose e iluminação aproximados. Inspeção rotativa com zoom e seleção repouso/ação, projeção perspectiva em primeira pessoa no Nexus com WASD, mouse e voo vertical livre (sem colisão física), preserva mapa, portais e Arcanos. Exportador Python sem rede agrega recursos locais, verifica presença dos modelos/PNGs; CI verifica sintaxe do HTML gerado. Não inclui texturas vanilla dos blocos, iluminação/shaders Minecraft, física nem reprodução exata das animações de empunhadura. Teste visual de navegador e fidelidade ainda pendentes. PR21 integrado, CI 48833465036 aprovado. Nenhuma alteração no mod, saves, layout v16 ou protocolo 23. Próxima entrega: materiais/texturas opcionais do jogo, NPCs no mapa, iluminação e teste de navegador.

## CI — recuperação de falhas HTTP (2026-12-11)

V14.2 PR20: execução 48832100375 falhou na resolução de Gson 2.10.1 (HTTP 429 no Maven Central), antes da compilação; execução 48832113040 do mesmo commit aprovada e PR integrado. CI passa a usar cache Gradle, push apenas em main e pull_request, concorrência por ref e até três tentativas para HTTP 429/502/503/504 com intervalo crescente de 30/60s. Erros de compilação não são repetidos nem mascarados. Teste do script com Gradle simulado cobre recuperação, falha definitiva, limite e sucesso. Não altera dependências, versões, repositórios de dependência ou gameplay. Validação do novo workflow pendente; V15 Preview Complete segue próxima.

## V14.2 — Training & Tutorial

2026-12-11 — V14.2 Training & Tutorial: arena física na praça (layout v16), 35 blocos-alvo protegidos em painel 7×5 e cinco controles de ferramenta, nível, Arcano, modo e reset, identificados por placas (51 estações, 56 âncoras, 14 placas). Sessões isoladas por UUID no servidor, descartadas ao sair da arena ou desconectar; alcance e intervalo de cliques validados, nenhuma quebra física, entrega de item, XP, moeda ou mutação de perfil. Interação com botão de uso, gesto de mão e partículas nos alvos atingidos; não fornece ferramenta real ou animações completas de mineração, não altera visual de alvo esgotado de forma persistente. O laboratório 2D permite até três cartas; arena física permite uma. Sacrifício Cósmico agora usa estados reais (10s de bloqueio, Luz/Sombra e 30s de efeito) e fator de coleta; Despertar registra 25s de tempo virtual, não há relógio de rodada real. Dicas contextuais de primeira mineração/venda/reinvestimento calculadas do recibo sincronizado, ocultadas após nível 2 ou tier 1 e na arena. Sem alteração no protocolo 23. Migração do layout v15, geometria e testes de núcleo adicionados. V14.1 PR19 integrado à main, CI 48827774277 aprovado. V14.2 CI e validação real pendentes; efeitos 3D de poderes são aproximados por tabuleiro, animações específicas, leitura visual e multiplayer requerem playtest. Próxima V15 Preview Complete.

## V14 — Training & Tutorial (primeira entrega)

2026-12-11 — V14 Training & Tutorial (primeira entrega): laboratório local acessível pelo Guia e por estação na praça (-3,64,23), sem reconstrução do layout v15, 46 estações e 51 âncoras com placa. Tabuleiro 7×5 selecionável, seis ferramentas em níveis 1–5, 22 cartas em até três espaços, energia/recarga reais via ActivePowers, atributos e fatores via MiningAttributes/CardAlbum, seleção de alvo, mineração, poderes, reposição, reset e valor virtual. Tutorial em seis passos com ações de mineração/ativação. Não envia pacotes de treino, não usa Profile, inventário, mundo, XP ou recibos reais. Efeitos 2D aproximados; Sacrifício Cósmico e Despertar demonstram custo/recarga, não reproduzem duração, Luz/Sombra, efeitos de tempo ou câmara 3D; não simula todos os módulos/talentos. Área física de treino 3D e tutorial contextual em exploração continuam pendentes. CoreTest cobre isolamento, reset, limites, catálogo, padrões e recargas; CI e teste cliente pendentes. V13.2 integrada à main (5cf0af2), CI 48826618205 aprovado. Protocolo 23 preservado.

## V13 — Interactive Nexus (segunda entrega)

2026-12-11 — V13 Interactive Nexus (segunda entrega): quatro telas específicas de venda, melhoria de mochila, consulta de recibos e saldo/pontos; álbum e talentos continuam com interfaces próprias. Seleção contextual da ferramenta ou Arcano exibido (agachar ao clicar no Arcano), bancada de módulos abre módulos se houver equipamento possuído. Pacote S2C StationFocus usa índice de estação estável; protocolo passa de 22 a 23 (cliente e servidor devem atualizar juntos). Transações continuam usando ações existentes, sem compra automática; requisitos, saldo, revisões e restrições do Curador preservados. Oito placas TextDisplay traduzíveis e reconciliadas com UUID determinístico (50 âncoras no total), sem incrementar layout v15 ou reconstruir o mapa. Gestos de atendimento diferenciados no swing existente dos NPCs. CoreTest cobre índices, quantidade de placas e identidade; teste visual e de pacotes reais permanece pendente. Primeira entrega PR17 integrada à main, CI 48810669258 aprovado. Segunda entrega aguarda CI. Próxima fase: V14 Training & Tutorial, sem recompensas econômicas para treino. Pendências de cliente, save, desempenho e multiplayer continuam registradas.

## V13 — Interactive Nexus (primeira entrega)

2026-12-11 — V13 Interactive Nexus (primeira entrega): 45 estações em coordenadas compartilhadas (6 balcões de mercado, 2 bancadas, 6 ferramentas, 22 Arcanos, 8 portais, 1 navegação). Reutiliza telas de venda/recibo/mochila, saldo, álbum e talentos; oficinas autorizadas por proximidade das bancadas/vitrines, sem remover validação de requisitos e custo. Vitrines de Arcanos consultam cópias, raridade, habilidade e equipadas, agachar abre álbum; portais informam nível, desbloqueio ou acesso, sem compra automática. HUD contextual e marcadores no preview. Validação geométrica e testes de alcance/identidade adicionados. Layout v15 e protocolo 22 preservados; sem mutação de perfil no clique, sem economia paralela. V12 PR16 integrado à main, CI 48807586062 aprovado. V13 CI e teste real pendentes; balcões venda/mochila/recibos usam a mesma tela existente; lojas de cartas continuam exigindo Curador. Treinamento/tutorial, interfaces específicas por serviço, inspeção visual de alcance, save e multiplayer continuam pendentes.

## V12 — Visual Overhaul (segunda entrega)

2026-12-11 — V12 Visual Overhaul (segunda entrega, layout v15): duas estruturas móveis completas do reator e duas engrenagens com dentes/raios/eixos em modelos ItemDisplay locais, rotação rígida, uma armação fixa preservada, opção de congelar animação sem ocultar rotores. Migração limpa as antigas duas argolas e engrenagens antes de reconstruir. Empunhadura CROSSBOW_HOLD em terceira pessoa para Plasma, Extrator Abissal e Fragmentador Quântico, apenas com mão secundária vazia; feixe visual local do Extrator durante mineração ativa e alvo próximo (sem dano extra). Rochas/musgo/raízes junto às seis cascatas contidas, copas nas jardineiras; água continua canalizada por segurança. Preview incorpora JSON real dos oito portais e quatro rotores, renderiza cuboides e atlas animado; cores metálicas, UV e orientação aproximadas, não é o renderer do Minecraft. Primeira entrega passou CI 48801493982. Segunda entrega aguarda CI e inspeção real; alinhamento de mãos em primeira pessoa, água natural livre e fluidez/colisões/migração real ainda pendentes. Preservados IDs, economia, progressão e gatilhos.

## V12 — Visual Overhaul (primeira entrega)

2026-12-11 — V12 Visual Overhaul (primeira entrega, layout v14): 22 vitrines em ordem de Marselha com as artes reais do catálogo, nomes/raridades e identidade de entidade por geração (42 âncoras). Cores derivadas do catálogo. Oito portais com campo curvo em profundidade e bordas sólidas temáticas, preservados gatilhos e folhas animadas. Seis silhuetas NPC com acessórios distintos, sons vanilla específicos por distrito. Preview inclui galeria das 22 artes originais; a vista 3D dos portais ainda aproxima os novos volumes. Sem alteração na economia, IDs ou protocolo. Migração v13 reconstrói geometria para atualizar cores e entidades; backup e teste real necessários. Rotação integral dos anéis/engrenagens, empunhadura duas mãos e refinamento natural de água/vegetação ainda pendentes. CI pendente.

## V11 — Technical Foundation

2026-12-11 — Nexus V11 Technical Foundation (candidato): dimensão HUB com céu aberto, skylight e crepúsculo fixo (layout v13 preservado, sem regeneração obrigatória dos saves v13). Plano de escrita agrupado por chunk, parse completo antes de mutar, evita setBlock quando estado igual e mantém segunda passada de formas, registra tempo/escritas. Geração continua síncrona; distribuição entre ticks e medição real de TPS ficam pendentes para não romper fluxo de viagem e rodadas. NexusMaintenance centraliza migrações, 20 âncoras estáveis (6 NPCs, 6 vitrines, 8 portais), UUID por geração, filtragem de legados ao carregar e reconciliação próxima a jogadores a cada 40 ticks; flags legadas deixam de impedir reparo. Controle de partículas respeita intensidade zero e teto de 20 por ciclo de portais, animações locais opcionais no clientconfig, histerese de distância 56/72, menu de atalhos em duas colunas. CoreTest cobre migrações 0/10/11/12, versão atual, identidades e orçamento; não substitui testes com chunks reais, saves, cliente ou multiplayer. Backup antes de atualizar mundos; nenhuma mudança de moedas, perfis, decks ou protocolos. CI pendente.

## Nexus Reborn V8–V10 — Evolução, ambientação e arquitetura viva

2026-12-11 — Nexus Reborn V8–V10 (candidato, layout v13): Santuário da Evolução reconstruído com árvore cristalina, cinco altares dos caminhos reais (Extração, Utilidade, Poder, Economia, Tecnologia), leitura individual de nós e abertura da tela autoritativa existente por interação; atalho EVOLUTION anexado sem renumerar os cinco anteriores. Ambientação com seis cascatas canalizadas de água contida sob o piso, iluminação de pontes, jardineiras, partículas de água e de evolução. Arquitetura viva: dois anéis energéticos móveis sobre o reator estático, dentes luminosos orbitando as duas engrenagens fixas da oficina, pistão decorativo e cristais orbitais da árvore. 92 displays locais não persistentes com limite de distância; NexusMotion contém trajetórias puras exportadas no HTML para animação WebGL e esquema Canvas sem WebGL. Não equivale a shaders, rotação integral das estruturas de blocos ou playtest. Migração v11/v12 limpa a árvore provisória, sem alterar dados de progressão; testes geométricos dos cinco altares, seis atalhos, cascatas e trajetórias acrescentados. CI, teste de cliente, save real e multiplayer pendentes.

## Nexus — Portais animados e prévia web

2026-12-11 — Portais animados: oito folhas 256×2048 (8 quadros de 256×256), .mcmeta com 3 ticks por quadro e interpolação; gerador reproduzível. HTML CI incorpora PNGs reais e coordenadas de MineLayout, galeria Canvas 2D sem WebGL, seleção de oito portais, pausa e câmera individual 3D. WebGL mostra campo oval animado; Canvas frontal usa blocos reais e partículas aproximadas de MineEvents. Não emula renderizador Minecraft, iluminação ou colisões. Validação Java das dimensões e metadados e checagem de sintaxe JS; teste visual no cliente pendente. Sem alterações nos IDs, gatilhos ou layout.

## Nexus Reborn V5–V7 — distritos e portais

2026-12-11 — Nexus Reborn V5–V7 (candidato): Oficina Arcana, Mercado do Fluxo e Galeria Dimensional passam a módulos dedicados no gerador real (layout v12). Oficina preserva seis suportes de item frame e Engenheiro, inclui fornalhas, tubulações, tanques, chaminés, engrenagens e guindaste estáticos. Mercado preserva Mercador e descobertas, com seis barracas e pavilhão aberto. Galeria preserva as 40 posições de gatilho e os IDs das minas; substitui a projeção retangular pixelada por oito modelos com abertura oval segmentada, textura de gradiente de 256×256 e partículas orbitais com orçamento limitado. Molduras temáticas são blocos reais, energia é ItemDisplay sem colisão; preview estrutural não renderiza entidades. Migração v11 remove os três edifícios provisórios antes de reconstruir; main mantida até validação. CI e teste de cliente/save ainda pendentes; modelos não são shaders ou portais com visão real da outra dimensão.

## Nexus Reborn V4 — integração candidata

2026-12-11 — Nexus Reborn V4: integração em branch de validação. Importados os módulos Java exatos da V4 (fundações, 10 pontes, reator de 42 blocos, Santuário dos 22 Arcanos e distritos provisórios), adaptados ao pacote core. HubLayout v11 (257×257) passa a gerar a mesma geometria usada no preview/servidor desta branch. IDs de papéis, setores, minas, cartas e recompensas preservados. Atualizadas coordenadas dos seis NPCs, cinco atalhos, oito gatilhos e projeções dos portais, seis suportes de equipamentos, parede interativa de três escolhas e quatro segredos com os mesmos índices de resgate. Limpeza do volume legado somente durante migração da dimensão HUB; login em posição obstruída retorna ao spawn. CoreTest valida o novo layout e os serviços; exportador CI reutiliza HubLayout. PR em validação: compilação/CI, teste de save com backup, cliente, multiplayer, projeções, iluminação/sky e desempenho pendentes; não ativar na main antes da validação. Geometria e colisões reais não equivalem a teste manual.

## Nexus Reborn — visualizador estrutural

Nexus Reborn — fase 1, visualizador estrutural (2026-12-10). O exportador `tools/NexusPreview.java` usa diretamente `HubLayout.build(Sink)` e resolve a última escrita de cada coordenada, descartando ar. `tools/preview_nexus.sh` gera `build/nexus-preview/index.html` autocontido, com WebGL, planta superior, corte por altura, órbita, zoom e marcadores de spawn/NPCs/portais. CI publica `nexus-preview`. Testa geração determinística, limites e piso dos pontos de serviço. Não altera mundo, versão de layout, coordenadas de serviços ou protocolo. Blocos são cubos de cor aproximada, sem modelos/entidades/texturas, regras físicas ou iluminação real. Validação visual no navegador e cliente Minecraft pendente; nova arquitetura de ilhas ainda não iniciada.

## Arcana Luz e Sombra — etapa 4

Etapa 4 (candidato, 2026-12-10): animação de revelação por pacote dedicado, giro da arte e inversão em Sombra, aura Cósmica e feedback sonoro. Sombra permanece pendente se rodada terminar antes de 30s; purificação não cósmica resolve. Limites de venda 24x e mochila 3x por cartas nas novas rodadas, recibos já congelados inalterados; chances máximas de eco 50%, transmutação 25% e detonação 35%. Mago e Imperador têm passivas distintas adicionais. ArcanaSim modela 10 mil aquisições e coleta fixa; não substitui playtest ou simulação integral. Protocolo 22. CI das etapas 1–2 aprovado; etapas 3–4 pendentes. Referência: https://tarotfarm.com.br/arcanos-maiores-tarot/ e https://tarotfarm.com.br/significados-das-78-cartas-do-tarot/.

## Arcana Luz e Sombra — etapa 3

Etapa 3: 11 poderes ativos distintos para Épica–Cósmica, 11 passivas sem ativação, alternância Shift+B com recarga independente. Novas bênçãos temporárias com teto de coleta 3x antes da mochila; pacto com fase negativa, transmutação limitada, segunda oportunidade uma vez, purificação não cósmica. Feedback sonoro/partículas na aquisição, destaque de Sombra e descrições do álbum. Mantidos multiplicadores de venda legados e IDs, protocolo 21. Referência simbólica TarotFarm; numeração de Marselha preservada no projeto. CI e playtest pendentes; animação cinematográfica de cartas e balanceamento real ainda não validados.

## Arcana Luz e Sombra — etapa 2

Arcana Luz e Sombra — etapa 2 (candidato, 2026-12-10). TarotFarm é referência simbólica, não mecânica de obtenção. Mantidos pacotes e compras existentes. Compra ou escolha validada sorteia 97% Luz/3% Sombra no servidor; sombra pendente por ID persistida no álbum, FIFO uma por rodada, mesmo sem equipar, sem rerrolar ao trocar presets. A sombra bloqueia o bônus da carta nessa rodada (exceto poder Cósmico) e aplica penalidade por 30s. Enforcado usa a manifestação já decidida, sem novo sorteio; Roda alterna velocidade e coleta a cada 30s. Protocolo 20. Implementação inicial das 22 sombras; passivas em Luz restantes e habilidades especiais adicionais precisam revisão de balanceamento, tradução e testes. Fonte simbólica: https://tarotfarm.com.br/arcanos-maiores-tarot/ e https://tarotfarm.com.br/significados-das-78-cartas-do-tarot/. CI da etapa 1 aprovado (48626066301); etapa 2 ainda não validada.

## Candidato Arcana Luz e Sombra — etapa 1 (2026-12-10)

Candidato Arcana Luz e Sombra — etapa 1 (2026-12-10): Enforcado (TIME) torna-se a única Cósmica, Mundo Mítica e Imperador Rara, sem alterar IDs/ordinais. Cartas até Rara não oferecem poder manual (Enamorados mantém cadeia passiva). O Enforcado usa B, 40 EN, uma vez por rodada, 10 s sem minerar; sorteio de 97% Luz (30 s de suspensão do cronômetro e coleta 3x) ou 3% Sombra (30 s de coleta 0,5x). Sua antiga extensão passiva é substituída por rendimento de +25% no nível 1, teto +40%, fora da manifestação. A mochila continua limitando a coleta. Protocolo 19. O sorteio desta etapa é na ativação, não na coleta: Tarot Farm, manifestações dos outros 21 Arcanos, animações e balanceamento integral ainda pendentes. CI, cliente e saves reais não validados nesta sessão.

## Candidato v0.15.1 — Nexus Reborn (primeira etapa)

Layout v10: arcos de entrada, halo e coroa do reator, cobertura iluminada do Santuário e marcação dos caminhos; mantém coordenadas, oito portais e seis NPCs. Álbum paginado em 10 cartas, arte 40×55 e prévia 80×110, probabilidade de inclusão em uma das três ofertas sem reposição, correções de seleção/arraste e validação de compra. Mantidos IDs, multiplicadores e protocolo 18. Testes geométricos e probabilísticos adicionados; CI do candidato pendente. Não equivale à reconstrução completa de todos os distritos; cliente, saves reais, multiplayer e balanceamento continuam pendentes.

## Histórico — v0.15.0 Arcana Revolution (integrada à main, CI 48611316319 aprovado)

O catálogo passa a ter 22 Arcanos Maiores com numeração de Marselha (0–XXI). Os 15 IDs e ordinais anteriores permanecem estáveis: a migração é por identidade, sem reescrever coleção, deck, presets ou sorteios. Os sete IDs novos são fool, hierophant, justice, hermit, death, star e judgement. Novos efeitos capturados no deck: coleta aleatória, XP, crítico, energia, transformação em ouro, janela de combo e desconto de poder. Tetos respectivos: 30% por coleta, +50% XP, +20 p.p. crítico, +100% recarga, 25% conversão, +50% janela e 3 energia. Multiplicadores antigos preservados. Protocolo 18.

A tela lista 22 cartas na ordem do Tarot, distingue não descobertas e informa chance da primeira oferta (sorteio ponderado sem reposição, não probabilidade de aparecer entre três). Projeções mapeiam 22 IDs. A arte aprovada está incorporada em 22 PNGs de 128×176 em src/main/resources/assets/mineflux/textures/gui/cards/, com hashes Git conferidos contra os originais. CoreTest, validação de assets e Gradle passaram no Actions 48611316319; artefato 16435323164 gerado. Testes reais de cliente, multiplayer, save e balanceamento integral pendentes. A reconstrução do Nexus fica na 0.15.1.

## Estado atual — v0.14.0 Dynamic Mines

Cristal e Magma ganharam ciclos locais à câmara, iniciados com o UUID da rodada: quatro setores espaciais, aviso de 4 s e fase ativa de 12 s a cada 60 s. Cristal concede +20% de velocidade de quebra no setor ativo; Magma aplica -15%. HUD, avisos localizados, som e partículas sinalizam a zona e a fase. O efeito atua apenas em blocos mineráveis da câmara, sem mudar drops, preços, capacidade, duração, recibos ou formato de saves. O estado mantém-se após regeneração do poço; outras minas não são afetadas. Protocolo 17.

`CoreTest` passou com JDK 21, cobrindo fases e limites, setores neutros, alternância/isolamento de sementes e multiplicadores. `gradlew.bat build` passou e gerou `mineflux-0.14.0.jar`; `gradle test` continua `NO-SOURCE`. PT-BR/EN-US têm 400 chaves idênticas. Validação visual em cliente, multiplayer real, save anterior e playtest seguem pendentes.

## Correção do build e CI — 2026-12-10

As animações agora leem `swinging` somente após verificar `LivingEntity`, seu tipo proprietário no Minecraft 1.21.1; o fluxo de animação dos outros tipos de entidade permanece neutro. `CoreTest` passou (`573.983 posições, 12.157 caminháveis`) e `gradlew.bat build` passou com JDK 21. A tarefa Gradle `test` é `NO-SOURCE`. A workflow foi habilitada para `pull_request` além de `push` e `workflow_dispatch`; tornar o check obrigatório requer configurar a proteção da branch no GitHub. O README continua como guia conciso e o histórico permanece no CHANGELOG. Validação visual, multiplayer e migração de save seguem pendentes.

## Auditoria da sprint de validação — 2026-12-10

Não foram encontradas fontes GameTest/JUnit no projeto (`gradle test` é `NO-SOURCE`) nem saves de mundo de teste dentro do repositório. `CoreTest` e o build Gradle já passaram. HUB em cliente, venda/recibo interativo, persistência após relog, save anterior, duas câmaras em multiplayer e playtest de 3–5 pessoas não foram executados; exigem cliente gráfico, save de teste e participantes. Nenhum desses itens foi marcado como aprovado.

## Estado anterior — v0.13.0 Advanced Arsenal

A Oficina oferece seis projetos permanentes em três categorias de encaixe, compráveis uma vez e instaláveis por ferramenta. Cabeça: lente de precisão (+10 p.p. de crítico) ou varredura (+1 raio de área, teto 3); núcleo: overclock (+10% velocidade) ou valor (×1,08 venda); soquete: prospector (+5 p.p. de recurso raro) ou capacitor (-10% recarga). Custos por categoria: 900/1.800/3.600 FC. Configurações vivem em `GearLoadout`; perfil legado começa vazio. A configuração e o deck são capturados na entrada, com o fator de venda modular congelado no recibo. Presets v0.12 continuam selecionando ferramenta sem sobrescrever seus módulos. Protocolo 16.

`CoreTest` passou com JDK 21 (`OK: 573983 posições, 12157 caminháveis`), incluindo casos para arsenal legado vazio, compra/instalação, efeitos mutuamente exclusivos, persistência nos presets e fator de venda congelado. Os JSONs PT-BR/EN-US têm 385 chaves idênticas. Após corrigir o acesso a `swinging` nas animações de cliente, `gradlew.bat build` passou com JDK 21; `gradle test` continua `NO-SOURCE`. Validação visual, multiplayer e migração de save anterior continuam pendentes.

## Estado anterior — v0.12.0 Flux Builds

O álbum oferece três slots de preset para ferramenta selecionada e deck. Salvar e apagar atualizam uma revisão própria; aplicar valida no servidor se a ferramenta já pertence ao jogador e segue liberada, se cada carta ainda está possuída e se o deck cabe nos slots atuais. Nenhuma compra ocorre ao aplicar. Os presets ficam aninhados no `CardAlbum` e são opcionais no codec, portanto saves antigos recebem três slots vazios; o protocolo de rede foi incrementado para 15.

`CoreTest` passou com 573.983 posições e 12.157 caminháveis; os casos novos cobrem revisão obsoleta, slots, aplicação, cópias insuficientes e preservação dos presets. O build Gradle com JDK 21 foi executado e está bloqueado somente por referências preexistentes a `Entity.swinging` em `GearAnimation.java` e `QuantumAnimation.java`. Inspeção gráfica, multiplayer e migração de save anterior continuam pendentes.

## Estado anterior — v0.11.0 Exponential Growth

As evoluções repetidas de mochila e ferramentas seguem `ceil(P0 × 1,65^n)`, reutilizando a taxa já aplicada às melhorias da árvore. O primeiro custo de cada família e os preços-base de venda permanecem iguais; a mochila passa de 250/500/750 para 250/413/681 FC nos três primeiros tiers, e a Picareta Industrial de 120/180/240/300 para 120/198/327/540 FC. A curva de XP, as recompensas, o multiplicador 12×, a saturação, os fatores congelados e os recibos de venda única não mudaram.

`tools/EconomySim.java` usa a geração ponderada real do poço de Ferro e simula 10.000 cenários. Com 45 blocos/min a velocidade 1,0 e ferramenta de serviço a 0,60, o recibo médio foi 206,36 FC por rodada de 180 s (P10 161, mediana 205, P90 254); 59,86 unidades foram aceitas em média e nenhuma mochila de 128 lotou. O rendimento médio ponderado foi 2,54 FC por acerto; mineração perfeita apenas de minérios valorizáveis renderia 6,01 FC por acerto no limite teórico, sem custo de busca. A Picareta Industrial ficou acessível após uma rodada em 99,45% dos cenários; pacote de cartas e mochila após até duas rodadas em 99,99% e 99,97%, respectivamente; a primeira melhoria da árvore após até três em 100%. Esses números são resultados do modelo, não medições de jogo; não incluem deslocamento/venda nem bônus, e configurações personalizadas alteram o resultado.

O JDK 21 portátil foi verificado por SHA-256. `CoreTest` passou com 573.983 posições e 12.157 caminháveis; a compilação do simulador também passou. O build Gradle foi executado, mas falhou em dois arquivos não alterados desta tarefa: `GearAnimation.java` e `QuantumAnimation.java` referenciam o campo inexistente `Entity.swinging`. Inspeção gráfica, sessão multiplayer real e migração de save anterior continuam pendentes.

## Estado anterior — v0.10.10 Quantum Shredder V2

Os cinco equipamentos receberam meshes/texturas Blockbench e poses pré-geradas por clip. `GearAnimation` seleciona idle, caminhada, corrida, mineração/canalização e impacto conforme movimento/ação; a Broca usa `mining_spin`. O Fragmentador V2 mantém os clips `idle`, `mining` e `charged`. Conversão vanilla aproxima rotações multi-eixo pelo eixo dominante. [Prévia do conjunto](docs/preview_equipamentos_blockbench.png). Testes/build ficam para GitHub Actions; inspeção visual pendente.

## Estado anterior — v0.10.9 Pickaxe Awakening

Maestria de picaretas gravada no perfil, com campos opcionais para saves antigos: blocos manuais quebrados, unidades aceitas pela mochila e valor-base aceito calculado pelos preços existentes. Só resultados manuais positivos com ferramenta emprestada contam; eventos derivados/ativos e coletas rejeitadas ficam de fora. A Oficina mostra os três requisitos por próximo nível e oferece confirmação explícita server-authoritative. Evolução paga continua presente. Ao confirmar, atualiza o nível persistido e toca partículas/som. Protocolo 14; recibos e fatores cumulativos não foram alterados. `CoreTest` passou (`OK: 573983 posições, 12157 caminháveis`), Gradle 8.14.3/NeoForge 21.1.244 passou com JDK 21 e gerou `build/libs/mineflux-0.10.9.jar`; `gradle test` é `NO-SOURCE`. Traduções PT/EN têm 332 chaves correspondentes. Validação gráfica e abertura de save real anterior permanecem pendentes.

## Estado anterior — v0.10.8 Great Rebalance

Reequilíbrio de quebra, progressão, cartas, árvore, melhorias e mochila (ver CHANGELOG). Constantes centrais em `core/Balance.java`; simulador em `tools/BalanceSim.java`. Poderes de detecção removidos, com Golpe Reforçado e Estilhaço Cristalino no lugar. CoreTest passou com JDK 21; build Gradle e testes em jogo (quebra, XP, HUD dos poderes novos, dois clientes, save anterior) pendentes. Limitação: a calibração usa um modelo de 45 blocos/min a velocidade 1,0 e deve ser ajustada após jogar.

## Estado atual — v0.10.7 Mining Frenzy & Card Inventory

O álbum de cartas é uma interface virtual acessível pelo atalho configurável C, em qualquer dimensão. Organiza as cartas adquiridas numa grade e espaços do deck no topo, com arraste, troca, Shift+clique, filtros/pesquisa, contagens por cópia, tooltip, prévia do fator de venda e sinergia. Desequipar/alterar build usa revisões e validação de cópias no servidor. Durante a rodada, a tela permite consulta; a câmara continua com atributos e deck congelados. O codec `CardAlbum` não mudou, então cartas, níveis, espaços, multiplicadores e sorteios pendentes mantêm o formato anterior.

Mining Frenzy acumula carga apenas em resultados manuais aceitos, com bônus limitado por combo, teto 100 e chave configurável G. A ativação exige a ferramenta emprestada correta e a expedição/câmara válida; aumenta a velocidade real de quebra em 75% por 12 s, com partículas, som e barra no HUD. Recarga e carga ficam em NBT do jogador vinculadas ao id da rodada. A melhoria `mining_frenzy` (cinco níveis) afeta carga, duração e recarga. Nenhum multiplicador de recompensa ou caminho recursivo foi adicionado. Protocolo de rede 12; codecs de perfil e recibo inalterados.

CoreTest com JDK 21 passou: `OK: 573983 posições, 12157 caminháveis`, incluindo movimentação virtual, limite de cópias/revisões, deck e regras de carga, duração e recarga. `gradlew.bat build` com JDK 21/NeoForge 21.1.244 passou; a tarefa Gradle `test` é `NO-SOURCE`. O build interativo em cliente, multiplayer real e abertura de save antigo ainda não foram verificados nesta entrega.

## HUB v9 — Galeria ampliada

O Nexus foi ampliado de 101×101 para 145×145 blocos. Os oito portais formam uma galeria alinhada, cada moldura mede 11×12 blocos e os displays de modelo usam escala proporcional 12.57×12×8 com campo ampliado para acompanhar a abertura. Os centros de interação foram atualizados juntos à geração; o corredor norte tem os pilares removidos onde cruzavam a aproximação. A migração de `HubLayout.VERSION=8` para 9 reconstrói os blocos e remonta NPCs, vitrines e projeções; perfis, minas e recibos não são alterados. O gerador não coloca terra, grama ou cascalho.

`CoreTest` passou com JDK 21: `OK: 573983 posições, 12157 caminháveis`, cobrindo alcance das áreas, oito acessos, dimensões e molduras dos portais, limpeza dos blocos de terreno e reconstrução determinística. Os oito modelos JSON passaram na leitura e escala conferida. `gradlew.bat build` passou na cópia isolada com JDK 21 e NeoForge 21.1.244 (`BUILD SUCCESSFUL`); a tarefa Gradle `test` é `NO-SOURCE`. A inspeção gráfica no cliente Minecraft continua pendente.

## 0.10.5 — Active Powers

A câmara privada guarda energia e dois prazos de recarga em ticks. A seleção usa a ferramenta e o deck já congelados na entrada. O servidor valida rodada, empréstimo, posição, alvo e espaço na mochila. As quebras ativas percorrem o mesmo GameMode, resistência e coleta das quebras derivadas. A regeneração do poço preserva o estado. O fim da rodada descarta esse estado. O protocolo de rede agora é 11. Os codecs de save, modelos 3D e fatores cumulativos de venda foram preservados.

CoreTest passou com JDK 21 e cobriu seleção do primeiro poder de carta, energia compartilhada, teto, redução de recarga, prazos independentes e isolamento entre rodadas. O Gradle com NeoForge 21.1.244 compilou a versão 0.10.5. O GameTest em cópia de trabalho passou com dois jogadores simulados. Conferiu Sondagem, Fratura, ausência de ganho de energia e combo por quebras derivadas, recuperação de energia por quebra manual, sincronização de estado e venda única dos recibos. O teste gráfico com dois clientes e a abertura de um save real anterior seguem pendentes.

## 0.10.5 em desenvolvimento — Sondagem Industrial

A Sondagem usa a reserva de combo e valida rodada, prazo, câmara e empréstimo da ferramenta no servidor. Pressionar o atalho com a ferramenta fora da mão principal exibe um aviso e preserva a carga. O CoreTest passou com JDK 21, incluindo gasto sem avançar o combo e isolamento de cargas entre rodadas. Os JSONs em português e inglês têm as mesmas 300 chaves. O build Gradle 8.14.3 passou com JDK 21 e NeoForge 21.1.244, gerando o JAR 0.10.5. O GameTest em uma cópia de trabalho passou no Minecraft 1.21.1 com NeoForge 21.1.244 e dois jogadores simulados. O servidor respeitou a carga, preservou a sequência, ignorou o minério de fora do poço e enviou o estado do combo da rodada certa. A busca vazia consumiu a carga. A mão principal vazia preservou a carga. Os dois recibos foram vendidos no HUB e a segunda tentativa de venda não gerou crédito. O teste chamou as ações de servidor e capturou as mensagens e os pacotes enviados. A tecla, a conexão real e o HUD aguardam uma sessão gráfica.

## Estado atual — v0.10.4 Visual Collection

Galeria de Portais tem oito modelos 3D com silhueta clássica do Nether; cada mina recebe moldura de obsidiana tingida e portal interno animado com textura própria de 12 quadros. O `.bbmodel` exibe o quadro inicial; no Minecraft a animação vem do PNG vertical e do `.png.mcmeta`. As projeções `Display.ItemDisplay` não têm colisão. Um boolean opcional novo em `HubData` monta essas projeções uma vez; saves antigos o leem como falso e montam as oito. Os gatilhos, coordenadas e blocos de portal existentes foram mantidos.

Coletas confirmadas pela mochila agora emitem até 36 fragmentos 3D de Flux locais, atraídos ao jogador, mais até oito brilhos. A quantidade visual escala com o total aceito e expansões usam intensidade reduzida. Valor base seleciona quatro faixas de raridade com cor, som e rótulo localizado. Os fragmentos são displays temporários no cliente, sem colisão e fora do inventário; `MineEvents` continua esvaziando `BlockDropsEvent`, e mochila/recibo seguem como única contabilidade. Formato de perfil e protocolo 10 permanecem preservados; multiplicadores cumulativos e modelos 3D de equipamento não foram alterados.

Testes puros do núcleo foram ampliados para cobrir as faixas de raridade e os limites da fragmentação, mas não puderam executar neste ambiente local: `tools/test.sh` via Git Bash encerrou com `javac: command not found`. `gradlew.bat build` falhou antes da compilação porque o host usa Java 1.8 e o plugin NeoForge exige Java 17 ou superior. No GitHub Actions com JDK 21, `tools/test.sh` e `gradlew build` passaram; o JAR foi gerado e enviado como artefato `mineflux-jar` na [execução 26](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/48310416059). JSONs PT/EN foram validados, com 294 chaves idênticas. Inspeção visual no cliente e multiplayer continuam pendentes em sessão de jogo.

Na iteração de assets 3D autorais, `python tools/gen_world_visuals.py` passou (8 portais, 4 fragmentos, 20 texturas de jogo) e gerou projetos `.bbmodel` autossuficientes com PNGs embutidos em `models/blockbench/`. Os 12 projetos passaram na validação de JSON, imagens PNG embutidas e referências de textura; os 57 JSONs de recursos também passaram pela leitura, e a prévia foi gerada em `docs/preview_portais_fragmentos.png`. Após feedback visual, a silhueta ficou clássica do Nether e cada mina recebeu moldura tingida e padrão de interior próprios. Agora cada campo tem uma textura vertical de 12 quadros e arquivo `.mcmeta`; validação local confirmou 8 ciclos distintos, com 12 quadros únicos cada. Localmente, `tools/test.sh` não executou porque o Git Bash disponível não encontra `javac`; `gradlew.bat build --stacktrace` foi bloqueado antes da compilação porque o ambiente usa Java 8. No GitHub Actions com JDK 21, a [execução 35](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/48326115334) passou nos testes e no Gradle e publicou o artefato `mineflux-jar`. Inspecionei a prévia renderizada; teste dentro do cliente Minecraft e multiplayer seguem pendentes.

## Histórico — v0.10.3 Combo System

Combo isolado por rodada no servidor, preservado ao regenerar o poço. Protocolo 10. Testes do núcleo cobrem expiração, cargas e exclusão das quebras derivadas. Validação em jogo pendente.

## Histórico — v0.10.2 Mineral Resistance

Integridade temporária por posição e geração da câmara. Protocolo 9 e formato dos saves preservados. Testes de núcleo cobrem golpes, isolamento por posição, quebra final e bloco comum. Validação interativa no cliente pendente.

## Histórico — v0.10.1 Mining Feedback

Impactos usam a quantidade aceita na coleta e os fragmentos do recurso aceito de maior valor base. Diamante, esmeralda, fragmento de eco e detrito ancestral recebem brilho e som de descoberta. O envio é privado e limitado a 16 blocos, com intervalos separados para golpes, expansões e descobertas. Protocolo 9. Núcleo testado. Aparência, volume e conforto da câmera aguardam inspeção em jogo.

## Histórico — v0.10.0 Mining Core

Na entrada da câmara, MiningAttributes captura equipamento, progressão, sinergia e deck. MiningRound guarda os fatores do recibo no formato existente. Cada coleta aceita emite MiningResultEvent no servidor com origem manual ou derivada e quantidade efetiva. Potência, críticos e custo de energia têm valores neutros. Testes de núcleo aprovados. Teste em jogo pendente.

## Histórico — v0.9.10 Alpha Fix

HUD atualizado com identificação central e painéis laterais. A inspeção visual em cliente continua pendente.

O [build da v0.9.10 no GitHub Actions](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/48282785433) gerou o artefato após o bloqueio local. A validação gráfica e multiplayer continua pendente. O planejamento oficial começa por 0.10.0 Mining Core e reserva a ascensão para 0.17.x. As referências a prestígio na série 0.10 em registros anteriores são históricas.

Protocolo 8, HubLayout 8, formato dos saves preservado. O golpe das ferramentas usa a animação nativa em primeira pessoa. Cada nicho apresenta nome, raridade e efeito. O servidor confere a mira, o alcance e a revisão antes de aceitar a escolha. Testes do núcleo aprovados. Build local bloqueado por HTTP 403 no Maven NeoForge. Validação visual no cliente pendente.

## Histórico — v0.9.9

- Parede de Fluxo com sorteio e escolha validados no servidor, projeções privadas para cada jogador e encaixe automático no deck se houver vaga.
- HubLayout 8 ajusta as chegadas e constrói a parede. A versão 7 do protocolo sincroniza o sorteio pendente e preserva coleções existentes no save.
- Portais e distritos podem ser acessados pelo Guia. O primeiro teleporte posiciona o jogador ao alcance de cada atendente.

## Histórico — v0.9.8

- O reator da Praça Central fica suspenso. A revisão 7 do layout reconstrói o hub, preservando perfis e rodadas.
- Os oito portais têm partículas orbitais locais. O operador deixa legíveis os requisitos de entrada.
- O cliente mostra Patch Notes na abertura e oferece tutorial em português e inglês. O menu do Guia permite rever ambas as abas.
- O changelog documentado desde 0.1.0 é empacotado com o mod. Os ajustes de HUD, oficina, resultados, ferramentas e molduras também estão registrados.
- CoreTest verificou a travessia sob o reator, o acesso aos setores, as câmaras e a reconstrução do mapa.

# Estado do MineFlux 0.5.0

M1 a M5 implementados. O HUB, as minas, as rodadas privadas, a mochila virtual e a venda por recibo permanecem. A Engenheira abre a oficina para adquirir, comparar, equipar e evoluir as seis ferramentas. A seleção entra em vigor na próxima rodada. A Picareta de Serviço continua disponível sem custo.

Cada ferramenta tem um modelo voxel, textura original, raridade, requisitos e cinco níveis. Fortuna, área, cadeia e duplicação alimentam a mochila existente. As quebras adicionais usam a mesma autorização da quebra normal e só alcançam a paleta gerada no poço do jogador. O recibo guarda a ferramenta, o nível e os multiplicadores aplicáveis à rodada.

## Verificação

- `bash tools/test.sh` passou com JDK 21. Inclui catálogo, progressão, chances, geometria de área e cadeia, limites da mochila, multiplicação e recibos.
- O Gradle 8.14.3 parou em `createMinecraftArtifacts`. O Maven do NeoForge retornou HTTP 403 para `neoform-runtime:2.0.31`.
- Compilação do mod, inspeção dos modelos no Minecraft, conexão dedicada e testes em jogo pendentes.

## M5

Quinze cartas, sete raridades, loja do Curador, pacotes, evolução e composição de decks implementados. A v0.5.0 usa protocolo 5. Os testes de núcleo incluem venda a 12×, revisão obsoleta, pacote, evolução, mochila e congelamento do recibo. O teste integrado em Minecraft continua pendente devido ao HTTP 403 ao resolver NeoForm Runtime.

## Histórico de governança (2026-12-08)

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

## Estado v0.9.0 — Advanced Progression (2026-12-08)

A fonte aberta nesta tarefa era a base v0.7.0 do RAR e do repositório público. A auditoria dos arquivos de continuidade e da fonte não encontrou entrega/tag, tarefas ou alterações identificadas como v0.8.0; portanto, não havia uma lista rastreável de pendências v0.8.0 para finalizar. O histórico 0.1–0.7 foi preservado.

### Implementado

- Persistência compatível da progressão no `Profile`: saves antigos recebem nível 1, XP 0 e nenhum ponto de habilidade. Rodadas guardam separadamente multiplicadores da progressão e da sinergia, de modo que compras posteriores não alterem um recibo já iniciado.
- XP por unidades de recurso aceitas na mochila; curva `100 + 50L + 25L²` XP por próximo nível; recompensa em fluxcoins e pontos de habilidade; notificação, som e partículas ao subir de nível. O limite do nível é o máximo do tipo persistido, sem teto de progressão codificado.
- Árvore gráfica com cinco caminhos e 40 nós (oito por caminho), conexões, requisitos de nível e pré-requisitos, custo em pontos, descrição, combinação entre caminhos e redefinição mediante custo progressivo. Acesso pelo menu M no HUB e pela Mentora de Fluxo.
- Oito melhorias permanentes de até 20 níveis (espaços do deck têm seis níveis), com custo `base × 1,65^nível`, prévia de custo/benefício e validação no servidor. Mochila, tempo, velocidade, fortuna, venda, raridade de recursos, teto de espaços de cartas e recarga afetam os sistemas de rodada.
- Desbloqueio por nível para minas, equipamentos e raridades de cartas. Os cartões antigos permanecem no álbum; novas compras e sorteios respeitam o nível. A capacidade de deck aceita até 12 espaços, preservando os espaços já comprados.
- Cinco sinergias entre equipamento, cartas e caminho. Elas alteram venda, velocidade, duração, recursos, impacto/encadeamento ou chance de raridade; ativações têm recarga reduzida pela Tecnologia e usam partículas, sons e indicação no HUD/árvore.
- Economia com multiplicadores cumulativos mina × equipamento × cartas × progressão × sinergia. A composição histórica `2 × 2 × 3 = 12×` continua válida. Valores usam `K/M/B/T/Qa/Qi` e superiores, com notação científica para expoentes maiores; saldo e pagamento saturam nos limites dos tipos persistidos, enquanto multiplicadores não têm teto artificial menor que `Double.MAX_VALUE`.
- Versão do mod `0.9.0`, protocolo de rede `6` e reconstrução do HUB `2` para incluir a Mentora; nomes e interfaces traduzidos em português e inglês.

### Verificações realizadas nesta versão

- `python tools/gen_assets.py`: passou (`assets ok`), incluindo pele original da Mentora e as chaves da interface.
- `bash tools/test.sh` com JDK 21: passou (`OK: 63504 posições, 3404 caminháveis`). A suíte exercita nós, níveis, reset, liberação de raridades/slots, abreviações, overflow, multiplicação e simulação econômica de 100 níveis/compras.
- `gradlew.bat build` com Temurin JDK 21.0.13.1+2: `BUILD SUCCESSFUL`; o artefato Gradle foi gerado como `build/libs/mineflux-0.9.0.jar`. O task Gradle `test` aparece como `NO-SOURCE`; os testes de núcleo foram executados separadamente por `tools/test.sh`.
- `gradlew.bat runServer`: carregou Minecraft 1.21.1, NeoForge 21.1.244 e MineFlux 0.9.0 e chegou a `Done (13.667s)` sem erro de carregamento do mod.
- `pt_br.json` e `en_us.json`: JSON válido, 261 chaves idênticas.

### Limitações verificadas

- A interface nova ainda não foi inspecionada em jogo. O ambiente Windows já falhou ao criar OpenGL 3.2+ por `WGL: The driver does not appear to support OpenGL`; a validação cliente de árvore, cartões, HUD e partículas permanece pendente numa máquina/sessão com GPU/OpenGL funcional.
- O teste de servidor valida carregamento, não uma sessão multiplayer real nem o fluxo de cliques do cliente. Esses testes permanecem próximos passos de validação, não resultados alegados.
- Nenhum limite artificial foi adicionado ao multiplicador; a moeda e o cálculo final continuam limitados a `long` para persistir fluxcoins e recibos com segurança contra overflow.

### Próxima versão

À época da v0.10.11, a próxima atualização proposta era **v0.11.0 — Exponential Growth**, agora implementada. A Skill Tree foi reorganizada visualmente sem alterar a progressão persistida; o plano de prestígio foi substituído pela sequência 0.10.x.

## Auditoria da v0.8.0 — Nexus Expansion (2026-12-08)

Escopo: inspeção estática do código, histórico GitHub, gerador/estruturas e assets; nenhuma alteração de código ou versão nesta auditoria. O histórico público tem cinco commits, todos descritos como fonte/validação v0.7.0 ou progressão v0.9.0; não há commit/tag da v0.8.0. A fonte atual deriva do pacote 0.7.0 e contém a progressão 0.9.0.

| Requisito auditado | Estado | Evidência direta |
|---|---|---|
| HUB Nexus Flux expandido | Ausente | `core/HubLayout.java`: layout 63×63, `VERSION=2`, setores PLAZA/MARKET/WORKSHOP/ARCHIVE/PORTALS. |
| Arquitetura industrial detalhada | Parcial | `HubLayout.java` constrói piso, pilares/tubos e áreas simples; `assets/mineflux/{blockstates,models/block,textures/block}` contém cinco blocos industriais. Não há estrutura Nexus ampliada/detalhamento monumental. |
| Reator central monumental | Ausente | `HubLayout.core()` ergue uma única coluna central `flux_core` com poucos blocos e altura até o teto; asset `flux_core` é um bloco comum, sem mecanismo/estrutura monumental. |
| Oficinas e setores personalizados | Parcial | `HubLayout.workshop()`, `market()` e `archive()` geram cenários temáticos pequenos; `Sector` só navega por cinco posições, sem novos setores Nexus. |
| Minas além de Ferro, Cristal e Magma | Ausente | `core/MineLayout.java`, enum `Mine` contém exatamente `IRON`, `CRYSTAL`, `MAGMA`; `minePortal()` posiciona três arcos. |
| Portais funcionais | Implementado (escopo atual) | `MineLayout.hubPortal()`, `mine/MineManager.java` e eventos de movimento acionam entrada; `MineLayout.onExit()`/`MineManager` tratam saída. São apenas os três portais existentes, sem expansão 0.8. |
| Áreas secretas | Ausente | Nenhuma área/entrada/flag de segredo localizada em layout, eventos, geração ou assets. |
| Setores desbloqueáveis | Ausente | `HubLayout.Sector` não tem estado de desbloqueio; `Network.Action` navega por enum/posição. Desbloqueios atuais são de minas/equipamentos/cartas, não de setores. |
| NPCs integrados à progressão v0.9 | Implementado (HUB atual) | `HubLayout.Role.PROGRESSION`, `entity/HubNpc.java` chama `ProgressionService`; `client/ProgressionScreen.java` e `net/ProgressionService.java` implementam interface e validação de progressão. Não prova integração com setores Nexus inexistentes. |

### Pendências v0.8.0

Implementar e validar o HUB Nexus expandido, reator monumental, arquitetura/setores completos, conteúdo de minas adicional, áreas secretas, desbloqueios de setores e seus portais/NPCs. Antes disso, definir requisitos verificáveis e preservar compatibilidade da dimensão/saves. A auditoria não atribui funcionalidade ao Nexus com base apenas em nomes genéricos, blocos ou portais preexistentes. Registro preparado antes da v0.10.1; não houve implementação nem mudança de versão nesta tarefa.

## Estado v0.9.1 — Nexus Architecture

- `core/HubLayout.java`: Nexus circular subterrâneo com diâmetro de 101 blocos, piso segmentado, abóbada em degraus, 12 contrafortes, passarelas com bordas, canais energéticos e três alcovas de expansão. Reator ciano/roxo com anéis metálicos; núcleo de 18 blocos.
- Compatibilidade: `HubLayout.VERSION=3`; coordenadas dos papéis NPC, setores, spawn e portais mantidas. Ao reconstruir, o gerador limpa o prisma do mapa anterior; `HubManager.spawnNpcs` descarta NPCs antigos na área antes de criar a geração atual. Perfil, dimensão das minas e protocolo de rede não foram alterados.
- Teste geométrico/acessibilidade via `CoreTest`: passou, `OK: 219891 posições, 3001 caminháveis`; validou NPCs, setores, portais, envelope 101×101 e altura do reator.
- `gradlew.bat build` com Temurin JDK 21.0.13.1+2: `BUILD SUCCESSFUL` (6 s); task Gradle `test` é `NO-SOURCE`. JAR gerado e inspecionado: `mineflux-0.9.1.jar`, metadado 0.9.1 e idioma `pt_br` presente. Teste geométrico executado separadamente acima.
- Inspeção visual no jogo continua sujeita à limitação OpenGL/WGL já anotada; não houve validação visual nesta tarefa.
- Escopo preservado: não foram adicionadas minas, economia ou habilidades. Próxima tarefa preparada: **v0.9.2 — Nexus Districts** (setores com identidade, rotas, conteúdo interativo e expansão das alcovas).

## Estado v0.9.2 — Nexus Districts

- Oficina ganhou linha de fornalhas/pistões, bancadas e seis molduras fixas invulneráveis com os itens 3D de equipamento. Mercado ganhou depósitos minerais, trilhos decorativos e estações de processamento. Arquivo ganhou cristais roxos, pedestais e quinze vitrines visuais em gradiente de raridade.
- Portais Ferro/Cristal/Magma receberam materiais próprios; a praça ganhou rosa dos ventos e integração visual com o reator; a estação da Mentora recebeu console dedicado. As três alcovas receberam cenografia, sem mecânicas novas.
- `HubLayout.VERSION=4`; dimensões, coordenadas e enumerações de NPC/setores/portais não mudaram. A reconstrução remove vitrines anteriores marcadas e conserva a limpeza/recriação de NPCs, perfis e progressão.
- `CoreTest` passou: `OK: 219829 posições, 5397 caminháveis`, incluindo acessibilidade, suportes das vitrines, geometria, portais e reconstrução determinística. `gradlew.bat build`: `BUILD SUCCESSFUL`; Gradle `test` é `NO-SOURCE`.
- `gradlew.bat runServer`: MineFlux 0.9.2 carregou em Minecraft 1.21.1/NeoForge 21.1.244 e o servidor chegou a `Done (11.019s)`. O processo foi encerrado depois da verificação. Não foi conectada uma conta; a geração efetiva do HUB em mundo com jogador e a inspeção visual seguem pendentes por falta de cliente OpenGL funcional.
- Sem novas minas, habilidades, economia ou prestígio. Próxima tarefa: **v0.9.3 — Nexus Immersion**.

## Histórico — v0.9.7 Nexus Expansion Complete

- Mod e metadados: `0.9.7`; `HubLayout.VERSION=6`; a dimensão e os perfis preexistentes mantêm seus formatos. `Profile` aceita ordinais de mina 0–7 e os três ordinais antigos não mudam.
- v0.9.3: efeitos ambientes individuais por distrito, com alcance de 24 blocos, intensidade 0–3 e som opcional em configuração server.
- v0.9.4: minas Glacial, Radioativa, Abissal, Cósmica e de Fluxo acrescentadas ao fim do enum. Cada sala tem estruturas de tema, tabelas de blocos e regeneração padrão; recursos quartz, glowstone dust, echo shard e ancient debris possuem preço. Requisitos de nível 20/30/40/50/60.
- v0.9.5: cinco arcos adicionais e menu de oito minas em duas colunas. Três portais legados permanecem em (-12,-24), (0,-24) e (12,-24).
- v0.9.6: quatro áreas de descoberta no HUB. Claims e prêmios (2.5K, 5K, 7.5K, 15K) persistem por UUID em `mineflux_hidden_nexus`; descobertas repetidas não pagam novamente. Não há cartas secretas nem uma sequência de desafios implementadas.
- v0.9.7: testes de núcleo expandiram a cobertura de todas as câmaras, portais e caminhos para os pontos secretos; as traduções pt/en cobrem novas minas e avisos.
- Verificações: build Gradle e CoreTest em JDK 21 foram executados nesta tarefa; `gradlew.bat build` passou; Gradle `test` aparece como `NO-SOURCE`. `CoreTest` manual em JDK 21 passou (`OK: 277919 posições, 5299 caminháveis`), incluindo limpeza integral do disco circular no rebuild. `runServer` carregou MineFlux 0.9.7 e alcançou `Done (10.405s)` após corrigir o conflito inicial de configuração. JSON pt/en: 272 chaves iguais. Servidor de desenvolvimento foi parado após o smoke test.
- Limitações: sem OpenGL WGL 3.2+ nesta sessão, não inspecionamos visualmente GUI/partículas nem teletransportes com jogador. A persistência de discoveries é SavedData novo, mas não foi exercitada em mundo persistido real. A economia de item é limitada ao tipo `long`, como antes.

A próxima tarefa é v0.10.0 — Prestige System; não implementar nesta versão.

R1/R2 em QA isolada: primário + anterior + testemunha, não recupera saldo automaticamente. Rejeita apenas a sessão afetada; consulte [o procedimento e os limites](docs/PROFILE_HOLD.md).
