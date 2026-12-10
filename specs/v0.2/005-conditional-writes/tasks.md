# 005 · Tarefas de gravação condicional

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-501 | Acrescentar a revisão de caso pela migração V2 e carregar os valores no adaptador JPA. | F-01 | Banco v0.1.0 atualizado com os mesmos casos e revisão inicial 1. |
| T-502 | Integrar leitura, edição e arquivamento ao protocolo `ETag`/`If-Match`. Validar revisão dentro da transação. | T-501 | Integração com catálogo cobre `AC-005-01` a `AC-005-04`. |
| T-503 | Tratar conflito no formulário do catálogo e na confirmação de arquivamento. | T-502 | Playwright comprova preservação do rascunho com duas abas, conforme `AC-005-06`. |

O teste `AC-005-05` é concluído com a escrita de tentativas em T-903. A interface de resultados usa o tratamento de conflito em T-904.

[Plano de entrega](../../../docs/v0.2/delivery-plan.md)
