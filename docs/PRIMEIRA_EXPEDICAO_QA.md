# Primeira Expedição: verificações da 0.25

## Reproduzir antes de integrar

Use Java 21 em um checkout com histórico completo:

```sh
bash tools/test.sh
bash tools/compare_balance.sh b4c22654abca58069f0a42d4cc021f773a7b66bb 64 first-expedition
```

- O comparador usa a árvore publicada da 0.24.0. Compara a última escrita de cada célula, inclusive ar explícito, no Nexus e nas oito salas/poços, com a mesma semente. Compara a matriz econômica e uma primeira venda sintética: coleta sem e com bônus fixo, recibo que só liquida uma vez, saldo resultante, mochila no limite e requisitos independentes de nível/FC para Cristal.
- A comparação exige que a configuração, as tabelas de economia/progressão e o codec e armazenamento do perfil permaneçam iguais. Não lê arquivos de mundo ou de jogador.
- A CI continua exigindo build NeoForge, JAR validado e três inicializações de um save sintético separado para cada origem v29, v30, v31, v32, v33 e v34. O Nexus continua na v35 e as minas na v9. No ensaio v34, o codec real precisa ler e regravar um perfil sintético no formato antigo, preservando saldo, portal já aberto, nível/XP/pontos e recibo vendido. Também continuam exigidas a validação dos estados de bloco das oito minas e a ida e volta real do pacote de recibo.

## O que ainda precisa do cliente aberto

1. Num mundo novo, encontre o destino indicado com as mãos vazias e com um item na mão. Passe pelo pavilhão, pelos três pedestais e pelo portal Ferro. Tente cada clique pelas duas mãos; um clique deve fazer uma ação, e um pedestal não deve roubar o clique perto de uma vitrine ou balcão.
2. Na Ferro, quebre blocos, veja a orientação de fase, termine, volte, venda e siga o próximo objetivo. Repita a venda com saldo insuficiente e com saldo suficiente para a mochila; veja se o preço e o faltante refletem o servidor. Confira as duas travas de Cristal antes de liberar; depois confirme que um portal comprado não trava ao gastar.
3. Abra recibo, mapa, opções e escala de GUI pequena. Confira que o guia não sobrepõe botões, não confunde a direção do minimapa e só reaparece na fase certa. Repita com interface em português e em inglês e visão de 4 e 8 chunks.
4. Confirme a rodada normal, a saída e o retorno sem comandos. Se puder, desconecte com uma rodada concluída e venda pendente; ao retornar, liquide uma vez e confirme o saldo. Faça a inspeção de perfil e construções numa cópia do mundo antigo, nunca no original.

Esses passos dependem de renderização, colisão real, eventos cliente/servidor e do save em uso. O modelo do mapa e os testes sintéticos não comprovam legibilidade, desempenho, nem o que está no mundo de um jogador.
