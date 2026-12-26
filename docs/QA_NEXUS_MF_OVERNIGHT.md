# QA da união Nexus v42 / MF — 25/12/2026 22:12 BRT

Estado: candidato inativo, sem publicação e sem alterar saves do usuário. Versão pública: 0.55.1.

- Base de código 5b1f349f520e5a8c5ecda5aef64e45fc2a520192, árvore 1afa601e1ff82336ada375717aa9dcd7a0a34a56. Build integrado 51875360831 passou.
- V4: digest 1e03b9d6914bbade14b7e8d1d7ad46a6403a036af646b93689323dab9935740f, 244.208 blocos, 110 chunks. Prova nativa isolada: quatro boots, zero escritas após primeiro, 50 entidades preservadas sem duplicação. Não é prova de gameplay.
- Teste real de opt-in antes de level.dat comprova origem explícita; entretanto, ao admitir jogador, o gerador legado 41 foi acionado no mundo descartável. VETO de produção. Corrigir todos os escritores/teleportes legados antes da admissão.
- Oito minas: provas dedicadas isoladas para as máscaras; falta integração de rodada, acesso, venda e retorno com jogador, scheduler compartilhado e lease persistente. 
- Perfis: 9 fases históricas reais (0.48.1, 0.55.0, 0.55.1) e guarda de corrupção isolada. Alterações precisam de regressão cumulativa. 
- Fotografia automática: 25/25 PNGs reais do snapshot anterior. V4 CAT2 em execução. Não confundir galerias com gameplay.
- Esta branch executa os gates completos do build do candidato congelado, sem publish e sem merge na main. Executa também contrato geométrico v42 e de câmeras. Resultados não prorrogam automaticamente aprovação a código posterior.

O próximo marco é um fluxo legítimo no novo Nexus: criar, entrar, usar serviços, iniciar as duas etapas da primeira mina, minerar, vender com recibo e retornar, reabrir e confirmar persistência. Saves legados permanecem protegidos.
