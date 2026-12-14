# Plano de testes da v0.5

**Matriz de aceite.** As execuções locais e as pendências estão no [registro de verificações](verification.md). Os relatórios devem identificar o commit, o ambiente e os dados usados.

## Dados e cenários

| Conjunto | Preparação | Finalidade |
| --- | --- | --- |
| V7 | Cópia da v0.4.0 com caso arquivado, rodada aberta e encerrada, tentativas manuais e automatizadas, chave confirmada e trabalho em retry. | Atualização, compatibilidade, restauração e histórico legado. |
| Identidade | Provedor de QA, leitor, duas pessoas testadoras, dois administradores, pessoa sem papel e clientes de serviço de leitura e execução. | Matriz por método, perda de permissão, sessão e autoria. |
| Parecer | Referência fechada de 20 casos com 19 aprovados. Candidata A repete a falha. B recupera o frete e reprova o cupom. C tem 18 aprovações e duas falhas. | A passa com falha persistente, B reprova por regressão e C por taxa quando avaliada sem referência. |
| Casos-limite | Um caso, 50 casos, todos bloqueados, uma pendência, mesmos títulos com IDs distintos e alterações em cada campo preservado. | Denominador vazio, limites de comparação e distinção entre mudança de escopo e regressão. |
| Mensageria | [JUnit de checkout](../../../specs/v0.3/examples/junit-checkout.xml), eventos V7 sem rastro, relógio de teste e barreiras de transação. | Publicação tardia, entrega duplicada, falha terminal e corridas no fechamento. |
| Desempenho | Massa separada do [plano de carga](load-test-plan.md). | Isolar latência, correção e custo do monitoramento. |

## Rastreabilidade

### 016 · Observabilidade

| Critério | Verificação | Evidência esperada |
| --- | --- | --- |
| AC-016-01 | Teste de integração e consulta do rastro de um upload em QA. | Ligações HTTP, outbox, publicação e consumo com IDs coerentes e duas aplicações. |
| AC-016-02 | Compose com broker parado, upload repetido e retomada. | Uma importação, prontidão da API e curva do atraso antes e após recuperação. |
| AC-016-03 | Worker pausado, retry futuro e falha final em cenários separados. | Série e transição de alerta correspondem à causa. Espera programada não dispara atraso vencido. |
| AC-016-04 | Interromper coleta, restaurar evento anterior à V8 e concluir o trabalho. | Uma aplicação e ACK após commit, ainda que não exista rastro anterior. |
| AC-016-05 | Injetar marcadores sintéticos em campos sensíveis e variar IDs. | Nenhum marcador em logs, rastros e artefatos. Quantidade de combinações de rótulos estável. |
| AC-016-06 | Perda de confirmação e redelivery após commit em RabbitMQ real. | Mais de uma entrega observada, sem duplicar tentativa ou conclusão. |

### 017 · Autenticação e permissões

| Critério | Verificação | Evidência esperada |
| --- | --- | --- |
| AC-017-01 | Inicializar web nos dois modos e consultar sessão e catálogo sem credenciais. | Acesso livre identificado no modo local. Sessão anônima e `401` de negócio no protegido. |
| AC-017-02 | Parametrizar a [matriz de permissões](../../../specs/v0.5/017-authentication-and-roles/spec.md) para todas as operações e recursos válidos e inexistentes. | Respostas corretas, inclusive `403` antes da consulta. Contagem de reservas, gravações e eventos inalterada na recusa. |
| AC-017-03 | Playwright com login, logout, expiração, CSRF, upload e troca de conta. | Cookies e rascunhos isolados, negação de gravação irregular e retorno interno seguro. |
| AC-017-04 | Integração com provedor real de QA e tokens de teste controlados. | Credencial correta, emissor, audiência, expiração, escopo e combinação de credenciais exercitados. |
| AC-017-05 | Duas identidades autorizadas disputam a mesma chave. Depois retirar a permissão da primeira e renovar a sessão. | Um efeito confirmado, replay do mesmo ator, `409` entre atores e `403` sem permissão. |
| AC-017-06 | Pausar o provedor, vencer o período de revalidação e iniciar a API protegida sem configuração. | Novas entradas indisponíveis, nenhuma queda para demonstração e trabalho aceito concluído. |
| AC-017-07 | Confirmar, reverter e reenviar uma operação. Atualizar uma base V7. | Um efeito auditado, ator correto, solicitação automatizada rastreável e legado preservado. |

### 018 · Quality gates

| Critério | Verificação | Evidência esperada |
| --- | --- | --- |
| AC-018-01 | Teste de domínio com 19/20, 18/20 e limiar editado. | Comparação por inteiros, limite inclusivo e decisão coerente com a regra. |
| AC-018-02 | Avaliar A e B com a mesma referência. | Taxas iguais, decisões diferentes e ID do cupom no relatório de B. |
| AC-018-03 | Todos bloqueados com tolerância alta e depois 19 aprovados com um bloqueado na política inicial. | Falha por ausência de conclusivos no primeiro caso e por bloqueio no segundo. |
| AC-018-04 | Exigir base em instalação vazia, omitir base, usar aberta, desconhecida, malformada e fechada sem sobreposição. | `409` na política prematura, `NOT_APPLICABLE` na omissão opcional, `422`, `404`, `400` e motivo explícito para zero pares. |
| AC-018-05 | Dois administradores usam o mesmo ETag. Abrir rodada antes e depois. Repetir a abertura original após a alteração e trocar a referência na mesma chave. | Uma revisão nova, `412` na concorrente e replay com vínculo original. Sem `If-Match`, a edição recebe `428`. Outra referência na mesma chave gera `409`. |
| AC-018-06 | Coordenar o worker, o registro manual e o encerramento com barreiras nas duas ordens. | Sem bloqueio circular ou leitura parcial. `409` com pendências. Trabalho ativo no corte reprova e impede resultado tardio. |
| AC-018-07 | Interromper a gravação do parecer antes do commit e simular perda da resposta depois do commit. | Reversão integral ou um único parecer final, data original e auditoria única. |
| AC-018-08 | Exercitar o [cliente de integração](../api-changes.md) com legado, prévia, erro, reprovação, resposta incompleta e aprovação final. | Saída `0` apenas para `FINAL / PASSED`, `1` para `FINAL / FAILED` e `2` para os demais cenários. |

### 019 · Carga

| Critério | Verificação | Evidência esperada |
| --- | --- | --- |
| AC-019-01 | Simular projeto ou marcador de ambiente incorreto sem fazer chamadas externas. | Falha de pré-condição e zero escritas. |
| AC-019-02 | Executar as três jornadas no perfil de PR. | 141 iterações, totais corretos e relatório sintético. |
| AC-019-03 | Rodar a referência com configuração e massa fixas. | 3.750 iterações por repetição e latência por operação. |
| AC-019-04 | Fornecer amostra insuficiente e cenário de gerador saturado. | Execução inválida identificada e impedida de aprovar. |
| AC-019-05 | Usar resultados controlados fora da meta, inconsistência de contagem e DLQ inesperada. | Sinal de falha em cada cenário com diagnóstico sanitizado. |
| AC-019-06 | Conferir pilotos, três repetições oficiais, restauração e limpeza. | Histórico de tentativas e variação por perfil, sem modificar volumes de outra instalação. |

### 020 · Interface

| Critério | Verificação | Evidência esperada |
| --- | --- | --- |
| AC-020-01 | Acessar URL direta com filtro antes e depois de entrar. | Retorno à mesma referência e identificação correta do modo. |
| AC-020-02 | Percorrer o produto nos três perfis. | Ações visíveis correspondem às permitidas pela API. |
| AC-020-03 | Expirar a sessão ao editar um caso e ao enviar JUnit. | Retomada consciente, sem envio silencioso, e descarte na troca de identidade. |
| AC-020-04 | Consultar prévia, ausência de dados, aviso de importação ativa e encerramento. | Mensagens e valores coincidem com o parecer da API. |
| AC-020-05 | Navegar do parecer à comparação e ao histórico. Inverter e imprimir. | Filtro e referência preservados na volta. Comparação exploratória identificada. |
| AC-020-06 | Testar teclado, 360 px, desktop, tema claro e escuro. | Sem rolagem horizontal, erros anunciados e retorno de foco após diálogos. |

## Verificações por etapa

| Momento | Conjunto obrigatório |
| --- | --- |
| Desenvolvimento | Domínio, ArchUnit, testes React e análise estática. Testes de contrato HTTP e de integração com banco e broker reais. |
| Pull request | Regressão da v0.4, validação do OpenAPI, Playwright em dois tamanhos, matriz de permissões, migração e teste curto com massa própria. |
| Candidato | Instalação limpa em cada combinação, diagnóstico de falhas, OIDC real de QA, restauração com broker vazio, retorno para V7 e três ensaios de carga válidos. |
| Entrega | Mesma revisão homologada, guias reproduzíveis, pacote verificável e histórico das evidências. |

A regressão cobre filtros, comparação livre, impressão, upload de 5 MiB, XML inválido, conflitos de revisão, perda de resposta, retries, DLQ e troca de IP pelo proxy. Conferir o limite anterior ao envio e a rejeição acima do limite. Manter a verificação de contratos anteriores no modo local.

Para aprovar a entrega, ligar cada ID ao nome do teste ou ao roteiro manual, ao resultado e ao artefato sanitizado. Falhas, critérios sem evidência e medições inválidas permanecem pendentes. Não publicar capturas de credenciais ou traces de login sem tratamento.

[Plano de entrega](../delivery-plan.md) · [Operação](../operations-plan.md) · [Planejamento](../README.md)
