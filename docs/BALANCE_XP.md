# Ritmo de XP e fechamento de Magma

A recalibração altera apenas a XP futura de unidades aceitas na mochila. Os níveis exigidos, o XP restante guardado no perfil, os nós, os pontos, as moedas por nível e as condições de compra não são recalculados. Subir de nível mais cedo pode antecipar as FluxCoins da recompensa existente; não há novo prêmio monetário.

## Magma

- A coleta aceita paga 7 XP por unidade e conserva os multiplicadores de XP da rodada.
- Um fim normal com câmara ativa (saída física, pedido no menu ou limite de tempo) pode conceder, uma vez, o reforço de até 26 XP por cada uma das primeiras 24 unidades aceitas. O reforço não multiplica com cartas e não aumenta acima de 24 unidades.
- Em sessões previstas para 90 s ou mais, nada é pago abaixo de 90 s. A partir daí paga-se a fração `duração registrada / duração planejada` do teto, arredondada para baixo. No padrão de 180 s e com 24 unidades, 89 s = 0, 90 s = 312 XP e 180 s = 624 XP. Se o servidor configurar menos de 90 s, só a duração normal completa dá o crédito.
- O fim lê a duração fechada do mesmo recibo, limitada pelo relógio da rodada. Reconexão, morte, resgate, venda e reabertura de recibo não concedem o reforço. O XP e o recibo fechado são persistidos juntos, antes de voltar ao Nexus.

O tempo é o da sessão contínua, não uma medição de cliques. O limiar evita prêmio para saídas rápidas; a proporção evita concentrar todo o prêmio no primeiro segundo elegível. O cenário sintético de 180 s mede ritmo de XP, não dinheiro ou tempo total com inventário, deslocamento e compra de portais. A aceitação no cliente e o desempenho com cartas e ferramentas continuam pendentes de playtest.
