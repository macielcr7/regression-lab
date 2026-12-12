# 011 · Publicar e consumir importações com RabbitMQ

**Especificação da v0.3.0**

**História.** Como QA, quero que uma importação aceita prossiga quando a mensageria voltar, para poder continuar o trabalho durante uma indisponibilidade.

## Comportamento

- O aceite grava upload, importação, revisões esperadas e evento de outbox em uma transação do PostgreSQL. A API devolve `202` depois do commit. O RabbitMQ pode continuar indisponível enquanto o aceite e a consulta usam o banco.
- O publicador lê eventos vencidos por `availableAt` e usa locação com prazo para recuperar um evento após a queda de um publicador. O evento mantém ID estável e leva versão do envelope, tipo, ID da importação e número da tentativa de processamento. O conteúdo XML fica no PostgreSQL.
- A fila de processamento e a fila de falhas são duráveis. As mensagens são persistentes. A outbox marca um evento como enviado após confirmação positiva do broker e verificação do retorno de roteamento. Um envio sem confirmação ou sem rota volta ao agendamento de publicação, com intervalo crescente limitado.
- O worker roda em serviço separado a partir da mesma imagem Spring Boot. Confirma a mensagem após persistir seu efeito ou reconhecer no banco uma entrega já concluída ou superada. RabbitMQ e configuração de transporte ficam sob `infra`.
- A configuração Compose inclui volumes, healthchecks e recuperação de conexão. A prontidão da API acompanha o PostgreSQL e a migração. O estado de conexão do broker, a quantidade e a idade dos eventos pendentes e o tempo de processamento são observáveis com Actuator e logs estruturados. Os logs incluem ID de importação, ID do evento e tentativa de processamento.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-011-01 | Simulo rollback depois de reservar a chave e antes de concluir o aceite. | Upload, importação, chave e evento têm o mesmo resultado transacional. Uma resposta `202` só ocorre após a confirmação do aceite. |
| AC-011-02 | Envio um arquivo com o RabbitMQ parado e reinicio o broker. | A API confirma o aceite e expõe `QUEUED`. Quando o broker retorna, a importação é processada a partir do evento gravado. |
| AC-011-03 | Retiro o vínculo da fila antes da publicação e depois restauro a rota. | O retorno de roteamento mantém o evento pendente mesmo se houver confirmação do broker. Após corrigir a rota, o evento chega à fila. |
| AC-011-04 | O publicador perde a confirmação, expira a locação ou cai depois da confirmação e antes de gravá-la. | Outro ciclo retoma o evento com o ID original. Um publicador com locação vencida deixa a atualização do estado para a locação atual. |
| AC-011-05 | Paro o worker após enfileirar e recrio o contêiner do broker com seu volume. | A mensagem persistente permanece disponível. O worker pode retomar sem recriar o serviço web. |
| AC-011-06 | Investigo uma importação aguardando ou lenta. | Logs correlacionados e métricas de outbox e processamento permitem identificar espera de publicação, consumo e tempo do trabalho. |

[Plano de entrega](../../../docs/v0.3/delivery-plan.md) · [Confiabilidade no RabbitMQ](https://www.rabbitmq.com/docs/reliability) · [Confirmação e roteamento no Spring AMQP](https://docs.spring.io/spring-amqp/reference/amqp/template.html)
