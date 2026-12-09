# Plano de implementação proposto

Cada linha depende dos resultados aceitos na etapa anterior. A base é a v0.9.10, protocolo 8 e layout 8. Nenhum marco desta tabela está entregue.

| Marco | Dependência e entrega | Risco principal | Critério de aceitação |
|---|---|---|---|
| 0.10.x Mining Revolution | Partir da quebra validada e separar golpe manual de efeitos derivados. Começar pelo Mining Core. | Área inflar o combo | Uma quebra inicial gera um evento de golpe mesmo com cadeia. Validar impacto em ambas as mãos. |
| 0.11.x Exponential Growth | Usar coletas e recibos do núcleo para simular curvas e custos | Overflow e compra inalcançável | Reproduzir 12×, testar saturação e medir rodadas até cada compra de referência |
| 0.12.x Flux Builds | Acrescentar conjuntos à coleção, usando os fatores econômicos centrais | Contar a mesma cópia para múltiplas identidades | Prévia e rodada concordam tanto no deck repetido quanto no conjunto misto |
| 0.13.x Advanced Arsenal | Compor módulos sobre as seis ferramentas e o deck congelado | Perda de nível em save antigo | Abrir a oficina com perfil legado, trocar módulo e verificar primeira rodada e recibo |
| 0.14.x Dynamic Mines | Combinar regras por mina com ferramentas e builds | Mecânica atingir decoração ou outra câmara | Dois jogadores em câmaras vizinhas atravessam fases distintas sem interferência |
| 0.15.x Mastery & Contracts | Contabilizar eventos de mina e equipamento por objetivo | Duplo resgate após reconexão | Avançar dois objetivos no mesmo golpe e pagar cada contrato concluído uma vez |
| 0.16.x Nexus Living | Expor contratos e preparação automatizada nos distritos do HUB | Repetir débito ao reiniciar | Interromper a preparação e verificar custo, resultado e acesso manual pelos NPCs |
| 0.17.x Ascension | Fechar progressão e economia do ciclo com prévia do reset | Perda de coleção ou recibo | Testar cancelamento, confirmação repetida, migração e primeira rodada sob a nova regra |
| 0.18.x Infinite Depths | Usar regras de ciclo para compor profundidades crescentes | Geração sem saída ou custo ilimitado por tick | Repetir sementes de referência, verificar rota, isolamento e tempo de tick em multiplayer |
| 0.19.x Final Polish | Integrar todos os ciclos e fechar regressões | Quebra de saves ou excesso de efeitos | Percorrer jornada completa em save novo e migrado, medir fluidez e registrar falhas |
| 1.0.0 Release | Consolidar candidato aprovado no polimento | JAR incompatível com instalação limpa | Instalar JAR em cliente e servidor NeoForge 1.21.1, concluir rodada, vender e recarregar o mundo |

Para cada entrega funcional, executar testes puros do núcleo, build em JDK 21 e verificação do fluxo alterado no jogo. Registrar separadamente os resultados de cliente, servidor e migração. Comparar saldo, coleção, equipamentos e recibo com uma cópia do save anterior à atualização.
