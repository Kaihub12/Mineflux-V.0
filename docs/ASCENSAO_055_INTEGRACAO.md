# 0.55.0 — Ascensão Suprema (pré-integração isolada)

Não é release. Esta entrega preserva o checkpoint 0.54 testado como ancestral e o SHA histórico oficial 0.53. Checkpoint interno 0.54 verificado: commit `c7d00d94da22a7b35e10d2b362019dc84d0c7e47`, tag `qa/mineflux-0.54.0-verified`, CI da branch exata [51651314998](https://github.com/Kaihub12/Mineflux-V.0/actions/runs/51651314998) (todas as etapas aprovadas), gate de tag 51665254317. JAR 10.176.978 bytes, 1.681 entradas ZIP únicas, CRC/manifesto/versão conferidos e SHA-256 `ba2a243af49913d51eb384b8a86108564c7bd1be95f6dae55beb2de10c882037`. Sem release pública 0.54; distribuição conjunta exclusivamente na 0.55 após CI integral. Cliente gráfico, FPS, duas pessoas reais e launcher Windows permanecem pendentes. Protocolo 41, após o 40 da 0.54; painel /mf em frente separada.

## Entregas técnicas
- Arena do Santuário reutilizada, três pactos, cinco defesas, doze especializações/elegibilidade, três selos e fuga. Reconhecimento separado no NBT, sem moedas, XP ou itens duplicados. A entrada inválida e lease de visitante foram corrigidas. Não modifica geometria, progressão antiga ou save pessoal.
- Guardiões têm poses distintas de defesa/leitura/fuga, símbolos físicos privados, incluindo Espelho e Caçador reforçados após revisão independente. Preserve assets antigos e movimento reduzido.
- Recepção privada da Ascensão captura ticket imutável com conexão/mundo/objeto do jogador publicado na thread do jogo; antes de aplicar, reconcilia e invalida callback antigo. Não acessa ctx.player() na thread de rede. Estado ARM/ACTIVE e terminal é reenviado a cada 5 ticks sob mesma lease; sem repetir concessões. Mensagem explica que ALL/Estalo exige selecionar até três Joias ou nenhuma, sem alterar seleção.
- Titã customizado (345 cubos incluindo palco), Manopla e seis cores. Projeção pessoal só se usuário instalar pacote próprio local na pasta config/mineflux/projection-video.zip, sem áudio ou rede; modelo padrão funciona sem pacote. O JAR não contém mídia do usuário ou fixture sintética. Gate rejeita arquivos de mídia/arquivos compactados no JAR.

## Provas executadas na bancada
- tools/test.sh cumulativo exit 0: 25087 verificações de núcleo e 33 estratégias; 70128 de regras; 762 entradas fracionárias; 30 cenários/387 estados de poses; 14 testes de geração/identidade da recepção. Sem teste gráfico, sem humano.
- 1994 pares PT/EN, chaves e placeholders; parser Java de 40 unidades editadas antes do gate de jornada (e parser separado da fixture de jornada). Parser não equivale a compilação NeoForge.
- Projeção: 21219 voxels reais, 240 células vazias, 128 raios; 120/120 por perfil de detalhe, 275/275 raios do painel sem oclusão e nenhum contato indevido da curva real. Limites 4050/2772 quads. Geometria estática, não FPS.
- Atlas compilou as oito classes isoladas do projetor nas APIs reais 1.21.1/NeoForge 21.1.244; 360 reinícios sintéticos em heap 64 MiB. Nina verificou 24 asserts com CompoundTag real. A árvore inteira ainda não compilou no runtime NeoForge.

## Gates pendentes
- Integrar, executar e validar Gradle, JAR/manifesto, regressão de Estalo, Prova, Guardian/Santuário/8 minas e Nexus, NBT real no Gradle, migrações, lease/visitantes e jornada física sem poderes em servidor dedicado. Executar migração direta 0.54 oficial → 0.55 em cópia, sem substituir arquivo do jogador. Confirmar ausência de mídia pessoal no Git/JAR.
- Cliente gráfico, capturas dos guardiões/manopla/altar, duas contas humanas, desempenho PC fraco, instalação/update Windows. Não declarar estável sem critérios aplicáveis.
- Painel /mf completo e TESTES está em desenvolvimento separado; não confundir com esta integração. Incluir em versão posterior após testes reais, sem reutilizar protocolo.
