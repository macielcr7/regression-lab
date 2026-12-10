# Regression Lab

O Regression Lab ajuda QAs a planejar e registrar testes de regressão manuais por versão. A edição de demonstração traz dois casos de checkout ficcionais para praticar testes de interface, API e automação.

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
2. Registre uma reprovação. Confira a validação da observação obrigatória, preencha o campo e salve.
3. Confira a pendência do segundo item. Marque esse caso como aprovado ou bloqueado, depois encerre a rodada.
4. Consulte a rodada em **Encerradas**. Edite ou arquive um dos casos no catálogo e confira que a rodada conserva o conteúdo da abertura.

O [plano de testes](docs/qa/test-plan.md) tem o roteiro completo, os cenários concorrentes e a cobertura dos critérios de aceitação.

### Testar pela API

- Consulte os [casos ativos da demonstração](http://localhost:3000/api/v1/test-cases) e as [rodadas](http://localhost:3000/api/v1/test-runs).
- Importe [o contrato OpenAPI](specs/openapi.yaml) no seu cliente HTTP e use o exemplo de `POST /api/v1/test-runs`. A resposta retorna `201`, o detalhe e o cabeçalho `Location` para consultá-lo.
- Preencha um resultado em `PUT /api/v1/test-runs/{runId}/items/{itemId}/result` e confira a contagem no detalhe devolvido.

## Desenvolvimento

O backend usa Java 21, Spring Boot, Maven Wrapper, Flyway e PostgreSQL. O frontend usa React, TypeScript, Node.js 24 e Vite.

`domain` contém as regras e agregados, `application` organiza os casos de uso e `infra` liga a API e o banco. Os nomes e pacotes Java seguem a [arquitetura do projeto](docs/architecture.md). Os [documentos de planejamento](docs/README.md) têm as quatro especificações e a ordem de implementação.

### Verificações

Na pasta `backend`, use `sh ./mvnw verify` no Linux/macOS ou `./mvnw.cmd verify` no PowerShell. O ciclo `verify` executa testes de arquitetura, domínio, API e persistência com PostgreSQL em Testcontainers. Para executar os testes de domínio e arquitetura sem banco, use a fase `test`.

Na pasta `frontend`, instale as dependências e execute as verificações.

```sh
npm ci
npm run lint
npm run lint:api
npm test
npm run build
```

Para executar os testes de navegador, use uma [instância isolada da demonstração](docs/qa/test-plan.md#instância-isolada). Na pasta `frontend`, instale o Chromium com `npm exec -- playwright install chromium` e execute `npm run test:e2e`. Por padrão, os testes usam a porta 3000. Defina `REGRESSION_LAB_BASE_URL` quando a aplicação estiver em outro endereço.

Para desenvolvimento com Vite, rode `npm run dev` em `frontend` com o backend na porta 8080. O backend usa PostgreSQL local na porta 5432 por padrão. Para outra instância, configure `REGRESSION_LAB_DATABASE_URL`, `REGRESSION_LAB_DATABASE_USER` e `REGRESSION_LAB_DATABASE_PASSWORD`. Use `REGRESSION_LAB_DEMO_ENABLED=true` para adicionar os dois casos de demonstração ao banco de desenvolvimento.

[Notas da versão](CHANGELOG.md) · [Licença MIT](LICENSE)
