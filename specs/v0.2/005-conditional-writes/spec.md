# 005 · Proteger edições desatualizadas

**Especificação da v0.2.0**

**História.** Como QA, quero que o sistema identifique uma alteração feita depois que abri o formulário, para preservar o trabalho de quem salvou primeiro.

## Comportamento

- O detalhe de um caso retorna um `ETag` forte. A criação, a edição e o arquivamento retornam o identificador da revisão do caso devolvido. A revisão começa em 1 e avança quando o conteúdo ou o estado do caso muda.
- Editar ou arquivar um caso exige `If-Match` com o `ETag` consultado. Registrar uma tentativa exige `If-Match` com o `resultEtag` do item, recebido no detalhe da rodada. Cada item tem sua própria revisão.
- A API aceita um único identificador forte entre aspas. A ausência do cabeçalho retorna `428 PRECONDITION_REQUIRED`. O formato inválido, incluindo `*`, listas e identificadores fracos, retorna `400 INVALID_PRECONDITION`. Uma revisão desatualizada em um recurso gravável retorna `412 REVISION_CONFLICT`.
- Depois de validar a requisição, localizar o recurso e verificar se ele pode receber a ação, a aplicação compara a revisão sob o bloqueio usado na gravação. Na edição de caso arquivado, a restrição de estado retorna `409 TEST_CASE_ARCHIVED`. Uma nova gravação em rodada fechada retorna `409 TEST_RUN_CLOSED`. Uma repetição comprovada de gravação segue o [contrato de idempotência](../006-idempotent-writes/spec.md).
- Após `412`, a interface preserva o rascunho, oferece uma consulta aos dados atuais e pede confirmação para reaplicar a alteração. A confirmação usa a revisão recém-consultada.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-005-01 | Consulto um caso ativo, edito seu conteúdo com a revisão recebida e consulto o detalhe novamente. | A gravação retorna `200`, com um `ETag` novo, também presente na consulta seguinte. |
| AC-005-02 | Duas edições diferentes partem do mesmo `ETag` e chegam juntas. | Uma retorna `200` e a outra `412 REVISION_CONFLICT`. O conteúdo confirmado é o da primeira gravação. |
| AC-005-03 | Omito `If-Match` em uma das três operações protegidas, ou envio um formato inválido. | A primeira chamada recebe `428 PRECONDITION_REQUIRED` e a segunda recebe `400 INVALID_PRECONDITION`, antes de gravar. |
| AC-005-04 | Tento arquivar a partir de uma revisão antiga, consulto o caso e confirmo com o novo valor. Repito o arquivamento com o `ETag` do caso já arquivado. | Recebo `412`, depois `200` com o caso arquivado. A última chamada preserva a revisão e a data desse arquivamento. Editar o caso arquivado recebe `409`. |
| AC-005-05 | Registro uma tentativa em um item enquanto outro item da rodada está aberto para edição em outra aba. | Só o `resultEtag` do item alterado avança. Um salvamento concorrente com o identificador antigo desse item recebe `412`. O outro item aceita sua revisão atual. |
| AC-005-06 | Recebo `412` pela interface e abro a revisão mais recente. | O rascunho continua disponível. A reaplicação exige confirmação e usa o identificador atual. |

[Contrato OpenAPI](../../openapi.yaml) · [Plano](plan.md) · [Tarefas](tasks.md)
