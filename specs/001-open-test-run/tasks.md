# 001 · Tarefas da primeira entrega

**Pré-requisito.** Fundação do repositório e dos projetos concluída. A estrutura do frontend pode avançar a partir das rotas e do contrato. Usar o protótipo do Replit para ajustar a interface antes da integração final da entrega.

| ID | Tarefa | Depende de | Evidência |
| --- | --- | --- | --- |
| T-101 | Criar os modelos `TestCase`, `TestRun` e `TestRunItem`, com status, limites da abertura e cópia dos dados. | F-01 | Testes de domínio de criação, cópia e ordem de itens. |
| T-102 | Criar a migração Flyway, mapeamentos JPA, repositórios, projeções de lista e carregamento idempotente da demo. | T-101 | PostgreSQL sobe em banco vazio, carrega os casos conhecidos e preserva os registros ao reiniciar. |
| T-103 | Implementar a transação de `OpenTestRunUseCase`, validação de disponibilidade e consultas de lista e detalhe. | T-101, T-102 | Integração com banco cobre rollback, ordem de itens e cópia dos dados. |
| T-104 | Implementar as quatro operações REST previstas no [plano da entrega](plan.md), paginação e tratamento de erros. | T-103 | MockMvc verifica payload, `201`, `Location`, erros documentados e conformidade com OpenAPI. |
| T-105 | Implementar lista de rodadas, formulário de abertura com seleção paginada e detalhe com resumo. | F-02, T-104 | Teste de componente verifica seleção entre páginas, formulário inválido e recuperação quando um caso fica indisponível. |
| T-106 | Integrar o ambiente de demonstração e rodar o fluxo no navegador e pela API. | F-03, T-105 | Os níveis previstos no plano de QA cobrem `AC-001-01` a `AC-001-06`. Para o histórico, um teste de integração altera os dados do catálogo diretamente enquanto a tela de edição é desenvolvida na entrega 002. |

[Plano geral de entrega](../../docs/delivery-plan.md) · [Cobertura de QA](../../docs/qa/test-plan.md)
