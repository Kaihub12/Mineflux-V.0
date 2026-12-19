# Extração no Ferro: roteiro de aceite 0.26

## Núcleo

`tools/ExtractionJourneyTest.java` combina o relógio real da mina, a janela de adesão, dois minérios gerados, os degraus/contorno e o gatilho físico da saída com a liquidação do recibo. Verifica que a sugestão não decide pelo jogador, que o HUD acompanha a fase do contrato e que só a saída física válida antes do prazo dá o extra. Terminar pela interface ou perder o contrato não apaga a produção nem recalcula o valor base. Não simula jogador, cliques, pacotes ou colisão do cliente.

## Cliente real, em mundo novo ou cópia

1. Entre no Ferro com mochila aberta para coleta. Antes do aviso, confirme que continuar é possível e que a saída não é forçada. Volte ao indicador de extração com mochila cheia e, em outra tentativa, perto do cronômetro zerar. Em ambos os casos confira texto, orientação e que a indicação não completa a rodada sozinha.
2. No aviso da Veia, agache com a ferramenta de serviço e interaja na borda. Minere manualmente dois minérios nativos do quadrante indicado durante o pulso. Confira a diferença entre “em curso” e “estabilizada”, inclusive com a GUI pequena.
3. Em uma rodada estabilizada, suba e atravesse a saída física antes do relógio acabar. O recibo deve listar a venda base e o extra da Veia. Venda uma vez na Doca e compare o saldo antes/depois com o valor exibido.
4. Repita estabilizando e fechando pela interface; o recibo deve manter a venda base e não creditar o extra. Em outra tentativa, aceite e deixe passar o pulso sem completar; o HUD não deve pedir saída pelo contrato vencido e o que já entrou na mochila pode ser vendido.
5. Teste no limite do relógio e volte à Doca após desconectar com recibo pendente. Confira que o recibo continua com o mesmo ID, recursos e valor, e que repetir a venda não muda o saldo. Sessão abandonada, menu e morte não são saídas físicas. Compare também com a Amostra Estratificada: o selo dela não é extra financeiro nem sinal de Veia estabilizada.

Legibilidade, colisão, navegação por teclado e sincronização real dependem de Minecraft/NeoForge em execução; não são aprovados por este teste puro.
