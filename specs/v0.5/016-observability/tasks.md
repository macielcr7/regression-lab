# 016 · Tarefas de observabilidade

**Desenvolvimento autorizado.** Os identificadores fazem parte do [plano de entrega](../../../docs/v0.5/delivery-plan.md).

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-1601 | Inventariar métricas, definir rótulos limitados e redigir a lista de campos permitidos nos eventos da API e do worker. | F-01 | Amostras sanitizadas, teste de cardinalidade e custo da coleta de referência. |
| T-1602 | Preparar V8 e a propagação do contexto na outbox e nos cabeçalhos AMQP. | T-1601 | Evento V7, retry e redelivery rastreáveis com o mesmo contrato de negócio. |
| T-1603 | Separar temporizadores de aceite, envio, consumo e conclusão, com medição do atraso vencido. | T-1602 | Atraso crescente no incidente e espera futura fora do alarme. |
| T-1604 | Preparar composição opcional de métricas e rastros, painéis provisionados e alertas locais. | T-1603, F-02 | Instalação limpa reproduz painéis. A aplicação básica funciona sem coletores. |
| T-1605 | Exercitar falhas de entrega, perda de telemetria, sanitização e recuperação. | T-1604 | Evidências dos critérios AC-016-01 a AC-016-06 e roteiro de diagnóstico reproduzível. |
