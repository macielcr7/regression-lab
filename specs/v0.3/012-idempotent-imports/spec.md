# 012 · Repetir importações e entregas com segurança

**Especificação da v0.3.0**

**História.** Como QA, quero reenviar um relatório quando perder a confirmação e encontrar a mesma importação, inclusive quando a mensageria repetir uma entrega.

## Comportamento

- O aceite reutiliza a reserva idempotente da v0.2. O escopo é método, caminho canônico da rodada e UUID v4. A impressão SHA-256 inclui os bytes do arquivo e a URL de build validada, com serialização que delimita os campos. O nome de exibição do arquivo permanece o do primeiro aceite.
- Mesma chave e mesmo conteúdo devolvem `202`, mesma `Location`, mesmo ID e o estado atual, com `Idempotency-Replayed: true`. A primeira resposta usa `false`. Após o aceite, a repetição segue esse comportamento inclusive se a importação já terminou ou a rodada foi encerrada.
- Conteúdo ou URL diferentes em uma chave confirmada retornam `409 IDEMPOTENCY_KEY_REUSED`. Uma chave nova representa outra importação e captura novas revisões. Uma reserva revertida libera a chave. A espera expirada retorna `503 WRITE_RETRYABLE` e `Retry-After: 1` conforme a v0.2.
- No consumo, o identificador da importação e a tentativa de processamento determinam a entrega atual. Uma transação sob bloqueio associa a publicação ao estado do trabalho e valida a tentativa antes de gravar resultados. Uma restrição única de importação e item protege as tentativas gravadas. A entrega do broker pode se repetir.
- O worker confirma uma entrega concluída ou superada depois de conferir o estado persistido. Uma cópia da entrega atual pode chegar enquanto o XML é lido. A transação que confirma primeiro o resultado ou a decisão de reagendar determina o estado. As outras verificam a tentativa novamente antes de escrever.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-012-01 | Perco a resposta do aceite e repito a requisição antes ou depois da conclusão, inclusive depois do encerramento. | Recebo mesmo ID, `Location` e estado atual com `Idempotency-Replayed: true`. |
| AC-012-02 | Mudo bytes ou URL em uma chave confirmada. Depois uso uma nova chave com o arquivo original. | A mudança de conteúdo recebe `409`. A nova chave cria outra importação com revisões próprias. |
| AC-012-03 | Envio chave ausente ou inválida, bloqueio uma chave concorrente ou reverto a transação que a reservou. | A API aplica os erros documentados. O reenvio com a mesma chave após rollback pode confirmar a gravação. |
| AC-012-04 | Disparo duas requisições equivalentes em transações independentes. | Existe uma importação, um evento inicial e duas respostas para o mesmo ID, uma marcada como replay. |
| AC-012-05 | O worker cai após o commit e antes do ACK. Depois o broker entrega novamente. | A entrega é confirmada após a consulta ao estado gravado. Contagens, tentativas e relatório permanecem coerentes. |
| AC-012-06 | Duas entregas atuais concorrem para a mesma importação, e uma mensagem de uma tentativa anterior chega depois do reagendamento. | Apenas a decisão vigente é gravada. Cada item aplicável recebe uma tentativa, e a entrega antiga é confirmada sem avançar o contador. |

[Contrato OpenAPI](../../openapi.yaml) · [Arquitetura de consistência](../../../docs/v0.3/architecture.md)
