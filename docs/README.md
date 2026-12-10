# Regression Lab

**Documentação da versão `v0.2.0`**

O Regression Lab é uma ferramenta de regressão manual por versão. Um QA mantém um catálogo de casos, seleciona quais executar em uma rodada, registra os resultados e consulta o histórico com as instruções usadas naquela execução. A edição de demonstração em Docker Compose permite que outros QAs pratiquem testes de interface, de API e de automação.

## v0.2.0

| Documento | Conteúdo |
| --- | --- |
| [Planejamento da v0.2](v0.2/README.md) e [plano de entrega](v0.2/delivery-plan.md) | Especificações 005 a 009, dependências e evidências por tarefa. |
| [Arquitetura e migração](v0.2/architecture.md) | Revisões, transações, chaves de idempotência e tentativas. |
| [Plano de testes](v0.2/qa/test-plan.md) | Matriz de aceitação, reproduções da v0.1.0 e execução em instância isolada. |
| [Guia operacional e de migração](v0.2/operations-plan.md) | Configuração, adaptação de clientes HTTP, atualização, backup, restauração e diagnóstico. |
| [Contrato OpenAPI](../specs/openapi.yaml) | Rotas, cabeçalhos, esquemas, erros e exemplos da API REST. |

## Funcionalidades da v0.1.0

| Entrega | O que o QA consegue fazer |
| --- | --- |
| [001 · Abrir uma rodada](../specs/001-open-test-run/spec.md) | Selecionar casos ativos, abrir uma rodada para uma versão e consultar a lista e o detalhe da rodada. |
| [002 · Manter o catálogo](../specs/002-maintain-test-cases/spec.md) | Cadastrar, editar, arquivar e consultar casos. |
| [003 · Registrar resultados](../specs/003-record-test-results/spec.md) | Aprovar, reprovar ou bloquear itens, registrar observações e acompanhar o progresso. |
| [004 · Encerrar e consultar o histórico](../specs/004-close-and-review-test-runs/spec.md) | Encerrar rodadas com todos os itens resolvidos e consultar seus resultados históricos. |

## Decisões da versão

| Tema | Decisão |
| --- | --- |
| Uso | Instalação local, com acesso direto, um catálogo compartilhado na instalação e identificação de versões por um rótulo livre, como `v1.2.0`. |
| Histórico | A rodada guarda uma cópia do título, dos passos e do resultado esperado de cada caso. Arquivar um caso o retira da seleção de novas rodadas. |
| Resultados | Reprovação e bloqueio exigem observação. Enquanto a rodada estiver aberta, cada reexecução registra uma nova tentativa. O encerramento exige um resultado para cada item. |
| Arquitetura | Um monorepo com `backend/` em Java e Spring Boot e `frontend/` em React e TypeScript. PostgreSQL, Flyway e Docker Compose completam a execução local. |
| Convenções | Código e contratos em inglês. Interface, guia e cenários de QA em português. Um contexto `testmanagement`, com classes Java nomeadas pelo papel que exercem. |
| Interface | Os [fluxos da interface](design/interaction-flows.md) descrevem as telas, a navegação e os estados de cada operação. |
| Distribuição | Código público sob licença MIT e demonstração local com Docker Compose. |

## Documentos da primeira entrega

| Documento | Conteúdo |
| --- | --- |
| [Plano de entrega](delivery-plan.md) | Ordem de execução, dependências, tarefas da fundação ao empacotamento e critérios de conclusão. |
| [Arquitetura e convenções](architecture.md) | Fronteiras dos pacotes Java, modelo de dados, transações e estrutura React. |
| [Plano da primeira entrega](../specs/001-open-test-run/plan.md) e [tarefas](../specs/001-open-test-run/tasks.md) | Implementação de ponta a ponta da abertura de uma rodada com casos de demonstração. |
| [Plano de testes](qa/test-plan.md) | Cobertura dos critérios de aceitação, roteiro manual reproduzível e verificação da versão. |

## Critério de entrega

Em uma cópia limpa do repositório, outro QA consegue subir a edição de demonstração, abrir uma rodada no navegador, registrar resultados, encerrá-la e consultar o mesmo histórico pela API. O README orienta a execução no Windows e em Linux/macOS, aponta para o OpenAPI e inclui um roteiro de teste. A integração contínua verifica arquitetura, backend, frontend e o fluxo completo.
