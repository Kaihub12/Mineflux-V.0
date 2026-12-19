# 0.31.0 · Aceite de Cartas em Campo

## O que já é verificável em Java

`bash tools/test.sh` executa `ArcanaFieldJourneyTest`. A fixture usa os três pedestais da planta e o sorteio ponderado real, com semente fixa. Procura uma oferta com Mago, Roda e Carro; cada escolha é um cenário alternativo do **mesmo primeiro pacote**, não três cartas ganhas de uma vez. Clica-se apenas após a revelação no contrato lógico, e a prévia não consome opções, equipa ou cobra. O sorteio real em jogo não é obrigado a oferecer essas cartas.

| Cenário sintético | Evidência |
| --- | --- |
| Mago em Luz | Quatro ferros continuam quatro ferros. O fator de carta salvo passa de 1× para 2× e o recibo de exemplo, de 24 para 48 FC. A venda exige o recibo correto no Nexus e só é creditada uma vez. Retirar a carta ou mudar o preço depois não recalcula aquele recibo. |
| Roda da Fortuna em Luz | Alterna aceleração e coleta na fronteira real de 30 segundos, sem os dois efeitos ao mesmo tempo. Quatro unidades geram 24 FC na janela de velocidade e uma amostra de cinco unidades aceitas gera 30 FC na janela de coleta. Para uma unidade, o acréscimo fracionário pode arredondar para cima ou não; o fator de venda permanece 1×, sem uma linha de “prêmio da Roda”. |
| Carro, em Luz e em Sombra | A aceleração de base no exemplo em Luz é 1,3×. A cópia em Sombra continua no álbum, mas o deck congelado da rodada perde essa passiva e a velocidade sofre a penalidade temporária existente. A penalidade termina no prazo, sem restaurar a passiva ao deck já congelado. Nenhum caso inventa FC no recibo. |
| Estrela e Sol em deck avançado | Com uma única habilidade, mudar seleção não faz nada. Com duas, a troca não gasta energia nem reinicia a recarga individual. Após gastar energia na Estrela, o Sol selecionado pode ainda não estar pronto. Indicador que pertence a outra rodada não pode orientar uma ativação. |

O teste usa os modelos de carta, atributos, escala de coleta, recibo e o interpretador do HUD. As amostras isolam efeitos e mantêm constantes os demais multiplicadores. Não são testes de FPS, golpes/loot em Minecraft aberto, protocolo, efeitos gráficos, geração de um mundo real ou saldo de jogador. A autorização de coleta, ativação e venda continua no servidor. A CI executa à parte a build, o JAR, as seis migrações sintéticas e a conservação de geometria, economia e formato de save.

## Roteiro de aceite no Minecraft

Use o JAR candidato em Minecraft 1.21.1/NeoForge 21.1/Java 21, mundo descartável e mesma versão no cliente e servidor. Não são necessários comandos. C/B/Shift+B/R abaixo são os atalhos padrão; se foram remapeados, confira as legendas.

1. **Pavilhão.** Em perfil novo, mire no pedestal lateral e depois no central. Abra o pacote gratuito; tente escolher antes de terminar a revelação. Depois, leia cada prévia e escolha uma única carta. Confira qual entrou no deck ou apenas foi guardada se o deck já estava cheio. Compare posse e deck pelo Álbum (C) sem que a prévia consuma opções ou cobre.
2. **Passiva e condição.** Em duas expedições de Ferro, compare uma carta de multiplicador de venda e outra que dependa de coleta, ciclo, chance ou contexto. Se aparecer Roda, confira as fases sem atribuir a ela um prêmio em FC: conte as unidades aceitas. Se aparecer só Carro, compare a aceleração sem esperar valor extra no recibo. Observe Luz e Sombra só quando o jogo anunciar cada uma; a escolha não garante Sombra.
3. **Atalho só quando fizer sentido.** Teste B com carta exclusivamente passiva (nenhuma ação manual), com um poder e, em perfil de teste avançado, com dois poderes elegíveis. Alterne com Shift+B e confirme seleção sem gasto, depois acione explicitamente. Registre energia, recarga, câmara, ferramenta, espaço e alvo conforme aplicável. A ausência de um aviso de “pronto” não quer dizer que a passiva esteja desativada.
4. **Recibo e Doca.** Volte após coletar e abra R. Confira separadamente unidades históricas, fator de carta, sinergia quando houver e total final. Bônus físico de Veia não é bônus de Arcano. Compare duas tabelas de preço de teste ou mude o deck depois da rodada: o histórico não deve ser recalculado. Faça a venda uma vez e reabra o mesmo recibo; não repetir crédito.
5. **Leitura e reconexão.** Em português e em inglês, teste janela pequena, minimapa desligado, placar lateral e teclado sem mouse. No HUD, o rótulo de condição não pode virar promessa de ganho ou de tecla; ao sair da câmara ou reconectar, nenhum indicador atrasado deve vazar para outra rodada. Registre os casos com captura de tela e o ID/estado da sessão, sem dados de perfil pessoal.

A tabela acima ainda depende de aceite gráfico. Para comparar um save existente, use somente uma cópia: confirme saldo, recibos, deck, slots e cartas antes e depois.
