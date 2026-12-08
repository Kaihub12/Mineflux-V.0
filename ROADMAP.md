# Roadmap
- [x] M1 Estrutura, dimensão, HUB, NPCs, menus, HUD, perfil, venda básica
- [ ] M1.1 Validar em jogo no cliente gráfico (singleplayer + multiplayer com OpenGL; compilação e servidor dedicado já validados na v0.7.0)
- [x] M2 Minas (Ferro, Cristal, Magma), portais ativos, regeneração, desbloqueio
- [x] M3 Rodadas com tempo limitado; minério de rodada não transferível; economia
- [x] M4 Equipamentos evolutivos (itens, modelos, texturas, oficina)
- [x] M5 Cartas colecionáveis (raridades, habilidades, coleção)
- [x] M6 Multiplicadores (cartas x equipamento x mina), HUD e telas finais
- [x] M7 Balanceamento, sons, partículas, modelo próprio de NPC

## Governança e Pendências Técnicas
- [x] Regras permanentes estabelecidas em `AGENTS.md` (continuidade obrigatória e funcionalidades sem comandos no chat)
- [ ] Executar validação visual/interativa no cliente Minecraft (`runClient`) em ambiente com GPU/OpenGL 3.2+ e configurar JDK 21 no `PATH` padrão do sistema

## v0.8.0 — Auditoria de Continuidade
- [ ] HUB Nexus Flux expandido, reator monumental e arquitetura industrial detalhada (ausentes na fonte auditada)
- [ ] Oficinas/setores Nexus personalizados, incluindo conteúdo além dos cinco setores existentes (parcial/ausente)
- [ ] Novas minas além de Ferro, Cristal e Magma (ausentes)
- [ ] Áreas secretas e setores desbloqueáveis (ausentes)
- [x] Portais atuais funcionam para as três minas existentes; falta expansão para novos destinos
- [x] NPC de progressão v0.9.0 integrado ao HUB atual; falta integração com os setores Nexus
- Evidência/classe por item e arquivos estão registrados em `PROJECT_STATE.md`. O histórico GitHub não tem commit/tag da v0.8.0; esta auditoria não altera código ou versão.

## v0.9.0 — Advanced Progression
- [x] Persistência compatível de nível, XP, pontos, nós, melhorias e fatores de rodada
- [x] XP por mineração, curva crescente, recompensas, avisos de nível e barra personalizada no HUD
- [x] Cinco árvores conectadas com 40 nós, requisitos, custos, combinações e redefinição paga
- [x] Oito melhorias permanentes progressivas para mochila, duração, velocidade, fortuna, venda, raridade, deck e recarga
- [x] Desbloqueio por nível de minas, equipamentos e raridades de cartas, validado no servidor
- [x] Cinco sinergias com efeitos de gameplay, partículas, som, cooldown e indicação visual
- [x] Multiplicadores cumulativos, abreviações, proteção de overflow e simulação automatizada de progressão econômica
- [x] Telas customizadas acessíveis pelo menu M e pela Mentora de Fluxo; idiomas `pt_br` e `en_us`
- [x] Atualizar README, PROJECT_STATE, ROADMAP, NEXT_TASK e CHANGELOG; compilar e gerar o JAR 0.9.0
- [ ] Validar a interface e os efeitos em um cliente com OpenGL 3.2+; o ambiente atual falha na criação do contexto WGL
- [ ] Testar sessão multiplayer e migração em saves reais anteriores

## Próxima etapa — corrigir pendências Nexus antes da v0.10.1
- [ ] Definir escopo e critérios verificáveis da expansão Nexus v0.8.0
- [ ] Implementar pendências listadas acima sem quebrar HUB, minas, progressão 0.9.0 ou saves existentes
- [ ] Só iniciar a v0.10.1 após revisão/aprovação do Nexus e atualizar os documentos de continuidade

## v0.10.0 — Prestige System (planejamento anterior; aguardando priorização)
- [ ] Definir condição, custo e confirmação gráfica do prestígio
- [ ] Criar moeda/árvore de prestígio permanente e bônus que avancem além do nível normal
- [ ] Preservar saves, recibos, desbloqueios e compatibilidade das versões anteriores
- [ ] Balancear custos e recompensas por simulação automatizada e validar no cliente e servidor
