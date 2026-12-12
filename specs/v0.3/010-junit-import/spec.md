# 010 · Importar resultados JUnit para uma rodada

**Especificação da v0.3.0**

**História.** Como QA, quero importar um relatório da automação para revisar, na mesma rodada, o que já foi executado e o que ainda precisa de atenção.

## Comportamento

- `POST /api/v1/test-runs/{runId}/imports` aceita um único arquivo JUnit XML em `multipart/form-data`, com `Idempotency-Key` e `buildUrl` opcional. O arquivo pode ter até 5 MiB e o corpo multipart até 6 MiB. A URL de build segue a política HTTP(S) usada nas referências de defeito. O nome de exibição usa o nome simples do arquivo, validado e limitado a 255 pontos de código.
- O aceite retorna `202`, `Location` relativa e o estado da importação. A listagem por rodada, o detalhe e as entradas paginadas ficam sob o mesmo caminho. A listagem ordena por data de submissão decrescente e ID como desempate. As entradas seguem a posição no XML e podem ser filtradas pela classificação.
- Um caso pode ter uma `automationRef` com `className` e `testName`, copiada ao abrir a rodada. Cada componente exige conteúdo e aceita até 256 pontos de código recebidos, com validação Unicode e rejeição de caracteres de controle. O vínculo compara os atributos JUnit `classname` e `name` com essa referência de forma exata após aparar extremidades. Editar com `automationRef` omitida preserva o valor existente. Enviar `null` remove o vínculo do caso para as próximas rodadas.
- O leitor aceita raízes `testsuite` ou `testsuites`, lê em fluxo e limita a profundidade a 64 elementos e a quantidade a 2.000 testes. Desabilita DTD e entidades externas. A rejeição usa `JUNIT_XML_INVALID` para XML malformado ou DTD, `JUNIT_REPORT_UNSUPPORTED` para raiz inválida ou ausência de testes e `JUNIT_REPORT_LIMIT` para limites do leitor.
- `failure` e `error` viram `FAILED`. `skipped` vira `SKIPPED`. Um teste com execução e sem esses marcadores vira `PASSED`. Entradas ignoradas têm precedência sobre a associação ao caso. Uma reprovação usa a mensagem de falha normalizada e limitada ou uma observação padrão.
- A classificação usa a primeira regra aplicável, na ordem `SKIPPED`, `INVALID_IDENTITY`, `AMBIGUOUS`, `UNMATCHED`, `CONFLICT` e `APPLIED`. Ambiguidade cobre referências repetidas entre testes elegíveis do arquivo ou entre itens da rodada. Cada linha aplicada registra uma tentativa de origem `IMPORTED` com o ID da importação.
- A importação captura as revisões da rodada no aceite. No processamento, compara cada item sob o mesmo bloqueio usado para gravar resultados e encerrar a rodada. Uma revisão avançada classifica aquele item como conflito. Uma rodada encerrada entre aceite e aplicação encerra a importação como `REJECTED`, com `TEST_RUN_CLOSED`. Um novo envio para rodada encerrada recebe `409`.
- O processo grava relatório de conciliação, tentativas e projeções das entradas aplicáveis na mesma transação. Uma importação `COMPLETED` pode trazer avisos por linha. Cada entrada pertence à importação e cada importação pertence à rodada informada na rota.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-010-01 | Envio o arquivo de exemplo em rodada aberta e consulto a URL devolvida. | `202`, `Location`, identificador estável e estado consultável. Tentar consultar a importação pela rota de outra rodada retorna `404`. |
| AC-010-02 | Envio um multipart sem arquivo, com arquivos múltiplos, URL inválida, formato de requisição incorreto ou acima do limite. | Validação síncrona no campo, `415` para mídia incompatível e `413` no proxy e na API para excesso de tamanho. |
| AC-010-03 | Envio arquivos nas duas formas de raiz aceitas, com teste aprovado, `failure` e `error`. | Entradas conciliadas com os respectivos status, observação válida na falha e origem `IMPORTED` no histórico. |
| AC-010-04 | Envio testes ignorados, sem referência, ambíguos no arquivo ou na rodada e sem vínculo. | Cada entrada recebe a classificação esperada. Os totais e o filtro paginado conferem com os resultados. |
| AC-010-05 | Envio documento malformado, com DTD, sem testes ou acima dos limites do leitor. | A importação termina como `REJECTED` com motivo legível. Nenhum resultado do lote é aplicado. |
| AC-010-06 | Configuro a referência, abro uma rodada, edito ou limpo o vínculo do catálogo e consulto a rodada inicial. | A cópia conserva a referência usada na abertura. Uma atualização da v0.2 sem o campo conserva o valor do catálogo. |
| AC-010-07 | Gravo manualmente um item enquanto o relatório espera. A mesma importação traz outro item com revisão atual. | O item alterado aparece com `CONFLICT`. O outro item recebe tentativa. O resumo reflete os resultados efetivamente gravados. |
| AC-010-08 | Uma rodada fecha antes de o worker obter o bloqueio para aplicar. | A importação é rejeitada por rodada encerrada. Uma rodada já encerrada rejeita um novo aceite com `409`. |

[Contrato OpenAPI](../../openapi.yaml) · [Plano](plan.md) · [Tarefas](tasks.md) · [Arquivo de exemplo](../examples/junit-checkout.xml)
