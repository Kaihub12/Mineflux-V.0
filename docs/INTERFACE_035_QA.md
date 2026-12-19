# Aceite do idioma e dos HUDs · 0.35.0

**Pergunta de aceite:** consigo ver de relance quanto tempo e espaço restam, notar só o poder/objetivo relevante e continuar a mirar no minério? A resposta precisa vir de uma partida, não do número de testes que passaram.

## Preparação

Use uma **instância descartável** do Minecraft Java 1.21.1 com NeoForge 21.1, Java 21 e apenas um JAR do MineFlux na pasta `mods`. Comece com um mundo novo. Para ensaiar a atualização, duplique a instância **e o save** da versão anterior e troque só o JAR da cópia. Não altere a instalação ou o mundo principal para executar este roteiro.

### Idioma: um teste que revela o defeito

1. Na instância nova, deixe **o Minecraft em inglês** e não escolha idioma no MineFlux ainda. Entre no Nexus e abra o **menu do MineFlux** (M por padrão). Navegação, HUD e mensagens do mod devem estar em **português brasileiro**. Aperte Esc: o menu do próprio Minecraft deve continuar em inglês.
2. Com o Minecraft ainda em inglês, selecione **English** no menu do mod. Confira o menu já aberto, o destino no Nexus, uma carta no pedestal, um efeito/disponibilidade na mina e o recibo. Confira se não há texto antigo em cache, chave crua (ex.: `hud.mineflux.…`), `%s` exposto ou uso incorreto do nome da tecla. O nome de jogador ou de item renomeado não deve ser traduzido.
3. Feche e reabra **o cliente inteiro**. English deve persistir; mude só o Minecraft para Português (Brasil). O HUD do MineFlux deve permanecer em inglês. Volte o mod para português e volte a conferir menus e avisos. Não aceite se a escolha modificar o idioma de outro mod.
4. **Multiplayer:** configure A como PT-BR, B como English em **duas instâncias separadas**, com o mesmo JAR que o servidor de teste. Entre ao mesmo tempo, obtenha a mesma orientação do Operador e compare o aviso/objetivo em cada tela. Troque só A e reconecte. O idioma, atalhos e UI de B devem permanecer inalterados. Registre textos de servidor eventualmente fixos e diferencie nomes escritos pelo jogador ou uma placa antiga de interface traduzível. Inicializar um servidor sozinho não prova este caso.

### HUD: o que conferir nos mesmos momentos

Tire capturas **da mesma posição**, sem F1, com a GUI normal e depois no maior tamanho permitido. Registre resolução, escala de GUI, idioma, modo de jogo, placar e perfil visual. Compare primeiro em **1280×720**, depois em 1920×1080; mantenha as mesmas configurações na passagem inversa em inglês.

| Momento | Ação e condição para aprovar |
| --- | --- |
| Chegada ao Nexus | Não deve aparecer cronômetro de uma rodada inexistente. Identifique o destino e aproxime-se do Curador/pedestal: um único convite útil de interação, legível sem tirar a mira do alvo. Desative o minimapa e verifique também se a ajuda desligada não retorna sozinha. |
| Mina Ferro, rodada normal | Na primeira coleta e perto da lotação, encontre **tempo restante e usado/capacidade**, sem confundir saldo do último recibo com minério coletado. O estado de urgência deve ser compreensível sem depender só de cor. Verifique a área central, hotbar, corações, fome, XP e nome do item ao trocar a ferramenta; nada importante pode ficar escondido por painéis. |
| Objetivos e poderes | Compare estado sem cartas, poder equipado sem energia, pronto, em recarga, e Veia que exige saída física. A tecla só pode ser sugerida quando fizer sentido. Um estado de extração deve ter prioridade sobre dicas secundárias quando faltar espaço. |
| Teclado e telas estreitas | Remapeie os atalhos do menu, recibo e poder nas opções do Minecraft. Com uma tecla desvinculada, o HUD não pode prometer que a tecla padrão funciona. Teste usando também teclado, tela de chat, uma notificação e um placar lateral com título comprido. O HUD deve ceder espaço ou simplificar; não pode cobrir o placar, a mira ou a hotbar. |
| F1 e depuração | F1 esconde a interface do mod junto da interface do jogo. Desative F1 e verifique que o estado atual retorna sem repetição de dica nem gasto/ativação. Abra F3 e feche novamente. |
| Perfil mínimo | Faça a mesma rodada em perfil Mínimo, com movimento reduzido, e volte à Doca. As informações essenciais devem continuar legíveis sem animação. Se for avaliar desempenho, compare a mesma posição, escala de GUI e distância de renderização antes/depois; não deduza FPS de um teste de geometria. |

**Registrar quando falhar:** versão exata do JAR, etapa (Nexus/mina/saída/recibo), idioma do *jogo* e do *mod*, dimensão e escala, captura e ação anterior. Se não havia segundo cliente ou um estado exigido não foi alcançado, marque **não testado**, não “passou”.

## O que as verificações automáticas cobrem

- `bash tools/test.sh`: regras e limites de geometria/estado sem renderizar a janela.
- `python3 tools/validate_locales.py`: chaves PT/EN, duplicatas e parâmetros. Não prova a tradução de texto literal nem a compreensão de uma frase.
- `python3 tools/test_interface_jar.py`: casos sintéticos de controle do verificador de empacotamento (ex.: mixin no lado errado, idioma trocado ou recurso faltando).
- No CI, `tools/validate_release.py` abre **o JAR efetivamente construído**, confere se o seletor está registrado somente no lado cliente e se os dois catálogos empacotados correspondem à origem.

Aprovar essas verificações não substitui o teste em primeira pessoa, a persistência após reiniciar um cliente real ou a partida simultânea em dois idiomas.
