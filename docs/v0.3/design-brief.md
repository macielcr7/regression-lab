# Briefing de design · Importações da rodada

**Briefing aprovado.** Evoluir o projeto de protótipo já associado ao Regression Lab. Usar componentes e estilos das telas existentes como referência. O protótipo representa a experiência com dados simulados e navegação interativa.

## Referência visual

Reutilizar a navegação **Rodadas** e **Casos de teste**, o cabeçalho de página e os painéis da rodada. Seguir a tipografia Inter, o fundo `#f5f7fa`, os cartões claros e o azul `#204db4` das ações primárias. Status usam os rótulos e cores já empregados no layout. Aplicar a mesma hierarquia de título, espaçamentos, contornos e estilos de foco. [Fluxos atuais](../design/interaction-flows.md) · [Estilos atuais](../../frontend/src/app/styles.css)

## Telas e ações

| Superfície | Conteúdo que precisa aparecer |
| --- | --- |
| Detalhe da rodada | Ação **Importar resultados** em rodada aberta e seção **Importações** com arquivo, estado, horário e acesso ao detalhe. Rodada encerrada oferece a lista e o detalhe em modo de consulta. |
| Formulário de importação | Entrada **Arquivo JUnit XML** com limite de 5 MiB, campo **Link do build** opcional, **Importar resultados** e **Cancelar**. Mostrar erros junto ao campo e preservar a seleção durante um reenvio após perda de resposta. |
| Detalhe da importação | Nome do arquivo, link do build quando informado, estado, horários e número de tentativas de processamento. Em retry, mostrar **Próxima tentativa**. Ao concluir, mostrar totais e lista de entradas com filtro de classificação. Entradas aplicadas oferecem acesso ao caso da rodada. |
| Edição de caso | Grupo opcional **Referência da automação** com **Classe** e **Nome do teste**. Exemplo de preenchimento `CheckoutTest` e `appliesValidCoupon`. |
| Histórico do item | Indicação **Automatizada** para uma tentativa importada, com acesso ao detalhe da importação e ao build quando houver link. |

## Estados a representar

- Lista vazia e abertura do formulário.
- **Aguardando processamento**, **Processando** e **Nova tentativa agendada**.
- **Concluída** com dois resultados aplicados, um sem vínculo e um ignorado.
- **Concluída** com conflito em um item alterado durante a espera.
- **Rejeitada** com erro de formato e **Falhou** após as novas tentativas.
- Resposta de envio perdida, com os mesmos dados de arquivo e link disponíveis para o reenvio.

Usar a menor quantidade de texto necessária para escolher uma ação ou entender um estado. Desktop e viewport de 360 px precisam permitir acesso pelos mesmos rótulos. Preservar a associação de erros aos campos, foco visível e leitura de estado por texto. O protótipo deve permitir clicar do envio ao histórico de um dos itens e retornar à rodada.

[Especificação da interface](../../specs/v0.3/014-import-experience/spec.md) · [Exemplo de resultados](../../specs/v0.3/examples/junit-checkout.xml)
