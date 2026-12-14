# Regression Lab

O Regression Lab ajuda equipes de QA a responder **o que voltou a falhar nesta versão?** Organize os casos de teste por rodada, importe resultados JUnit e compare duas execuções até chegar à tentativa que explica a mudança.

[Comparar rodadas](#comparar-rodadas) · [Importar JUnit](#importar-resultados-da-automação) · [API](specs/openapi.yaml) · [Arquitetura e testes](docs/README.md)

![Painel de rodadas com taxa de aprovação por versão, distribuição dos resultados e progresso das execuções](docs/design/rodadas.png)

**v0.5 em desenvolvimento.** Consulte o [guia de acesso, observabilidade e carga](docs/v0.5/getting-started.md) e os [resultados das verificações locais](docs/v0.5/qa/verification.md). Para executar a versão publicada, use a [v0.4.0](https://github.com/macielcr7/regression-lab/releases/tag/v0.4.0).

## Executar a demonstração

Com Git e Docker Compose disponíveis, execute os comandos no PowerShell ou no terminal de Linux ou macOS.

```sh
git clone https://github.com/macielcr7/regression-lab.git
cd regression-lab
docker compose up -d --build --wait
```

O Compose sobe web, API, worker, PostgreSQL e RabbitMQ. A API está no endereço da interface, sob `/api/v1`. A porta web pode ser definida com `REGRESSION_LAB_WEB_PORT`. Para parar a aplicação e manter os volumes locais, use `docker compose down`. [Abrir o Regression Lab](http://localhost:3000)

### Avaliar uma versão

Em **Nova rodada**, escolha uma referência encerrada. A prévia mostra taxa, bloqueios, regressões, pendências e importações ativas. Após resolver os casos, aguarde a conclusão dos uploads antes de encerrar. O parecer final preserva a política usada na abertura. **Ver regressões** leva à comparação filtrada.

A política inicial exige 95% entre os resultados conclusivos e permite zero bloqueios e zero regressões. Uma rodada sem referência dispensa a comparação, e uma referência sem nenhum caso comparável reprova a regra. O encerramento continua disponível com parecer negativo. [Consultar o parecer pela API](docs/v0.5/api-changes.md)

[Ver o parecer no desktop](docs/design/parecer-v05.png) · [Ver no celular](docs/design/parecer-v05-mobile.png)

### Comparar rodadas

Na primeira inicialização com o catálogo vazio, a demonstração cria dez casos de checkout e oito rodadas fictícias. Instalações com casos cadastrados preservam seu catálogo e seu histórico.

1. Abra **Comparar**. Na demonstração, a referência é `v2.7.0` e a rodada atual é `v2.8.0`. Ambas têm uma reprovação, mas em casos diferentes.
2. Clique em **Regressões** e abra o resultado de **Recusar cupom expirado**. A tentativa mostra que o checkout aceitou um cupom vencido.
3. Volte por **Comparação** e selecione **Recuperações**. O cálculo de frete voltou a passar. Limpe o filtro ou escolha **Imprimir relatório** para imprimir apenas os casos exibidos.

A taxa de aprovação divide o número de aprovados pela soma de aprovados e reprovados. O gráfico **Resultados** também inclui os bloqueados e pendentes e conta cada caso uma vez por rodada. Os gráficos mostram até 4, 8 ou 12 rodadas recentes. A busca e o filtro de estado se aplicam à lista.

[Ver a tela de comparação](docs/design/comparacao.png) · [Regras e critérios de aceitação](specs/v0.4/015-compare-test-runs/spec.md)

### Importar resultados da automação

1. Crie uma rodada com **Aplicar cupom válido** e **Recusar cupom expirado**.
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
- Busque por versão com `GET /api/v1/test-runs?q=v2.8` ou por título, classe ou nome do teste com `GET /api/v1/test-cases?q=checkout`. A busca ocorre antes da paginação.
- Compare duas rodadas com `GET /api/v1/test-runs/{runId}/comparison?baselineId={baselineId}`. Cada entrada contém a classificação, os campos que mudaram e o último resultado disponível de cada lado.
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

Para desenvolvimento com Vite, rode `npm run dev` em `frontend` com o backend na porta 8080. O backend usa PostgreSQL local na porta 5432 por padrão. Para outra instância, configure `REGRESSION_LAB_DATABASE_URL`, `REGRESSION_LAB_DATABASE_USER` e `REGRESSION_LAB_DATABASE_PASSWORD`. Use `REGRESSION_LAB_DEMO_ENABLED=true` para carregar a demonstração em um catálogo vazio.

[Notas da versão](CHANGELOG.md) · [Licença MIT](LICENSE)
