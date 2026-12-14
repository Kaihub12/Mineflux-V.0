# MineFlux — ferramenta de pré-inicialização integrada ao repositório

## Entrada atual do jogador (candidato)

`INICIAR.cmd` redireciona ao launcher PowerShell/WinForms, sem Python. A documentação abaixo descreve o configurador legado preservado para testes de desenvolvimento. Consulte [manual do launcher](../launcher/README.md) para o Mesa isolado e as limitações.


Use `INICIAR.cmd` nesta pasta antes de iniciar o Minecraft. As seis chaves cliente de `ImpactEffects.java` agora são reconhecidas no TOML real existente; campos ausentes ou não reconhecidos são ignorados e informados, sem criar configuração de servidor. A tela nativa também está disponível no menu inicial e no menu M; ela não pode trocar mods, heap ou driver em execução. O modo automático é conservador e o máximo é manual.

## Manual original de referência

# MineFlux Performance Configurator 1.0 (experimental)

Windows 10/11 x64, Python 3.11 ou superior de 64 bits, Minecraft Java 1.21.1 com NeoForge 21.1.x e MineFlux já instalados. Sem bibliotecas Python externas. Sem administrador. Não suporta launchers alternativos, Linux/macOS ou Windows ARM de forma validada. Não instala Java, NeoForge ou MineFlux. Não promete FPS. A janela fica ocupada durante diagnósticos e downloads.

## Executar

1. Instale Python x64 com Tkinter pelo projeto original: https://www.python.org/downloads/windows/ .
2. Baixe o repositório e abra a pasta tools/performance. Execute INICIAR.cmd ou, no terminal dessa pasta, `py -3 mineflux_configurador.py`.
3. Abra a instalação do MineFlux pelo Launcher oficial uma vez (para criar options.txt) e feche totalmente o jogo e o Launcher, inclusive na bandeja. Se a GPU não permitir abrir o jogo, não há options.txt para editar: primeiro resolva o driver.
4. Clique Detectar hardware. Informe os dados faltantes; se não souber, não invente. O contexto WGL é testado em processo separado, e pode usar uma GPU diferente da escolhida pelo Java em PCs híbridos.
5. Clique Escolher Launcher e selecione launcher_profiles.json (normalmente em `%APPDATA%\.minecraft`). Escolha a instalação NeoForge 21.1.x que contém o MineFlux. Se a sua instalação usa outro arquivo de perfis, selecione-o somente se a estrutura for equivalente. O programa verifica o modId mineflux nos JARs.
6. Selecione o perfil e clique Aplicar. Leia as duas confirmações. Confira o resultado no jogo. Use F3 para verificar GPU e OpenGL efetivos; teste o HUB, NPCs, cartas, HUD, partículas e mineração. Se houver incompatibilidade, restaure e teste os mods separadamente. Não desative os avisos de incompatibilidade do Sodium.
7. Restaurar: escolha a mesma instalação, clique Restaurar e selecione um diretório de `.mineflux-backups`. O backup contém os arquivos originais modificados, inclusive JARs removidos e launcher JSON; não compartilhe o backup (o JSON pode conter informações de conta). A restauração remove arquivos novos e repõe os antigos. Se o jogo ou Launcher alterou um arquivo depois, o programa pede confirmação adicional e guarda as versões atuais em novo backup antes de restaurar. Isso pode reverter alterações posteriores de outros perfis do Launcher; faça isso somente se aceitar tal efeito. Não é backup dos mundos: faça uma cópia independente de saves antes de testar mods.

## Regras

- OpenGL 3.2 Core: limiar técnico histórico do Minecraft. WGL não comprova que o Minecraft inicia; em teste inconclusivo, só continue sem Sodium após confirmar que o jogo abriu.
- OpenGL 4.5 Core + GPU/driver oficialmente compatíveis: oferece Sodium. A confirmação humana é necessária pois a versão do OpenGL não prova suporte a um modelo ou driver específico. Não usa Sodium com renderização por software ou desconhecida.
- Lithium e FerriteCore são propostos independentemente do Sodium, após confirmação de que o jogo pode abrir. Seleciona versões release de projetos originais no Modrinth com filtro Minecraft 1.21.1/NeoForge. Verifica tamanho, SHA-512 e modId; se houver dependência externa obrigatória declarada, interrompe. Não é um resolvedor completo de dependências nem verifica todas as faixas de NeoForge declaradas pelo JAR. Não altera outros mods. Incompatibilidades com o MineFlux não foram testadas.
- Perfil automático usa RAM, núcleos, nome do processador, renderer OpenGL e capacidade Core; não usa benchmark. O tipo de disco é exibido, mas não muda o perfil diretamente. Automático seleciona Médio ou Mínimo; Máximo exige escolha explícita. Mesa força Mínimo. Perfis manuais são permitidos com GL nativo, mas a memória permanece limitada.
- 4 GB: 1536 MiB de heap, não garantia de inicialização. 8 GB: 3072 MiB; 16 GB: 4096/5120 MiB; 32 GB: 6144/8192 MiB. O restante não é memória exclusiva livre: JVM nativa, GPU e Windows também consomem RAM.
- Só modifica opções de vídeo já presentes em options.txt; não cria nomes de opções ausentes. Não muda resolução, modo de tela, mundo ou sistema. Argumentos Java do perfil existente são preservados, exceto -Xmx e -Xms quando excede -Xmx. Se o launcher não tinha javaArgs, será criado somente -Xmx, deixando demais defaults a cargo da JVM/launcher.
- Edita somente seis chaves cliente já existentes, confirmadas em ImpactEffects.java, preservando chaves não reconhecidas e configurações de servidor. Se o arquivo ainda não existe, use a tela interna após iniciar o jogo.

## Mesa llvmpipe — procedimento manual, isolado e experimental

Somente se atualizar o driver oficial do fabricante, reiniciar e repetir o diagnóstico não resolver. Não use se o jogo já abre nativamente. Em um Celeron com 4 GB, a CPU passará a renderizar o mundo inteiro e pode ser inviável. Não há promessa de FPS nem de que a inicialização funcionará.

1. Faça backup do mundo e anote o executável Java atual em Instalações > perfil > Mais opções. Crie uma instalação de teste separada ou faça uma cópia da instância, se tiver espaço suficiente.
2. Obtenha Java 21 x64 do projeto Adoptium (arquivo ZIP): https://adoptium.net/temurin/releases/?version=21 . Extraia em uma pasta exclusiva do usuário, por exemplo `%LOCALAPPDATA%\MineFluxMesa\java21`. Não altere o Java compartilhado nem System32.
3. Obtenha o pacote x64 original do mantenedor Windows: https://github.com/pal1000/mesa-dist-win/releases . Leia as instruções daquela release; extraia o pacote em uma pasta temporária do usuário. Utilize exclusivamente a ferramenta de implantação **por aplicativo** (perappdeploy.cmd) do projeto apontando para a pasta `bin` da cópia exclusiva do Java, com javaw.exe e arquitetura x64, selecionando Desktop OpenGL e os componentes exigidos pelo próprio pacote. Não use systemwidedeploy.cmd, não altere o registro, não instale como administrador. Se a ferramenta exigir operação global, cancele.
4. No perfil de teste do Launcher, selecione o `javaw.exe` da cópia exclusiva. Feche o Launcher. Abra um CMD comum e execute `set GALLIUM_DRIVER=llvmpipe` seguido de `start "" "CAMINHO_DO_MinecraftLauncher.exe"` (substitua pelo caminho real do launcher). A variável é local ao processo, não use setx. O launcher da Microsoft Store pode não herdar a variável; nesse caso, não considere Mesa confirmado e não contorne por alteração global.
5. Abra o perfil de teste sem Sodium. Confirme F3 mostrando llvmpipe. Se falhar, restaure o executável Java original e feche a sessão; não tente substituir DLLs do sistema. Se abrir, execute a configuração Mínima, confirmando manualmente que o jogo abriu quando o diagnóstico WGL nativo falhar. O configurador não instala Mesa nem testa a DLL isolada.
6. Remover: feche jogo e Launcher, restaure o executável Java original no perfil e exclua apenas a pasta exclusiva MineFluxMesa e os arquivos extraídos do pacote. Não toque em outras instalações Java. Não há alteração permanente de driver nem variável global.

## Fontes originais

- https://www.minecraft.net/en-us/article/minecraft-snapshot-21w10a
- https://docs.neoforged.net/user/docs/
- https://github.com/CaffeineMC/sodium
- https://github.com/CaffeineMC/sodium/wiki/Driver-Compatibility
- https://modrinth.com/mod/sodium/versions?g=1.21.1&l=neoforge
- https://github.com/CaffeineMC/lithium
- https://modrinth.com/mod/lithium/versions?g=1.21.1&l=neoforge
- https://github.com/malte0811/FerriteCore
- https://modrinth.com/mod/ferrite-core/versions?g=1.21.1&l=neoforge
- https://docs.modrinth.com/api/
- https://docs.mesa3d.org/drivers/llvmpipe.html
- https://github.com/pal1000/mesa-dist-win
- https://www.intel.com/content/www/us/en/download-center/home.html
- https://www.amd.com/en/support/download/drivers.html
- https://www.nvidia.com/en-us/drivers/

## Testes

`py -3 -m unittest -v test_configurador.py` testa funções independentes de Windows. A GUI, WGL, CIM, Launcher real, downloads ao vivo, Java e Mesa não foram executados no ambiente Linux de desenvolvimento. Testes reais de compatibilidade e desempenho são necessários. A restauração é transacional para aplicação e tenta reverter em caso de erro; falhas de energia, permissões ou alterações concorrentes podem exigir recuperação manual pelos arquivos e manifesto. Nunca apague o backup antes de confirmar o funcionamento.
