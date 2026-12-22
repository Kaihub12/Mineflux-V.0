# Ascensão Infinita • 0.40.0

![Punho, três joias e seis joias](luva.png)

O modelo é uma projeção ligada ao jogador. Não há compra, comando, troca de ferramenta ou item físico para perder. J abre a tela 3D. Arraste o modelo para girar e selecione até três joias. Clique novamente para retirar uma. A projeção fica oculta quando a segunda mão está ocupada ou a ferramenta usa a apresentação de duas mãos. Os poderes continuam disponíveis. Os atalhos podem ser alterados nos controles.

## Conquistas

Na ordem da tabela, faça 39 coletas manuais aceitas na mina com a ferramenta da rodada. A próxima coleta precisa ser do bloco indicado na barra do guardião. Cada pedra evolui com 40, 120, 260, 480 e 800 coletas acumuladas na sua mina. A primeira joia entra na seleção automaticamente. Quebras em cadeia não contam.

| Joia | Mina | Bloco do selo | Poder |
|---|---|---|---|
| Poder | Magma | Ouro de ardósia | Impacto de 3³ até 7³, sujeito à resistência |
| Espaço | Glacial | Lápis-lazúli de ardósia | Mais 15 a 35 espaços na rodada |
| Realidade | Radioativa | Redstone de ardósia | Recurso raro extra nas próximas 3 a 7 coletas manuais |
| Alma | Abissal | Esmeralda de ardósia | Recarga adicional nas próximas 5 a 13 coletas manuais |
| Tempo | Cósmica | Quartzo do Nether | Mais 7 a 15 segundos na rodada |
| Mente | Flux | Detritos ancestrais | Dominação Mental invoca uma ferramenta por nível durante 200 ticks |

Use X segurando a ferramenta da rodada. Mire em um bloco do poço para Poder. A Mente atua sem mira. Espaço e Tempo só funcionam uma vez por rodada. A recarga compartilhada é de 18, 24 ou 30 segundos para uma, duas ou três joias. Realidade e Alma renovam as cargas restantes. Os efeitos respeitam as limitações das cartas, da mochila e da sala.

As 15 duplas e 20 trios aplicam efeitos cumulativos. Poder com Mente combina o impacto e a mineração contínua. Poder ganha até oito alvos com Espaço e seis com Tempo. Espaço com Alma acrescenta dez vagas. Tempo com Realidade soma três segundos. Realidade com Mente acrescenta duas cargas e Alma com Mente acrescenta quatro. Esses bônus dependem das duas pedras ainda utilizáveis.

## Dominação Mental • 0.41.0

Em J, selecione Mente. Aproxime-se do poço e use X. Uma projeção por nível vai até um bloco exposto a até cinco blocos do jogador. Cada projeção tenta um golpe por segundo durante dez segundos a 20 TPS. A cada ciclo, o servidor escolhe alvos distintos e confere alcance e espaço na mochila antes do impacto. A coluna sob o jogador é excluída. Um bloco resistente pode exigir vários golpes. Trocar a ferramenta da rodada, sair da sala ou encher a mochila encerra o efeito.

O visual prioriza a ferramenta ativa e usa os outros modelos adquiridos, repetindo-os se necessário. Sem compras, usa a picareta de serviço. A quebra recebe os atributos da ferramenta da rodada. As projeções não concedem equipamentos ou domínio manual. Só o dono vê os ecos. A mão secundária vazia assume o gesto de dois dedos. Desativar o movimento do Nexus reduz a animação e oculta os fios e partículas.

## Estalo e prestígio

Com todas as joias, agache e pressione X mirando no poço. O Estalo combina as seis, descontadas as ativações únicas já consumidas. Alcança até 172 alvos em ondas de seis por tick e compartilha a recarga de 180 s. A resistência e a mochila podem reduzir o total. A animação luminosa dura 6,5 s.

Na mina Flux, abra J e escolha Prova Infinita. Faça 30 coletas manuais em 90 segundos. Há uma tentativa por rodada. Fora da rodada, clique no bônus para trocar entre Estalo (−5 s), Espaço (+4 vagas) e Tempo (+1 s) por prestígio, até cinco acúmulos. A primeira vitória seleciona Estalo.

Nesta versão os guardiões são desafios de mineração com barra individual. A prova usa a câmara Flux. Dimensões separadas, chefes físicos e árvore de talentos completa permanecem no planejamento.

## Impacto

Sem joias, segure o botão de ataque com a ferramenta da rodada. Quando a mochila aceita uma coleta manual, uma faísca dourada volta do bloco. A manopla não substitui a ferramenta. Deixe a mão secundária livre para ver o gesto.

Selecione Poder em J e feche o menu. Mire em um bloco válido do poço e pressione X uma vez. O alvo fica definido na ativação. Um círculo marca a face, o punho carrega e o pulso violeta avança. O servidor inicia a onda após 12 ticks com Poder sozinho, 6 em dupla ou 4 em trio. O Estalo leva 18 ticks. Cada lote tenta até seis blocos em ordem de distância. Resistência e capacidade continuam valendo. Mantenha a ferramenta equipada até terminar. A recarga começa na ativação.

Os fragmentos coloridos acompanham as quebras confirmadas. A Mente lança ferramentas da mão em direção aos alvos. Realidade e Alma geram faíscas de retorno nas coletas correspondentes. Espaço e Tempo alteram a rodada sem golpear blocos. Efeitos locais dependem do movimento do Nexus e das opções de partículas.

## Gestos

Abra J e passe o cursor sobre uma joia desbloqueada. Na mina, deixe a mão secundária livre para ver a luva em repouso sem joias. As ferramentas de duas mãos têm prioridade em repouso. Ao usar X, o servidor informa quais joias foram ativadas. A articulação aparece no menu e em primeira pessoa. A terceira pessoa conserva a pose padrão.

Poder fecha o punho e golpeia. Espaço abre os dedos em leque. Realidade faz uma onda com os dedos. Alma recolhe a energia. Tempo gira o pulso para trás. Mente aponta dois dedos para comandar as projeções.

Segure o ataque com a Broca de Plasma para acelerar a espiral e avançar o corpo da máquina. O Extrator Abissal abre e fecha as mandíbulas em torno do núcleo flutuante. As projeções também usam os movimentos das respectivas máquinas.

![Estudo dos gestos e das máquinas com iluminação de estúdio](gestos.png)

## Verificação

A progressão da luva usa PlayerPersisted/mineflux_infinity_v1 no NBT do jogador. O perfil e o inventário mantêm o formato anterior. Atualize cliente e servidor juntos para o protocolo 30. Faça backup do mundo inteiro, incluindo playerdata. Teste com duas contas a sobreposição das mãos, a persistência ao morrer, a desconexão durante uma onda, o isolamento dos alvos e o limite de capacidade. Esses testes em jogo ainda estão pendentes.
