# Onda de pendências P0–P3 (23/12/2026)

Base b04d70c; patch anterior 4eb0e1 final integrado localmente. Nenhum save pessoal utilizado. A revisão local antecedeu a autorização de envio e publicação como candidata.

| Frente | Evidência até integração | Limite |
|---|---|---|
| P0 migração | Dez geradores históricos conferidos com retratos; 40 sentinelas (38 conflitos; duas fora do delta aditivo v38), baú de 27 slots, runner de 30 fases. | Validação em servidor conforme logs da rodada; não usar save pessoal. |
| P0 recuperação | Predicado de armazenamento isolado sem alterar a regra; Java puro, cinco mutantes detectados; runner ampliado de 15 para 18 fases com hipótese zero. | Apenas os casos reais com comprovantes de fase devem ser considerados executados. |
| P1 dupla | Teste de 8 jornadas, 16 cenários geométricos de resgate simultâneo; cancelamento bilateral e token antigo. | Duas contas humanas não executadas. |
| P1/P2 atualizador | JAR truncado não conta para reserva; validação CRC/descriptor e helper quando presente; consulta release antes da poda. Testes reais de arquivos descartáveis e restauração manual. | Exceção de rollback automático durante troca e Windows/Prism não executados. |
| P2 NPC | Reconciliação na posição nominal, identidade constante e destino seguro; 64 casos puros. Smoke opcional em servidor descartável. | Não presume reparar duplicação herdada ou NPC movido por mods para chunk arbitrário remoto. |
| P2/P3 UX | 71 testes sintéticos: menu de desempenho, movimento reduzido, navegação; tradução e remapeamento. | Cliente gráfico não executado. |

As provas do servidor devem incluir logs/receipts próprios; testes geométricos não substituem gameplay. Consultar também VALIDACAO_MANUAL.md para os demais gates.

## Execuções da candidata integrada

- Java 21, suíte cumulativa `bash tools/test.sh`: exit 0, incluindo 64 verificações de NPC, proteção de armazenamento, novas jornadas de dupla e 71 verificações de apresentação.
- Validação PT/EN: 1.528 pares; equilíbrio idêntico em 64 amostras por cenário e geometria das minas inalterada.
- Gradle 8.14.3 e JDK 21 oficiais verificados; build com NeoForge 21.1.244 passou, inclusive codec DFU de presets, perfil NBT legado e ReleaseFeed. O servidor também compilou a fixture NPC.
- Recuperação real: metadado zero, três fases aprovadas (seed, verify, reopen); metadados com SHA-256 idêntico, sentinela e baú preservados, um display e um NPC em cada fase.
- Migração real v34 e v38: seis fases aprovadas (seed, verify, reopen de cada versão), sentinelas de blocos e os 27 slots do baú preservados, versão/geração 39/2 após migração. v34 verificou também estados reais das oito minas, wire da rodada e codec de perfil.
- NPC persistido: três fases em servidor NeoForge real, destino obstruído/ocupado recusado, reposição sem alterar UUID, reabertura sem duplicação. Fixture utiliza a implementação real por reflexão, não simula interface gráfica.

## Pendências não encerradas

- Completar matriz de migração para as oito origens ainda não verificadas em servidor (v29–33, v35–37) e os outros cinco casos de recuperação (fresh, legacy, unknown, known, malformed).
- Cliente real 720p, interação/teclas remapeadas e duas contas humanas; launcher Windows/Prism e rollback automático após falha de troca. CI externa obrigatória antes da integração/publicação como prerelease; cliente real continua pendente.
