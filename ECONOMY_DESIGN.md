# MineFlux — desenho econômico

## Contabilidade de referência

A mochila aceita recursos até a capacidade da rodada; a venda liquida um recibo por ID e o perfil grava o saldo junto da baixa. Os fatores de venda de mina, equipamento, cartas, progressão e sinergia ficam congelados na entrada. `Economy.totalMultiplier` compõe os fatores multiplicativamente sem teto artificial abaixo de `Double.MAX_VALUE`; o pagamento final satura em `Long.MAX_VALUE`. Duas cópias de 2× e uma de 3× produzem 12×: um subtotal de 100 FC liquida 1.200 FC antes de outros fatores.

## Vazão das rodadas e custos finais (0.23)

A primeira melhoria de mochila permanece em 250 FC, com 128 espaços iniciais, +96 por melhoria e o multiplicador por tier existente. Ferro → Cristal permanece em 500 FC, além da condição de nível. O modelo de saldo por venda deixou espaço para escolher guardar para Cristal ou antecipar a mochila, sem antecipar artificialmente o nível nem depreciar a Veia Instável.

Ajuste limitado aos padrões de fim de jogo:

| Mina | Desbloqueio anterior | Novo padrão | Fator de venda padrão |
|---|---:|---:|---:|
| Abissal | 250.000 | 225.000 | 2,25 (igual) |
| Cósmica | 1.250.000 | 1.000.000 | 2,50 (igual) |
| Fluxo | 7.500.000 | 5.500.000 | 2,75 → 3,00 |

Esses padrões valem para chaves ausentes ou configurações novas. Mundos/servidores com valores já gravados continuam usando esses valores, mesmo que coincidam com a antiga configuração de fábrica. Se o administrador decidir adotar o novo balanceamento em mundo existente, altere apenas as chaves `unlockCost` nas seções `abyssal`, `cosmic` e `flux` do arquivo **de configuração de servidor do MineFlux**, e opcionalmente `multiplier` na seção `flux`, com o servidor/mundo fechado e cópia da configuração. Não é necessário reiniciar saldo, nível, mapa, preços de minérios ou desbloqueios. Recibos e rodadas já gravados mantêm o valor/fatores registrados.

### Benchmark reproduzível

`tools/RoundEconomySim.java` usa 2.048 provas por cenário, oito sementes de poço de `MineLayout.fillPit` e a mesma amostra de posições e quantidades antes/depois, com recompra da mochila simulada nas primeiras rodadas. Amostra sem reposição; 27 ou 45 tentativas por minuto de uma sessão fixa de 180 s, (sem mirar minérios). Aproxima drops base e Fortuna II e aplica capacidade e pagamento reais de `MiningRound`. Não mede latência, tempo de venda/rota, resistências, busca visada de minério, bônus de nível, compras intermediárias, módulos, ataques derivados, eventos/carta/sinergia, habilidade ou renda de jogador real. Venda hipotética ×4 no caso especializado é sensibilidade, não uma build demonstrada.

- Serviço a 27/min em Ferro: média 66,2 FC/min (só tempo ativo), recibo mediano 199 FC (P10–P90: 154–245), sem uma mochila inicial cheia no ensaio. Cristal custa a mediana de 3 rodadas apenas por venda, ou 4 priorizando mochila (P90 de 5 com mochila). A 45/min, as medianas são 2 e 3. Ganhos de nível e condição de XP não entram nessa conta.
- A 45/min, mochila 2, sem Fortuna, Cósmica fica em 10.415,7 FC/min e Fluxo passa de 16.528,0 a 18.030,5 nessa mesma hipótese. Com Fortuna II, o limite de capacidade (95,2% das amostras de Fluxo cheias, contra 0% da Cósmica) fazia a média de Fluxo ficar **abaixo** da Cósmica: 17.508,2 contra 18.227,9 FC/min. Passa a 19.099,8 sem mudar a caixa nem os minérios; ainda há maior dispersão e o P10 de Fluxo não supera o da Cósmica.
- Com Fortuna II e mochila 2, as rodadas equivalentes para Abissal/Cósmica/Fluxo são 14→13, 34→27, 138→101. Com mochila 5 e o fator hipotético ×4, são 3→2, 7→6, 28→21, e Fluxo rende 100.773,2→109.934,5 FC/min ativo. São razões entre custo e recibo mediano da mina imediatamente anterior, de saldo zero, não previsões de tempo de campanha.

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
