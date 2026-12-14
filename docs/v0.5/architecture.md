# Arquitetura e migração da v0.5

**Arquitetura da v0.5 em desenvolvimento.** Preservar o monorepo, Java 21, Spring Boot, React com TypeScript, PostgreSQL, RabbitMQ e os dois processos atuais. O contexto `testmanagement` continua responsável pela execução e pela qualidade das rodadas.

## Fronteiras

| Camada | Responsabilidade proposta |
| --- | --- |
| Domínio | `QualityGatePolicy`, `QualityGateEvaluation` e `QualityGateEvaluator` em `domain/entity/qualitygate`. Recebem resultados e contagens e retornam regras e evidências. [TestRunComparison](../../backend/src/main/java/dev/regressionlab/testmanagement/domain/entity/testrun/TestRunComparison.java) continua sendo a fonte da classificação por caso. |
| Aplicação | `GetQualityGateUseCase`, `UpdateQualityGatePolicyUseCase`, `OpenTestRunUseCase` e `CloseTestRunUseCase` coordenam políticas, autorização, persistência e transação. Portas para identidade atual, auditoria, política e parecer. |
| Infraestrutura | Filtros de segurança, integração OIDC, controlador de sessão, DTOs e adaptadores JDBC/JPA. Medidores, envio de rastros e AMQP ficam nos adaptadores ou na configuração. Nenhuma anotação Spring no domínio. |
| Composição | A mesma imagem atende aos perfis `api` e `worker`. Somente a API recebe tráfego de negócio. O worker usa sua identidade interna e o contexto persistido da importação. |
| React | `features/session` descobre capacidades e controla entrada e saída. `features/quality-gates` apresenta e edita regras. `features/test-runs` e `features/comparison` reutilizam filtros, histórico, atalhos e impressão. |

## Instalações propostas

| Combinação | Serviços e acesso |
| --- | --- |
| Base local | Web com Nginx, API, worker, PostgreSQL e RabbitMQ. Publicação web somente em loopback. Demonstração indicada na interface. |
| Protegida | Base e provedor OIDC. Keycloak de referência em composição opcional com armazenamento isolado. Somente o navegador precisa do endereço público de login. |
| Diagnóstico | Qualquer uma das anteriores mais Prometheus, Grafana e Tempo. O acesso ao Grafana é próprio, autenticado e restrito a loopback na composição de referência. |
| Carga | Ambiente protegido de QA com perfil transitório para k6, massas e volumes descartáveis, além da coleta quando prevista pelo ensaio. |

O [proxy atual](../../frontend/nginx.conf) encaminha `/api/` e resolve o IP interno da API. No modo protegido, encaminhar também `/auth/login` e `/auth/callback`. Preservar a regra de upload, a recuperação após troca de IP e o tamanho máximo de 5 MiB do produto. A verificação de saúde web que hoje consulta casos anonimamente precisa passar a usar um sinal interno de prontidão. O worker não publica rotas de negócio. Não encaminhar `/actuator` pela web.

## Identidade e autorização

1. O navegador consulta `GET /api/v1/session` com resposta `Cache-Control: no-store`. No modo OIDC, a entrada inicia em `/auth/login`. A API conduz o fluxo de autorização por código com PKCE S256, valida `state` e `nonce` e aceita apenas callback registrado e retorno local permitido. A URL de retorno não pode definir um destino externo. [Login no Spring Security](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/index.html) · [RFC 9700](https://www.rfc-editor.org/rfc/rfc9700.html)
2. Usar emissor público canônico e endpoints internos do provedor explicitamente confiáveis para troca de código e chaves, quando necessários no Compose. Validar equivalência do emissor entre navegador e API e a porta configurada. Evitar depender de `localhost` do contêiner para falar com outro serviço. [Endereços públicos e internos do Keycloak](https://www.keycloak.org/server/hostname)
3. Manter sessão de uma única instância da API em memória, renovar o identificador no login e usar cookie `RL_SESSION` com `HttpOnly`, `SameSite=Lax` e `Secure` sob HTTPS. Exceção de HTTP apenas para o laboratório em loopback. Aplicar CSRF com `X-CSRF-Token` em toda mutação por sessão. Entregar token fresco pelo cabeçalho da consulta de sessão autenticada. Reiniciar a API exige nova entrada. [Proteção CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html) · [Sessões](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html)
4. A automação obtém um token de acesso por `client_credentials`, usa `Authorization: Bearer` e não cria sessão. Verificar assinatura, algoritmo permitido, emissor, audiência, validade, identidade do cliente e escopos definidos para o recurso. Rejeitar token de identidade como credencial de API e recusar combinação com cookie de sessão. [Validação de JWT no Spring Security](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
5. Mapear somente papéis previstos para capacidades da aplicação. Revalidar autorização a cada pedido com a identidade vigente. Perfil humano com múltiplos papéis reconhecidos recebe o mais abrangente da hierarquia `VIEWER < TESTER < ADMIN`. Clientes de serviço usam exclusivamente escopos. Negar por padrão, inclusive em rotas novas. [Matriz de operações](../../specs/v0.5/017-authentication-and-roles/spec.md)

A reserva [existente](../../backend/src/main/java/dev/regressionlab/testmanagement/application/port/IdempotencyStore.java) mantém unicidade por método, caminho e chave. Atribuir uma referência de ator derivada de emissor, tipo e identificador estável, sem e-mail. Comparar o ator antes de devolver o recurso. Um ator autorizado diferente recebe `409 IDEMPOTENCY_KEY_REUSED` sem detalhes da operação original. A reautenticação da mesma pessoa preserva o replay. Uma perda de permissão impede o replay.

Registrar o efeito confirmado na transação de negócio com ator, ação, recurso, horário e correlação. Replays e rollbacks não geram nova autoria. A importação guarda o solicitante no aceite e o worker registra a aplicação como serviço ligado à importação. A auditoria de gravações é distinta da telemetria amostrada. Recusas produzem eventos sanitizados sem conteúdo do pedido.

## Observabilidade e entrega assíncrona

- A API gera `X-Request-Id` e inicia contexto próprio na fronteira pública. A transação de aceite grava a referência de rastro opcional junto do evento de outbox. Aceitar o upload independe de exportação de telemetria.
- O publicador usa o contexto persistido para relacionar a publicação e injeta o contexto de envio em cabeçalhos AMQP. O consumidor abre uma observação por entrega. Um novo evento de retry ou falha guarda a ligação ao processamento anterior. Redelivery cria outra observação preservando `eventId`. Limpar o contexto ao devolver a thread ao pool. [Rastreamento no Spring Boot](https://docs.spring.io/spring-boot/reference/actuator/tracing.html) · [Mensageria no OpenTelemetry](https://opentelemetry.io/docs/specs/semconv/messaging/messaging-spans/)
- Se o contexto estiver ausente ou inválido, criar um rastro local. Não alterar o envelope de negócio, o fingerprint, o ACK ou o calendário de retry. Em instrumentação automática e manual, escolher um único responsável por cada trecho para evitar duplicações.
- Reaproveitar [métricas de importação](../../backend/src/main/java/dev/regressionlab/config/ImportMessagingConfiguration.java). O temporizador [atual de espera](../../backend/src/main/java/dev/regressionlab/testmanagement/infra/messaging/testrunimport/RabbitImportConsumer.java) parte de `availableAt` e inclui atraso de publicação. Distinguir a espera após o envio usando instante de envio confiável, com indicação de estimativa se depender de relógios de processos diferentes.
- Exportar métricas por rede interna e rastros OTLP para o [Tempo](https://grafana.com/docs/tempo/latest/introduction/). Orçamentos de fila e timeout são limitados. Perda de coleta deve ficar visível, sem repetir a transação de negócio. Os indicadores e limiares ficam no [plano operacional](operations-plan.md).

## Consistência dos quality gates

1. **Publicação da política.** Inicializar a revisão 1 em V10. Serializar a alteração do ponteiro para a revisão vigente, comparar `If-Match` e inserir uma nova revisão imutável quando os valores mudarem. Registrar o autor no mesmo commit.
2. **Abertura.** Autorizar, reservar a chave e incluir o ID de referência no fingerprint apenas quando informado. Omissão e `null` mantêm o cálculo da v0.4. Ler uma revisão vigente e vincular seu ID à rodada. Validar uma referência já encerrada. Um replay devolve a rodada original mesmo se a política tiver mudado.
3. **Prévia.** Obter rodada, referência, política e contagem de importações ativas em uma leitura consistente. Calcular por domínio sem persistir ou consultar uma versão futura da política. A listagem usa a decisão resumida com leitura em lote. A interface pede as evidências somente ao abrir o detalhe.
4. **Encerramento.** Sob o [bloqueio da rodada](../../backend/src/main/java/dev/regressionlab/testmanagement/application/usecase/testrun/CloseTestRunUseCase.java), verificar pendências. Consultar os estados confirmados das importações sem bloquear suas linhas. A aplicação do worker bloqueia a importação antes da rodada. Evitar adquirir esses bloqueios em ordem inversa. O aceite de novo upload também usa o bloqueio da rodada.
5. **Decisão.** O instante de corte é a leitura dos estados sob o bloqueio. Se o worker aplicar primeiro, o fechamento verá os resultados. Se o fechamento vencer com trabalho ativo, gravará reprovação por `ACTIVE_IMPORTS` e uma aplicação posterior encontrará a rodada fechada. Uma mudança terminal sem alteração de itens depois do corte não reescreve a decisão.
6. **Persistência.** Gravar encerramento, parecer e autoria na mesma transação. Usar um único instante para `closedAt` e `evaluatedAt`. A unicidade por rodada protege contra duplicação. Uma rodada já encerrada conserva decisão ou condição legada. O parecer inclui revisão, referência, parâmetros, regra, valor observado, limite, motivo e casos regredidos. [Regras e fronteiras](../../specs/v0.5/018-quality-gates/spec.md)

## Migrações propostas

| Flyway | Desenho previsto | Atualização de V7 |
| --- | --- | --- |
| V8 | Contexto `trace_parent` opcional em `outbox_events`. | Valores legados nulos são aceitos. Sem alteração no corpo da mensagem. |
| V9 | Ator em `idempotency_records`, registro de efeitos confirmados, autoria do aceite e marca de instalação protegida. | Chaves antigas continuam válidas em demonstração com marcador legado. Em OIDC não há associação automática de chaves antigas a uma pessoa. |
| V10 | Revisões da política, ponteiro vigente, vínculo da rodada com revisão e referência, avaliação final única por `run_id` e índice de importações ativas por rodada. | Rodadas abertas recebem a revisão 1 sem referência. Encerradas antigas permanecem `LEGACY`. A carga de demonstração nova deve atribuir os vínculos compatíveis, sem inventar pareceres históricos. |

A implementação deverá verificar índices com dados representativos e manter as migrações V1 a V7 intactas. O modo protegido terá uma única instância da API nesta versão. Distribuição de sessões, segregação por organização e gestão própria de contas ficam para outra etapa.

[Planejamento](README.md) · [Contrato da API](../../specs/openapi.yaml) · [Migração e restauração](operations-plan.md)
