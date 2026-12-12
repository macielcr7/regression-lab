# Guia operacional da v0.3

## Executar a demonstração

Com Git e Docker Compose disponíveis, suba a aplicação a partir da raiz do repositório.

```sh
docker compose up -d --build --wait
```

Abra o Regression Lab pela porta web padrão `3000`. O Compose sobe web, API, worker, PostgreSQL e RabbitMQ. Uma instalação de demonstração nova inclui dois casos de checkout com a classe `CheckoutTest` e os testes `appliesValidCoupon` e `rejectsExpiredCoupon`. [Abrir a demonstração local](http://localhost:3000)

| Configuração | Valor ou efeito |
| --- | --- |
| `REGRESSION_LAB_WEB_PORT` | Porta da interface e da API pelo proxy, em loopback. Padrão `3000`. |
| `REGRESSION_LAB_DEMO_ENABLED` | Cria os casos de demonstração quando habilitada. O Compose usa `true` por padrão. |
| `REGRESSION_LAB_RABBITMQ_PASSWORD` | Senha do usuário `regressionlab` no broker do Compose. API e worker usam o mesmo valor. |
| `REGRESSION_LAB_OUTBOX_POLL_DELAY` | Intervalo de busca da outbox. Padrão `1s`. |
| `REGRESSION_LAB_IMPORT_RECOVERY_DELAY` | Espera do consumidor ao precisar devolver uma entrega após falha de persistência. Padrão `5s`. |

## Importar e conferir

1. Abra uma rodada com **Aplicar cupom válido** e **Recusar cupom expirado**. Em **Importações**, selecione **Importar resultados**.
2. Envie o exemplo de checkout. A tela abre o detalhe da importação. Ao concluir, o relatório mostra dois resultados aplicados, um sem vínculo e um ignorado.
3. Volte à rodada e compare o resumo. Expanda o histórico dos casos e abra a tentativa com origem **Automatizada**.

Para um relatório real, copie os atributos `classname` e `name` do XML para a **Referência da automação** dos casos. Abra uma rodada com essas referências para usar o vínculo automático. O GitHub Actions gera o XML do Playwright no artefato `playwright-junit`. [XML de exemplo](../../specs/v0.3/examples/junit-checkout.xml)

### Exemplo HTTP

Os caminhos abaixo usam o ID de uma rodada aberta. No PowerShell 7, rode a partir da raiz e substitua o ID.

```powershell
$runId = 'ID-DA-RODADA'
$baseUrl = 'http://127.0.0.1:3000'
$headers = @{ 'Idempotency-Key' = [guid]::NewGuid().ToString() }
$form = @{
    file = Get-Item -LiteralPath 'specs/v0.3/examples/junit-checkout.xml'
    buildUrl = 'https://example.com/builds/checkout-42'
}
$path = "$baseUrl/api/v1/test-runs/$runId/imports"
$accepted = Invoke-WebRequest -Uri $path -Method Post -Form $form -Headers $headers
$replayed = Invoke-WebRequest -Uri $path -Method Post -Form $form -Headers $headers
$importPath = $accepted.Headers['Location'] -join ''
$replayed.Headers['Idempotency-Replayed']
Invoke-RestMethod "$baseUrl$importPath"
Invoke-RestMethod "$baseUrl$importPath/entries?disposition=APPLIED"
```

No Linux ou macOS, use o mesmo arquivo e um UUID v4.

```sh
run_id='ID-DA-RODADA'
key=$(uuidgen)
base='http://127.0.0.1:3000'
path="$base/api/v1/test-runs/$run_id/imports"
curl -i -X POST "$path" -H "Idempotency-Key: $key" \
  -F 'file=@specs/v0.3/examples/junit-checkout.xml;type=text/xml' \
  -F 'buildUrl=https://example.com/builds/checkout-42'
```

Repita o comando com a mesma chave, arquivo e link para receber `202`, o mesmo `Location` e `Idempotency-Replayed: true`. Use o caminho devolvido na consulta e acrescente `/entries?disposition=APPLIED` para ver os resultados aplicados. Se mudar o conteúdo ou a URL do build, crie outra chave. Cada arquivo pode ter até 5 MiB. [Contrato OpenAPI](../../specs/openapi.yaml)

## Atualizar da v0.2.0

1. Faça backup do PostgreSQL antes de atualizar. Use uma cópia e outro nome de projeto Compose para validar a atualização.
2. Ao subir a v0.3, o Flyway aplica V5 a V7. Confira catálogo, rodadas encerradas, tentativas anteriores e o replay de uma chave já concluída.
3. Configure a referência de automação no catálogo e abra a rodada que vai receber o relatório. A referência é copiada para os itens quando a rodada abre.
4. Clientes HTTP devem aceitar a origem `IMPORTED` no histórico de tentativas e podem usar o campo `importId` para localizar a importação na rodada.

Use o roteiro da v0.2 para o dump do PostgreSQL e a restauração inicial. [Backup PostgreSQL e atualização](../v0.2/operations-plan.md#fazer-backup)

## Diagnosticar esperas, retries e DLQ

Execute os comandos com o nome do projeto em diagnóstico, se criado com `-p`.

```sh
docker compose ps
docker compose logs --tail 60 api
docker compose logs --tail 60 worker
docker compose exec -T api wget -qO- http://127.0.0.1:8080/actuator/health/readiness
docker compose exec -T api wget -qO- http://127.0.0.1:8080/actuator/health/broker
docker compose exec -T worker wget -qO- http://127.0.0.1:8080/actuator/health/readiness
docker compose exec -T rabbitmq rabbitmqctl list_queues name messages_ready messages_unacknowledged consumers
```

| Estado | Como interpretar |
| --- | --- |
| `QUEUED` | O envio está no PostgreSQL. Confira a disponibilidade do broker e a idade da outbox se continuar aguardando. |
| `PROCESSING` | O worker iniciou a tentativa lógica. Use `importId` e `eventId` nos logs para localizar o consumo e o ACK. |
| `RETRY_SCHEDULED` | O trabalho voltará a ser publicado a partir de `nextRetryAt`. As três esperas são 10 s, 30 s e 2 min. |
| `COMPLETED` | O detalhe tem os totais e o relatório de conciliação. Use a classificação **Conflito** para revisar edições concorrentes. |
| `REJECTED` | O formato, o limite de leitura ou o fechamento da rodada impediu a aplicação. Confira o código mostrado no detalhe. |
| `FAILED` | As quatro tentativas lógicas se esgotaram. A outbox encaminha o evento de falha para `test-run-imports.dlq`. |

A API atende a partir do PostgreSQL durante uma queda do RabbitMQ. Consulte `regressionlab.imports.outbox.pending` e `regressionlab.imports.outbox.oldest.seconds` em `/actuator/metrics` da API para medir a espera. No worker, `regressionlab.imports.logical.retries`, `regressionlab.imports.jobs` e `regressionlab.imports.processing` ajudam a acompanhar estados e duração. Identifique o trabalho pelo `importId`, corrija a causa e faça uma nova importação com chave nova.

## Restauração com RabbitMQ novo

O dump inclui importações, chaves, eventos da outbox e os arquivos ainda ativos. O RabbitMQ usa volume próprio no Compose. Para restaurar em um broker vazio, use a versão v0.3 em outro projeto e restaure primeiro o PostgreSQL, com a API e o worker desse projeto parados. Escolha o nome e o volume antes de executar os comandos.

```sh
docker compose -p regression-lab-restaurado cp ./ops/recover-import-outbox.sql db:/tmp/recover-import-outbox.sql
docker compose -p regression-lab-restaurado exec -T db psql -U regressionlab -d regressionlab -v ON_ERROR_STOP=1 -f /tmp/recover-import-outbox.sql
docker compose -p regression-lab-restaurado up -d --build --wait
```

O script devolve à publicação o evento vigente das importações ativas, com o ID e o horário persistidos. Confira as importações concluídas e os replays restaurados. Para testar a recuperação, use uma cópia que contenha um upload aceito com evento publicado e worker parado.

## Ensaio em QA

Execute `node qa/verify-compose.mjs` na raiz com o projeto Compose e a porta definidos no roteiro de QA. O ensaio troca o IP da API, interrompe o RabbitMQ durante um aceite, recupera o PostgreSQL durante a aplicação e restaura uma importação em espera em outro volume. [Plano e matriz de testes](qa/test-plan.md) · [Arquitetura](architecture.md)
