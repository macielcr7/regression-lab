# Plano de entrega

**Marco final.** A versão `v0.1.0` fica pronta para o mantenedor publicar no GitHub quando uma pessoa reproduzir a rodada de demonstração em uma cópia limpa e todas as verificações do CI passarem.

## Ordem de execução

| Etapa | Resultado verificável |
| --- | --- |
| Fundação e design | Estrutura local, build e integração contínua iniciados. Briefing aprovado para envio ao Replit e revisão de navegação e estados das telas. |
| Abertura de rodada | Um QA consegue criar e reabrir uma rodada com casos de exemplo no navegador e pela API. |
| Catálogo | Um QA mantém seus próprios casos e vê as alterações nas próximas rodadas. Rodadas anteriores mostram os dados usados na abertura. |
| Resultados | Um QA salva e corrige resultados de itens e acompanha os totais. |
| Encerramento e histórico | Um QA encerra rodadas completas e consulta o histórico em modo de leitura. |
| Empacotamento | A aplicação em Compose, o CI, o contrato e o guia do testador são verificados a partir de uma cópia limpa. |

A aprovação deste plano libera o início da fundação e o envio do briefing ao Replit. Os critérios funcionais são revisados na mesma mudança que os implementa. Se uma regra mudar, atualizar primeiro a especificação e o contrato afetados e então alinhar o teste e a implementação.

## Fundação e design

| ID | Tarefa | Verificação |
| --- | --- | --- |
| F-01 | Inicializar o Git local e criar o backend, Maven Wrapper, configuração Spring, convenções de pacotes e verificações de fronteira com ArchUnit. | Build do backend e verificações de arquitetura executam com Java 21. |
| F-02 | Criar o frontend React/TypeScript, rotas, cliente HTTP, lint e configuração de testes. | Instalação pelo lockfile, testes de componentes e build estático concluem. |
| F-03 | Iniciar Compose, imagens, proxy local, health checks, configuração do PostgreSQL e CI de validação. | Ambiente limpo sobe com banco, backend e frontend e a SPA carrega nas rotas internas. |
| D-01 | Enviar o [briefing](design/replit-brief.md) ao Replit em modo de protótipo de design, após a aprovação. | Prévia vinculada ao trabalho de design e navegável quando o Replit concluir. |
| D-02 | Conferir na prévia as rotas, estados, mensagens e acessibilidade do briefing. Registrar os ajustes visuais para o React. | Cada fluxo tem referência de layout e estados de interface antes do acabamento visual. |

`F-01` e `F-02` estabelecem os pontos de entrada. `F-03` usa os dois projetos. `D-01` pode avançar junto à fundação, e `D-02` acompanha o retorno do Replit.

## 001 · Abrir uma rodada

Executar [T-101 a T-106](../specs/001-open-test-run/tasks.md). A especificação começa com seleção de casos ativos da demonstração, consulta de rodadas, criação e detalhe. O marco termina com a reprodução do fluxo no navegador e pela API.

## 002 · Manter o catálogo

| ID | Tarefa | Depende de | Verificação |
| --- | --- | --- | --- |
| T-201 | Implementar criação, edição, consulta individual e arquivamento de casos, com regras do domínio e persistência transacional. | T-102 | Casos válidos entram no catálogo. Edição e arquivamento respeitam estado e concorrência. |
| T-202 | Expor rotas, filtro de arquivados, paginação e erros do catálogo. | T-201, T-104 | Respostas seguem os esquemas e códigos do OpenAPI. |
| T-203 | Construir a lista de ativos e arquivados, formulário de passos, edição e confirmação de arquivamento. | T-202, F-02 | Um QA cria, edita e arquiva um caso pelo navegador. |
| T-204 | Verificar histórico, próxima rodada e corrida entre abertura e arquivamento. | T-106, T-203 | Todos os critérios `AC-002-01` a `AC-002-07` passam. |

[Especificação do catálogo](../specs/002-maintain-test-cases/spec.md)

## 003 · Registrar resultados

| ID | Tarefa | Depende de | Verificação |
| --- | --- | --- | --- |
| T-301 | Implementar a regra de observação, atualização de status, data e resumo. | T-103 | Testes de domínio verificam pendência inicial, gravação, correção e repetição. |
| T-302 | Gravar pelo repositório com bloqueio da rodada e expor o endpoint de resultado. | T-301, T-104 | Integração verifica erros de referência, observação obrigatória e a resposta com o novo resumo. |
| T-303 | Integrar o editor de resultado ao detalhe da rodada e atualizar os indicadores. | T-302, T-105 | Fluxo de navegador cobre erro de observação, correção e progresso. |
| T-304 | Verificar critérios de gravação e registrar o cenário de escrita após o encerramento para execução em T-404. | T-303 | `AC-003-01` a `AC-003-05` passam. `AC-003-06` é exercitado com o encerramento. |

[Especificação dos resultados](../specs/003-record-test-results/spec.md)

## 004 · Encerrar e consultar o histórico

| ID | Tarefa | Depende de | Verificação |
| --- | --- | --- | --- |
| T-401 | Implementar encerramento com verificação de pendências, data e repetição idempotente. | T-302 | Testes de domínio verificam as transições e a preservação da data original. |
| T-402 | Expor a rota de encerramento com o mesmo bloqueio usado para gravar resultados. | T-401 | Um teste com transações concorrentes reproduz as ordens de gravação descritas na especificação. |
| T-403 | Habilitar o encerramento na tela e a consulta no filtro de encerradas, com o detalhe em modo de leitura. | T-402, T-303 | Navegação e estado da rodada correspondem à API após o recarregamento. |
| T-404 | Rodar o fluxo completo do catálogo ao histórico, incluindo tentativa de gravar em rodada encerrada. | T-204, T-304, T-403 | `AC-004-01` a `AC-004-05` e `AC-003-06` passam. |

[Especificação do histórico](../specs/004-close-and-review-test-runs/spec.md)

## Empacotamento e entrega

| ID | Tarefa | Depende de | Verificação |
| --- | --- | --- | --- |
| R-01 | Fechar o Compose de demonstração, configurar a porta em loopback e conferir inicialização, volume e logs. | T-404, F-03 | Instalação limpa carrega os casos de demonstração e a reinicialização conserva o histórico. |
| R-02 | Completar o CI com validação do OpenAPI, Java e banco, lint e build do React e fluxo Playwright com serviços descartáveis. | T-404, F-03 | Workflow completo conclui e anexa o relatório de testes. |
| R-03 | Escrever o README do produto com comandos de execução, exemplos de API, roteiro para QAs, mapa da arquitetura e licença aprovada. | R-01 | Outra pessoa consegue encontrar e executar o roteiro apenas pelo conteúdo do repo. |
| R-04 | Rodar a verificação em uma cópia limpa, conferir os links, revisar a interface e o diff e preparar as notas da versão `v0.1.0`. | D-02, R-01, R-02, R-03 | Evidências da verificação acompanham a entrega ao mantenedor para publicação. |

### Definição de concluído

- As quatro especificações têm os critérios de aceitação verificados e as respostas da API correspondem ao contrato.
- O fluxo completo funciona no navegador por teclado e em tela estreita e é reproduzível pela API.
- O CI executa as verificações de arquitetura, código, contrato e Docker em uma instalação limpa.
- O repositório contém instruções para Windows e Linux/macOS, exemplos de uso, dados sintéticos de demonstração e notas da versão.

[Plano de testes](qa/test-plan.md) · [Arquitetura](architecture.md)
