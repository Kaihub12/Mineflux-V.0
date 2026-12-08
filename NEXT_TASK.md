# Próxima tarefa — fechar pendências Nexus v0.8.0 antes da v0.10.1

## Resultado da auditoria

Não há entrega v0.8.0 no histórico GitHub consultado. A fonte oferece um HUB pequeno, três minas, três portais, cinco setores, acabamento industrial básico e NPCs/progressão 0.9.0; a expansão Nexus descrita abaixo está ausente ou parcial. Ver tabela com arquivos comprobatórios em `PROJECT_STATE.md`.

## Pendências para fechar antes da v0.10.1

1. Definir mapa Nexus expandido e construir reator central monumental com arquitetura industrial detalhada.
2. Completar oficinas/setores Nexus personalizados e criar novas minas além de Ferro, Cristal e Magma.
3. Criar áreas secretas, setores com desbloqueio persistente e portais funcionais para os novos destinos.
4. Integrar NPCs e progressão v0.9.0 a esses setores; validar navegação, requisitos no servidor, migração e assets.
5. Atualizar os cinco documentos e registrar verificações reais. Não alterar a versão atual até a etapa de release autorizada.

O planejamento anterior de **v0.10.0 — Prestige System** foi preservado abaixo para não perder o histórico; aguarda priorização após o fechamento Nexus.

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
