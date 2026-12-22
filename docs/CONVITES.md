# Duplas privadas e comandos • 0.47.0

Instale a mesma versão no servidor e nos clientes. Minecraft Java 1.21.1, NeoForge 21.1, Java 21, protocolo de rede 32. Guarde uma cópia do mundo antes de testar comandos administrativos.

## Jogar em dois

1. Entrem no mesmo Nexus. Abram **Dupla privada** pelo Guia ou pela tecla **K**. A tecla pode ser alterada nos controles do MineFlux.
2. Quem convida digita o nome do amigo, clica no nome da mina para alternar o destino e envia.
3. O convidado abre K e escolhe **Aceitar e entrar** ou **Recusar**. O remetente pode cancelar em K. A proposta dura 600 ticks, cerca de 30 segundos a 20 TPS. Fechar a tela com Esc mantém a proposta.
4. Quando o convidado aceita, o servidor confere o acesso dos dois e inicia a rodada imediatamente. Cada um precisa ter acesso à mina, inventário com vaga e nenhum recibo pendente. Se a entrada falhar, corrijam o impedimento e enviem um novo convite.

Só é possível manter uma proposta por pessoa. Sair do Nexus encerra o convite. As opções do portal continuam disponíveis, com entrada solo de pé e dupla aberta agachado. Na sala privada, a coleta, o saldo e o recibo são individuais. A [regeneração do poço](FUNDICAO.md) é compartilhada.

## Comandos de administração

Use um mundo com cheats ou uma conta com permissão de operador de nível 2 ou superior. Os comandos alteram o progresso salvo. Fora de uma rodada ativa, use o nome de outro jogador online no final para aplicar a ele. No console, informe sempre o jogador. Use /mf ou /mineflux e Tab para completar.

| Exemplo | Resultado |
|---|---|
| `/mf status` | Consulta nível, XP atual, pontos, moedas e tier da mochila. Também funciona durante a rodada. |
| `/mf nivel 41` | Atinge pelo menos o nível 41 pela curva normal de XP. Meta de 1 a 100. Concede os pontos e as moedas dos níveis atravessados. |
| `/mf xp 500` | Soma de 1 a 1.000.000 de XP do MineFlux por uso. |
| `/mf moedas 25000` | Soma de 1 a 100.000.000 de moedas por uso. |
| `/mf mochila 10` | Eleva o tier até a meta de 1 a 10 sem custo. |
| `/mf minas` | Desbloqueia as oito minas sem custo. Os níveis mínimos continuam valendo. Para visitar todas, alcance o nível 60. |
| `/mf ferramenta broca 5` | Concede a broca no nível indicado, de 1 a 5. Selecione na Oficina. |
| `/mf gemas 6` | Libera as primeiras 1 a 6 joias na ordem da progressão, preservando evoluções maiores. Abra J para escolher as ativas. |
| `/mf nivel 60 Alex` | Aplica a meta de nível ao jogador online Alex. |

Os nomes aceitos para ferramentas são `industrial`, `cristal`, `magma`, `broca`, `abissal` e `canhao`. Para experimentar Colapso Gravitacional, use nível 41 ou superior, conceda broca e abissal, equipe uma delas e siga o [guia de Ressonância](RESSONANCIA.md).

## Testes pendentes

Conferir em jogo os comandos como operador, usuário sem permissão e console, o painel em diferentes escalas e a entrada de dois clientes com um terceiro jogador no Nexus. Verificar o cancelamento por saída e os saldos independentes depois da venda.
