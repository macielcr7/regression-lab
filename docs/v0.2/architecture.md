# Arquitetura e migração da v0.2

A v0.2 mantém Java, Spring Boot, PostgreSQL, React e o contexto `testmanagement` da [arquitetura do projeto](../architecture.md).

## Responsabilidades

| Camada | Responsabilidade |
| --- | --- |
| Domínio | Manter regras de estado em `TestCase` e `TestRun`. A política de texto é aplicada às novas entradas do domínio. `TestRunAttempt` representa o registro de uma execução. |
| Aplicação | `UpdateTestCaseUseCase` e `ArchiveTestCaseUseCase` recebem a revisão esperada. `RecordTestResultUseCase` coordena uma nova tentativa e o resultado atual. `ListTestRunAttemptsUseCase` consulta o histórico paginado. A porta `IdempotencyStore` guarda o vínculo entre requisição e gravação. |
| Infraestrutura | Os controllers leem os cabeçalhos, transformam os erros em Problem Details e mapeiam as respostas. O adaptador JDBC trata a reserva da chave. Os adaptadores de persistência salvam revisão, projeção atual e tentativas. |
| React | O cliente HTTP envia os cabeçalhos, conserva a chave de um envio que pode ser repetido e exibe o conflito sem apagar o rascunho. O histórico carrega por item e por página. |

## Consistência das operações

1. **Gravação condicional.** O `ETag` de caso é opaco e depende de ID e revisão. O `resultEtag` depende do ID e da revisão da representação do resultado de cada item. O caso de uso verifica a revisão esperada depois de bloquear o registro e validar seu estado. Uma aprovação em um item altera a revisão apenas daquele item. [RFC 9110](https://www.rfc-editor.org/rfc/rfc9110.html#name-if-match) · [RFC 6585](https://www.rfc-editor.org/rfc/rfc6585.html#section-3)
2. **Reserva idempotente.** Após a validação de formato da requisição e dos cabeçalhos, reservar `(método, rota normalizada, chave)` com restrição única. Comparar uma impressão digital do conteúdo canônico, incluindo a revisão original nas gravações de resultado. Uma gravação anterior com a mesma impressão digital retorna a referência original antes de checar o estado atual. O replay monta a resposta com o recurso atual.
3. **Expiração da espera.** A reserva usa o limite de 5 segundos. O adaptador restaura o limite anterior ao concluir a reserva dentro da transação, antes dos bloqueios de domínio. Uma expiração aborta a transação e retorna `503 WRITE_RETRYABLE`. O cliente conserva a chave. Uma chave bem-sucedida acompanha a base local.
4. **Escrita de tentativa.** A ordem é reservar a chave, bloquear a rodada, conferir item, estado e revisão, gravar a tentativa, atualizar a projeção e concluir a reserva. Inserção da tentativa, atualização do item e reserva são confirmadas juntas. Encerramento usa o mesmo bloqueio de rodada.
5. **Consulta.** O detalhe usa a projeção do item. O histórico ordena por número decrescente e usa a chave única de item e número para consultas paginadas. A paginação verifica o vínculo entre rodada e item antes de listar.

Em todas as operações, JSON e cabeçalhos malformados recebem validação de transporte. Para gravações de resultado, a falta de `If-Match` tem precedência sobre a falta de `Idempotency-Key` quando ambos estão ausentes. A mesma chave e impressão digital identificam uma gravação anterior mesmo se a revisão tiver avançado ou a rodada tiver sido encerrada. Uma operação nova valida a existência, o estado e a revisão antes de persistir.

## Modelo de dados

| Alteração | Comportamento |
| --- | --- |
| `test_cases.revision` | Inteiro positivo iniciado em 1, incrementado dentro da transação de edição ou arquivamento quando ocorre mudança. |
| `idempotency_records` | Método, rota normalizada, UUID da chave, impressão digital e referência do recurso que recebeu a gravação. Unicidade por método, rota e chave. A referência se torna visível no mesmo commit da operação. |
| `test_run_attempts` | UUID, item da rodada, número positivo, status, observação, URL de defeito opcional, data e origem. Chave estrangeira para o item e unicidade por item e número. |
| `test_run_items.attempt_count` | Contagem da projeção. É zero em um item pendente e corresponde ao número da última tentativa em um item resolvido. A gravação atualiza a contagem, o resultado, a observação e a data do item. |

A impressão digital usa SHA-256 sobre os campos validados e serializados em ordem estável. Valores equivalentes depois da normalização produzem a mesma impressão digital. A ordem dos casos selecionados é preservada e participa do cálculo. A tabela de chaves guarda a referência e o hash, evitando copiar o conteúdo de casos e observações.

## Atualização do banco

1. V2 adiciona as revisões de casos e inicializa os existentes em 1.
2. V3 cria o armazenamento das chaves de idempotência.
3. V4 adiciona as tentativas e a contagem do item. Para cada item resolvido, insere a tentativa 1 com UUID próprio, status, observação e data já armazenados, origem `MIGRATED` e referência de defeito nula. A contagem começa em zero nos demais itens.
4. As migrações preservam os identificadores, as datas de abertura e encerramento e as cópias históricas. A leitura carrega o texto persistido e as gravações aplicam a política nova aos campos recebidos.
5. A verificação exercita tanto a criação de esquema em banco vazio quanto o avanço de V1 para V4 com dados representativos e uma rodada encerrada. O procedimento de recuperação usa cópia e restauração em um volume separado.

## Resolução do proxy

O Nginx resolve `api:8080` de forma recorrente por meio do DNS interno do Docker e compartilha o upstream entre os processos de trabalho. A configuração usa validade de DNS de 5 segundos e limite de resolução de 2 segundos. O ensaio mede a retomada depois que a API estiver saudável. A repetição de uma gravação fica no cliente, com a chave da primeira solicitação. [Nginx upstream e resolução de nomes](https://nginx.org/en/docs/http/ngx_http_upstream_module.html#resolve) · [Rede no Docker Compose](https://docs.docker.com/compose/how-tos/networking/#updating-containers-on-the-network)

[Contrato OpenAPI](../../specs/openapi.yaml) · [Entrega](delivery-plan.md) · [Testes](qa/test-plan.md)
