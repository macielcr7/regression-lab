# Regression Lab · Planejamento da v0.5

**Escopo aprovado · desenvolvimento local da v0.5.0.** A versão publicada continua sendo a [v0.4.0](https://github.com/macielcr7/regression-lab/releases/tag/v0.4.0). Veja [como executar](getting-started.md) e [o que foi validado](qa/verification.md).

## Resultado para quem testa

O QA precisa responder três perguntas antes de recomendar uma versão. **Quem pode executar a rodada? A candidata atende aos critérios da equipe? Se a importação demorar, em qual etapa está o atraso?** A v0.5 propõe responder às três e medir o custo desses fluxos sob carga.

No cenário de aceite proposto, a referência e a candidata têm 20 casos conclusivos, com uma reprovação em cada. A taxa de 95% se mantém. O frete se recupera e o cupom expirado passa a falhar. Com o limite de zero regressões, a rodada termina **encerrada** e a recomendação fica **reprovada**. O QA consegue abrir a tentativa que explica a decisão.

**Dimensão do plano.** Cinco especificações, 33 critérios de aceitação e 27 tarefas, incluindo preparação e homologação. A [estimativa por etapa](delivery-plan.md) soma 23 a 37 dias úteis de esforço para uma pessoa. A maior incerteza está na integração de identidade e na calibração dos testes de desempenho.

[Parecer no desktop](../design/parecer-v05.png) · [Parecer em 360 px](../design/parecer-v05-mobile.png)

## Escopo

| Entrega | Resultado esperado |
| --- | --- |
| [016 · Observabilidade](../../specs/v0.5/016-observability/spec.md) | Seguir uma importação do aceite HTTP ao worker. Distinguir espera programada, atraso de publicação, fila e falha final. |
| [017 · Autenticação e permissões](../../specs/v0.5/017-authentication-and-roles/spec.md) | Entrar com OpenID Connect, limitar ações por perfil e permitir que a automação use credenciais próprias. |
| [018 · Quality gates](../../specs/v0.5/018-quality-gates/spec.md) | Consultar uma prévia e obter uma decisão reproduzível no encerramento, com regras, medições e motivos. |
| [019 · Testes de carga](../../specs/v0.5/019-load-testing/spec.md) | Medir consultas, gravações e processamento de JUnit. Separar o tempo de aceite do tempo até a aplicação dos resultados. |
| [020 · Experiência de uso](../../specs/v0.5/020-access-and-gate-experience/spec.md) | Integrar sessão, permissões, política, evidências e diagnóstico às telas da v0.4 em desktop e celular. |

## Decisões aprovadas

| Tema | Proposta | Consequência |
| --- | --- | --- |
| Instalação | Manter a demonstração local de cinco serviços, identificada como acesso livre. Tornar o login obrigatório no modo protegido. | Uma instalação já protegida recusa reinício em modo livre. As integrações passam a precisar de credenciais ao ativar a proteção. |
| Identidade | Spring Security, OpenID Connect e Keycloak para a instalação protegida de referência. Perfis de leitura, teste e administração. | O provedor mantém as contas. O catálogo continua compartilhado. A automação recebe permissões específicas. |
| Regra inicial | Mínimo de 95% entre aprovados e reprovados, zero bloqueados e zero regressões quando houver referência. Referência opcional por padrão. | Sem referência, a comparação aparece como não aplicável. A equipe pode exigir uma referência encerrada para novas rodadas. |
| Encerramento | Fixar a política ao abrir e gravar o parecer no fechamento. Pendências impedem encerrar. | Sem pendências, encerrar com importação ativa reprova o parecer em definitivo. A tela recomenda aguardar. Só a aprovação final permite avançar na integração. |
| Operação | Prometheus, Grafana e rastreamento com OpenTelemetry e Tempo em conjunto opcional. | A instalação básica dispensa os serviços extras. A indisponibilidade da coleta não interrompe o produto. |
| Desempenho | Teste curto em cada PR e ensaio de referência com k6 antes da release. | As [metas de partida](qa/load-test-plan.md) precisam de calibração em ambiente identificado. Os pilotos locais estão separados da qualificação da release. |

## Documentação

| Documento | Conteúdo |
| --- | --- |
| [Plano de entrega](delivery-plan.md) | Ordem, dependências, responsáveis por área e evidência de conclusão. |
| [Arquitetura e migração](architecture.md) | Fronteiras Java e React, confiança, consistência, concorrência e propostas V8 a V10. |
| [Mudanças de API](api-changes.md) · [OpenAPI](../../specs/openapi.yaml) | Contrato da linha v0.5 e compatibilidade da demonstração. |
| [Plano de testes](qa/test-plan.md) · [Plano de carga](qa/load-test-plan.md) | Matriz de aceitação, conjuntos de dados, perfis, métricas e evidências. |
| [Guia operacional proposto](operations-plan.md) | Instalações, painéis, alertas, migração, contingências, restauração e retorno à versão anterior. |
| [Briefing de design](design-brief.md) | Fluxos, textos, permissões, estados e acessibilidade. |
| [Plano técnico inicial](../../specs/v0.5/016-observability/plan.md) · [Tarefas](../../specs/v0.5/016-observability/tasks.md) | Primeiro incremento da entrega. |

## Limites e critério de entrega

Ficam fora desta versão a gestão própria de senhas, múltiplas organizações, um editor de expressões arbitrárias, a liberação automática em produção, serviços externos de plantão e testes contra sistemas de terceiros.

A proposta estará atendida quando um QA reproduzir o exemplo acima com identidade e histórico, localizar a causa de um atraso e consultar a decisão pela API. A entrega também exige atualização e restauração a partir de V7, isolamento das credenciais, regressão da v0.4 e relatório de carga válido. A publicação exige autorização específica.
