# 009 · Preservar o histórico de tentativas

**Especificação da v0.2.0**

**História.** Como QA, quero consultar cada execução de um item, para entender a falha original e verificar o resultado da reexecução.

## Comportamento

- Um item novo começa `PENDING` e tem zero tentativas. Cada gravação intencional de resultado em uma rodada aberta acrescenta uma tentativa numerada por item. A tentativa guarda resultado, observação, data e referência opcional de defeito. Alterar um resultado exige uma nova tentativa.
- O resultado exibido no detalhe e os totais da rodada vêm da tentativa mais recente de cada item. `FAILED` e `BLOCKED` continuam exigindo observação. Tentativas antigas ficam disponíveis para consulta.
- Salvar usa `PUT /api/v1/test-runs/{runId}/items/{itemId}/result` com `If-Match` e `Idempotency-Key`. Uma nova execução pode registrar o mesmo status e a mesma observação de uma execução anterior. A repetição do mesmo envio com a mesma chave recupera a gravação anterior por meio do estado atual.
- O detalhe contém `attemptCount` e o `resultEtag` de cada item. `GET /api/v1/test-runs/{runId}/items/{itemId}/attempts` lista as tentativas em ordem decrescente de número, com a paginação já usada pela API.
- A interface oferece **Registrar resultado** para itens pendentes, **Registrar nova tentativa** para itens executados de rodadas abertas e **Histórico de tentativas** para consulta. No histórico, cada tentativa mostra resultado, número, horário, observação e a referência de defeito quando disponível.
- A migração transforma o último resultado de cada item resolvido da v0.1.0 em uma tentativa de origem `MIGRATED`, com os dados e a data registrados na versão anterior e `defectUrl: null`. Itens pendentes migram com zero tentativas. Tentativas gravadas na v0.2 têm origem `RECORDED`.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-009-01 | Abro uma rodada nova e consulto as tentativas de um item pendente. | O detalhe mostra `PENDING`, `attemptCount: 0` e `resultEtag`. O histórico retorna `200` com lista vazia. |
| AC-009-02 | Registro uma reprovação com observação e link de defeito, depois registro uma aprovação. | A lista mostra tentativa 2 aprovada e tentativa 1 reprovada, com os dados da primeira preservados. O resumo conta um item aprovado. |
| AC-009-03 | Registro duas execuções intencionais com os mesmos valores e chaves distintas e repito o último envio. | O histórico guarda duas tentativas em ordem e o reenvio mantém duas. |
| AC-009-04 | Encerro a rodada e tento gravar uma nova execução. Também consulto o histórico e repito uma gravação cujo sucesso já foi confirmado. | A nova execução recebe `409 TEST_RUN_CLOSED`. A consulta continua disponível e o reenvio confirmado segue `AC-006-05`. |
| AC-009-05 | Consulto um item de outra rodada e depois consulto páginas do histórico de um item válido. | O item da outra rodada recebe `404 TEST_RUN_ITEM_NOT_FOUND`. A paginação do item válido conserva a ordenação decrescente e o total de tentativas. |
| AC-009-06 | Atualizo um banco da v0.1.0 com itens pendentes e resultados em rodadas abertas e encerradas. | Cada resultado anterior surge como tentativa 1 de origem `MIGRATED`. Observação, data, resumo da rodada e cópia do caso continuam disponíveis. Itens pendentes ficam com a lista vazia. |

[Contrato OpenAPI](../../openapi.yaml) · [Plano de entrega](../../../docs/v0.2/delivery-plan.md#009--histórico-de-tentativas)
