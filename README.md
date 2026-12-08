# MineFlux 0.5.0

Minecraft 1.21.1 · NeoForge 21.1 · JDK 21

## Compilar e testar

- Linux/macOS: `./gradlew build`. Windows: `gradlew.bat build`.
- O build gera `build/libs/mineflux-0.5.0.jar` para a pasta `mods` do cliente e do servidor.
- `./gradlew runClient` inicia o cliente de desenvolvimento. `bash tools/test.sh` roda os testes do núcleo.
- Consulte [PROJECT_STATE.md](PROJECT_STATE.md) para o estado das verificações.

## Jogar

- **M** abre o menu do MineFlux. **H** leva ao HUB. **R** abre a mochila durante a rodada ou os últimos resultados. Os NPCs abrem os menus com clique direito.
- Entre por um portal ou fale com o Operador. O Ferro começa liberado. Cristal e Magma podem ser comprados no Operador. Reserve um espaço no inventário para a Picareta de Serviço.
- O relógio e a lotação aparecem no HUD. Termine pelo arco sul, por **H**, pelo botão da mochila ou pelo fim do relógio.
- No HUB, venda o conteúdo da mochila, melhore o equipamento ou escolha outra rodada. O Mercador e a Engenheira também abrem essa tela. Venda o recibo pendente antes de entrar novamente.
- A mochila recebe somente os recursos da sua rodada. Itens no inventário comum não entram na venda. As rodadas são destinadas ao modo sobrevivência, com o HUB em aventura. Criativo e espectador não iniciam rodadas.

## Configuração

Em `<mundo>/serverconfig/mineflux-server.toml`, ajuste o tempo da rodada, o intervalo de regeneração, o desbloqueio e o multiplicador por mina. A mesma configuração controla os preços unitários, a capacidade inicial, o ganho de capacidade, o custo e o bônus por melhoria. O resultado usa os multiplicadores da entrada e os preços vigentes no encerramento. Reinicie o mundo após editar a configuração.

## Oficina

Abra **M → Oficina** e fale com a Engenheira. O painel mostra o equipamento ativo, os requisitos de compra e o próximo nível. Cada ferramenta é adquirida no nível 1 e pode evoluir até o nível 5. Escolha **Equipar** para recebê-la na próxima entrada na mina. **Picareta de Serviço** volta ao equipamento gratuito. A melhoria da mochila continua no menu de resultados.

| Equipamento | Habilidade | Preço | Requisito |
|---|---|---:|---|
| Picareta Industrial | Corte mais rápido | 120 | Ferro · mochila 0 |
| Picareta Cristalina | Fortuna I–III e chance de +1 recurso | 700 | Cristal · mochila 1 |
| Picareta Vulcânica | Plano 3×3, com 5×5 a partir do nível 4 | 1550 | Magma · mochila 2 |
| Broca de Plasma | Maior velocidade de mineração | 1850 | Cristal · mochila 3 |
| Extrator Abissal | Cadeia de 4 a 12 minérios iguais adjacentes | 3400 | Magma · mochila 4 |
| Fragmentador Quântico | 12–32% de chance de dobrar o recurso | 5600 | Magma · mochila 5 |

[Prévia dos modelos 3D](docs/preview_equipamentos.png)

## Flux Cards

Use **M → Arquivo** e clique no Curador. O primeiro pacote é gratuito. Cada pacote seguinte custa 225 fluxcoins e revela três cartas. Também é possível comprar a carta exibida diretamente. Use as setas para percorrer a coleção e combine filtros de raridade, tipo e habilidade.

O deck começa com três espaços e pode chegar a seis. Duas cópias de Duplicação e uma de Triplicação dão 12× na venda no nível inicial. Evoluir aumenta o efeito de todas as cópias daquela carta e consome uma cópia livre mais o custo indicado. **Ver sinergias** mostra as contribuições do deck. Alterações passam a valer na entrada da próxima rodada.

[Ilustrações das quinze Flux Cards](docs/flux_cards.png)
Na coleção ou em um pacote aberto, clique com o botão direito sobre a carta para ler o efeito do nível atual. Repita o clique para voltar à frente.
