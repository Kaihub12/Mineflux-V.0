# Estratos • candidata 0.38.0

Base f67911f, Minecraft 1.21.1, NeoForge 21.1.244, JDK 21. Layout do Nexus 39, salas privadas 10, protocolo 26. Usar cliente e servidor iguais e uma cópia do mundo. Para voltar, restaurar o backup com os binários antigos.

## O que procurar

1. Caminhe desde (0,65,34), sem giro obrigatório. Nos quatro segundos iniciais procure a Fenda e a copa. Entre 4 e 8 s siga a bifurcação leste. Até 13 s olhe os dois ramos com raízes, ametista e luz âmbar na Árvore da Vida. Até 18 s confira a leitura dos pórticos. São tempos de avaliação, não uma cinemática.
2. A semente usa o item de projeção já registrado, variante 13 de 15 peças, casca com cantoneiras, centro de âmbar e rotação local. Os ramos ficam mesmo sem partículas. Na Oficina, compare a boca quente da forja à coifa fria dos módulos. O som de bigorna e o vapor têm fases distintas e respeitam os controles existentes.
3. O braço largo das luminárias distingue o lado de venda do lado de consulta. Confira o guincho da Doca, as luminárias em losango sobre as folhas do Arquivo, os oráculos e a arcada de pedra e raiz no Santuário. Nenhuma ação ou posição foi transferida. Os seis selos continuam informativos. O Álbum e o sorteio continuam separados.
4. Confira o desenho das oito cornijas contra as chaves de entrada, inclusive em escala de cinza. A indicação de bloqueio continua a cargo do sistema já existente. No fundo norte das minas há, em ordem, madeiramento, geodo, canal de calor sólido, cortina congelada, contenção, pilares de ruína, círculos celestes e veios entre raízes. O gerador posterior de geologia pode cobrir partes dos frisos. Os motivos não são minérios.
5. Os acessórios de bancada reutilizam os 43 blocos de serviço e suas formas de interação. Há 13 texturas adicionais de 16 px. Nenhum registro, texto de interface, entidade persistente, pacote ou dependência nova.

## Integridade e limites

FreezeNexusRevision foi compilado antes das alterações. O SHA-256 do conteúdo descompactado da v38 é 7aa2fb9fb96539ad39d4c369dc6fe39ffab7e643a55e76352b21bc0cfa8b9753. HeritageTest exige conexão ao mapa anterior, âncoras livres e 350 adições, sem remoções ou trocas. Uma luminária foi elevada por proximidade do letreiro. As 16.371 posições caminháveis do teste do Nexus representam quatro a menos do que na base. O percurso entre os distritos continua disponível. A migração diferencial desde v29 confere o estado antigo e ignora entidades de bloco. Antes da v29 continua a política legada mais limitada. Não reabrir um mundo novo em versões antigas.

O friso é escrito depois da limpeza da caixa privada e antes da geologia. Fica em Z local −19, Y 69–98. O comparador verifica a impressão integral revisada e protege todos os pontos externos à faixa contra a antiga referência. Salas novas são geradas a cada entrada. As oito salas mantêm 435 pisos acessíveis e 3.444 células mineráveis cada.

## Simulação da progressão

RoutePace usa a matriz do repositório, 256 poços por cenário e 4.096 percursos reamostrados, 45 tentativas de referência por minuto. Inicia no nível, mina e mochila indicados, sem saldo, bônus de cartas ou talentos. Compra o equipamento de nível 1 assim que pode pagar e segue até satisfazer XP e saldo do portal. As taxas são do perfil equipado e incluem o intervalo do Nexus. As coletas de maestria contam somente blocos manuais com quantidade aceita positiva. A Vulcânica assume área horizontal de até nove alvos. Sem modelar corrente do Extrator, decisões de mira, recompensas de nível ou tempo de compra. NaN indica que o nível do próximo portal já foi atingido no início, zero na maestria indica ferramenta de serviço.

```text
mina ferramenta nível mochila blocos/min aceitos/min itens/min XP/min cheia rodadas100 minutos_portal
IRON null N1 B0 22.05 9.24 15.80 63.18 0.0% 0.00 33.03
IRON INDUSTRIAL N1 B0 22.05 9.24 15.80 63.18 0.0% 3.79 33.03
CRYSTAL null N5 B1 22.07 9.36 38.99 233.96 0.4% 0.00 80.65
CRYSTAL CRYSTAL N5 B1 20.98 8.86 39.04 234.26 0.0% 3.92 80.53
CRYSTAL PLASMA N15 B3 33.14 14.03 58.37 350.24 0.0% 2.74 NaN
MAGMA null N12 B2 14.60 3.84 3.84 126.56 0.0% 0.00 533.63
MAGMA VOLCANIC N12 B2 16.53 4.38 33.66 419.15 0.0% 7.21 167.40
MAGMA ABYSSAL N22 B4 17.44 4.63 4.63 152.69 0.0% 6.85 NaN
MAGMA QUANTUM N30 B5 20.24 5.36 5.97 194.29 0.0% 5.98 NaN
```

A Industrial empata no modelo inicial. Magma é sensível à área e à mira, especialmente com o baixo número de blocos aceitos por tentativa. O contraste não basta para alterar XP ou preços. Conferir com jogadores antes de mudar o balanceamento. As durações não são observações de partidas.

## Aceite pendente

Comparar as câmeras sem HUD, com e sem efeitos, a 720p e 1080p, brilho baixo e alto, idiomas independentes, retorno e reconexão. Validar em dois clientes simultâneos a propriedade de poços, a venda e os módulos em 99/100. Registrar FPS médio, percentil baixo, tempos de quadro, MSPT, consumo de memória e pacotes. As prévias HTML usam o gerador offline e não reproduzem a renderização do cliente.
