# Próxima tarefa — MineFlux v0.10.0: Prestige System

## Objetivo

Construir uma camada de prestígio sobre a progressão da v0.9.0. O prestígio deve oferecer uma nova meta após a progressão normal e conceder vantagens permanentes suficientes para justificar reiniciar parte do avanço.

## Escopo de implementação

1. Auditar `ProgressionData`, upgrades, desbloqueios e formato de save da v0.9.0 antes de definir a migração. Escolher e registrar uma condição de prestígio equilibrada com simulações de XP, moedas, duração e melhorias compradas.
2. Criar uma interface própria de prestígio com prévia explícita dos recursos que serão reiniciados, dos que serão preservados, do custo e das recompensas. Exigir confirmação na própria interface.
3. Implementar validação autoritativa no servidor, persistência versionada e migração sem perda de saldo, recibos pendentes, cartas, equipamentos ou progresso de prestígio.
4. Implementar pontos e bônus de prestígio que se combinem com os multiplicadores cumulativos existentes, sem teto artificial; proteger XP, moedas, preços e multiplicadores contra overflow.
5. Acrescentar conteúdo e objetivos escaláveis para mais de um ciclo de prestígio, localização `pt_br`/`en_us`, efeitos, ícones e documentação de jogo.
6. Executar a simulação econômica automatizada, `bash tools/test.sh`, `gradlew.bat build` e `gradlew.bat runServer`; registrar resultados exatos. Validar a interface em cliente gráfico assim que houver OpenGL 3.2+ funcional.
7. Preservar o histórico em `README.md`, `PROJECT_STATE.md`, `ROADMAP.md`, `NEXT_TASK.md` e `CHANGELOG.md` e preparar a versão seguinte somente após a revisão de compatibilidade.

## Pendências herdadas de v0.9.0

- A interface gráfica, árvore, cartas e efeitos ainda precisam de inspeção visual e interação em cliente com OpenGL 3.2+; a sessão atual falha ao criar o contexto WGL.
- Ainda falta uma sessão multiplayer real e teste de migração com saves anteriores. Não registrar esses cenários como aprovados até executá-los.
