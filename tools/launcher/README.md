# MineFlux Launcher (experimental)

## JDK com junções e links

O launcher agora resolve o caminho físico do JDK escolhido e materializa links internos na cópia isolada. Não segue links externos nem ciclos; mensagens indicam o caminho bloqueado. Se um destino externo for necessário, selecione outro JDK 21 x64. Não precisa baixar o Mesa novamente. CI e execução real pendentes.


## Extrator portátil automático (2026-12-14)

A etapa de extração não depende mais de tar.exe ou de 7-Zip instalado. O launcher baixa `7zr.exe` oficial 26.03 de https://github.com/ip7z/7zip/releases/tag/26.03 e valida o SHA-256 publicado, armazenando-o em `%LOCALAPPDATA%/MineFlux/tools/7zip/26.03`. Reaproveita o pacote Mesa verificado de `mesa-archives` e extrai apenas as duas DLLs x64. Sem administrador, instalação global ou Python. CI e execução real pendentes.


## Fluxo automático corrigido

A caixa Mesa automatico se necessario vem marcada. JOGAR / REPARAR testa a GPU e, se necessário, baixa a release, valida SHA256, extrai automaticamente e prepara Java. O botão Mesa automatico permite preparar sem iniciar o jogo. A janela continua recebendo progresso por worker separado. Pacote verificado fica em `%LOCALAPPDATA%/MineFlux/mesa-archives`; DLLs em `mesa-cache`. Caso o tar do Windows não leia 7z, usa 7-Zip instalado; se ambos indisponíveis, instale 7-Zip oficial e tente de novo, sem novo download. Se não houver JDK21, a extração permanece pronta e o botão Java 21 permite selecionar a instalação. Sem Python. Teste Windows e CI pendentes.


## Mesa automático (candidato)

Clique JOGAR / REPARAR: se a GPU nativa não confirmar OpenGL 3.2 Core, o launcher oferece Mesa automático. Também há botão Mesa automatico e opção Mesa manual. A versão escolhida é 25.3.3 MSVC x64 da [release original](https://github.com/pal1000/mesa-dist-win/releases/tag/25.3.3). O download exige SHA256 da API GitHub e tamanho correspondente; usa tar.exe do Windows para extrair duas DLLs x64 sem executar instaladores. Cache em `%LOCALAPPDATA%/MineFlux/mesa-cache`. Requer internet no primeiro download, JDK21 local e suporte 7z no tar. Se falhar, use opção manual com DLLs confiáveis. O Java isolado continua em `%LOCALAPPDATA%/MineFlux/java-mesa`. Verifique llvmpipe no F3, pois WGL isolado não garante o carregamento pelo LWJGL. Sem Python, sem mudança de driver global ou autenticação. CI e execução real pendentes.


## Nova entrada sem Python (candidato)

Abra `MINEFLUX.cmd` (Windows PowerShell 5.1 x64, JDK 21). Esta entrada usa WinForms e C# para WGL, não Python. Instale Prism pelo botão e configure uma conta Microsoft licenciada; o mod é compilado localmente. A instalação e os saves permanecem no caminho Prism documentado abaixo. Aplique as opções específicas do MineFlux pelo menu M → Desemp. no jogo.

Para GPU incompatível, clique **Mesa isolado**, selecione a pasta x64 das DLLs da release original (`opengl32.dll`, `libgallium_wgl.dll`) e a raiz do JDK21 x64. O launcher cria uma cópia exclusiva do JDK em `%LOCALAPPDATA%/MineFlux/java-mesa`, copia somente as DLLs de desktop OpenGL, cria arquivos `.local` e executa uma sondagem WGL em processo separado. Se confirmar llvmpipe Core, seleciona essa cópia para JOGAR no Prism. Sodium fica desativado. Confirme pelo F3 que o cliente também usa llvmpipe; a sondagem não garante que LWJGL carregue as mesmas DLLs. **Voltar ao nativo** desativa a seleção Mesa no próximo preparo. Não exige administrador nem mexe no Windows ou no Java original. Não execute instaladores globais. As DLLs não são incluídas no repositório. [Documentação original Mesa](https://github.com/pal1000/mesa-dist-win/blob/master/readme.md).

O restante deste documento descreve a versão legada Python, mantida temporariamente para testes de desenvolvimento, e não o novo caminho do jogador. A atualização por releases e modo de teste da PR #44 ainda não foram portados. CI e teste real Windows pendentes.


## Modo de teste local do mod

Na interface, **Testar mod (NeoForge)** usa a nova tarefa de desenvolvimento `runPerformanceTest`, com [DevLogin oficial do ModDevGradle](https://github.com/neoforged/ModDevGradle#using-authenticated-minecraft-accounts). Não precisa instalar o Prism para testar o código-fonte, mas é necessário JDK 21 e uma conta Microsoft licenciada. O console Gradle apresenta o fluxo de login oficial. O modo normal JOGAR continua usando Prism. A ferramenta não altera a autenticação.

O ambiente de teste fica em `%LOCALAPPDATA%/MineFlux/dev-test`. A UI define o heap do cliente, instala os mods elegíveis na pasta `mods`, aplica configurações, cria backups e inicia o teste. Não copia o JAR do MineFlux, pois o Gradle carrega o código-fonte. Use **Importar save de teste** para copiar um mundo anterior sem substituir a origem, e **Restaurar teste** para reverter alterações dos arquivos de configuração e mods. O `runClient` existente não muda. Este modo não é uma distribuição do Minecraft. O OpenGL 1.1 continua incompatível; Mesa não está integrado automaticamente. CI e testes reais ainda pendentes.


Interface própria do MineFlux, Windows x64. Motor externo [Prism Launcher](https://prismlauncher.org/) oficial, sem modificar a autenticação. Não é um cliente pirata, não fornece contas nem distribui os binários da Mojang. Requer uma conta Microsoft com Minecraft Java. Python 3.11+ e JDK 21 local são necessários para o primeiro build. A distribuição por artefatos pré-compilados ainda não está integrada.

## Uso

1. Abra `MINEFLUX.cmd` na raiz do repositório.
2. Clique em **Instalar Prism**, se necessário (winget oficial). **Conta Microsoft** abre o Prism no diretório isolado. Adicione a conta licenciada e configure o Java 21; feche o Prism.
3. Selecione um perfil e clique **JOGAR**. Se a GPU/driver constar na documentação do Sodium, marque a confirmação. A ferramenta detecta WGL, define RAM, prepara a instância Minecraft 1.21.1/NeoForge da versão do projeto, compila o mod se o JAR não existir, baixa os mods e cria backup antes de aplicar mudanças. O Prism baixa as bibliotecas e inicia o jogo. No primeiro uso, complete as telas de configuração/autenticação do Prism.
4. Para recompilar a versão presente no código local, use **Atualizar / reparar**. Não busca automaticamente novos commits, não publica releases e não substitui uma versão de NeoForge divergente sem intervenção. A troca de versão de código-fonte é feita baixando a nova versão do repositório; a instância permanece no mesmo caminho.
5. Para importar um mundo anterior, use **Importar mundo**, escolhendo a pasta que contém level.dat com o jogo fechado. O original é preservado, e nenhuma pasta com nome duplicado é sobrescrita.

Dados: `%LOCALAPPDATA%\MineFlux\prism\instances\MineFlux\minecraft\saves`. Backups de arquivos alterados ficam na instância, não incluem cópia integral dos mundos existentes. Faça cópia dos saves antes de atualizar o mod. Restaurar usa o último manifesto aplicado, bloqueia alterações posteriores e não toca mundos. Se a restauração remover uma instalação inicial, confira a pasta antes de recriar a instância.

## Compatibilidade e limites

O i5-2500 com GDI Generic/OpenGL 1.1 não passa no teste de OpenGL 3.2 Core. O launcher não tenta contornar isso, não instala DLLs ou drivers, nem promete desempenho. Mesa llvmpipe permanece manual/experimental, sem detecção de uma instalação Mesa isolada neste candidato. O botão de diagnóstico apresenta os dados disponíveis; se faltarem requisitos essenciais, a execução é bloqueada. O download de mods é conservador e pode falhar diante de dependências adicionais ou mudança de metadados. O JAR local e os mods não constituem teste real de compatibilidade. O ambiente de desenvolvimento original permanece inalterado.

Referências originais: [CLI Prism](https://prismlauncher.org/wiki/getting-started/command-line-interface/), [instalação Windows](https://prismlauncher.org/download/windows/), [metadados Prism](https://github.com/PrismLauncher/meta-launcher), [implementação de instância e memória](https://github.com/PrismLauncher/PrismLauncher/blob/develop/launcher/minecraft/MinecraftInstance.cpp), [NeoForge ModDevGradle](https://docs.neoforged.net/toolchain/docs/plugins/mdg/), [Sodium](https://github.com/CaffeineMC/sodium).

CI deve executar testes Python e build/validação JAR existentes. Teste visual, instalação real Prism, primeiro login, downloads, execução do jogo e hardware fraco permanecem pendentes.
