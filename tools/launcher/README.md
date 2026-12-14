# MineFlux Launcher (experimental)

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
