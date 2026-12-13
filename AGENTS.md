# Regras Permanentes — MineFlux

Estas diretrizes são obrigatórias e permanentes para todas as sessões de desenvolvimento no projeto MineFlux (Minecraft 1.21.1 · NeoForge 21.1 · JDK 21).

## Idioma e Comunicação
- Responda sempre em português brasileiro.
- Economize tokens e evite explicações desnecessárias; seja direto e objetivo.

## Fluxo de Trabalho e Continuidade
- **Antes de iniciar qualquer tarefa**, consulte os documentos de continuidade na raiz do projeto: `PROJECT_STATE.md`, `ROADMAP.md`, `NEXT_TASK.md`, `CHANGELOG.md`, `README.md` (e `ARCHITECTURE.md` quando relevante).
- Trabalhe diretamente nos arquivos do projeto.
- Tenha autonomia para investigar e resolver problemas técnicos.
- **Ao finalizar cada tarefa**, atualize obrigatoriamente:
  - `README.md`
  - `PROJECT_STATE.md`
  - `ROADMAP.md`
  - `NEXT_TASK.md`
  - `CHANGELOG.md`
- Preserve o histórico de desenvolvimento em todos os registros (não remova entradas anteriores do `CHANGELOG.md` nem registros históricos de estado).
- Registre explicitamente erros encontrados, limitações, decisões técnicas e funcionalidades pendentes.
- **Critério de conclusão**: não considere nenhuma tarefa concluída enquanto a documentação obrigatória estiver desatualizada.

## Código, Estabilidade e Jogabilidade
- Preserve as funcionalidades existentes ao corrigir problemas ou adicionar recursos.
- Priorize código funcional, estabilidade, integridade de saves/dados e boa jogabilidade.
- **Nenhuma funcionalidade normal do MineFlux deve depender de comandos no chat do Minecraft** (toda operação normal de jogo deve ocorrer via atalhos de teclado, HUD, telas/menus, NPCs, portais, blocos ou itens).

## Verificação e Veracidade
- Nunca invente APIs, assinaturas, comportamentos não verificados ou resultados de testes/compilação.
- Execute a compilação e os testes disponíveis após alterações relevantes (ex.: `tools/test.sh` / `CoreTest` e `./gradlew build` ou `gradlew.bat build`), relatando com exatidão o que passou, o que falhou ou o que não pôde ser executado.

- Nunca integrar uma atualização à `main` com CI ausente, pendente, cancelada ou reprovada. Exigir build completa e validação do JAR do commit candidato. Testes de cliente que não puderem ser executados permanecem explicitamente pendentes.
