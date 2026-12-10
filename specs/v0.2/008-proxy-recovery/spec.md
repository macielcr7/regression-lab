# 008 · Recuperar o acesso à API após recriação

**Especificação da v0.2.0**

**História.** Como QA, quero continuar usando a interface depois que o serviço da API for recriado para poder seguir com a execução da rodada.

## Comportamento

- O Nginx acompanha a resolução de `api` pelo DNS interno do Docker. O proxy mantém os caminhos sob `/api/`, parâmetros de consulta e cabeçalhos usados pela aplicação.
- Quando a API volta a ficar saudável com outro IP interno, a camada web volta a encaminhar consultas em até 20 segundos, mantendo o mesmo contêiner web. A retomada é medida pela primeira resposta `200` de uma consulta com dados válidos.
- Durante indisponibilidade, a interface apresenta uma falha recuperável e conserva os dados de um formulário. Na repetição manual de uma gravação, usa a mesma chave da tentativa de envio, conforme a [especificação de idempotência](../006-idempotent-writes/spec.md).
- O guia operacional descreve como diferenciar indisponibilidade da API, falha de conexão do banco e falha do proxy, a partir da saúde de cada serviço e dos logs.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-008-01 | Recrio apenas a API em um projeto Compose de teste e confirmo que ela recebeu outro IP interno. | Após a API ficar saudável, a consulta pelo proxy volta a `200` em até 20 segundos e o ID do contêiner web permanece igual. |
| AC-008-02 | Consulto uma rodada depois da recuperação e aplico paginação e filtro pelo proxy. | A resposta preserva o recurso gravado, a rota, os parâmetros e o cabeçalho de correlação da API. |
| AC-008-03 | Recebo erro transitório no formulário de uma gravação e reenvio depois da recuperação. | O formulário conserva os dados e a chave. A operação resulta em uma única gravação. |
| AC-008-04 | Sigo o diagnóstico documentado em uma instância de teste indisponível e depois saudável. | Consigo localizar o componente afetado e confirmar a recuperação usando os comandos do guia. |

[Plano de entrega](../../../docs/v0.2/delivery-plan.md#008--recuperação-do-proxy) · [Plano de documentação operacional](../../../docs/v0.2/operations-plan.md)
