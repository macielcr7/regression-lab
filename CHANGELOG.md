# Notas da versão

## Em desenvolvimento · v0.5.0

- Parecer por rodada com política versionada, referência, contagem de regressões e integração com a esteira de entrega.
- Modo de acesso protegido com perfis, identidade de serviço, proteção CSRF e autoria das gravações. O modo local permanece disponível.
- Rastreamento das importações do HTTP ao worker, painéis e alertas opcionais. O ensaio com k6 confere latência e integridade dos resultados.
- Migrações V8 a V10. Rodadas encerradas anteriormente ficam sem avaliação. Revise o [guia de atualização](docs/v0.5/operations-plan.md) antes de migrar.

## v0.4.0

- Comparação por caso entre duas rodadas, com regressões, recuperações, alterações de escopo e acesso direto às tentativas. A impressão respeita o filtro do relatório.
- Painel com a taxa de aprovação por versão, distribuição de resultados e tema escuro. Novas instalações de demonstração incluem oito rodadas de exemplo.
- Busca por versão, título e referência da automação. A criação de rodada permite revisar a seleção feita em páginas e buscas diferentes.
- API de comparação, resumo calculado apenas para as rodadas da página e link de build na consulta de tentativas automatizadas. O esquema do banco permanece compatível com a v0.3.0.

## v0.3.0

- Importação assíncrona de JUnit XML por rodada, com acompanhamento do envio, filtro de resultados e referência opcional de build.
- Vínculo por classe e nome do teste, copiado para a rodada. Os resultados aplicados constam no histórico com origem automatizada. O relatório identifica conflitos com gravações concorrentes.
- Transactional outbox no PostgreSQL, worker Spring Boot e RabbitMQ com confirmação de publicação e consumo idempotente. Falhas transitórias usam retries persistidos, e falhas finais seguem para a DLQ.
- Docker Compose com fila persistente, métricas de processamento e ensaios de recuperação do broker e de restauração da outbox.
- Atualização da v0.2.0 por Flyway e exemplos de uso no [guia operacional](docs/v0.3/operations-plan.md).

## v0.2.0

- Histórico paginado de tentativas por item, com observação, horário e referência opcional de defeito. O resumo usa o último resultado.
- Gravações condicionais com `ETag` e `If-Match`. A interface permite consultar a revisão atual e reaplicar um rascunho após conflito.
- Reenvio seguro com `Idempotency-Key` ao criar casos e rodadas ou registrar resultados. A resposta de replay identifica a gravação original.
- Validação de texto Unicode e URLs de defeito antes de persistir, com erros de campo na API e no formulário.
- Recuperação automática do proxy após a troca de IP da API. A verificação automatizada também cobre restauração do banco, concorrência e respostas contra o OpenAPI.
- Migração do último resultado de cada item executado na v0.1.0 para uma tentativa marcada como migrada, preservando observação e data. Os passos de atualização, recuperação e adaptação dos clientes estão no [guia operacional](docs/v0.2/operations-plan.md).

## v0.1.0

- Catálogo de casos ativos e arquivados, com título, passos em ordem e resultado esperado.
- Rodadas por versão com uma cópia dos casos, registro e correção de resultados, encerramento e histórico.
- API REST com contrato OpenAPI, dados de demonstração e execução local com Docker Compose.
- Verificações de fronteiras Java, integração com PostgreSQL e fluxo de navegador em desktop e celular.
