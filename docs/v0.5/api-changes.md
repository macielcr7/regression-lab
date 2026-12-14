# Mudanças na API da v0.5

O [contrato em desenvolvimento](../../specs/openapi.yaml) preserva as 16 operações da [v0.4.0](https://github.com/macielcr7/regression-lab/blob/v0.4.0/specs/openapi.yaml) e acrescenta cinco. A publicação continua independente da revisão local.

## Operações novas

Todos os caminhos da tabela usam o prefixo `/api/v1`. As exigências de acesso da última coluna se aplicam ao modo protegido.

| Método e caminho | Resposta esperada | Acesso em OIDC |
| --- | --- | --- |
| `GET /session` | `200` com modo, estado de autenticação, perfil, referência da identidade e permissões. Sem sessão, devolve as permissões anônimas. | Público, com credencial opcional. |
| `POST /session/logout` | `204` encerra a sessão local do navegador. A sessão do provedor pode continuar ativa. | Sessão e CSRF. |
| `GET /quality-gate-policy` | `200` com parâmetros, revisão vigente e `ETag`. | `READ` |
| `PUT /quality-gate-policy` | `200` com a política resultante. Enviar os quatro parâmetros e o `If-Match` da última leitura. | `MANAGE_POLICY` |
| `GET /test-runs/{runId}/quality-gate` | `200` com fase, decisão, política aplicada, referência, contagens e razões. | `READ` |

A política exige `minPassPercent`, `maxBlocked`, `maxRegressions` e `requireBaseline`. Alterações valem para as próximas rodadas. Uma edição concorrente recebe `412` e requer nova leitura. A ausência de `If-Match` gera `428`. Exigir uma referência antes de existir uma rodada encerrada gera `409 GATE_BASELINE_UNAVAILABLE`.

## Migração dos clientes da v0.4

- **Demonstração local.** O modo `DEMO` mantém acesso livre e identifica essa condição na tela e em `GET /session`. O documento OpenAPI descreve a segurança do modo protegido. Ativar `OIDC` exige adaptar as integrações que hoje usam acesso anônimo.
- **Navegador.** A entrada usa `/auth/login` e `/auth/callback`, fora da API de negócio. Reconsultar a sessão sem cache depois do login. Usar o cookie `RL_SESSION` e enviar `X-CSRF-Token` nas gravações, inclusive no upload e na saída. O cabeçalho vem da resposta de sessão autenticada. Ao mudar `actorRef`, descartar rascunhos e chaves da conta anterior.
- **Automação.** Usar token Bearer com `rl.read` para consultar e acrescentar `rl.execute` para executar. O serviço não administra a política nem edita casos. Enviar apenas uma forma de credencial por requisição. A [matriz de permissões](../../specs/v0.5/017-authentication-and-roles/spec.md) detalha as operações.
- **Falhas e diagnóstico.** Tratar `401` como falta de autenticação válida, `403` como permissão insuficiente ou CSRF inválido e `503` de identidade como indisponibilidade temporária. Guardar o `X-Request-Id` da resposta para diagnóstico. Nunca copiar credenciais para o relatório.
- **Reenvios.** A API verifica permissão e identidade antes de devolver uma resposta anterior. A mesma chave com outro ator autorizado ou outro conteúdo produz `409 IDEMPOTENCY_KEY_REUSED`. Não gerar uma chave nova automaticamente após perder a resposta. Conferir o efeito da operação antes de tentar outra gravação.

## Abertura, encerramento e parecer

1. `POST /test-runs` passa a aceitar `gateBaselineId`. Quando a referência é opcional, omitir o campo ou enviar `null` preserva a identificação dos pedidos antigos. Uma referência informada integra o conteúdo da chave idempotente. ID malformado gera `400`, inexistente gera `404` e referência aberta ou obrigatória ausente gera `422`.
2. A listagem e o detalhe incluem `qualityGateDecision`. A rodada aberta usa `PENDING`. A consulta do parecer calcula a prévia com a revisão e a referência fixadas na abertura. O histórico encerrado antes da migração recebe `NOT_EVALUATED`.
3. `POST /test-runs/{runId}/close` mantém `409 TEST_RUN_PENDING_ITEMS` se faltarem resultados. Sem pendências, o fechamento grava a decisão mesmo quando uma regra reprova. Uma importação ativa nesse instante reprova a regra `ACTIVE_IMPORTS` definitivamente. A interface recomenda aguardar.
4. Consultar o parecer pelo ID da rodada. `rules` identifica cada regra por `code` e informa `status`, `observed`, `limit` e `reason`. Também há a quantidade de pares comparáveis e os IDs dos casos que regrediram. A [especificação 018](../../specs/v0.5/018-quality-gates/spec.md) define o cálculo.

**Exemplo para revisão.** A candidata repete os 19 acertos em 20 da referência. Um teste se recuperou e outro passou a falhar. `PASS_RATE` passa com 95%, mas `REGRESSIONS` observa 1 para um limite de 0. O parecer responde `200` com `FINAL / FAILED` e `ABOVE_LIMIT` na regra de regressões. O código HTTP indica que foi possível ler a decisão.

## Consumo em integração contínua

O [cliente de exemplo](../../ops/quality-gate.mjs) verifica a resposta e encerra com um dos códigos abaixo. Os códigos de saída pertencem ao cliente. A API continua usando HTTP.

| Resultado lido | Saída | Ação sugerida |
| --- | --- | --- |
| `FINAL / PASSED` | `0` | Permitir a próxima etapa da integração. |
| `FINAL / FAILED` | `1` | Bloquear e exibir as regras reprovadas. |
| `PREVIEW / PENDING` ou `LEGACY / NOT_EVALUATED` | `2` | Bloquear e informar que falta uma decisão final aplicável. |
| Erro HTTP, timeout, resposta incompleta ou combinação desconhecida | `2` | Bloquear, relatar a falha e preservar o código de diagnóstico disponível. |

A integração só avalia o parecer da rodada solicitada. Os [limites de desempenho](qa/load-test-plan.md) são verificados separadamente.

[Voltar ao planejamento](README.md) · [Arquitetura e migração](architecture.md)
