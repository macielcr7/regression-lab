# 016 · Diagnosticar uma importação de ponta a ponta

**Especificação aprovada para a v0.5.0**

**História.** Como responsável pela operação, quero distinguir atraso da outbox, fila sem consumidor e processamento lento para escolher a intervenção correta sem consultar o XML do usuário.

## Comportamento

- Reaproveitar as métricas de Actuator da API e do worker. Coletar séries no Prometheus e provisionar os painéis **Serviço e banco** e **Importações** no Grafana. Exportar rastros por OTLP para o Tempo no ambiente de diagnóstico.
- A API devolve um `X-Request-Id` gerado pelo serviço. Um upload aceito ganha `importId` estável. Publicação, consumo, reagendamento e conclusão registram, quando aplicáveis, `traceId`, `spanId`, `importId`, `eventId` e `processingAttempt`. Cada entrega tem sua própria duração.
- Uma requisição de replay aponta à mesma importação. Cada evento de retry mantém a correlação causal. Uma redelivery do mesmo evento preserva seu ID e sua tentativa lógica.
- Distinguir a idade de um evento criado da espera após seu horário de liberação. Mostrar a contagem da DLQ no broker separada das importações em `FAILED` no banco.
- Separar tempo de aceite, atraso da publicação, espera após envio, processamento e tempo total até o estado terminal. Identificar estimativas e dados ausentes.
- Limitar dimensões de séries e remover dados sensíveis de logs, rastros e artefatos. Sem telemetria externa, manter logs locais sanitizados e o fluxo transacional.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-016-01 | Envio o JUnit de exemplo com amostragem integral em QA. | Localizo o aceite, o evento, o envio e o consumo pela mesma importação. O relatório termina com duas aplicações. |
| AC-016-02 | Interrompo o broker e repito o upload. | A API mantém prontidão com banco disponível. O atraso vencido aumenta, a retomada drena a outbox e o replay mantém uma importação. |
| AC-016-03 | Pauso o worker, simulo um retry futuro e esgoto outro trabalho. | O painel distingue fila pronta sem consumidor, espera futura e DLQ. Cada alerta tem condição de recuperação. |
| AC-016-04 | Desligo os coletores e restauro um evento V7 sem contexto. | A gravação e o ACK continuam corretos. Um novo rastro pode começar no publicador e o ID de negócio continua consultável. |
| AC-016-05 | Envio dados sintéticos identificáveis em cabeçalhos, XML, busca e observação. | Os marcadores não aparecem na telemetria. Novos IDs não geram séries por usuário, arquivo ou rodada. O proxy público não expõe Actuator. |
| AC-016-06 | Uma confirmação se perde e ocorre redelivery após commit. | Os registros distinguem entrega física de tentativa lógica. O histórico guarda uma única aplicação e os totais de negócio não duplicam. |

[Plano técnico](plan.md) · [Tarefas](tasks.md) · [Operação e alertas](../../../docs/v0.5/operations-plan.md)
