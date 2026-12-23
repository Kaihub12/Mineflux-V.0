# Entrega conjunta — R1, R2 e 0.49.0

**Em desenvolvimento; não é um anúncio de release.** Base publicada de código 0.48.1 (`4ab26068`); base de documentação `df2e20e04c7081f9482ba214321e7cf8e6742698`.

## Ordem aprovada em 23/12

R1 (jornada legível), R2 (geografia e circulação) e 0.49 (Domínio das Seis Joias) entram juntas em uma única entrega. Depois, um especialista desenvolve a 0.50; quatro integram a 0.51 (três em análise e desenvolvimento, um crítico independente). A coordenação controla os contratos, testes e integração; 0.52–0.55 continuam no roadmap.

## Escopo e critérios de conclusão

| Frente | Responsabilidade | Critérios de aceite |
| --- | --- | --- |
| Atlas | Nexus / circulação | Um percurso coerente para cartas, mineração, árvore e venda; continuidade física e sinalização antes da bifurcação. Deltas legados somente sobre voxels verificáveis, sem substituir edições. |
| Nina | Minas | Separar chegada/triagem da frente de lavra e saída. Protótipos Ferro/Cristal com escolhas e acessos distintos; validar oito minas e modo dupla; manter volume, identificadores, economia e RNG. Não chamar dois patamares iguais de duas fases. |
| Sol | HUD, guia e legibilidade | Setor do HUD coerente com posição física; orientação mesmo com perfil mínimo e atalhos remapeados; estados e idiomas consistentes, legibilidade 720p. |
| Rio | Poderes e autoridade | Seis técnicas de especialização distintas; exatamente uma Joia preparada e patente mínima 2; mesma recarga, comportamento base e Estalo preservados. Validação do dono/sala/rodada, limites por tick, sem duplicar minério/XP nem alterar outras salas. |
| Íris | Cliente e arte | Tecla remapeável e ação em J; efeito apenas de ação aceita. Preservar modelo original da 0.47 e identidade do Tempo; distinguir técnica de poder comum e limitar partículas. |
| Vega | QA independente | Revisar patches alheios, reprovar regressões; validação de geometrias antigas e novas, segurança de poderes, traduções, clientes/servidores e performance. |

## Contrato das técnicas especializadas

Proposta durante implementação: `InfinityNet.Request(action=11, roundId)`; somente com uma Joia preparada, patente >= 2 e rodada válida. Preservar ações anteriores. Não emitir sucesso antes de confirmação de servidor. Poder: fratura localizada direcional. Espaço: salto dentro de sala para destino seguro. Realidade: transformação 1:1 dos drops futuros, sem criar blocos ou recursos extras. Alma: vínculo limitado e alimentado por ações manuais legítimas. Tempo: retorno a posição própria segura registrada, jamais reverter o inventário/recibos/relógio. Mente: ecos de tipo de minério exposto selecionado. Os detalhes finais, condições e testes devem acompanhar a implementação, não apenas esta proposta.

## Portões de publicação

1. Revisão do diff, independentemente por QA, sem P0/P1 conhecidos e todos os P2 que impeçam os critérios corrigidos.
2. Build Java 21/NeoForge, recursos/texturas/idiomas e JAR validado; código exato do conteúdo publicado.
3. Comparação da região protegida, dados e progressão legados; migração de v39 adicionada sem retirar v29–38; testes de servidor isolado. Não editar o save do responsável.
4. Confirmar atualizador, sincronização de dupla, rollback e uso de capacidades; duas contas humanas, cliente gráfico real e launcher permanecem pendentes até prova correspondente.
5. Apresentar as mudanças amplas de mapa como protótipos/diagramas ou capturas identificados, nunca como gameplay se não executado.
6. PR e CI completa, main e nova CI do commit integrado; somente então publicar JAR. Não substituir a 0.48.1.

