# Arquitetura e migração da v0.3

O contexto `testmanagement` continua organizando o produto. A importação é um agregado próprio ligado à rodada e reaproveita o domínio que registra tentativas. A infraestrutura de upload, parser e mensageria implementa portas declaradas na aplicação.

## Camadas e nomes

| Camada | Responsabilidade e nomes propostos |
| --- | --- |
| Domínio | `domain/entity/testrunimport/TestRunImport.java` controla os estados. `AutomationReference` expressa o vínculo de catálogo e `TestRun` continua validando revisões e encerramento. |
| Aplicação | `SubmitTestRunImportUseCase`, `ProcessTestRunImportUseCase` e casos de uso de consulta em `application/usecase/testrunimport`. As portas separam leitura JUnit, transações, consulta e envio. |
| Infraestrutura | `TestRunImportController`, DTOs HTTP, `StaxJunitReportReader`, adaptadores JDBC para importações e outbox e adaptadores AMQP para publicação e consumo. Os nomes descrevem o papel ou a tecnologia. |
| Composição | A mesma imagem Spring Boot ativa os perfis da API e do worker, ligados por configuração. ArchUnit verifica que dependências de Spring, AMQP e persistência ficam nas camadas externas. |
| React | Extende as features de casos e rodadas, com clientes de HTTP e componentes de escopo restrito. O estado do processamento vem do servidor. |

## Aceite e publicação

1. A API valida multipart, cabeçalhos e URL, calcula a impressão digital e aplica a reserva idempotente já usada na v0.2. Ao aceitar um novo envio, verifica que a rodada está aberta e captura as revisões dos itens sob o bloqueio da rodada. Um único commit grava a importação inicial `QUEUED`, o XML, as revisões, a conclusão da reserva e o evento para a tentativa lógica 1.
2. O publicador usa uma transação curta e bloqueio com `SKIP LOCKED` para tomar a locação de um lote. Publica fora da transação. A atualização de envio exige a mesma locação vigente, confirmação positiva e rota de destino. Em caso de timeout, confirmação perdida ou retorno de roteamento, o evento fica publicável com o mesmo ID. Valores iniciais propostos são confirmação em até 5 s, locação de 30 s e backoff de publicação de 5 s até 30 s.
3. O envelope transporta `eventId`, `schemaVersion`, `type`, `importId` e `processingAttempt`. O evento terminal inclui um código de falha sanitizado. O arquivo é mantido separadamente no banco durante o processamento. Estados terminais liberam o XML bruto no mesmo commit que grava o resultado da importação. O hash permanece para o replay HTTP.

## Consumo e consistência

1. O worker confere ID, tentativa vigente e horário de liberação sob o bloqueio do trabalho. Ao iniciar a execução, muda o estado para `PROCESSING` e grava como contador o maior número de tentativa já iniciada. Uma entrega repetida da tentativa ainda vigente pode retomar a leitura do arquivo após desconexão. Uma entrega de tentativa superada ou importação terminal é reconhecida pelo estado do banco.
2. O parser lê o XML fora do bloqueio da rodada. Ao confirmar, o worker bloqueia primeiro a importação e confere outra vez a tentativa. Depois bloqueia a rodada para revalidar abertura e revisões. Fechamento e resultado manual continuam a usar o bloqueio único da rodada. O primeiro commit para uma tentativa lógica decide entre concluir, rejeitar, reagendar ou falhar.
3. A transação grava as entradas da conciliação e as tentativas aplicáveis com suas projeções. A restrição única de importação e item protege as inserções. O ACK do consumidor ocorre depois da confirmação. Se o processo parar entre commit e ACK, a entrega seguinte lê o mesmo estado terminal.
4. Se a falha for transitória, o worker grava a decisão e o evento agendado na outbox no mesmo commit. Se o banco cair antes de persistir a decisão, o consumidor conserva a entrega sem ACK, espera o intervalo de recuperação e a devolve à fila. A próxima entrega pode retomar a mesma tentativa do estado persistido.

## Estados da importação

| Estado | Significado | Próximo estado |
| --- | --- | --- |
| `QUEUED` | Aceita e aguardando o início. `processingAttempts` começa em 0. | `PROCESSING` |
| `PROCESSING` | O worker iniciou a tentativa vigente. | `COMPLETED`, `RETRY_SCHEDULED`, `REJECTED` ou `FAILED` |
| `RETRY_SCHEDULED` | Falha transitória registrada e próxima execução agendada. | `PROCESSING` |
| `COMPLETED` | Relatório disponível, com totais e classificações finalizados. | Terminal |
| `REJECTED` | XML inválido, formato fora dos limites ou rodada encerrada antes da aplicação. | Terminal |
| `FAILED` | Orçamento de processamento esgotado. Notificação agendada para a DLQ. | Terminal |

## RabbitMQ e observabilidade

| Elemento | Proposta |
| --- | --- |
| Processamento | Exchange direta `test-run-imports`, rota `process`, fila durável `test-run-imports.process`. |
| Falhas | Exchange direta `test-run-imports.dead`, rota `failed`, fila durável `test-run-imports.dlq`. Eventos de falha conhecidos são publicados pela outbox com confirmação. Uma política de dead-letter na fila de processamento encaminha envelopes inválidos pelo broker. |
| Disponibilidade local | Broker interno no Compose com volume próprio. API pronta com PostgreSQL migrado. Worker com prontidão de consumo própria. Contêiner web encaminha a API pela topologia da v0.2. |
| Métricas e logs | Contagem e idade do evento de outbox pendente mais antigo, tempo de espera, duração de processamento, retries, rejeições e falhas finais. Correlacionar `importId`, `eventId` e tentativa. Os logs usam códigos sanitizados. |

Entrega de mensageria pode ocorrer mais de uma vez. Confirmações de publicação, ACK e consistência dos dados são verificados nos pontos em que cada efeito se torna durável. [Confirmações no RabbitMQ](https://www.rabbitmq.com/docs/confirms) · [Configuração de DLX](https://www.rabbitmq.com/docs/dlx)

## Modelo e migrações propostas

| Migração | Alteração |
| --- | --- |
| V5 | Referência opcional em `test_cases` e na cópia de `test_run_items`. Registros anteriores inicializam com referência ausente. |
| V6 | `test_run_imports` guarda arquivo limitado, hash, metadados, revisões esperadas, estado, contador e horários. `test_run_import_entries` guarda posição, classificação, identidade quando disponível, resultado do XML e referências ao item e à tentativa. `test_run_attempts` ganha `IMPORTED` e `import_id` com unicidade por importação e item. |
| V7 | `outbox_events` guarda envelope, vencimento, locação, confirmações e identificador estável. Unicidade por importação, tipo de evento e número de processamento. |

Instalações V4 mantêm seus casos, rodadas, tentativas e chaves. Para usar o vínculo automático com casos existentes, o QA configura as referências e as inclui em uma nova rodada. A origem registrada na v0.2 e os novos campos ficam representados no contrato.

Num ensaio de restauração PostgreSQL com broker vazio, o procedimento reabre o envio do evento vigente das importações ativas e libera locações antigas, antes de subir o publicador e o worker. O evento usa o ID já persistido. Em retry agendado, o horário é preservado. Um trabalho `PROCESSING` volta à fila na mesma tentativa lógica e com o contador já gravado. A restauração compara o histórico, o estado e o replay HTTP. [Plano operacional](operations-plan.md)

[Contrato OpenAPI](../../specs/openapi.yaml) · [Plano de testes](qa/test-plan.md)
