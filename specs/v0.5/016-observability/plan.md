# 016 · Plano técnico de observabilidade

**Primeiro incremento proposto.** Demonstrar como um upload atravessa a API, o PostgreSQL e o RabbitMQ sem alterar as regras de conciliação.

1. Registrar a linha de base em V7. Conferir `ImportMessagingConfiguration`, `RabbitImportOutboxPublisher`, `RabbitImportConsumer`, `JdbcImportOutbox` e a prontidão de cada processo. Medir o custo atual de leitura das métricas.
2. Definir um vocabulário de eventos, rótulos e códigos. Distinguir correlação por requisição, importação, evento, entrega e tentativa. Testar a remoção de conteúdo sensível ainda na origem.
3. Propor V8 aditiva para guardar contexto de rastreamento opcional na outbox. Gerar um contexto local na entrada, propagá-lo em cabeçalhos AMQP e ligar o novo evento de retry ao processamento anterior. Eventos antigos e identificadores ausentes seguem processáveis.
4. Instrumentar os adaptadores de API, publicação e consumo. Preservar a ordem de commit, confirmação e ACK. Separar falha da instrumentação de erro do processo de negócio.
5. Compor o ambiente de observabilidade e reproduzir com relógio controlado os incidentes do [guia operacional](../../../docs/v0.5/operations-plan.md). Comparar o mesmo conjunto de dados com coleta habilitada e desabilitada no ensaio de carga.

A primeira demonstração termina quando outra pessoa usa um `importId` sintético para distinguir broker indisponível de worker parado e consegue confirmar a recuperação sem consultar dados de usuário.

[Especificação](spec.md) · [Tarefas](tasks.md) · [Arquitetura](../../../docs/v0.5/architecture.md)
