# 0.32.0 · Aceite do Briefing da Mina

## O que o teste Java comprova

`bash tools/test.sh` executa `MineBriefingJourneyTest`. A fixture usa o gerador de Ferro com semente fixa, escolhe minérios que existem nas três alturas do poço e usa as regras de entrada, pagamento e orientação do jogo. Ela mantém equipamento, preços e coleta equivalentes nas comparações. Não abre Minecraft, não executa `GearMining` com um jogador real e não escreve save.

| Caminho | Resultado no núcleo |
| --- | --- |
| Rodada normal com V | V é **Poder da ferramenta**, não Sondagem nem começo da Amostra. Na ferramenta industrial o núcleo oferece Golpe Reforçado; a picareta de serviço não ganha um poder. A fixture aplica um recurso aceito com origem derivada; ele entra na mochila, mas não registra faixa nem estabiliza Veia. O servidor classifica o poder dessa forma; alvo real, tecla e pacote ainda são verificações de cliente. |
| Rodada Amostra | A adesão se vincula ao estado correto antes da entrada. São três faixas distintas, com minério nativo aceito por quebra manual. Visitar ou usar V não marca faixa. A terceira marca completa o selo: por si só não concede FC. |
| Amostra e Veia juntas | O aro indica quando agachar com o empréstimo, esperar o pulso ou sair. A mesma coleta manual pode contar para uma faixa e para a Veia quando cumpre as duas regras. Veia estabilizada prioriza a saída física enquanto há tempo. No zero, a seta de extração para o bônus não permanece, mas o selo já obtido não desaparece. |
| Saída física, atalho e prazo | Na amostra de quatro ferros, a coleta base rende 24 FC. A saída física válida antes do prazo adiciona 24 FC **se** a Veia foi estabilizada. Encerra-se pelo atalho, por tempo ou tocando a saída exatamente no limite: todos preservam a coleta base, sem aquele adicional. A Amostra 3/3 continua associada ao mesmo recibo pelos três tipos de encerramento. |
| Venda e rodada seguinte | Reabrir ou vender o recibo não muda coleta, bônus já registrado nem selo. A venda válida acontece uma vez, e a pendência bloqueia substituir a rodada. Tags de outro ID/mina não mostram andamento antigo; registro parcial não vira selo. |

A distinção vem de dois caminhos no código: `StrataSampleService` registra a faixa após quebra manual nativa aceita e guarda ID + faixas; `MineManager.finish` não concede nem remove esse selo. Já o adicional da Veia passa pela saída física validada e é registrado em `MiningRound.exitBonus()`. Direção e textos do briefing não são autorização para coletar ou receber.

A CI mantém build, validação do JAR, comparação de geometria/economia e migrações com saves sintéticos. Essa verificação não substitui os eventos do jogador nem o cliente gráfico.

## Roteiro de aceite no Minecraft

Use o JAR candidato em Minecraft 1.21.1, NeoForge 21.1 e Java 21. Comece num mundo descartável, sem comandos. Use os atalhos mapeados, depois repita com teclado e mouse, janela reduzida e PT-BR/English (US).

1. **Operador:** compare Ferro normal e Amostra. Selecionar ou cancelar não deve entrar, iniciar contrato nem cobrar. Entre pela opção normal ou portal e comprove que três alturas não geram selo sem adesão. Venda antes de escolher outra rodada.
2. **Ferramenta:** com a picareta de serviço, V não inventa poder. Com a Industrial selecionada, compare mirar em alvo inválido e usar V validamente; verifique energia/recarga. Em Amostra, compare quebrar manualmente o minério nativo e recolher recurso originado pelo poder: só a ação manual aceita registra faixa.
3. **Aro e Veia:** compare clicar no aro fora do aviso, clicar sem agachar, agachar sem ferramenta de empréstimo e aceitar com a ferramenta correta. Aguarde o pulso, minere dois blocos aceitos no quadrante e confira o aviso de saída. Em rodada mista, observe como o briefing prioriza a Veia sem apagar a Amostra e sem indicar duas rotas.
4. **Três finais:** complete a Amostra em três rodadas e, se a janela permitir, estabilize também a Veia. Em uma, pise na saída física antes do prazo; em outra, termine por H/Recibo; na terceira, deixe acabar. Compare os recibos: selo cosmético permanece, adicional da Veia só na primeira. Repita com Amostra parcial e confirme que não aparece selo.
5. **Retorno:** venda uma vez e reabra o recibo. Refaça uma rodada normal e outra Amostra: nenhum selo antigo deve vazar para o novo ID. Com o HUD desligado ou pouco espaço, confira que as instruções não cobrem controles, placar ou barra rápida. Teste em cópia de um mundo anterior só depois do cenário descartável.

O cliente real é necessário para conferir mira, distância e colisão do aro/saída, transição de tela, áudio, legibilidade e persistência após reconexão. Não se pressupõe que os ensaios acima já passaram em jogo.
