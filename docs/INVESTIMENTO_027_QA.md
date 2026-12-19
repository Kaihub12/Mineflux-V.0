# Investimento e build: roteiro de aceite 0.27

## Reproduzir no núcleo

`tools/InvestmentJourneyTest.java` usa a primeira venda, uma carteira sintética, as cotações reais da Oficina e os comparadores que alimentam as telas. O teste aplica as mesmas regras puras de ferramenta, módulo, Carta e preset que o servidor usa. Verifica valor exato e 1 FC de falta, compra separada de equipar, posse de esquema separada de instalar, efeito previsto comparado com a próxima rodada, recusas por limite ou revisão antiga, e leitura que não consome saldo, cartas, Sombra nem o preset. Não há leitura de perfil pessoal, nem um cliente NeoForge dentro da fixture.

## Venda → decidir → entrar de novo, no Minecraft

1. Em um mundo novo, complete Ferro, venda uma vez na Doca e anote saldo e recibo. Na tela de decisão, abra a Oficina, depois Cartas e presets, e feche sem confirmar nada. Saldo, picareta ativa, deck e slots devem continuar iguais. Para testar 1 FC de diferença sem alterar um mundo real, use uma cópia/fixture de servidor. Confirme que uma ferramenta inacessível não vira comprável só porque o saldo é suficiente.
2. Na Oficina, compare a ferramenta equipada com a primeira opção e alterne o nível exibido. Com saldo suficiente, compre a ferramenta e confirme que ela ainda precisa ser selecionada. Repita com um módulo: adquirir o esquema não o instala; instalar um esquema já possuído não cobra de novo. Compare os dois lados com escala da GUI pequena e os dois idiomas. Uma melhoria parcial da Oficina não é previsão de tempo, FC/min ou da build inteira.
3. No Curador, compare uma Carta com cópia livre em um deck cheio; depois tente uma que já está toda equipada. Compare, feche e reabra sem aplicar. Confirme que ordem, propriedade e quantidade não mudaram. Num pedestal com o deck cheio, o resgate deve guardar a carta em vez de substituir uma equipada. A prévia não confirma se o aspecto será Luz ou Sombra.
4. Numa cópia de um mundo avançado, alterne dois presets com a mesma ferramenta e módulos diferentes, depois um com outra ferramenta. Confira valores em teto, quando uma troca não melhorou uma métrica, e restrições de cópias/slots. Com uma Sombra pendente, a comparação não deve consumi-la. Só aplicar explicitamente deve trocar o conjunto; o saldo e o recibo anterior ficam iguais.
5. Entre na mesma mina usando a build aplicada. Confirme ferramenta, nível, módulos e deck na entrada. Para comparar valor, use o mesmo minério e a mesma produção de base; não confunda preço da mina, fortuna, procs, sinergias temporárias, bônus ou fluxo de extração com os números estáticos. Se houver divergência, registre perfil de desempenho, escala, módulo, deck, mina e a condição ajustada no servidor. Não modifique seu mundo original.

Cliques, sincronização cliente/servidor, legibilidade e conferência de uma sessão real continuam pendentes até executar esses passos no cliente.
