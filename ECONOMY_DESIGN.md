# MineFlux — desenho econômico

## Contabilidade de referência

Na v0.9.10 a mochila aceita recursos da rodada. A venda liquida um recibo por ID. O perfil grava saldo e baixa juntos. Os fatores de venda de equipamento, cartas e progressão ficam fixados na entrada. A composição passa por `Economy.totalMultiplier`, com teto de 10¹². Duas cópias de 2× e uma de 3× produzem 12×. Para um subtotal de 100 fluxcoins, isso significa um recibo de 1.200 antes de outros fatores.

## Propostas para a curva

Modelar o preço da melhoria de índice n por família como arredondamento para cima de P₀ × rⁿ, com n começando em zero e r maior que um. Calibrar P₀ e r por simulação usando os preços da versão jogável como referência. Medir o custo em rodadas pela divisão do preço pela renda mediana líquida. Como alvo inicial de ensaio, a primeira compra deve caber em até três rodadas de Ferro com equipamento gratuito. Os coeficientes e esse alvo estão sujeitos a playtest.

| Fonte ou gasto proposto | Momento da operação | Controle |
|---|---|---|
| Crítico e combo | Na coleta autorizada, antes do limite da mochila | Registrar o adicional aceito uma vez e excluir quebras derivadas do gatilho |
| Conjunto e módulos | Na entrada, junto do deck e do equipamento | Identificar origem e destino do fator. Aplicar um bônus de conjunto uma vez por limiar |
| Contratos e maestria | Ao validar o objetivo e registrar o resgate | Separar recompensa de contrato e subtotal do recibo |
| Automação | Ao executar a preparação solicitada | Debitar custo e efetivar resultado juntos, com identificador único |
| Ascensão | Na transição confirmada e sem recibo aberto | Persistir fechamento e recompensa do ciclo na mesma transação |

Comparar mineração por volume, precisão e valor com o mesmo tempo, nível e investimento. Medir renda por minuto, capacidade ociosa, frequência de mochila cheia e rodadas até a próxima compra. Se uma estratégia dominar todas as minas, ajustar primeiro a condição que a favorece. Simular extremos de cópias, níveis e ciclos, com saturação antes da conversão numérica. Fazer o ensaio incluir mochila cheia, reconexão e dupla venda. A aceitação exige saldo monotônico na venda, nenhum pagamento repetido, fator congelado e ausência de valores negativos por estouro.
