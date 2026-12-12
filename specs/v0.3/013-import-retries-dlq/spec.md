# 013 · Reprocessar falhas transitórias e encaminhar falhas finais

**Especificação da v0.3.0**

**História.** Como operador, quero identificar o motivo da espera e da falha final, para recuperar o processamento e orientar o testador.

## Comportamento

- O contador registra uma tentativa lógica por execução iniciada. A primeira vale 1. Uma falha transitória persistida autoriza até três novas tentativas, após 10 segundos, 30 segundos e 2 minutos. O atraso fica no `availableAt` do novo evento de outbox, com horário consultável em `nextRetryAt`. O estado passa a `RETRY_SCHEDULED`.
- Um timeout transitório de bloqueio ao aplicar resultados é elegível a retry. Depois de reverter a transação que falhou, o worker confirma em outra transação a decisão de reagendar ou encerrar e o evento correspondente. O ACK ocorre depois desse commit. Duplicatas usam a numeração do evento para conferir se a decisão ainda está vigente.
- Falhas de publicação usam o intervalo do publicador e deixam o contador de processamento como estava. Se o worker perder acesso ao PostgreSQL antes de persistir sua decisão, conserva a entrega sem ACK e recupera o consumidor com intervalo de reconexão. Quando o banco volta, a mesma tentativa lógica pode ser retomada.
- Rejeições de domínio e formato encerram a importação como `REJECTED`. Na quarta tentativa lógica com falha transitória confirmada, a importação passa a `FAILED` e a outbox publica um evento de falha para a DLQ, a fila de falhas. O evento leva identificadores, número da tentativa e código do erro. O contador e o erro final também aparecem na API.
- Envelopes inválidos no broker são rejeitados pelo consumidor e encaminhados pela política de dead-letter da fila de processamento. Falhas terminais conhecidas da aplicação usam a outbox e confirmação de publicação. O guia orienta usar o identificador do trabalho para investigar a causa e, depois da correção, enviar uma nova importação mediante uma nova chave.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-013-01 | Induzo falhas transitórias, avanço o relógio e restabeleço o processador. | As tentativas só iniciam no horário agendado. Reiniciar o worker durante a espera preserva o agendamento. A recuperação termina em `COMPLETED`. |
| AC-013-02 | O RabbitMQ fica indisponível enquanto um evento inicial ou reagendado espera publicação. | A outbox retoma a publicação quando o broker volta. O contador só avança quando o worker inicia a tentativa correspondente. |
| AC-013-03 | Envio um documento rejeitado ou fecho a rodada antes da aplicação. | `REJECTED` com motivo específico. O contador termina na tentativa vigente e a fila de falhas da aplicação permanece vazia. |
| AC-013-04 | Faço as quatro tentativas lógicas falharem e interrompo a publicação da notificação durante a falha final. | `FAILED` com erro e contador 4. A outbox retém a notificação até a confirmação na DLQ. |
| AC-013-05 | Uma mensagem com versão de envelope inválida chega à fila de processamento. | A entrega é rejeitada e vai para a DLQ pela política de dead-letter. O estado de outras importações permanece íntegro. |
| AC-013-06 | Derrubo o PostgreSQL durante a execução e restabeleço a conexão. | O worker retoma a mesma tentativa lógica a partir do estado persistido. A entrega anterior só é confirmada depois de uma decisão durável. |

[Plano de entrega](../../../docs/v0.3/delivery-plan.md) · [Dead Letter Exchanges do RabbitMQ](https://www.rabbitmq.com/docs/dlx)
