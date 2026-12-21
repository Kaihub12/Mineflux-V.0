# Nexus Vivo: o jogador entende o que fazer sem texto?

A mudança desta frente é pequena de propósito: um desenho físico distingue **um lugar que responde ao clique** de uma lajota ornamental. Não é um novo sistema de menu ou uma nova recompensa. Os textos, a tecla configurada de uso e as consultas em português ou inglês continuam disponíveis. Um clique no selo do Mercado **não vende**: conta para que serve a Doca; a balança de venda continua sendo outro objeto.

## O que mudou e onde olhar

Cada selo é um cubo de piso normal, com o mesmo nível de luz 3 da runa anterior, face superior em mosaico e laterais de aço. A silhueta e o vazio interno distinguem as seis peças mesmo sem cor e com efeitos desligados. As coordenadas abaixo apontam para o **bloco**, não para os pés do jogador.

| Distrito / arquivo de interação: `NexusLore` | Antes | Desenho / depois | Alvo XYZ | Alvo alternativo para não acertar o NPC |
|---|---|---|---|---|
| Praça do reator | Ladrilho rúnico genérico (C) | Cristal fendido inclinado (B) | −1,64,23 | — |
| Mercado | Mesmo ladrilho sob o Comprador de Minérios (D) | Balança de dois pratos (B) | 43,64,37 | 43,64,35 |
| Oficina | Ladrilho parecido com o do Pavilhão das Cartas (C) | Bigorna com bico e pé largo (B) | −88,65,10 | — |
| Pavilhão das Cartas | Ladrilho geométrico no acesso (C) | Duas cartas e um losango (B) | −20,64,15 | — |
| Galeria | Ladrilho sob o Encarregado das Minas (D) | Dois arcos encaixados (B) | 88,64,0 | 86,64,0 |
| Santuário | Ladrilho sob o NPC de progressão (D) | Copa, tronco e raízes separadas (B) | 61,64,−63 | 61,64,−61 |

*C: genérico; D: leitura prejudicada; B: funcional, ainda sem aceite perceptivo em cliente. Não atribuímos A com base em cor, coordenadas ou um teste automático.* Os três selos adicionais só repetem a consulta do mesmo lugar. A validação do bloco real impede uma pedra colocada ali por um jogador de anunciar uma interação inexistente. Em um mapa migrado, preservar uma construção tem precedência sobre instalar o selo.

![Comparação gráfica offline com a mesma câmera: Mercado e Oficina; não é uma captura do jogo.](media/living-nexus-selos.png)

A prancha acima isola a contribuição dos selos contra Garden 2. A primeira renderização revelou a balança de ponta-cabeça ao chegar do norte. O mosaico foi girado para esse acesso; os do Pavilhão das Cartas e da Galeria também seguem o sentido de aproximação. Esta evidência vem da grade final e das texturas dos blocos, não de um teste com jogadores.

## Aceite por tarefa, sem ensinar a resposta

Entregar um mundo de teste e uma tarefa por vez. Não mostrar esta tabela ao participante; não apontar a direção. Na primeira passagem, sem shaders, usar F1 e efeitos mínimos. F1 não esconde necessariamente nomes de NPCs ou entidades de texto: se algum rótulo for legível, registrar a tentativa como **com pista textual**, não como sem texto. Para testar a leitura puramente visual, usar a prévia sem letreiros ou um cliente de QA que oculte a renderização dos letreiros, sem apagar as entidades do save. Na segunda passagem, restaurar HUD, legenda e tecla remapeada e confirmar a ação real.

| Peça ou percurso observado | Tarefa falada ao jogador | Sinal a observar / falso positivo |
|---|---|---|
| Doca: `atelier_sell` | “Venda a carga da rodada.” | Pratos da balança e bancada. Consultar o novo selo não deve contar como venda. |
| Doca: `atelier_balance` | “Confira quanto dinheiro tem.” | Cofre e pilha de moedas; abrir a mochila não conta. |
| Doca: `atelier_receipt` | “Confira o valor da última viagem.” | Impressora com folha saindo. Ausência de recibo é um estado válido, não erro de rota. |
| Oficina: `atelier_forge` | “Encontre onde melhorar sua ferramenta.” | Bigorna da bancada, não a placa que explica a Oficina. |
| Oficina: `atelier_modules` | “Encontre onde instalar um módulo.” | Encaixes e peças; não iniciar compra só para demonstrar que chegou. |
| Doca/Pavilhão das Cartas: `atelier_album`, Mestre das Cartas | “Abra sua coleção.” | Álbum aberto ou Mestre das Cartas; conferir que nenhum pacote foi consumido. |
| Pavilhão das Cartas: 3 pedestais de sorteio | “Ache onde conseguir uma carta.” | Pedestais diante do Mestre das Cartas, não as 22 molduras de consulta; registrar antes de aceitar custo. |
| Santuário: cinco altares / Doca: talentos | “Veja que caminhos de evolução existem.” | Raízes, setores e altares. Abrir a tela não deve gastar pontos. |
| Galeria: oito portais | “Ache a entrada da Ferro e diga se pode entrar.” | Distinguir chave informativa, passagem e destino bloqueado; símbolo não promete desbloqueio. |
| Retorno | “Saia da mina pela saída física e volte ao Nexus.” | Distinguir rota real de atalho e de uma moldura cenográfica. |
| Terminal → Mercado | “Voltando com minério, ache o vendedor.” | Seguir o corredor da Doca; anotar se retorna por engano aos portais. |
| Oficina: seis suportes | “Compare uma ferramenta com a sua.” | Distinguir consulta, compra e equipamento; não gastar no teste de compreensão. |

Por tarefa: anotar origem, primeira escolha, cliques no alvo errado, conclusão sem ajuda / com ajuda / não concluída e uma frase espontânea. Repetir em perfis de iniciante e retorno; uma pessoa já familiarizada não substitui um iniciante. **Nenhum participante humano foi observado nesta contribuição.**

## O que se testa de fato

- `tools/LivingNexusSignsTest.java` lê a grade escrita por `HubLayout.build`. Exige as seis posições históricas, três leituras fora do corpo dos NPCs, nove pisos sem obstáculo até a cabeça, alcance local e rejeição remota. Um selo não pode coincidir com uma estação econômica ou com um pedestal de sorteio.
- `python3 tools/district_seals.py --check` confere os 30 arquivos registrados na origem, a silhueta extraída dos pixels por luminância em 15 pares / quatro orientações, o modelo com a face superior correta e as duas traduções, incluindo os textos de consulta que não podem desaparecer. `--jar caminho/para/mod.jar` repete a prova lendo o **arquivo distribuído**, não o diretório de origem. `--write` regenera os recursos.
- Na cópia isolada baseada no commit `86871b4` passaram o teste novo, `CoreTest`, `NexusDistrictsTest`, `HubRouteQA` e a validação de 1.359 pares PT/EN. O percurso medido pelo `HubRouteQA` nessa base foi de 78 passos geométricos na volta para o Mercado; não é o tempo real nem uma medida de FPS.
- As placas não criam entidade, BlockEntity, pacote de rede próprio, animação por tick ou renderizador por frame. O anel de partículas em repouso das runas foi removido. O retorno ao clicar (consulta, som e efeito já existentes) continua disponível. O mapa já tem outras animações; isto não é uma alegação de FPS maior para o conjunto.
- O ambiente sem display, GPU gráfica acessível ou instância NeoForge de cliente não permitiu capturas reais, dia/noite, multiplayer visual ou medição de frame time nesta frente. No cliente isolado: repetir as câmeras de referência de dia e à noite, F1 ligado/desligado, movimento/partículas no mínimo e no normal, sem shaders; confirmar nome, textura e ação com PT-BR/EN simultâneos em dois clientes. Na mesma máquina/revisão de driver, mesma distância de render, mundo/rota e câmera: aquecer e medir FPS mediano, p95/p99 do tempo de frame e tempo de tick, antes/depois, com pelo menos três passagens de mesma duração. Não misturar a primeira compilação de chunks com as passagens já aquecidas.

## Limites da prévia

A grade usada na prancha acima vem do exportador `NexusPreview`, o mesmo gerador usado pelo servidor. Os dois lados usam exatamente a mesma câmera; o Mercado foi amostrado desde (43,5; 66,62; 32,35) mirando (43,5; 64,94; 35,7), e a Oficina de (−88,5; 67,62; 12,6) mirando (−87,5; 65,95; 10,5). As faces superiores mostram as texturas reais do mod; cores vanilla são aproximadas. Volumes de cubo não provam a silhueta de um modelo recortado, transparência, animação, nomes, NPCs, colisão fina, iluminação ou compreensão humana. Uma prévia sobre alterações ainda não integradas não deve ser divulgada como captura da atualização final.

## Estratos 0.38.0

Repetir o roteiro acima com a vista do galho leste, letreiros sob as novas luminárias e saída física de cada sala. [Matriz de aceite e limites](ESTRATOS.md).
