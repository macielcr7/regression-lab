# Notas da versão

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
