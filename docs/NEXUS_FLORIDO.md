# Nexus florido · 0.35.0-garden.2

Candidata para teste baseada em fbde111 (0.35.0). Minecraft 1.21.1, NeoForge 21.1.244, Java 21. O Nexus migra do layout 35 para o 36. Use uma cópia do save e a mesma versão nos dois lados do multiplayer. Não abra o mundo migrado na versão antiga. Para voltar, restaure a cópia.

## Entregue no código

- Oito ilhas arborizadas, dois jardins suspensos menores, coníferas nas encostas, galhos apoiados nos arcos, lanternas, veios de ametista, piso e ondas de luz ligadas à chegada. Sem shader obrigatório.
- 46 estações e três pedestais com peças próprias. São 43 tipos de bloco, 12 com uma segunda pose, e 23 texturas de materiais. Modelos estáticos sem entidades adicionais. O servidor aciona a pose por 12 ticks após a ação aceita.
- Migração por diferença de células com máscara v35. Da v35 para a v36, 31.253 adições, 1.742 substituições e zero remoções no mapa de referência. A comparação não garante a integridade de todos os saves reais.

## Auditoria e trabalho restante

| Área | O que mudou | Próxima verificação ou implementação |
|---|---|---|
| Chegada e reator | Bússolas, piso de pétalas, brilho sincronizado e copas | Conferir de dia e à noite, nos três níveis de partículas e no modo mínimo. Validar o FPS, os quatro blocos de passagem e a visão do cristal. |
| Doca | Minérios duplicados substituídos por balança, mochila, impressora, cofre, álbum e árvore de talentos. Gavetas e suprimentos laterais. | Testar os seis balcões sem nomes, conferir alcance e orientação. Evoluir o interior com estoques, áreas de descanso e sinais de uso. |
| Oficina | Bigorna, encaixes, seis suportes com garras e resposta sonora | Testar as duas bancadas, a orientação das ferramentas e os sons no cliente. Incluir desgaste e trabalho em andamento. |
| Arquivo | Molduras por raridade e três oráculos | Conferir a carta sobre a moldura, o sorteio, o custo, a escolha e o bloqueio por rodada. Validar os três losangos do acesso. |
| Galeria | Oito chaves de portal na coluna de consulta | Conferir gatilhos, acessibilidade sem cor e distinção à distância. Criar um relevo próprio por destino além das cores e marcas de contagem. |
| Santuário e ambientação | Encostas e jardins no entorno | Aprofundar o interior do santuário e as áreas sociais. Dar pictogramas próprios às seis runas de história. |
| Minas e outros ambientes | Sistemas e geradores preservados | Auditar as oito minas em primeira pessoa. Planejar linguagem regional, interiores, ferramentas e rotas de retorno. Ainda não foram redesenhadas. |

## Antes da integração

1. Aguardar CI verde do commit candidato. Compilação local, validação do JAR e 53 programas de teste em Java passaram. A execução local usou o equivalente PowerShell de tools/test.sh. Os testes detectaram inicialmente cobre proibido, invasão da silhueta e uma linha de visão bloqueada. Os três foram corrigidos.
2. Testar migração real, reabertura, inventários e edições dos jogadores em cópias de saves. O teste de grade cobriu as revisões 29 a 35. O servidor dedicado ainda precisa ser validado.
3. Abrir a candidata com dois clientes sem shaders. Conferir logs de modelos, texturas, colisão, orientação, sincronização e retorno ao repouso. Medir FPS e tempo de tick. A validação automatizada não substitui essa etapa.
4. Fazer um teste sem HUD, textos ou hologramas. Pedir a jogadores novos que vendam minério, consultem um recibo, troquem de ferramenta, abram o álbum e encontrem uma mina. Registrar onde erram antes de remover qualquer texto. Os textos atuais continuam disponíveis.
5. Gerar novamente os modelos com python tools/bake_atelier.py após mudanças nas peças. Validar todas as posições com NexusBloomTest, NexusDistrictsTest e HubRouteQA. Não integrar à main sem CI aprovada.
