# 0.52.0 — Guardiões do Infinito

## Escopo e identidade

Seis encontros físicos e opcionais no Santuário Cósmico. Eles ensinam decisões das Joias com gestos, posição, visada e tempo, sem repetir a maquete da bancada 0.51. Uma entidade real e temporária ocupa a arena em cada encontro; seis modelos e comportamentos distintos. A progressão da antiga Prova Infinita permanece inalterada; 0.53 poderá reaproveitar a interface das medalhas, mas nenhum destes duelos é pré-requisito para o conteúdo existente.

| Joia | Guardião | Estratégia / 2 estilos |
|---|---|---|
| Poder | Colosso da Falha | Leia a investida, proteja-se e explore a fissura; profundidade ou fratura rasa. |
| Espaço | Sentinela do Limiar | Leia o trajeto bloqueado, valide o destino; salto ou rota. |
| Realidade | Forjadora de Vidro | Escolha amostras simuladas para a proteção; troca 1:1 ou condensação 2:1. |
| Alma | Guardião da Vigília | Reposicione-se para o vínculo; proteção própria ou eco demonstrativo, sem simular jogador humano. |
| Tempo | O Relojoeiro | Leia a varredura, grave apoio e contraponha recarga ou retorno. Nunca restaure inventário. |
| Mente | Oráculo dos Ecos | Siga alvo/assinatura e corrija a leitura; foco ou diversidade. |

Entrar voluntariamente pelo painel existente: posição, mão principal, visada, token e revisão verificados, Joia registrada e estilo legítimo ativo. Lease de arena única, sem fila persistente. Entrada a pé, sem deslocar visitantes. O piso existente é preservado. O encontro tem avisos anteriores, janelas de resposta e recuperação. Falhar não causa dano físico, não cobra recursos nem modifica o cenário.

## Contratos de segurança e continuidade

- Não modificar bytes de layout.json, voxels.tsv, SanctuaryPlan, journal/proprietário nem proteção da dimensão existentes. Mudança de digest ou qualquer entidade persistente pode colocar os saves 0.51 em HELD. Evitar uma segunda dimensão e construção.
- Arena plana existente x -6..6, z -59..-45, y64; espaço livre acima. Entrada voluntária no sul (0,65,-47); bancada em (9,65,-53). A geometria estática não substitui colisão/raycast executados no servidor.
- Entidade registrada como não salvável, sem dano, empurrão de terceiros, loot/drops/XP, explosões, edições de bloco ou carregamento de chunks arbitrários. Descartar apenas a entidade da sessão; sessão não sobrevive a restart. Expiração e saída liberam a lease; nenhum jogador é teleportado sem necessidade ou fora de piso/colisão validados.
- Estado e progresso autoritativos no servidor; cliente transmite só intenção já validável (a interação física, não pontuação nem vitória). Leitura do estilo usa prova/gradução atuais. O treino não aciona poderes reais fora da mina nem restaura recursos.
- Medalha por Joia em chave NBT separada, versão verificada, bit idempotente, preserva campos existentes/opacos. Repetição apenas prática. Nenhum XP, moeda, minério, item transferível, maestria ou prova anterior muda.
- Arte: silhuetas articuladas distintas, poses e forma/orientação legíveis mesmo com cor ou som desligados. Modo reduzido preserva avisos, sem vibração, flashes ou órbitas desnecessárias; sem alegar FPS medido.

## Critérios de QA (antes de publicar)

1. Todas as 12 rotas positivas (dois estilos por Joia), casos de resposta errada, timeout, repetição e abandono. A prova não conclui por esperar, spam ou interação à distância.
2. Entrada legítima da bancada, entidade física real, ciclo de aviso/resposta/resolução, movimento/visada observados pelo servidor. Dois atores sintéticos simultâneos, isolamento de observador; jamais tratar ator sintético como multiplayer humano.
3. Salvar/reiniciar com encontro ativo, ausência de entidade persistida, mapa e fingerprint da 0.51 inalterados e READY, nova sessão possível. Medalha válida permanece única depois de reabrir. Preservar chests, jogador, Profile, Infinity, estação e estilos.
4. As regressões cumulativas de 0.49–0.51 e migrações anteriores continuam obrigatórias; conferir Gradle/JAR, metadados, assets, idiomas e reabrir save isolado. Sem edição do save particular.
5. Revisão visual e real do cliente quando possível; sem captura gráfica/FPS/humanos verificados, publicar somente candidata, com limites explicitados. Não pedir ao Lucca que teste.

## Equipe, Onda A

Atlas: arquitetura e entidade/sessão. Rio: regras das doze rotas. Íris: seis identidades e animações. Nina: acesso/arena/colisão. Sol: persistência e segurança. Vega: auditoria independente. Todos analisaram a candidata 0.51 a969e00; a leitura do TSV reproduziu 4.897 pisos e uma área contínua de 195 pisos, e 3.575 consultas estáticas de rota conservaram acesso a estações com desvio máximo +2 passos. Nenhum resultado desta seção é gameplay. Onda B separa arquivos, Onda C faz revisão cruzada, Onda D corrige P0/P1 e P2 críticos, Onda E integra somente após testes do head exato.

## Onda B/C/D — resultados desta candidata

- Rio: 12 rotas com dois estágios de objetivos distintos; 173.940 verificações Java (incluindo invariantes por tick), 24 percursos completos e testes negativos. Vega: matriz independente de 24 percursos completos com movimento limitado e 36 controles recusados; o Poder foi refinado para exigir alinhamento e três juntas distintas. O servidor usa a janela de resposta ampliada para todos, não um seletor de dificuldade.
- Atlas: entidade, lease única e entrada autorizada; Nina: arena e visada/colisões; Sol: NBT separado e fixture dedicada. Nina validou 169 colunas, 845 células livres e 3.025 rotas sem bloquear estação; Vega verificou 225 colunas com margem, 26 desvios e digest congelado.
- Íris: seis modelos articulados, 24–35 cubos e 7–9 juntas, seis atlas 128², avisos com formas/poses e marcas; sem câmera forçada ou partículas obrigatórias. O coordenador rejeitou a primeira silhueta excessivamente uniforme; a autora refez quatro corpos. A suíte visual final passou 6.150.224 verificações amostradas, incluindo limites locais, marcadores do retorno do Tempo e poses com movimento reduzido; não é teste gráfico em jogo nem medição de FPS. Cabe à CI confirmar o código integrado e artefatos finais; cliente gráfico e contas humanas continuam pendentes.
- Coordenador integrou as frentes, protocolo 38, medalhas visíveis no painel e cancelamento explícito; traduções sincronizadas. A 0.51 está na main após CI completa; a publicação 0.52 depende da 0.51 oficial e dos próprios gates cumulativos, não apenas destes testes puros.

Validação local integrada: suite Java cumulativa exit 0, 173.940 checks de encontros, 24/24 percursos independentes e 36/36 controles recusados, 1.894 pares PT/EN, geometria e seis atlas conferidos. NBT/NeoForge, CI, migração real e JAR da 0.52 pendentes.
