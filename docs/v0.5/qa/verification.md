# Verificações locais da v0.5

**13 de dezembro de 2026 · desenvolvimento na branch `feat/v0.5`**. Base `8043d0f` da v0.4.0, com alterações locais. Este registro reúne execuções de desenvolvimento em momentos diferentes. A qualificação da release exige repetir os testes no mesmo candidato, inclusive no CI.

## O que foi exercitado

| Verificação | Resultado local | Como conferir |
| --- | --- | --- |
| Java 21 e Maven | 33 testes unitários e 39 de integração passaram, sem exclusões | `./mvnw verify` em `backend`, com PostgreSQL e RabbitMQ via Testcontainers |
| React | 7 testes passaram. ESLint, compilação e validação do OpenAPI passaram | `npm test`, `npm run lint`, `npm run build` e `npm run lint:api` em `frontend` |
| Demonstração | 24 testes Playwright passaram em desktop e celular | `npm run test:e2e` em `frontend` |
| OIDC | 8 testes Playwright passaram com Keycloak real de laboratório | [Testes de acesso](../../../frontend/protected/access.spec.ts) e [guia de execução](../getting-started.md) |
| Utilitários | 5 testes Node passaram | [Cliente de CI](../../../qa/quality-gate.test.mjs) e [validação da carga](../../../qa/load/verification.test.mjs) |
| Recuperação | Troca do IP da API, broker indisponível, queda do banco na aplicação, recriação do broker e restauração passaram | [Roteiro Compose](../../../qa/verify-compose.mjs) em ambiente isolado |
| Observabilidade | Três alvos ativos, configuração aceita pelo `promtool` e seis regras carregadas | [Operação](../operations-plan.md) e [alertas](../../../ops/monitoring/alerts.yaml) |

Os 116 testes automatizados acima não incluem o ensaio k6 nem as verificações operacionais. Na base anterior haviam passado 63 testes Java, 7 de interface e 22 Playwright de demonstração.

### Parecer e interface

Com dados sintéticos, a primeira rodada encerrou com 19 de 20 casos aprovados. Na segunda, o frete se recuperou e a validação do cupom expirado passou a falhar. A taxa permaneceu em 95%. A regra `REGRESSIONS` identificou o caso novo e reprovou a segunda rodada. O cliente de integração devolveu `0` e `1` respectivamente. O relatório também foi inspecionado em [desktop](../../design/parecer-v05.png) e [celular de 360 px](../../design/parecer-v05-mobile.png).

- **AC-018-01 a 03**. `QualityGateEvaluatorTest` verificou o limite de 95%, 18/20, ausência de conclusivos, bloqueio, regressão e falta de pares comparáveis.
- **AC-018-04 a 07**. `RegressionLabApiIT` exercitou vínculo da referência, conflitos de chave, falta de `If-Match`, revisão antiga, política fixada na abertura, importação ainda ativa, rollback e nova chamada de encerramento. A decisão persistida e a auditoria de fechamento permaneceram únicas.
- **AC-018-08**. O cliente recusou prévia, legado, identificador divergente e respostas incompletas. Aceitou apenas aprovação final consistente.
- **AC-020-01 a 06**. Playwright verificou retorno à URL com consulta, visibilidade por perfil, reautenticação, edição concorrente da política, referência, comparação, impressão e navegação por teclado. A retomada foi testada no formulário de abertura de rodada. Ainda falta repetir a expiração durante o envio do XML e a edição de caso.

### Acesso, dados e recuperação

- **AC-017-01 a 05**. A matriz HTTP exercitou leitura e escrita nas rotas de negócio com acesso anônimo, `guest`, `viewer`, `tester`, `admin` e os serviços `rl-reader` e `rl-ci`. Incluiu alvos ausentes e entradas incompletas para verificar autorização antes da validação. Foram validados CSRF, saída, conflito entre atores, replay do mesmo ator, JWT com emissor ou audiência incompatível e rejeição de credenciais simultâneas. A troca de conta descartou o rascunho sem gravá-lo.
- **AC-017-06**. A API recusou o modo livre sobre uma base marcada como protegida. Em uma cópia iniciada com o provedor indisponível, `GET /api/v1/session` retornou `503 IDENTITY_UNAVAILABLE`, a consulta anônima de rodadas retornou `401` e o worker concluiu um trabalho previamente aceito, aplicando dois resultados em um processamento. A perda da sessão no navegador foi induzida pela remoção dos cookies. Resta exercitar a queda do provedor com sessão ativa até a revalidação de cinco minutos e a perda de permissão no provedor.
- **AC-017-07 e migração**. Uma cópia V7 de QA continha 25 rodadas, incluindo uma importação pendente. Após V8 a V10, 11 rodadas encerradas conservaram `NOT_EVALUATED` e 14 abertas receberam `PENDING`. A importação gerou duas tentativas de resultado e a outbox drenou. Duas chaves antigas permitiram replay. O retorno foi testado com as imagens da v0.4.0 e a cópia V7 em outro volume, preservando os replays e o trabalho anterior à migração.
- **AC-016-01 a 06**. O Tempo recebeu a requisição de upload, a publicação da outbox e o consumo com o mesmo `traceId` e três spans distintos em um ensaio com amostragem de 100%. O broker expôs as séries por fila. `ImportMessagingIT` cobriu perda de confirmação, reentrega após commit e DLQ. A restauração em volume novo com broker vazio preservou histórico, replay e retomada do processamento. A troca de IP foi absorvida pelo proxy em 0,90 s após a API ficar saudável. A coleta desativada não impediu a demonstração nem a retomada de um evento anterior à V8.

Essas evidências são parciais para a [matriz de aceite](test-plan.md). Faltam, em especial, registrar o disparo e a recuperação temporal de cada alerta, interromper a coleta durante processamento e verificar marcadores de privacidade e cardinalidade de ponta a ponta. O carregamento de uma regra é uma verificação de configuração.

## Desempenho

**AC-019-01 a 06**. Cada execução criou uma rede interna, volumes próprios, 500 casos e 100 rodadas de 20 itens. As contagens abaixo excluem preparação e aquecimento. Os relatórios JSON em `qa/load/results` ficam fora do Git. Os nomes das execuções permitem localizar os arquivos na estação usada.

### Pilotos

O primeiro piloto (`rlqa-fd01c2b4ab241bb8`) falhou com 143 iterações para 141 esperadas. O agendamento incluía o primeiro instante da janela seguinte. Ajustamos o fim do agendamento entre os dois últimos instantes, mantendo as taxas e os limites. Os pilotos seguintes, `rlqa-7f0ad2bca4ec50aa` e `rlqa-b25011eab5dea80b`, passaram na integridade, mas ainda não registravam amostras de recursos. A comparação usa as repetições com a coleta de recursos habilitada.

As repetições `rlqa-0cfcfd6aee80f994` e `rlqa-371d8a30c5b34ffc` concluíram, cada uma, 120 consultas, 15 execuções manuais e 6 importações. Ambas tiveram 606 verificações corretas, nenhum descarte e nenhum erro HTTP inesperado. Cada banco registrou 21 encerramentos, 27 tentativas, 6 trabalhos concluídos e 21 pareceres.

| Indicador | Sem monitoramento | Com monitoramento e 10% de amostragem |
| --- | ---: | ---: |
| p95 da busca | 19,94 ms | 18,88 ms |
| p95 da comparação | 14,55 ms | 14,91 ms |
| p95 do parecer conhecido | 12,47 ms | 12,87 ms |
| p95 da abertura | 28,48 ms | 22,62 ms |
| p95 do resultado | 23,38 ms | 20,50 ms |
| p95 do fechamento | 16,00 ms | 13,86 ms |
| p95 do aceite do XML | 40,39 ms | 17,14 ms |
| p95 da conclusão observada | 1.050 ms | 1.026,50 ms |
| CPU média amostrada da API / worker | 21,68% / 0,22% | 11,17% / 2,70% |
| Memória média da API / worker | 383,80 / 308,62 MiB | 395,93 / 330,98 MiB |
| Verificação de drenagem | 1,467 s | 1,138 s |

As quatro leituras por serviço indicaram 34,49 MiB a mais na soma da API e do worker com a coleta ligada, além de aproximadamente 172 MiB para Grafana, Prometheus e Tempo. Houve outras tarefas de desenvolvimento no mesmo host. Uma execução de cada perfil com seis uploads fornece uma verificação funcional e uma observação inicial de recursos. A estimativa do custo da telemetria requer repetições em executor dedicado.

### Uma execução local do perfil de referência

`rlqa-d15579cbedf7241e` · Docker Desktop x86-64 compartilhado, 16 CPUs lógicas e 15,18 GiB disponíveis ao motor. Java 21, PostgreSQL 18.7, RabbitMQ 4.3.8, Keycloak 26.6.2, k6 1.6.1 limitado a 2 CPUs e 2 GiB. Diagnóstico habilitado, amostragem de rastros de 10%, recursos observados a cada 15 s. Aquecimento de 60 s e janela de 300 s.

- 3.000 jornadas de consulta, 600 manuais e 150 importações. Foram 12.206 requisições HTTP e 16.259 verificações do k6, sem falhas, descartes nem erros HTTP inesperados.
- 750 rodadas encerradas, 900 tentativas de resultado, 150 importações concluídas e 750 pareceres. As 600 aprovações manuais e as 150 reprovações previstas pelo JUnit coincidiram com o banco. A fila de processamento e a DLQ terminaram vazias. A verificação de drenagem levou 1,893 s.
- Em 20 coletas, o maior atraso vencido observado na outbox foi 110 ms. Os picos observados de memória da API e do worker foram 456,1 e 346,3 MiB. O gerador apareceu em 19 coletas, com pico observado de 13,65% de CPU e 39,54 MiB.

| Operação | Amostras | p50 em ms | p95 em ms | p99 em ms |
| --- | ---: | ---: | ---: | ---: |
| Busca | 3.000 | 7,02 | 18,72 | 30,49 |
| Comparação | 3.000 | 4,12 | 13,14 | 24,16 |
| Parecer conhecido | 3.000 | 3,91 | 12,68 | 21,07 |
| Abertura | 750 | 11,50 | 37,17 | 54,17 |
| Registro manual | 600 | 8,98 | 28,65 | 41,75 |
| Fechamento | 750 | 7,76 | 24,43 | 44,46 |
| Upload até HTTP 202 | 150 | 9,90 | 29,94 | 37,85 |
| Upload até conclusão observada | 150 | 1.017 | 1.042 | 1.556,58 |
| Consulta de processamento | 152 | 4,19 | 15,67 | 23,90 |
| Parecer após encerramento | 750 | 4,69 | 14,49 | 23,92 |

O tempo até a conclusão inclui consultas a cada segundo. A execução atingiu as metas locais e ocorreu antes dos últimos ajustes na consulta de disponibilidade para login, na interface e no verificador dos ensaios. A carga usou credenciais de serviço. Os números descrevem a estação durante o desenvolvimento.

## Pendências registradas no desenvolvimento

O [relatório anexo à v0.5.0](https://github.com/macielcr7/regression-lab/releases/tag/v0.5.0) reúne a verificação do candidato e os resultados dos ensaios em executor exclusivo.

1. Fixar o candidato e executar a esteira no GitHub, a [matriz de testes](test-plan.md) e os ensaios operacionais pendentes na mesma revisão.
2. Registrar em executor dedicado os pilotos e três repetições válidas com monitoramento. Publicar mediana e pior p95 por operação, dados do ambiente, histórico completo de tentativas e evidências de integridade conforme o [plano de carga](load-test-plan.md).
3. Repetir a atualização e a restauração com o pacote candidato, revisar os artefatos sanitizados e obter autorização de publicação.

[Como executar](../getting-started.md) · [Operação e recuperação](../operations-plan.md) · [Escopo da v0.5](../README.md)
