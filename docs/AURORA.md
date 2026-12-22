# Aurora • 0.39.0

![Modelos ativos em repouso](aurora.png)

A forma e as cores vêm dos arquivos Blockbench V3.2. O motor Java 1.21.1 aceita um único eixo por cubo e ângulos em passos de 22,5° até 45°. A conversão reposiciona os centros e permuta as dimensões dos cubos para aproximar cada orientação. As faces de energia usam sombreamento reduzido. O brilho do Astra e seus chanfros não são reproduzidos integralmente.

A cada ciclo o cliente seleciona entre oito amostras. A Industrial repete posições de repouso. A broca gira uma vez por ciclo. O canhão recua nos estados de mineração e carga. Os JSON históricos sem referência continuam no projeto. As seis definições de item e seus predicados determinam o que aparece no jogo.

![Mesmas câmeras na chegada e no mercado, antes à esquerda e depois à direita](praca.png)

Céu ilustrativo, média RGB das texturas personalizadas e aproximações dos blocos vanilla. O visualizador simplifica transparências, folhagem e iluminação. O Nexus passa de 13000 para 3200 ticks fixos. A luz ambiente passa de 0,15 para 0,25. Materiais compartilhados também mudam em outras áreas. A ocupação do mapa fica igual.

Para regenerar, execute na raiz com Python 3 e NumPy, Node 22+ e JDK 21.

```sh
python3 tools/aurora.py
node tools/gen_nexus_materials.cjs
bash tools/preview_nexus.sh
bash gradlew build
python3 tools/check_aurora.py build/libs/mineflux-0.39.0.jar
```

Teste pendente em jogo com o mesmo JAR no cliente e no servidor. Confira folgas das garras, recuo, escala, sombras, desempenho e o contraste das rotas. Preserve o original do mundo.
