# MineFlux • Operação Diagnóstico Total
**Relatório executivo — rodada 1 | 22/12/2026**

Base oficial: main `8a410167e184777172c48b7d92cc9a2ebf95ff22` (0.47). Candidata examinada: PR #76, `fec7a261209afd638dc6e0956fa9d5d3cf2711f0` (0.48 R5 + atualizador + correções solicitadas); árvore `4c3d4f49b547d702827d362b26ee6bb014a5da2f`. Minecraft 1.21.1, NeoForge 21.1.244, Java 21. Os seis relatórios referem-se a essa base, mesmo que os patches posteriores avancem sua revisão.

## Veredito
O MineFlux tem uma arquitetura técnica funcional, mas não uma jornada integrada de ponta a ponta. O Nexus tem rotas calculadas e portais acessíveis, porém sinalização, destinos e recompensas se contradizem. As oito minas têm cenografia e tabelas de minério distintas, mas a atividade física repete a mesma planta. Além disso, testes anteriores deixaram passar situações reais de navegação, apresentação e preservação de dados. O problema não se resolve acrescentando mais decoração ou poderes. A equipe independente confirmou os principais contraexemplos, mesmo com as suítes selecionadas verdes.

**Bloqueio de publicação:** perda de blocos em dois cenários de migração reproduzida em NeoForge real descartável; bloqueio condicional da rota física da mina; contagem de talento não adquirido. A candidata corrige visualmente o estágio zero da Manopla e algumas máquinas da captura enviada, mas ainda exige validação gráfica e de regressão. Nenhum save pessoal foi aberto ou modificado. Não iniciar 0.49 até resolver P0/P1 e critérios da 0.48; manter o Legado do Infinito no roadmap.

## Evidência e severidade
P0 = perda/corrupção; P1 = função ou progressão quebrada; P2 = jogabilidade, desempenho ou apresentação; P3 = refinamento. "Confirmado" significa reproduzido no nível de teste descrito, não necessariamente no computador do usuário. Uma proposta artística não é uma falha técnica.

| ID | Prioridade / evidência | Observado → objetivo | Complexidade / dependências |
|---|---|---|---|
| MIG-01 | P0, NeoForge dedicado descartável | Layout 28, esmeralda em (0,64,0) substituída por flux_dark_panels. Preservar edição até migração comparável e segura. | G; snapshots legados e persistência |
| MIG-02 | P0, servidor e reabertura | Região antiga com metadado ausente tratada como Nexus novo, sobrescreve a mesma sentinela. Distinguir mundo novo de metadado perdido. | M/G; segurança da abertura |
| MIN-01 | P1 condicional, duas sondas independentes | Mochila cheia abaixo do piso cancela quebra; seta aponta através da parede de minério. Saída emergencial funciona, porém perde bônus físico. Oferecer recuperação segura sem prêmio extra. | M; sessão e dupla |
| PRO-01 | P1, diferencial de estado | `fortune_1=0` conta nó, bônus, sinergia e reembolso que deveriam ser zero. Representação canônica e teste de recarga. | P/M; codec e perfil |
| N1 | P2, exportação de blocos | Seta (59,64,16) aponta norte quando a volta exige sul. | P; piso e teste direcional |
| N2 | P2, coordenadas | Atalho e NPC coincidem (61.5,65,-62.5). Separar recepção e chegada. | P; colisão visual |
| N3 | P2, rota + regra econômica | Segredo de 5.000 FC a 2 blocos da rota guiada; recompensa automática. Tornar descoberta deliberada; preservar ID. | M; balanceamento |
| N4 | P2, malha | 156 de 13.718 colunas inequívocas têm rótulo HUD divergente do polígono. Regra única de distritos. | P/M; HUD e ambiência |
| N5/N6 | P2, hipótese visual/geométrica | Árvore fora do raio de reação no caminho principal; componentes suspensos não intencionais a verificar. Dar propósito às peças e aproximar a árvore da circulação. | M; proposta de planta e validação real |
| MIN-02/03/04 | P2, gerador e regras | Oito poços repetem 435 ladrilhos/3.444 alvos; zona mal indicada e saída a dois blocos de ré. Duas etapas com decisões próprias e rotas claras. | G; protótipos e aprovação de planta |
| MIN-05/06 | P2/P3, inspeção | Luz das escadas precisa de teste do motor; regeneração padrão ocorre depois do prazo da rodada. Informar a regra real. | P/M; gameplay |
| PERF-01 | P2, servidor dedicado | Geração + preenchimento frios: 218–551 ms; reaproveitando sala 7–44 ms. Diminuir bloqueio da thread, medir antes/depois. | M/G; fila, isolamento de sessão |
| UX-03 (sobreposição) | P2, reconstrução de glifos | Linhas RAM/perfil no M > Desempenho sobrepostas (y+48, y+52). Separar linhas e testar 720p. | P; layout |
| UX-01/02 | P2, inspeção de regras | Orientação de saída desaparece no perfil mínimo; duas instruções da Veia redundantes. Manter alternativa estática, inclusive movimento reduzido. | P/M; HUD |
| PROG-04 | P2, simulação | Ritmo pode ficar excessivo sem equipamentos e explicações. Em 4 cenários, o XP e vazão, não o preço dos portais, são gargalo. Medir sessões antes de alterar economia. | G; playtest |

| UX adicional | P2/P3, código | Revelação de cartas ignora movimento reduzido; dica fixa de clique após remapear. | P/M; acessibilidade |
| PROG-02/03/05/06 | P2, regras | Vitrine indica ativação sem Joia; talento inativo no kit atual; pacote inicial diverge da loja; bossbar nomeia guardião que ainda não é entidade. Explicar estados sem mudar ganhos já adquiridos. | P/M; UI e regras |
| ENG-04/05 | P2, código | Actions publica artefato antes da matriz de migração; atualização consulta uma vez e backups acumulam. Separar distribuição de teste, permitir checagem manual e retenção segura. | P/M; CI e atualizador |

P = pequena; M = média; G = grande (estimativa relativa, não prazo prometido). Ver detalhes por agente, coordenadas, fontes e reproduções nos anexos.

## O mapa precisa mudar de lógica, não só de aparência
- **Nexus:** manter cada serviço em sua região reconhecível, com chegada na Praça, cartas à esquerda, ida para Ferro à direita, volta pela Doca e venda sem atravessar portais. A árvore deve aparecer como desvio convidativo e viva sem depender de partículas, e a cenografia industrial deve ligar-se à estrutura real. Santuário atual preservado; Santuário Cósmico futuro é expansão endgame.
- **Minas:** a entrada/patamar e a frente de lavra são os dois momentos atuais, não duas fases universais reais. Propor protótipo Ferro (triagem + talude/veio/volta pelo guincho) e Cristal (geodo e duas faces com escolhas distintas), seguido por Magma, Glacial, Radioativa, Abissal, Cósmica e Fluxo. Não avançar até ouvir o jogador sobre os protótipos; manter IDs, licenças, Ressonância, recompensas, solo/dupla e compatibilidade.

## Roadmap de reconstrução — sem apagar as expansões anteriores
1. **R0 — segurança.** Regressões sentinelas antigas e dados ausentes, lógica do rank zero, recuperação da mina. Fazer revisão cruzada independente; CI completo e JAR correspondente. Sem alteração do layout grande.
2. **R1 — jornada legível.** Unificar setores/HUD, sinalização e destino; quadro de controles e acesso ao mapa, leitura da Veia, modo mínimo, traduções naturais. Playtest cego: entrar, minerar, retornar, vender, preparar, abrir Cartas e distinguir Árvore/Santuário.
3. **R2 — planta aprovada.** Apresentar esquema Nexus e variantes Ferro/Cristal. Testar os dois momentos, sem perder a capacidade da área minerável; medir colisão, iluminação, presença de NPCs, retorno, solo/dupla. Só integrar mapa grande após aprovação explícita. Depois, estender as outras seis.
4. **R3 — fluidez e multiplayer.** Reduzir bloqueios de geração, teste cliente/servidor em computadores modestos; convites, expulsão, desconexão, recebimentos independentes. Provar troca/backup e reabertura do atualizador em ambiente real.
5. **R4 — profundidade de jogo.** Medir compras e evolução do novato ao endgame; revisar XP/vazão, não cortar preços às cegas; manter cartas/ferramentas relevantes.
6. **R5 — retomar Legado 0.48–0.55.** Renascimento, seis Joias, sinergias, Santuário Cósmico, guardiões, Prova, Estalo e Ascensão; Nexus Vivo, Aurora, árvore, oito minas, PT-BR/EN, ressonância, maestria, multiplayer e saves permanecem. A sequência de versões não é alterada pela auditoria.

## Portão de aceitação
- Reproduzir os defeitos e fazer os testes rejeitarem a versão anterior; testar de novo após correção.
- Validar Gradle, CI, JAR e assets/traduções da mesma revisão, e validar migrações em cópias isoladas. Não liberar candidato como estável só porque compila.
- Teste físico em cliente: captura da entrada, rota, minas/ambos os momentos, HUD 720p, mãos/efeitos da Manopla por estágio, movimento reduzido e duas contas reais. Medir FPS/frame time/MSPT com contexto de hardware. Nenhuma dessas métricas de cliente foi inventada.
- Critério de experiência proposto: quatro de cinco novatos conseguem jogar a primeira jornada sem instrução externa e explicar a escolha da frente de lavra; provam a volta segura e a venda. O critério depende de teste real, ainda não executado.
- A auditoria não está encerrada no sentido de confirmar todas as falhas da partida real: as sondas verificaram comportamentos específicos, os screenshots do usuário não identificam a revisão exata e falta o cliente gráfico/multiplayer real. As revisões devem seguir as correções sem substituir essas validações.

## Anexos por agente
01 Nexus (Atlas), 02 Minas (Nina), 03 Progressão (Rio), 04 Arte/UX (Sol), 05 Engenharia (Íris), 06 Inspeção independente (Vega), com diagramas derivados do código e logs/sondas. Os mapas são técnicos, não fotografias do jogo. O plano de reconstrução é proposta para avaliação.
