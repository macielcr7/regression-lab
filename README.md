# Regression Lab

O Regression Lab reúne execuções manuais e automatizadas em rodadas de regressão. A v0.3.0 importa relatórios JUnit em segundo plano e registra o que a automação executou no histórico de cada caso. A demonstração usa dois casos de checkout fictícios.

## Executar a demonstração

Com Git e Docker Compose disponíveis, execute os comandos no PowerShell ou no terminal de Linux ou macOS.

```sh
git clone https://github.com/macielcr7/regression-lab.git
cd regression-lab
docker compose up -d --build --wait
```

O Compose sobe web, API, worker, PostgreSQL e RabbitMQ. A API está no endereço da interface, sob `/api/v1`. A porta web pode ser definida com `REGRESSION_LAB_WEB_PORT`. Para parar a aplicação e manter os volumes locais, use `docker compose down`. [Abrir o Regression Lab](http://localhost:3000)

### Importar resultados da automação

1. Abra uma rodada com os dois casos de checkout demonstrativos.
2. Escolha **Importar resultados** e selecione o XML de exemplo.
3. Acompanhe a importação até **Concluída**. Confira duas tentativas aplicadas, um teste sem vínculo e um ignorado.
4. Volte à rodada e abra **Histórico de tentativas** em um dos casos. A origem **Automatizada** dá acesso ao relatório de origem.

[Baixar o XML de exemplo](specs/v0.3/examples/junit-checkout.xml) · [Guia de importação e recuperação](docs/v0.3/operations-plan.md)

### Roteiro para QAs

1. Em **Rodadas**, escolha **Nova rodada**, informe `v1.2.0` e selecione **Aplicar cupom válido** e **Recusar cupom expirado**.
2. Registre uma reprovação. Confira a validação da observação obrigatória. Preencha o campo e experimente incluir uma referência de defeito, como `https://example.com/defeitos/42`.
3. No mesmo item, escolha **Registrar nova tentativa** e salve uma aprovação. Abra **Histórico de tentativas** e confira a reprovação original e a aprovação mais recente. O resumo deve contar uma aprovação e uma pendência.
4. Resolva o segundo item, encerre a rodada e encontre-a em **Encerradas**. Recarregue e consulte o histórico de novo. Edite ou arquive um caso no catálogo e confira que a rodada mantém as instruções usadas na abertura.

Consulte os cenários concorrentes, a queda simulada do broker e a cobertura de cada critério no [plano de testes da v0.3](docs/v0.3/qa/test-plan.md).

### Testar pela API

- Consulte os [casos ativos da demonstração](http://localhost:3000/api/v1/test-cases) e as [rodadas](http://localhost:3000/api/v1/test-runs).
- Envie um UUID v4 em `Idempotency-Key` para criar um caso, abrir uma rodada ou registrar um resultado. Em um reenvio da mesma operação, reutilize a chave. A criação retorna `201` e o cabeçalho `Location`.
- Envie `If-Match` com o `ETag` lido no detalhe ao editar ou arquivar um caso. Para registrar um resultado, use o `resultEtag` do item. Em um conflito `412`, consulte os dados atuais antes de reaplicar a alteração.
- Consulte as tentativas em `GET /api/v1/test-runs/{runId}/items/{itemId}/attempts`. O detalhe da rodada mostra a contagem e o resultado mais recente de cada item.
- Envie o JUnit com `POST /api/v1/test-runs/{runId}/imports` em multipart e a mesma regra de `Idempotency-Key`. O `202` traz o `Location` para consultar o processamento e o relatório.

Importe o [contrato OpenAPI](specs/openapi.yaml) ou execute os exemplos do [guia operacional e de migração](docs/v0.3/operations-plan.md).

## Desenvolvimento

O backend usa Java 21, Spring Boot, Maven Wrapper, Flyway, PostgreSQL e RabbitMQ. O frontend usa React, TypeScript, Node.js 24 e Vite.

`domain` contém as regras e agregados, `application` organiza os casos de uso e `infra` liga Spring MVC, PostgreSQL, o leitor XML e RabbitMQ às portas. O índice reúne as convenções, os planos e a arquitetura das importações. [Documentação](docs/README.md)

### Verificações

Na pasta `backend`, use `sh ./mvnw verify` no Linux/macOS ou `./mvnw.cmd verify` no PowerShell. O ciclo `verify` executa testes de arquitetura, domínio, API, concorrência, migração e mensageria com PostgreSQL e RabbitMQ em Testcontainers. As integrações também conferem respostas contra o OpenAPI. Para executar os testes sem serviços, use a fase `test`.

Na pasta `frontend`, instale as dependências e execute as verificações.

```sh
npm ci
npm run lint
npm run lint:api
npm test
npm run build
```

Para o Playwright e os ensaios de recuperação do proxy, broker e backup, use uma instância isolada. O navegador verifica desktop e 360 px. [Executar a verificação local](docs/v0.3/qa/test-plan.md#execução-local)

Para desenvolvimento com Vite, rode `npm run dev` em `frontend` com o backend na porta 8080. O backend usa PostgreSQL local na porta 5432 por padrão. Para outra instância, configure `REGRESSION_LAB_DATABASE_URL`, `REGRESSION_LAB_DATABASE_USER` e `REGRESSION_LAB_DATABASE_PASSWORD`. Use `REGRESSION_LAB_DEMO_ENABLED=true` para adicionar os dois casos de demonstração ao banco de desenvolvimento.

[Notas da versão](CHANGELOG.md) · [Licença MIT](LICENSE)
