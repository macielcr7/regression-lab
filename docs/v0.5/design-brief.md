# Briefing de design · Acesso e decisão de qualidade

**Briefing aprovado para a v0.5.** A ideia é permitir que o QA explique o parecer de uma rodada em poucos cliques, preservando a navegação que já conhece.

[Fluxos de baixa fidelidade](wireframes.md)

## Referência visual

Usar as telas de [rodadas](../design/rodadas.png) e [comparação](../design/comparacao.png) da v0.4, os [estilos atuais](../../frontend/src/app/styles.css) e a navegação **Rodadas**, **Casos de teste** e **Comparar**. Manter Inter, espaçamento, painéis, botões e tokens de cor dos temas claro e escuro. No tema claro, a ação primária usa `#5144d8`. Os painéis operacionais pertencem ao ambiente de diagnóstico.

## Telas e ações

| Superfície | Conteúdo e interação |
| --- | --- |
| Entrada | Marca, ação **Entrar com a conta da equipe**, retorno à rota interna autorizada, estado **Serviço de acesso indisponível** e opção de tentar novamente. A digitação de credenciais acontece no provedor. |
| Cabeçalho | **Demonstração local · acesso livre** ou menu com nome de exibição, perfil, **Política de qualidade** e **Sair desta aplicação**. Manter guia rápido e tema. |
| Rodadas | Identificar separadamente execução e parecer. Usar o resumo do servidor para exibir **Em avaliação**, **Aprovado**, **Reprovado** ou **Sem avaliação**. Exibir os dois estados no cartão de celular. |
| Nova rodada | Resumo da política vigente, seletor reaproveitado de rodadas encerradas e ação de limpar referência opcional. Se obrigatória, indicar o requisito antes de enviar. Mostrar a política efetivamente vinculada após a abertura. |
| Detalhe | Painel **Parecer de qualidade** após o resumo. Mostrar revisão, referência, contagem, valor observado, limite e motivo por regra. Link **Ver regressões** abre a comparação com o filtro correto. |
| Confirmar encerramento | Distinguir pendência que impede encerrar de regra reprovada que permite encerrar. Havendo importação ativa, priorizar **Aguardar** e explicar o efeito de **Encerrar mesmo assim**. Atualizar a prévia ao abrir a confirmação. O servidor decide no commit. |
| Política | Todos com leitura veem a revisão. Edição autorizada com quatro parâmetros, unidades, validação e confirmação **Aplicar às próximas rodadas**. Antes de exigir uma referência, indicar a necessidade de uma rodada encerrada. Em conflito, permitir comparar a revisão atual e o rascunho antes de reenviar. |
| Comparação e impressão | No par original, distinguir parecer oficial da rodada e comparação exploratória. Inversão ou troca de referência remove o destaque oficial do par. Impressão com revisão, data e filtro. |
| Importação | **Copiar código da importação**, confirmação por texto e alternativa de seleção manual. Mostrar estado, última atualização e próxima tentativa quando prevista. |
| Interrupção da sessão | Mensagem curta, ação de entrar novamente e preservação em memória apenas enquanto a identidade pode ser reconfirmada. Em recarga completa, orientar nova seleção do arquivo. |

## Cenários do protótipo

1. **Leitura.** Abrir uma comparação protegida, entrar como leitor e voltar ao mesmo filtro. Conferir que os atalhos de escrita estão ausentes e que imprimir continua possível.
2. **Mesmo percentual, risco diferente.** Em 20 casos, uma reprovação anterior foi corrigida e outra aparece no cupom. Mostrar **19 de 20 aprovados · mínimo de 95%** e **1 regressão · limite de 0**. Abrir a tentativa e retornar à origem.
3. **Trabalho em andamento.** Ilustrar uma prévia com duas pendências, outra com importação aguardando retry e a escolha de esperar. Mostrar a decisão final após atualização.
4. **Pouca evidência.** Representar ausência de referência opcional, zero pares comparáveis, zero resultados conclusivos e uma rodada da v0.4 encerrada sem parecer.
5. **Administração.** Alterar o limite mínimo de 95% para 98%, simular uma revisão concorrente e confirmar que a rodada já aberta continua em 95%.
6. **Privacidade.** Expirar a sessão com um rascunho aberto, alternar a conta e comprovar que a nova pessoa não recebe os dados da anterior.

## Conferência visual

Conferir desktop e largura de 360 px em ambos os temas, ampliação de texto, títulos longos, leitura sem depender de cor, foco ao abrir e fechar diálogos, teclado, mensagens anunciadas e impressão A4. Em listas, mostrar estados vazios, espera, falha de rede e nova tentativa. Em celular, priorizar a decisão e o motivo antes dos detalhes técnicos.

[Especificação 020](../../specs/v0.5/020-access-and-gate-experience/spec.md) · [Critérios do parecer](../../specs/v0.5/018-quality-gates/spec.md)
