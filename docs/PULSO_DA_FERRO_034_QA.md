# Pulso da Ferro · MineFlux 0.34.0

Teste no Minecraft 1.21.1 com NeoForge 21.1 e Java 21. Feche o jogo, substitua só o JAR do MineFlux e mantenha o mesmo JAR no cliente e servidor. Comece em um mundo descartável e repita numa cópia do seu mundo; não troque a pasta de saves. A planta do Nexus e os formatos de save e rede permanecem os da 0.33.

## Teste em jogo

1. Abra a Ferro e escute/observe a primeira coleta aceita. Depois que o servidor aumentar a ocupação da mochila, há um toque curto e até seis partículas anexadas à posição local. Quebra negada, voltar do login com mochila já preenchida e coletas seguintes não devem repetir esse pulso. Desative o som de impacto, reduza partículas e desligue a opção de movimento do Nexus para conferir os controles.
2. Se surgir a opção da Veia, aceite e estabilize. Passe pela saída física antes do prazo. O pórtico e o guindaste têm um brilho discreto, visível só no seu cliente com um bônus pendente e partículas/movimento ativos. Use os próprios marcos da Doca; o V da faixa ainda aponta para a Galeria.
3. No Mercador, escolha **Ver achado**. A carga sobe, racha, mostra o prisma e então indica o valor da Veia **no recibo**. O testemunho é uma apresentação, não um item no inventário, outro sorteio ou crédito. A venda permanece separada e pode ser feita sem abrir a cena.
4. Reabra e pule no começo; depois desative movimento do Nexus e confira resultado estático imediato. Experimente Esc, Tab e Enter, escalas reduzidas e idiomas PT/EN. A tela não deve forçar câmera, pausar o servidor ou impedir venda. Feche e reabra; o saldo só muda pela venda original.
5. Compare com uma Veia encerrada pelo atalho, outra encerrada pelo prazo e uma Amostra sem Veia. Nenhuma deve mostrar o testemunho de uma Veia ausente. Se houver Amostra e Veia na mesma rodada, o selo e o bônus continuam distintos. Teste atraso, dois jogadores, duplo clique e retorno após desconexão: não pode repetir crédito ou mostrar o resultado de outro recibo.

## Aceite

Rodar `bash tools/test.sh` e a comparação com a base da Expedição. O teste `IronPulseTest` cobre primeira coleta, ID, recibo, saída/atalho/prazo e os passos da revelação. Build e migrações da CI não comprovam som, legibilidade, foco, satisfação ou desempenho gráfico. Num piloto, compare a mesma jornada com apresentação ativa e reduzida e pergunte se a pessoa reparou no achado, entendeu a condição e lembrou dele depois; isso não mede dopamina.
