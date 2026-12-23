# MineFlux · Aceite da candidata pelo responsável

**Estado inicial: não executado.** Preencha com a versão e o arquivo que realmente abriu. Não transfira resultados de outra candidata. Uma imagem do modelo, teste sintético ou servidor sem cliente não substitui uma partida.

- Responsável / data: ____ · commit-base: `b04d70c` · hash do patch efetivamente aplicado: ____ · SHA-256 do JAR em uso: ____
- Minecraft 1.21.1 / NeoForge (versão exata): ____ · JDK 21: ____ · SO, launcher, GPU e escala da interface: ____.
- Use **somente instâncias, contas de teste e mundos descartáveis**. Gere mundos históricos com a versão correspondente e feche o jogo/servidor antes de copiar. Conserve a matriz original fechada e intocada; cada ensaio começa numa cópia independente. Nunca mova metadados, altere permissões nem experimente um instalador no perfil de jogo habitual.
- Em cada resultado, anote **aprovado / falhou / bloqueado / não executado**, evidência (log, captura ou vídeo), versão e observação. Guarde as evidências fora da pasta do mundo, sem dados de login. Se faltar uma versão, segunda conta, cliente gráfico ou bancada de falhas, deixe o caso correspondente pendente.

## 1. Integridade dos mundos

**M1 · Migração conhecida v29–38.** **Pré-condição:** para cada versão de *layout* de 29 a 38, uma cópia de um HUB realmente gerado naquela versão, não apenas um número alterado no NBT. Na versão de origem, ponha um bloco sentinela e um baú identificado com sete diamantes numa área do Nexus sujeita à migração; anote dimensão, coordenadas, conteúdo e saldo do jogador de teste. Pare o servidor e tire uma cópia fria. **Passos:** abra só a cópia com a candidata; entre no Nexus, confira os marcadores, encerre normalmente, reabra a mesma cópia e confira de novo. Compare também se NPCs/estações não se multiplicaram na segunda abertura. **Esperado:** nenhuma sentinela apagada, baú e inventário preservados, nenhuma duplicação, progresso mantido. Registre preservação ou retenção conservadora separadamente: uma migração bloqueada não conta como migração bem-sucedida.

| Layout | Resultado após abrir / reabrir | Coordenadas e evidência |
|---|---|---|
| 29 | ____ / ____ | ____ |
| 30 | ____ / ____ | ____ |
| 31 | ____ / ____ | ____ |
| 32 | ____ / ____ | ____ |
| 33 | ____ / ____ | ____ |
| 34 | ____ / ____ | ____ |
| 35 | ____ / ____ | ____ |
| 36 | ____ / ____ | ____ |
| 37 | ____ / ____ | ____ |
| 38 | ____ / ____ | ____ |

**M2 · Nexus existente sem metadado, em dedicado.** **Pré-condição:** segunda cópia descartável com regiões do Nexus, sentinela, baú e NPCs registrados; servidor parado. **Passos:** mova *somente na cópia* o arquivo de metadado `<mundo>/dimensions/mineflux/hub/data/mineflux_hub.dat` para a pasta de evidências. Mantenha as regiões e os demais dados. Inicie o servidor dedicado, solicite entrada, registre o aviso e o log. Pare, reabra e repita. Confirme o estado dos marcadores e entidades em modo de inspeção, sem restaurar o arquivo na cópia até terminar. **Esperado:** o Nexus não é tratado como novo, reconstruído ou liberado por engano; metadado não é recriado automaticamente, baú/sentinela/entidades continuam preservados nos dois arranques. **Resultado / evidência inicial e após reiniciar:** ____.

## 2. Uma rodada com duas pessoas

**D1 · Convite e desconexão.** **Pré-condição:** duas contas reais de teste A e B, em clientes separados no mesmo servidor, ambos no Nexus e aptos à Ferro. **Passos:** em **Dupla privada** (K por padrão), A convida B; desconecte B antes de aceitar, reconecte e confira os dois painéis. Repita desconectando A. Por fim envie um convite novo e aceite-o. **Esperado:** convite antigo não inicia rodada após reconectar; ninguém fica preso a ele; o novo convite coloca os dois na mesma sala privada, sem criar duas rodadas para a mesma conta. **Resultado A saiu / B saiu / novo convite:** ____ / ____ / ____.

**D2 · Resgate da mochila.** **Pré-condição:** rodada ativa em dupla, A no poço com mochila cheia, B ainda na sala, tempo suficiente; anote ID, mochila, XP e saldo de ambos. **Passos:** com B ocupando um destino candidato, A usa **Voltar à borda**, não **Encerrar**. Repita a solicitação já na borda. Confira tempo, mochila e saldo, e só então conclua pelo trajeto normal. Em nova rodada tente com mochila vazia. **Esperado:** pouso livre e apoiado na sala correta (ou recusa se não houver espaço); B não muda de lugar; resgate não encerra, vende, paga bônus nem prorroga tempo; mochila vazia não dá direito ao resgate. A conclusão normal não credita duas vezes. **Resultado / saldos antes e depois / evidência de ambos os clientes:** ____.

## 3. Leitura e interação no cliente real

**V1 · 720p, controles e movimento reduzido.** **Pré-condição:** janela de jogo a 1280×720, sem confundir com a resolução total da tela; registre escala da GUI e idioma. **Passos:** abra Desempenho, aplique movimento reduzido (por exemplo, perfil Mínimo), abra Guia → rota/detalhes e revele uma carta no Pavilhão. Remapeie **Usar** nos controles e repita a leitura em PT-BR e EN-US. Repita a revelação com movimento normal. Fotografe as duas linhas RAM/recomendação e grave a revelação. **Esperado:** rótulos e botões não se sobrepõem nem cortam instruções essenciais; guia usa o controle efetivo; a carta continua legível, sem virar ou orbitar no modo reduzido; em movimento normal há animação, sem alterar resultado ou recompensa. **Resultado / língua / escala / arquivo:** ____.

**V2 · Chegada, placas e segredo.** **Pré-condição:** cliente 720p, moeda inicial anotada e perfil que ainda não recebeu o segredo do Pavilhão. **Passos:** do menu do Nexus use o atalho de Evolução/Santuário; ao chegar, procure o NPC e converse. Volte pela rota sinalizada ao Pavilhão: atravesse a entrada de pé sem procurar segredo. Leia a indicação no mundo e tente descobrir a ametista de propósito; repita, saia e reentre no mundo e tente de novo. Confira também com um perfil descartável que já tinha o segredo. **Esperado:** chegada com os pés apoiados e sem atravessar NPC; placas e instruções legíveis e coerentes com a direção real, sem depender de uma explicação externa; passar normalmente não paga, a descoberta deliberada rende **5.000 Moedas Flux uma vez por perfil**, e a antiga descoberta não paga de novo. Compare mundo novo e cópia já populada; registre o que viu, não só os nomes no código. **Resultado / posição / saldo antes e depois / captura:** ____.

## 4. Atualizador (instância descartável sem saves)

**U1 · Consentimento, interrupção e hash.** **Pré-condição:** launcher e instância de ensaio independentes, JAR antigo copiado com SHA-256 anotado; ambiente de teste com versão nova verificável ou respostas controladas, sem substituir o feed de produção. **Passos:** abra o jogo, confira o aviso e recuse. Reabra e aceite, primeiro interrompendo o download, depois com um payload de teste cujo hash não corresponde ao anunciado. Registre cada erro. **Esperado:** sem download de JAR antes do aceite; falha de rede e de integridade informadas, sem substituição nem relançamento; uma única cópia ativa e seu hash antigo em `mods/`. **Resultado recusa / rede / hash:** ____ / ____ / ____.

**U2 · Substituição e restauração.** **Pré-condição:** cópias independentes da mesma instância de teste, atualizador funcional, artefatos e hashes conhecidos. **Passos:** faça um ciclo bem-sucedido: confirme, feche o jogo, reabra e identifique a versão carregada. Em outra cópia, use uma bancada que induza falha de verificação **após a troca**; depois de o instalador encerrar, compare o JAR ativo com o backup e abra a instância. Falha antes da troca comprova apenas prevenção, não rollback. **Esperado:** sucesso deixa um único JAR ativo da nova versão; em falha pós-troca, o antigo é restaurado íntegro e inicia. Registre qual launcher reabriu sozinho, pediu ação ou não reabriu. Sem injeção segura desse ponto de falha, marque o rollback como **bloqueado**. **Resultado sucesso / rollback / launcher:** ____ / ____ / ____.

**U3 · Poda de transações.** **Pré-condição:** bancada controlada na instância descartável, com inventário de transações e datas conhecidas; inclua três recentes, uma antiga concluída e uma ainda pendente/falha não lida. **Passos:** rode o ciclo do atualizador que verifica as transações antigas. Compare diretórios, conteúdos e hash do JAR antes/depois; repita com transação de instalação ativa e novamente após seu término. **Esperado:** preserva as três mais recentes, pendências, falhas ainda não vistas e dados não reconhecidos; remove apenas antiga concluída elegível; não disputa a instalação em andamento nem muda o JAR ativo. **Resultado / inventário antes e depois:** ____.

## 5. Build e decisão

**B1 · Gradle, CI e JAR exato.** **Pré-condição:** checkout limpo da candidata identificada, JDK 21 e dependências disponíveis; diretório de evidências fora do save. **Passos:** execute `./gradlew test --console=plain` e `./gradlew build --console=plain` (Windows: `.\gradlew.bat`); salve a saída completa e código de saída de cada comando. Rode também `bash tools/test.sh` onde suportado. Assegure que os testes realmente rodaram: `NO-SOURCE`, tarefa pulada ou falha de download não comprovam aprovação. Confira CI do mesmo commit, abra o JAR de produção de `build/libs/` para conferir metadados NeoForge e assets PT/EN, calcule seu SHA-256 e registre o arquivo efetivamente carregado no cliente e no servidor. Não publique nem crie release como parte deste roteiro. **Esperado:** build e regressões concluídas, JAR íntegro e identificável, logs e CI atribuíveis ao mesmo código. **Resultado test / build / suíte / CI / SHA-256 / logs:** ____.

**Decisão do responsável:** ____ · **Casos pendentes ou reprovados, próximo passo e responsável:** ____. Perda de marcador, duplicação, sobrescrita de save ou troca indevida do JAR interrompem o aceite; guarde a cópia e os logs para diagnóstico.
