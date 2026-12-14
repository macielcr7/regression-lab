# Guia operacional da v0.5

Consulte os [comandos de execução](getting-started.md) e o [registro de verificações](qa/verification.md). A v0.4.0 continua seguindo o [guia em uso](../v0.3/operations-plan.md).

## Escolher a instalação

| Necessidade | Composição planejada | Confirmação de funcionamento |
| --- | --- | --- |
| Experimentar localmente | `compose.yaml` em `DEMO` com web em loopback. | Cinco serviços prontos, identificação de acesso livre e roteiro atual da v0.4 disponível. |
| Testar permissões | Base com `compose.auth.yaml` e provedor local de referência. | Login e saída de três perfis. Script com credencial de serviço consegue abrir uma rodada e ler o parecer. |
| Investigar um atraso | Acrescentar `compose.observability.yaml` a qualquer um dos modos. | Grafana apresenta dados da API, worker e broker. Uma importação sintética é localizável por correlação. |
| Comparar desempenho | Projeto de QA exclusivo, provedor de teste, dados descartáveis e `qa/compose.load.yaml`. | O [relatório](qa/load-test-plan.md) identifica versão, recursos disponíveis, taxas e amostras. |

A seleção do modo de autenticação fica separada de `REGRESSION_LAB_DEMO_ENABLED`, que hoje controla os dados de exemplo. A composição básica mantém o acesso local. Configuração vazia ou inválida fora do modo escolhido interrompe a ativação da API.

## Preparação da identidade

- Definir origem pública, emissor esperado, audiência, callback permitido e clientes distintos para navegador e automação. Provisionar os perfis no provedor e uma conta administrativa de recuperação. Validar o acesso administrativo antes da transição de uma instalação real.
- Gerar os segredos de cada ambiente fora do repositório. O provedor local de QA terá dados sintéticos e clientes descartáveis. Restringir a administração do provedor e o acesso ao Grafana. A sessão da aplicação não autoriza o operador a entrar nessas ferramentas.
- Na primeira ativação protegida validada, gravar a exigência de OIDC no banco. Se o provedor ou a configuração falharem depois disso, corrigir a configuração e recuperar o provedor. Não iniciar em modo livre com esse volume.
- Sessão local em memória com 30 minutos de inatividade e reautenticação por idade do token após 5 minutos. O provedor de referência limita a sessão SSO a 8 horas. A saída local invalida a sessão do produto. Um SSO ainda ativo pode permitir nova entrada. Explicitar essa diferença na interface.
- Revalidar os perfis humanos a cada 5 minutos no máximo, renovando a identidade ou solicitando novo login. Restringir a validade do token de serviço a 5 minutos no provedor de referência. Em urgência, revogar credenciais no provedor e invalidar as sessões locais. Os tokens autônomos já emitidos podem permanecer válidos até expirar.
- Durante falha do provedor, respeitar apenas identidades válidas dentro desses prazos. Login ou validação necessária e indisponível bloqueia o acesso afetado. O worker continua a tratar importações aceitas. Distinguir acesso negado de indisponibilidade nos logs sem registrar credenciais.

## Painéis e retenção

| Painel | Informação necessária | Pergunta respondida |
| --- | --- | --- |
| Serviço e banco | Disponibilidade por processo, taxa HTTP, p95 por rota normalizada, 4xx e 5xx separados, conexões ocupadas, espera pelo pool e uso de memória. | Qual operação mudou e há saturação local? |
| Importações | Aceite, tempo total, idade e atraso da outbox, mensagens prontas e em voo, consumidores, duração do worker, retries, rejeições, falhas e profundidade da DLQ. | O arquivo espera uma publicação, um consumidor ou uma nova tentativa? |

Coletar a cada 15 s no laboratório. Usar histogramas com faixas explícitas em torno dos limites de [carga](qa/load-test-plan.md). Obter profundidade das duas filas pelo monitoramento interno do [RabbitMQ](https://www.rabbitmq.com/docs/prometheus). Um `FAILED` registrado pode aguardar a publicação do aviso para a DLQ. Um envelope inválido também pode chegar à fila. Os dois contadores medem eventos diferentes.

- `regressionlab.imports.outbox.pending` e `regressionlab.imports.outbox.oldest.seconds` já incluem eventos futuros. Acrescentar atraso do evento não publicado com `availableAt` vencido há mais tempo, incluindo o tempo de backoff de publicação. Excluir o tempo anterior a `availableAt`. Manter zero quando nenhum evento venceu.
- Para os estados do banco, distinguir fotografia de estoque de fluxo de eventos. Usar uma única fonte por instalação para os totais em banco. Observar o custo das consultas de coleta. Ausência de amostra aparece como **Sem dados**.
- Permitir em séries apenas serviço, operação ou rota parametrizada, método, classe de resposta, estado, fila conhecida e código limitado. Manter IDs fora dos rótulos. [Recomendações do Prometheus](https://prometheus.io/docs/practices/naming/)
- Na telemetria, remover cookies, tokens, códigos de login, chaves idempotentes, parâmetros da URL, nomes de arquivo, XML, notas, endereços de build, e-mails e identificadores pessoais. No acesso do proxy, usar caminhos normalizados e descartar a query, inclusive no callback. Procurar o `importId` nos logs sanitizados e navegar pelo `traceId` quando houver amostra.
- A composição limita métricas a 7 dias ou 1 GB e rastros a 24 h. Configure a rotação e o limite de disco do Docker para o ambiente. A meta local para logs é de 7 dias. Amostragem inicial de 10% no perfil de diagnóstico e de 100% apenas nos cenários funcionais pequenos. O processo da API remove registros de auditoria com mais de 90 dias, sem remover pareceres nem tentativas. A retenção de backups deve ser definida pelo operador.

## Alertas locais e resposta

As [regras provisionadas](../../ops/monitoring/alerts.yaml) controlam os alarmes. A última coluna indica o que o operador deve confirmar antes de encerrar o incidente. O envio de avisos externos está fora desta entrega.

| Condição | Primeira verificação | Critério de recuperação |
| --- | --- | --- |
| API ou worker sem prontidão por 60 s | Identificar processo, banco e migração. No worker, conferir broker e consumidor. | Quatro coletas consecutivas com prontidão. |
| Atraso vencido da outbox acima de 60 s durante 2 min | Conferir conexão, confirmação, roteamento e locação do publicador. | Atraso abaixo de 15 s por 1 min. |
| Mensagens prontas e nenhum consumidor por 1 min | Verificar worker, fila, conexão e saúde do consumidor. | Consumidor ativo e atraso reduzido por 1 min. |
| DLQ com mensagens por 1 min | Conferir último erro, evento e relatório. Preservar evidências. | Fila vazia após tratamento pelo operador e uma importação de controle concluída. |
| HTTP 5xx acima de 1% em 5 min com pelo menos 100 pedidos | Conferir rota, banco e dependências. Excluir probes da base. | Janela válida com 5xx abaixo ou igual a 1%. |
| Fonte sem amostras por 1 min | Verificar o coletor e a rede interna antes de interpretar um painel vazio. | Amostras voltam por quatro intervalos. |

## Roteiro de diagnóstico

1. Obter o código da importação na tela. Consultar seu estado, horários e relatório com acesso autorizado. Relacionar `importId`, `eventId` e tentativa nos logs.
2. Em `QUEUED`, distinguir evento ainda não publicado de mensagem pronta na fila. Em `RETRY_SCHEDULED`, comparar o relógio com `nextRetryAt`. As esperas de 10 s, 30 s e 2 min da v0.3 continuam previstas.
3. Em `PROCESSING`, verificar tempo do worker, banco e redelivery. Em `REJECTED`, revisar a causa conhecida, incluindo rodada encerrada. Em `FAILED`, conferir o envio do aviso terminal e a DLQ.
4. Corrigir a causa. Um novo processamento intencional usa nova chave e uma rodada aberta. A mesma chave recupera a operação original. Evitar republicação manual de mensagens terminais.
5. Em parecer reprovado, conferir revisão, referência e regra. Uma alteração na política posterior não muda a decisão. Uma nova rodada é necessária para uma nova avaliação final.

## Atualização, restauração e retorno

1. Identificar a instalação V7, volumes, serviços e código da v0.4.0. Interromper novas gravações, registrar trabalhos ativos e criar backup consistente. Verificar a restauração antes da atualização. [Roteiro de backup](../v0.2/operations-plan.md#fazer-backup)
2. Ensaiar em cópia isolada. Aplicar V8 a V10. Conferir contagens e amostras de casos, rodadas, tentativas, imports e reservas. Comparar histórico e demonstrar replay de uma chave da v0.4 em modo livre. Antes de ativar OIDC, resolver reenvios antigos e conferir a matriz de acesso.
3. Atualizar API, worker e web da mesma versão, sem mistura de escritores. Validar um login, uma recusa, uma escrita condicional, upload e parecer. Habilitar tráfego depois da conferência.
4. Na restauração em broker vazio, suspender publicador e worker e testar a compatibilidade do [procedimento da outbox](../v0.3/operations-plan.md#restauração-com-rabbitmq-novo). Reabrir somente eventos vigentes de trabalhos ativos. Preservar IDs, tentativa, próximo horário e contexto disponível. Validar o marcador de proteção, a configuração do provedor e as revisões da política antes da abertura.
5. Se necessário retornar, isolar o ambiente atualizado e preservar seus dados para reconciliação. Restaurar a cópia V7 em outro volume com os serviços da v0.4.0 e o acesso limitado ao operador local. Essa versão não oferece a proteção OIDC. Mudanças posteriores ao backup precisam de avaliação antes do retorno. Não executar a v0.4 contra as tabelas migradas.

[Arquitetura](architecture.md) · [Plano de testes](qa/test-plan.md) · [Entrega](delivery-plan.md)
