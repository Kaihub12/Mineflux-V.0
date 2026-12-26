# C/F: fixture de servidor dedicada (somente QA)

Base imutável: `bade9a55c2094cd6e631218a58c297f440b3e143`, ramo QA Magma/Glacial. O código em `source/` é o gerador C/F original byte a byte (SHA-256 c6218a9c679bb7af2ad7509fff093de734eed563769d244ba0d906e418ca8c11), mantido fora do sourceSet. Nenhuma ativação, registro, dimensão, tarefa Gradle, regra de economia ou save é alterado no projeto de origem. O script cria um projeto vazio e um mundo separado em uma pasta temporária.

Para integrar em CI: mantenha um checkout BASE limpo do commit acima, distinto do checkout QA contendo esta pasta. Verifique a identidade do commit no checkout. Em Java 21, execute:

    bash tools/test_mine_cf_runtime.sh /caminho/do/checkout-base "$PWD"

O script valida o conteúdo e o inventário do sourceSet e os pins antigos antes de materializar o projeto efêmero. Na cópia efêmera, apenas 6 e 7 são candidatos. Mantenha todos os jobs de pilotos anteriores. O runner retorna erro se faltar qualquer testemunho. Guarde os três logs, a região de entidade de teste (se necessária para depuração), os marcadores e o overlay-manifest como artefatos privados da execução; não publique o JAR de teste.

JVM **seed**: grava e salva uma entidade de terceiro na arena de teste. JVM **verify**: o adaptador não pode escrever nesse setor mesmo que a entidade ainda não esteja visível; verifica autoridade, nonce, digest, reserva, limite de escrituras e limpeza de tickets. Materializa as outras duas câmaras com 16 setores cada; verifica todos os blocos e a máscara histórica de 3.444. Exercita as rotas no minério cheio, 1.722 removidos, vazio e reposto pelo oráculo histórico do ciclo 1. A reposição é feita pela fixture, não pelo relógio público de regeneração. O poço histórico é excluído do passeio, mas cada mina tem um pé de controle sobre minério a y56/y57 que precisa mudar de bloqueado para transitável e para sem apoio. JVM **reopen**: releitura sem escrita dos dois distritos persistidos, 6.888 minérios, alcance, formas, estática, marcadores, entidade, baú e bloco sentinela.

Desníveis e colisão: duas pistas distintas na curva em U, todos os pares de varridas em sentidos opostos, espaços de ultrapassagem, duas rotas em torno da espinha do Fluxo. Exige 59+2 e 71+2 posições físicas externas. Medições nativas devem concordar com os índices congelados de primeiro acesso e retorno; o custo da escada inclui sua saída no piso. São dois corpos de jogador de tamanho real modelados, não duas pessoas nem clientes conectados.

O preflight reaproveita os métodos de Java do próprio candidato em um mundo **sintético** para detectar incompatibilidade das métricas e dos controles antes do servidor real. Após executar o script puro C/F anterior e materializar a cópia:

    python3 -B tools/fixtures/mine_cf_runtime/test_prepare.py "$BASE" "$PWD"
    python3 -B tools/fixtures/mine_cf_runtime/test_evidence.py
    python3 -B tools/fixtures/mine_cf_runtime/preflight_geometry.py "$SMOKE_JAVA" "$CLASSES_DA_PROVA_PURA"

Limitação: uma execução sintética e um AST correto não provam compilação com as dependências ou execução no Minecraft. Somente o terceiro JVM positivo, o log do segundo e a validação da evidência juntos aprovam esse gate de servidor. Não há alegação de cliente gráfico, multiplayer humano, FPS, evolução econômica jogável ou prontidão para release.
