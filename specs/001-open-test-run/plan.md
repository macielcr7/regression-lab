# 001 · Plano técnico de abertura de rodada

**Resultado.** Uma pessoa abre uma rodada pelo React com dois casos de demonstração e consulta a mesma rodada pelo navegador e pela API.

## Fluxo da primeira entrega

1. O navegador consulta `GET /api/v1/test-cases`, exibe os casos ativos e guarda a seleção em ordem.
2. O formulário envia a versão e os `caseIds` para `POST /api/v1/test-runs`.
3. `TestRunController` converte `OpenTestRunRequest` em `OpenTestRunCommand`. `OpenTestRunUseCase` carrega e bloqueia os casos na transação e verifica disponibilidade.
4. `TestRun` inicia com os dados copiados dos casos, um item pendente para cada seleção e uma data de abertura. `JpaTestRunRepository` persiste a operação inteira.
5. O React abre o detalhe indicado pela criação. O QA consegue chegar ao mesmo detalhe novamente pela lista de rodadas.

## Decisões de implementação

| Área | Decisão |
| --- | --- |
| Banco | Uma migração inicial cria o catálogo, as rodadas e seus itens. As entidades JPA e os mapeadores permanecem nos adaptadores. |
| Demo | Duas entradas de checkout ativas na primeira inicialização. Usar os IDs indicados no [plano de testes](../../docs/qa/test-plan.md#dados-de-demonstração). |
| Ordenação | Bloquear os casos em ordem de UUID no banco e construir os itens na ordem enviada pelo usuário. |
| Falhas | `400` para formato, limites ou duplicação. `422` para referências indisponíveis. `404` ao consultar uma rodada desconhecida. |
| UI | `/runs`, `/runs/new` e `/runs/:runId` atendem ao fluxo. Em caso de indisponibilidade, recarregar opções, sinalizar os IDs rejeitados e preservar a versão e os casos válidos. |

## Verificação

- Domínio e aplicação cobrem criação, ordem e cópia dos dados.
- MockMvc e PostgreSQL real verificam respostas, paginação e persistência atômica.
- Playwright cobre a navegação da lista até a criação e a reabertura da rodada de demonstração.

[Especificação](spec.md) · [Tarefas](tasks.md) · [Arquitetura](../../docs/architecture.md) · [Contrato OpenAPI](../openapi.yaml)
