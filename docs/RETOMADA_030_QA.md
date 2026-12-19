# 0.30.0 · Aceite de Retome a Expedição

## O que já pode ser verificado sem cliente

`bash tools/test.sh` executa `ExpeditionResumeTest`. São snapshots sintéticos da sequência de uma sessão, usando os modelos de produção que Guia, Doca, Galeria, recibo e HUD consultam. A prova cobre:

- Sem snapshot, o Guia espera sincronização. Sem histórico, aponta Ferro. Uma rodada ativa oferece olhar a mochila, mas não venda nem outra entrada.
- A Veia chega à fase estabilizada com dois minérios distintos no quadrante ativo. Ao simular fechamento que não usa a saída física, sete ferros geram recibo **pendente de 42 FC**, com o mesmo ID e a mesma coleta, sem os 24 FC adicionais. Fechar de novo não recalcula o valor.
- Depois da interrupção, Guia, Doca e Galeria dirigem à venda; a entrada continua bloqueada. O pedido de exibir a mochila não atravessa a mudança de fase, mesmo com o mesmo ID. Após vender, abrir o mesmo recibo não credita de novo. O HUD, quando habilitado e sem minimapa, oferece a tecla de recibo antes da venda e a do Guia depois.
- A sugestão não soma pagamento ao saldo de novo: a fixture chega a 730 FC para um portal configurado em 731 FC. Quando habilitado para compra, o ponto de consulta fica fora da soleira. Cristal já comprada permanece disponível com saldo zero; Fluxo não inventa próxima mina.

Esse teste executa regras reais do núcleo e o seletor de orientação de HUD, não login, tráfego, tela ou gravação de mundo. No código de produção, a recuperação de login usa o fechamento não físico e sincroniza com `open=false`; a fila de exibição confere ID e fase, e é limpa ao desconectar. Isso é uma verificação do caminho no código, não de uma partida com NeoForge. A CI mantém a compilação, o JAR, a compatibilidade de perfil e os testes sintéticos de seis migrações. Não houve uso de save pessoal.

## Roteiro de aceite no Minecraft

Use o JAR candidato, NeoForge 21.1 e Java 21, em mundo descartável primeiro. No servidor dedicado, use a mesma versão no cliente. Registre tamanho lógico da interface, idioma, ordem de ações, saldo e recibo observado. Use os atalhos padrão abaixo ou os que você remapeou. Nenhum passo precisa de comando.

| Situação | Teste e resultado esperado |
| --- | --- |
| Primeira entrada e retorno sem rodar | Entre no Nexus e reconecte antes de ir ao Ferro. Nenhuma tela de recibo deve abrir sozinha. Abra M/Guia: quando sincronizar, a indicação é Ferro, sem inventar saldo, expedição interrompida ou venda. |
| Desconexão com coleta | Faça uma rodada de Ferro, anote coleta e saldo, estabilize uma Veia se a janela surgir e desconecte sem pisar na saída. Ao entrar de novo, espere no Nexus sem abrir menu: não deve voltar à câmara nem abrir recibo por conta própria. Em R ou na Doca, confira a coleta preservada no recibo pendente, sem o bônus de saída física. Repita com zero coleta. |
| Recibo pendente e recibo já pago | Reconecte uma vez em cada fase. No pendente, siga a indicação à Doca; abrir o recibo e fechá-lo sem vender não altera o saldo. Venda explicitamente, reabra R e reconecte: mesmo recibo e valor histórico, agora pago, sem segundo crédito. Depois do retorno comum pela saída física, confira que o fluxo normal de recibo continua disponível. |
| Foco e pedido atrasado | Em sessão com alguma latência, consulte o recibo, alterne para o Guia e abra outro menu ao voltar. Um pedido adiado de mochila/recibo não deve ressurgir para outro ID/fase, nem tomar foco da Oficina, Álbum ou Planejador. Ao sair e entrar noutro mundo de teste, não deve aparecer o recibo do anterior. Refaça com teclado; confirme que Esc do recibo vindo da Doca retorna ao painel anterior e que comparar o próximo passo não dispara venda. |
| Sem minimapa | Deixe as dicas e o HUD ativos e desligue apenas o minimapa. Teste chegada, recibo pendente e pós-venda. O texto deve sugerir a tecla correspondente sem abrir tela ou mudar posição. Oculte o HUD com F1 e confirme que a dica respeita a ocultação. Teste pt-BR, English (US), janela pequena, placar lateral e barra rápida sem sobreposição. |
| Próxima mina | Após vender Ferro, compare status de Cristal na Doca/Guia, aproximação na baia e Planejador do Operador. Escolha outra mina e redimensione antes da sincronização; a seleção manual deve permanecer. Apenas consultar/selecionar não gasta, não move e não entra. Compare custo customizado, falta de nível, saldo insuficiente e Cristal já aberta. Se quiser continuar, confirme compra e entrada em ações diferentes. |

O log de servidor ou o teste Java não substitui o aceite visual e de reconexão da tabela. Para validar um mundo anterior, teste em **cópia**, comparando saldo, nível, minério, recibo e portais abertos antes/depois.
