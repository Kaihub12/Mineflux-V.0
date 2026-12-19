# MineFlux 0.33.0 · Aceite da Expedição Nexus

Este roteiro reúne a jornada da 0.24 à 0.33: Nexus e Pavilhão, primeira Ferro, extração, Doca, investimento, retomada e próxima mina. Instale **só o JAR da versão 0.33.0**. Não precisa instalar as versões intermediárias, trocar de launcher nem importar um mapa: o mod gera o Nexus.

## 1. Instale no Windows e preserve o mundo

1. Use uma instância de **Minecraft Java 1.21.1**, **NeoForge 21.1** e **Java 21 (64 bits)**. Confira o Java que o launcher escolheu para essa instância, não apenas o Java padrão do Windows.
2. Feche o Minecraft. Se for servidor dedicado, faça o desligamento normal antes de mexer na pasta. Abra a pasta da instância pelo launcher e localize `mods`. No Launcher oficial, confira em **Instalações** qual é a pasta de jogo da instalação; `%APPDATA%\.minecraft\mods` só vale para a instalação que usa a pasta padrão.
3. Guarde fora de `mods` o JAR anterior. Coloque apenas o JAR de distribuição `mineflux-0.33.0.jar` em `mods`, sem extrair. Não coloque ali um ZIP de fontes ou um JAR de desenvolvimento. Mantenha as outras configurações; em multiplayer, use a mesma versão no servidor e em todos os clientes. Confirme na lista de mods que só há uma cópia de MineFlux e que é a versão esperada.
4. Abra **um mundo novo** e faça a passagem abaixo. Para a segunda passagem, feche o jogo, faça uma **cópia independente da pasta inteira do mundo antigo** e use somente a cópia na instância de teste. Guarde o original fechado com o JAR anterior. Não tente voltar à versão anterior sobre a cópia já aberta na 0.33; se precisar voltar, use o backup intocado. Não apague pastas do mundo ou do Java para atualizar.

Se o jogo não chegar ao menu, registre nome do JAR, versão do NeoForge, Java selecionado e a primeira mensagem do erro ou trecho relevante de `logs/latest.log`; não compartilhe dados privados do ambiente.

## 2. Faça uma volta completa, sem comandos

Os atalhos abaixo são os padrões; confira as teclas que aparecem no seu jogo se tiver remapeado.

| Trecho | O que testar e o que deve acontecer |
| --- | --- |
| **Praça → Pavilhão** | Na praça, olhe para a Fenda e procure o pavilhão aberto à frente, à esquerda. Fale com o Curador ou abra o Álbum com **C**. Mire no pedestal do meio e abra o primeiro pacote. Aguarde a revelação e escolha um dos três. Conferir a prévia não equipa nem consome; confirme se a escolha foi equipada ou guardada. Luz/Sombra e o Arcano sorteado não são garantidos pela prévia. |
| **Pavilhão → Ferro** | Volte à praça e abra **M → Guia**; siga para a Galeria. Ferro é a primeira baia da fileira norte. Entre pelo portal ou escolha a rodada padrão com o Operador. Para testar a Amostra, abra a escolha no Operador sem confirmar primeiro: consultar ou cancelar não entra, não adere e não gasta. Vender um recibo anterior pode ser necessário para voltar a entrar. |
| **Ferro → saída** | Abra **R** para consultar a mochila, feche e minere. **H**, dentro da mina, abre as opções de extração; não encerra até você confirmar. Para a primeira passagem, suba pela escada e pise na saída física indicada na borda. Se aparecer a Veia, compare numa rodada separada: aceite no aro agachando e usando a ferramenta de empréstimo, estabilize no pulso e pise na saída antes do prazo para receber o adicional. A Amostra precisa de minério nativo aceito por quebra manual em três faixas; o selo não paga FC e não exige saída física. **V** é o poder da ferramenta, não adesão à Amostra. |
| **Desembarque → Doca** | Quando voltar olhando para fora dos portais, feche o recibo sem vender e vá a pé. Siga a indicação da Doca pelo pórtico de carga e pelo guindaste, sem pisar em outro portal. Observe o chevron do piso sob o pórtico: se ele parecer apontar no sentido contrário ao marcador ou te fazer hesitar, anote o lugar visto e a direção em que andou; não trate o desenho como direção mais confiável que o destino. Fale com o Mercador ou abra **R**: abrir o recibo não vende. Confira coleta, valor, selo e bônus quando existirem, escolha **Vender** uma vez e reabra o recibo para confirmar que não credita de novo. |
| **Doca → Oficina/Curador** | Depois da venda, abra o Guia e marque a Oficina ou o Curador. Compare uma ferramenta/módulo e uma carta/preset sem aplicar. Feche e confira que saldo, módulos e deck ficaram iguais. Se decidir investir, confirme a compra ou aplicação separadamente; comprar a ferramenta não é equipá-la. O recibo atual mantém os fatores e a coleta da rodada anterior, mesmo se o equipamento mudar. |
| **Oficina/Curador → próxima mina** | No Guia ou Operador, confira o que ainda falta para Cristal depois de Ferro. O ponto de consulta na Galeria chega à placa, não à soleira. Selecionar não compra nem entra; falta de nível e falta de saldo são restrições distintas. Se ainda estiver bloqueada, repita Ferro ou pare no diagnóstico. Quando tiver os requisitos, confirme o desbloqueio e **só depois** entre, por outra ação ou pela passagem. Se já estiver aberta, não deve cobrar de novo. |

### Passe outra vez nas condições mais sensíveis

- **Janela pequena e teclado:** faça a volta com Tab, Shift+Tab, Enter/Espaço e Esc, em português e inglês. Teste minimapa desligado, placar lateral e foco visível sem depender só de uma cor. Confira se selecionar portal, paginar ou retornar não vira compra/entrada sem querer.
- **Reconexão:** em uma rodada de teste, desconecte com minério coletado. Ao voltar, espere no Nexus sem abrir menu: a rodada interrompida não é retomada e não deve abrir recibo automaticamente. Revise com R; a coleta base permanece, sem bônus físico. Repita com recibo pendente e depois vendido.
- **Cópia antiga:** antes de abrir com o novo JAR, anote saldo, nível, ferramenta, módulos, deck, mina aberta e valor/estado do recibo. Guarde uma captura do baú ou construção que quer conferir. Compare na cópia depois de reabrir; durante migração de um Nexus antigo, a chegada à praça é esperada. O [roteiro de preservação do Nexus](NEXUS_024_ACEITE.md) explica os limites para blocos gerados e alterações do jogador.

## 3. O que é prova e o que ainda exige jogar

- **Núcleo Java:** `bash tools/test.sh` roda a fixture `NexusExpeditionAcceptanceTest`, amarrando células emitidas pelo gerador aos pedestais/estações, oferta, coleta, XP, recibo, investimento e entrada em Cristal. É um cenário controlado, não uma estimativa de tempo, sorteio para todos ou execução das teclas. A fixture conduz as escolhas e o relógio; compara as transições do jogo, sem simular mouse, rede ou gravação de mundo.
- **CI sem interface gráfica:** compila e valida o JAR do candidato, compara o Nexus e as oito minas e verifica as migrações v29–v34 em mundos sintéticos separados, com três inicializações para cada geração. O ensaio compara também a economia e o formato do perfil. A prévia de blocos do gerador não é imagem do Minecraft aberto.
- **Cliente Windows:** a volta acima ainda precisa de Minecraft aberto para confirmar aparência, alcance e colisão, sinalização em primeira pessoa, leitura em escalas pequenas, controles, áudio, reconexão e comportamento na cópia escolhida. Registre versão/configuração, primeira etapa que falhou, ação esperada/observada e captura ou trecho do log. Testes automáticos não confirmam um save pessoal.

Para reproduzir um ponto isoladamente: [primeira sessão](SESSAO_029_QA.md), [retomada](RETOMADA_030_QA.md), [Arcanos](ARCANOS_031_QA.md) e [briefing/Veia/Amostra](BRIEFING_032_QA.md).
