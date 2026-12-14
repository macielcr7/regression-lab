# 020 · Consultar acesso, política e evidências pela interface

**Especificação aprovada para a v0.5.0**

**História.** Como testador, quero reconhecer minhas permissões, entender cada critério e abrir a evidência que explica uma reprovação sem perder o contexto da rodada.

## Comportamento

- Integrar o estado da sessão ao cabeçalho e preservar a navegação **Rodadas**, **Casos de teste** e **Comparar**. No modo protegido, aguardar a sessão antes de carregar dados de negócio.
- Apresentar permissões pelo que o usuário pode fazer. Restringir as operações na API. Manter a consulta e a impressão disponíveis ao leitor.
- Na abertura, exibir a política vigente e o seletor de referência encerrada. No detalhe, separar **Estado da rodada** de **Parecer de qualidade**. Mostrar valores observados, limites e motivos em texto.
- Usar o relatório comparativo existente para investigar uma regressão, inclusive no celular. Mostrar o código da importação e permitir copiá-lo para diagnóstico. Endereços administrativos ficam fora do produto.
- Respeitar o tema atual, os nomes acessíveis, o foco e a navegação por teclado. A versão impressa identifica a referência e distingue uma prévia do parecer final.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-020-01 | Entro no modo livre e depois abro uma URL protegida sem sessão. | Vejo a identificação correta. Após login, retorno à rota interna com o filtro preservado. |
| AC-020-02 | Navego como leitor, testador e administrador. | As ações correspondem à matriz. A política é editável somente por quem a pode publicar. |
| AC-020-03 | A sessão expira durante uma edição ou envio. | A interface solicita nova entrada, impede reenvio automático e distingue retomada pela mesma pessoa de troca de conta. |
| AC-020-04 | Escolho a referência e consulto prévia, estado legado e parecer final. | Leio os motivos e limites. A tentativa de encerrar com trabalho ativo exige aviso explícito. |
| AC-020-05 | Abro a evidência de uma regressão, volto e imprimo. | Referência, versão, filtro e estado de avaliação continuam claros. A consulta livre não altera a política da rodada. |
| AC-020-06 | Uso teclado e viewport de 360 px em ambos os temas. | Consigo navegar, tratar um conflito de política, copiar o código da importação e sair, com foco visível e sem rolagem horizontal. |

[Briefing de design](../../../docs/v0.5/design-brief.md) · [Plano de testes](../../../docs/v0.5/qa/test-plan.md)
