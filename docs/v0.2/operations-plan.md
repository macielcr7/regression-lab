# Guia de operação e migração da v0.2

## Executar e configurar

Com Git e Docker Compose disponíveis, siga o [roteiro rápido](../../README.md#executar-a-demonstração). O Compose expõe a interface e a API em `127.0.0.1:3000`. Cada nome de projeto Compose tem seu próprio volume do PostgreSQL.

| Variável | Uso |
| --- | --- | --- |
| `REGRESSION_LAB_WEB_PORT` | Porta do navegador no Compose. O padrão é `3000`. |
| `REGRESSION_LAB_DEMO_ENABLED` | Carrega os casos fictícios quando habilitada. O Compose usa `true` por padrão. |
| `REGRESSION_LAB_DATABASE_PASSWORD` | O Compose fornece o mesmo valor ao PostgreSQL e à aplicação. Um volume existente usa a senha configurada no banco. |
| `REGRESSION_LAB_DATABASE_URL`, `REGRESSION_LAB_DATABASE_USER` | Configuração do backend quando executado fora do Compose. A configuração local aponta para o banco `regressionlab` na porta `5432`, com usuário `regressionlab`. |

No PowerShell, defina as variáveis para iniciar uma instalação sem dados de demonstração em uma porta alternativa.

```powershell
$env:REGRESSION_LAB_WEB_PORT = '3002'
$env:REGRESSION_LAB_DEMO_ENABLED = 'false'
docker compose -p regression-lab-isolado up -d --build --wait
```

No Linux ou macOS, você pode definir os mesmos valores para o comando.

```sh
REGRESSION_LAB_WEB_PORT=3002 REGRESSION_LAB_DEMO_ENABLED=false docker compose -p regression-lab-isolado up -d --build --wait
```

## Fazer backup

Use a raiz do checkout da instalação de origem. Caso ela use `-p`, repita seu nome de projeto em todos os comandos. Em uma atualização, pare `web` e `api` antes da cópia para que o dump inclua todas as gravações da v0.1.0. Mantenha `db` em execução.

```sh
docker compose stop web api
docker compose exec -T db pg_dump -U regressionlab -d regressionlab -Fc -f /tmp/regressionlab.dump
docker compose cp db:/tmp/regressionlab.dump ./regressionlab.dump
```

Escolha um nome novo para cada cópia. Guarde o arquivo fora do volume do banco e fora do repositório. O dump inclui casos, rodadas e resultados. A partir da v0.2.0 também inclui tentativas e chaves de idempotência. [Referência de pg_dump](https://www.postgresql.org/docs/18/app-pgdump.html)

## Restaurar em uma instalação separada

Escolha um nome de projeto novo e confira se ele já tem volumes com `docker volume ls --filter label=com.docker.compose.project=regression-lab-restaurado`. No exemplo, `regression-lab-restaurado` recebe um volume novo. Copie o dump para a raiz do checkout da versão que vai executar a cópia. No terminal usado para restaurar, defina `REGRESSION_LAB_WEB_PORT=3003` e `REGRESSION_LAB_DEMO_ENABLED=false` com a sintaxe da seção de configuração.

```sh
docker compose -p regression-lab-restaurado up -d --wait db
docker compose -p regression-lab-restaurado cp ./regressionlab.dump db:/tmp/regressionlab.dump
docker compose -p regression-lab-restaurado exec -T db pg_restore --list /tmp/regressionlab.dump
docker compose -p regression-lab-restaurado exec -T db pg_restore --exit-on-error --single-transaction --no-owner -U regressionlab -d regressionlab /tmp/regressionlab.dump
docker compose -p regression-lab-restaurado up -d --build --wait
```

Na [cópia restaurada](http://127.0.0.1:3003), compare o total de casos e rodadas com a origem. Abra uma rodada conhecida e compare ID, estado, datas e as observações de cada tentativa. Para um dump da v0.2.0, repita uma abertura concluída com a chave e o corpo originais. Ela deve devolver o mesmo ID e `Location`, com `Idempotency-Replayed: true`. [Referência de pg_restore](https://www.postgresql.org/docs/18/app-pgrestore.html)

## Atualizar da v0.1.0

1. Antes de parar a versão antiga, anote a quantidade de casos e rodadas e escolha uma rodada encerrada com resultado conhecido. Pare as gravações e faça o backup conforme o procedimento acima.
2. Use uma cópia da v0.2.0 para restaurar esse backup em um projeto separado. O Flyway aplica V2 a V4 ao iniciar a API pela primeira vez. Confira o catálogo, as datas, a rodada encerrada e os itens pendentes na cópia restaurada.
3. Em um item já executado, abra **Histórico de tentativas** e confira **Importada da v0.1.0**. O primeiro registro traz o último resultado, a observação e a data gravados na versão anterior. Um item pendente começa com zero tentativas.
4. Depois de validar a cópia, atualize o checkout usado pela instalação de origem. Execute `docker compose up -d --build --wait` com o nome de projeto e as variáveis originais para aplicar as migrações ao volume existente. Repita as verificações e mantenha o dump anterior.

Para voltar à v0.1.0, use seu código da versão anterior e restaure o dump anterior ao upgrade em um novo projeto. Preserve o volume da v0.2.0 para manter o que foi gravado depois da atualização.

## Adaptar um cliente HTTP da v0.1.0

| Operação em `/api/v1` | Cabeçalhos exigidos na v0.2.0 |
| --- | --- |
| `POST /test-cases` e `POST /test-runs` | `Idempotency-Key` com um UUID v4. |
| `PUT /test-cases/{caseId}` e `POST /test-cases/{caseId}/archive` | `If-Match` com o `ETag` recebido no detalhe do caso. |
| `PUT /test-runs/{runId}/items/{itemId}/result` | `Idempotency-Key` e `If-Match` com o `resultEtag` daquele item no detalhe da rodada. |

Copie o marcador de revisão com as aspas recebidas. Se a resposta se perder ou vier `503 WRITE_RETRYABLE`, repita o envio com a mesma chave, dados e revisão. Em `503`, aguarde o intervalo de `Retry-After`. Uma gravação anterior confirmada devolve o estado atual do recurso. Use uma chave nova para uma nova operação. Alterar dados ou revisão de uma chave já confirmada na mesma rota devolve `409 IDEMPOTENCY_KEY_REUSED`.

Em `412 REVISION_CONFLICT`, consulte o recurso novamente, compare com a alteração pretendida e confirme antes de reaplicar. Envie a revisão atual e, ao registrar outra tentativa, uma nova chave. A ausência de `If-Match` retorna `428 PRECONDITION_REQUIRED`. Texto ou URL de defeito inválidos retornam `400 VALIDATION_ERROR` com a indicação em `fieldErrors`. [Contrato OpenAPI](../../specs/openapi.yaml)

### Exercitar abertura, reenvio e reexecução

No PowerShell 7, use uma instância de teste com a demonstração habilitada. Ajuste a porta de `$api` para a instância escolhida.

```powershell
$api = 'http://127.0.0.1:3000/api/v1'
$caseId = (Invoke-RestMethod "$api/test-cases?status=ACTIVE").items[0].id
$opening = @{
    Uri = "$api/test-runs"
    Method = 'POST'
    Headers = @{ 'Idempotency-Key' = [guid]::NewGuid().ToString() }
    ContentType = 'application/json'
    Body = (@{ version = 'v-exemplo-0.2'; caseIds = @($caseId) } | ConvertTo-Json -Compress)
}
$created = Invoke-WebRequest @opening
$replayed = Invoke-WebRequest @opening
$created.StatusCode
$replayed.Headers['Idempotency-Replayed']
$created.Headers['Location'] -join ''
$replayed.Headers['Location'] -join ''
```

As duas respostas devolvem `201` e o mesmo `Location`. O reenvio devolve `Idempotency-Replayed: true`. Use a rodada devolvida para registrar a primeira tentativa e enviar um resultado com a revisão anterior.

```powershell
$run = $created.Content | ConvertFrom-Json
$runUrl = "$api/test-runs/$($run.id)"
$item = $run.items[0]
$itemUrl = "$runUrl/items/$($item.id)"
$failedInput = @{
    status = 'FAILED'
    note = 'O desconto não foi aplicado.'
    defectUrl = 'https://example.com/defeitos/42'
} | ConvertTo-Json -Compress
$result = @{
    Uri = "$itemUrl/result"
    Method = 'PUT'
    ContentType = 'application/json'
    Headers = @{ 'If-Match' = $item.resultEtag; 'Idempotency-Key' = [guid]::NewGuid().ToString() }
    Body = $failedInput
}
Invoke-RestMethod @result | Select-Object -ExpandProperty summary

$result.Body = '{"status":"PASSED"}'
$result.Headers['Idempotency-Key'] = [guid]::NewGuid().ToString()
$conflict = Invoke-RestMethod @result -SkipHttpErrorCheck -StatusCodeVariable conflictStatus
$conflictStatus
$conflict.code
$current = Invoke-RestMethod $runUrl
$current.items[0] | Select-Object status, note, attemptCount
```

O envio com a revisão antiga recebe `412 REVISION_CONFLICT`. Depois de conferir o resultado atual, use o marcador recém-consultado e envie a reexecução.

```powershell
$result.Headers['If-Match'] = $current.items[0].resultEtag
$result.Headers['Idempotency-Key'] = [guid]::NewGuid().ToString()
Invoke-RestMethod @result | Select-Object -ExpandProperty summary
$history = Invoke-RestMethod "$itemUrl/attempts?page=0&size=10"
$history.items | Select-Object number, status, note, recordedAt, defectUrl
```

O resumo mostra uma aprovação. O histórico devolve a aprovação como tentativa 2 e a reprovação como tentativa 1, com a observação e a referência originais.

## Diagnosticar uma falha no Compose

Execute os comandos com o nome do projeto e a porta da instalação em diagnóstico.

```sh
docker compose ps
docker compose logs --tail 80 db
docker compose logs --tail 80 api
docker compose logs --tail 80 web
docker compose exec -T api wget -qO- http://127.0.0.1:8080/actuator/health
docker compose exec -T web nginx -t
```

O endpoint de saúde deve devolver `UP` e o teste do Nginx deve confirmar a configuração. Pela porta web, consulte `GET /api/v1/test-runs?page=0&size=1`. Use o `X-Request-Id` devolvido pela API para localizar a requisição nos logs de `api`. Em um `502` durante a recriação, confira a saúde da API e repita a consulta após sua recuperação. Consulte o procedimento que troca o IP da API e confirma o retorno a `200` pelo mesmo contêiner web no [ensaio de QA](qa/test-plan.md#execução-local).
