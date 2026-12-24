# 0.53 — persistência e ciclo de vida (Sol)

Arquivos exclusivos:
- `src/main/java/br/com/mineflux/trial/InfinityTrialSave.java`: máscara separada, dois bits independentes, award idempotente, validação estrita e COW de uma escrita, sem mexer em prêmio/prestígio anterior ou outros dados.
- `src/test/java/InfinityTrialNbtTest.java`: 120 verificações previstas de CompoundTag real e NBT comprimido, incluindo máscara, replay/reabertura e 11 variantes inválidas/futuras. Gate Gradle: `testInfinityTrialNbt`, JavaExec análogo ao `testGuardianNbt`, depende testClasses e integra check.
- `TrialLifecycleSmoke.java` e `tools/test_infinity_trial_server.sh`: dois processos NeoForge em cópia descartável, executados somente no fixture criado pelo script. Dois FakePlayers registrados no ServerLevel, emissão do token real da estação, raio real, movimento com colisão, chamada real de teleport e confirmação da dimensão; a posição após teleport é sincronizada só na coordenada escolhida pela produção (FakePlayer não recebe ack). A prova não é ganha por chamada ao core nem award no driver.
- Gate de encerramento exige `PASSED-1` e `PASSED-2` com marcadores exatos. Rotas A e B, uma repetição de A, caminho B com uso real de IMPACTO, token/revisão estrangeiros, requisição concorrente, visitante movido administrativamente, off-hand, falso raio, cancelamento, login/logout, morte/respawn sintético, teleporte externo, timeout com ticks reais, revogação de especialização, reinício durante tentativa, NBT real da entidade inteira em gzip, preservação de dados das provas antigas, Guardiões, Santuário, inventário, moedas e XP. Player respawn/login são eventos de servidor disparados pelo driver sintético; não equivalem a duas pessoas conectadas ou ao protocolo cliente real. 
- O script não edita saves pessoais nem o código de produção, apenas injeta listeners na cópia temporária. Usa validação de ambiente e marcador descartável. Teste de migração histórica e de geração/reconstrução da dimensão ficam nos gates de Nina/Vega.

Verificação nesta entrega:
- parser Javac JDK 21 dos três Java, e `bash -n` passaram.
- Ensaio offline do percurso geométrico BFS usando voxels reais de Nina e core Java de Rio: A 651 ticks; B com IMPACTO 738; nenhuma reposição/erro. Esse ensaio não é NeoForge nem medida de FPS. O fixture dedicado ainda espera um pulso protegido na segunda guarita antes do avanço final, para margem de tempo e evidência de pressão.
- Compilação Gradle, CompoundTag real e os dois processos NeoForge **pendentes** de CI integrada e fonte exata. Não afirmar que esses gates passaram.
