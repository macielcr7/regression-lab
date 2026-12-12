# 010 · Plano técnico de importação JUnit

**Primeiro incremento.** Registrar o upload e consultar seu estado por HTTP. Depois usar um processador invocável em teste para provar a aplicação por revisão. A entrega 011 conecta esse mesmo caso de uso ao RabbitMQ.

1. Acrescentar a referência de automação no catálogo e na cópia do item com Flyway. Reusar a revisão de caso ao alterar a referência. Distinguir omissão de `null` no DTO de edição.
2. Capturar a revisão dos itens no aceite e guardar o arquivo limitado no PostgreSQL. Criar listagem, detalhe e consulta de entradas com o mesmo modelo de paginação das rodadas.
3. Adaptar um leitor JUnit XML por uma porta de aplicação. Validar formato e limites durante a leitura. Converter o resultado em entradas de domínio para conciliação.
4. Aplicar as entradas com o bloqueio de rodada e as regras de revisão da v0.2. Gravar as tentativas de origem `IMPORTED` com FK da importação. Confirmar resultados da conciliação no mesmo commit.
5. Executar a regressão de upgrade com um banco da v0.2.0. O teste parte de casos ativos e arquivados, rodadas abertas e encerradas, tentativas anteriores e uma chave idempotente já confirmada.

[Especificação](spec.md) · [Arquitetura e migração](../../../docs/v0.3/architecture.md)
