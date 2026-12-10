# Fluxos da interface

O usuário navega entre **Rodadas** e **Casos de teste**. Os indicadores de status têm rótulos de texto e cores. Os formulários mostram mensagens junto aos campos que precisam de correção.

| Tela | Conteúdo e ações |
| --- | --- |
| **Rodadas** | Lista recente com versão, estado, data, progresso e acesso ao detalhe. Filtros **Todas**, **Abertas** e **Encerradas** e ação **Nova rodada**. |
| **Nova rodada** | Campo **Versão**, lista paginada de casos ativos, seleção preservada ao mover entre páginas e ação **Abrir rodada**. Se o envio perder a resposta, o usuário pode reenviar os dados preservados para recuperar a abertura confirmada. |
| **Detalhe da rodada** | Versão, estado, datas, progresso e contagens por resultado. Cada item oferece **Histórico de tentativas** e, enquanto a rodada estiver aberta, **Registrar resultado** ou **Registrar nova tentativa**. |
| **Editor de resultado** | Seleção **Aprovado**, **Reprovado** ou **Bloqueado**. A observação é obrigatória para reprovação e bloqueio. O usuário pode adicionar uma URL de defeito. Ao salvar, a tela atualiza a tentativa mais recente e o resumo. |
| **Encerramento e histórico** | Confirmação de encerramento, mensagem de itens pendentes e detalhe em modo de consulta nas rodadas encerradas. Cada tentativa lista resultado, horário e, quando preenchidos, observação e link de defeito. |
| **Catálogo de casos** | Lista paginada com filtros **Ativos** e **Arquivados**, ação **Novo caso**, entrada para editar e confirmação de arquivamento. A confirmação explica que o caso sai da seleção de novas rodadas e continua disponível nas antigas. |
| **Formulário de caso** | **Título**, **Passos** em ordem, com ações para adicionar, remover e reorganizar, e **Resultado esperado**. Ao consultar um caso arquivado, a tela mostra o conteúdo em modo de leitura. |
| **Revisão de conflito** | No caso ou na tentativa, o formulário mantém o rascunho, permite consultar o valor salvo por outra aba e pede confirmação para reaplicar. |

## Verificação da interface

- Criar uma rodada `v1.2.0` com os casos **Aplicar cupom válido** e **Recusar cupom expirado**. Reprovar o primeiro item com um link de defeito, registrar a aprovação na reexecução e consultar as duas tentativas após o encerramento.
- Abrir o mesmo caso em duas abas. Salvar uma edição e verificar que a outra aba preserva o rascunho, oferece a leitura da revisão atual e exige confirmação para reaplicar.
- Conferir quando a observação é obrigatória, como a rodada indica pendências e quais ações aparecem depois do encerramento.
- Conferir os estados de carregamento, lista vazia e erro recuperável, além da ordem do foco por teclado e do layout em uma tela de 360 px.

[Plano de testes](../v0.2/qa/test-plan.md) · [Contrato REST](../../specs/openapi.yaml)
