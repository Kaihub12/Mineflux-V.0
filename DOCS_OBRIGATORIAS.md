# Documentação obrigatória (vale para pessoas e IAs)

**Uma tarefa que altera o mod só está concluída quando a documentação foi atualizada no mesmo commit ou PR.**

## Quando vale
Qualquer mudança em `src/`, `build.gradle`, `settings.gradle` ou `gradle.properties`.

## O que atualizar
| Arquivo | O que escrever |
| --- | --- |
| `CHANGELOG.md` | Nova entrada com a versão e o que mudou. |
| `PROJECT_STATE.md` | Estado atual no topo: o que foi feito, o que foi testado e o que ficou pendente. |
| `README.md` | Versão atual. Mudou controle, instalação ou mecânica? Atualize o texto também. |

A versão `mod_version` do `gradle.properties` precisa aparecer nos três.

## Antes de encerrar a tarefa
1. Rode `bash tools/check_docs.sh origin/main` depois de fazer o commit.
2. Se falhar, corrija a documentação. Não altere o script nem o workflow para fazê-lo passar.
3. Na resposta final, liste os documentos atualizados.
4. Não declare como testado o que não foi executado.
