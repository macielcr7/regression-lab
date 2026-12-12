# Regression Lab · Planejamento da v0.3

**Versão 0.3.0. Planejamento aprovado.**

A v0.3 traz os resultados da automação para a rodada de regressão. O QA envia um relatório JUnit XML, acompanha o processamento e consulta as tentativas aplicadas ou os itens que precisam de revisão. A base de comparação é a versão publicada [v0.2.0](https://github.com/macielcr7/regression-lab/releases/tag/v0.2.0).

## Escopo

| Entrega | Resultado esperado |
| --- | --- |
| [010 · Importar resultados JUnit](../../specs/v0.3/010-junit-import/spec.md) | Um XML enviado a uma rodada aberta gera um relatório de conciliação. Resultados vinculados viram tentativas da automação. |
| [011 · Publicar e consumir importações](../../specs/v0.3/011-outbox-and-messaging/spec.md) | A outbox preserva o trabalho aceito quando o RabbitMQ fica indisponível. O worker processa as mensagens quando o broker volta. |
| [012 · Repetir importações e entregas](../../specs/v0.3/012-idempotent-imports/spec.md) | Reenviar o upload ou receber a mesma mensagem novamente converge para os mesmos registros. |
| [013 · Reprocessar falhas e encaminhar à DLQ](../../specs/v0.3/013-import-retries-dlq/spec.md) | Falhas transitórias entram em espera com horário visível. A falha final fica consultável e é encaminhada à fila de falhas. |
| [014 · Acompanhar na interface](../../specs/v0.3/014-import-experience/spec.md) | O novo fluxo se integra à rodada, ao editor de casos e ao histórico de tentativas com o layout existente. |

## Decisões da versão

| Decisão | Proposta |
| --- | --- |
| Entrada inicial | Um JUnit XML de até 5 MiB, pela tela ou API local, com link de build opcional. O CI disponibiliza um XML do Playwright para experimentar a importação. |
| Vínculo | Referência exata por classe e nome de teste no catálogo, copiada na abertura da rodada. O relatório agrupa o que foi aplicado, ignorado e o que requer revisão. |
| Concorrência | A importação captura as revisões no aceite. Uma mudança concorrente é registrada como conflito no item, e os outros itens elegíveis podem avançar. |
| Mensageria | API e worker em processos separados, usando a mesma imagem Spring Boot. O PostgreSQL guarda a outbox, o relatório e o estado do trabalho. Docker Compose inclui RabbitMQ. |
| Retries | Uma tentativa inicial e até três reenvios por falha transitória, com esperas de 10 s, 30 s e 2 min. O agendamento fica no banco e a falha final segue para a DLQ. |
| Compatibilidade | Rotas continuam sob `/api/v1`. Os campos de vinculação são opcionais. A origem `IMPORTED` amplia o histórico, com orientação para clientes que usam uma lista fechada de valores. |
| Design | O briefing será aplicado ao projeto de protótipo já usado, com a navegação, componentes e layout da v0.2. A interface React entra depois da conferência do protótipo. |

## Documentação

| Documento | Conteúdo |
| --- | --- |
| [Plano de entrega](delivery-plan.md) | Sequência de trabalho, dependências e evidências até a entrega. |
| [Arquitetura e migração](architecture.md) | Camadas Java, modelo de dados, transações, estados, topologia e recuperação. |
| [Contrato OpenAPI](../../specs/openapi.yaml) | API completa da proposta, upload, cabeçalhos, estados, consultas e casos de erro. |
| [Plano de testes](qa/test-plan.md) | Critérios de aceitação, dados, cenários de falha e execução no CI. |
| [Guia operacional](operations-plan.md) | Roteiros de uso, migração, diagnóstico, backup da outbox e recuperação. |
| [Briefing de design](design-brief.md) | Telas, conteúdo, estados e referências visuais para o protótipo. |

## Critério de entrega

Em uma instalação nova ou atualizada, um QA consegue importar o arquivo de exemplo, revisar o relatório e localizar a origem automatizada no histórico. Com o broker parado, deve ser possível aceitar o upload, repetir a mesma requisição e concluir a importação após a recuperação. A verificação comprova revisão concorrente, redelivery após commit, retries, fila de falhas, migração e restauração em ambiente separado.
