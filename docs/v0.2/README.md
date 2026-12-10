# Regression Lab · Planejamento da v0.2

**Versão 0.2.0. Planejamento aprovado.**

A v0.2 protege gravações contra sobrescrita e duplicação, devolve erros de entrada, recupera o acesso à API após a recriação do contêiner e preserva cada tentativa de execução de um item. A atualização funciona em uma instalação nova e em um banco utilizado na v0.1.0.

## Escopo

| Entrega | Resultado esperado |
| --- | --- |
| [005 · Proteger edições desatualizadas](../../specs/v0.2/005-conditional-writes/spec.md) | Uma aba com uma versão antiga do caso ou do resultado recebe um conflito e mantém o rascunho para revisão. |
| [006 · Reenviar gravações sem duplicar](../../specs/v0.2/006-idempotent-writes/spec.md) | Repetir a mesma operação após perda da resposta recupera a gravação original. |
| [007 · Validar texto antes da persistência](../../specs/v0.2/007-text-validation/spec.md) | Texto inválido gera erro no campo de entrada e deixa os dados gravados íntegros. |
| [008 · Recuperar o acesso à API](../../specs/v0.2/008-proxy-recovery/spec.md) | O proxy volta a responder depois da troca do IP interno da API. |
| [009 · Preservar o histórico de tentativas](../../specs/v0.2/009-attempt-history/spec.md) | Reexecuções preservam o que ocorreu em cada tentativa. O último resultado continua determinando o resumo. |

## Decisões da versão

| Decisão | Comportamento |
| --- | --- |
| Compatibilidade | Manter os caminhos `/api/v1` e os campos existentes nas consultas. A v0.2 passa a exigir cabeçalhos em gravações específicas. O guia da versão orienta quem usa scripts ou clientes HTTP da v0.1.0. |
| Nova tentativa | A gravação continua em `PUT .../result`. Cada novo envio intencional acrescenta um registro. A consulta adicional `GET .../attempts` lista o histórico paginado por item. |
| Dados anteriores | O último resultado de um item da v0.1.0 vira uma tentativa identificada como migrada. Observação, data e conteúdo do caso usado na execução são preservados. |
| Uso | A instalação continua local em Docker Compose. O defeito é referenciado por uma URL opcional na tentativa. |
| Qualidade da entrega | O CI passa a validar respostas HTTP pelo contrato, atualizar um banco v0.1.0 de teste e recriar a API com outro IP. |

## Documentação

| Documento | Conteúdo |
| --- | --- |
| [Plano de entrega](delivery-plan.md) | Ordem de execução, tarefas, dependências e critérios de conclusão. |
| [Arquitetura e migração](architecture.md) | Transações, revisões, idempotência, modelo de tentativas e atualização do banco. |
| [Contrato OpenAPI](../../specs/openapi.yaml) | Rotas, cabeçalhos, estados, paginação e erros da v0.2. |
| [Plano de testes](qa/test-plan.md) | Critérios ligados a verificações de domínio, API, PostgreSQL e navegador. |
| [Guia operacional e de migração](operations-plan.md) | Atualização, diagnóstico, backup, restauração e adaptação de clientes HTTP. |

## Critério de entrega

Uma instalação atualizada mantém casos, rodadas e resultados anteriores. Um QA consegue repetir uma abertura após perder a resposta, detectar uma edição desatualizada e consultar uma reprovação seguida de aprovação. O CI comprova os quatro cenários de robustez, a atualização dos dados e o fluxo de tentativas. O material para testers inclui os exemplos de API e o procedimento de recuperação verificado.
