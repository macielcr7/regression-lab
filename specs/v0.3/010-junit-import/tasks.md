# 010 · Tarefas de importação JUnit

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-1001 | Introduzir `AutomationReference` no catálogo e no item da rodada com V5. | F-01 | Origem copiada ao abrir a rodada, edição condicional e consultas legadas verificadas. |
| T-1002 | Introduzir a importação, entradas da conciliação e vínculo de tentativa com V6. | T-1001 | Consultas e migração V4 → V6 exercitadas com PostgreSQL. |
| T-1003 | Construir o adaptador de JUnit XML e a classificação por referência. | F-02, T-1001 | Fixtures cobrem raízes, resultados, controles, limites e ambiguidades. |
| T-1004 | Acrescentar endpoints, validação multipart e captura de revisões do aceite. | T-1002, T-1101, T-1201 | `202` com `Location`, paginação, vínculo correto e erros no contrato. |
| T-1005 | Aplicar os resultados sob o bloqueio da rodada e gravar o histórico, o relatório e o estado terminal juntos. | T-1002, T-1003, T-1202 | Conflito por item, corrida com fechamento e atomicidade evidenciados. |

[Plano de entrega](../../../docs/v0.3/delivery-plan.md)
