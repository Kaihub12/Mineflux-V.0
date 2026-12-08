# Próxima tarefa

1. Em uma máquina ou sessão com suporte OpenGL 3.2+, execute `.\gradlew.bat runClient` (ou instale `build/libs/mineflux-0.7.0.jar` no NeoForge 21.1.244) para validar visualmente o jogo completo em singleplayer.
2. No HUB e na Oficina, valide o modelo 3D próprio dos NPCs (`HubNpcModel`), o acompanhamento de cabeça, as partículas do núcleo central e os seis equipamentos evolutivos na mão, no inventário e na oficina (preços, requisitos, cliques repetidos, seleção e comparação do nível seguinte).
3. No HUD e na tela de resultados (`RoundScreen`), confira a decomposição `Mina × Equip. × Cartas = Total` (ex.: `2 × 2 × 3 = 12×`), o aviso de recibo pendente no HUB, o valor base × multiplicador = lucro e os tooltips com subtotal por minério.
4. Em servidor dedicado com dois jogadores na mesma mina, teste área perto das bordas e escadas, cadeia em minérios iguais, mochila quase cheia, velocidade, Fortuna, duplicação sem drops físicos de minério, abertura de pacotes e evolução no Curador, desconexão durante a coleta/revelação e recuperação ao reconectar.
5. Abra saves anteriores (v0.3.0 / v0.4.1 / v0.5.0) e verifique saldo, desbloqueios, nível da mochila, equipamentos, álbum de cartas e recibos pendentes.

## Pré-requisitos e Notas (2026-12-08)

- Configurar JDK 21 no `PATH` padrão do sistema Windows (ou definir `JAVA_HOME`) para que `gradlew.bat` e `javac` funcionem diretamente em qualquer terminal.
- Ao trabalhar no Antigravity, abrir diretamente a pasta `mineflux/` como workspace para garantir carregamento automático de `mineflux/AGENTS.md` (caso o workspace continue sendo a pasta pai `MineFlux-0.7.0-fontes`, avaliar espelhar/referenciar `AGENTS.md`).
