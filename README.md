# Regression Lab

O Regression Lab ajuda QAs a planejar e registrar testes de regressão manuais por versão. A v0.2.0 preserva cada tentativa e sua observação, com uma referência opcional de defeito. A demonstração traz dois casos de checkout fictícios para praticar testes de interface, API e automação.

## Executar a demonstração

Com Git e Docker Compose disponíveis, execute os comandos no PowerShell ou no terminal de Linux ou macOS.

```sh
git clone https://github.com/macielcr7/regression-lab.git
cd regression-lab
docker compose up -d --build --wait
```

Abra [Regression Lab](http://localhost:3000). A API está no mesmo endereço, sob `/api/v1`. A porta web pode ser definida com `REGRESSION_LAB_WEB_PORT`. Para parar a aplicação e manter os dados no volume local, use `docker compose down`.

### Roteiro para QAs

1. Em **Rodadas**, escolha **Nova rodada**, informe `v1.2.0` e selecione **Aplicar cupom válido** e **Recusar cupom expirado**.
2. Registre uma reprovação. Confira a validação da observação obrigatória. Preencha o campo e experimente incluir uma referência de defeito, como `https://example.com/defeitos/42`.
3. No mesmo item, escolha **Registrar nova tentativa** e salve uma aprovação. Abra **Histórico de tentativas** e confira a reprovação original e a aprovação mais recente. O resumo deve contar uma aprovação e uma pendência.
4. Resolva o segundo item, encerre a rodada e encontre-a em **Encerradas**. Recarregue e consulte o histórico de novo. Edite ou arquive um caso no catálogo e confira que a rodada mantém as instruções usadas na abertura.

Consulte os cenários concorrentes e a cobertura de cada critério no [plano de testes da v0.2](docs/v0.2/qa/test-plan.md).

### Testar pela API

- Consulte os [casos ativos da demonstração](http://localhost:3000/api/v1/test-cases) e as [rodadas](http://localhost:3000/api/v1/test-runs).
- Envie um UUID v4 em `Idempotency-Key` para criar um caso, abrir uma rodada ou registrar um resultado. Em um reenvio da mesma operação, reutilize a chave. A criação retorna `201` e o cabeçalho `Location`.
- Envie `If-Match` com o `ETag` lido no detalhe ao editar ou arquivar um caso. Para registrar um resultado, use o `resultEtag` do item. Em um conflito `412`, consulte os dados atuais antes de reaplicar a alteração.
- Consulte as tentativas em `GET /api/v1/test-runs/{runId}/items/{itemId}/attempts`. O detalhe da rodada mostra a contagem e o resultado mais recente de cada item.

Importe o [contrato OpenAPI](specs/openapi.yaml) ou execute os exemplos do [guia operacional e de migração](docs/v0.2/operations-plan.md).

## Desenvolvimento

O backend usa Java 21, Spring Boot, Maven Wrapper, Flyway e PostgreSQL. O frontend usa React, TypeScript, Node.js 24 e Vite.

`domain` contém as regras e agregados, `application` organiza os casos de uso e `infra` liga a API e o banco. As fronteiras e as convenções de nomes estão descritas na [arquitetura do projeto](docs/architecture.md). O [índice da documentação](docs/README.md) reúne as especificações, os planos de entrega e a arquitetura da v0.2.

### Verificações

Na pasta `backend`, use `sh ./mvnw verify` no Linux/macOS ou `./mvnw.cmd verify` no PowerShell. O ciclo `verify` executa testes de arquitetura, domínio, API, concorrência e migração em PostgreSQL com Testcontainers. As integrações também conferem respostas contra o OpenAPI. Para executar os testes sem banco, use a fase `test`.

Na pasta `frontend`, instale as dependências e execute as verificações.

```sh
npm ci
npm run lint
npm run lint:api
npm test
npm run build
```

Para os testes de navegador e o ensaio de troca de IP e restauração, use uma [instância isolada de QA](docs/v0.2/qa/test-plan.md#execução-local). O Playwright executa o fluxo em desktop e em 360 px.

Para desenvolvimento com Vite, rode `npm run dev` em `frontend` com o backend na porta 8080. O backend usa PostgreSQL local na porta 5432 por padrão. Para outra instância, configure `REGRESSION_LAB_DATABASE_URL`, `REGRESSION_LAB_DATABASE_USER` e `REGRESSION_LAB_DATABASE_PASSWORD`. Use `REGRESSION_LAB_DEMO_ENABLED=true` para adicionar os dois casos de demonstração ao banco de desenvolvimento.

[Notas da versão](CHANGELOG.md) · [Licença MIT](LICENSE)
