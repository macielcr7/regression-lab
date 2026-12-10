# 003 · Registrar resultados

**História.** Como QA, quero registrar o resultado e as observações de cada item para acompanhar quanto da rodada já foi executado e entender falhas e bloqueios.

## Comportamento

- Uma rodada aberta aceita `PASSED`, `FAILED` ou `BLOCKED` como resultado de um item. `PENDING` representa o estado inicial.
- `FAILED` e `BLOCKED` exigem observação com conteúdo. `PASSED` aceita observação opcional. A observação pode ter até 1.000 caracteres recebidos. Uma observação omitida, nula ou em branco equivale a ausência de anotação.
- Salvar substitui o resultado e a observação do item. A data do resultado acompanha uma mudança efetiva. Repetir o mesmo resultado com a mesma observação normalizada retorna o estado atual e a data registrada.
- A resposta contém o detalhe atualizado. O resumo retornado pelo servidor apresenta `total`, `pending`, `passed`, `failed` e `blocked`. A interface mostra o progresso como itens resolvidos sobre o total.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-003-01 | Um item está pendente em uma rodada aberta. Registro um resultado válido. | Recebo `200` com o item atualizado, a data do resultado e os totais correspondentes. |
| AC-003-02 | Envio `FAILED` ou `BLOCKED` com observação omitida, nula ou em branco. | Recebo `422 RESULT_NOTE_REQUIRED`. O item mantém o estado anterior e a interface aponta a observação. |
| AC-003-03 | Envio `PENDING`, outro valor de status inválido ou uma observação acima de 1.000 caracteres. | Recebo `400 VALIDATION_ERROR`. |
| AC-003-04 | Corrijo um resultado de uma rodada aberta e repito a solicitação de correção. | A primeira gravação substitui o resultado e ajusta o resumo. A repetição preserva a data da correção. |
| AC-003-05 | O ID do item pertence a outra rodada ou é desconhecido. Também tento consultar um ID de rodada desconhecido pela rota de gravação. | A gravação retorna `404 TEST_RUN_ITEM_NOT_FOUND` para o item ou `404 TEST_RUN_NOT_FOUND` para a rodada. |
| AC-003-06 | Tento gravar um resultado em um item de uma rodada encerrada. | Recebo `409 TEST_RUN_CLOSED`. A UI apresenta o histórico em modo de consulta. |

## Contrato e execução

- `PUT /api/v1/test-runs/{runId}/items/{itemId}/result` grava o resultado.
- [Contrato OpenAPI](../openapi.yaml) · [Tarefas da entrega](../../docs/delivery-plan.md#003--registrar-resultados)
