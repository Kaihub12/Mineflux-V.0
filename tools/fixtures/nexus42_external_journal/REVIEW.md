# Revisão independente: apenas QA Linux/ext4

O revisor independente Sol aprovou **apenas o ensaio sintético**, para o SHA-256 1639400dc045008f9b418d0e7a8927f162d341825ccbcd52395b9dc78f6066e3 de authority.py. Não aprovou ativação, distribuição nem integração no produto.

A primeira versão poderia ficar presa em ISSUED se a resposta se perdesse. A candidata revisada liga a emissão a uma requisição criada antes dela; a recuperação administrativa é uma leitura da emissão exata, sem alterar o banco ou criar nova autoridade. O ensaio independente abrange perda da resposta em três janelas de ISSUE, sete vínculos divergentes recusados, validade vencida que não permite agir, oito interrupções nas quatro etapas, concorrência na emissão por nove processos e restauração de conteúdo. Verifique a saída da execução, não apenas este resumo.

O controle de limite demonstrou que **restaurar apenas a antiga cópia válida do banco**, mantendo a testemunha estática original, também restaura seu estado anterior. Para cobrir este risco é indispensável uma âncora externa confiável em outro domínio de rollback ou política operacional que torne impossível restaurar a autoridade junto com o conteúdo. O protótipo não implementa essa âncora.

Reproduzir após criar a pasta fixtures:

    python3 -B verify_independent.py authority.py "$PWD/fixtures"

O arquivo verify_independent.py é a suíte independente; os resultados da equipe implementadora estão em verify.py. Não há código de produto ou arquivos de mundo no pacote.
