# MineFlux 0.23.0 — equilíbrio

Base de referência: árvore da 0.22.0 `d9d4e0890a2e10b91a699fad7d291b7cc5bd5945`. O mapa, os saldos/saves, as tabelas de IDs, o acesso aos portais já comprados e as condições de cliente não mudam nesta rodada. Modificações são no código; nenhum save pessoal foi lido.

## Como interpretar

As simulações são comparações sob as mesmas hipóteses. Não são horas observadas no Minecraft, desempenho do computador, nem garantia de que a meta será atingida por todos. O modelo inicial da 0.22, rodado com 10.000 tentativas e 81 tentativas de quebra amostradas do poço Ferro, dá mediana de **205 FC** no primeiro recibo e P10/P90 de **161/254 FC**, antes de compras e sem deslocamento. O modelo simples de XP usa uma produtividade crescente suposta e serve só de referência de escala. O primeiro a medir FC ativos também deve separar a pausa de venda do tempo no poço; um aumento na velocidade simulada não comprova redução de atrito no cliente.

## Comparação reproduzível

`bash tools/compare_balance.sh` roda o mesmo simulador nas duas árvores com as mesmas sementes; recusa um SHA que não tenha a árvore da 0.22. A checagem também compara a saída do gerador no Nexus e nas oito salas/poços, com semente fixa no preenchimento. O novo ajuste não troca o mapa. Consulte a [matriz](MATRIZ_EQUILIBRIO.md) para cenários e limitações e [o desenho da economia](../ECONOMY_DESIGN.md) para números de custos e valores padrão.

Na matriz pareada de 256 amostras por cenário, FC por minuto simulado no Ferro de serviço segue **54,1**, com XP/min de **31,6 → 63,2**. Com perfil intermediário na Glacial: FC/min segue **4.850,6**, e XP/min sobe de **564,0 → 845,9**. No perfil veterano do Fluxo com novos padrões: **251.142 → 273.973 FC/min** e **1.409 → 2.114 XP/min**. Os perfis são especificações de teste, não grupos observados. O benchmark inicial citado acima usa outra definição de tempo e não é diretamente comparável ao FC/min da matriz.

A Cabeça de Varredura sozinha reduz de 9 para 3 candidatos por corte numa superfície cheia (incluindo o centro), enquanto a Vulcânica com área mantém 25 ou 49 conforme o nível do teste. Isso mede alvos possíveis, não ganhos reais. A venda de cartas permanece multiplicativa até 18×, incluindo 2×2×3 = 12×; acima disso recebe rendimento decrescente, com teto de 24×. A primeira Roda da Fortuna mantém o efeito de 25% e a janela pode chegar a 45% com evolução ou duplicatas.

### Magma: tempo de rodada faz parte da recompensa

O teste de abuso detectou que dar todo o reforço ao coletar as primeiras 24 unidades fazia sair e repetir superar uma rodada comum de Magma. O ajuste final paga a parte extra apenas no encerramento normal de uma rodada com câmara válida, sem aumentar o recibo de venda. Em 180 s, volta a entregar o máximo de 624 XP extras; não há extra antes de 90 s, e o valor a partir daí acompanha a proporção do tempo planejado. Rodada curta configurada precisa chegar ao fim; retomada de uma câmara perdida, morte, logout e chamadas repetidas não pagam esse extra. XP-base aceito durante a rodada continua com o jogador. Não há mudança de nível exigido nem de saldo retroativo.

Com perfil intermediário e 15 s de HUB assumidos, a política final ficou em **284,4 XP/min** na rodada completa, contra **247,9** ao sair com 24 unidades em busca cega, **164,2** com seleção idealizada de minério e **223,0** aos 90 s. No cenário veterano e nas duas premissas de ida/venda, as saídas curtas também ficam abaixo da rodada completa. O teste define suas hipóteses; não é prova de balanceamento em qualquer rota real.

## Aceite em jogo

- Mesmo PC, distância de renderização, versão e idioma, em dois mundos descartáveis equivalentes. Nenhum comando é necessário para jogar. Se o cliente não abrir, não substituir o teste por CI de servidor.
- Ferro: registrar os três primeiros recibos e tempo até ferramenta, mochila e Cristal, separando a escolha de compra do requisito de nível.
- Comparar ferramenta inicial, equipamento de área e alternativa de velocidade/corrente com mesmo tier, raridade, tempo no poço e alvos. Alterar uma variável de cada vez.
- Comparar dois decks de mesmo número de espaços em mina igual. Anotar o que muda em ações/cadência e a diferença de FC e XP, não só o fator exibido.
- Fazer Ferro normal, Amostra e Veia com pouca folga e com tempo sobrando. Falhar ou sair pelo menu não deve apagar a coleta normal, e uma opção não deve render mais em todos os cenários.
- Checar um mundo copiado com carteira, equipamentos, cartas, receitas e presets antigos; não baixar nível ou revogar mina já aberta.
