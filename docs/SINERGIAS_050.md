# 0.50.0 · Sinergias do Infinito — caderno de jogo e protótipo

**Protocolo da candidata: 36 (a 0.49 usa 35). A ação 11 ganha semântica para composições nomeadas; cliente e servidor precisam da mesma geração.**

**Estado: candidata de trabalho 0.50 separada da compilação 0.49. Máquina de estados executável e adaptador para o mod escritos. Não é uma release nem gameplay validado.** Alvo: Minecraft 1.21.1 / NeoForge 21.1.244 / Java 21. Depende das seis técnicas de 0.49 aceitas. O Santuário não é dependência nem entra neste pacote. Fonte de escopo: ROADMAP.md e docs/LEGADO_DO_INFINITO.md da main de referência 6f3483f4e082601f77690abdac3d73707568a880, após R1/R2/0.49.

## Como decidir, durante a rodada

- **Colapso Cósmico** (Poder + Espaço): escolha uma veia exposta que quer preservar. Cave manualmente outro minério alinhado, do mesmo andar, a 2–6 blocos dela. A rocha comum entre as duas cede de volta para a marca, sem minerar a veia no automático. Pode abrir uma galeria precisa sem o desperdício de uma esfera; exige ler a geografia. Até cinco blocos, um a cada dois ticks; outro minério, vazio ou bloco protegido interrompe a linha.
- **Paradoxo Temporal** (Realidade + Tempo): marque um piso seguro, saia para minerar e decida se quer **voltar**. O retorno após coleta válida arma o refino de uma unidade da próxima extração manual por até 3 segundos. Não restaura minério, relógio, experiência nem mochila. Escolha entre explorar mais ou voltar antes de se fechar a janela. Se outro jogador ocupar a âncora nada é teleportado.
- **Legião Espectral** (Alma + Mente): em dupla, você marca um minério exposto para o parceiro. Quando ele o minera manualmente, você recebe energia; aí é sua vez de marcar e minerar outro tipo para devolver a carga. Em solo as funções se alternam na mesma pessoa. Não há exército de entidades nem enxame quebrando minério sozinho. Três pulsos totais, tipos alternados, filão distinto a cada vez; consumir uma marca cujo minério mudou não dá energia. A morte, fim da sala, desconexão, alteração da combinação ou afastamento da dupla corta o vínculo. A pessoa que deve minerar recebe uma instrução e a direção da marca. Todos os participantes precisam de uma ferramenta ou carta com poder ativo para receber energia; sem isso, a conjuração não gasta a recarga.
- **Ruptura do Universo** (Poder + Espaço + Realidade): selecione uma plataforma visível segura e atravesse. Antes de extrair, pode desistir e voltar sem qualquer recurso. Se minerar até cinco blocos da chegada, **a volta fecha**, abre-se uma fratura curta nos até dois blocos de rocha comum atrás do alvo e há possibilidade de refinar até duas unidades de extrações reais distintas de tipos alternados. Assim, atravessar não é, sozinho, o prêmio: o jogador escolhe a margem para onde quer se comprometer.

## Contrato de custo e autoridade

- Ativação deliberada da composição exata; não substituir o X normal, Estalo, ou ação 11 individual. O menu e os lembretes locais descrevem a escolha, por exemplo **Voltar sem extrair** × **Extrair e fechar a volta**. As outras 31 combinações continuam disponíveis pelo X normal. Não encher o menu de botões inertes.
- Exige nível 2 em todas as pedras participantes, respeitando a ordem de desbloqueio. CD usa a recarga normal compartilhada (24 s para duplas; 30 s para trios). Espaço/Tempo gastam a mesma oportunidade individual da rodada ao abrir a sessão válida. Um pedido inválido não inicia CD. Duração: 5, 7, 8 ou 6 s conforme o poder. Um uso confirmado não pode ser repetido para estender a janela. Alterar a seleção durante uma sinergia termina a sessão anterior sem devolver recarga. Uma tentativa de teleporte só confirma o ramo quando a posição autoritativa do servidor é a selecionada.
- Apenas servidor escolhe alvos, posição/rotação, minério e parceiro. Par é o vínculo autorizado e a rodada individual de cada participante na mesma sala/geração; não basta estar perto ou no mesmo servidor. Revalidar ferramenta vinculada, vida, alcance, relógio, capacidade, modo de jogo, consentimento da dupla e proteção do bloco sob o colega. Não operar no Nexus.
- Tiny-state: uma sessão por conjurador, coordenadas limitadas, até 5 operações de rocha por Colapso ou 2 por Ruptura, até três posições visitadas pela Legião. Sem ciclo de varredura por dimensões. Campos transitórios são descartados ao trocar de rodada, dimensão, geração da sala ou desconectar. Posicionamento é relativo à sala e não carrega chunks.
- Os contratos “fraturar”, “energia” e “teleportar” fazem uma ação comum existente, nunca o equivalente a criar drops, escrever blocos arbitrários ou adicionar XP. A transação de refino recebe somente o lote manual da nova extração, pós-bônus e já limitado à capacidade; GemMastery.refine troca 1:1. Só consumir saldo se o coletor real confirmar o lote. Não chamar accepted antes de refine para o mesmo recibo. O relógio usa ticks monotônicos do nível.

## Matriz de decisão: todas as combinações
Critérios: (a) decisão que muda a rota ou estratégia; (b) efeito e limite reconhecíveis sem legenda; (c) proteção a mochila/dupla; (d) não apagar o papel da ferramenta e das Joias isoladas. **Nomeada** = sessão nova ligada ao adaptador na árvore isolada, não publicada. **Normal** = conservar composição pelo X sem técnica adicional. **Reserva** = hipótese futura; não anunciar nem implementar sem demonstrar vantagem.

| Dupla | Decisão | Por quê |
|---|---|---|
| Poder + Espaço | Nomeada: Colapso | Abrir uma linha até uma veia preservada é diferente de quebrar um volume ao acaso. |
| Poder + Realidade | Normal | Uma onda que transmutasse cada bloco favoreceria produção em massa em vez de mira. |
| Poder + Alma | Normal | Energia obtida por quebras derivadas apagaria a exigência de minerar à mão. |
| Poder + Tempo | Reserva | Um golpe atrasado ou repetido só vale com um objetivo temporal; repetir drops, nunca. |
| Poder + Mente | Normal | Foco em minério e fratura ampla já oferecem duas prioridades; somá-las não cria outra decisão. |
| Espaço + Realidade | Normal | O risco de atravessar e o custo do refino passam a ter consequência real no trio Ruptura. |
| Espaço + Alma | Reserva | Resgatar parceiro exige acordo sobre destino; não deslocar aliados à força. |
| Espaço + Tempo | Normal | Manter a escolha de âncora/alcance; teleportes em cadeia apagariam o desenho da mina. |
| Espaço + Mente | Reserva | Uma observação guiada de filão pode ser útil, mas precisa mostrar direção sem exigir partículas. |
| Realidade + Alma | Normal | Converter energia em moeda gera incentivo a acumular energia fora da extração. |
| Realidade + Tempo | Nomeada: Paradoxo | Escolha de retorno e refino de uma coleta futura; sem rollback de bens. |
| Realidade + Mente | Normal | Um eco que transmute tudo duplicaria o papel da técnica manual de Realidade. |
| Alma + Tempo | Reserva | Um resgate de vínculo não pode prolongar a rodada do parceiro sem decisão dele. |
| Alma + Mente | Nomeada: Legião | Marca, revezamento e apoio; não é um multiplicador nem um enxame maior. |
| Tempo + Mente | Normal | Repetição automática de uma extração anterior deveria ficar impossível, não virar habilidade. |

| Trio | Decisão | Por quê |
|---|---|---|
| Poder + Espaço + Realidade | Nomeada: Ruptura | Há uma escolha irreversível visível: voltar ou colher e assumir o outro lado. |
| Poder + Espaço + Alma | Normal | Acrescentar energia ao Colapso sem esforço próprio desvaloriza Alma. |
| Poder + Espaço + Tempo | Normal | Uma abertura com teleporte e rewind remove rota e retorno ao mesmo tempo. |
| Poder + Espaço + Mente | Reserva | Enxame poderia marcar galeria, mas não deve resolvê-la automaticamente. |
| Poder + Realidade + Alma | Normal | Evitar refino mais energia em uma só ação derivada. |
| Poder + Realidade + Tempo | Normal | Não reusar material de uma fratura no retorno do Paradoxo. |
| Poder + Realidade + Mente | Normal | Uma quebra seletiva que já refina e enche a bolsa dispensa a ferramenta. |
| Poder + Alma + Tempo | Normal | Um crédito por “eco” de quebra passada confundiria autoria da extração. |
| Poder + Alma + Mente | Reserva | Um relevo que responda ao revezamento é possível depois de playtest da Legião em dupla. |
| Poder + Tempo + Mente | Normal | Quebrar duas vezes o mesmo alvo ou prever todos os alvos destrói a escolha. |
| Espaço + Realidade + Alma | Reserva | Entrega cooperativa é interessante, mas é preciso recusar transferências involuntárias de itens. |
| Espaço + Realidade + Tempo | Normal | Combina teleporte e refino sem uma escolha nova além de Ruptura/Paradoxo. |
| Espaço + Realidade + Mente | Normal | Revelação e seleção de minério não justificam transportar recurso sem extrair. |
| Espaço + Alma + Tempo | Normal | Resgate do grupo não pode mover jogadores ou alterar seus cronômetros. |
| Espaço + Alma + Mente | Reserva | Uma trilha cooperativa pode caber na Prova; testar sinalização primeiro. |
| Espaço + Tempo + Mente | Normal | Navegação automática entre marcas eliminaria leitura do terreno. |
| Realidade + Alma + Tempo | Normal | Refino e recarga após retorno são dois pagamentos para a mesma ação. |
| Realidade + Alma + Mente | Reserva | Jogadores poderiam trocar o papel de batedor/refinador em um desafio próprio, não na economia atual. |
| Realidade + Tempo + Mente | Normal | Duplicaria o Paradoxo com marca sem oferecer custo ou risco adicional. |
| Alma + Tempo + Mente | Normal | Repetir uma marca na Legião remove a exigência de alternar posições/tipos. |

## Evidência e próximos gates
- Handoff anterior recuperado integralmente pela Library e verificado por SHA-256. Reaplicado sem conflito na main **6f3483f4e082601f77690abdac3d73707568a880** (R1 + R2 + 0.49). Não foi feito push, merge ou publicação.
- Suíte completa `bash tools/test.sh` com Java 21 executada sobre essa candidata e retornou 0; 62 verificações exclusivas de domínio, 3.314 das técnicas individuais, regressões cumulativas e oito minas. O teste de domínio classifica 35 combinações e verifica expiração, geração, replay, recarga, autorização individual e refino sem duplicação. Resultado em regression.log do handoff. Sintético ≠ gameplay.
- O adaptador limita o contato a minério nativo dentro da câmara e só confirma travessia se a posição do servidor for alterada para o destino exato. O proprietário pode cancelar trocando a seleção; o tempo de recarga e flags de uso não são devolvidos. Feedback PT-BR/EN, direção/distância em texto; efeitos reaproveitam os campos 3D existentes, não alegação de quatro animações inéditas.
- Gate dedicado `bash tools/test_synergy_server.sh`: compila fixture em cópia descartável, registra dois FakePlayers na consulta espacial real, usa GameMode para destruir minérios nativos e receber recibos. Verifica nível/UUID, alvo real de raio (sincroniza yaw da cabeça), fratura limitada, bloqueio por parceiro ocupando destino, retorno e refino, opt-in de dupla, três pulsos/sem quarta, gasto uma vez, alteração de máscara e cancelamento fora da câmara. Antes da entrega, este gate foi revisado estaticamente, não executado em Minecraft: a resolução de ModDev 2.0.148 falhou na configuração local. O CI da 0.49 havia confirmado as seis Joias individuais antes da base integrada; não equivale ao gate desta 0.50.
- A CI candidata executa o gate das seis Joias e das quatro sinergias logo após build + validação JAR, ANTES de migrações lentas, e preserva todas as etapas anteriores. Em falha, imprime logs completos; exporta logs e crash reports. Um Gradle exit 0 sem marcador válido é falha.
- Pendentes: compilação NeoForge com rede funcional, execução real do novo gate, eventuais correções encontradas, JAR de release e handshake 35↔36. Dois clientes humanos na mesma versão e verificação visual/sonora (movimento reduzido/partículas desligadas) são gates distintos da fixture. Não há FPS, captura real ou validação LAN neste pacote.
- O patch deliberadamente não muda `mod_version`: a árvore é de trabalho 0.50 baseada em 0.49, **não deve ser publicada como 0.49**. Na branch de release separada, atribuir 0.50.0 somente após aceitação, atualizar README/ROADMAP/PROJECT_STATE/NEXT_TASK/CHANGELOG e registrar as evidências; 0.51/Santuário e demais fases permanecem independentes.
