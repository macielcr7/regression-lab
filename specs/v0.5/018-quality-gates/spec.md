# 018 · Decidir se uma rodada atende à política de qualidade

**Especificação aprovada para a v0.5.0**

**História.** Como QA, quero explicar com evidências por que uma versão foi aprovada ou reprovada, inclusive depois de a equipe mudar os critérios.

## Política e referência

Uma política por instalação, com revisões imutáveis. `GET /api/v1/quality-gate-policy` entrega a revisão atual e `ETag`. `PUT` substitui os quatro parâmetros mediante `If-Match`. O administrador vê o impacto nas próximas rodadas. Conteúdo idêntico com revisão atual mantém a revisão. Uma revisão desatualizada devolve `412`, cabeçalho ausente `428` e valor inválido `400`.

| Campo | Faixa | Inicial | Uso |
| --- | --- | --- | --- |
| `minPassPercent` | Inteiro 1 a 100 | 95 | Percentual mínimo entre os resultados conclusivos. |
| `maxBlocked` | Inteiro 0 a 50 | 0 | Máximo de casos bloqueados. |
| `maxRegressions` | Inteiro 0 a 50 | 0 | Máximo de regressões contra a referência escolhida. |
| `requireBaseline` | Booleano | `false` | Exige referência encerrada para abrir uma rodada. |

Para evitar que uma instalação vazia fique sem conseguir abrir a primeira rodada, publicar `requireBaseline=true` exige ao menos uma rodada encerrada. Na ausência dela, o pedido recebe `409 GATE_BASELINE_UNAVAILABLE` e mantém a revisão vigente.

`POST /api/v1/test-runs` aceita `gateBaselineId` opcional. A abertura fixa o ID da referência e a revisão vigente. Referência exigida ausente ou rodada de referência aberta gera `422`. Um UUID malformado gera `400` e uma referência inexistente gera `404`. A comparação livre da v0.4 continua independente. Inverter o relatório na tela não muda a referência do parecer.

## Avaliação

Usar apenas o último resultado de cada item, manual ou importado. Seja `P` o total aprovado e `F` o total reprovado. Exibir a contagem e o percentual. O cálculo usa inteiros antes do arredondamento visual.

| Regra exposta | Condição para passar |
| --- | --- |
| `PENDING_ITEMS` | Nenhum caso pendente. A tentativa de encerrar com pendências continua devolvendo `409 TEST_RUN_PENDING_ITEMS`. |
| `ACTIVE_IMPORTS` | Nenhuma importação da rodada em `QUEUED`, `PROCESSING` ou `RETRY_SCHEDULED` no instante da decisão. |
| `PASS_RATE` | `P + F > 0` e `100 × P ≥ minPassPercent × (P + F)`. Sem conclusivos, mostrar taxa indisponível e reprovar a regra. |
| `BLOCKED` | Quantidade de bloqueados menor ou igual a `maxBlocked`. |
| `REGRESSIONS` | Com referência, exigir ao menos um par comparável e regressões dentro de `maxRegressions`. Sem referência opcional, marcar `NOT_APPLICABLE`. |

Um par comparável tem o mesmo ID, a mesma cópia do caso e resultados conclusivos nos dois lados. Usar as [regras da v0.4](../../v0.4/015-compare-test-runs/spec.md). Mostrar quantos pares foram comparados e os IDs das regressões. Adicionados, removidos, alterados e inconclusivos aparecem no relatório. A política avalia casos da rodada, sem inferir cobertura de testes externos ausentes ou sem vínculo. Importações terminais rejeitadas, falhas ou com conflitos continuam visíveis para revisão e não substituem os resultados registrados.

## Ciclo e efeito

| Momento | Fase e decisão | Efeito |
| --- | --- | --- |
| Rodada aberta | `PREVIEW / PENDING` | Recalcular as regras na leitura. Identificar a prévia mesmo quando todas as regras passam. |
| Encerramento válido | `FINAL / PASSED` ou `FINAL / FAILED` | Gravar parecer, versão da política, contagens, razões e horário no mesmo commit do fechamento. Qualquer regra reprovada reprova a decisão. |
| Rodada encerrada antes da migração | `LEGACY / NOT_EVALUATED` | Informar que não houve avaliação. Nenhuma aprovação retroativa. |

`POST .../close` preserva o encerramento com resultados negativos. Se o QA encerrar enquanto há importação ativa, a confirmação avisa que a decisão será reprovada. O worker mantém a regra da v0.3 para aplicação tardia. O usuário pode esperar a conclusão antes de encerrar. Repetir o fechamento preserva o horário e a decisão.

`GET /api/v1/test-runs/{runId}/quality-gate` devolve `200` inclusive para reprovação. Consumidores automáticos só prosseguem com `FINAL` e `PASSED`. Falha técnica, parecer ausente e rodada aberta impedem a liberação. Uma nova execução exige outra rodada. Não há substituição manual da decisão.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-018-01 | Encerramento com 19 aprovações de 20 e depois 18 de 20, sem bloqueios ou regressões. | A primeira atinge 95% e passa. A segunda reprova por taxa. |
| AC-018-02 | A mesma taxa de 95% esconde uma recuperação e uma regressão. | Com limite zero, a regra de regressões reprova e identifica o caso correto. |
| AC-018-03 | Há somente bloqueios, ou há 19 aprovados e um bloqueio. | A primeira taxa fica indisponível. A segunda é 100% e o bloqueio reprova a política inicial. |
| AC-018-04 | Tento exigir referência em instalação vazia e depois testo omissão, base aberta e zero pares comparáveis. | A configuração prematura recebe `409`. Ausência opcional é não aplicável. Ausência obrigatória e base aberta recebem `422`. Zero pares com base selecionada reprova a regra. |
| AC-018-05 | Altero a política com duas sessões enquanto uma rodada está aberta. | Uma revisão vence. A outra recebe `412`. A rodada em andamento mantém sua revisão. Uma nova usa a revisão publicada. |
| AC-018-06 | Disputo o fechamento com gravação manual e processamento JUnit. | A decisão reflete a ordem dos commits. Pendência impede fechar. Trabalho ativo no fechamento reprova o parecer. Não há aplicação tardia. |
| AC-018-07 | Forço rollback e repito o fechamento após perda de resposta. | Falha transacional deixa a rodada aberta. O sucesso repetido devolve uma única avaliação com horário original. |
| AC-018-08 | Consulto uma rodada legada e exercito o consumidor automático com prévia, aprovação, reprovação e erro HTTP. | Apenas uma aprovação final permite prosseguir. A legada permanece sem avaliação. |

[Contrato da API](../../openapi.yaml) · [Testes](../../../docs/v0.5/qa/test-plan.md) · [Entrega](../../../docs/v0.5/delivery-plan.md)
