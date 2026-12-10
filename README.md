# MineFlux 0.13.0 — Advanced Arsenal

## Arsenal modular

Na Oficina da Engenheira, abra **Módulos** para comparar seis projetos em três encaixes por ferramenta: cabeça (precisão ou área), núcleo (velocidade ou venda) e soquete (recursos raros ou recarga de poder). Projetos custam 900, 1.800 e 3.600 FC por encaixe, são comprados uma vez e podem ser instalados gratuitamente em qualquer ferramenta possuída. A troca é server-authoritative e só ocorre no HUB, perto da Engenheira e fora de uma rodada.

Cada ferramenta mantém sua própria configuração. Os módulos não equipados são neutros; bônus de velocidade, crítico, área, venda, prospecção e recarga são capturados na entrada da mina. O fator de venda fica congelado no recibo, portanto trocar módulo depois não altera venda pendente. Saves antigos recebem inventário e encaixes vazios.

## Presets de build — v0.12.0

No álbum de cartas, abra **Presets de build** para salvar até três combinações da ferramenta selecionada e do deck. Aplicar valida ferramenta, requisitos, cartas e espaços no servidor sem comprar itens. Os presets permanecem compatíveis: selecionar um preset também preserva a configuração modular daquela ferramenta.

## Economia de progressão — v0.11.0

As evoluções da mochila e das ferramentas agora usam `ceil(P0 × 1,65^n)`, preservando o primeiro custo de cada linha. A simulação `tools/EconomySim.java` compara volume, alvo perfeito (limite superior sem tempo de busca), recibos, unidades aceitas, capacidade e primeiras compras no Ferro. No modelo inicial (45 tentativas/min a velocidade 1,0, ajustadas para 0,60 na ferramenta de serviço), o recibo médio foi 206,36 FC por rodada de 180 s; a Picareta Industrial ficou acessível em uma rodada em 99,45% de 10.000 cenários. São hipóteses reproduzíveis, não medições de jogo. Preços de venda-base, multiplicadores e recibos existentes foram preservados.

`CoreTest` passou com JDK 21 (`OK: 573983 posições, 12157 caminháveis`), incluindo instalação, efeitos, preservação nos presets e fator de venda congelado. O build Gradle foi executado, mas permanece bloqueado por referências preexistentes a `Entity.swinging` em `GearAnimation.java` e `QuantumAnimation.java`; não reportou erros nos arquivos alterados desta versão. Cliente visual, multiplayer real e migração de save anterior ainda precisam ser validados.

## Árvore de habilidades — v0.10.11

Na tela **M → Árvore e melhorias**, a árvore foi reorganizada em cinco ramos visuais: Extração, Poder, Tecnologia, Economia e Utilidade. Cada ramo mostra seus oito nós conectados; selecione um nó para consultar efeito, nível requerido, custo em pontos, pré-requisito e estado de desbloqueio. As compras, pontos, redefinição paga e validação no servidor continuam usando a progressão existente. IDs dos nós, efeitos, protocolo e formato dos saves foram preservados.

## Equipamentos Blockbench — v0.10.10

## Fragmentador Quântico V2

Os cinco equipamentos usam novos meshes/texturas e poses pré-geradas a partir dos JSONs de animação. O predicate `mineflux:animation` alterna idle, locomoção, mineração/canalização e impacto; clips `equip`/`unequip` ainda não têm gatilho. O Fragmentador usa o V2 de 275 cubos e oito poses para `idle`, `mining` e `charged`; rotações multi-eixo são aproximadas pelo eixo dominante.

![Prévia do Fragmentador Quântico V2](docs/preview_fragmentador_quantico_v2.png)

![Prévia dos equipamentos Blockbench](docs/preview_equipamentos_blockbench.png)

Esta é a prévia fornecida com o BBModel. A inspeção do item dentro do Minecraft fica para a verificação gráfica no cliente.

## Maestria das ferramentas

Minere com uma picareta evolutiva para avançar três metas persistentes: blocos manuais quebrados, unidades realmente aceitas pela mochila e valor-base desses minérios em Fluxcoins. Quebras de área/cadeia, poderes ativos, coleta rejeitada e blocos fora da câmara não contam. A Oficina da Engenheira exibe o progresso e oferece **Confirmar evolução** quando as metas do próximo nível forem cumpridas. A confirmação é validada no servidor e mostra partículas e som. A evolução paga continua disponível como alternativa.

Os contadores são campos opcionais do perfil; saves anteriores abrem com progresso de maestria zerado, preservando saldo, equipamentos, cartas, recibos e fatores congelados. Protocolo de rede 14.

# MineFlux 0.10.8 — Great Rebalance

## Equilíbrio 0.10.8

A quebra ficou mais lenta (fator global 0,60 nas minas, teto de 1,75× para aceleração acumulada, Frenesi +40%) e as picaretas foram reduzidas (Plasma 1,50 a 1,90; Industrial 1,00 a 1,20). O XP por unidade agora é `2 + 2 × mina` e a curva de nível ficou mais longa (nível 18 em torno de 5 h pelo simulador). As cartas de venda mais fortes foram reduzidas, o ganho por nível de carta caiu de 25% para 15%, os bônus de venda e velocidade da árvore e dos upgrades foram reduzidos, e a mochila evolui mais (+96 por tier, +48 por melhoria). **Os poderes que localizavam minério foram removidos:** a Picareta Industrial tem o Golpe Reforçado (quebra o bloco mirado e o seguinte) e a Cristalina tem o Estilhaço Cristalino (quebra o bloco mirado e até três minérios vizinhos). Rode `tools/BalanceSim.java` para recalcular o ritmo.

# MineFlux 0.10.7 — Mining Frenzy & Card Inventory

## Inventário virtual de cartas

Pressione **C** (reconfigurável em **Opções → Controles → MineFlux**) para abrir o álbum em qualquer lugar. O deck fica no topo; cartas adquiridas aparecem em grade compacta. Arraste cartas para equipar e trocar, arraste do deck para a coleção para retirar, ou use **Shift + clique** para alternar rapidamente. O botão **Desequipar tudo** preserva coleção, níveis, cópias, espaços, Parede de Fluxo, sorteios pendentes e evolução. Filtros por raridade, efeito e nível, pesquisa, tooltip e prévia de fatores/sinergias ajudam a preparar builds.

Durante uma expedição, o álbum abre em modo de consulta. O deck e os atributos da expedição permanecem congelados; alterações ficam liberadas após o retorno. O servidor valida cada operação, cópias disponíveis e revisão do álbum. Cartas continuam exclusivamente na coleção virtual, nunca no inventário vanilla.

## Mining Frenzy

Golpes manuais válidos carregam o frenesi; combo e melhorias do Nexus aceleram a carga. Ao atingir 100%, pressione **G** (reconfigurável) com a ferramenta da expedição na mão principal. Por 12 segundos, a velocidade de quebra aumenta 75%, com faíscas no equipamento, partículas e som próprios. Depois há recarga; a melhoria **Núcleo de Frenesi** aumenta carga e duração e reduz a espera. A carga tem teto e quebras derivadas não a geram.

## Powers

Use **V** para o poder da ferramenta ou **B** para o da carta durante a rodada. Reconfigure em **Opções → Controles → MineFlux**. O HUD mostra energia, custo e recarga. A primeira carta compatível na ordem do deck fornece o poder de B.

Cada rodada começa com 40 de energia e comporta até 100. Quebras manuais aceitas no combo recuperam energia. Os poderes usam reservas e recargas existentes; a Sondagem Industrial ainda exige uma carga de combo.

## HUB e Galeria de Portais

O Nexus ocupa agora um disco de 145×145 blocos. A galeria reúne os oito portais em uma fileira espaçada, com molduras de 11×12 blocos, campos maiores e displays 3D ampliados. Os gatilhos acompanham os novos centros durante a migração do layout 8 para 9; perfis e recibos são preservados. O corredor norte permanece livre; a reconstrução limpa blocos de terreno deixados dentro da área do HUB.

Use **V** para o poder da ferramenta ou **B** para o da carta durante a rodada. Reconfigure ambos em **Opções → Controles → MineFlux**. Segure a ferramenta emprestada na mão principal. O HUD mostra energia, custo e tempo até cada poder recarregar. A primeira carta compatível na ordem do deck fornece o poder de B.

Cada rodada começa com 40 de energia e comporta até 100. Cada quebra manual aceita no combo recupera 5. Os dois poderes usam a mesma reserva e têm recargas independentes, reduzidas pelos bônus do Nexus. A Sondagem Industrial continua exigindo uma carga de combo, que é consumida mesmo quando a busca está vazia.

| Origem | Efeito | Energia / recarga base |
| --- | --- | --- |
| Picareta Industrial | Golpe Reforçado: quebra o bloco mirado e o seguinte | 15 / 4 s |
| Picareta Cristalina | Estilhaço Cristalino: bloco mirado e até 3 minérios vizinhos | 20 / 7 s |
| Picareta Vulcânica | Corta o plano da face visada, conforme o nível da ferramenta | 30 / 9 s |
| Broca de Plasma | Perfura até quatro blocos a partir da face visada | 25 / 7 s |
| Extrator Abissal | Encadeia minério do mesmo tipo, conforme o nível da ferramenta | 30 / 9 s |
| Triturador Quântico | Atinge até oito minérios num raio de dois passos do alvo | 35 / 10 s |
| Fratura Sísmica | Corta um plano de 3 × 3 na face visada | 25 / 8 s |
| Efeito Dominó | Encadeia até quatro minérios iguais além do alvo | 25 / 8 s |
| Singularidade | Atinge até seis minérios num raio de dois passos do alvo | 30 / 9 s |
| Núcleo Instável | Atinge o alvo e os seis vizinhos pelas faces | 35 / 10 s |

Mire num bloco compatível do próprio poço para ativar poderes de corte. As quebras seguem as regras de resistência e capacidade da mochila virtual. Use a mesma versão 0.10.11 no cliente e no servidor.

## Histórico — 0.10.6 Portal Gallery Scale

HUB ampliado para 145×145 blocos, com os oito portais reunidos em uma galeria acessível (molduras de 11×12 blocos e gatilhos alinhados aos novos centros).

## Histórico — 0.10.5 Active Powers e Sondagem Industrial

## Histórico de desenvolvimento — Sondagem Industrial

Com a Picareta Industrial da rodada na mão principal, pressione V (reconfigurável) para sondar até 4 blocos. Cada sondagem consome uma carga de combo, inclusive quando não encontra minério. O resultado indica o minério mais próximo e suas coordenadas. Se a ferramenta estiver fora da mão principal, a barra de ação avisa e a carga é preservada.

# MineFlux 0.10.4 — Visual Collection

No HUB e nas minas, o HUD reúne posição, progresso de XP e saldo em painéis violeta. Durante a rodada, consulte tempo, lotação e bônus à direita.

A Galeria exibe oito portais 3D com o formato clássico do portal do Nether, moldura de obsidiana tingida pelo tema de cada mina e interior pixelado animado com cor e padrão próprios. No Minecraft, cada interior percorre 12 quadros em ciclo contínuo; no Blockbench o projeto Java mostra o primeiro quadro estático. Os fragmentos de Flux da coleta também são modelos 3D: surgem na quebra aceita, giram e convergem ao jogador. São projeções visuais sem colisão; os portais mantêm a interação pelos novos centros definidos na galeria, e os fragmentos não são itens coletáveis. Os projetos editáveis do Blockbench ficam em `models/blockbench/portals` e `models/blockbench/fragments`, com PNGs embutidos para abrir sem localizar texturas manualmente.

As propostas de jogo, economia e execução estão em [GAME_DESIGN.md](GAME_DESIGN.md), [ECONOMY_DESIGN.md](ECONOMY_DESIGN.md) e [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md).

O golpe das ferramentas usa a animação nativa em primeira pessoa. Cada nicho apresenta nome, raridade e efeito. O servidor confere a mira, o alcance e a revisão antes de aceitar a escolha.

No Arquivo de Cartas, clique no centro da parede atrás do Curador para revelar três cartas. Clique com o botão direito no nicho de uma delas para escolhê-la. A carta equipa automaticamente se houver vaga. Fale com o Curador para conferir as cartas equipadas ou trocar seu deck.

As notas de atualização aparecem na abertura. No menu do Guia (tecla M por padrão), use **Tutorial** para aprender a minerar, vender e evoluir ou **Patch Notes** para rever o histórico desde 0.1.0.

Minecraft 1.21.1 · NeoForge 21.1 · JDK 21

## Compilar e testar

- Linux/macOS: `./gradlew build`. Windows: `gradlew.bat build` (com `JAVA_HOME` apontando para JDK 21).
- O build gera `build/libs/mineflux-0.13.0.jar` para a pasta `mods` do cliente e do servidor.
- `./gradlew runClient` inicia o cliente de desenvolvimento; `./gradlew runServer` inicia o servidor dedicado. `bash tools/test.sh` (ou compilação direta de `src/main/java/br/com/mineflux/core/*.java` e `tools/CoreTest.java` com `javac`/`java` 21) executa os testes do núcleo.
- Para rodar a simulação de economia: compile as classes de `core/` junto de `tools/EconomySim.java` em um diretório de saída e execute `java -cp <diretório> EconomySim`.
- Consulte [PROJECT_STATE.md](PROJECT_STATE.md) para o estado das verificações.

## Jogar

- **M** abre o menu do MineFlux. **H** leva ao HUB. **R** abre a mochila durante a rodada ou os últimos resultados. **C** abre cartas; **G** ativa o frenesi. Os atalhos são configuráveis em Controles. Os NPCs abrem os menus com clique direito.
- Entre por um dos oito portais ou fale com o Operador. O Ferro começa liberado; as minas avançadas exigem nível e fluxcoins. Reserve um espaço no inventário para a Picareta de Serviço.
- O relógio e a lotação aparecem no HUD. Termine pelo arco sul, por **H**, pelo botão da mochila ou pelo fim do relógio.
- No HUB, venda o conteúdo da mochila, melhore o equipamento ou escolha outra rodada. O Mercador abre os resultados e a Engenheira abre a oficina. Venda o recibo pendente antes de entrar novamente.
- Minerar recursos aceitos pela mochila concede XP. Cada nível paga fluxcoins e pontos de habilidade. A Mina de Cristal requer nível 5 e Magma nível 12; as minas avançadas exigem níveis 20 a 60, além de fluxcoins.
- A mochila recebe somente os recursos da sua rodada. Itens no inventário comum não entram na venda. As rodadas são destinadas ao modo sobrevivência, com o HUB em aventura. Criativo e espectador não iniciam rodadas.

## Histórico — Nexus Expansion Complete

- Ambientação do HUB inclui partículas e som local por distrito. No arquivo `mineflux-server.toml`, `hubParticleIntensity` controla a intensidade (0–3) e `hubAmbientSound` ativa ou silencia os sons.
- O Operador apresenta oito minas: Ferro, Cristal, Magma, Glacial, Radioativa, Abissal, Cósmica e Fluxo. Cada câmara recebe instalações do seu tema; regeneração, mochila, equipamento, cartas, habilidades e venda usam os mesmos validadores existentes.
- Portais originais mantêm seus centros e interações; cinco novos portais têm temas próprios. O menu do Operador mostra todas as minas em duas colunas, incluindo requisitos e custos.
- Quatro espaços de descoberta no HUB concedem fluxcoins uma única vez por jogador. Os registros ficam em SavedData do mundo, separados dos perfis existentes.
- A descoberta secreta atualmente concede moeda; cartas secretas e desafios com objetivos múltiplos continuam pendentes.

## Combo e cargas

Cada quebra manual com coleta aceita soma um passo ao combo. A janela padrão é de 60 ticks do servidor (`comboWindowTicks`). A cada cinco passos, a rodada concede uma carga, até três. Para gastar uma carga e garantir um crítico de integridade, mine um minério especial agachado com a ferramenta da rodada. A pausa encerra a sequência e conserva as cargas até o fim da rodada. Quebras derivadas e golpes parciais não avançam o contador. O HUD mostra sequência, tempo restante e cargas.

## Resistência mineral

Nos poços privados, diamante de ardósia, esmeralda de ardósia e detritos ancestrais têm 4, 6 e 8 pontos de integridade. Cada tentativa completa de quebra aplica potência. A picareta de serviço aplica 1 ponto e tem 5% de crítico. Equipamentos evolutivos aplicam 2 a 4 pontos e têm 7% a 15% de crítico conforme o nível. O crítico dobra o dano de integridade. Área e cadeia aplicam potência sem sortear críticos. A coleta ocorre pela quebra final habitual. A barra de ação mostra os pontos restantes em cada golpe manual. A regeneração do poço restaura a integridade.

## Feedback de mineração

Cada coleta confirmada pela mochila envia fragmentos 3D de Flux na cor do recurso aceito de maior valor base. Eles se fragmentam visualmente e convergem ao jogador; a quantidade acompanha o total aceito com limite por evento, e expansões usam intensidade reduzida. As quatro faixas de valor têm cores, sons e rótulos próprios. Os fragmentos são displays locais sem colisão, não `ItemEntity` nem drops econômicos. O servidor continua limpando os drops do bloco e somente a mochila virtual e o recibo registram valor econômico. O envio é privado, limitado a 16 blocos e usa os intervalos de impacto existentes. Em `config/mineflux-client.toml`, ajuste partículas com `particleIntensity` (0–3), áudio com `impactSounds`, números com `floatingNumbers` e movimento de câmera com `cameraEffects` (desligado por padrão).

[Prévia dos modelos 3D autorais dos portais e fragmentos](docs/preview_portais_fragmentos.png)

## Configuração

Em `<mundo>/serverconfig/mineflux-server.toml`, ajuste o tempo da rodada, o intervalo de regeneração, o desbloqueio e o multiplicador por mina. A mesma configuração controla os preços unitários, a capacidade inicial, o ganho de capacidade, o custo e o bônus por melhoria. O resultado usa os multiplicadores da entrada e os preços vigentes no encerramento. Reinicie o mundo após editar a configuração.

## Oficina

Abra **M → Oficina** e fale com a Engenheira. O painel mostra o equipamento ativo, os requisitos de compra e o próximo nível. Cada ferramenta é adquirida no nível 1 e pode evoluir até o nível 5. Escolha **Equipar** para recebê-la na próxima entrada na mina. **Picareta de Serviço** volta ao equipamento gratuito. A melhoria da mochila continua no menu de resultados.

| Equipamento | Habilidade | Preço | Requisito | Nível |
|---|---|---:|---|---:|
| Picareta Industrial | Corte mais rápido | 120 | Ferro · mochila 0 | 1 |
| Picareta Cristalina | Fortuna I–III e chance de +1 recurso | 700 | Cristal · mochila 1 | 5 |
| Picareta Vulcânica | Plano 3×3, com 5×5 a partir do nível 4 | 1550 | Magma · mochila 2 | 12 |
| Broca de Plasma | Maior velocidade de mineração | 1850 | Cristal · mochila 3 | 15 |
| Extrator Abissal | Cadeia de 4 a 12 minérios iguais adjacentes | 3400 | Magma · mochila 4 | 22 |
| Fragmentador Quântico | 12–32% de chance de dobrar o recurso | 5600 | Magma · mochila 5 | 30 |

[Prévia dos modelos 3D](docs/preview_equipamentos.png)

## Flux Cards

Use **M → Arquivo** e clique no Curador. O primeiro pacote é gratuito. Cada pacote seguinte custa 225 fluxcoins e revela três cartas. Também é possível comprar a carta exibida diretamente. Use as setas para percorrer a coleção e combine filtros de raridade, tipo e habilidade.

O deck começa com três espaços e pode chegar a doze, conforme espaços comprados e melhorias liberadas. As raridades são liberadas a cada quatro níveis: Comum 1, Incomum 5, Rara 9, Épica 13, Lendária 17, Mítica 21 e Cósmica 25. Pacotes sorteiam somente raridades acessíveis. Duas cópias de Duplicação e uma de Triplicação dão 12× na venda no nível inicial. Evoluir aumenta o efeito de todas as cópias daquela carta e consome uma cópia livre mais o custo indicado. **Ver sinergias** mostra as contribuições do deck. Alterações passam a valer na entrada da próxima rodada.

[Ilustrações das quinze Flux Cards](docs/flux_cards.png)
Na coleção ou em um pacote aberto, clique com o botão direito sobre a carta para ler o efeito do nível atual. Repita o clique para voltar à frente.

## Progressão Avançada

Abra **M → Árvore e melhorias** no HUB ou fale com a Mentora de Fluxo. A árvore tem cinco ramos combináveis — Extração, Poder, Tecnologia, Economia e Utilidade — com oito nós conectados por ramo, requisitos de nível, pré-requisitos e custos em pontos. O painel mostra o efeito, o custo e os requisitos do nó selecionado. É possível redefinir pontos por uma taxa que cresce com o nível e a quantidade de nós comprados.

A central oferece oito melhorias permanentes de vários níveis: capacidade da mochila, duração da rodada, velocidade, fortuna, venda, recursos raros, limite de espaços do deck e recarga de sinergias. O painel mostra o nível atual, o próximo benefício e o preço progressivo antes da compra.

Equipamento, cartas e caminhos ativam cinco sinergias durante as rodadas: Ressonância Cristalina, Erupção, Hiperdrive, Colapso Abissal e Ruptura Dimensional. O HUD e a árvore indicam a sinergia equipada; ativações produzem partículas, som e bônus de mineração. Os multiplicadores da mina, equipamento, cartas, progressão e sinergia continuam cumulativos; por exemplo, `2 × 2 × 3 = 12×` antes dos demais fatores.

Valores monetários e multiplicadores grandes usam abreviações (`K`, `M`, `B`, `T`, `Qa`, `Qi` e superiores); valores extremos usam notação científica. Os cálculos saturam no limite dos tipos persistidos, sem teto artificial de multiplicador.

## Regras e Continuidade

- Regras permanentes de desenvolvimento e verificação estão em [AGENTS.md](AGENTS.md).
- Nenhuma funcionalidade normal do MineFlux depende de comandos no chat do Minecraft (todas as ações ocorrem via HUD, menus, atalhos, NPCs, portais e itens).
- O HUD exibe nível, XP, pontos de habilidade, tempo, capacidade, reinício do poço, decomposição dos cinco fatores, multiplicador total e sinergia ativa; no HUB, alerta quando há recibo pendente (`[R]`).
- A tela de resultados detalha valor base, os fatores multiplicativos, lucro final, status do recibo, ferramenta usada e subtotal por minério.
- Os NPCs do HUB utilizam modelo 3D próprio (`HubNpcModel`) com visor, ombreiras e unidade dorsal Flux.
- Documentos de acompanhamento: [PROJECT_STATE.md](PROJECT_STATE.md), [ROADMAP.md](ROADMAP.md), [NEXT_TASK.md](NEXT_TASK.md), [CHANGELOG.md](CHANGELOG.md) e [ARCHITECTURE.md](ARCHITECTURE.md).
- Compatibilidade: progressão é opcional no codec do perfil; saves antigos começam no nível 1. Rodadas guardam os fatores calculados ao entrar, e o protocolo de rede da v0.9.0 passou a 6.
- A validação visual do cliente continua pendente neste ambiente porque o driver falha ao criar um contexto OpenGL 3.2+. Build, testes do núcleo e inicialização do servidor dedicado foram validados para a v0.9.0.

## Auditoria v0.8.0 — Nexus Expansion

Auditoria estática da fonte v0.9.0 e do histórico do repositório em 2026-12-08 não encontrou uma implementação Nexus identificável: `HubLayout` ainda gera o HUB compacto anterior, com cinco setores simples, três portais e somente Ferro, Cristal e Magma. Não há reator monumental, áreas secretas, setores progressivamente desbloqueáveis ou minas adicionais. Há acabamento industrial básico, oficinas/setores existentes, portais funcionais para as três minas e integração dos NPCs existentes com a progressão 0.9. Os detalhes e arquivos comprobatórios, com classificação de cada requisito, estão em `PROJECT_STATE.md`.

## v0.9.1 — Nexus Architecture

O HUB foi reconstruído como câmara subterrânea circular de 101×101 blocos, com abóbada, nervuras de suporte, passarelas, corrimãos, canais de energia e áreas para os seis NPCs, cinco destinos e três portais existentes. O reator central usa anéis metálicos e núcleo ciano/roxo de 18 blocos. A versão do layout passou para 3; a migração limpa a área ocupada pelo desenho antigo e remove NPCs da geração anterior. Progressão, minas, portais e dados do jogador permanecem nos mesmos sistemas. A próxima tarefa é v0.9.2 — Nexus Districts.

## v0.9.2 — Nexus Districts

Os distritos receberam temas próprios sem alterar a planta 101×101 ou as coordenadas funcionais: oficina industrial com máquinas e vitrines 3D das seis ferramentas; mercado com depósitos e esteiras/trilhos decorativos; arquivo com galeria de vitrines de cartas e cristais; portais com molduras de Ferro, Cristal e Magma; praça com rosa dos ventos; estação dedicada à Mentora; e três alcovas cenográficas para expansão futura. A versão do layout passou para 4. Nenhuma mina, habilidade, moeda ou sistema de prestígio foi adicionado. Próxima tarefa: v0.9.3 — Nexus Immersion.
