# 007 · Validar texto antes da persistência

**Especificação da v0.2.0**

**História.** Como QA, quero receber uma validação de campo quando a entrada textual é inválida para poder corrigi-la e continuar.

## Comportamento

- Aplicar a validação nas gravações de título, passos, resultado esperado, versão da rodada e observação. Rejeitar caracteres de controle `U+0000–U+001F` e `U+007F–U+009F`, com exceção de tabulação, LF e CR. Sequências Unicode malformadas também são rejeitadas.
- Preservar os limites da v0.1.0 em pontos de código recebidos. Depois da validação, aparar a propriedade Unicode `White_Space` nas extremidades e preservar o conteúdo interno. As exceções e rejeições de caracteres valem antes de aparar espaços.
- Campos obrigatórios precisam ter conteúdo depois de aparar. Observação omitida, nula ou em branco equivale a ausência. A regra de observação obrigatória para `FAILED` e `BLOCKED` continua retornando `422 RESULT_NOTE_REQUIRED`.
- Para texto inválido, retornar `400 VALIDATION_ERROR` com `fieldErrors` e o nome do campo, como `steps[0]`. Se o JSON estiver malformado e o campo for indeterminável, o erro aponta para o corpo da solicitação. O problema HTTP e os logs usam mensagens de diagnóstico sem ecoar o conteúdo recebido.
- Uma referência de defeito, se enviada, é uma URL absoluta HTTP ou HTTPS com host, até 500 caracteres, sem espaços nem credenciais. O front envia `null` ou omite o campo quando ele fica vazio.
- Aplicar as novas regras ao receber gravações. A migração e as consultas preservam os textos existentes, incluindo os dados copiados nas rodadas.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-007-01 | Envio um controle proibido em um campo de texto ou uma sequência Unicode inválida. | Recebo `400 VALIDATION_ERROR` com indicação do campo ou do corpo. A operação termina antes de persistir dados. |
| AC-007-02 | Envio campo obrigatório composto por espaços reconhecidos, ou resultado negativo com observação em branco. | O campo obrigatório retorna `400`. A observação obrigatória retorna `422 RESULT_NOTE_REQUIRED`. |
| AC-007-03 | Envio texto no limite com caracteres suplementares, espaços de borda ou quebras e tabulações internas válidas. | O limite considera pontos de código e a aplicação só remove espaços externos. Um ponto adicional recebe `400`. |
| AC-007-04 | Informo uma URL de defeito com formato, esquema, credenciais ou comprimento inválidos. | Recebo `400 VALIDATION_ERROR` com `fieldErrors.field=defectUrl`. O item e suas tentativas são preservados. |
| AC-007-05 | Consulto depois da migração um caso ou cópia histórica com texto que a v0.1.0 persistia. | A API apresenta o valor guardado. As próximas edições aplicam a validação da v0.2. |

[Contrato OpenAPI](../../openapi.yaml) · [Plano de entrega](../../../docs/v0.2/delivery-plan.md#007--validação-de-texto)
