# Matriz de equilíbrio do MineFlux

Ensaio determinístico do núcleo Java. **Não é uma medição de tempo no Minecraft, de FPS ou da experiência do jogador.** Usa os preços, requisitos, configurações padrão, atributos, pesos do poço, relógio da mina e regras de coleta, XP e recibo do checkout escolhido.

## Reprodução

A partir da raiz do repositório, em Bash com Java/JDK 21:

```bash
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" src/main/java/br/com/mineflux/core/*.java tools/BalanceMatrix.java
java -Xmx384m -cp "$out" BalanceMatrix src/main/java/br/com/mineflux/mine/MiningConfig.java 256
```

Para comparar duas revisões, compile **o mesmo** `BalanceMatrix.java` com o núcleo de cada revisão e passe o `MiningConfig.java` correspondente. Se o formato do padrão mudar e não for reconhecido, o ensaio falha: não substitui silenciosamente por outro valor. O código não abre saves nem inicia Minecraft.

## Cenários e hipóteses

- **Iniciante:** Ferro, nível 1, mochila inicial, ferramenta de serviço, sem cartas.
- **Intermediário:** Glacial, nível 20, mochila 3, Plasma 3, três cartas e alguns pontos comprados. **Veterano:** Fluxo, nível 60, mochila 7, Quantum, três cartas e investimentos adicionais. São perfis de teste, não a população de jogadores; a segunda tabela também roda esses dois perfis no Ferro.
- Começa com o poço realmente gerado pelo mod. As sementes e a ordem por posição são repetíveis; cada alternativa usa a mesma distribuição que a rodada padrão correspondente. O teste escolhe posições de uma fila, não simula campo de visão, navegação, acessibilidade em tempo real ou procura do jogador. A rodada padrão busca a faixa superficial; a rota alternativa busca a faixa ou a zona exigida enquanto o objetivo está ativo. A estimativa de tempo usa 30/45/60 quebras/min de referência antes dos atributos, 6 s de aproximação, 8 s de saída e 24 s de HUB/venda.
- **Amostra:** 5 s extras por faixa atravessada. **Veia:** 8 s extras para aceitar e chegar à zona. **Veia ideal:** o aviso já aparece ao alcance, sem esse custo. São hipóteses de sensibilidade; não implicam nem um percurso garantido nem um teto real de ganho. A zona pode acelerar a quebra mesmo sem desafio.
- Quantidades básicas de drop são aproximações, com sorteios estáveis por bloco. Não simula área/cadeia, módulos, sinergias, poderes, sombras, raros especiais, regeneração em rodadas longas, colisão do cliente nem latência. As duas missões opcionais são testadas separadamente.
- FC/min é a soma dos recibos dividida pelo tempo total simulado. Recompensas de nível aparecem separadas e não entram em FC/min. Tempos de compra são estimativas de saldo a partir de zero, **não** de desbloqueio: ignoram outras despesas e exigências de nível. `Vence%` compara FC/min com a rodada normal da mesma semente.
- Trate mudança pequena no cenário de 8 s e ganho positivo no cenário sem deslocamento como sensibilidade ao caminho. Se quase todo jogador num teste real preferir a Veia em todas as entradas, repita a análise com tempo de deslocamento observado. O selo da Amostra não deve entrar no cálculo de FC.

## Saída antecipada na Magma

A terceira tabela usa os mesmos atributos no percurso completo, na saída depois de 24 aceitos, na saída em 90 s e no percurso completo de Glacial (Fluxo somente no perfil veterano). Compara 15 e 30 s adicionais para retorno/venda e nova entrada no HUB. A versão com seleção dirigida no poço conhece o minério antes da quebra, sem custo adicional: é um teste de estresse otimista. O ensaio aciona a função de XP/encerramento do núcleo quando presente na revisão; para a versão-base, usa o XP por unidade aceito. Não simula falta de câmara, sobrevida ou atraso de rede.

## Contra regressão

A Amostra deve gerar **zero** FluxCoins de bônus inclusive ao completar; a Veia pode creditar no máximo o valor fixo uma vez, só na saída física válida. Sem bônus, o recibo deve ser idêntico ao da coleta sem missão. Verifique ainda no Minecraft uma rodada normal, uma Amostra e uma Veia, nos mesmos perfis; registre abordagem, retorno, eventuais falhas e percentual real de tentativas concluídas.
