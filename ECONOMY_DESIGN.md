# MineFlux — desenho econômico

## Contabilidade de referência

A mochila aceita recursos até a capacidade da rodada; a venda liquida um recibo por ID e o perfil grava o saldo junto da baixa. Os fatores de venda de mina, equipamento, cartas, progressão e sinergia ficam congelados na entrada. `Economy.totalMultiplier` compõe os fatores multiplicativamente sem teto artificial abaixo de `Double.MAX_VALUE`; o pagamento final satura em `Long.MAX_VALUE`. Duas cópias de 2× e uma de 3× produzem 12×: um subtotal de 100 FC liquida 1.200 FC antes de outros fatores.

## Curva aplicada na v0.11.0

O custo da evolução de índice n é `ceil(P₀ × 1,65ⁿ)`, com n iniciando em zero. A taxa 1,65 já era usada nas melhorias de progressão; agora é compartilhada por melhorias da mochila, ferramentas e árvore. Valores de partida preservados: 250 FC para a mochila e o preço-base do item para ferramenta. Por exemplo, mochila: 250, 413, 681 FC; Picareta Industrial: 120, 198, 327, 540 FC. Preços de venda e custos para adquirir a ferramenta permanecem iguais.

## Evidência e limites do modelo

`tools/EconomySim.java` amostra blocos do poço real gerado por `MineLayout.fillPit` e resolve recibos usando `MiningRound`, preços, XP e recompensas do núcleo. O caso inicial usa 10.000 cenários de três rodadas, 128 espaços, 180 s por rodada e nenhuma fortuna, carta, ferramenta evolutiva ou melhoria comprada. O volume de 27 tentativas/min deriva da hipótese de 45 blocos/min a velocidade 1,0 multiplicada por 0,60 da ferramenta de serviço; é modelo, não medição. O modelo aplica drops vanilla simplificados para carvão, cobre (2–5), ferro e ouro; não inclui precisão de mira, deslocamento, tempo de retorno/venda, configuração customizada, latência ou raridade.

Resultados do cenário: 42,31% dos blocos do poço têm drop valorizável; volume aleatório vale em média 2,54 FC por acerto. O alvo perfeito apenas em minérios valorizáveis teria 6,01 FC/acerto e 1,74 unidades/acerto, limite superior que ignora tempo de busca. No cenário aleatório, a média foi 59,86 unidades aceitas e 206,36 FC por recibo, ou 68,79 FC por minuto ativo. O recibo da primeira rodada teve P10 161, mediana 205 e P90 254 FC. Nenhuma mochila inicial lotou. A Picareta Industrial ficou acessível após uma rodada em 99,45% dos cenários; o pacote de cartas após até duas em 99,99%; a melhoria da mochila após até duas em 99,97%; a primeira melhoria da árvore após até três em 100%. Custos são avaliados separadamente desde saldo zero, antes de debitar outra compra. Isso apoia preservar os custos iniciais e aplicar crescimento apenas a evoluções repetidas; resultados reais exigem playtest.

| Fonte ou gasto proposto | Momento da operação | Controle |
|---|---|---|
| Crítico e combo | Na coleta autorizada, antes do limite da mochila | Registrar o adicional aceito uma vez e excluir quebras derivadas do gatilho |
| Módulos v0.13 | Na entrada, junto do deck e do equipamento | Congelar velocidade/critério de coleta no estado da câmara e fator de venda no recibo; nenhuma troca altera uma rodada aberta |
| Minas dinâmicas v0.14 | Ao quebrar manualmente um bloco no setor ativo de Cristal ou Magma | Alterar somente a velocidade de quebra (+20% / -15% por até 12 s); não modificar preço, drop, capacidade, duração ou recibo. Medir efeito no rendimento em playtest |
| Contratos e maestria | Ao validar o objetivo e registrar o resgate | Separar recompensa de contrato e subtotal do recibo |
| Automação | Ao executar a preparação solicitada | Debitar custo e efetivar resultado juntos, com identificador único |
| Ascensão | Na transição confirmada e sem recibo aberto | Persistir fechamento e recompensa do ciclo na mesma transação |

Em playtest, comparar mineração por volume, precisão e valor com o mesmo tempo, nível e investimento. Medir renda por minuto, capacidade ociosa, frequência de mochila cheia e rodadas até a próxima compra. Se uma estratégia dominar todas as minas, ajustar primeiro a condição que a favorece. Testar extremos de cópias, níveis e ciclos, com saturação antes da conversão numérica; incluir mochila cheia, reconexão e dupla venda. A aceitação exige saldo monotônico na venda, nenhum pagamento repetido, fator congelado e ausência de valores negativos por estouro.
