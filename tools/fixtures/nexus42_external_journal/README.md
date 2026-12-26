# QA MineFlux: diário externo de admissão (Linux, sintético)

**Não instala nada no MineFlux. Não autoriza migração, não ativa o Nexus, não modifica o ponteiro, backups ou saves.** Ensaio posterior ao protótipo de cópia fria R5, referência de QA `qa/nexus-cold-archive` no commit `953761ec59598c3c0bc8c304be4ae175c0aa756c`. O ponteiro do protótipo Java existente não foi reimplementado aqui.

## Protocolo

O controlador confiável e único cria as raízes de conteúdo sintético e provisiona uma autoridade uma vez para um UUID de mundo. A autoridade consiste em um arquivo de banco SQLite fora da origem, do candidato e do backup. Uma testemunha estática, também externa, identifica a instância e dificulta reprovisionamento acidental. Não se aceita abrir banco ausente em modo de criação. O banco contém os grants, histórico de estados e máximo horário observado em transações bem-sucedidas/expiradas.

1. Antes de emitir, o controlador gera e registra seu próprio UUID de requisição. `issue` compara a geração esperada e a última situação. Vincula permanentemente requisição, UUID do mundo e da autoridade, hashes de origem/candidato/plano, escopo, nova geração, nonce e validade. Os hashes aqui descrevem diretórios artificiais pequenos, **não** o formato dos manifestos dos saves.
2. A resposta de ISSUE pode se perder. O controlador pode **ler a emissão original** com `recover_issue` e a mesma requisição, geração anterior e entradas exatas enquanto a fase for ISSUED. Não cria evento, não prolonga o prazo, não gera outro nonce e não reemite COMMIT ou ACK. Se já expirou, a tentativa seguinte só registra expiração; não há permissão para agir.
3. `intent` deve ser persistido antes de qualquer ação externa. Depois vêm `commit`, `ack`, `admit`. Cada transição casa exatamente a emissão vigente e o estado anterior, releu o conteúdo selado e ocorreu em sua própria transação. Repetições não emitem um segundo recibo. Após resultado ambíguo, use STATUS, não repita automaticamente a operação. STATUS consulta o diário; não informa por si só se um ponteiro externo mudou.
4. Revogação apenas antes de INTENT. Prazo vencido antes de INTENT gera EXPIRED e permite uma nova emissão com nova requisição. Após INTENT, expiração gera UNCERTAIN_EXPIRED: reabrir exige diagnóstico e nenhum novo grant é permitido pelo protótipo. ADMITTED é terminal; reabrir gerações antigas é recusado. Logs privados de migração não são registros de autenticação.
5. Não há operação `rollback` nem escritor externo. Em produção, INTENT sem prova do resultado exige manter canServe=false; um REOPEN pós-ponteiro por outro componente deverá reconciliar evidência com a emissão e impedir login/escrita até a admissão. Os nomes COMMITTED/ACK/ADMITTED são *marcos do diário sintético*, não indícios de que NeoForge migrou ou admitiu alguém.

## Persistência e limites de confiança

- Python padrão, sem dependências ou rede. Um bloqueio exclusivo não bloqueante no diretório da autoridade via flock protege operações concorrentes cooperantes. Sessão SQLite usa URI mode=rw, rollback journal DELETE, synchronous=EXTRA e BEGIN IMMEDIATE; fsync explícito do arquivo/testemunha e diretórios na criação, e do diretório após commits. SQLite gerencia o log de rollback e a transação atômica. Qualquer exceção interrompe o retorno; um erro **depois** do commit não significa que o evento não ocorreu.
- Premissas: único coordenador autorizado, kernel/FS/relógio confiáveis, sem outros escritores nos artefatos selados, sem alterações hostis nas raízes/paths e sem restauração da autoridade. Releituras fazem verificações de tamanho/tipo e recusam links, mas são sequenciais e não substituem o congelamento de escritores. O relógio civil do host não é relógio inviolável; o máximo persistido detecta regressões observadas em relação a esse máximo, não toda alteração de hora.
- **Uma cópia anterior válida de journal.sqlite3, mesmo com a testemunha original intacta, pode levar o diário para trás.** Hash, nonce, SQLite, fsync e testemunha estática não mudam isso. É preciso uma autoridade fora do domínio de rollback restaurável (ou âncora monotônica equivalente) para cobrir tal ameaça. Quem pode deliberadamente reprovisionar todas as raízes também está fora da garantia.
- As pastas sintéticas vivem como irmãs no mesmo sistema de arquivos. A restauração ensaiada atinge apenas raízes de conteúdo; isso **não** comprova isolamento físico de storage, backup do host inteiro, durabilidade após perda de energia/VM, Windows/NFS, nem atomicidade entre o diário e o ponteiro Java. Não há testes com saves reais, cliente gráfico, multiplayer, JAR ou distribuição.
- As verificações apenas autenticam consistência do protocolo dentro de um processo/operador confiáveis. Não foram projetadas para operadores hostis com acesso local ou como autenticação de usuários remotos. Nenhum gate do mapa é liberado por este pacote.

## Reprodução

Em Linux, descompacte em área exclusiva de QA. Use um diretório temporário de testes em disco local se o objetivo for ensaiar reinício de processos e fsync em disco; /tmp pode ser tmpfs.

    mkdir -p fixtures
    TMPDIR="$PWD/fixtures" python3 -B verify.py

O teste cria e limpa somente suas próprias fixtures. O sinal SIGKILL é enviado exclusivamente a processos filhos de teste que pararam em pontos controlados antes de COMMIT ou depois da sincronização, antes de devolver um recibo. Um teste de erro posterior ao commit **injeta** E/S excepcional; não é perda elétrica real.

Resultado de implementação: 11 testes de ponta a ponta aprovados em ext4 no computador de QA (Python 3.12.16, SQLite 3.55.0). Dez interrupções SIGKILL cobrem as duas janelas de ISSUE e dos quatro passos. Um teste separado disputa o acesso entre quatro processos. A prova de que corpo/backup não voltam a conceder autorização não inclui restaurar o próprio diário. A revisão independente deve ser registrada à parte, com seu hash.
