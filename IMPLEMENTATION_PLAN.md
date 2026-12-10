# Plano de implementação proposto

**Revisão:** 0.15.0 Arcana Revolution precede 0.15.1 Nexus Reborn. Mastery & Contracts fica para uma etapa posterior. A tabela abaixo mantém os marcos históricos.

Cada linha depende dos resultados aceitos na etapa anterior. A base desta sequência começou na v0.9.10; a v0.10.10 usa protocolo 14 e preserva layout, saves e economia.

| Marco | Dependência e entrega | Risco principal | Critério de aceitação |
|---|---|---|---|
| 0.10.0–0.10.3 Mining Revolution | Núcleo de coleta, feedback, resistência e combo | Área inflar o combo | Resultados do servidor, saves e limites de coleta testados no núcleo; validação interativa ainda é pendente |
| 0.10.4 Visual Collection | Fragmentos 3D autorais atraídos, sinais de raridade e oito armações 3D para portais existentes | Criar drops físicos, sobrecarregar partículas ou ocultar gatilhos | Displays sem colisão; fragmentos limitados; mochila/recibo mantêm economia e gatilhos/coordenadas, com leitura compatível do marcador do HUB |
| 0.10.5 Mining Abilities | Usar cargas da rodada para ativar ferramentas | Confundir gasto de carga com coleta e interferir entre câmaras | Validar origem, consumo, HUD e duas câmaras isoladas |
| 0.10.9 Pickaxe Awakening | Contabilizar uso manual aceito por ferramenta e oferecer evolução confirmada na Oficina | Contar quebra derivada, quantidade rejeitada ou repetir evolução | Três requisitos persistentes por nível, confirmação validada no servidor, compra paga preservada e leitura de save antigo |
| 0.10.10 Quantum Shredder V2 | Converter o BBModel genérico e clips do Fragmentador para modelos de item 1.21.1 | Limites de rotação e quantidade de variantes | Preservar o arquivo fonte, gerar textura/modelos de item V2, selecionar `idle`/`mining`/`charged`, sem tocar nos outros cinco equipamentos nem alterar validação, saves ou economia |
| 0.10.11 Skill Tree | Reorganizar a árvore existente em cinco ramos e painel de nó | Duplicar pontos ou alterar efeitos econômicos | Reutilizar pontos e validação existente; comparar prévia, upgrade e multiplicadores da rodada; preservar save anterior |
| 0.11.x Exponential Growth | Usar coletas e recibos do núcleo para simular curvas e custos | Overflow e compra inalcançável | Reproduzir 12×, testar saturação e medir rodadas até cada compra de referência |
| 0.12.x Flux Builds | Acrescentar conjuntos à coleção, usando os fatores econômicos centrais | Contar a mesma cópia para múltiplas identidades | Prévia e rodada concordam tanto no deck repetido quanto no conjunto misto |
| 0.13.0 Advanced Arsenal | Projetos permanentes de cabeça/núcleo/soquete, instalação por ferramenta e bônus capturados com o deck | Perda de nível ou módulo em save antigo; fator de venda não congelado | Abrir oficina com perfil legado, comprar/instalar módulo, iniciar rodada e verificar que o recibo mantém o fator modular; presets preservam módulos |
| 0.14.0 Dynamic Mines | Cristal e Magma com setores, fases temporizadas e bônus/penalidade de quebra por câmara | HUD dessincronizado ou efeito atingir decoração/outro jogador | Cobrir limites, isolamento e multiplicadores no núcleo; validar HUD e duas câmaras em jogo |
| 0.15.x Mastery & Contracts | Contabilizar eventos de mina e equipamento por objetivo | Duplo resgate após reconexão | Avançar dois objetivos no mesmo golpe e pagar cada contrato concluído uma vez |
| 0.16.x Nexus Living | Expor contratos e preparação automatizada nos distritos do HUB | Repetir débito ao reiniciar | Interromper a preparação e verificar custo, resultado e acesso manual pelos NPCs |
| 0.17.x Ascension | Fechar progressão e economia do ciclo com prévia do reset | Perda de coleção ou recibo | Testar cancelamento, confirmação repetida, migração e primeira rodada sob a nova regra |
| 0.18.x Infinite Depths | Usar regras de ciclo para compor profundidades crescentes | Geração sem saída ou custo ilimitado por tick | Repetir sementes de referência, verificar rota, isolamento e tempo de tick em multiplayer |
| 0.19.x Final Polish | Integrar todos os ciclos e fechar regressões | Quebra de saves ou excesso de efeitos | Percorrer jornada completa em save novo e migrado, medir fluidez e registrar falhas |
| 1.0.0 Release | Consolidar candidato aprovado no polimento | JAR incompatível com instalação limpa | Instalar JAR em cliente e servidor NeoForge 1.21.1, concluir rodada, vender e recarregar o mundo |

Para cada entrega funcional, executar testes puros do núcleo, build em JDK 21 e verificação do fluxo alterado no jogo. Registrar separadamente os resultados de cliente, servidor e migração. Comparar saldo, coleção, equipamentos e recibo com uma cópia do save anterior à atualização.
