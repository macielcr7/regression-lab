# Executar e testar a v0.5

A linha de desenvolvimento acrescenta três configurações opcionais à demonstração. Use o diretório raiz do repositório, Docker Compose recente com suporte a `!reset` e Node.js 24 para os utilitários de QA. Cada exemplo usa um projeto Compose separado. Execute uma configuração por vez nas portas padrão.

## Demonstração

~~~sh
docker compose up -d --build --wait
~~~

Abra [Rodadas](http://127.0.0.1:3000/runs). O modo `DEMO` concede todas as ações e identifica o acesso livre. Mantenha a publicação da web em loopback. O botão **Política de qualidade** permite revisar os parâmetros das próximas rodadas.

1. Abra uma rodada com dois casos, registre duas aprovações e encerre. Confira o parecer aprovado.
2. Abra outra rodada com os mesmos casos. Selecione a anterior como referência. Reprove o primeiro caso e aprove o segundo.
3. Confira a taxa, a contagem de regressões e as regras reprovadas. Encerre e selecione **Ver regressões**. Inverta as rodadas para explorar o outro sentido da comparação.
4. Para praticar a importação, use **Aplicar cupom válido** e **Recusar cupom expirado** com o [JUnit de exemplo](../../specs/v0.3/examples/junit-checkout.xml). Aguarde a conclusão antes de encerrar. Se todos os itens tiverem resultados, encerrar enquanto uma importação ainda está ativa reprova a rodada em definitivo.

Uma rodada histórica encerrada na v0.4 fica **Sem avaliação**. Uma rodada herdada em aberto recebe a revisão inicial sem referência. A alteração das regras não muda decisões anteriores. A ausência de pares comparáveis com referência escolhida reprova a regra de regressões.

Para parar e manter o histórico, execute `docker compose down`.

## Ambiente protegido

Gere as credenciais **uma vez** na raiz. O utilitário cria `.env.local`, ignorado pelo Git, e recusa sobrescrita. Se o arquivo já existir para esta instalação, pule o comando de geração. Preserve o arquivo junto dos volumes. As contas locais são inicializadas na primeira importação do realm. Alterar o arquivo depois disso não atualiza as contas existentes.

~~~sh
node ops/lab-env.mjs
docker compose --env-file .env.local -p lab-protected -f compose.yaml -f compose.auth.yaml up -d --build --wait --wait-timeout 240
~~~

Acesse [a aplicação protegida](http://127.0.0.1:3000/runs). Use `127.0.0.1` no navegador para manter a origem registrada. A entrada encaminha ao Keycloak local na porta 8180. Os valores de `REGRESSION_LAB_WEB_PORT` e `RL_OIDC_PORT` definem as portas antes da primeira inicialização.

| Conta de laboratório | Senha em `.env.local` | Ações esperadas |
| --- | --- | --- |
| `viewer` | `RL_VIEWER_PASSWORD` | Consultar, comparar e imprimir |
| `tester` | `RL_TESTER_PASSWORD` | Também editar casos, executar e importar |
| `admin` | `RL_ADMIN_PASSWORD` | Também publicar a política |
| `guest` | `RL_GUEST_PASSWORD` | Entrar e consultar a orientação para solicitar acesso |

O cliente `rl-ci` usa `RL_SERVICE_SECRET` para leitura e execução. O cliente `rl-reader` usa `RL_READ_SECRET` só para leitura. O fluxo de serviço usa `client_credentials` com a audiência `regression-lab`. O [guia de API](api-changes.md) detalha acesso, CSRF, idempotência e códigos de resposta. A saída encerra a sessão da aplicação. A conta do provedor pode permanecer conectada.

**Limites do laboratório.** Uma instância da API, sessão em memória e nova autenticação após cinco minutos para revalidar o perfil. O SSO do laboratório tem limite de oito horas. O Compose usa Keycloak em modo de desenvolvimento e HTTP local. Uma implantação compartilhada requer HTTPS, cookie seguro, configuração própria de origem, emissor, callback, provedor, segredos e restrições de rede. O volume marcado como protegido impede inicialização em modo livre. A [operação e migração](operations-plan.md) explica como preservar esse estado.

Para parar sem apagar os volumes, execute o mesmo comando Compose trocando `up -d --build --wait --wait-timeout 240` por `down`.

## Diagnóstico

Acrescente `-f compose.observability.yaml` ao comando protegido antes de `up`. Para observar uma instalação de demonstração separada, use o comando abaixo com o arquivo de credenciais já criado.

~~~sh
docker compose --env-file .env.local -p lab-observe -f compose.yaml -f compose.observability.yaml up -d --build --wait
~~~

- Entre no [Grafana](http://127.0.0.1:3100) como `admin` usando `RL_GRAFANA_PASSWORD`. Abra a pasta **Regression Lab** e os painéis **Serviço e banco** e **Importações**.
- Para um ensaio pequeno com rastros completos, configure `RL_TRACE_PROBABILITY=1` antes de iniciar os processos. A configuração normal usa 0,1. Prometheus e Tempo ficam na rede interna.
- Envie o XML, abra o detalhe e copie o código da importação. Localize o `importId` nos logs da API e do worker. Busque o `traceId` no Tempo em **Explore**. Sem amostra exportada, use os IDs de evento e tentativa dos logs.
- A API responde com `X-Request-Id`. O proxy encaminha a prontidão em `/ready` e mantém os endpoints administrativos fora do navegador. A ausência de coleta não autoriza concluir que a fila está vazia.

## Automação e testes

O cliente de integração aceita o ID da rodada como argumento. Configure `RL_API_ORIGIN` se a origem diferir de `http://127.0.0.1:3000` e forneça `RL_ACCESS_TOKEN` pelo ambiente protegido da esteira, sem gravar o token em arquivo versionado. A saída `0` exige aprovação final, `1` indica reprovação e `2` impede a liberação quando a decisão não é utilizável.

~~~sh
node ops/quality-gate.mjs <id-da-rodada>
node --test qa/quality-gate.test.mjs qa/load/verification.test.mjs
~~~

Para os testes de navegador com autenticação, inicie uma instalação protegida descartável com dados de demonstração. Em `frontend`, execute `npm ci` e `npm exec -- playwright install chromium`. O comando abaixo usa as credenciais locais e altera os dados dessa instalação de QA.

~~~sh
node --env-file=../.env.local node_modules/@playwright/test/cli.js test --config playwright.auth.config.ts
~~~

Os ensaios de carga provisionam os próprios serviços sem publicar a API ou aceitar uma URL de destino. Cada chamada gera dados sintéticos em novos volumes e remove os recursos desse projeto ao terminar. Os resultados ficam em `qa/load/results`. Rode os comandos na raiz.

~~~sh
node qa/load/run.mjs smoke
node qa/load/run.mjs smoke --monitor
node qa/load/run.mjs reference --monitor
~~~

O ensaio de referência exige três repetições válidas no mesmo candidato em executor dedicado. Confira os [perfis, limites e critérios de aprovação](qa/load-test-plan.md). Cada repetição demanda uma nova chamada. O teste curto do PR verifica integridade e informa latência.

[Visão geral](README.md) · [Matriz de testes](qa/test-plan.md) · [Resultados locais](qa/verification.md)
