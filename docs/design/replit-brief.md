# Briefing de design para o Replit

**Momento de envio.** Após a aprovação do planejamento e do início do desenvolvimento. Usar o modo de protótipo de design.

## Texto para envio

Crie um protótipo visual e navegável para o **Regression Lab**, uma ferramenta web em português para QAs organizarem testes de regressão manuais. O objetivo é orientar a implementação em React do produto. Use dados simulados de um catálogo de testes de checkout de uma loja fictícia.

O usuário navega entre **Rodadas** e **Casos de teste**. A interface é uma ferramenta de trabalho, com fundo neutro, contraste legível, hierarquia clara, acento azul discreto e estados apresentados por texto e cor. Prefira uma tipografia sans-serif legível. Priorize o conteúdo do fluxo e os controles necessários para agir.

| Tela | Conteúdo e ações |
| --- | --- |
| **Rodadas** | Lista recente com versão, estado, data, progresso e acesso ao detalhe. Filtros **Todas**, **Abertas** e **Encerradas** e ação **Nova rodada**. |
| **Nova rodada** | Campo **Versão**, lista paginada de casos ativos, seleção preservada ao mover entre páginas, quantidade selecionada e ação **Abrir rodada**. Mostre a validação da seleção vazia e como os casos indisponíveis são sinalizados. |
| **Detalhe da rodada** | Versão, estado, datas, progresso e contagens por resultado. Cada item mostra passos, resultado esperado e observação, com ação **Registrar resultado** enquanto a rodada estiver aberta. |
| **Editor de resultado** | Seleção **Aprovado**, **Reprovado** ou **Bloqueado**, campo **Observação** e feedback de obrigatoriedade para **Reprovado** e **Bloqueado**. Mostre o detalhe atualizado depois de salvar. |
| **Encerramento e histórico** | Confirmação de encerramento, mensagem de itens pendentes e variante encerrada do detalhe em modo de consulta. A rodada encerrada aparece no filtro **Encerradas**. |
| **Catálogo de casos** | Lista paginada com filtros **Ativos** e **Arquivados**, ação **Novo caso**, entrada para editar e confirmação de arquivamento. A confirmação explica que o caso sai da seleção de novas rodadas e continua disponível nas antigas. |
| **Formulário de caso** | **Título**, **Passos** em ordem, com ações para adicionar, remover e reorganizar, e **Resultado esperado**. Mostrar variantes de criar, editar e consultar um caso arquivado. |

Use os casos **Aplicar cupom válido** e **Recusar cupom expirado** e uma rodada com a versão **v1.2.0**. A prévia deve permitir selecionar os casos, abrir a rodada, gravar resultados e consultar uma rodada encerrada. Inclua estados de carregamento, lista vazia, erro recuperável e validação. Use rótulos explícitos, foco visível, navegação por teclado e um layout que se adapte de 360 px ao desktop. Apresente as telas e seus estados para revisão em uma prévia navegável.

## Como conferir a prévia

- Percorrer a navegação entre as duas áreas e simular a sequência **Nova rodada → Registrar resultado → Encerrar rodada → Histórico**.
- Conferir quando o campo de observação aparece como obrigatório, como as pendências aparecem e quais ações estão disponíveis no detalhe encerrado.
- Conferir a leitura dos indicadores sem depender de cor, a ordem do foco e o comportamento das listas e formulários em 360 px.
- Registrar os padrões de navegação, componentes e mensagens que serão aplicados no React. Usar os critérios e o [contrato REST](../../specs/openapi.yaml) para reconciliar diferenças de comportamento.
