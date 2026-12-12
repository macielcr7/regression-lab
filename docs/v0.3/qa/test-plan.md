# Plano de testes da v0.3

Os cenários de falha usam um projeto Compose de QA e dados sintéticos. A matriz liga as especificações aos testes e aos ensaios operacionais.

## Dados e cenários

| Base | Preparação | Finalidade |
| --- | --- | --- |
| Instalação limpa | Subir PostgreSQL, RabbitMQ, API, worker e web. Usar casos de checkout com referências explícitas no catálogo. | Demonstrar upload em UI e API, estados e consulta do histórico. |
| Banco da v0.2 | Aplicar migrações V1 a V4 e gravar catálogo, rodadas abertas e encerradas, tentativas e replay idempotente. | Conferir atualização V4 → V7 e reaproveitar a regressão da v0.2. |
| Relatórios JUnit | Usar o [arquivo de exemplo](../../../specs/v0.3/examples/junit-checkout.xml), amostras Maven/Playwright e fixtures de formato inválido, limites e ambiguidades. | Provar classificação, validação e segurança do parser. |
| Concorrência | Pausar parser e confirmação com barreiras, usar transações independentes e relógio controlado. | Exercitar edições simultâneas, fechamento, retries e redeliveries com ordem repetível. |
| Descontinuidade de serviço | Broker, worker e PostgreSQL sob Testcontainers ou Compose de QA. Pausar componentes e injetar falhas de confirmação de modo controlado. | Provar aceite, reconexão, reaplicação da publicação, fila de falhas e diagnósticos. |
| Restauração | Fazer backup com trabalhos concluídos e ativos e restaurar para outro projeto com broker vazio. | Recuperar evento vigente, revisões, tentativas e replay. |

## Rastreabilidade

### 010 · Importação JUnit

| Critério | Verificação | Evidência |
| --- | --- | --- |
| AC-010-01 | `RegressionLabApiIT#reconcilesJUnitWithoutReplacingAConcurrentManualResult` | `202`, `Location`, listagem e `404` para vínculo incorreto. |
| AC-010-02 | `RegressionLabApiIT#validatesMultipartAndRollsBackAnUnacceptedImport` e cenário de limite via Compose | `400`, `413`, `415` e Problem Details coerente pelo proxy. |
| AC-010-03 | `StaxJunitReportReaderTest` e `UpgradeFromV4IT#preservesOrClearsCatalogReferenceAndImportsAgainstTheUpgradedRunSnapshot` | Raízes aceitas, status, notas e vínculo no histórico. |
| AC-010-04 | `RegressionLabApiIT#classifiesAmbiguitiesAndConcurrentDeliveriesApplyOnlyOnce` | Totais, ambiguidades, classificações e paginação estáveis. |
| AC-010-05 | `StaxJunitReportReaderTest` e `RegressionLabApiIT#rejectsInvalidReportsAndAClosureBeforeApplication` | Limites de arquivo e de estrutura, DTD desabilitada e rejeição sem gravações de resultado. |
| AC-010-06 | `UpgradeFromV4IT#preservesOrClearsCatalogReferenceAndImportsAgainstTheUpgradedRunSnapshot` | Copia referência, distingue omissão e nulo e preserva a cópia histórica. |
| AC-010-07 | `RegressionLabApiIT#reconcilesJUnitWithoutReplacingAConcurrentManualResult` | Uma revisão resulta em conflito, e outro item recebe tentativa no mesmo lote. |
| AC-010-08 | `RegressionLabApiIT#rejectsInvalidReportsAndAClosureBeforeApplication` | Rejeição no processamento após fechamento. Um novo aceite após fechar recebe `409`. |

### 011 · Outbox e RabbitMQ

| Critério | Verificação | Evidência |
| --- | --- | --- |
| AC-011-01 | `RegressionLabApiIT#validatesMultipartAndRollsBackAnUnacceptedImport` | Prova rollback do upload e da reserva com a importação e evento. |
| AC-011-02 | `qa/verify-compose.mjs` | `202` sem broker e conclusão depois do retorno. |
| AC-011-03 | `ImportMessagingIT#returnedPublishAndExpiredLeaseKeepTheSameEventPublishable` | Fila real retorna falta de rota. A outbox só conclui o envio confirmado com vínculo. |
| AC-011-04 | `ImportMessagingIT#returnedPublishAndExpiredLeaseKeepTheSameEventPublishable` | Dois publicadores, locação vencida e perda de confirmação ou de atualização do banco. |
| AC-011-05 | Ensaio Compose de broker com volume e worker parado | Mensagem persistida, retomada do worker e mesmo serviço web. |
| AC-011-06 | `qa/verify-compose.mjs` e roteiro operacional | Idade da outbox, tempo do trabalho e IDs de correlação em logs. |

### 012 · Idempotência

| Critério | Verificação | Evidência |
| --- | --- | --- |
| AC-012-01 | `RegressionLabApiIT#reconcilesJUnitWithoutReplacingAConcurrentManualResult` | Mesmo ID e `Location`, inclusive depois da conclusão e do fechamento da rodada. |
| AC-012-02 | `RegressionLabApiIT#reconcilesJUnitWithoutReplacingAConcurrentManualResult` | Alterar bytes ou link conflita. Um UUID novo admite outra importação. |
| AC-012-03 | `RegressionLabApiIT#validatesMultipartAndRollsBackAnUnacceptedImport` | Chaves inválidas e reenvio após rollback. O limite de espera compartilhado com a v0.2 é verificado pelo teste `returnsRetryableTimeoutOnClaim`. |
| AC-012-04 | `RegressionLabApiIT#convergesConcurrentUploadsIntoOneJobAndOutboxEvent` | Duas requisições, uma importação e um evento inicial. |
| AC-012-05 | `ImportMessagingIT#redeliversAfterAnAttemptCommitsBeforeAck` | Queda entre commit e ACK e consumo repetido com contagem idêntica. |
| AC-012-06 | `RegressionLabApiIT#classifiesAmbiguitiesAndConcurrentDeliveriesApplyOnlyOnce` e `RegressionLabApiIT#recoversAReopenedScheduledEventAtItsOriginalTime` | Duas entregas da tentativa atual e uma de geração superada. |

### 013 · Retries e DLQ

| Critério | Verificação | Evidência |
| --- | --- | --- |
| AC-013-01 | `RegressionLabApiIT#persistsRetryScheduleAndOneTerminalEventAfterFourAttempts` e `RegressionLabApiIT#recoversAReopenedScheduledEventAtItsOriginalTime` | Relógio controlado, backoff, janela de espera e reinício do worker. |
| AC-013-02 | `qa/verify-compose.mjs` | Falha de publicação e consumo têm contadores distintos. |
| AC-013-03 | `RegressionLabApiIT#rejectsInvalidReportsAndAClosureBeforeApplication` | Erro terminal de domínio ou formato, com motivo na consulta. |
| AC-013-04 | `RegressionLabApiIT#persistsRetryScheduleAndOneTerminalEventAfterFourAttempts` e `ImportMessagingIT#publishesTerminalEventToDeadLettersWithOnlyVersionedMetadata` | Quatro tentativas lógicas, falha final e publicação confirmada após indisponibilidade. |
| AC-013-05 | `ImportMessagingIT#rejectsMalformedEnvelopeToDeadLettersAndRetainsAFailedDeliveryForRetry` | Versão inválida encaminhada pela política do RabbitMQ. |
| AC-013-06 | `qa/verify-compose.mjs` | Banco fora depois do início, reconexão com intervalo e retorno na mesma tentativa lógica. |

### 014 · Interface

| Critério | Verificação | Evidência |
| --- | --- | --- |
| AC-014-01 | `junit-import.spec.ts` e `automation-reference.spec.ts` | Tela dentro da rodada e dos casos, em desktop e 360 px. |
| AC-014-02 | `junit-import.spec.ts` · consulta e retomada da URL | Estado recarregado, horário de retry e consulta da rodada encerrada. |
| AC-014-03 | `junit-import.spec.ts` · perda da primeira resposta | Primeiro envio chega ao backend. Reenvio apresenta a mesma chave e importação. |
| AC-014-04 | `junit-import.spec.ts` · revisão da conciliação | Filtro, conflito, origem e acesso ao histórico. |
| AC-014-05 | `junit-import.spec.ts` · teclado e viewport | Foco, nome acessível, anúncio de mudança e erros associados. |
| AC-014-06 | `junit-import.spec.ts` · cenário de ponta a ponta | Upload real, importação concluída e tentativas aplicadas no resumo. |

## Contrato, upgrade e regressão

- Executar lint no OpenAPI candidato e validar as respostas de integração por operação, cabeçalho, status e esquema. Cobrir a requisição multipart, `202`, replay, detalhe/entradas, `400`, `404`, `409`, `413`, `415` e `503`. As rejeições após aceite são verificadas no estado do recurso consultado.
- Executar unitários e ArchUnit sem serviços externos. Usar PostgreSQL e RabbitMQ reais nos testes de integração. Controlar o relógio para as janelas de retries. Nos ensaios Compose, usar prazos máximos e conferir a prontidão real a cada transição. [Módulo RabbitMQ do Testcontainers](https://java.testcontainers.org/modules/rabbitmq/)
- Reexecutar os testes da v0.2 de gravação condicional, idempotência, tentativas, upgrade da v0.1.0, Nginx e restauração. Acrescentar upgrade de V4 e recuperação de importações ativas a partir do volume restaurado. Repetir o teste de restauração em broker vazio com um evento enviado e sem tentativa aplicada.
- Publicar o XML de demonstração, relatório Playwright e logs de diagnóstico como artefatos de CI conforme as verificações. Os exemplos operacionais usam dados sintéticos e portas isoladas.

## Execução local

Na pasta `backend`, execute `./mvnw.cmd verify` no PowerShell ou `sh ./mvnw verify` em Linux/macOS. Use Java 21 e Docker ativo. A integração aplica o Flyway em banco novo, em V1 e em V4.

Para Playwright e os ensaios de infraestrutura, use um projeto Compose descartável. No PowerShell, defina as portas antes de subir o ambiente.

```powershell
$env:REGRESSION_LAB_WEB_PORT = '3004'
$env:REGRESSION_LAB_BASE_URL = 'http://127.0.0.1:3004'
```

No Linux ou macOS, use `export REGRESSION_LAB_WEB_PORT=3004` e `export REGRESSION_LAB_BASE_URL=http://127.0.0.1:3004`. A partir da raiz, execute no mesmo terminal.

```sh
docker compose -p regression-lab-qa -f compose.yaml -f qa/compose.proxy.yaml up -d --build --wait
cd frontend
npm ci
npm exec -- playwright install chromium
npm run test:e2e
cd ..
node qa/verify-compose.mjs
```

O ensaio recria a API com novo IP, para RabbitMQ durante um upload, interrompe o PostgreSQL durante uma tentativa e recupera uma importação de um backup em outro volume. Ao usar um nome de QA diferente, passe o mesmo nome ao Compose e a `REGRESSION_LAB_QA_PROJECT`.

Para descartar a base do ensaio, confira o nome e remova os volumes do projeto de QA.

```sh
docker compose -p regression-lab-qa -f compose.yaml -f qa/compose.proxy.yaml down --volumes
```

[Plano de entrega](../delivery-plan.md) · [Plano operacional](../operations-plan.md) · [Contrato OpenAPI](../../../specs/openapi.yaml)
