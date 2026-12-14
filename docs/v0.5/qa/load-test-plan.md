# Plano de carga da v0.5

**Metas iniciais de desenvolvimento.** Veja as [medições locais](verification.md). Os limites iniciais servem para desenhar o ensaio, calibrar a infraestrutura e estabelecer critérios antes de medir um candidato.

## Ambiente e segurança da execução

- Reservar um projeto Compose exclusivo de QA, rede interna, volumes novos e dados sintéticos. O gerador recebe apenas o endereço fixo da web dessa composição, sem redirecionamento para outro destino. Confirmar o identificador do ambiente e a massa esperada antes de gravar.
- Usar autenticação de serviço com `rl.read` e `rl.execute` e dados pré-carregados por preparação própria de QA. Validar a obtenção e a renovação da credencial fora dos tempos de negócio. Falha de autenticação interrompe o ensaio e invalida a medição.
- Registrar commit, imagens, SO, processador, memória, cotas, armazenamento, versões de Java, PostgreSQL, RabbitMQ e k6, amostragem e intervalo de coleta. Proposta de referência em executor dedicado com 8 vCPU e 16 GiB, uma API, um worker e limite de 2 vCPU e 2 GiB para o gerador. Registrar consumo por serviço e disponibilidade real do executor.
- Partir de 500 casos e 100 rodadas encerradas de 20 itens, incluindo um par fixo comparável. Reservar os dois casos do [JUnit de exemplo](../../../specs/v0.3/examples/junit-checkout.xml) com referências correspondentes. Fixar política inicial, relógios sincronizados, broker estável e outbox sem pendências.
- Preparar e aquecer com dados identificados à parte. Fotografar os totais depois do aquecimento e antes da medição. Utilizar novos IDs e chaves em cada intenção. Reinicializar a massa antes de cada repetição.

## Jornadas independentes

| Jornada | Uma iteração | Oráculo de negócio |
| --- | --- | --- |
| Consulta | Buscar uma versão com `q`, comparar o par fixo e consultar um parecer conhecido. | A versão esperada está na lista. A comparação e o parecer correspondem à massa. |
| Execução manual | Abrir rodada de um caso, gravar aprovação com `If-Match`, encerrar e consultar o parecer. | Um item, uma tentativa, uma decisão `FINAL / PASSED`. |
| Importação | Abrir rodada com os dois casos vinculados, enviar o XML, consultar o processamento a cada 1 s por até 30 s, encerrar e ler o parecer. | Um trabalho por chave, dois aplicados, um ignorado, um sem vínculo, duas tentativas e `FINAL / FAILED` por taxa. |

A espera da importação termina na primeira leitura confirmando `COMPLETED`. Medir desde o início do upload, incluindo o intervalo de consulta. Registrar separadamente o tempo HTTP até `202` e, no servidor, o intervalo entre `submittedAt` e `finishedAt`. Erros, timeouts e estados inesperados entram no relatório mesmo quando não há duração final bem-sucedida.

## Perfis

As taxas são de **iterações**, cada uma com várias requisições. Usar o [modelo de taxa de chegada do k6](https://grafana.com/docs/k6/latest/using-k6/scenarios/executors/constant-arrival-rate/) com as três jornadas simultâneas. Reservar usuários virtuais por cenário antes de medir.

| Perfil | Aquecimento e janela medida | Consultas | Manuais | Importações | Limite de usuários virtuais por jornada |
| --- | --- | --- | --- | --- | --- |
| Curto em PR | 15 s e 60 s | 2/s, total 120 | 1/4 s, total 15 | 1/10 s, total 6 | 4, 4 e 4 |
| Referência da release | 60 s e 300 s | 10/s, total 3.000 | 2/s, total 600 | 1/2 s, total 150 | 20, 12 e 20 |

Permitir até 45 s para completar iterações iniciadas antes do fim da janela, sem iniciar outras. Depois, observar até 60 s de drenagem. Limitar a execução completa de uma repetição a 10 min. Interromper antecipadamente se houver perda de isolamento, erro de integridade, falha de credencial ou mais de 5% de erros inesperados por 30 s com ao menos 50 requisições. Guardar motivo e diagnóstico antes da limpeza.

O gerador interrompe o teste se detectar falha de autenticação ou resposta de negócio incorreta. Para monitorar os erros transitórios, cada usuário virtual informa apenas o instante e um sinal de sucesso ou erro. O processo controlador agrega a janela móvel global de 30 s e confere o total desses sinais com os contadores do k6. O verificador recusa amostras incompletas e aplica os limites por operação e as verificações de integridade.

## Aprovação do ensaio

| Indicador | Perfil curto | Perfil de referência |
| --- | --- | --- |
| Iterações e verificações funcionais | 141 concluídas e 100% das verificações corretas | 3.750 concluídas e 100% das verificações corretas |
| Iterações descartadas | Zero | Zero |
| Erros HTTP inesperados | Zero | Menos de 1% por grupo e nenhum efeito perdido |
| p95 de cada uma das três consultas | Informativo | Até 300 ms |
| p95 de abertura, resultado e fechamento, por operação | Informativo | Até 600 ms |
| p95 de upload até `202` | Informativo | Até 1.000 ms |
| p95 de upload até conclusão observada | Informativo | Até 10 s, sem timeout de 30 s |
| Drenagem | Até 60 s | Até 60 s |
| Incremento após aquecimento | 21 rodadas fechadas, 27 tentativas, 6 importações e 21 pareceres | 750 rodadas fechadas, 900 tentativas, 150 importações e 750 pareceres |

As verificações funcionais conferem o resultado de cada jornada. Uma leitura de acompanhamento que falha e se recupera dentro do prazo conta como erro HTTP, mesmo se a jornada terminar corretamente. Uma gravação com efeito desconhecido reprova o ensaio.

As contagens são diferenças em relação à fotografia inicial. Conferir também unicidade por importação e item, ausência de trabalho ativo, eventos vencidos, mensagens prontas ou em voo e novas entradas na DLQ. Não aprovar uma execução com dados de negócio incorretos mesmo com latências boas.

- **Aprovado.** Todas as condições do perfil foram satisfeitas. No teste curto, a latência é informativa por causa do tamanho da amostra e da variação dos executores.
- **Reprovado.** Houve falha funcional, violação de meta obrigatória ou drenagem incompleta. Um `202` rápido por si só não satisfaz o ensaio.
- **Inválido.** Gerador saturado, [iterações descartadas](https://grafana.com/docs/k6/latest/using-k6/scenarios/concepts/dropped-iterations/), massa errada, amostras incompletas ou infraestrutura fora da referência. Investigar se a causa está no gerador ou no serviço. Não contar como aprovação.

Aplicar [limiares do k6](https://grafana.com/docs/k6/latest/using-k6/thresholds/) e uma verificação de integridade separada. Resultados inválidos e reprovados encerram a verificação sem sucesso. Agrupar por jornada e nome estável da operação. O polling não entra no grupo de consultas de referência. Exigir amostras para todos os grupos e impedir que a ausência de uma métrica produza aprovação.

## Calibração e evidências

O workflow manual [Homologação de carga](../../../.github/workflows/qualification.yaml) executa os dois pilotos e as três medições em sequência na mesma máquina Ubuntu, com volumes novos em cada chamada. Selecione a revisão candidata e guarde o artefato `qualification-results` mesmo se uma etapa falhar. O arquivo `runner.txt` identifica o commit, a árvore de arquivos e os recursos disponíveis. A aprovação exige a revisão dos cinco resultados e do ambiente.

1. Antes de fixar os limites, realizar um piloto com a instrumentação desligada e outro com a coleta habilitada a 10%. Manter a mesma massa e recursos. Relatar o custo relativo de p95, CPU e memória.
2. Registrar os limites acordados e a justificativa de ajustes antes de qualificar a versão. Um resultado ruim não autoriza relaxar a meta no próprio ensaio.
3. Medir três repetições válidas com coleta habilitada e dados restaurados. Exigir aprovação das três. Preservar também as tentativas inválidas e os motivos de repetição. Informar mediana e pior p95 por operação, sem calcular média de percentis.
4. Publicar por execução um resumo legível e dados estruturados com versão, ambiente, duração, contagens, taxa efetiva, p50, p95, p99, erros, saturação, atraso da fila, integridade e decisão. Excluir tokens, cookies, dados pessoais, XML, URLs dinâmicas e corpos de resposta.

[Especificação 019](../../../specs/v0.5/019-load-testing/spec.md) · [Matriz de QA](test-plan.md)
