# 002 · Manter o catálogo de casos

**História.** Como QA, quero cadastrar, editar e arquivar casos para manter o catálogo de regressão utilizável nas próximas versões.

## Comportamento

- Um caso recebe título de 1 a 120 caracteres, de 1 a 20 passos em ordem de execução e resultado esperado de 1 a 1.000 caracteres. Cada passo tem de 1 a 500 caracteres.
- Os limites textuais consideram o comprimento recebido em pontos de código Unicode. O texto precisa ter conteúdo após remover espaços em branco das extremidades. O conteúdo armazenado conserva os espaços internos e a ordem dos passos. Títulos iguais são permitidos.
- Um caso nasce `ACTIVE`. A edição de um caso ativo substitui o conteúdo completo e preserva o identificador e a data de criação.
- O arquivamento muda o estado para `ARCHIVED`. A listagem de arquivados e o detalhe permitem consultar o caso. Rodadas abertas depois do arquivamento exigem casos ativos.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-002-01 | Preencho um caso válido e salvo. | Recebo `201 Created` e `Location`. O caso fica ativo no catálogo e disponível na seleção de uma nova rodada. |
| AC-002-02 | Envio um título, passo ou resultado esperado em branco ou acima do limite, ou uma lista de passos vazia ou longa demais. | Recebo `400 VALIDATION_ERROR` com o campo afetado e consigo corrigir o formulário. |
| AC-002-03 | Um caso ativo foi usado em uma rodada. Edito seu conteúdo e depois abro uma segunda rodada com ele. | A edição retorna `200` e mantém o ID. A primeira rodada apresenta os dados originais e a segunda apresenta a edição. |
| AC-002-04 | Arquivo um caso ativo e repito a mesma ação via API. | As duas chamadas retornam `200`, caso `ARCHIVED` e a mesma data da transição. O caso sai da seleção de novas rodadas e continua disponível no filtro de arquivados. |
| AC-002-05 | Tento editar um caso arquivado. | Recebo `409 TEST_CASE_ARCHIVED`. O detalhe do catálogo mostra o caso em modo de consulta. |
| AC-002-06 | Consulto a listagem com casos ativos e arquivados. | A listagem padrão traz ativos. O filtro `ARCHIVED` traz arquivados. As duas consultas seguem a mesma regra de paginação. |
| AC-002-07 | Consulto, edito ou arquivo um caso com UUID válido desconhecido. | Recebo `404 TEST_CASE_NOT_FOUND`. |

## Contrato e execução

- `GET /api/v1/test-cases` lista os casos. O parâmetro `status` aceita `ACTIVE` ou `ARCHIVED`.
- `POST /api/v1/test-cases` cria um caso.
- `GET /api/v1/test-cases/{caseId}` retorna seu detalhe.
- `PUT /api/v1/test-cases/{caseId}` substitui o conteúdo de um caso ativo.
- `POST /api/v1/test-cases/{caseId}/archive` arquiva o caso.

[Contrato OpenAPI](../openapi.yaml) · [Tarefas da entrega](../../docs/delivery-plan.md#002--manter-o-catálogo)
