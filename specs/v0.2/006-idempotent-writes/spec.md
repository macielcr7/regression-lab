# 006 · Reenviar gravações sem duplicar dados

**Especificação da v0.2.0**

**História.** Como QA, quero poder reenviar uma operação quando perco a resposta, para recuperar a gravação que já aconteceu.

## Comportamento

- Criar caso, abrir rodada e gravar resultado exigem `Idempotency-Key` no formato UUID v4. O servidor aplica a chave ao método e à rota concreta já normalizada, incluindo os identificadores da rodada e do item, quando presentes.
- O servidor usa uma impressão digital do conteúdo validado e normalizado. A ordem de `caseIds` faz parte dessa identidade. Para gravação de resultado, o `If-Match` original também entra no cálculo.
- Se uma operação já confirmou a gravação, repetir chave e conteúdo devolve `201` na criação ou `200` no registro de resultado. A resposta tem `Idempotency-Replayed: true`. Criações devolvem o ID original e o mesmo `Location`. A representação devolvida é o estado atual do recurso. Uma primeira gravação tem `Idempotency-Replayed: false`.
- A mesma chave com conteúdo diferente no mesmo escopo retorna `409 IDEMPOTENCY_KEY_REUSED`. Aberturas intencionais de outra rodada e novas tentativas usam uma nova chave, ainda que o conteúdo coincida.
- A reserva da chave, a gravação e a referência ao recurso ficam na mesma transação. Uma falha que reverte a gravação libera a chave. Duas operações iguais em paralelo produzem uma única gravação. Se o limite de espera de 5 segundos expirar, a API retorna `503 WRITE_RETRYABLE` com `Retry-After: 1`. O cliente repete a mesma solicitação com a chave original.
- Uma repetição comprovada de uma gravação de resultado é identificada antes da checagem da revisão ou do encerramento. Repetir o resultado que já foi gravado pode retornar a rodada encerrada em modo de consulta.
- A interface conserva a chave enquanto o usuário repete o mesmo envio no formulário. Mudar os dados, reaplicar com uma nova revisão ou iniciar outra execução gera uma nova chave. A chave permanece associada ao registro na base local.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-006-01 | Abro uma rodada ou cadastro um caso, perco a resposta e repito o envio com a mesma chave. | As duas chamadas retornam `201`, o mesmo ID e o mesmo `Location`. O reenvio tem `Idempotency-Replayed: true`. |
| AC-006-02 | Reutilizo a chave de uma criação confirmada com outro conteúdo na mesma rota. | Recebo `409 IDEMPOTENCY_KEY_REUSED`. O registro original permanece como estava. |
| AC-006-03 | Envio duas criações iguais simultaneamente com a mesma chave. | A base contém uma única criação. O segundo resultado aprovado referencia o mesmo recurso. |
| AC-006-04 | Provoco falha na transação entre a reserva e a confirmação, depois reenvio com a mesma chave. | A falha deixa a base sem registro parcial. A nova chamada pode confirmar a gravação. |
| AC-006-05 | Gravo uma tentativa e repito a chave, o conteúdo e o `If-Match` originais depois de uma nova tentativa ou do encerramento. | Recebo `200` com a rodada atual e `Idempotency-Replayed: true`. A lista de tentativas mantém sua contagem. |
| AC-006-06 | Omito a chave, envio formato inválido ou repito uma chave com apenas diferenças de espaços externos normalizáveis. | A ausência recebe `400 IDEMPOTENCY_KEY_REQUIRED`, o formato inválido recebe `400 INVALID_IDEMPOTENCY_KEY` e a diferença que normaliza para o mesmo conteúdo é tratada como reenvio. |
| AC-006-07 | A reserva concorrente excede o tempo de espera. | A chamada recebe `503 WRITE_RETRYABLE` e `Retry-After: 1`. Repetir a mesma operação recupera a gravação confirmada ou executa a primeira gravação válida. |

[Contrato OpenAPI](../../openapi.yaml) · [Plano de entrega](../../../docs/v0.2/delivery-plan.md#006--gravações-idempotentes)
