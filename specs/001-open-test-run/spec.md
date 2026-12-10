# 001 · Abrir uma rodada de teste

**História.** Como QA, quero informar a versão que estou testando e selecionar casos ativos do catálogo para acompanhar a execução dessa rodada.

## Comportamento

- A versão é um rótulo obrigatório de até 64 pontos de código Unicode, com conteúdo após remover espaços em branco das extremidades. A mesma versão pode ter várias rodadas, cada uma com seu próprio identificador.
- Uma rodada recebe entre 1 e 50 identificadores de casos distintos. Todos precisam estar ativos no momento da abertura. A ordem dos itens segue a ordem de seleção enviada.
- A abertura salva a rodada e seus itens em uma única operação. Cada item recebe um identificador próprio e uma cópia do título, dos passos e do resultado esperado do caso. O identificador do caso de origem fica disponível para referência.
- A rodada começa `OPEN` e seus itens começam `PENDING`. O detalhe permite consultar os itens e o resumo de resultados.
- As listagens de casos selecionáveis e rodadas são paginadas. Na seleção, os casos marcados continuam selecionados ao trocar de página. A lista de rodadas começa pelas mais recentes.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-001-01 | Dois casos ativos. Abro uma rodada `v1.2.0` com os dois IDs. | Recebo `201 Created` e `Location` do detalhe. A rodada está `OPEN`, os itens aparecem na ordem enviada e o resumo mostra dois pendentes. Outra rodada da mesma versão pode receber um ID próprio. |
| AC-001-02 | Envio uma versão em branco ou longa demais, uma seleção vazia, repetida, acima do limite ou com UUID inválido. | Recebo `400 VALIDATION_ERROR`. A interface indica a validação e mantém os dados do formulário. |
| AC-001-03 | Uma seleção tem ao menos um caso inexistente ou arquivado. Tento abrir a rodada. | Recebo `422 TEST_CASE_UNAVAILABLE` e os IDs indisponíveis. A operação é revertida por inteiro. Na interface, os casos ainda disponíveis e a versão preenchida continuam selecionáveis para nova tentativa. |
| AC-001-04 | Uma rodada foi aberta com um caso que foi posteriormente editado ou arquivado. Consulto seu detalhe. | A rodada exibe a versão do título, dos passos e do resultado esperado usada na abertura. |
| AC-001-05 | Há rodadas em mais de uma página. Abro a listagem, mudo de página e consulto uma rodada existente. | A lista segue a ordenação e a paginação do contrato. O detalhe exibe os itens e o resumo. Um ID válido desconhecido retorna `404 TEST_RUN_NOT_FOUND`. |
| AC-001-06 | Inicio a edição de demonstração e abro a tela de nova rodada. | Posso selecionar os dois casos de exemplo, criar a rodada e reabri-la pela lista após recarregar a página. |

## Contrato e execução

- `GET /api/v1/test-cases` consulta os casos ativos que podem ser selecionados.
- `GET /api/v1/test-runs` lista as rodadas com resumo.
- `POST /api/v1/test-runs` cria a rodada.
- `GET /api/v1/test-runs/{runId}` retorna a rodada e seus itens.

[Contrato OpenAPI](../openapi.yaml) · [Plano técnico da entrega](plan.md) · [Tarefas](tasks.md)
