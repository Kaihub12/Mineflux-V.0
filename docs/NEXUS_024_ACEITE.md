# Nexus 0.24: roteiro de aceite e preservação

## Primeiro: as rotas e os cliques

- Do spawn, chegue ao pavilhão do Arquivo, depois ao Mercado. Volte dos Portais ao Mercado sem acionar outra mina. O modelo usa caminhada em células com apoio, dois blocos de altura e degraus de até um bloco; bloqueia atravessar gatilhos de outras minas, não permite voo.
- Verifique as três opções de sorteio no pavilhão, seus dois blocos físicos, os 22 expositores, os seis balcões e os oito portais. As áreas de clique não podem disputar a mesma célula, nem continuar no arquivo antigo. O teste usa as coordenadas compartilhadas com o servidor, exige postura alcançável e alvo à vista no alcance normal.
- Pare no spawn e gire a câmera para o pavilhão. Confirme que dá para distinguir sua entrada e o caminho antes de ler o texto. Siga o acesso até os balcões e volte pela saída. Em NeoForge, repita com 4 e 8 chunks de visão, shaders desligados, e confirme altura, portas e molduras em primeira pessoa.

`tools/test.sh` inclui `HubRouteQA` sobre os blocos gerados por `HubLayout`, além dos testes originais. Contagem de passos e raios usam cubos inteiros estáticos: não representam colisão com cercas, formas finas, luz, movimento, HUD, alcance alterado por outros mods ou desempenho. A comparação HTML de `tools/preview_nexus.sh` + `tools/compare_overhaul.sh` é exportada do mesmo gerador (planta e cortes à mesma escala), **não é captura do Minecraft**.

## Migração v29–v34 para v35

- Cada revisão tem snapshot fixado e SHA-256 validado antes de escrever. O novo mundo é montado apenas na dimensão do HUB. Em uma cópia antiga, a migração só considera posições que mudaram entre aquela revisão e a atual, e só aplica a diferença se o bloco que está no mundo ainda corresponde ao antigo. Baús e outras entidades de bloco são sempre excluídos da escrita da migração.
- Um bloco colocado no ar antigo, um bloco trocado por outro material, uma remoção manual onde a reconstrução esperava uma estrutura, e as células fora do delta são preservados. **Limite:** se uma construção reproduziu exatamente o bloco antigo e seu estado numa posição gerada, o save não traz a origem do bloco. A migração não consegue distingui-lo de um bloco do gerador. A correspondência também aceita a forma recalculada pelos vizinhos. Nas versões v1–v28, o caminho histórico de limpeza restrita permanece, sem snapshots discriminando edições comuns; não prometa a mesma proteção dessas revisões.
- Alterar apoios ao redor da construção preservada pode afetar a aparência e o uso de uma área editada. Confirme primeiro numa cópia completa do mundo, com o original fechado e guardado. Não substitua pasta de mundo, outras dimensões ou arquivos de perfil.
- Depois de gravar a geração nova, o mod remove apenas NPCs/projeções MineFlux de gerações anteriores que já estavam carregados no HUB. As entidades antigas descarregadas passam pelo filtro original quando o chunk carrega. Entidades sem a identidade MineFlux não são retiradas.
- A CI prepara um save sintético próprio para cada origem, migra e reabre, sem reutilizar diretórios. O ensaio v34 inclui o baú com conteúdo, as edições que conflitam e dois displays (um do mod antigo e um sem marca). A compilação e a validação do JAR são obrigatórias. Nem a fixture nem o exportador substituem o teste com um jogador ou um save pessoal.
