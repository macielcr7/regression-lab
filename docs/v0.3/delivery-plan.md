# Plano de entrega da v0.3

Cada incremento reúne requisito, contrato, código e verificação. A aprovação libera a fundação e a preparação do protótipo no projeto de design existente.

## Sequência

| Etapa | Resultado verificável |
| --- | --- |
| Fundação | Esquema V4 de referência, fixtures JUnit, contrato candidato e briefing de design. |
| Importação | Uma rodada aberta recebe um arquivo, expõe o trabalho por HTTP e associa resultados às cópias dos casos. |
| Outbox e mensageria | O aceite transacional sobrevive à indisponibilidade do RabbitMQ e o worker processa as entregas. |
| Idempotência, retries e DLQ | Reenvios e redeliveries são exercitados, a espera é persistida e falhas finais chegam à fila. |
| Interface | O usuário envia, acompanha, filtra e abre o histórico da importação pelo navegador. |
| Verificação e entrega | Migração, restauração, demonstração, contrato e documentação passam pela mesma matriz de aceitação. |

## Fundação

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| F-01 | Fixar a v0.2.0 como base de regressão e preparar dados V4 com casos, rodadas, tentativas e chaves confirmadas. | Aprovação do plano | A atualização pode ser conferida pela API e pelo histórico. |
| F-02 | Preparar XMLs válidos e inválidos, fixtures de Maven/Playwright e ampliar o teste de contrato para multipart e respostas assíncronas. | F-01 | Formatos e classificações ficam reproduzíveis no CI. |
| F-03 | Aplicar o [briefing](design-brief.md) no projeto de protótipo existente, com dados de exemplo. | Aprovação do plano | O upload, a consulta e os estados estão navegáveis no layout atual. |

## 010 · Importação JUnit

Executar [T-1001 a T-1005](../../specs/v0.3/010-junit-import/tasks.md). As consultas e o aceite caminham junto ao modelo de dados. A conciliação exercita as revisões do domínio antes de conectar o handler do broker.

## 011 · Outbox e RabbitMQ

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-1101 | Criar V7 e a porta de outbox para o aceite e para decisões do worker. | T-1002 | Rollback do aceite inclui o evento inicial. |
| T-1102 | Implementar o publicador com locação, confirmações, retorno de roteamento e recuperação do envio. | T-1101 | Publicação com falha mantém o evento disponível para retomada. |
| T-1103 | Montar exchange, filas, adaptador de consumo e perfis Compose da API e do worker. | T-1005, T-1102 | Um arquivo aceito com broker indisponível termina após a retomada. |
| T-1104 | Expor saúde, métricas e logs correlacionados e executar os cenários de broker e worker indisponíveis. | T-1103 | O diagnóstico identifica atraso, falha de rota e retomada do serviço. |

[Especificação de mensageria](../../specs/v0.3/011-outbox-and-messaging/spec.md)

## 012 · Idempotência

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-1201 | Reusar a reserva da v0.2 no upload e calcular a impressão digital do arquivo e do link de build. | T-1101 | Replay, chave conflitante, bloqueio e rollback verificados. |
| T-1202 | Definir o controle transacional da tentativa de processamento e a unicidade de tentativa de teste por importação e item. | T-1002 | Mensagem duplicada ou superada deixa o estado confirmado íntegro. |
| T-1203 | Exercitar requisições concorrentes e falhas entre commit, ACK e confirmação da publicação. | T-1004, T-1103, T-1202 | A prova usa transações independentes e redelivery do RabbitMQ. |

[Especificação de idempotência](../../specs/v0.3/012-idempotent-imports/spec.md)

## 013 · Retries e DLQ

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-1301 | Persistir contador, backoff, horário do próximo envio e estado da decisão em transação. | T-1101, T-1202 | O próximo processamento só começa após a janela prevista. |
| T-1302 | Ligar a notificação terminal à DLQ e configurar o encaminhamento de envelopes inválidos pelo broker. | T-1103, T-1301 | O status final e a mensagem de falha podem ser conferidos separadamente. |
| T-1303 | Cobrir rejeições, indisponibilidade de banco, exaustão de retries e reconexão com Testcontainers. | T-1203, T-1302 | Os testes distinguem problema de publicação, retorno de consumo e falha de negócio. |

[Especificação de retries](../../specs/v0.3/013-import-retries-dlq/spec.md)

## 014 · Interface

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-1401 | Conferir o protótipo com o briefing, os componentes atuais e os estados vazios, ativos e terminais. | F-03 | O fluxo usa a mesma navegação e cabe em desktop e 360 px. |
| T-1402 | Implementar formulário, reutilização da chave, lista de importações e acompanhamento do estado. | T-1004, T-1301, T-1401 | O envio pode ser recuperado após perda da resposta. |
| T-1403 | Implementar edição da referência, filtro de entradas e vínculo com o histórico de tentativas. | T-1005, T-1401 | Conflitos e tentativas automatizadas ficam consultáveis. |
| T-1404 | Rodar Playwright em desktop e 360 px com upload, perda de resposta, histórico e navegação acessível. | T-1303, T-1402, T-1403 | O navegador comprova o fluxo com o backend da v0.3. |

[Especificação da interface](../../specs/v0.3/014-import-experience/spec.md)

## Documentação e entrega

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| R-01 | Atualizar README, arquitetura, OpenAPI ativo, changelog e guia operacional com exemplos executáveis. | T-1104, T-1303, T-1404 | Um tester consegue começar pela interface ou API e encontrar o significado de cada estado. |
| R-02 | Homologar instalação limpa, upgrade e restauração com broker vazio. Executar regressão e matriz no CI. | T-1104, T-1203, T-1303, T-1404 | Relatórios e logs mostram o resultado por cenário e por critério. |
| R-03 | Conferir a demonstração, empacotar a versão 0.3.0 e preparar as notas com o guia e o contrato. | R-01, R-02 | A versão e os exemplos correspondem ao que foi validado. |

[Plano de testes](qa/test-plan.md) · [Plano operacional](operations-plan.md) · [Contrato OpenAPI](../../specs/openapi.yaml)
