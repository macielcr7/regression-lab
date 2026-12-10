# Fluxos da interface

O usuário navega entre **Rodadas** e **Casos de teste**. Os indicadores de status têm rótulos de texto e cores. Os formulários mostram mensagens junto aos campos que precisam de correção.

| Tela | Conteúdo e ações |
| --- | --- |
| **Rodadas** | Lista recente com versão, estado, data, progresso e acesso ao detalhe. Filtros **Todas**, **Abertas** e **Encerradas** e ação **Nova rodada**. |
| **Nova rodada** | Campo **Versão**, lista paginada de casos ativos, seleção preservada ao mover entre páginas, quantidade selecionada e ação **Abrir rodada**. O formulário indica seleção vazia e informa quando um caso ficou indisponível. |
| **Detalhe da rodada** | Versão, estado, datas, progresso e contagens por resultado. Cada item mostra passos, resultado esperado e observação, com ação **Registrar resultado** enquanto a rodada estiver aberta. |
| **Editor de resultado** | Seleção **Aprovado**, **Reprovado** ou **Bloqueado**. A observação é obrigatória para reprovação e bloqueio. Ao salvar, a tela atualiza o resultado e o resumo da rodada. |
| **Encerramento e histórico** | Confirmação de encerramento, mensagem de itens pendentes e variante encerrada do detalhe em modo de consulta. A rodada encerrada aparece no filtro **Encerradas**. |
| **Catálogo de casos** | Lista paginada com filtros **Ativos** e **Arquivados**, ação **Novo caso**, entrada para editar e confirmação de arquivamento. A confirmação explica que o caso sai da seleção de novas rodadas e continua disponível nas antigas. |
| **Formulário de caso** | **Título**, **Passos** em ordem, com ações para adicionar, remover e reorganizar, e **Resultado esperado**. Ao consultar um caso arquivado, a tela mostra o conteúdo em modo de leitura. |

## Verificação da interface

- Criar uma rodada `v1.2.0` com os casos **Aplicar cupom válido** e **Recusar cupom expirado**, gravar resultados e consultar o histórico após o encerramento.
- Conferir quando a observação é obrigatória, como a rodada indica pendências e quais ações aparecem depois do encerramento.
- Conferir os estados de carregamento, lista vazia e erro recuperável, além da ordem do foco por teclado e do layout em uma tela de 360 px.

[Plano de testes](../qa/test-plan.md) · [Contrato REST](../../specs/openapi.yaml)
