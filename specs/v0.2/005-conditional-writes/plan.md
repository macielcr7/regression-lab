# 005 · Plano técnico de gravação condicional

**Primeiro incremento.** Proteger edição e arquivamento do catálogo em um banco atualizado a partir da v0.1.0. O registro de resultados usa o mesmo protocolo na entrega 009.

1. Acrescentar a revisão de caso na migração V2. O adaptador JPA lê e salva a revisão dentro da transação de escrita existente.
2. Gerar o `ETag` HTTP a partir do identificador e da revisão do caso. Mapear o cabeçalho para uma revisão esperada na entrada da aplicação.
3. Comparar a revisão após adquirir o bloqueio do caso. O domínio continua responsável pelas regras de edição e arquivamento. Reaplicar o mesmo conteúdo com a revisão atual preserva o identificador e a data de atualização.
4. O React mantém a revisão associada ao formulário. Em caso de conflito, mantém os campos editados enquanto consulta a versão atual. O usuário pode abandonar o rascunho ou confirmar a reaplicação.
5. Exercitar o fluxo com duas transações no PostgreSQL e duas abas pelo navegador. O encerramento da rodada e os resultados continuam a usar o bloqueio de rodada na entrega 009.

[Especificação](spec.md) · [Arquitetura da v0.2](../../../docs/v0.2/architecture.md)
