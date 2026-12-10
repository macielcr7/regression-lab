# Plano de entrega da v0.2

O plano aprovado organiza requisitos, contrato, código e testes no mesmo conjunto de mudanças. A matriz liga cada critério à sua evidência no [plano de testes](qa/test-plan.md).

## Sequência

| Etapa | Resultado verificável |
| --- | --- |
| Fundação | As reproduções da versão atual e o conjunto de dados V1 estão definidos como base de regressão. |
| Gravação condicional e validação | O catálogo detecta revisões antigas. Entradas inválidas viram erros de campo antes de persistir. |
| Idempotência | Criações simultâneas ou repetições após perda da resposta gravam uma vez. |
| Recuperação do proxy | O mesmo contêiner web volta a encaminhar a API após mudança de IP. Pode ser verificado junto às primeiras entregas. |
| Histórico de tentativas | A rodada atual mostra o último resultado e cada tentativa continua consultável, inclusive após migração. |
| Verificação e entrega | Atualização, recuperação, documentação pública e resposta HTTP verificadas por quem parte da versão anterior. |

## Fundação

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| F-01 | Registrar as quatro reproduções da v0.1.0, preparar dados V1 sintéticos e alinhar os critérios de aceitação à proposta aprovada. | Aprovação do plano | Casos de regressão reproduzíveis em instância própria e dados restauráveis. |
| F-02 | Definir o validador de resposta de OpenAPI para os testes de integração e os cenários representativos da API existente. | F-01 | O teste sinaliza divergência de status, cabeçalho ou esquema. |

## 005 · Gravação condicional

Executar [T-501 a T-503](../../specs/v0.2/005-conditional-writes/tasks.md). A primeira entrega verifica revisão e conflito no catálogo. A revisão do resultado entra com T-903 e T-904.

## 006 · Gravações idempotentes

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-601 | Criar a migração V3, a porta e o adaptador que reservam chaves na mesma transação. | T-501 | Duas chamadas iguais convergem para uma gravação. Rollback libera a reserva. |
| T-602 | Integrar a reserva à criação de casos e rodadas, com identificação do replay e tempo limite. | T-601, T-701 | Código, cabeçalhos, ID e estado do replay correspondem ao contrato. |
| T-603 | Reutilizar a chave quando um formulário de criação precisa reenviar a mesma operação. | T-602 | Cenário de resposta perdida no navegador produz uma única criação. |

[Especificação de idempotência](../../specs/v0.2/006-idempotent-writes/spec.md)

## 007 · Validação de texto

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-701 | Aplicar a validação e normalização nos campos recebidos e preservar os textos nas consultas. | F-01 | Entradas inválidas retornam o erro de campo e o cenário V1 continua legível. |
| T-702 | Mapear os erros para os controles do React e validar URL de defeito quando o formulário de tentativa estiver disponível. | T-701, T-904 | Campo e mensagem estão associados no navegador e na API. |

[Especificação de texto](../../specs/v0.2/007-text-validation/spec.md)

## 008 · Recuperação do proxy

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-801 | Usar resolução dinâmica do backend no Nginx e conservar caminhos, consulta e cabeçalhos HTTP. | F-01 | Configuração passa na validação do Nginx e atende o fluxo de API. |
| T-802 | Executar teste de recriação com IP distinto e o mesmo processo web. | T-801 | Proxy volta a `200` em 20 segundos e a rodada continua acessível. |
| T-803 | Conferir mensagem recuperável e retomada de gravação na interface. | T-802, T-603 | Perda temporária da resposta preserva o formulário e a chave. |

[Especificação do proxy](../../specs/v0.2/008-proxy-recovery/spec.md)

## 009 · Histórico de tentativas

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| T-901 | Criar a migração V4, materializar a tentativa inicial dos resultados da v0.1.0 e adicionar a projeção de contagem. | T-601 | Banco atualizado mantém os resultados registrados, as datas e os itens pendentes. |
| T-902 | Implementar o registro no domínio e a consulta paginada de tentativas por rodada e item. | T-901 | Identificação e ordenação são estáveis. O resumo usa o resultado de cada item. |
| T-903 | Integrar gravação de tentativa, fechamento, revisão esperada, reserva idempotente e respostas HTTP. | T-502, T-602, T-902, F-02 | Testes cobrem atomicidade, conflito por item, replay e rodada fechada. |
| T-904 | Expor as ações e a lista de tentativas no React, com observação e referência de defeito. | T-503, T-903 | O fluxo falha, reexecuta, encerra a rodada e mantém o histórico consultável. |

[Especificação de tentativas](../../specs/v0.2/009-attempt-history/spec.md)

## Documentação e entrega

| ID | Tarefa | Depende de | Evidência esperada |
| --- | --- | --- | --- |
| R-01 | Escrever o guia operacional e de migração do cliente HTTP. Atualizar README, roteiro de QA e notas da versão com o contrato aprovado. | T-702, T-803, T-904 | Um tester consegue migrar scripts, diagnosticar uma falha e executar backup e restauração seguindo o guia. |
| R-02 | Executar a matriz de testes, o contrato sobre respostas reais, o upgrade de V1 e a recuperação do proxy no CI. | T-702, T-803, T-904 | Relatórios associam cada critério ao teste que o verifica. |
| R-03 | Rodar cópia limpa, atualização e ensaio de recuperação. Promover o contrato da v0.2 junto à implementação e registrar a versão. | R-01, R-02 | Documentação e resultados públicos correspondem à versão entregue. |

[Plano de testes](qa/test-plan.md) · [Guia operacional e de migração](operations-plan.md)
