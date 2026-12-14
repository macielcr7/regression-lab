# Plano de entrega da v0.5

**Desenvolvimento autorizado.** Consulte o [registro das verificações](qa/verification.md) para distinguir resultados locais e etapas de homologação. A publicação depende da homologação e da autorização para publicar.

## Sequência e esforço

Estimativa inicial para uma pessoa com o ambiente da v0.4 funcional. Os intervalos incluem testes de cada incremento. Não representam datas ou medições de execução.

| Etapa | Área responsável | Dias úteis de esforço | Demonstração ao fim da etapa |
| --- | --- | --- | --- |
| Fundação | Engenharia e QA | 2–3 | Reprodução da versão publicada, dados V7, matriz de acesso e fluxos revisados. |
| 016 | Backend e operação | 4–6 | Rastro de uma importação, painéis e diagnóstico de falhas. |
| 017 | Backend e identidade | 5–8 | Login, autorização de pessoas e serviços, autoria e continuidade do modo local. |
| 018 | Domínio e API | 4–6 | Política versionada, prévia, encerramento atômico e decisão consultável. |
| 020 | Produto e frontend | 3–5 | Entrada, revisão da política e investigação da reprovação em desktop e 360 px. |
| 019 | QA e desempenho | 3–5 | Três jornadas sob carga, amostras e integridade verificadas. |
| Homologação | Engenharia e QA | 2–4 | Migração, restauração, documentação e evidências da versão. |

**Total estimado de 23 a 37 dias úteis de esforço.** As maiores incertezas são a integração do provedor com o proxy e a disponibilidade de um executor de carga estável. A preparação de 019 pode acompanhar 020 quando os contratos estiverem estáveis. O ensaio oficial de carga acontece entre R-01 e R-02 para medir a mesma revisão que será homologada. A numeração identifica a especificação de origem.

## Fundação

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| F-01 | Fixar a tag v0.4.0 e reproduzir o conjunto atual de 63 testes Java, 7 de frontend e 22 de navegador. Preservar massa V7 com histórico, chaves e trabalhos em curso. | Aprovação | Referência reproduzível com resultados, artefatos e snapshot restaurável. |
| F-02 | Conferir versões e dependências, orçamento de recursos, credenciais efêmeras e isolamento de ambientes. Revisar o contrato candidato contra o ativo. | Aprovação | Matriz de combinações Compose e diferenças de contrato revisadas. |
| F-03 | Elaborar protótipo de baixa fidelidade com o [briefing](design-brief.md), usando dados sintéticos. | Aprovação | Fluxos de acesso, decisão e erro revisáveis antes do React. |

## 016 · Observabilidade

Executar [T-1601 a T-1605](../../specs/v0.5/016-observability/tasks.md) conforme o [plano técnico](../../specs/v0.5/016-observability/plan.md). O núcleo continua operando com o conjunto de diagnóstico desligado.

## 017 · Autenticação e permissões

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-1701 | Validar provedor local, emissor público, callback e rede entre API e provedor. Definir modos e trava de proteção com V9. | F-02, T-1602 | Instalações nova e atualizada iniciam no modo previsto. Erro de configuração não abre acesso livre. |
| T-1702 | Implementar sessão, entrada, CSRF, saída, validação de tokens de serviço e respostas HTTP. | T-1701 | Sessão de pessoa e credencial de automação verificadas separadamente. |
| T-1703 | Aplicar permissões em todas as operações. Associar ator à reserva idempotente e às gravações confirmadas. | T-1702 | Matriz completa, conflitos entre identidades, auditoria e rollback comprovados. |
| T-1704 | Homologar indisponibilidade do provedor, privacidade da telemetria e recuperação de importações aceitas. | T-1605, T-1703 | Evidências de AC-017-01 a AC-017-07 e testes de regressão do modo livre. |

[Especificação de acesso](../../specs/v0.5/017-authentication-and-roles/spec.md)

## 018 · Quality gates

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-1801 | Modelar política, revisão, regras e veredito com o comparador da v0.4. | F-01 | Limites exatos, denominador vazio e casos modificados cobertos em domínio puro. |
| T-1802 | Preparar V10 e a publicação condicional da política. Fixar a revisão e a referência na abertura e preservar replay. | T-1703, T-1801 | Duas edições concorrentes produzem um vencedor. Rodadas abertas mantêm a política escolhida. |
| T-1803 | Consultar prévia, persistir decisão junto do fechamento e expor o parecer no resumo e no detalhe. | T-1802 | Corridas com worker, fechamento repetido e rollback testados em PostgreSQL. |
| T-1804 | Validar contrato, exemplos e integração consumidora que só aceita aprovação final. | T-1803 | AC-018-01 a AC-018-08 comprovados, incluindo histórico legado e erro técnico. |

[Especificação de qualidade](../../specs/v0.5/018-quality-gates/spec.md)

## 019 · Testes de carga

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-1901 | Preparar massa determinística, destino exclusivo e limites do gerador. | F-01, F-02 | Execução fora do ambiente dedicado recusada antes de gravar dados. |
| T-1902 | Montar as jornadas com credencial de serviço, medição e reconciliação do banco e da fila. | T-1704, T-1804, T-1901 | Upload aceito e conclusão medidos separadamente. Nenhuma gravação duplicada. |
| T-1903 | Calibrar a referência, registrar o custo da telemetria e integrar o teste curto ao CI. | T-1902 | Metas revisadas antes da medição oficial. Ensaio com falha controlada retorna sinal de reprovação. |
| T-1904 | Repetir o perfil de referência no candidato e publicar relatório sanitizado como artefato. | R-01 | AC-019-01 a AC-019-06 e resultados por repetição com o commit identificado. |

[Especificação de carga](../../specs/v0.5/019-load-testing/spec.md) · [Perfis de execução](qa/load-test-plan.md)

## 020 · Experiência de uso

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-2001 | Conferir o protótipo em ambos os temas e perfis, com revisão de conteúdo e acessibilidade. | F-03 | Estados de sessão e decisão aprovados para desenvolvimento. |
| T-2002 | Integrar sessão, menu, permissões, estados de indisponibilidade e retomada segura. | T-1703, T-2001 | Interface e API aplicam a mesma matriz e descartam rascunhos de outra identidade. |
| T-2003 | Integrar seletor, edição de política, prévia, confirmação, relatório e código de diagnóstico. | T-1803, T-2002 | Do parecer ao histórico com filtro e referência preservados. |
| T-2004 | Validar Playwright, teclado, impressão, 360 px e tema escuro. | T-2003 | Evidências de AC-020-01 a AC-020-06 com dados reais de QA. |

[Especificação de interface](../../specs/v0.5/020-access-and-gate-experience/spec.md)

## Homologação e publicação

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| R-01 | Consolidar a documentação entregue, guia de migração, notas e exemplos. Promover o contrato aprovado, reconciliado com os testes. | T-1704, T-1804, T-1903, T-2004 | Documentação e contrato descrevem a mesma versão. |
| R-02 | Executar a [matriz completa](qa/test-plan.md), atualização V7, restauração com broker vazio e ensaio de retorno. | R-01, T-1904 | Relatório por critério, incidentes resolvidos e evidência do mesmo conteúdo candidato. |
| R-03 | Preparar a revisão da entrega e, após autorização, publicar a tag e as notas. | R-02 e autorização de publicação | Verificações da revisão aprovadas, tag conferida e demonstração reproduzida. |

Qualquer ajuste de código após R-02 exige repetir as verificações afetadas no novo candidato. Falta de evidência bloqueia o critério correspondente.

[Voltar ao planejamento](README.md)
