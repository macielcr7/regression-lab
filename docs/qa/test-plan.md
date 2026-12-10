# Plano de testes da v0.1.0

Este é o roteiro da primeira versão. Os cabeçalhos exigidos nas gravações, os cenários de tentativas e os comandos de verificação atuais estão no [plano de testes da v0.2](../v0.2/qa/test-plan.md).

## Dados de demonstração

O catálogo inicial representa testes de checkout de uma loja fictícia. A edição local em Compose carrega os seguintes casos ativos após as migrações.

| ID | Título | Passos | Resultado esperado |
| --- | --- | --- | --- |
| `11111111-1111-4111-8111-111111111111` | Aplicar cupom válido | Abra um carrinho com produto. Informe o cupom DEMO10 e aplique. | O total é atualizado com 10% de desconto. |
| `22222222-2222-4222-8222-222222222222` | Recusar cupom expirado | Abra um carrinho com produto. Informe o cupom VENCIDO e aplique. | O sistema informa que o cupom expirou e mantém o total. |

Cada frase da coluna de passos corresponde a uma entrada do array. `v1.2.0` é o rótulo da rodada usado no roteiro. Cada execução automatizada cria suas próprias rodadas.

## Instância isolada

Para repetir o roteiro com o catálogo inicial, use um nome de projeto Compose novo. O nome do projeto determina o volume do PostgreSQL. Nos exemplos abaixo, a instância de testes usa a porta 3001.

No PowerShell, a partir da raiz do repositório.

```powershell
$env:REGRESSION_LAB_WEB_PORT = '3001'
docker compose -p regression-lab-qa up -d --build --wait
$env:REGRESSION_LAB_BASE_URL = 'http://localhost:3001'
```

No Linux ou macOS, a partir da raiz do repositório.

```sh
REGRESSION_LAB_WEB_PORT=3001 docker compose -p regression-lab-qa up -d --build --wait
export REGRESSION_LAB_BASE_URL=http://localhost:3001
```

Abra [a instância de testes](http://localhost:3001) para o roteiro manual. Para o Playwright, execute `npm run test:e2e` em `frontend/` no mesmo terminal. Use outro nome de projeto se quiser iniciar com um catálogo novo.

## Cobertura dos critérios

| Critérios | Verificação principal | Evidência esperada |
| --- | --- | --- |
| AC-001-01, AC-001-02 | Domínio, MockMvc e PostgreSQL | Limites, UUIDs distintos, `201` e `Location`, ordem e itens pendentes. Exercitar também o `415` para gravações que esperam JSON. |
| AC-001-03, AC-001-04 | PostgreSQL e teste de formulário | Uma seleção com item indisponível reverte por inteiro. Cópias históricas e itens selecionados válidos são preservados. |
| AC-001-05, AC-001-06 | MockMvc e Playwright | Paginação, `404` e criação/consulta pela demo. Cobrir também mudança de página durante a seleção. |
| AC-002-01, AC-002-02 | Domínio, API e teste de formulário | Caso ativo no catálogo e na seleção. Validar limites inferiores e superiores dos campos e da lista de passos. |
| AC-002-03, AC-002-04, AC-002-05 | PostgreSQL e Playwright | Edição entre rodadas, arquivamento, repetição e erro ao editar arquivado. |
| AC-002-06, AC-002-07 | MockMvc e PostgreSQL | Filtros, tamanho de página, ordenação e referências ausentes. |
| AC-003-01, AC-003-02, AC-003-03 | Domínio, API e teste de formulário | Os três resultados válidos, atualização dos totais, ausência de nota e validação de conteúdo. |
| AC-003-04, AC-003-05, AC-003-06 | PostgreSQL e MockMvc | Correção e repetição, item de outra rodada e escrita recusada após encerramento. |
| AC-004-01, AC-004-02, AC-004-03, AC-004-04 | Domínio, API e Playwright | Pendência, encerramento, repetição e acesso pelo histórico após recarregar. |
| AC-004-05 | PostgreSQL com transações independentes | Exercitar as duas ordens de obtenção do bloqueio. Confirmar o estado final no banco após as duas respostas. |

Usar relógio controlado nos testes de aplicação e sincronização explícita entre transações nos testes de concorrência. O banco de integração é PostgreSQL, com as mesmas migrações usadas na edição local.

## Roteiro manual de aceitação

1. Subir a demo e abrir `http://localhost:3000`. Em **Rodadas**, criar `v1.2.0` com os dois casos iniciais. Conferir dois pendentes no detalhe e em `GET /api/v1/test-runs/{runId}`.
2. Editar o primeiro caso no catálogo. Conferir que o detalhe da rodada original continua com as instruções da abertura. Criar outra rodada com o caso editado e verificar o conteúdo novo.
3. Na rodada original, tentar registrar **Reprovado** sem observação, preencher a observação e salvar. Conferir o total de reprovados.
4. Ainda com o segundo item pendente, conferir a indicação de pendências na interface. Solicitar o encerramento pela API e verificar `409 TEST_RUN_PENDING_ITEMS`.
5. Registrar o segundo item como **Bloqueado**, com observação. Encerrar a rodada, recarregar e encontrá-la pelo filtro **Encerradas** com os dois resultados.
6. Pela API, repetir o encerramento e conferir a data original. Tentar alterar um resultado e conferir `409 TEST_RUN_CLOSED`.
7. Arquivar o primeiro caso e verificar o filtro de arquivados. Tentar abrir nova rodada pela API com esse caso e outro ativo e conferir `422 TEST_CASE_UNAVAILABLE` sem nova entrada na listagem.
8. Reexecutar o fluxo principal por teclado e com viewport de 360 px. Verificar foco, rótulos, leitura de status e acesso aos controles.

## Verificação da versão

- Backend com Maven Wrapper e o ciclo `verify`. Unitários, fronteiras de arquitetura, API e integração com PostgreSQL.
- Frontend com instalação pelo lockfile, lint, testes de componente e build. Testes por rótulo e papel visível da interface.
- Contrato com lint de OpenAPI, verificação de respostas representativas e links relativos da documentação.
- Playwright em uma instância limpa do Compose. Guardar trace em falhas. Repetir a caminhada de demonstração após reiniciar os serviços e conferir os dados persistidos.

[Contrato OpenAPI](../../specs/openapi.yaml) · [Plano de entrega](../delivery-plan.md)
