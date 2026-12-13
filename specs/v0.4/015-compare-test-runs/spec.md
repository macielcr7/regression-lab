# 015 · Comparar rodadas de regressão

**Especificação da v0.4.0**

Como QA, quero saber quais casos voltaram a falhar, quais se recuperaram e quais precisam de revisão antes de decidir se uma versão está pronta.

## Identidade e classificação

A referência é a rodada usada como ponto de partida. A atual é a que está em avaliação. Cada uma pode estar aberta ou encerrada. A interface sugere as duas mais recentes por data de abertura e permite trocar ou inverter as rodadas. Os identificadores determinam o par, inclusive quando as versões têm o mesmo nome.

O domínio cruza os itens por `caseId`, respeita a ordem da rodada atual e acrescenta os removidos na ordem da referência. Para cada caso, vale a primeira regra aplicável.

| Condição | Classificação |
| --- | --- |
| Existe apenas na rodada atual | `ADDED` |
| Existe apenas na referência | `REMOVED` |
| Mudou o título, a sequência de passos, o resultado esperado ou a referência de automação | `MODIFIED` |
| Pelo menos um resultado está pendente ou bloqueado | `INCONCLUSIVE` |
| Aprovado → reprovado | `REGRESSION` |
| Reprovado → aprovado | `RECOVERED` |
| Reprovado → reprovado | `STILL_FAILING` |
| Aprovado → aprovado | `STABLE` |

A comparação usa o conteúdo preservado na abertura e o último resultado de cada item. Edições posteriores no catálogo e o arquivamento mantêm o relatório histórico intacto. A lista `changedFields` descreve as diferenças em casos modificados. Cada resultado leva ao item correspondente e permite conferir todas as tentativas.

## Decisões técnicas

- `GET /api/v1/test-runs/{runId}/comparison?baselineId={baselineId}` carrega os dois conjuntos de itens em uma consulta. Com o limite de 50 itens por rodada, a união contém no máximo 100 casos. Um mapa indexado pelo ID evita comparar cada item com a lista inteira.
- O relatório é calculado na leitura. Uma rodada aberta pode mudar depois dessa leitura. **Atualizar** refaz a consulta. A URL guarda os identificadores e o filtro, enquanto a impressão registra os dados exibidos naquele momento.
- A tela inicial usa uma única página para a lista e os indicadores. A tendência considera até 4, 8 ou 12 rodadas e divide aprovações pela soma de aprovações e reprovações. A ausência de resultados conclusivos interrompe a linha. A distribuição conta cada item uma vez, inclusive pendentes e bloqueados.
- A pesquisa `q` aceita até 120 caracteres e busca um trecho literal sem distinguir maiúsculas de minúsculas. O servidor aplica o filtro antes de paginar. Os indicadores das rodadas recentes permanecem independentes da pesquisa.

## Critérios de aceitação

| ID | Cenário | Resultado esperado |
| --- | --- | --- |
| AC-015-01 | Comparo duas rodadas com o mesmo rótulo e casos de títulos repetidos. | O ID determina cada correspondência. Os casos exclusivos aparecem na ordem definida. |
| AC-015-02 | O mesmo caso passa na referência e falha após uma reexecução na atual. | Vejo a regressão e acesso as tentativas. Ao inverter as rodadas, vejo a recuperação. |
| AC-015-03 | O resultado piora após uma mudança nos passos ou na automação. | Vejo o caso alterado e os campos que mudaram. A contagem de regressões permanece inalterada. |
| AC-015-04 | Uma rodada contém apenas pendências e bloqueios. | A taxa permanece indefinida. A distribuição inclui todos os itens. |
| AC-015-05 | Filtro uma mudança e recarrego a página ou volto do histórico. | O relatório mantém o filtro. A impressão mostra o par de rodadas e os casos filtrados. |
| AC-015-06 | Envio o mesmo ID duas vezes ou um ID malformado. Consulto também uma rodada inexistente. | A API responde `400` para entradas inválidas e `404` para uma rodada inexistente. |
| AC-015-07 | Seleciono casos de buscas diferentes. | Posso revisar a ordem e remover uma escolha mesmo quando o filtro esconde o caso. |

[Contrato HTTP](../../openapi.yaml) · [Testes de domínio](../../../backend/src/test/java/dev/regressionlab/testmanagement/domain/entity/testrun/TestRunComparisonTest.java) · [Testes da API](../../../backend/src/test/java/dev/regressionlab/testmanagement/infra/api/RegressionLabApiIT.java) · [Testes de navegador](../../../frontend/e2e/comparison.spec.ts)
