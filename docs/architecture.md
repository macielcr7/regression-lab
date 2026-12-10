# Arquitetura do Regression Lab

## Base técnica

| Parte | Tecnologia |
| --- | --- |
| Backend | Java 21, Spring Boot 4.2.x, Maven Wrapper, Spring MVC, Bean Validation, Spring Data JPA, Spring JDBC e Actuator. |
| Banco | PostgreSQL 18 e migrações versionadas com Flyway. A aplicação valida o esquema mapeado pelo JPA na inicialização. |
| Frontend | React, TypeScript, Vite, Node.js 24 LTS e npm com lockfile. |
| Verificação | JUnit, ArchUnit, MockMvc, Testcontainers com PostgreSQL, Vitest, Testing Library e Playwright. |
| Distribuição | Docker Compose, GitHub Actions e contrato OpenAPI 3.1 versionado. |

O Maven Wrapper, o lockfile do npm e a configuração do Compose definem a base de execução. As migrações, o Compose e o Testcontainers usam a mesma versão principal do PostgreSQL.

- Java 21 é compatível com a linha Spring Boot usada no projeto. [Requisitos do Spring Boot](https://docs.spring.io/spring-boot/system-requirements.html)
- Node.js 24 combina suporte LTS com o ambiente de desenvolvimento Vite. [Ciclo do Node.js](https://nodejs.org/en/about/previous-releases) · [Requisitos do Vite](https://vite.dev/guide/)
- PostgreSQL 18 pertence a uma linha com suporte. [Política de versões do PostgreSQL](https://www.postgresql.org/support/versioning/)

## Pacotes e responsabilidades

O monorepo reúne o frontend e o backend. O backend tem um contexto, `testmanagement`, com pacotes organizados por camada e agregado. Cada classe ou record público tem um arquivo homônimo em `PascalCase`. Os pacotes usam minúsculas. Métodos e variáveis usam `camelCase`.

```text
backend/src/main/java/dev/regressionlab/
  RegressionLabApplication.java
  config/
    TestManagementConfiguration.java
  testmanagement/
    domain/
      entity/testcase/TestCase.java
      entity/testrun/TestRun.java
      entity/testrun/TestRunItem.java
      entity/testrun/TestRunAttempt.java
      repository/testcase/TestCaseRepository.java
      repository/testrun/TestRunRepository.java
    application/
      port/IdempotencyStore.java
      port/TransactionRunner.java
      query/TestCaseQueries.java
      query/TestRunQueries.java
      usecase/testrun/OpenTestRunUseCase.java
      usecase/testrun/RecordTestResultUseCase.java
    infra/
      api/controller/testrun/TestRunController.java
      api/controller/testrun/OpenTestRunRequest.java
      api/controller/testrun/TestRunResponse.java
      repository/idempotency/jdbc/JdbcIdempotencyStore.java
      repository/testcase/jpa/JpaTestCaseRepository.java
      repository/testrun/jdbc/JdbcTestRunAttemptRepository.java
      repository/testrun/jpa/JpaTestRunRepository.java
      repository/testrun/jpa/TestRunJpaEntity.java
      transaction/SpringTransactionRunner.java
backend/src/test/java/dev/regressionlab/
backend/src/main/resources/db/migration/
frontend/src/
  app/
  features/
    test-cases/
    test-runs/
  shared/
frontend/e2e/
specs/
compose.yaml
```

```mermaid
flowchart LR
  Web["React"] -->|HTTP| Infra["Infraestrutura · MVC, JPA, JDBC e transações"]
  Infra --> App["Aplicação · casos de uso e portas"]
  App --> Domain["Domínio · regras e agregados"]
  Infra -->|implementa os contratos| Domain
  Config["Bootstrap e configuração Spring"] --> App
  Config --> Infra
```

- **Domínio.** Java puro. `TestCase` encapsula conteúdo e arquivamento. `TestRun` controla os itens, resultados e encerramento. `TestRunItem` pertence à rodada e `TestRunAttempt` guarda o resultado de uma tentativa.
- **Aplicação.** Um caso de uso por classe, com método `execute` e dependências pelo construtor. Casos de uso carregam dados, organizam a transação e invocam métodos do agregado. Contratos de escrita usam os repositórios do domínio. Consultas paginadas usam as portas de leitura da aplicação.
- **Infraestrutura.** Spring MVC converte requests em entradas de casos de uso e mapeia erros para HTTP. Os adaptadores JPA mapeiam casos e rodadas. Os adaptadores JDBC persistem tentativas e reservas idempotentes. A composição em `config` instancia casos de uso e conecta as portas às implementações.
- **Modelos.** `TestRun.java` é a entidade, `OpenTestRunCommand.java` é a entrada do caso de uso, `OpenTestRunRequest.java` e `TestRunResponse.java` são DTOs HTTP e `TestRunJpaEntity.java` é o mapeamento de banco. Classes de teste espelham os pacotes de produção, como `TestRunTest.java` e `RegressionLabApiIT.java`.
- **Fronteiras.** ArchUnit verifica a direção das dependências, a independência de Spring e JPA no núcleo e o alcance dos adaptadores. Os testes de regras e de orquestração rodam em Java sem subir o Spring.

Essa divisão aplica responsabilidade única aos casos de uso, segregação entre persistência e projeções de leitura e inversão de dependência nos pontos que acessam infraestrutura. Novos adaptadores preservam os contratos das camadas internas. Cada implementação de repositório segue a mesma semântica de consulta e gravação.

## Persistência e consistência

| Tabela | Dados e restrições principais |
| --- | --- |
| `test_cases` | UUID, título, passos ordenados em JSONB, resultado esperado, estado, revisão e datas de criação e atualização. |
| `test_runs` | UUID, versão, estado, data de abertura e data de encerramento opcional. A versão pode se repetir. |
| `test_run_items` | UUID do item, FKs da rodada e do caso de origem, posição, cópia do caso, status, observação, data e contagem de tentativas. |
| `test_run_attempts` | UUID, item, número da tentativa, resultado, observação, data, referência de defeito e origem. |
| `idempotency_records` | Chave única por método e rota, impressão digital da requisição e ID do recurso confirmado. |

- Guardar UUID como `uuid` e datas como `timestamptz`. A API expõe timestamps ISO 8601 em UTC. Os casos de uso recebem um `Clock` para que os testes controlem os horários.
- Garantir no banco chaves estrangeiras, unicidade da posição e do caso de origem na mesma rodada e consistência entre os estados `OPEN`/`CLOSED` e a data de encerramento. Indexar os acessos por rodada e as listagens por estado e data.
- A **abertura** bloqueia os casos selecionados em ordem crescente de UUID, verifica se todos estão ativos e copia os dados para os itens. Edição e arquivamento usam o mesmo bloqueio por caso. A rodada e os itens são confirmados juntos.
- O **registro de resultado** e o **encerramento** bloqueiam a linha da rodada antes de ler seus itens. O registro confirma tentativa, projeção do item e reserva idempotente na mesma transação. A porta `TransactionRunner` usa `TransactionTemplate` no adaptador Spring para delimitar as operações de escrita. [Consistência e migrações](v0.2/architecture.md)
- Carregar o detalhe com rodada e itens no mesmo snapshot de leitura. Na lista, a consulta retorna os totais por status por rodada, preservando a paginação dos resultados. Os totais são derivados dos itens em ambas as rotas.

## HTTP e frontend

- A API usa `/api/v1`. Criações retornam `201` com `Location` relativa. Erros retornam `application/problem+json` com código estável. A UI associa os códigos a mensagens em português e indica uma alternativa para tentar novamente quando uma consulta falhar. [Contrato OpenAPI](../specs/openapi.yaml) · [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457)
- A paginação usa `page=0` e `size=20` como valores iniciais, com até 50 itens por página. Ordenar casos por `createdAt DESC, id DESC` e rodadas por `openedAt DESC, id DESC`. Páginas além do total retornam uma lista vazia.
- O React organiza páginas, componentes, formulários e chamadas HTTP dentro das features. Exemplos de nomes incluem `TestRunPage.tsx`, `RecordTestResultForm.tsx` e `testRunsApi.ts`. Um cliente HTTP compartilhado trata respostas e erros. A seleção da rodada é estado local do formulário. A interface exibe as datas no formato local do navegador.
- Durante uma gravação, a interface mantém os dados do formulário e bloqueia cliques repetidos. Quando perde a resposta de uma criação ou de um resultado, conserva a chave para reenviar os mesmos dados. Em um conflito de revisão, oferece a consulta ao conteúdo atual e a reaplicação explícita.
- Em desenvolvimento, Vite encaminha `/api` ao Spring Boot local. No Compose, o Nginx serve a SPA, resolve o endereço da API no DNS do Docker e encaminha `/api` pela rede interna. A instalação local expõe a porta web `3000` em loopback e usa um volume persistente para o PostgreSQL.

## Demonstração e operação

- O modo de demonstração adiciona dois casos ficcionais de checkout com IDs conhecidos. O carregamento ocorre após as migrações, com ativação explícita pela configuração da edição local. Inicializações repetidas preservam edições, arquivamentos e rodadas já gravadas.
- O Actuator fornece a verificação interna `/actuator/health`. O Compose aguarda banco, backend e frontend. Os logs da API registram horário, método, rota, status e identificador da requisição. Observações dos casos e credenciais ficam fora dos logs.
- Testes de integração aplicam as mesmas migrações Flyway em um PostgreSQL descartável. O fluxo ponta a ponta do CI usa uma instância própria com dados de demonstração.
