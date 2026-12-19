# Orientação local no painel de extração

A indicação usa a posição e a direção do personagem na câmara que o servidor atribuiu. A seta aponta para o próximo ponto e o número aproxima a distância em blocos até ali; não é o percurso inteiro nem o tempo necessário. Não há teleporte, marca no mundo, efeito de câmera ou novo comando.

- **Saída:** no poço, vá para a escada próxima e suba. Ao chegar pelo lado norte ou pelos lados, contorne a borda até a saída sul. A extração tem prioridade quando indicada.
- **Veia:** depois de aceitar, a seta aponta à zona de trabalho. Ao entrar nela, o painel confirma a zona. Não promete que haja um minério ao pé da seta. Se estabilizar, a indicação troca para o percurso de saída.
- **Amostra:** mostra a faixa de altura faltante mais próxima e indica subir ou descer. Estar naquela altura não completa a faixa; ainda é preciso minerar um minério válido.

A linha usa o painel existente e o controle do minimapa. Se não houver espaço, ficam as informações essenciais do painel. Em cópia de um mundo, confirme o comportamento em janelas baixas, com minimapa ligado e desligado, e no português e inglês. Faça uma rodada por baixo de cada escada e outra pelo lado norte já no piso para confirmar que a seta não corta o poço. Teste também Veia aceita, estabilizada e expirada e uma Amostra com duas faixas completas.

A prova de Java usa a geometria produzida pelo gerador nas oito minas e uma origem de câmara secundária; verifica cada passagem da borda e o gatilho físico. Não substitui um teste no cliente, colisão real ou leitura de um save editado.
