# Ritmo da mineração · MineFlux 0.37.0

## O que acelerava a evolução

Na versão 0.36.0-living.3, o primeiro ponto de Poder já podia transformar a picareta de serviço em um corte de **nove alvos**. Bastavam 210 XP para o nível 2, ou 53 unidades aceitas em Ferro sem bônus. O cálculo somava 1 ao raio antes de aplicar o bônus de 5% e arredondava para cima. Com raio inicial zero, o resultado era `ceil(1,05) − 1 = 1`. O mesmo problema criava uma corrente sem Extrator. Ao somar a Varredura, o quadrado chegava a 25 alvos.

A simulação isola esse erro na Mina de Ferro. O cenário antigo usa o corte de 3 × 3 após voltar com nível 2. O atual mantém um alvo mesmo se o perfil antigo já tiver Fratura I. Os dois começam no nível 1. As taxas são do período com o talento e os tempos vão do início até o retorno ao Nexus com nível 5 ou superior.

| Ritmo de referência | XP/min antigo | XP/min atual | Minutos até nível 5 antes | Minutos até nível 5 agora |
|---|---:|---:|---:|---:|
| 30 tentativas/min | 269,3 | 42,0 | 14,42 | 48,89 |
| 45 tentativas/min | 346,4 | 63,2 | 10,81 | 33,06 |
| 60 tentativas/min | 404,6 | 84,6 | 8,57 | 25,10 |

A 45 tentativas/min, a vantagem antiga era de **5,48 vezes em XP/min**. A mochila de 128 espaços encheu nos 256 poços do cenário antigo. Com um alvo, a média foi de 53,4 itens. A venda caiu de 297,6 para 54,1 FC/min nesse recorte. O jogador que já minerava com um alvo mantém a mesma XP e o mesmo preço por recurso.

O ensaio usa 256 poços por cenário e reamostra 65.536 percursos pareados com reposição. O ritmo de referência antecede o fator de quebra 0,60 e a dinâmica da mina. Cada rodada dura até 180 s e inclui 6 s de entrada e 8 s de saída. O modelo soma mais 24 s no Nexus. Usa alvos sorteados, corte horizontal, sem repetição de blocos, cartas, outras compras ou tempo extra por vizinho. As hipóteses de 3 e 25 alvos do simulador comparam somente geometria. A picareta de serviço não aceita módulos. Esses números são estimativas, e o tempo individual depende de mira, rota, ferramentas, mochila e servidor.

## Como conferir seu ritmo

No Nexus, abra **M → Árvore e melhorias → Ritmo** ou fale com a Mentora de Talentos. As barras comparam as últimas cinco rodadas desta conexão. A mais recente fica no topo. A taxa divide a soma de XP pela soma dos segundos registrados nos recibos. A conta usa a XP sincronizada pelo servidor e inclui mudanças de nível e eventual reforço de Magma.

O painel projeta o próximo nível e o próximo requisito de nível das minas após acumular pelo menos 30 segundos em rodadas encerradas e ganhar XP. A estimativa usa o tempo na mina, incluindo esperas. O trajeto no Nexus e o saldo para comprar portais ficam de fora. O histórico é local, se perde na desconexão e não se repete ao vender ou reabrir um recibo.

### Onde o ritmo muda

| Objetivo | XP acumulada desde o início | Rodadas de referência a 27 tentativas/min | A 45 tentativas/min |
|---|---:|---:|---:|
| Nível 2 · primeiro ponto | 210 | 1 | 1 |
| Nível 5 · Cristal | 1.980 | 9 | 6 |
| Nível 12 · Magma | 20.460 | 34 | 30 |
| Nível 20 · Glacial | 87.780 | 127 | 106 |
| Nível 30 · Radioativa | 286.230 | 272 | 236 |

Esta segunda tabela vem de `ProgressionPaceTest`. Cada tentativa já representa um bloco amostrado. São rodadas de 180 s com 128 espaços, acesso à próxima mina por nível, sem preço de portal, equipamentos, cartas ou deslocamento. A simulação de Ferro acima aplica o tempo de quebra e retorno, por isso os cenários têm durações diferentes.

O trecho de Magma até Glacial consome 76 rodadas de referência a 45 tentativas/min, enquanto a chegada a Magma consome 30. Magma tem menos unidades por bloco e depende do [reforço de encerramento](BALANCE_XP.md). Vale medir esse trecho com equipamento antes de ajustar a curva global. Para os próximos níveis, a XP acumulada necessária é 667.680 no nível 40, 1.292.130 no nível 50 e 2.219.580 no nível 60.

## Como liberar a quebra múltipla

- **Varredura** exige 100 quebras manuais que tenham colocado recursos na mochila com a ferramenta escolhida. O esquema custa 900 FC uma única vez. Cada ferramenta precisa atingir a própria meta. Evoluir com dinheiro, usar um poder ou quebrar um vizinho automaticamente não soma quebras manuais. A Oficina mostra a contagem. Um módulo instalado antes da atualização continua salvo e volta a valer na próxima entrada após a meta.
- **Poder** exige equipar a Vulcânica ou o Extrator Abissal para aprender os talentos. A primeira opção exige nível 12, Magma, mochila 2 e 1.550 FC. O Extrator exige nível 22, Magma, mochila 4 e 3.400 FC. A trilha mantém as dependências e os custos em pontos. Talentos antigos continuam aprendidos.
- **Vulcânica** corta 5 a 9 alvos conforme o nível da ferramenta, contando o centro. O corte começa pelos quatro vizinhos em cruz. Varredura soma dois alvos ou faz uma linha de três nas outras ferramentas. A Torre soma até quatro alvos na Vulcânica. Os talentos de área dão chance acumulada de até 28% de atingir mais dois. Erupção pode somar dois. O corte tem teto de 13.
- **Extrator Abissal** segue de 4 a 12 vizinhos do mesmo minério. Os Enamorados acrescentam até quatro. Os talentos de corrente dão chance acumulada de até 45% de incluir mais dois. Colapso Abissal pode somar seis.
- Corte, corrente, O Diabo e A Lua compartilham um **limite de 18 posições secundárias distintas** por golpe. A detonação alcança só as seis faces vizinhas. O servidor continua verificando limites do poço, resistência e espaço na mochila. Os poderes ativados com energia conservam o alcance e a recarga.

## Reprodução com JDK 21

Na raiz do projeto, execute o ensaio completo com as sementes fixas.

```sh
javac -encoding UTF-8 -d build/cut-pace src/main/java/br/com/mineflux/core/*.java tools/BalanceMatrix.java tools/CutPace.java
java -Xmx384m -cp build/cut-pace CutPace 256
bash tools/test.sh
```

A matriz histórica continua avaliando o cenário de alvo único. O ensaio novo mede as quebras extras separadamente.

## Conferência no jogo

1. Use a mesma versão no servidor e no cliente e uma cópia do mundo. Compare uma conta nova e um perfil antigo com Fratura I. Teste o serviço no Ferro e abra Ritmo ao retornar. Reabra e venda o mesmo recibo.
2. Confira a Oficina em 99 e 100 coletas manuais, inclusive com uma ferramenta evoluída por FC. Teste um conjunto salvo com Varredura inativa, remova o módulo e confira outra ferramenta.
3. Compare paredes e chão com a Vulcânica. Tente a corrente com minérios isolados e contíguos. Observe o limite no canto do poço, na escada, com a mochila quase cheia e com dois jogadores em câmaras distintas.
4. Complete uma rodada de Magma com reforço, compare a XP no painel, troque de idioma e reconecte. Confira a leitura em 720p e com escala alta.
