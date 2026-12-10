# Plano de testes da v0.2

A execução usa uma instância separada da instalação de trabalho e dados sintéticos. A integração contínua executa os testes de Java e PostgreSQL, a verificação de React e OpenAPI e o ensaio em Docker Compose.

## Dados e cenários

| Base | Preparação | Finalidade |
| --- | --- | --- |
| Banco vazio | Subir a aplicação e aplicar V1 a V4. Carregar os dois casos da demonstração. | Verificar instalação limpa, regressão da v0.1.0 e fluxo novo no navegador. |
| Banco V1 | Aplicar a migração original, carregar casos ativos e arquivados, rodadas abertas e encerradas, um item pendente e resultados com datas e observações conhecidas. | Comparar IDs, textos, datas, resumos e origem das tentativas antes e depois da atualização. |
| Concorrência | Duas transações PostgreSQL independentes com barreiras de sincronização e relógio controlado para as datas persistidas. | Exercitar revisão antiga, disputa de chave, rollback e encerramento concorrente. |
| Rede | Projeto Compose isolado com IP inicial e final conhecidos, o mesmo contêiner web e uma rodada gravada antes da recriação. | Medir a recuperação após troca de endereço e verificar a continuidade do fluxo. |
| Recuperação | Exportar um backup e restaurá-lo em um segundo projeto Compose com volume próprio. | Verificar conteúdo, histórico, datas e chave idempotente após restauração. |

## Reproduções de partida na v0.1.0

| Falha | Reprodução na v0.1.0 | Resultado esperado na v0.2.0 |
| --- | --- | --- |
| Sobrescrita | Abra o mesmo caso em duas abas, salve títulos diferentes na sequência e recarregue a primeira. | A segunda edição recebe `412` e preserva o rascunho. |
| Duplicação | Envie o mesmo `POST /api/v1/test-runs` duas vezes com a mesma versão e seleção. A v0.1.0 devolve dois IDs. | Com a mesma chave, os dois envios devolvem o mesmo ID e o mesmo `Location`. |
| Texto inválido | Envie uma criação com `"title":"Caso\u0000"` no JSON e passos e resultado válidos. A v0.1.0 devolve `500`. | A API devolve `400 VALIDATION_ERROR` com o campo `title`. |
| Endereço da API | Mantenha o serviço web no ar e recrie o contêiner da API em outro IPv4 no mesmo projeto. Na v0.1.0, a consulta continua falhando pelo proxy depois que a API volta a ficar saudável. | O mesmo web volta a responder `200` em até 20 segundos após a saúde da API. |

## Rastreabilidade

### 005 · Gravação condicional

| Critério | Verificação | Evidência |
| --- | --- | --- |
| AC-005-01 | `RegressionLabApiIT#editsAndArchivesTheCatalogWhilePreservingPastSnapshots` | Edição confirmada, novo `ETag` e leitura coerente. |
| AC-005-02 | `RegressionLabApiIT#rejectsSecondWriteFromSameRevision` | Dois consumidores com a mesma revisão, um `200`, um `412`. |
| AC-005-03 | `RegressionLabApiIT#requiresSingleStrongTag` | Ausência retorna `428` e formatos inválidos retornam `400` nas três rotas protegidas. |
| AC-005-04 | `RegressionLabApiIT#editsAndArchivesTheCatalogWhilePreservingPastSnapshots` | Arquivamento desatualizado, confirmação, repetição com revisão atual e recusa de edição de caso arquivado. |
| AC-005-05 | `RegressionLabApiIT#checksRevisionPerItemAndPaginatesAttemptsNewestFirst` | Cada item tem seu próprio marcador. Uma edição de item diferente pode avançar. |
| AC-005-06 | `conditional-writes.spec.ts` | Rascunho de caso e de tentativa preservados e reaplicação explícita com a revisão atual. |

### 006 · Idempotência

| Critério | Verificação | Evidência |
| --- | --- | --- |
| AC-006-01 | `RegressionLabApiIT#replaysConfirmedCreationsAndRejectsAChangedPayload` e `idempotency.spec.ts` | Mesma identidade e mesmo `Location`, inclusive quando o navegador perde a primeira resposta. |
| AC-006-02 | `RegressionLabApiIT#replaysConfirmedCreationsAndRejectsAChangedPayload` | `409` em mesmo escopo. Escopos distintos e chaves novas preservam operações independentes. |
| AC-006-03 | `RegressionLabApiIT#convergesConcurrentCreations` | Uma linha de dados e uma reserva confirmada, com resultados para o mesmo recurso. |
| AC-006-04 | `RegressionLabApiIT#releasesClaimWhenWriteRollsBackAndValidatesKey` | A transação falha após reservar. O reenvio confirma uma única gravação. |
| AC-006-05 | `RegressionLabApiIT#recordsCorrectsClosesAndFindsHistory` | Reenvio responde com o estado atual e mantém a contagem anterior. |
| AC-006-06 | `RegressionLabApiIT#releasesClaimWhenWriteRollsBackAndValidatesKey` e `RegressionLabApiIT#replaysConfirmedCreationsAndRejectsAChangedPayload` | Chave ausente, chave inválida, espaços normalizados e alteração da ordem dos casos. |
| AC-006-07 | `RegressionLabApiIT#returnsRetryableTimeoutOnClaim` | `503`, `Retry-After` e reenvio com a chave original. |

### 007 · Validação de texto

| Critério | Verificação | Evidência |
| --- | --- | --- |
| AC-007-01 | `TextPolicyTest#rejectsInvalidUnicodeAndControls` e `RegressionLabApiIT#returnsFieldErrorsForInvalidTextAndDefectUrl` | Resposta `400` com indicação de campo ou corpo e estado persistido intacto. |
| AC-007-02 | `RegressionLabApiIT#validatesTextTypesFieldsAndPagination` e `RegressionLabApiIT#returnsFieldErrorsForInvalidTextAndDefectUrl` | Campo obrigatório em branco devolve `400`. Observação em branco para resultado negativo devolve `422`. |
| AC-007-03 | `TextPolicyTest#countsCodePointsAndKeepsInnerFormatting` | Tabulação e quebra interna preservadas. Limite por ponto de código, incluindo caracteres suplementares. |
| AC-007-04 | `TextPolicyTest#validatesOptionalDefectReference`, `RegressionLabApiIT#returnsFieldErrorsForInvalidTextAndDefectUrl` e `regression-flow.spec.ts` | Erro associado ao campo `defectUrl` e estado preservado. |
| AC-007-05 | `UpgradeFromV1IT#keepsPreviouslyStoredTextAndValidatesNewEdits` | Conteúdo histórico legível e novas gravações sujeitas à política atual. |

### 008 · Recuperação

| Critério | Verificação | Evidência |
| --- | --- | --- |
| AC-008-01 | `qa/verify-compose.mjs` | IP novo, mesmo contêiner web e `200` em até 20 segundos após a saúde da API. |
| AC-008-02 | `qa/verify-compose.mjs` | Conteúdo anterior, caminho, parâmetros e `X-Request-Id` preservados. |
| AC-008-03 | `idempotency.spec.ts` · retomada de formulário | Falha transitória simulada, conteúdo mantido e reenvio com a mesma chave. |
| AC-008-04 | Roteiro manual do [guia operacional](../operations-plan.md) | Diagnóstico por serviço e consulta bem-sucedida depois da recuperação. |

### 009 · Tentativas e migração

| Critério | Verificação | Evidência |
| --- | --- | --- |
| AC-009-01 | `RegressionLabApiIT#recordsCorrectsClosesAndFindsHistory` | Lista vazia, marcador presente e contagem zero. |
| AC-009-02 | `RegressionLabApiIT#recordsCorrectsClosesAndFindsHistory`, `regression-flow.spec.ts` e `qa/verify-compose.mjs` | Resultado recente no resumo e observação, data e defeito preservados no histórico. |
| AC-009-03 | `RegressionLabApiIT#checksRevisionPerItemAndPaginatesAttemptsNewestFirst` | Dois envios intencionais iguais, duas tentativas. Repetir o último envio mantém duas. |
| AC-009-04 | `RegressionLabApiIT#recordsCorrectsClosesAndFindsHistory` | Consulta na rodada encerrada, `409` para nova gravação e replay de gravação confirmada. |
| AC-009-05 | `RegressionLabApiIT#checksItemOwnershipBeforeRecording` e `RegressionLabApiIT#checksRevisionPerItemAndPaginatesAttemptsNewestFirst` | `404` para vínculo inválido. Páginas na ordem e totais corretos. |
| AC-009-06 | `UpgradeFromV1IT#importsLatestResultsWithOriginalDates` | Tentativas `MIGRATED`, itens pendentes com zero, rodada encerrada legível e cópias intactas. |

## Contrato e regressão

- Validar o OpenAPI com lint e conferir respostas HTTP reais contra a operação, o status, os tipos e os cabeçalhos documentados. A integração cobre criação, detalhe, replay, histórico paginado, `400`, `409`, `412`, `422`, `428` e `503`.
- Reexecutar os critérios da v0.1.0 adaptados aos cabeçalhos da nova versão. Preservar os cenários de cópia do caso, arquivamento, observação obrigatória, pendências e encerramento em concorrência.
- Rodar Playwright em desktop e em 360 px. Verificar teclado, erros associados aos campos, conflito, retorno ao histórico e reenvio após perda de resposta.
- Conferir backup e restauração em volume separado. Comparar o caso, a rodada, as tentativas com seus horários e a identidade retornada no replay.

## Execução local

Na pasta `backend`, execute `./mvnw.cmd verify` no PowerShell ou `sh ./mvnw verify` no Linux/macOS. Os testes de integração partem de um banco vazio e de uma base V1 com dados conhecidos. As dependências incluem Java 21 e Docker.

Para navegador, proxy e restauração, use Node.js 24, Docker Compose e uma porta livre. No PowerShell, execute a partir da raiz.

```powershell
$env:REGRESSION_LAB_WEB_PORT = '3004'
$env:REGRESSION_LAB_BASE_URL = 'http://127.0.0.1:3004'
$env:REGRESSION_LAB_DEMO_ENABLED = 'true'
```

No Linux ou macOS, use estas variáveis.

```sh
export REGRESSION_LAB_WEB_PORT=3004
export REGRESSION_LAB_BASE_URL=http://127.0.0.1:3004
export REGRESSION_LAB_DEMO_ENABLED=true
```

Depois, execute os testes e o ensaio no mesmo terminal.

```sh
docker compose -p regression-lab-qa -f compose.yaml -f qa/compose.proxy.yaml up -d --build --wait
cd frontend
npm ci
npm exec -- playwright install chromium
npm run test:e2e
cd ..
node qa/verify-compose.mjs
```

O ensaio registra o tempo de recuperação e informa quando a cópia restaurada confirma o histórico e o replay. Use `REGRESSION_LAB_QA_PROJECT` com o mesmo nome passado ao Compose se escolher um nome de QA diferente do exemplo. Após a conferência, descarte apenas a instância de QA e o volume dela.

```sh
docker compose -p regression-lab-qa -f compose.yaml -f qa/compose.proxy.yaml down --volumes
```

[Entrega](../delivery-plan.md) · [Contrato OpenAPI](../../../specs/openapi.yaml)
