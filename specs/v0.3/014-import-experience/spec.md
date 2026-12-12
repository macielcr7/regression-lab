# 014 · Enviar e revisar importações na interface

**Especificação da v0.3.0**

**História.** Como QA, quero acompanhar a importação dentro da rodada, revisar pendências e reconhecer tentativas da automação no histórico.

## Comportamento

- A rodada aberta oferece **Importar resultados**. A seção **Importações** lista arquivos, status, horários e acesso ao detalhe. Em rodadas encerradas, a seção preserva a consulta e o detalhe fica em modo de leitura.
- O formulário pede o XML e oferece o link de build opcional. Preserva dados e chave da submissão quando perde a resposta. Alterar arquivo ou URL inicia uma nova intenção de envio. A validação indica o campo correspondente.
- O detalhe mostra **Aguardando processamento**, **Processando**, **Nova tentativa agendada**, **Concluída**, **Rejeitada** ou **Falhou**. Mostra a próxima tentativa quando houver, o motivo em estado terminal e a lista filtrável de entradas para revisão. Consulta o estado enquanto a página estiver visível e o trabalho estiver ativo, com intervalo proposto de 3 segundos.
- O formulário de caso oferece a referência opcional da automação. O histórico de tentativas da rodada mostra a origem **Automatizada**, acesso à importação e link de build quando informado. Os componentes seguem a navegação, tipografia, paleta e densidade visual já adotadas no projeto.
- A interface apresenta rótulos textuais para os estados, mensagens adequadas a leitores de tela, foco previsível e layout navegável em 360 px.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-014-01 | Abro uma rodada e o editor de caso em desktop e celular. | A nova ação e os campos de vínculo usam os componentes existentes, com leitura em 360 px. |
| AC-014-02 | Acompanho o processamento, navego para outra tela e abro novamente a importação por sua URL. | O estado e a eventual próxima tentativa são recuperados. Listagem e detalhe de uma rodada encerrada ficam consultáveis. |
| AC-014-03 | A primeira resposta de upload se perde e envio novamente o mesmo formulário. | Arquivo, URL e chave são reaproveitados. O detalhe mostra a importação já aceita. |
| AC-014-04 | Abro os itens que precisam de revisão e filtro pela classificação. | A lista distingue conflito, ambiguidades e testes sem vínculo. Uma tentativa aplicada mostra origem e acesso à importação. |
| AC-014-05 | Percorro o envio e a consulta pelo teclado e com a tela em 360 px. | O foco acompanha a ação, os erros apontam para o campo e as mudanças relevantes de estado são anunciadas. |
| AC-014-06 | Envio o XML de exemplo e espero a conclusão pelo navegador. | A classificação é visível, o resultado da rodada é atualizado e o histórico identifica o que veio da automação. |

[Briefing de design](../../../docs/v0.3/design-brief.md) · [Plano de testes](../../../docs/v0.3/qa/test-plan.md)
