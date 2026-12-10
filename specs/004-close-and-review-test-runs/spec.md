# 004 · Encerrar rodadas e consultar o histórico

**História.** Como QA, quero encerrar uma rodada depois de executar todos os itens e consultar o registro da execução em outro momento.

## Comportamento

- Uma rodada pode ser encerrada quando cada item estiver `PASSED`, `FAILED` ou `BLOCKED`. O encerramento registra a data e muda o estado para `CLOSED`.
- A rodada encerrada oferece consulta aos itens, observações, resumo e datas. O filtro de encerradas da lista funciona como entrada para o histórico.
- Gravar um resultado e encerrar a mesma rodada são operações serializadas. Cada uma avalia as regras a partir do último estado confirmado.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-004-01 | Uma rodada possui ao menos um item pendente. Solicito o encerramento. | Recebo `409 TEST_RUN_PENDING_ITEMS`. A rodada segue aberta e a interface mostra o total de pendências. |
| AC-004-02 | Todos os itens têm resultado, incluindo pelo menos um bloqueado com observação. Encerro a rodada. | Recebo `200`. A rodada passa para `CLOSED`, ganha uma data de encerramento e o resumo apresenta zero pendentes. |
| AC-004-03 | Repito o encerramento de uma rodada já encerrada. | Recebo `200` com a data de encerramento original e os mesmos resultados. |
| AC-004-04 | Consulto o filtro de encerradas e reabro o detalhe pelo histórico após recarregar a página. | Vejo os dados salvos, as observações e o conteúdo copiado na abertura em modo de consulta. O filtro de abertas lista somente rodadas abertas. |
| AC-004-05 | O encerramento e uma gravação de resultado ocorrem em paralelo na mesma rodada. | Se a rodada fechar primeiro, a gravação recebe `409 TEST_RUN_CLOSED`. Se a gravação confirmar primeiro, o encerramento avalia o estado resultante. Se o encerramento verificar um item ainda pendente, retorna `409 TEST_RUN_PENDING_ITEMS`. |

## Contrato e execução

- `POST /api/v1/test-runs/{runId}/close` encerra e retorna o detalhe.
- `GET /api/v1/test-runs?status=CLOSED` lista rodadas encerradas.
- `GET /api/v1/test-runs/{runId}` consulta o registro completo.

[Contrato OpenAPI](../openapi.yaml) · [Tarefas da entrega](../../docs/delivery-plan.md#004--encerrar-e-consultar-o-histórico)
