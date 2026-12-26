# Integridade do perfil MineFlux (R1/R2)

**Sintoma:** um jogador é desconectado com aviso de perfil bloqueado. O log apresenta `MF_PROFILE_HOLD`, UUID e a causa. Uma falha não autoriza recriar o progresso nem pagar novamente uma ação. A QA não mexe em saves de jogadores reais.

**Arquivos no mundo:** em `playerdata/mineflux/`, `<uuid>.dat` guarda perfil e recibo; `.dat.previous` são os bytes válidos da geração anterior; `.dat.guard` identifica as gerações. O arquivo anterior **não é uma instrução de restauração**. A escrita valida o estado lido, o candidato, o backup e os arquivos publicados antes de mudar o cache ou attachment. Uma transação incompleta, origem incompatível, falha de I/O ou ausência/digest divergente em um conjunto conhecido bloqueia. Unidades sem troca atômica não recebem alternativa insegura. Um perfil legado válido é adotado sem descartar bytes originais; se somente o attachment existe e contém progresso, é persistido antes do primeiro uso. Campos extras de primeiro nível sobrevivem; conteúdo conhecido que o codec não consegue preservar é recusado.

## Como investigar sem apagar progresso

1. Pare o servidor de forma ordenada. Copie o mundo inteiro, a versão exata do mod e os logs para outro armazenamento. Trabalhe numa segunda cópia. Não remova o guard, o backup, o primário, os temporários nem o attachment e não repita compra, venda ou prêmio.
2. Registre o UUID, versão do mod, horários e hashes SHA-256 do conjunto atual e do backup offline; faltas também são evidência. Confira o erro: arquivo truncado/danificado, versão mais nova com campo incompatível, troca atômica indisponível, falta de espaço/permissão e transação interrompida pedem diagnósticos diferentes.
3. Recupere **somente com evidência independente do último estado comprometido**, incluindo estado do mundo, do jogador, últimas vendas/recibos, recompensas de descoberta e demais jogadores afetados. Sem essa evidência, mantenha bloqueado. Não selecione simplesmente o arquivo válido mais recente e não atribua créditos por aproximação. Não existe desbloqueio automático neste patch.
4. Em cópia isolada, com fonte verificada e armazenamento compatível, reproduza a reabertura, confira saldo, IDs e estados de recibos, recompensas, mapa, inventário e progresso. Teste reinício e ausência de pagamento duplicado. Preserve toda a evidência original ao escolher uma restauração coerente do mundo **inteiro**, com autorização do responsável; um backup anterior global ainda pode implicar perda de progresso e não é restauração sem perdas.
5. Não abra o mesmo mundo em dois servidores. A troca é sincronizada dentro do processo e depende da trava nativa do mundo. Falha de energia no Windows/rede e acesso concorrente por editores externos não têm garantia adicional demonstrada. Se o conjunto inteiro for apagado ou revertido junto com a testemunha, ele não distingue esse fato de um jogador novo/uma geração antiga sem um histórico independente; mantenha backups externos.

## Validação

- `tools/test_profile_guard_pure.sh`: corrupção, destinos faltantes, concorrência, indisponibilidade de troca atômica e interrupções reais de processos Java descartáveis.
- `testProfileStorageNbt`: codec real de NBT, metadados opacos, defaults, claims e round-trip. Opcional: `-PprofileBench=true` somente em ambiente isolado (I/O síncrono; números não são FPS).
- `tools/test_profile_guard_server.sh`: dedicado com atores fictícios, autenticação/admissão simulada, venda, cancelamento, sessão em quarentena, outro ator saudável e logout aninhado. Não representa dois usuários humanos.
- `tools/test_profile_guard_history.sh`: confere SHA do tag; grava carteira completa no código antigo, abre a mesma cópia de mundo na candidata, vende, tenta vender de novo e reinicia. Suporte a cache externo inclui conferência de cada blob dos fontes por árvore Git.
- A descoberta no Nexus deve usar **uma** única transação de perfil e origem comprovada. R1/R2 não autoriza trocar a rota legada, criar recompensas ou ativar mapas. O controle de autorização anti-rollback do mapa é uma frente separada.
